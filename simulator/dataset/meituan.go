// Package dataset reads source data for simulator scenarios.
package dataset

import (
	"archive/zip"
	"context"
	"encoding/csv"
	"errors"
	"fmt"
	"io"
	"os"
	"path"
	"path/filepath"
	"slices"
	"strconv"
	"strings"
	"time"
)

const meituanWaybillCSV = "all_waybill_info_meituan_0322.csv"

// Selection filters the source partition and business area. An empty field
// matches all values. AreaID "0" is an ordinary source ID.
type Selection struct {
	Date   string // YYYYMMDD
	AreaID string
}

// PointE6 preserves the challenge's published, anonymized coordinates.
type PointE6 struct {
	Longitude int64
	Latitude  int64
}

// OrderDemand describes one historical order arrival. It contains source IDs.
type OrderDemand struct {
	OrderID   string
	ShopID    string
	AreaID    string
	Date      string
	CreatedAt time.Time
	Pickup    PointE6
	Dropoff   PointE6
}

type ReplayData struct {
	Orders             []OrderDemand
	ShopIDs            []string
	CourierIDs         []string
	AcceptedCourierIDs []string
	MatchedWaybills    int
}

var meituanColumns = []string{
	"dt", "da_id", "order_id", "poi_id", "courier_id", "is_courier_grabbed",
	"platform_order_time", "sender_lng", "sender_lat", "recipient_lng", "recipient_lat",
}

// LoadMeituan reads the official waybill ZIP or its extracted CSV. It keeps
// one demand record per order and sorts demand by creation time, then order ID.
func LoadMeituan(ctx context.Context, worldRef string, selection Selection) (ReplayData, error) {
	if selection.Date != "" {
		if _, err := time.Parse("20060102", selection.Date); err != nil {
			return ReplayData{}, fmt.Errorf("invalid dataset date %q: %w", selection.Date, err)
		}
	}
	if err := ctx.Err(); err != nil {
		return ReplayData{}, err
	}

	file, err := openWaybills(worldRef)
	if err != nil {
		return ReplayData{}, fmt.Errorf("open Meituan dataset %q: %w", worldRef, err)
	}
	defer file.Close()

	data, err := readWaybills(ctx, file, selection)
	if err != nil {
		return ReplayData{}, fmt.Errorf("read Meituan dataset %q: %w", worldRef, err)
	}
	return data, nil
}

func readWaybills(ctx context.Context, source io.Reader, selection Selection) (ReplayData, error) {
	reader := csv.NewReader(source)
	reader.ReuseRecord = true
	header, err := reader.Read()
	if err != nil {
		return ReplayData{}, fmt.Errorf("read CSV header: %w", err)
	}
	columns, err := requiredColumns(header)
	if err != nil {
		return ReplayData{}, err
	}

	var data ReplayData
	orders := make(map[string]OrderDemand)
	couriers := make(map[string]struct{})
	accepted := make(map[string]struct{})
	for {
		if err := ctx.Err(); err != nil {
			return ReplayData{}, err
		}
		row, err := reader.Read()
		if errors.Is(err, io.EOF) {
			break
		}
		if err != nil {
			return ReplayData{}, err
		}
		date, areaID := row[columns["dt"]], row[columns["da_id"]]
		if (selection.Date != "" && selection.Date != date) || (selection.AreaID != "" && selection.AreaID != areaID) {
			continue
		}

		order, err := parseDemand(row, columns)
		if err != nil {
			line, _ := reader.FieldPos(0)
			return ReplayData{}, fmt.Errorf("CSV line %d: %w", line, err)
		}
		id := row[columns["courier_id"]]
		if id == "" {
			line, _ := reader.FieldPos(0)
			return ReplayData{}, fmt.Errorf("CSV line %d: missing courier_id", line)
		}
		couriers[id] = struct{}{}
		switch row[columns["is_courier_grabbed"]] {
		case "1":
			accepted[id] = struct{}{}
		case "0":
		default:
			line, _ := reader.FieldPos(0)
			return ReplayData{}, fmt.Errorf("CSV line %d: invalid is_courier_grabbed", line)
		}
		data.MatchedWaybills++
		if old, ok := orders[order.OrderID]; !ok || order.CreatedAt.Before(old.CreatedAt) {
			orders[order.OrderID] = order
		}
	}

	shops := make(map[string]struct{})
	data.Orders = make([]OrderDemand, 0, len(orders))
	for _, order := range orders {
		data.Orders = append(data.Orders, order)
		shops[order.ShopID] = struct{}{}
	}
	slices.SortFunc(data.Orders, func(a, b OrderDemand) int {
		if cmp := a.CreatedAt.Compare(b.CreatedAt); cmp != 0 {
			return cmp
		}
		return strings.Compare(a.OrderID, b.OrderID)
	})
	data.ShopIDs = sortedIDs(shops)
	data.CourierIDs = sortedIDs(couriers)
	data.AcceptedCourierIDs = sortedIDs(accepted)
	return data, nil
}

func requiredColumns(header []string) (map[string]int, error) {
	header[0] = strings.TrimPrefix(header[0], "\uFEFF")
	columns := make(map[string]int, len(header))
	for i, value := range header {
		name := strings.TrimSpace(value)
		if name == "" {
			continue
		}
		if _, exists := columns[name]; exists {
			return nil, fmt.Errorf("duplicate Meituan CSV column %q", name)
		}
		columns[name] = i
	}
	for _, name := range meituanColumns {
		if _, exists := columns[name]; !exists {
			return nil, fmt.Errorf("missing Meituan CSV column %q", name)
		}
	}
	return columns, nil
}

func parseDemand(row []string, column map[string]int) (OrderDemand, error) {
	order := OrderDemand{
		OrderID: row[column["order_id"]],
		ShopID:  row[column["poi_id"]],
		AreaID:  row[column["da_id"]],
		Date:    row[column["dt"]],
	}
	if order.OrderID == "" || order.ShopID == "" || order.AreaID == "" || order.Date == "" {
		return OrderDemand{}, errors.New("order_id, poi_id, da_id and dt are required")
	}

	seconds, err := strconv.ParseInt(row[column["platform_order_time"]], 10, 64)
	if err != nil || seconds <= 0 {
		return OrderDemand{}, errors.New("invalid platform_order_time")
	}
	order.CreatedAt = time.Unix(seconds, 0).UTC()
	for _, coordinate := range []struct {
		name  string
		value *int64
	}{
		{"sender_lng", &order.Pickup.Longitude},
		{"sender_lat", &order.Pickup.Latitude},
		{"recipient_lng", &order.Dropoff.Longitude},
		{"recipient_lat", &order.Dropoff.Latitude},
	} {
		value, err := strconv.ParseInt(row[column[coordinate.name]], 10, 64)
		if err != nil {
			return OrderDemand{}, fmt.Errorf("invalid %s: %w", coordinate.name, err)
		}
		*coordinate.value = value
	}
	return order, nil
}

func sortedIDs(set map[string]struct{}) []string {
	ids := make([]string, 0, len(set))
	for id := range set {
		ids = append(ids, id)
	}
	slices.Sort(ids)
	return ids
}

func openWaybills(filename string) (io.ReadCloser, error) {
	if !strings.EqualFold(filepath.Ext(filename), ".zip") {
		return os.Open(filename)
	}
	archive, err := zip.OpenReader(filename)
	if err != nil {
		if archive != nil {
			archive.Close()
		}
		return nil, err
	}
	for _, file := range archive.File {
		if path.Base(file.Name) == meituanWaybillCSV && !file.FileInfo().IsDir() {
			member, err := file.Open()
			if err != nil {
				archive.Close()
				return nil, err
			}
			return waybillArchive{ReadCloser: member, archive: archive}, nil
		}
	}
	archive.Close()
	return nil, fmt.Errorf("ZIP does not contain %s", meituanWaybillCSV)
}

type waybillArchive struct {
	io.ReadCloser
	archive *zip.ReadCloser
}

func (a waybillArchive) Close() error {
	return errors.Join(a.ReadCloser.Close(), a.archive.Close())
}
