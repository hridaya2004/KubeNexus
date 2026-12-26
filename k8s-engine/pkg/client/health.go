package client

import (
	"context"
	"encoding/json"
	"fmt"
	"strings"
)

// ClusterHealth contains health probe results and version metadata.
type ClusterHealth struct {
	Livez         bool   `json:"livez"`
	Readyz        bool   `json:"readyz"`
	Healthz       bool   `json:"healthz"`
	ServerVersion string `json:"serverVersion"`
	StatusMessage string `json:"statusMessage"`
}

// probe returns nil when the health endpoint answers "ok".
func (c *Client) probe(ctx context.Context, endpoint string) error {
	data, err := c.clientset.Discovery().RESTClient().Get().AbsPath("/" + endpoint).DoRaw(ctx)
	if err != nil {
		return err
	}
	if strings.TrimSpace(string(data)) != "ok" {
		return fmt.Errorf("/%s did not answer ok", endpoint)
	}
	return nil
}

// Ping checks cluster connectivity and health endpoints, returning a descriptive summary.
func (c *Client) Ping() (string, error) {
	ctx, cancel := c.requestContext()
	defer cancel()

	var version string
	if info, err := c.clientset.Discovery().ServerVersion(); err == nil {
		version = info.GitVersion
	}

	var firstErr error
	for _, check := range []struct{ endpoint, summary string }{
		{"readyz", "Cluster ready & healthy"},
		{"livez", "Cluster live & responding"},
		{"healthz", "Cluster healthy"},
	} {
		err := c.probe(ctx, check.endpoint)
		if err == nil {
			if version != "" {
				return fmt.Sprintf("%s (Kubernetes %s)", check.summary, version), nil
			}
			return fmt.Sprintf("%s (%s OK)", check.summary, check.endpoint), nil
		}
		if firstErr == nil {
			firstErr = err
		}
	}

	if version != "" {
		return fmt.Sprintf("API Server reachable (Kubernetes %s)", version), nil
	}
	return "", fmt.Errorf("health check failed: %w", firstErr)
}

// CheckHealthJSON returns detailed health status and version as a JSON string.
func (c *Client) CheckHealthJSON() (string, error) {
	ctx, cancel := c.requestContext()
	defer cancel()

	var health ClusterHealth
	// The first error says why nothing answers, so a TLS failure or a 401 is not reported the
	// same way as a cluster that is down.
	info, firstErr := c.clientset.Discovery().ServerVersion()
	if firstErr == nil {
		health.ServerVersion = info.GitVersion
	}
	healthy := func(endpoint string) bool {
		err := c.probe(ctx, endpoint)
		if firstErr == nil {
			firstErr = err
		}
		return err == nil
	}
	health.Livez = healthy("livez")
	health.Readyz = healthy("readyz")
	health.Healthz = healthy("healthz")

	switch {
	case health.Readyz:
		health.StatusMessage = "Ready"
	case health.Livez:
		health.StatusMessage = "Live (not ready)"
	case health.Healthz:
		health.StatusMessage = "Healthy"
	case health.ServerVersion != "":
		health.StatusMessage = "Reachable"
	default:
		health.StatusMessage = "Unhealthy: " + firstErr.Error()
	}

	data, err := json.Marshal(health)
	if err != nil {
		return "", fmt.Errorf("marshaling health: %w", err)
	}
	return string(data), nil
}
