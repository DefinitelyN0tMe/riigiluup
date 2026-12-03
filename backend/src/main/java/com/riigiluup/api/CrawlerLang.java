package com.riigiluup.api;

import java.util.Locale;

/**
 * Language of a crawler page. Estonian is the site's default and lives at the bare URL; Russian and
 * English live at the same path with {@code ?lng=ru} / {@code ?lng=en}, the parameter the SPA itself
 * reads, so a link a bot cites opens the site in the same language for a person.
 */
enum CrawlerLang {
    ET("et", "et_EE"),
    RU("ru", "ru_RU"),
    EN("en", "en_US");

    final String code;
    final String ogLocale;

    CrawlerLang(String code, String ogLocale) {
        this.code = code;
        this.ogLocale = ogLocale;
    }

    /** {@code ?lng=} value to a language; anything missing or unknown is Estonian. */
    static CrawlerLang of(String lng) {
        if (lng == null) return ET;
        return switch (lng.trim().toLowerCase(Locale.ROOT)) {
            case "ru" -> RU;
            case "en" -> EN;
            default -> ET;
        };
    }

    Locale locale() {
        return this == EN ? Locale.ENGLISH : Locale.forLanguageTag(code);
    }

    /** The URL of {@code path} in this language: bare for Estonian, {@code ?lng=xx} otherwise. */
    String url(String path) {
        return CrawlerContent.SITE + path + (this == ET ? "" : "?lng=" + code);
    }

    /** Pick the string for this language. */
    String t(String et, String ru, String en) {
        return switch (this) {
            case ET -> et;
            case RU -> ru;
            case EN -> en;
        };
    }
}
