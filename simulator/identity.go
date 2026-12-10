package simulator

import (
	"context"
	"errors"
	"fmt"
	"strings"

	"github.com/Yukk1o/qingniao-takeout/simulator/protocol"
)

// ActorSeed requests test permissions and optional mock funds before the run.
// MockOpeningBalance applies to customer actors; nil leaves the mock wallet unset.
type ActorSeed struct {
	Actor              protocol.ActorRef
	ShopID             string
	MockOpeningBalance *protocol.Money
}

// Validate checks a proposed account and its optional mock opening balance.
func (s ActorSeed) Validate() error {
	if strings.TrimSpace(s.Actor.ID) == "" {
		return errors.New("actor ID is required")
	}
	switch s.Actor.Role {
	case protocol.RoleCustomer, protocol.RoleMerchant, protocol.RoleCourier:
	default:
		return fmt.Errorf("unknown role %q", s.Actor.Role)
	}
	if (s.Actor.Role == protocol.RoleMerchant) != (strings.TrimSpace(s.ShopID) != "") {
		return errors.New("shop is required for merchant accounts only")
	}
	if s.MockOpeningBalance == nil {
		return nil
	}
	if s.Actor.Role != protocol.RoleCustomer {
		return errors.New("a mock wallet requires a customer account")
	}
	balance := s.MockOpeningBalance
	if balance.Currency != "CNY" || balance.MinorUnits < 0 {
		return errors.New("mock opening balance requires CNY and a nonnegative amount")
	}
	return nil
}

// ActorBinding maps a simulated actor to its account in the target environment.
// ShopID is set for a merchant actor. CredentialRef references credentials
// resolved by the platform adapter and never contains a password or token.
type ActorBinding struct {
	RunID         string
	Actor         protocol.ActorRef
	AccountID     string
	SubjectID     string
	ShopID        string
	CredentialRef string
	MockPayerRef  string
}

// AccountProvisioner creates or assigns isolated test accounts and their
// permissions before a run starts. Preparations using mock funds delegate
// wallet creation to the test payment provider. Repeating preparation for a
// run and actor reuses the same binding and never credits the wallet twice.
type AccountProvisioner interface {
	PrepareAccounts(ctx context.Context, run protocol.Run, actors []ActorSeed) ([]ActorBinding, error)
}

// IdentityDirectory is the runtime lookup used by platform adapters.
type IdentityDirectory interface {
	ResolveActor(ctx context.Context, runID string, actor protocol.ActorRef) (ActorBinding, error)
}
