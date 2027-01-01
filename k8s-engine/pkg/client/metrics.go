package client

import (
	"errors"
	"fmt"
	"net/url"
)

const metricsBasePath = "/apis/metrics.k8s.io/v1beta1"

// TopPodJSON returns the metrics.k8s.io PodMetrics object for a single pod.
//
// This is one PodMetrics object, not a PodMetricsList, matching what the API
// server returns for a named resource. A 404 is the normal answer of a cluster without
// metrics-server.
func (c *Client) TopPodJSON(namespace, podName string) (string, error) {
	if c.clientset == nil {
		return "", errors.New("client is not configured")
	}
	if namespace == "" || podName == "" {
		return "", errors.New("namespace and podName are required")
	}

	path := metricsBasePath + "/namespaces/" + url.PathEscape(namespace) +
		"/pods/" + url.PathEscape(podName)

	ctx, cancel := c.requestContext()
	defer cancel()
	data, err := c.clientset.Discovery().RESTClient().Get().AbsPath(path).DoRaw(ctx)
	if err != nil {
		return "", fmt.Errorf("fetching metrics for pod %q: %w", podName, err)
	}
	return string(data), nil
}
