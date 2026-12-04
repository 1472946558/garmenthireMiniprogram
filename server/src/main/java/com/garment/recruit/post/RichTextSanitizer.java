package com.garment.recruit.post;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

public final class RichTextSanitizer {
    private static final Safelist ALLOWED = Safelist.none()
            .addTags("p", "br", "strong", "b", "em", "i", "u", "ul", "ol", "li", "blockquote");

    private RichTextSanitizer() {}

    public static String sanitize(String html) {
        if (html == null) return "";
        return Jsoup.clean(html, ALLOWED);
    }

    public static String plain(String html) {
        if (html == null) return "";
        return Jsoup.parse(html).text();
    }
}
