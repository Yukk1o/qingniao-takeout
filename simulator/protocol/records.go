package protocol

import "time"

type TriggerKind string

const (
	TriggerPurchaseOpportunity TriggerKind = "PURCHASE_OPPORTUNITY"
	TriggerPaymentDue          TriggerKind = "PAYMENT_DUE"
	TriggerReceiptDue          TriggerKind = "RECEIPT_DUE"
	TriggerPrepDue             TriggerKind = "PREP_DUE"
	TriggerShiftStarted        TriggerKind = "SHIFT_STARTED"
	TriggerShiftEnded          TriggerKind = "SHIFT_ENDED"
	TriggerLocationDue         TriggerKind = "LOCATION_DUE"
	TriggerArrivedAtStore      TriggerKind = "ARRIVED_AT_STORE"
	TriggerDeliveryDue         TriggerKind = "DELIVERY_DUE"
	TriggerObservationReceived TriggerKind = "OBSERVATION_RECEIVED"
)

type Trigger struct {
	ID            string
	RunID         string
	Kind          TriggerKind
	Actor         ActorRef
	Target        EntityRef
	ScheduledAt   time.Time
	ObservationID string
}

// Observation is a role-scoped platform fact or snapshot. Version, when
// available, is monotonic for the observed entity.
type Observation struct {
	ID         string
	RunID      string
	Actor      ActorRef
	Entity     EntityRef
	Version    *uint64
	ObservedAt time.Time
	OccurredAt *time.Time
	Snapshot   Snapshot
}

// Snapshot carries the projection matching Observation.Entity.Kind.
type Snapshot struct {
	Order    *OrderSnapshot
	Payment  *PaymentSnapshot
	Delivery *DeliverySnapshot
}

// OrderStatus matches the platform order state machine.
type OrderStatus string

const (
	OrderPendingPayment    OrderStatus = "PENDING_PAYMENT"
	OrderPendingAcceptance OrderStatus = "PENDING_ACCEPTANCE"
	OrderAccepted          OrderStatus = "ACCEPTED"
	OrderReadyForPickup    OrderStatus = "READY_FOR_PICKUP"
	OrderDelivering        OrderStatus = "DELIVERING"
	OrderDelivered         OrderStatus = "DELIVERED"
	OrderCompleted         OrderStatus = "COMPLETED"
	OrderCancelled         OrderStatus = "CANCELLED"
)

type OrderSnapshot struct {
	CustomerID string
	ShopID     string
	Status     OrderStatus
}

type PaymentStatus string

const (
	PaymentPending   PaymentStatus = "PENDING"
	PaymentConfirmed PaymentStatus = "CONFIRMED"
	PaymentClosed    PaymentStatus = "CLOSED"
)

type PaymentSnapshot struct {
	OrderID string
	Status  PaymentStatus
	Amount  Money
}

// AssignmentStatus is the projection used by the simulator.
type AssignmentStatus string

const (
	AssignmentOffered  AssignmentStatus = "OFFERED"
	AssignmentAccepted AssignmentStatus = "ACCEPTED"
	AssignmentRevoked  AssignmentStatus = "REVOKED"
)

type DeliverySnapshot struct {
	OrderID          string
	AssignmentID     string
	CourierID        string
	AssignmentStatus AssignmentStatus
}

type ActorState struct {
	RunID          string
	Actor          ActorRef
	Revision       uint64
	NextTriggerIDs []string
	// Exactly one of these role states is present and matches Actor.Role.
	Customer *CustomerState
	Merchant *MerchantState
	Courier  *CourierState
}

type CustomerState struct {
	Purchases []Purchase
}

type Purchase struct {
	IntentID string
	OrderID  string
}

type MerchantState struct {
	ShopID       string
	KitchenQueue []string
	ActivePrep   []PrepTask
}

type PrepTask struct {
	OrderID string
	ReadyAt time.Time
}

type CourierState struct {
	Online       bool
	LastPosition *PositionSample
	Assignments  []AssignmentPlan
}

type AssignmentPlan struct {
	DeliveryID   string
	AssignmentID string
	ArrivesAt    time.Time
	DeliversAt   time.Time
}
