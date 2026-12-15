package io.musicshutpost.tiksave;

import java.util.regex.*;

public final class Links {
    private static final Pattern LINK = Pattern.compile(
        "(?i)https://(?:(?:vm|vt)\\.tiktok\\.com/[a-z0-9_-]+|(?:www\\.|m\\.)?tiktok\\.com/(?:@[a-z0-9_.-]+/video/[0-9]+|t/[a-z0-9_-]+))/?" +
        "(?=$|[?&#\\s),!])");
    public static String extract(String text) {
        Matcher m = LINK.matcher(text);
        return m.find() ? m.group() : "";
    }
}
