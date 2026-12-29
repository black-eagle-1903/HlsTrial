package io.github.blackeagle1903.hlstrial;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Playlist parser. Plain Java. */
final class Hls {
    static final class Variant {
        String url;
        final Map<String, String> attributes = new LinkedHashMap<>();
    }

    static final class Rendition {
        String type;
        String url; // null when the track is inside the variant stream
        final Map<String, String> attributes = new LinkedHashMap<>();
    }

    static final class Playlist {
        boolean valid;
        boolean master;
        boolean ended;
        boolean byteRange;
        int segments;
        int discontinuities;
        double seconds;
        String targetDuration;
        String type;
        String firstSegment;
        String map;
        final List<Variant> variants = new ArrayList<>();
        final List<Rendition> renditions = new ArrayList<>();
        final Map<String, Integer> tags = new TreeMap<>();
        final Map<String, Integer> hosts = new TreeMap<>();
        final Map<String, Integer> extensions = new TreeMap<>();
        final Map<String, Integer> keys = new TreeMap<>();
    }

    private Hls() {
    }

    static Playlist parse(String text, String baseUrl) {
        Playlist p = new Playlist();
        String clean = text.replace("\uFEFF", "").trim();
        if (!clean.startsWith("#EXTM3U")) return p;
        p.valid = true;
        Variant pending = null;
        for (String raw : clean.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXT")) {
                int colon = line.indexOf(':');
                String tag = colon < 0 ? line : line.substring(0, colon);
                String value = colon < 0 ? "" : line.substring(colon + 1);
                count(p.tags, tag);
                switch (tag) {
                    case "#EXT-X-STREAM-INF":
                        p.master = true;
                        pending = new Variant();
                        pending.attributes.putAll(attributes(value));
                        break;
                    case "#EXT-X-MEDIA": {
                        p.master = true;
                        Rendition r = new Rendition();
                        r.attributes.putAll(attributes(value));
                        r.type = r.attributes.get("TYPE");
                        String uri = r.attributes.remove("URI");
                        if (uri != null) r.url = resolve(baseUrl, uri);
                        p.renditions.add(r);
                        break;
                    }
                    case "#EXT-X-KEY":
                    case "#EXT-X-SESSION-KEY": {
                        Map<String, String> a = attributes(value);
                        String format = a.get("KEYFORMAT");
                        count(p.keys, a.get("METHOD") + (format == null ? "" : " / " + format));
                        break;
                    }
                    case "#EXT-X-MAP": {
                        String uri = attributes(value).get("URI");
                        if (uri != null && p.map == null) p.map = resolve(baseUrl, uri);
                        break;
                    }
                    case "#EXTINF":
                        try {
                            p.seconds += Double.parseDouble(value.split(",")[0].trim());
                        } catch (NumberFormatException | ArrayIndexOutOfBoundsException ignored) {
                            // A broken duration only affects the total.
                        }
                        break;
                    case "#EXT-X-BYTERANGE":
                        p.byteRange = true;
                        break;
                    case "#EXT-X-DISCONTINUITY":
                        p.discontinuities++;
                        break;
                    case "#EXT-X-ENDLIST":
                        p.ended = true;
                        break;
                    case "#EXT-X-TARGETDURATION":
                        p.targetDuration = value;
                        break;
                    case "#EXT-X-PLAYLIST-TYPE":
                        p.type = value;
                        break;
                    default:
                        break;
                }
            } else if (!line.startsWith("#")) {
                String url = resolve(baseUrl, line);
                if (pending != null) {
                    pending.url = url;
                    p.variants.add(pending);
                    pending = null;
                } else {
                    p.segments++;
                    if (url == null) {
                        count(p.hosts, "(unreadable address)");
                    } else {
                        if (p.firstSegment == null) p.firstSegment = url;
                        count(p.hosts, Urls.host(url));
                        count(p.extensions, Urls.extension(url));
                    }
                }
            }
        }
        return p;
    }

    /** Returns null for anything that is not an http or https address. */
    static String resolve(String base, String reference) {
        try {
            URI uri = URI.create(base).resolve(escape(reference));
            String scheme = String.valueOf(uri.getScheme()).toLowerCase(Locale.ROOT);
            return scheme.equals("http") || scheme.equals("https") ? uri.toString() : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String escape(String s) {
        return s.replace(" ", "%20").replace("|", "%7C").replace("{", "%7B")
                .replace("}", "%7D").replace("[", "%5B").replace("]", "%5D");
    }

    static Map<String, String> attributes(String s) {
        Map<String, String> out = new LinkedHashMap<>();
        int i = 0;
        while (i < s.length()) {
            int eq = s.indexOf('=', i);
            if (eq < 0) break;
            String name = s.substring(i, eq).trim();
            int end;
            String value;
            if (eq + 1 < s.length() && s.charAt(eq + 1) == '"') {
                end = s.indexOf('"', eq + 2);
                if (end < 0) end = s.length();
                value = s.substring(eq + 2, end);
                end = s.indexOf(',', end);
            } else {
                end = s.indexOf(',', eq + 1);
                value = s.substring(eq + 1, end < 0 ? s.length() : end).trim();
            }
            out.put(name, value);
            if (end < 0) break;
            i = end + 1;
        }
        return out;
    }

    static void count(Map<String, Integer> map, String key) {
        Integer old = map.get(key);
        map.put(key, old == null ? 1 : old + 1);
    }
}
