package client

import (
	"testing"
	"time"

	"k8s.io/client-go/rest"
)

func TestNewClient_RejectsUnusableKubeconfig(t *testing.T) {
	for _, kubeconfig := range []string{"", "not valid yaml"} {
		if _, err := NewClient(kubeconfig); err == nil {
			t.Errorf("NewClient(%q) error = nil, want a refusal", kubeconfig)
		}
	}
}

// newClientFromConfig must produce both a typed and a dynamic client. Resource
// reads go through the dynamic one, so a nil there would surface only at runtime
// on device.
func TestNewClientFromConfig_BuildsBothClients(t *testing.T) {
	config := &rest.Config{Host: "http://localhost:8080"}

	c, err := newClientFromConfig(config, 15*time.Second)
	if err != nil {
		t.Fatalf("newClientFromConfig() error = %v", err)
	}

	if c.clientset == nil {
		t.Error("clientset is nil")
	}
	if c.streamingClientset == nil {
		t.Error("streamingClientset is nil, log streaming would fail on device")
	}
	if c.dynamic == nil {
		t.Error("dynamic client is nil, generic resource methods would fail on device")
	}
	if c.timeout != 15*time.Second {
		t.Errorf("timeout = %v, want 15s", c.timeout)
	}
	if c.executorFactory == nil {
		t.Error("executorFactory is nil, exec would fail on device")
	}
}

// Response compression must stay enabled: the dynamic client forces JSON, whose
// bodies are materially larger than the protobuf they replaced, on a cellular
// connection.
func TestNewClientFromConfig_EnablesCompression(t *testing.T) {
	config := &rest.Config{Host: "http://localhost:8080", DisableCompression: true}

	if _, err := newClientFromConfig(config, defaultTimeout); err != nil {
		t.Fatalf("newClientFromConfig() error = %v", err)
	}

	if config.DisableCompression {
		t.Error("DisableCompression is still true; JSON responses would be sent uncompressed")
	}
}

// One rest.Config is shared between the typed clientset, the dynamic client and
// the exec/log factories. dynamic.NewForConfig forces JSON content negotiation,
// but it must do so on its own copy: leaking that override onto the shared
// config would silently change negotiation for every other consumer.
func TestNewClientFromConfig_DoesNotMutateSharedConfig(t *testing.T) {
	config := &rest.Config{Host: "http://localhost:8080"}
	config.ContentType = "application/test"
	config.AcceptContentTypes = "application/test"

	if _, err := newClientFromConfig(config, defaultTimeout); err != nil {
		t.Fatalf("newClientFromConfig() error = %v", err)
	}

	if config.ContentType != "application/test" {
		t.Errorf("config.ContentType = %q; dynamic client leaked its JSON override",
			config.ContentType)
	}
	if config.AcceptContentTypes != "application/test" {
		t.Errorf("config.AcceptContentTypes = %q; dynamic client leaked its JSON override",
			config.AcceptContentTypes)
	}
}
