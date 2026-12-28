package com.example.hlstrial;

import java.net.URI;
import java.util.Map;
import java.util.TreeMap;

/** Summarises a playlist without keeping URL paths, queries or tokens. Plain Java. */
final class PlaylistReport {
    private PlaylistReport() {
    }

    static String describe(String text, String baseUrl) {
        if (!text.replace("\uFEFF", "").trim().startsWith("#EXTM3U")) {
            return "Not a playlist (no #EXTM3U). Length: " + text.length();
        }
        Map<String, Integer> tags = new TreeMap<>();
        Map<String, Integer> hosts = new TreeMap<>();
        Map<String, Integer> extensions = new TreeMap<>();
        Map<String, Integer> methods = new TreeMap<>();
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("#EXT")) {
                int colon = line.indexOf(':');
                String tag = colon < 0 ? line : line.substring(0, colon);
                count(tags, tag);
                if (tag.equals("#EXT-X-KEY")) {
                    int m = line.indexOf("METHOD=");
                    if (m >= 0) count(methods, line.substring(m + 7).split(",")[0]);
                }
            } else if (!line.isEmpty() && !line.startsWith("#")) {
                try {
                    URI uri = URI.create(baseUrl).resolve(line.replace(" ", "%20"));
                    count(hosts, String.valueOf(uri.getHost()));
                    count(extensions, extension(uri.getPath()));
                } catch (IllegalArgumentException e) {
                    count(hosts, "(unreadable address)");
                }
            }
        }
        return "Tags: " + tags + "\nHosts: " + hosts + "\nExtensions: " + extensions
                + "\nEncryption: " + (methods.isEmpty() ? "none declared" : methods.toString());
    }

    private static String extension(String path) {
        if (path == null) return "(none)";
        String name = path.substring(path.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1);
        return ext.matches("[A-Za-z0-9]{1,5}") ? ext.toLowerCase(java.util.Locale.ROOT) : "(none)";
    }

    private static void count(Map<String, Integer> map, String key) {
        Integer old = map.get(key);
        map.put(key, old == null ? 1 : old + 1);
    }
}
