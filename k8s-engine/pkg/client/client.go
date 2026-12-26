// Package client provides a Kubernetes client wrapper designed for Android mobile bindings.
package client

import (
	"context"
	"errors"
	"fmt"
	"net/url"
	"strings"
	"time"

	"k8s.io/client-go/dynamic"
	"k8s.io/client-go/kubernetes"
	"k8s.io/client-go/rest"
	"k8s.io/client-go/tools/clientcmd"
	"k8s.io/client-go/tools/remotecommand"
	"k8s.io/streaming/pkg/httpstream"
)

const defaultTimeout = 30 * time.Second

type executorFactoryFunc func(config *rest.Config, method string, u *url.URL) (remotecommand.Executor, error)

func defaultExecutorFactory(config *rest.Config, method string, u *url.URL) (remotecommand.Executor, error) {
	wsExec, err := remotecommand.NewWebSocketExecutor(config, "GET", u.String())
	if err != nil {
		return remotecommand.NewSPDYExecutor(config, method, u)
	}

	spdyExec, err := remotecommand.NewSPDYExecutor(config, method, u)
	if err != nil {
		return wsExec, nil //nolint:nilerr // WebSocket executor succeeded, fallback to it if SPDY fails
	}

	return remotecommand.NewFallbackExecutor(wsExec, spdyExec, httpstream.IsUpgradeFailure)
}

// Client wraps a Kubernetes clientset for mobile Android cluster operations.
//
// clientset is retained for endpoints that are not expressible generically:
// discovery, health probes, log streaming and exec. All resource reads and
// deletes go through dynamic, which returns unstructured objects that can be
// handed to Android as verbatim JSON.
type Client struct {
	clientset *kubernetes.Clientset
	// streamingClientset has no overall request timeout. The rest.Config
	// timeout becomes http.Client.Timeout, which also bounds reading the
	// response body, so a followed log stream on clientset would be cut off
	// after c.timeout no matter how the request context is set up.
	streamingClientset *kubernetes.Clientset
	dynamic            dynamic.Interface
	// streamingDynamic is dynamic without the request timeout, for the same
	// reason as streamingClientset: a watch is an open-ended response body.
	streamingDynamic         dynamic.Interface
	config                   *rest.Config
	timeout                  time.Duration
	executorFactory          executorFactoryFunc
	portForwardDialerFactory portForwardDialerFactoryFunc
}

// NewClient creates a Client from kubeconfig YAML.
func NewClient(kubeconfigYAML string) (*Client, error) {
	if kubeconfigYAML == "" {
		return nil, errors.New("kubeconfig data cannot be empty")
	}
	config, err := restConfigFromKubeconfig([]byte(kubeconfigYAML))
	if err != nil {
		return nil, err
	}
	config.Timeout = defaultTimeout
	return newClientFromConfig(config, defaultTimeout)
}

// requestContext bounds a call that is not a stream.
func (c *Client) requestContext() (context.Context, context.CancelFunc) {
	return context.WithTimeout(context.Background(), c.timeout)
}

// newClientFromConfig builds the typed and dynamic clients from a prepared
// rest.Config.
//
// Resource reads go through the dynamic client, which copies the config before
// forcing JSON content negotiation. Compression claws most of the larger JSON
// bodies back and matters materially on a cellular connection, so it is enabled
// explicitly here rather than left to the rest.Config zero value.
func newClientFromConfig(config *rest.Config, timeout time.Duration) (*Client, error) {
	config.DisableCompression = false

	clientset, err := kubernetes.NewForConfig(config)
	if err != nil {
		return nil, fmt.Errorf("creating clientset: %w", err)
	}

	streamingConfig := rest.CopyConfig(config)
	streamingConfig.Timeout = 0
	streamingClientset, err := kubernetes.NewForConfig(streamingConfig)
	if err != nil {
		return nil, fmt.Errorf("creating streaming clientset: %w", err)
	}

	// dynamic.NewForConfig copies the config before forcing JSON, so the shared
	// config used by exec and logs below is left untouched.
	dyn, err := dynamic.NewForConfig(config)
	if err != nil {
		return nil, fmt.Errorf("creating dynamic client: %w", err)
	}

	streamingDyn, err := dynamic.NewForConfig(streamingConfig)
	if err != nil {
		return nil, fmt.Errorf("creating streaming dynamic client: %w", err)
	}

	return &Client{
		clientset:                clientset,
		streamingClientset:       streamingClientset,
		dynamic:                  dyn,
		streamingDynamic:         streamingDyn,
		config:                   config,
		timeout:                  timeout,
		executorFactory:          defaultExecutorFactory,
		portForwardDialerFactory: defaultPortForwardDialerFactory,
	}, nil
}

// restConfigFromKubeconfig parses a kubeconfig exactly as clientcmd does, honouring
// current-context, and then applies the restrictions every KubeNexus connection is held to.
func restConfigFromKubeconfig(data []byte) (*rest.Config, error) {
	config, err := clientcmd.RESTConfigFromKubeConfig(data)
	if err != nil {
		return nil, fmt.Errorf("parsing kubeconfig: %w", err)
	}
	if err := validateRESTConfig(config); err != nil {
		return nil, err
	}
	return config, nil
}

// validateRESTConfig rejects kubeconfigs the app must not act on.
//
// Exec credential plugins are refused because client-go would run the named command
// on the device, as the app's own user. A kubeconfig is often copied from elsewhere,
// so running whatever it names is an arbitrary-command vector, and the usual plugins
// (aws, gke-gcloud-auth-plugin, kubelogin) do not exist on Android anyway.
//
// Plain http servers are refused because Android's network security config does not
// govern Go's sockets, so this check is what keeps cluster traffic on TLS.
func validateRESTConfig(config *rest.Config) error {
	if config.ExecProvider != nil {
		return fmt.Errorf(
			"this kubeconfig authenticates with the exec credential plugin %q, which KubeNexus does not run; "+
				"use a kubeconfig with a token or client certificate instead",
			config.ExecProvider.Command,
		)
	}
	if config.AuthProvider != nil {
		return fmt.Errorf(
			"this kubeconfig authenticates with the %q auth provider, which KubeNexus does not support; "+
				"use a kubeconfig with a token or client certificate instead",
			config.AuthProvider.Name,
		)
	}

	serverURL, _, err := rest.DefaultServerUrlFor(config)
	if err != nil {
		return fmt.Errorf("invalid cluster server address %q: %w", config.Host, err)
	}
	if !strings.EqualFold(serverURL.Scheme, "https") {
		return fmt.Errorf("cluster server %q does not use https; KubeNexus only connects to clusters over TLS", config.Host)
	}
	return nil
}
