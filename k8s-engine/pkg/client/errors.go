package client

import (
	"errors"
	"strings"

	apierrors "k8s.io/apimachinery/pkg/api/errors"
	utilexec "k8s.io/client-go/util/exec"
)

// ErrorReason returns the reason the API server gave for refusing a request, such as
// "NotFound", "Conflict" or "Forbidden", so callers need not search the message for it. It
// is empty when the server gave none, as when it was never reached.
func ErrorReason(err error) string {
	return string(apierrors.ReasonForError(err))
}

// isCommandNotFound reports whether an exec failed because the container cannot run the
// command. Runtimes say so with the exit codes a shell uses, 126 (cannot be run) and 127
// (not found), or only in the text when the process never started.
func isCommandNotFound(err error) bool {
	var exit utilexec.ExitError
	if errors.As(err, &exit) {
		return exit.ExitStatus() == 126 || exit.ExitStatus() == 127
	}
	message := strings.ToLower(err.Error())
	for _, marker := range []string{
		"executable file not found",
		"no such file",
		"oci runtime exec failed",
	} {
		if strings.Contains(message, marker) {
			return true
		}
	}
	return false
}
