package argocd

import (
	"crypto/sha256"
	"crypto/tls"
	"crypto/x509"
	"errors"
	"fmt"
	"net/http"
	"reflect"
	"strings"

	"github.com/argoproj/argo-cd/v3/pkg/apiclient"
	httputil "github.com/argoproj/argo-cd/v3/util/http"
)

var (
	errCertificateChanged = errors.New("the server's certificate is not the one you trusted; sign in again to check it")
	errCannotPin          = errors.New("this version of the Argo CD client cannot be held to a trusted certificate")
)

// fingerprint is the certificate's SHA-256, written the way browsers and openssl show it.
func fingerprint(certificate *x509.Certificate) string {
	sum := sha256.Sum256(certificate.Raw)
	return strings.ReplaceAll(fmt.Sprintf("% X", sum[:]), " ", ":")
}

// untrustedCertificate gives the fingerprint of the certificate err is about, or an empty string
// when it is about something else.
func untrustedCertificate(err error) string {
	var refused *tls.CertificateVerificationError
	if errors.As(err, &refused) && len(refused.UnverifiedCertificates) > 0 {
		return fingerprint(refused.UnverifiedCertificates[0])
	}
	return ""
}

// trust makes a transport accept the certificate with the given fingerprint. Any other has to pass
// the usual checks, as the one of an identity provider on another host does.
func trust(transport http.RoundTripper, trusted string) error {
	switch t := transport.(type) {
	case *httputil.TransportWithHeader:
		return trust(t.RoundTripper, trusted)
	case *http.Transport:
		if t.TLSClientConfig == nil {
			return errCannotPin
		}
		// Turns off only the built-in check, which VerifyConnection makes instead.
		t.TLSClientConfig.InsecureSkipVerify = true
		t.TLSClientConfig.VerifyConnection = func(state tls.ConnectionState) error {
			return verify(state, trusted)
		}
		return nil
	default:
		return errCannotPin
	}
}

func verify(state tls.ConnectionState, trusted string) error {
	leaf := state.PeerCertificates[0]
	if fingerprint(leaf) == trusted {
		return nil
	}
	// The name is empty for an IP address, and Verify would then not check whose certificate it is.
	if state.ServerName != "" {
		intermediates := x509.NewCertPool()
		for _, certificate := range state.PeerCertificates[1:] {
			intermediates.AddCert(certificate)
		}
		if _, invalid := leaf.Verify(x509.VerifyOptions{DNSName: state.ServerName, Intermediates: intermediates}); invalid == nil {
			return nil
		}
	}
	return &tls.CertificateVerificationError{UnverifiedCertificates: state.PeerCertificates, Err: errCertificateChanged}
}

// trustInCalls does the same for the client's gRPC-Web calls.
//
// shortcut: reads a private field, since the API client offers no way to set its TLS up; use an
// option once it has one. If the field is gone this fails, so nothing is ever sent unchecked.
func trustInCalls(api apiclient.Client, trusted string) error {
	value := reflect.ValueOf(api)
	if value.Kind() != reflect.Pointer || value.Elem().Kind() != reflect.Struct {
		return errCannotPin
	}
	field := value.Elem().FieldByName("httpClient")
	if !field.IsValid() || field.Type() != reflect.TypeFor[*http.Client]() || field.IsNil() {
		return errCannotPin
	}
	return trust((*http.Client)(field.UnsafePointer()).Transport, trusted)
}
