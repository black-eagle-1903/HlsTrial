package io.github.blackeagle1903.hlstrial;

import java.nio.charset.StandardCharsets;

/** Real format from the first bytes, whatever the extension says. Plain Java. */
final class Sniffer {
    private Sniffer() {
    }

    static String describe(byte[] b) {
        if (b.length == 0) return "empty";
        String head = new String(b, 0, Math.min(b.length, 64), StandardCharsets.ISO_8859_1);
        if (tsAt(b, 0)) return "MPEG-TS";
        if (b.length >= 8) {
            String box = head.substring(4, 8);
            if (box.equals("ftyp") || box.equals("styp") || box.equals("moof")
                    || box.equals("moov") || box.equals("sidx")) {
                return "fMP4 (" + box + " box)";
            }
        }
        String disguise = null;
        if (head.startsWith("\u0089PNG")) disguise = "PNG";
        else if (head.startsWith("\u00ff\u00d8\u00ff")) disguise = "JPEG";
        else if (head.startsWith("GIF8")) disguise = "GIF";
        else if (head.startsWith("BM")) disguise = "BMP";
        for (int i = 1; i < b.length - 376 && i < 4096; i++) {
            if (tsAt(b, i)) {
                return (disguise == null ? "unknown" : disguise) + " header, MPEG-TS from byte " + i;
            }
        }
        if (disguise != null) return disguise + " header, no TS sync in the first bytes";
        if (head.startsWith("ID3")) return "ID3 (packed audio)";
        if (head.startsWith("WEBVTT")) return "WebVTT";
        if (head.startsWith("#EXTM3U")) return "playlist";
        if (head.trim().startsWith("<")) return "HTML or XML (probably an error page)";
        if (head.trim().startsWith("{")) return "JSON";
        return "unrecognised (possibly encrypted)";
    }

    private static boolean tsAt(byte[] b, int i) {
        return b.length > i + 376 && b[i] == 0x47 && b[i + 188] == 0x47 && b[i + 376] == 0x47;
    }
}
