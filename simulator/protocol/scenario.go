// Package protocol defines the records exchanged by the simulator.
package protocol

import "time"

type Role string

const (
	RoleCustomer Role = "CUSTOMER"
	RoleMerchant Role = "MERCHANT"
	RoleCourier  Role = "COURIER"
)

// ActorRef identifies a simulated participant within a run.
type ActorRef struct {
	Role Role
	ID   string
}

type EntityKind string

const (
	EntityPurchaseIntent EntityKind = "PURCHASE_INTENT"
	EntityOrder          EntityKind = "ORDER"
	EntityPayment        EntityKind = "PAYMENT"
	EntityDelivery       EntityKind = "DELIVERY"
)

type EntityRef struct {
	Kind EntityKind
	ID   string
}

type ClockMode string

const (
	ClockVirtual  ClockMode = "VIRTUAL"
	ClockRealtime ClockMode = "REALTIME"
)

type RunStatus string

const (
	RunCreated   RunStatus = "CREATED"
	RunRunning   RunStatus = "RUNNING"
	RunDraining  RunStatus = "DRAINING"
	RunCompleted RunStatus = "COMPLETED"
	RunFailed    RunStatus = "FAILED"
)

type ScenarioRef struct {
	Key      string
	Revision uint64
}

type Capability string

const CapabilityDeclineAssignment Capability = "DECLINE_ASSIGNMENT"

type ScenarioSpec struct {
	Ref             ScenarioRef
	ProtocolVersion uint32
	Seed            int64
	Timezone        string
	ClockMode       ClockMode
	Duration        time.Duration
	DrainTimeout    time.Duration
	WorldRef        string
	Profiles        RoleProfiles
	Capabilities    []Capability
}

// Run pins the scenario, target environment, and time of one execution.
type Run struct {
	ID             string
	Scenario       ScenarioRef
	TargetRef      string
	StartedAt      time.Time
	SimulationTime time.Time
	Status         RunStatus
}

// DailyWindow is a half-open interval in local minutes since midnight.
// A window spanning midnight is represented by two intervals.
type DailyWindow struct {
	StartMinute int
	EndMinute   int
}

type DemandWindow struct {
	Window            DailyWindow
	AreaID            string
	ArrivalsPerMinute float64
}

type RoleProfiles struct {
	Customer CustomerProfile
	Merchant MerchantProfile
	Courier  CourierProfile
}

type CustomerProfile struct {
	Demand      []DemandWindow
	PaymentWait time.Duration
	ReceiptWait time.Duration
	// Probabilities are in [0, 1].
	PayProbability     float64
	ConfirmProbability float64
}

type MerchantProfile struct {
	BusinessHours []DailyWindow
	KitchenSlots  int
	PrepTime      time.Duration
}

type CourierProfile struct {
	Shifts            []DailyWindow
	LocationInterval  time.Duration
	Capacity          int
	AcceptProbability float64
}
