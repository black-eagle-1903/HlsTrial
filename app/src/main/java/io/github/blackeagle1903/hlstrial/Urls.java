package io.github.blackeagle1903.hlstrial;

import java.net.URI;
import java.util.Locale;

/** Small URL helpers. Plain Java. */
final class Urls {
    private Urls() {
    }

    static String host(String url) {
        try {
            String h = URI.create(url.replace(" ", "%20").replace("|", "%7C")).getHost();
            if (h != null) return h;
        } catch (IllegalArgumentException ignored) {
            // Fall through to the manual split below.
        }
        int start = url.indexOf("://");
        if (start < 0) return "(unknown)";
        String rest = url.substring(start + 3).split("[/?#]", 2)[0];
        return rest.substring(rest.lastIndexOf('@') + 1).split(":", 2)[0];
    }

    private static String path(String url) {
        String s = url.split("[?#]", 2)[0];
        int start = s.indexOf("://");
        int slash = s.indexOf('/', start < 0 ? 0 : start + 3);
        return slash < 0 ? "/" : s.substring(slash);
    }

    static String name(String url) {
        String p = path(url);
        return p.substring(p.lastIndexOf('/') + 1);
    }

    static String extension(String url) {
        String name = name(url);
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1);
        return ext.matches("[A-Za-z0-9]{1,5}") ? ext.toLowerCase(Locale.ROOT) : "(none)";
    }

    /** scheme://authority/ — the only form of a Referer that may go to another host. */
    static String origin(String url) {
        int start = url.indexOf("://");
        if (start < 0) return "";
        String rest = url.substring(start + 3).split("[/?#]", 2)[0];
        return url.substring(0, start) + "://" + rest.substring(rest.lastIndexOf('@') + 1) + "/";
    }

    /** Host and a shortened file name. Queries are never shown. */
    static String label(String url) {
        String name = name(url);
        if (name.length() > 32) name = name.substring(0, 14) + "…" + name.substring(name.length() - 14);
        return host(url) + " / " + name;
    }

    /** True when the address is obviously a playlist. */
    static boolean looksLikePlaylist(String url) {
        return url.toLowerCase(Locale.ROOT).contains("m3u8");
    }

    /** Extension-less or disguised playlists: confirmed only after reading them. */
    static boolean mightBePlaylist(String url) {
        String ext = extension(url);
        if (!(ext.equals("(none)") || ext.equals("txt") || ext.equals("php"))) return false;
        String p = path(url).toLowerCase(Locale.ROOT);
        return p.contains("playlist") || p.contains("master") || p.contains("manifest")
                || p.contains("/hls");
    }
}
