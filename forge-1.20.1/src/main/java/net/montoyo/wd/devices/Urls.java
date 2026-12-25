package net.montoyo.wd.devices;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Turns whatever was typed into the address bar into a URL. */
public final class Urls {
    public static final String HOME = "https://www.google.com";

    private Urls() {
    }

    public static String normalize(String input) {
        String s = input == null ? "" : input.trim();
        if (s.isEmpty())
            return HOME;
        if (s.matches("(?i)^(https?://|about:|mod://|webdisplays://).*"))
            return s;
        boolean looksLikeAddress = !s.contains(" ") && (s.contains(".") || s.startsWith("localhost"));
        if (looksLikeAddress)
            return "https://" + s;
        return HOME + "/search?q=" + URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
