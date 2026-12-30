package com.yeo_li.yeol_post.domain.stats.domain;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

public enum StatsSource {
    GOOGLE, NAVER, GITHUB, DIRECT, OTHER;

    private static final Pattern GOOGLE_HOST =
        Pattern.compile("(^|.+\\.)google\\.(com|[a-z]{2}|(co|com)\\.[a-z]{2})");

    public static StatsSource fromReferer(String referer) {
        if (referer == null || referer.isBlank()) {
            return DIRECT;
        }

        String address = referer.strip();
        int schemeEnd = address.indexOf("://");
        if (schemeEnd < 0) {
            return OTHER;
        }

        URI uri;
        try {
            int authorityStart = schemeEnd + 3;
            String authority = address.substring(authorityStart).split("[/?#]", 2)[0];
            uri = URI.create(address.substring(0, authorityStart) + authority);
        } catch (IllegalArgumentException e) {
            return OTHER;
        }
        if (uri.getHost() == null) {
            return OTHER;
        }

        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        if (("android-app".equalsIgnoreCase(uri.getScheme())
            && "com.google.android.googlequicksearchbox".equals(host))
            || GOOGLE_HOST.matcher(host).matches()) {
            return GOOGLE;
        }
        if (host.equals("naver.com") || host.endsWith(".naver.com")) {
            return NAVER;
        }
        if (host.equals("github.com")) {
            return GITHUB;
        }
        return OTHER;
    }
}
