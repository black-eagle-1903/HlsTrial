package io.github.blackeagle1903.hlstrial;

import java.util.LinkedHashMap;
import java.util.Map;

/** One request seen in the page. Held in memory only. Plain Java. */
final class Capture {
    final String url;
    final Map<String, String> headers = new LinkedHashMap<>();
    final boolean suspect;

    Capture(String url, Map<String, String> requestHeaders, boolean suspect) {
        this.url = url;
        if (requestHeaders != null) headers.putAll(requestHeaders);
        this.suspect = suspect;
    }

    String header(String name) {
        for (Map.Entry<String, String> e : headers.entrySet()) {
            if (e.getKey().equalsIgnoreCase(name)) return e.getValue();
        }
        return null;
    }
}
