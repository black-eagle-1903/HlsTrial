package com.example.hlstrial;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The user plays the video here; playlist requests made by the page are remembered. */
public class BrowserActivity extends Activity {
    private final Map<String, Map<String, String>> found = new LinkedHashMap<>();
    private WebView web;
    private Button list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        EditText address = new EditText(this);
        address.setHint("Page address");
        address.setSingleLine(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        Button go = new Button(this);
        go.setText("Open page");
        list = new Button(this);
        list.setText("Playlists found: 0");

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String scheme = request.getUrl().getScheme();
                // Block app links, store links and other non-web redirects.
                return !"http".equals(scheme) && !"https".equals(scheme);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view,
                    WebResourceRequest request) {
                remember(request.getUrl(), request.getRequestHeaders());
                return null;
            }
        });

        root.addView(address);
        root.addView(go);
        root.addView(list);
        root.addView(web, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        go.setOnClickListener(v -> {
            String s = address.getText().toString().trim();
            if (s.isEmpty()) return;
            if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://" + s;
            synchronized (found) {
                found.clear();
            }
            list.setText("Playlists found: 0");
            web.loadUrl(s);
        });
        list.setOnClickListener(v -> choose());
    }

    /** Called on a WebView background thread. */
    private void remember(Uri uri, Map<String, String> headers) {
        String url = uri.toString();
        if (!url.startsWith("http") || !url.toLowerCase(Locale.ROOT).contains("m3u8")) return;
        final int count;
        synchronized (found) {
            found.put(url, headers);
            count = found.size();
        }
        runOnUiThread(() -> list.setText("Playlists found: " + count));
    }

    private void choose() {
        List<String> urls;
        synchronized (found) {
            urls = new ArrayList<>(found.keySet());
        }
        if (urls.isEmpty()) return;
        String[] labels = new String[urls.size()];
        for (int i = 0; i < labels.length; i++) {
            // Host and file name only: queries can carry tokens.
            Uri u = Uri.parse(urls.get(i));
            labels[i] = (i + 1) + ". " + u.getHost() + " / " + u.getLastPathSegment();
        }
        new AlertDialog.Builder(this)
                .setTitle("Choose a playlist")
                .setItems(labels, (dialog, which) -> send(urls.get(which)))
                .show();
    }

    private void send(String url) {
        Map<String, String> headers;
        synchronized (found) {
            headers = found.get(url);
        }
        Intent data = new Intent();
        data.putExtra("url", url);
        if (headers != null) {
            data.putExtra("referer", headers.get("Referer"));
            data.putExtra("agent", headers.get("User-Agent"));
        }
        // Cookies are not sent yet; the report only says whether the site set any.
        data.putExtra("cookies", CookieManager.getInstance().getCookie(url) != null);
        setResult(RESULT_OK, data);
        finish();
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
