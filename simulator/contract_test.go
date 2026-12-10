package simulator_test

import (
	"errors"
	"testing"
	"time"

	"github.com/Yukk1o/qingniao-takeout/simulator"
	p "github.com/Yukk1o/qingniao-takeout/simulator/protocol"
)

func TestThreeRoleProtocol(t *testing.T) {
	now := time.Date(2026, time.December, 10, 4, 0, 0, 0, time.UTC)
	buyer := p.ActorRef{Role: p.RoleCustomer, ID: "buyer-1"}
	merchant := p.ActorRef{Role: p.RoleMerchant, ID: "kitchen-1"}
	courier := p.ActorRef{Role: p.RoleCourier, ID: "courier-1"}
	order := p.EntityRef{Kind: p.EntityOrder, ID: "order-1"}
	payment := p.EntityRef{Kind: p.EntityPayment, ID: "payment-1"}
	delivery := p.EntityRef{Kind: p.EntityDelivery, ID: "delivery-1"}

	orderSnapshot := func(actor p.ActorRef, status p.OrderStatus) *p.Observation {
		return &p.Observation{RunID: "lunch", Actor: actor, Entity: order,
			Snapshot: p.Snapshot{Order: &p.OrderSnapshot{Status: status}}}
	}
	deliverySnapshot := func(id string, status p.AssignmentStatus) *p.Observation {
		return &p.Observation{RunID: "lunch", Actor: courier, Entity: delivery,
			Snapshot: p.Snapshot{Delivery: &p.DeliverySnapshot{OrderID: order.ID, AssignmentID: id, AssignmentStatus: status}}}
	}
	pendingPayment := &p.Observation{RunID: "lunch", Actor: buyer, Entity: payment,
		Snapshot: p.Snapshot{Payment: &p.PaymentSnapshot{OrderID: order.ID, Status: p.PaymentPending}}}
	offered := deliverySnapshot("assignment-1", p.AssignmentOffered)
	accepted := deliverySnapshot("assignment-1", p.AssignmentAccepted)

	steps := []struct {
		kind     p.ActionKind
		actor    p.ActorRef
		target   p.EntityRef
		input    p.ActionInput
		guard    p.Guard
		snapshot *p.Observation
		order    *p.Observation
	}{
		{kind: p.ActionPlaceOrder, actor: buyer, target: p.EntityRef{Kind: p.EntityPurchaseIntent, ID: "intent-1"},
			input: p.ActionInput{PlaceOrder: &p.PlaceOrderInput{ShopID: "shop-1", AddressID: "address-1",
				Items: []p.OrderItem{{ProductID: "dish-1", Quantity: 1}}}}},
		{kind: p.ActionInitiatePayment, actor: buyer, target: order,
			guard: p.Guard{OrderStatus: p.OrderPendingPayment}, snapshot: orderSnapshot(buyer, p.OrderPendingPayment)},
		{kind: p.ActionCompleteCheckout, actor: buyer, target: payment, snapshot: pendingPayment,
			guard: p.Guard{OrderID: order.ID, OrderStatus: p.OrderPendingPayment}, order: orderSnapshot(buyer, p.OrderPendingPayment)},
		{kind: p.ActionAcceptOrder, actor: merchant, target: order,
			guard: p.Guard{OrderStatus: p.OrderPendingAcceptance}, snapshot: orderSnapshot(merchant, p.OrderPendingAcceptance)},
		{kind: p.ActionMarkFoodReady, actor: merchant, target: order,
			guard: p.Guard{OrderStatus: p.OrderAccepted}, snapshot: orderSnapshot(merchant, p.OrderAccepted)},
		{kind: p.ActionAcceptAssignment, actor: courier, target: delivery, snapshot: offered,
			guard: p.Guard{AssignmentID: "assignment-1", AssignmentStatus: p.AssignmentOffered}},
		{kind: p.ActionPickUp, actor: courier, target: delivery, snapshot: accepted,
			guard: p.Guard{OrderID: order.ID, OrderStatus: p.OrderReadyForPickup, AssignmentID: "assignment-1", AssignmentStatus: p.AssignmentAccepted},
			order: orderSnapshot(courier, p.OrderReadyForPickup)},
		{kind: p.ActionDeliver, actor: courier, target: delivery, snapshot: accepted,
			guard: p.Guard{OrderID: order.ID, OrderStatus: p.OrderDelivering, AssignmentID: "assignment-1", AssignmentStatus: p.AssignmentAccepted},
			order: orderSnapshot(courier, p.OrderDelivering)},
		{kind: p.ActionConfirmReceipt, actor: buyer, target: order,
			guard: p.Guard{OrderStatus: p.OrderDelivered}, snapshot: orderSnapshot(buyer, p.OrderDelivered)},
	}
	for _, step := range steps {
		t.Run(string(step.kind), func(t *testing.T) {
			action := p.Action{ID: string(step.kind), RunID: "lunch", Actor: step.actor, Kind: step.kind,
				Target: step.target, DueAt: now, TriggerID: "trigger-" + string(step.kind), Guard: step.guard, Input: step.input}
			if err := action.CheckGuard(step.snapshot, step.order); err != nil {
				t.Fatal(err)
			}

			switch action.Kind {
			case p.ActionAcceptOrder:
				if err := action.CheckGuard(orderSnapshot(merchant, p.OrderPendingPayment), nil); !errors.Is(err, p.ErrGuardMismatch) {
					t.Fatalf("accept unpaid order: got %v", err)
				}
				action.Actor = buyer
				if err := action.Validate(); err == nil {
					t.Fatal("customer can issue a merchant action")
				}
			case p.ActionPickUp:
				if err := action.CheckGuard(deliverySnapshot("assignment-2", p.AssignmentAccepted), step.order); !errors.Is(err, p.ErrGuardMismatch) {
					t.Fatalf("pick up stale assignment: got %v", err)
				}
				if err := action.CheckGuard(step.snapshot, nil); !errors.Is(err, p.ErrObservationRequired) {
					t.Fatalf("pick up without order observation: got %v", err)
				}
			}
		})
	}
}

func TestActorSeedValidation(t *testing.T) {
	wallet := p.Money{Currency: "CNY", MinorUnits: 10000}
	customer := p.ActorRef{Role: p.RoleCustomer, ID: "buyer-1"}
	merchant := p.ActorRef{Role: p.RoleMerchant, ID: "merchant-1"}
	courier := p.ActorRef{Role: p.RoleCourier, ID: "courier-1"}
	cases := []struct {
		name  string
		seed  simulator.ActorSeed
		valid bool
	}{
		{"customer wallet", simulator.ActorSeed{Actor: customer, MockOpeningBalance: &wallet}, true},
		{"zero balance", simulator.ActorSeed{Actor: customer, MockOpeningBalance: &p.Money{Currency: "CNY"}}, true},
		{"negative balance", simulator.ActorSeed{Actor: customer, MockOpeningBalance: &p.Money{Currency: "CNY", MinorUnits: -1}}, false},
		{"unsupported currency", simulator.ActorSeed{Actor: customer, MockOpeningBalance: &p.Money{Currency: "USD", MinorUnits: 1}}, false},
		{"merchant with shop", simulator.ActorSeed{Actor: merchant, ShopID: "shop-1"}, true},
		{"merchant without shop", simulator.ActorSeed{Actor: merchant}, false},
		{"courier wallet", simulator.ActorSeed{Actor: courier, MockOpeningBalance: &wallet}, false},
	}
	for _, c := range cases {
		t.Run(c.name, func(t *testing.T) {
			if err := c.seed.Validate(); (err == nil) != c.valid {
				t.Fatalf("Validate() = %v, want valid = %v", err, c.valid)
			}
		})
	}
}
