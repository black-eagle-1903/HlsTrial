package io.github.blackeagle1903.hlstrial;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds the playlist tree from the captured requests. Plain Java. */
final class Analyzer {
    private static final int PLAYLIST_LIMIT = 5 * 1024 * 1024;
    private static final int PROBE_BYTES = 4096;
    private static final int MAX_CHILDREN = 16;
    private static final int MAX_ROOTS = 12;
    private static final int MAX_SUSPECTS = 10;

    static final class Probe {
        String what;
        String url;
        String outcome;
        String contentType;
        String format;
        List<String> redirectHosts;
        final Map<Fetcher.Mode, String> matrix = new LinkedHashMap<>();
    }

    static final class Node {
        String role; // "captured", or the variant or track description
        String url;
        Capture source;
        boolean requestedByPage;
        boolean sentCookie;
        String outcome;
        String contentType;
        String note;
        List<String> sentHeaders;
        List<String> redirectHosts;
        Hls.Playlist playlist;
        final Map<Fetcher.Mode, String> matrix = new LinkedHashMap<>();
        final List<Probe> probes = new ArrayList<>();
        final List<Node> children = new ArrayList<>();
    }

    interface Progress {
        void step(String text);
    }

    private final Fetcher fetcher;
    private final Progress progress;
    private List<Capture> captured = new ArrayList<>();

    Analyzer(Fetcher fetcher, Progress progress) {
        this.fetcher = fetcher;
        this.progress = progress;
    }

    List<Node> run(List<Capture> captures) {
        captured = captures;
        Set<String> seen = new HashSet<>();
        for (Capture c : captures) seen.add(c.url);
        List<Node> nodes = new ArrayList<>();
        int suspects = 0;
        for (Capture c : captures) {
            if (nodes.size() >= MAX_ROOTS) break;
            if (c.suspect && ++suspects > MAX_SUSPECTS) continue;
            progress.step("Reading " + Urls.label(c.url));
            Node n = load(c.url, c, "captured", seen);
            // A guess that turned out to be something else stays out of the tree.
            if (c.suspect && (n.playlist == null || !n.playlist.valid)) continue;
            nodes.add(n);
        }
        // Children of a captured master are shown under it, not a second time.
        List<Node> roots = new ArrayList<>();
        Set<String> children = new HashSet<>();
        for (Node n : nodes) {
            if (n.playlist == null || !n.playlist.master) continue;
            roots.add(n);
            for (Node child : n.children) children.add(child.url);
        }
        for (Node n : nodes) {
            if (n.playlist != null && n.playlist.master) continue;
            if (children.contains(n.url)) continue;
            roots.add(n);
        }
        for (Node root : roots) {
            if (root.playlist == null || !root.playlist.valid) continue;
            if (!root.playlist.master) {
                probe(root);
            } else {
                for (Node child : root.children) {
                    if (child.playlist != null && child.playlist.valid && !child.playlist.master) {
                        probe(child);
                    }
                }
            }
        }
        return roots;
    }

    private Node load(String url, Capture source, String role, Set<String> requested) {
        Node n = new Node();
        n.url = url;
        n.source = source;
        n.role = role;
        n.requestedByPage = requested.contains(url);
        Fetcher.Response r = fetcher.get(url, source, Fetcher.Mode.ALL, PLAYLIST_LIMIT, false);
        n.outcome = r.outcome();
        n.contentType = r.contentType;
        n.sentHeaders = r.sentHeaders;
        n.sentCookie = r.sentCookie;
        n.redirectHosts = r.redirectHosts;
        if (!r.ok()) return n;
        if (r.truncated) {
            n.note = "Too large for a playlist.";
            return n;
        }
        n.playlist = Hls.parse(new String(r.body, StandardCharsets.UTF_8), r.finalUrl);
        if (!n.playlist.valid) {
            n.note = "Not a playlist: " + Sniffer.describe(r.body);
            return n;
        }
        if (!role.equals("captured")) return n;
        matrix(url, source, r.sentCookie, n.matrix, PLAYLIST_LIMIT, false);
        if (!n.playlist.master) return n;
        for (Hls.Variant v : n.playlist.variants) {
            child(n, v.url, "video " + describe(v.attributes), requested);
        }
        for (Hls.Rendition t : n.playlist.renditions) {
            child(n, t.url, String.valueOf(t.type).toLowerCase(java.util.Locale.ROOT)
                    + " " + describe(t.attributes), requested);
        }
        return n;
    }

    private void child(Node parent, String url, String role, Set<String> requested) {
        if (url == null || parent.children.size() >= MAX_CHILDREN) return;
        for (Node c : parent.children) {
            if (c.url.equals(url)) return;
        }
        progress.step("Reading " + Urls.label(url));
        // A child the page requested itself keeps its own headers.
        Capture own = parent.source;
        for (Capture c : captured) {
            if (c.url.equals(url)) own = c;
        }
        parent.children.add(load(url, own, role.trim(), requested));
    }

    /** Reads only the start of the init section and of the first segment. */
    private void probe(Node n) {
        probeOne(n, "init section", n.playlist.map);
        probeOne(n, "first segment", n.playlist.firstSegment);
    }

    private void probeOne(Node n, String what, String url) {
        if (url == null) return;
        progress.step("Checking " + what + " on " + Urls.host(url));
        Fetcher.Response r = fetcher.get(url, n.source, Fetcher.Mode.ALL, PROBE_BYTES, true);
        Probe p = new Probe();
        p.what = what;
        p.url = url;
        p.outcome = r.outcome();
        p.contentType = r.contentType;
        p.redirectHosts = r.redirectHosts;
        if (r.ok()) {
            p.format = Sniffer.describe(r.body);
            matrix(url, n.source, r.sentCookie, p.matrix, PROBE_BYTES, true);
        }
        n.probes.add(p);
    }

    /** Repeats a successful request with parts removed, to see what the server needs. */
    private void matrix(String url, Capture source, boolean hadCookie,
            Map<Fetcher.Mode, String> out, int limit, boolean firstBytesOnly) {
        for (Fetcher.Mode mode : new Fetcher.Mode[] {Fetcher.Mode.NO_COOKIE,
                Fetcher.Mode.NO_REFERER, Fetcher.Mode.AGENT_ONLY}) {
            if (mode == Fetcher.Mode.NO_COOKIE && !hadCookie) continue;
            out.put(mode, fetcher.get(url, source, mode, limit, firstBytesOnly).outcome());
        }
    }

    static String describe(Map<String, String> a) {
        StringBuilder s = new StringBuilder();
        for (String key : new String[] {"RESOLUTION", "FRAME-RATE", "BANDWIDTH", "CODECS",
                "NAME", "LANGUAGE", "DEFAULT", "AUDIO"}) {
            String v = a.get(key);
            if (v == null || v.contains("://")) continue;
            if (v.length() > 60) v = v.substring(0, 60);
            if (s.length() > 0) s.append(", ");
            s.append(key.toLowerCase(java.util.Locale.ROOT)).append('=').append(v);
        }
        return s.toString();
    }
}
