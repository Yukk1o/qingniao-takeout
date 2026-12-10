// Package simulator defines the roles and external boundaries of the simulator.
package simulator

import (
	"context"
	"time"

	"github.com/Yukk1o/qingniao-takeout/simulator/protocol"
)

// DecisionInput is scoped to one actor. Now comes from the run's clock.
type DecisionInput struct {
	Now          time.Time
	Scenario     protocol.ScenarioSpec
	State        protocol.ActorState
	Trigger      protocol.Trigger
	Observations []protocol.Observation
	Outcomes     []protocol.Outcome
}

// Decision can be committed with the actor revision supplied in DecisionInput.
// The runner records state and generated work together.
type Decision struct {
	NextState protocol.ActorState
	Actions   []protocol.Action
	Triggers  []protocol.Trigger
}

// RoleBehavior is a deterministic policy for one participant role.
// Decide derives plans from its input; the runner executes them separately.
type RoleBehavior interface {
	Role() protocol.Role
	Decide(input DecisionInput) (Decision, error)
}

// Clock supplies the execution time for both virtual and real-time runs.
type Clock interface {
	Now() time.Time
	WaitUntil(ctx context.Context, due time.Time) error
}
