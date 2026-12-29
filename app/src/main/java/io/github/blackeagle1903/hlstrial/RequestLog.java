package io.github.blackeagle1903.hlstrial;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** What the page asked for. Summaries hold no paths, queries or header values. Plain Java. */
final class RequestLog {
    private static final int MAX_GROUPS = 300;
    private static final int MAX_CAPTURES = 60;

    private final Map<String, Integer> groups = new LinkedHashMap<>();
    private final Map<String, Set<String>> headerNames = new LinkedHashMap<>();
    private final Map<String, Integer> problems = new LinkedHashMap<>();
    private final Map<String, Capture> captures = new LinkedHashMap<>();

    synchronized void clear() {
        groups.clear();
        headerNames.clear();
        problems.clear();
        captures.clear();
    }

    synchronized void request(String method, String url, Map<String, String> headers) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return;
        String key = method + " " + Urls.host(url) + " ." + Urls.extension(url);
        if (groups.containsKey(key) || groups.size() < MAX_GROUPS) {
            Hls.count(groups, key);
            Set<String> names = headerNames.get(key);
            if (names == null) headerNames.put(key, names = new TreeSet<>());
            if (headers != null) names.addAll(headers.keySet());
        }
        if (!method.equalsIgnoreCase("GET")) return;
        boolean sure = Urls.looksLikePlaylist(url);
        if (!sure && !Urls.mightBePlaylist(url)) return;
        if (captures.containsKey(url) || captures.size() < MAX_CAPTURES) {
            captures.put(url, new Capture(url, headers, !sure));
        }
    }

    synchronized void problem(String what, String url) {
        String key = what + " " + Urls.host(url) + " ." + Urls.extension(url);
        if (problems.containsKey(key) || problems.size() < MAX_GROUPS) Hls.count(problems, key);
    }

    /** Certain playlists first, then guesses. */
    synchronized List<Capture> captures() {
        List<Capture> out = new ArrayList<>();
        for (Capture c : captures.values()) if (!c.suspect) out.add(c);
        for (Capture c : captures.values()) if (c.suspect) out.add(c);
        return out;
    }

    synchronized int playlists() {
        int n = 0;
        for (Capture c : captures.values()) if (!c.suspect) n++;
        return n;
    }

    synchronized String summary() {
        StringBuilder s = new StringBuilder("Requests made by the page (count, method, host, extension)\n");
        for (Map.Entry<String, Integer> e : groups.entrySet()) {
            s.append("  ").append(e.getValue()).append("x ").append(e.getKey())
                    .append("  headers=").append(headerNames.get(e.getKey())).append('\n');
        }
        s.append("\nProblems seen in the page\n");
        if (problems.isEmpty()) s.append("  none\n");
        for (Map.Entry<String, Integer> e : problems.entrySet()) {
            s.append("  ").append(e.getValue()).append("x ").append(e.getKey()).append('\n');
        }
        return s.toString();
    }
}
