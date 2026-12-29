package io.github.blackeagle1903.hlstrial;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One screen: the browser, and the list of playlists found in it. */
public class MainActivity extends Activity {
    private static final int REQ_EXPORT = 1;

    private final RequestLog log = new RequestLog();
    private EditText address;
    private WebView web;
    private Button playlists;
    private ScrollView resultsScroll;
    private LinearLayout results;
    private TextView status;
    private List<Analyzer.Node> roots;
    private String pendingExport;
    private boolean analysing;
    private int generation;
    private String agent = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Nothing from an earlier session is kept.
        CookieManager.getInstance().removeAllCookies(null);
        WebStorage.getInstance().deleteAllData();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        address = new EditText(this);
        address.setHint("Page or playlist address");
        address.setSingleLine(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setSelectAllOnFocus(true);

        LinearLayout bar = new LinearLayout(this);
        Button go = button("Open");
        playlists = button("Playlists: 0");
        Button export = button("Export");
        for (Button x : new Button[] {go, playlists, export}) {
            bar.addView(x, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }

        web = new WebView(this);
        setUpWeb();
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(12);
        results.setPadding(pad, pad, pad, pad);
        resultsScroll = new ScrollView(this);
        resultsScroll.addView(results);
        resultsScroll.setVisibility(View.GONE);

        FrameLayout content = new FrameLayout(this);
        content.addView(web);
        content.addView(resultsScroll);
        root.addView(address);
        root.addView(bar);
        root.addView(content, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Keeps the content clear of the system bars on Android 15 and later.
        FrameLayout frame = new FrameLayout(this);
        frame.setFitsSystemWindows(true);
        frame.addView(root);
        setContentView(frame);

        go.setOnClickListener(v -> open());
        address.setOnEditorActionListener((v, action, event) -> {
            open();
            return true;
        });
        playlists.setOnClickListener(v -> {
            if (resultsScroll.getVisibility() == View.VISIBLE) showBrowser();
            else showResults();
        });
        export.setOnClickListener(v -> export());
    }

    private void setUpWeb() {
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        agent = web.getSettings().getUserAgentString();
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
                log.request(request.getMethod(), request.getUrl().toString(),
                        request.getRequestHeaders());
                updateCount();
                return null;
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                    WebResourceResponse response) {
                log.problem("HTTP " + response.getStatusCode(), request.getUrl().toString());
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                    WebResourceError error) {
                log.problem("error " + error.getErrorCode(), request.getUrl().toString());
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                if (!address.hasFocus()) address.setText(url);
            }
        });
        ServiceWorkerHook.install(log, this::updateCount);
    }

    /** May be called on a WebView background thread. */
    private void updateCount() {
        runOnUiThread(() -> playlists.setText("Playlists: " + log.playlists()));
    }

    private void open() {
        String s = address.getText().toString().trim();
        if (s.isEmpty()) return;
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://" + s;
        InputMethodManager keyboard =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(address.getWindowToken(), 0);
        address.clearFocus();
        log.clear();
        roots = null;
        generation++;
        analysing = false;
        updateCount();
        if (Urls.looksLikePlaylist(s)) {
            // A pasted playlist address is analysed directly.
            Map<String, String> headers = new java.util.LinkedHashMap<>();
            headers.put("User-Agent", agent);
            log.request("GET", s, headers);
            updateCount();
            showResults();
        } else {
            showBrowser();
            web.loadUrl(s);
        }
    }

    private void showBrowser() {
        resultsScroll.setVisibility(View.GONE);
        web.setVisibility(View.VISIBLE);
    }

    private void showResults() {
        web.setVisibility(View.GONE);
        resultsScroll.setVisibility(View.VISIBLE);
        render();
    }

    private void render() {
        results.removeAllViews();
        List<Capture> found = log.captures();
        Button back = button("Back to the page");
        back.setOnClickListener(v -> showBrowser());
        results.addView(back);
        Button run = button(analysing ? "Analysing…" : "Analyse captured playlists");
        run.setEnabled(!analysing && !found.isEmpty());
        run.setOnClickListener(v -> analyse());
        results.addView(run);
        status = text(found.isEmpty()
                ? "Nothing captured yet. Open the page and start the video."
                : "Captured: " + log.playlists() + " playlist(s), "
                        + (found.size() - log.playlists()) + " possible.", 0);
        results.addView(status);
        if (roots != null) {
            if (roots.isEmpty()) results.addView(text("No playlist could be read.", 0));
            for (Analyzer.Node n : roots) addNode(n, 0);
        } else {
            for (Capture c : found) {
                if (!c.suspect) results.addView(text("• " + Urls.label(c.url), 0));
            }
        }
    }

    private void analyse() {
        analysing = true;
        render();
        int run = generation;
        List<Capture> found = log.captures();
        new Thread(() -> {
            Fetcher fetcher = new Fetcher(url -> CookieManager.getInstance().getCookie(url));
            Analyzer analyzer = new Analyzer(fetcher, step -> runOnUiThread(() -> {
                if (run == generation) status.setText(step);
            }));
            List<Analyzer.Node> result = analyzer.run(found);
            runOnUiThread(() -> {
                if (run != generation) return; // another page was opened meanwhile
                analysing = false;
                roots = result;
                if (resultsScroll.getVisibility() == View.VISIBLE) render();
            });
        }).start();
    }

    private void addNode(Analyzer.Node n, int depth) {
        Hls.Playlist p = n.playlist;
        StringBuilder s = new StringBuilder();
        if (p != null && p.valid && p.master) s.append("MASTER  ");
        if (!n.role.equals("captured")) s.append(n.role).append('\n');
        s.append(Urls.label(n.url)).append('\n').append(n.outcome);
        if (n.note != null) s.append("  ").append(n.note);
        if (p != null && p.valid && !p.master) {
            long t = Math.round(p.seconds);
            s.append("  ").append(p.segments).append(" segments, ")
                    .append(t / 60).append(" min ").append(t % 60).append(" s")
                    .append(p.ended ? "" : ", live or unfinished");
            s.append("\nSegment hosts: ").append(p.hosts)
                    .append("\nExtensions: ").append(p.extensions);
        }
        if (p != null && !p.keys.isEmpty()) s.append("\nEncryption: ").append(p.keys);
        for (Analyzer.Probe probe : n.probes) {
            s.append('\n').append(probe.what).append(": ").append(probe.outcome);
            if (probe.format != null) s.append(", ").append(probe.format);
        }
        Button item = button(s.toString());
        item.setAllCaps(false);
        item.setGravity(android.view.Gravity.START);
        item.setOnClickListener(v -> actions(n));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(24) * depth;
        results.addView(item, lp);
        for (Analyzer.Node child : n.children) addNode(child, depth + 1);
    }

    private void actions(Analyzer.Node n) {
        String[] items = {"Copy address", "Copy as curl command", "Open in page view"};
        new AlertDialog.Builder(this)
                .setTitle(Urls.label(n.url))
                .setItems(items, (dialog, which) -> {
                    if (which == 0) copy(n.url);
                    else if (which == 1) copy(curl(n));
                    else {
                        showBrowser();
                        web.loadUrl(n.url);
                    }
                })
                .show();
    }

    /** Full values, only because the user asks for them. They go to the clipboard, not to disk. */
    private String curl(Analyzer.Node n) {
        Fetcher fetcher = new Fetcher(url -> CookieManager.getInstance().getCookie(url));
        StringBuilder s = new StringBuilder("curl ").append(quote(n.url));
        for (Map.Entry<String, String> h
                : fetcher.headersFor(n.url, n.source, Fetcher.Mode.ALL).entrySet()) {
            s.append(" -H ").append(quote(h.getKey() + ": " + h.getValue()));
        }
        return s.toString();
    }

    private static String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private void copy(String value) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("HlsTrial", value));
        Toast.makeText(this, "Copied. It may contain private tokens.", Toast.LENGTH_LONG).show();
    }

    private String report() {
        String version = "?";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            // Our own package always exists.
        }
        String environment = "App " + version + ", Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + "), " + Build.MANUFACTURER + " " + Build.MODEL
                + "\nBrowser: " + agent;
        return Report.build(environment, log, roots);
    }

    private void export() {
        if (analysing) {
            Toast.makeText(this, "Wait for the analysis to finish.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = {"Save to a file", "Share", "Preview"};
        new AlertDialog.Builder(this)
                .setTitle("Diagnostic report")
                .setItems(items, (dialog, which) -> {
                    pendingExport = report();
                    if (which == 0) {
                        String stamp = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US)
                                .format(new Date());
                        Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        save.addCategory(Intent.CATEGORY_OPENABLE);
                        save.setType("text/plain");
                        save.putExtra(Intent.EXTRA_TITLE, "hlstrial-report-" + stamp + ".txt");
                        startActivityForResult(save, REQ_EXPORT);
                    } else if (which == 1) {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(Intent.EXTRA_TEXT, pendingExport);
                        startActivity(Intent.createChooser(send, "Share report"));
                    } else {
                        TextView view = text(pendingExport, 0);
                        view.setTextIsSelectable(true);
                        ScrollView scroll = new ScrollView(this);
                        scroll.addView(view);
                        new AlertDialog.Builder(this).setView(scroll)
                                .setPositiveButton("Close", null).show();
                    }
                })
                .show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req != REQ_EXPORT || res != RESULT_OK || data == null || pendingExport == null) return;
        Uri target = data.getData();
        try (OutputStream out = getContentResolver().openOutputStream(target)) {
            out.write(pendingExport.getBytes(StandardCharsets.UTF_8));
            Toast.makeText(this, "Report saved.", Toast.LENGTH_SHORT).show();
        } catch (IOException | RuntimeException e) {
            Toast.makeText(this, "Could not save: " + e.getClass().getSimpleName(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        return b;
    }

    private TextView text(String value, int depth) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setPadding(dp(8) + dp(24) * depth, dp(6), dp(8), dp(6));
        return t;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        if (resultsScroll.getVisibility() == View.VISIBLE) showBrowser();
        else if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
