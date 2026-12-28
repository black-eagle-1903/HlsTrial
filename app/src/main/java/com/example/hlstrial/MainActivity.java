package com.example.hlstrial;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;

public class MainActivity extends Activity {
    private static final int REQ_BROWSE = 1;
    private EditText url;
    private EditText referer;
    private EditText agent;
    private boolean siteHasCookies;
    private static final int MAX_BYTES = 5 * 1024 * 1024;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        url = field("Playlist URL");
        referer = field("Referer (optional)");
        agent = field("User-Agent (optional)");
        Button browse = new Button(this);
        browse.setText("Find in a web page");
        browse.setOnClickListener(v ->
                startActivityForResult(new Intent(this, BrowserActivity.class), REQ_BROWSE));
        Button go = new Button(this);
        go.setText("Analyse");
        TextView report = new TextView(this);
        report.setTextIsSelectable(true);

        root.addView(browse);
        root.addView(url);
        root.addView(referer);
        root.addView(agent);
        root.addView(go);
        root.addView(report);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        go.setOnClickListener(v -> {
            String address = url.getText().toString().trim();
            String ref = referer.getText().toString().trim();
            String ua = agent.getText().toString().trim();
            go.setEnabled(false);
            report.setText("Loading...");
            new Thread(() -> {
                String result = analyse(address, ref, ua)
                        + (siteHasCookies ? "\nThe browser had cookies for this address." : "");
                runOnUiThread(() -> {
                    report.setText(result);
                    go.setEnabled(true);
                });
            }).start();
        });
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req != REQ_BROWSE || res != RESULT_OK || data == null) return;
        url.setText(data.getStringExtra("url"));
        referer.setText(data.getStringExtra("referer"));
        agent.setText(data.getStringExtra("agent"));
        siteHasCookies = data.getBooleanExtra("cookies", false);
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        return e;
    }

    /** Never put exception messages on screen: they can contain the full URL. */
    private static String analyse(String address, String referer, String agent) {
        HttpURLConnection c = null;
        try {
            if (!address.startsWith("http://") && !address.startsWith("https://")) {
                return "Only http and https addresses are accepted.";
            }
            c = (HttpURLConnection) new URL(address).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            if (!referer.isEmpty()) {
                URI r = URI.create(referer);
                c.setRequestProperty("Referer",
                        r.getScheme() + "://" + r.getRawAuthority() + "/");
            }
            if (!agent.isEmpty()) c.setRequestProperty("User-Agent", agent);
            int code = c.getResponseCode();
            String head = "HTTP " + code + "\nContent-Type: " + c.getContentType() + "\n";
            if (code != 200) return head;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_BYTES) return head + "Too large for a playlist.";
                }
                return head + PlaylistReport.describe(out.toString("UTF-8"),
                        c.getURL().toString());
            }
        } catch (IOException | RuntimeException e) {
            return "Failed: " + e.getClass().getSimpleName();
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
