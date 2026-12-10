package simulator

import (
	"context"

	"github.com/Yukk1o/qingniao-takeout/simulator/protocol"
)

// ActionExecutor uses the test identity associated with the action's run and
// actor. An uncertain external result is returned as protocol.ResultUnknown.
type ActionExecutor interface {
	Execute(ctx context.Context, attempt protocol.ActionAttempt) protocol.Outcome
}

// ObservationReader reads the latest facts visible to one simulated actor.
// A zero entity asks for the actor's current business view.
type ObservationReader interface {
	Observe(ctx context.Context, runID string, actor protocol.ActorRef, entity protocol.EntityRef) ([]protocol.Observation, error)
}

type VerificationStatus string

const (
	VerificationApplied    VerificationStatus = "APPLIED"
	VerificationNotApplied VerificationStatus = "NOT_APPLIED"
	VerificationUnknown    VerificationStatus = "UNKNOWN"
)

// VerificationNotApplied requires positive evidence that reusing the action
// cannot duplicate an external effect.
type Verification struct {
	Status       VerificationStatus
	Outcome      *protocol.Outcome
	Observations []protocol.Observation
}

type ActionVerifier interface {
	Verify(ctx context.Context, attempt protocol.ActionAttempt) (Verification, error)
}
