package protocol

import (
	"errors"
	"fmt"
	"math"
	"strings"
)

var (
	ErrObservationRequired = errors.New("matching observation required")
	ErrGuardMismatch       = errors.New("observed state does not match action guard")
)

type actionRule struct {
	role       Role
	target     EntityKind
	orderState OrderStatus
	assignment AssignmentStatus
}

var actionRules = map[ActionKind]actionRule{
	ActionPlaceOrder:        {role: RoleCustomer, target: EntityPurchaseIntent},
	ActionInitiatePayment:   {role: RoleCustomer, target: EntityOrder, orderState: OrderPendingPayment},
	ActionCompleteCheckout:  {role: RoleCustomer, target: EntityPayment, orderState: OrderPendingPayment},
	ActionCancelUnpaidOrder: {role: RoleCustomer, target: EntityOrder, orderState: OrderPendingPayment},
	ActionConfirmReceipt:    {role: RoleCustomer, target: EntityOrder, orderState: OrderDelivered},
	ActionAcceptOrder:       {role: RoleMerchant, target: EntityOrder, orderState: OrderPendingAcceptance},
	ActionMarkFoodReady:     {role: RoleMerchant, target: EntityOrder, orderState: OrderAccepted},
	ActionGoOnline:          {role: RoleCourier},
	ActionReportLocation:    {role: RoleCourier},
	ActionGoOffline:         {role: RoleCourier},
	ActionAcceptAssignment:  {role: RoleCourier, target: EntityDelivery, assignment: AssignmentOffered},
	ActionDeclineAssignment: {role: RoleCourier, target: EntityDelivery, assignment: AssignmentOffered},
	ActionPickUp:            {role: RoleCourier, target: EntityDelivery, orderState: OrderReadyForPickup, assignment: AssignmentAccepted},
	ActionDeliver:           {role: RoleCourier, target: EntityDelivery, orderState: OrderDelivering, assignment: AssignmentAccepted},
}

// Validate checks the actor, target, input, and preconditions of an intent.
func (a Action) Validate() error {
	if strings.TrimSpace(a.ID) == "" || strings.TrimSpace(a.RunID) == "" || strings.TrimSpace(a.TriggerID) == "" || a.DueAt.IsZero() {
		return errors.New("action ID, run ID, trigger ID, and due time are required")
	}
	if !a.ExpiresAt.IsZero() && !a.ExpiresAt.After(a.DueAt) {
		return errors.New("action expiry must be after due time")
	}

	rule, ok := actionRules[a.Kind]
	if !ok {
		return fmt.Errorf("unknown action %q", a.Kind)
	}
	if a.Actor.Role != rule.role || strings.TrimSpace(a.Actor.ID) == "" {
		return fmt.Errorf("%s requires a %s actor", a.Kind, rule.role)
	}
	if a.Target.Kind != rule.target || (rule.target != "") != (strings.TrimSpace(a.Target.ID) != "") {
		return fmt.Errorf("invalid target for %s", a.Kind)
	}
	if a.Guard.OrderStatus != rule.orderState || a.Guard.AssignmentStatus != rule.assignment {
		return fmt.Errorf("invalid state guard for %s", a.Kind)
	}
	needsRelatedOrder := rule.orderState != "" && rule.target != EntityOrder
	if needsRelatedOrder != (strings.TrimSpace(a.Guard.OrderID) != "") ||
		(rule.assignment != "") != (strings.TrimSpace(a.Guard.AssignmentID) != "") {
		return fmt.Errorf("invalid guard references for %s", a.Kind)
	}
	if rule.target == "" && a.Guard.TargetVersion != nil {
		return errors.New("target version requires a target entity")
	}

	if (a.Kind == ActionPlaceOrder) != (a.Input.PlaceOrder != nil) ||
		(a.Kind == ActionReportLocation) != (a.Input.Position != nil) {
		return fmt.Errorf("invalid input for %s", a.Kind)
	}
	if order := a.Input.PlaceOrder; order != nil {
		if strings.TrimSpace(order.ShopID) == "" || strings.TrimSpace(order.AddressID) == "" || len(order.Items) == 0 {
			return errors.New("order input requires a shop, address, and items")
		}
		for _, item := range order.Items {
			if strings.TrimSpace(item.ProductID) == "" || item.Quantity < 1 {
				return errors.New("order items require a product and positive quantity")
			}
		}
	}
	if pos := a.Input.Position; pos != nil {
		if pos.SampledAt.IsZero() || math.IsNaN(pos.Latitude) || math.IsNaN(pos.Longitude) ||
			math.Abs(pos.Latitude) > 90 || math.Abs(pos.Longitude) > 180 {
			return errors.New("invalid location sample")
		}
	}
	return nil
}

// CheckGuard checks the latest role-scoped observations supplied by the caller.
// target describes Action.Target. relatedOrder is used for actions whose target
// is a payment or delivery but whose guard also requires the linked order.
func (a Action) CheckGuard(target, relatedOrder *Observation) error {
	if err := a.Validate(); err != nil {
		return err
	}

	if a.Guard.OrderStatus != "" {
		orderRef := a.Target
		order := target
		if a.Guard.OrderID != "" {
			orderRef = EntityRef{Kind: EntityOrder, ID: a.Guard.OrderID}
			order = relatedOrder
		}
		if !a.matches(order, orderRef) || order.Snapshot.Order == nil {
			return fmt.Errorf("%w: order %s", ErrObservationRequired, orderRef.ID)
		}
		if order.Snapshot.Order.Status != a.Guard.OrderStatus {
			return fmt.Errorf("%w: order %s", ErrGuardMismatch, orderRef.ID)
		}
	}

	checkTarget := a.Guard.TargetVersion != nil || a.Guard.AssignmentID != "" || a.Kind == ActionCompleteCheckout
	if !checkTarget {
		return nil
	}
	if !a.matches(target, a.Target) {
		return fmt.Errorf("%w: %s %s", ErrObservationRequired, a.Target.Kind, a.Target.ID)
	}
	if a.Guard.TargetVersion != nil {
		if target.Version == nil {
			return fmt.Errorf("%w: target version", ErrObservationRequired)
		}
		if *target.Version != *a.Guard.TargetVersion {
			return fmt.Errorf("%w: target version", ErrGuardMismatch)
		}
	}
	if a.Kind == ActionCompleteCheckout {
		payment := target.Snapshot.Payment
		if payment == nil {
			return fmt.Errorf("%w: payment %s", ErrObservationRequired, a.Target.ID)
		}
		if payment.OrderID != a.Guard.OrderID || payment.Status != PaymentPending {
			return fmt.Errorf("%w: payment %s", ErrGuardMismatch, a.Target.ID)
		}
	}
	if a.Guard.AssignmentID != "" {
		delivery := target.Snapshot.Delivery
		if delivery == nil {
			return fmt.Errorf("%w: delivery %s", ErrObservationRequired, a.Target.ID)
		}
		if delivery.AssignmentID != a.Guard.AssignmentID || delivery.AssignmentStatus != a.Guard.AssignmentStatus ||
			(a.Guard.OrderID != "" && delivery.OrderID != a.Guard.OrderID) {
			return fmt.Errorf("%w: delivery %s assignment", ErrGuardMismatch, a.Target.ID)
		}
	}
	return nil
}

func (a Action) matches(o *Observation, entity EntityRef) bool {
	return o != nil && o.RunID == a.RunID && o.Actor == a.Actor && o.Entity == entity
}
