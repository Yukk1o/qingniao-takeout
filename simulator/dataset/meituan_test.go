package dataset

import (
	"archive/zip"
	"context"
	"errors"
	"io"
	"os"
	"path/filepath"
	"reflect"
	"strings"
	"testing"
	"time"
)

const sampleWaybills = "\uFEFF,dt,da_id,order_id,poi_id,courier_id,is_courier_grabbed,platform_order_time,sender_lng,sender_lat,recipient_lng,recipient_lat\n" +
	"0,20221017,0,20,0,0,1,1665936050,174579111,45862631,174600135,45852786\n" +
	"1,20221017,0,20,0,9,0,1665936040,174579111,45862631,174600135,45852786\n" +
	"2,20221017,0,11,3,8,1,1665936040,174579200,45862650,174600222,45852900\n" +
	"3,20221017,1,21,7,7,1,1665936030,174579200,45862633,174600200,45852787\n" +
	"4,20221018,0,22,9,6,1,1666022410,174579300,45862637,174600300,45852789\n"

func TestLoadMeituanCSVAndZIP(t *testing.T) {
	dir := t.TempDir()
	csvPath := filepath.Join(dir, meituanWaybillCSV)
	if err := os.WriteFile(csvPath, []byte(sampleWaybills), 0600); err != nil {
		t.Fatal(err)
	}

	zipPath := filepath.Join(dir, meituanWaybillCSV+".zip")
	file, err := os.Create(zipPath)
	if err != nil {
		t.Fatal(err)
	}
	writer := zip.NewWriter(file)
	member, err := writer.Create(meituanWaybillCSV)
	if err != nil {
		t.Fatal(err)
	}
	if _, err := io.WriteString(member, sampleWaybills); err != nil {
		t.Fatal(err)
	}
	if err := errors.Join(writer.Close(), file.Close()); err != nil {
		t.Fatal(err)
	}

	selection := Selection{Date: "20221017", AreaID: "0"}
	for _, filename := range []string{csvPath, zipPath} {
		t.Run(filepath.Ext(filename), func(t *testing.T) {
			data, err := LoadMeituan(context.Background(), filename, selection)
			if err != nil {
				t.Fatal(err)
			}
			if data.MatchedWaybills != 3 || len(data.Orders) != 2 {
				t.Fatalf("want 3 matched waybills and 2 unique orders, got %+v", data)
			}
			if data.Orders[0].OrderID != "11" || data.Orders[1].OrderID != "20" ||
				!data.Orders[1].CreatedAt.Equal(time.Unix(1665936040, 0)) {
				t.Fatalf("unexpected demand order: %+v", data.Orders)
			}
			if data.Orders[1].Pickup.Longitude != 174579111 || data.Orders[1].Dropoff.Latitude != 45852786 {
				t.Fatalf("source coordinates changed: %+v", data.Orders[1])
			}
			if !reflect.DeepEqual(data.ShopIDs, []string{"0", "3"}) ||
				!reflect.DeepEqual(data.CourierIDs, []string{"0", "8", "9"}) ||
				!reflect.DeepEqual(data.AcceptedCourierIDs, []string{"0", "8"}) {
				t.Fatalf("unexpected shops or accepted couriers: %+v", data)
			}
		})
	}
}

func TestInvalidDatasetReturnsContext(t *testing.T) {
	for _, test := range []struct{ name, csv, want string }{
		{"missing header", "dt,da_id,order_id\n", "missing Meituan CSV column"},
		{"bad order time", strings.Replace(sampleWaybills, "1665936050", "bad", 1), "CSV line 2: invalid platform_order_time"},
		{"short row", strings.TrimSuffix(sampleWaybills, "\n") + "\n1,20221017\n", "wrong number of fields"},
	} {
		t.Run(test.name, func(t *testing.T) {
			file := filepath.Join(t.TempDir(), "invalid.csv")
			if err := os.WriteFile(file, []byte(test.csv), 0600); err != nil {
				t.Fatal(err)
			}
			_, err := LoadMeituan(context.Background(), file, Selection{})
			if err == nil || !strings.Contains(err.Error(), test.want) {
				t.Fatalf("got %v, want error containing %q", err, test.want)
			}
		})
	}
}
