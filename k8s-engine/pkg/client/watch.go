package client

import (
	"context"
	"errors"
	"fmt"
	"strings"

	apierrors "k8s.io/apimachinery/pkg/api/errors"
	metav1 "k8s.io/apimachinery/pkg/apis/meta/v1"
	"k8s.io/apimachinery/pkg/apis/meta/v1/unstructured"
	"k8s.io/apimachinery/pkg/watch"
)

// WatchCallback receives the events of a watch started by StartWatch.
//
// eventType is one of ADDED, MODIFIED, DELETED or BOOKMARK, as the API server names
// them. A BOOKMARK carries only metadata.resourceVersion. Server-side errors, such as
// an expired resource version, arrive through OnError.
type WatchCallback interface {
	OnEvent(eventType string, objectJSON string)
	OnError(err string)
	OnDone()
}

// Watch is a running watch, started by StartWatch.
type Watch struct {
	cancel context.CancelFunc
}

// Cancel stops the watch and closes its HTTP stream. OnDone is still delivered, but
// OnError is not. Calling Cancel more than once is safe.
func (w *Watch) Cancel() {
	if w != nil && w.cancel != nil {
		w.cancel()
	}
}

// StartWatch follows changes to a resource from resourceVersion onward and returns
// immediately; see https://kubernetes.io/docs/reference/using-api/api-concepts/#efficient-detection-of-changes.
//
// Bookmarks are requested, so the caller can resume from a recent version after the
// server ends the watch. OnDone is always delivered last, exactly once, when the
// server closes the stream, it fails, or Cancel is called. Objects have their
// managedFields stripped, as in ListJSON.
func (c *Client) StartWatch(gvr *GroupVersionResource, namespace, resourceVersion string, callback WatchCallback) (*Watch, error) {
	if callback == nil {
		return nil, errors.New("callback cannot be nil")
	}
	target, resource, err := resolve(c.streamingDynamic, gvr)
	if err != nil {
		return nil, err
	}

	ctx, cancel := context.WithCancel(context.Background())
	opts := metav1.ListOptions{ResourceVersion: resourceVersion, AllowWatchBookmarks: true}

	go func() {
		defer callback.OnDone()
		defer cancel()

		stream, err := target.Namespace(namespace).Watch(ctx, opts)
		if err != nil {
			if ctx.Err() == nil {
				callback.OnError(fmt.Sprintf("watching %s: %v", resource, err))
			}
			return
		}
		defer stream.Stop()

		for {
			select {
			case <-ctx.Done():
				return
			case event, open := <-stream.ResultChan():
				if !open {
					return
				}
				if event.Type == watch.Error {
					callback.OnError(fmt.Sprintf("watching %s: %v", resource, apierrors.FromObject(event.Object)))
					return
				}
				obj, ok := event.Object.(*unstructured.Unstructured)
				if !ok {
					callback.OnError(fmt.Sprintf("watching %s: unexpected object %T", resource, event.Object))
					return
				}
				data, err := objectJSON(obj)
				if err != nil {
					callback.OnError(fmt.Sprintf("watching %s: %v", resource, err))
					return
				}
				callback.OnEvent(strings.ToUpper(string(event.Type)), data)
			}
		}
	}()

	return &Watch{cancel: cancel}, nil
}
