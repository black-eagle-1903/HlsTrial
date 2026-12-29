package io.github.blackeagle1903.hlstrial;

import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;

/** Some players fetch from a service worker, which the WebView client does not see. */
final class ServiceWorkerHook {
    private ServiceWorkerHook() {
    }

    static void install(RequestLog log, Runnable changed) {
        ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebResourceRequest request) {
                log.request(request.getMethod(), request.getUrl().toString(),
                        request.getRequestHeaders());
                changed.run();
                return null;
            }
        });
    }
}
