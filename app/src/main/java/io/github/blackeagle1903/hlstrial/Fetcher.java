package io.github.blackeagle1903.hlstrial;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** GET with the headers the browser used. Plain Java. */
final class Fetcher {
    /** Which parts of the browser's request are repeated. */
    enum Mode {
        ALL("all headers"), NO_COOKIE("without cookie"), NO_REFERER("without Referer/Origin"),
        AGENT_ONLY("User-Agent only");

        final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    interface Cookies {
        String get(String url);
    }

    static final class Response {
        int status;
        String contentType;
        byte[] body = new byte[0];
        String finalUrl;
        String error; // class name only: messages can contain the full address
        boolean truncated;
        boolean sentCookie;
        final List<String> redirectHosts = new ArrayList<>();
        final List<String> sentHeaders = new ArrayList<>();

        boolean ok() {
            return error == null && (status == 200 || status == 206);
        }

        String outcome() {
            return error != null ? "failed (" + error + ")" : "HTTP " + status;
        }
    }

    private final Cookies cookies;

    Fetcher(Cookies cookies) {
        this.cookies = cookies;
    }

    /** Headers for one hop. The source is the captured request the target comes from. */
    Map<String, String> headersFor(String target, Capture source, Mode mode) {
        Map<String, String> out = new LinkedHashMap<>();
        boolean sameHost = Urls.host(target).equalsIgnoreCase(Urls.host(source.url));
        for (Map.Entry<String, String> e : source.headers.entrySet()) {
            String name = e.getKey().toLowerCase(Locale.ROOT);
            // Range would cut playlists short; the others belong to the connection.
            if (name.equals("range") || name.equals("accept-encoding") || name.equals("cookie")
                    || name.equals("host") || name.equals("connection")
                    || name.startsWith("if-")) {
                continue;
            }
            boolean agent = name.equals("user-agent");
            boolean referer = name.equals("referer");
            boolean origin = name.equals("origin");
            boolean general = agent || referer || origin || name.startsWith("accept");
            if (!sameHost && !general) continue; // custom and auth headers stay on their host
            if (mode == Mode.AGENT_ONLY && !agent) continue;
            if (mode == Mode.NO_REFERER && (referer || origin)) continue;
            String value = e.getValue();
            if (referer && !target.equals(source.url)) value = Urls.origin(value);
            out.put(e.getKey(), value);
        }
        if (mode == Mode.ALL || mode == Mode.NO_REFERER) {
            String cookie = cookies.get(target);
            if (cookie != null && !cookie.isEmpty()) out.put("Cookie", cookie);
        }
        return out;
    }

    Response get(String url, Capture source, Mode mode, int limit, boolean firstBytesOnly) {
        Response r = new Response();
        String current = url;
        try {
            for (int hop = 0; hop <= 5; hop++) {
                if (!current.startsWith("http://") && !current.startsWith("https://")) {
                    r.error = "UnsupportedScheme";
                    return r;
                }
                HttpURLConnection c = (HttpURLConnection) new URL(current).openConnection();
                try {
                    c.setInstanceFollowRedirects(false);
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(20000);
                    r.sentHeaders.clear();
                    r.sentCookie = false;
                    for (Map.Entry<String, String> h : headersFor(current, source, mode).entrySet()) {
                        c.setRequestProperty(h.getKey(), h.getValue());
                        r.sentHeaders.add(h.getKey());
                        if (h.getKey().equals("Cookie")) r.sentCookie = true;
                    }
                    if (firstBytesOnly) {
                        c.setRequestProperty("Range", "bytes=0-" + (limit - 1));
                        c.setRequestProperty("Accept-Encoding", "identity");
                    }
                    r.status = c.getResponseCode();
                    r.contentType = c.getContentType();
                    if (r.status >= 300 && r.status < 400) {
                        String next = c.getHeaderField("Location");
                        String resolved = next == null ? null : Hls.resolve(current, next);
                        if (resolved == null) return r;
                        r.redirectHosts.add(Urls.host(resolved));
                        current = resolved;
                        continue;
                    }
                    r.finalUrl = current;
                    if (r.status == 200 || r.status == 206) read(c, r, limit);
                    return r;
                } finally {
                    c.disconnect();
                }
            }
            r.error = "TooManyRedirects";
        } catch (IOException | RuntimeException e) {
            r.error = e.getClass().getSimpleName();
        }
        return r;
    }

    private static void read(HttpURLConnection c, Response r, int limit) throws IOException {
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while (out.size() < limit && (n = in.read(buf, 0,
                    Math.min(buf.length, limit - out.size()))) > 0) {
                out.write(buf, 0, n);
            }
            r.truncated = out.size() >= limit && in.read() >= 0;
            r.body = out.toByteArray();
        }
    }
}
