package io.github.blackeagle1903.hlstrial;

import java.util.List;
import java.util.Map;

/**
 * Text for sharing. Contains host names, extensions, tags and header names; never URL paths,
 * queries, cookie values or header values other than the browser's User-Agent. Plain Java.
 */
final class Report {
    private Report() {
    }

    static String build(String environment, RequestLog log, List<Analyzer.Node> roots) {
        StringBuilder s = new StringBuilder("HlsTrial diagnostic report\n");
        s.append(environment).append('\n');
        s.append("Captured playlist addresses: ").append(log.playlists()).append("\n\n");
        if (roots == null) {
            s.append("Playlists were not analysed.\n");
        } else if (roots.isEmpty()) {
            s.append("No playlist could be read.\n");
        } else {
            for (int i = 0; i < roots.size(); i++) node(s, "P" + (i + 1), roots.get(i), "");
        }
        s.append('\n').append(log.summary());
        return s.toString();
    }

    private static void node(StringBuilder s, String id, Analyzer.Node n, String pad) {
        Hls.Playlist p = n.playlist;
        String kind = p == null || !p.valid ? "unreadable" : p.master ? "master" : "media";
        s.append(pad).append(id).append(" [").append(kind).append("] ").append(n.role)
                .append("\n").append(pad).append("  host=").append(Urls.host(n.url))
                .append(" ext=").append(Urls.extension(n.url))
                .append(n.url.contains("?") ? " has-query" : "")
                .append(n.requestedByPage ? " requested-by-page" : " from-master-only").append('\n');
        s.append(pad).append("  result=").append(n.outcome).append(" type=").append(n.contentType)
                .append('\n');
        s.append(pad).append("  sent=").append(n.sentHeaders).append('\n');
        if (n.redirectHosts != null && !n.redirectHosts.isEmpty()) {
            s.append(pad).append("  redirected-to=").append(n.redirectHosts).append('\n');
        }
        if (n.note != null) s.append(pad).append("  ").append(n.note).append('\n');
        matrix(s, n.matrix, pad);
        if (p != null && p.valid) {
            s.append(pad).append("  tags=").append(p.tags).append('\n');
            if (!p.keys.isEmpty()) s.append(pad).append("  encryption=").append(p.keys).append('\n');
            if (p.master) {
                s.append(pad).append("  variants=").append(p.variants.size())
                        .append(" tracks=").append(p.renditions.size()).append('\n');
            } else {
                s.append(pad).append("  segments=").append(p.segments)
                        .append(" seconds=").append(Math.round(p.seconds))
                        .append(" target=").append(p.targetDuration)
                        .append(" type=").append(p.type)
                        .append(p.ended ? " ended" : " LIVE-or-unfinished")
                        .append(p.byteRange ? " byterange" : "")
                        .append(p.map != null ? " init-section" : "")
                        .append(" discontinuities=").append(p.discontinuities).append('\n');
                s.append(pad).append("  segment-hosts=").append(p.hosts).append('\n');
                s.append(pad).append("  segment-extensions=").append(p.extensions).append('\n');
            }
        }
        for (Analyzer.Probe probe : n.probes) {
            s.append(pad).append("  ").append(probe.what).append(": host=")
                    .append(Urls.host(probe.url)).append(" ext=").append(Urls.extension(probe.url))
                    .append(" result=").append(probe.outcome)
                    .append(" type=").append(probe.contentType)
                    .append(" format=").append(probe.format).append('\n');
            if (probe.redirectHosts != null && !probe.redirectHosts.isEmpty()) {
                s.append(pad).append("    redirected-to=").append(probe.redirectHosts).append('\n');
            }
            matrix(s, probe.matrix, pad + "  ");
        }
        for (int i = 0; i < n.children.size(); i++) {
            node(s, id + "." + (i + 1), n.children.get(i), pad + "  ");
        }
    }

    private static void matrix(StringBuilder s, Map<Fetcher.Mode, String> matrix, String pad) {
        for (Map.Entry<Fetcher.Mode, String> e : matrix.entrySet()) {
            s.append(pad).append("  ").append(e.getKey().label).append(": ")
                    .append(e.getValue()).append('\n');
        }
    }
}
