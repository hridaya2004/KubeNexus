package argocd

import (
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
)

// ErrorReason returns why the server refused a request, in the words package client uses for
// Kubernetes: "Unauthorized", "Forbidden" or "NotFound". It is empty for anything else, as when
// the server was never reached.
func ErrorReason(err error) string {
	switch status.Code(err) {
	case codes.Unauthenticated:
		return "Unauthorized"
	case codes.PermissionDenied:
		return "Forbidden"
	case codes.NotFound:
		return "NotFound"
	default:
		return ""
	}
}

// serverError reads as the server's own words, without the "rpc error: code = ..." around them.
type serverError struct{ status *status.Status }

func (e *serverError) Error() string { return e.status.Message() }

// GRPCStatus keeps the code within reach of ErrorReason.
func (e *serverError) GRPCStatus() *status.Status { return e.status }

// readable strips gRPC's wording from an error the server sent and leaves any other as it is.
func readable(err error) error {
	if refused, ok := status.FromError(err); ok && err != nil {
		return &serverError{status: refused}
	}
	return err
}
