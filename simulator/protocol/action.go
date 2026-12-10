package protocol

import "time"

type ActionKind string

const (
	ActionPlaceOrder        ActionKind = "PLACE_ORDER"
	ActionInitiatePayment   ActionKind = "INITIATE_PAYMENT"
	ActionCompleteCheckout  ActionKind = "COMPLETE_CHECKOUT"
	ActionCancelUnpaidOrder ActionKind = "CANCEL_UNPAID_ORDER"
	ActionConfirmReceipt    ActionKind = "CONFIRM_RECEIPT"
	ActionAcceptOrder       ActionKind = "ACCEPT_ORDER"
	ActionMarkFoodReady     ActionKind = "MARK_FOOD_READY"
	ActionGoOnline          ActionKind = "GO_ONLINE"
	ActionReportLocation    ActionKind = "REPORT_LOCATION"
	ActionGoOffline         ActionKind = "GO_OFFLINE"
	ActionAcceptAssignment  ActionKind = "ACCEPT_ASSIGNMENT"
	ActionDeclineAssignment ActionKind = "DECLINE_ASSIGNMENT"
	ActionPickUp            ActionKind = "PICK_UP"
	ActionDeliver           ActionKind = "DELIVER"
)

// Action.ID is stable within RunID across attempts of the same intent.
// A zero ExpiresAt means the action has no time-based expiry.
type Action struct {
	ID        string
	RunID     string
	Actor     ActorRef
	Kind      ActionKind
	Target    EntityRef
	DueAt     time.Time
	ExpiresAt time.Time
	TriggerID string
	Guard     Guard
	Input     ActionInput
}

// Guard describes the requirements to recheck against an observation.
type Guard struct {
	OrderID          string
	OrderStatus      OrderStatus
	AssignmentID     string
	AssignmentStatus AssignmentStatus
	TargetVersion    *uint64
}

// ActionInput carries additional inputs for the matching action kind.
type ActionInput struct {
	PlaceOrder *PlaceOrderInput
	Position   *PositionSample
}

// Money stores an amount in the minor units of its currency, such as fen for CNY.
type Money struct {
	Currency   string
	MinorUnits int64
}

type PlaceOrderInput struct {
	ShopID    string
	AddressID string
	Items     []OrderItem
}

type OrderItem struct {
	ProductID string
	Quantity  int
}

type PositionSample struct {
	Longitude float64
	Latitude  float64
	SampledAt time.Time
}

type ActionAttempt struct {
	Action Action
	Number uint32
}

type ActionResult string

const (
	ResultAcknowledged    ActionResult = "ACKNOWLEDGED"
	ResultRejected        ActionResult = "REJECTED"
	ResultRetryableFailed ActionResult = "RETRYABLE_FAILURE"
	ResultUnknown         ActionResult = "UNKNOWN"
	ResultSkipped         ActionResult = "SKIPPED"
)

// Outcome records the result of one execution attempt. Acknowledgement
// and confirmation of a business state are represented independently.
type Outcome struct {
	RunID      string
	ActionID   string
	AttemptNo  uint32
	Result     ActionResult
	RecordedAt time.Time
	ReasonCode string
	Entities   []EntityRef
}
