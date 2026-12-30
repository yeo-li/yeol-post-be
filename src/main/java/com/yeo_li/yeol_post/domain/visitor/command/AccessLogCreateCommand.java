package com.yeo_li.yeol_post.domain.visitor.command;

import com.yeo_li.yeol_post.domain.visitor.domain.AccessLog;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AccessLogCreateCommand(
    @NotNull UUID visitorId,
    @NotNull String visitorHash,
    String referer,
    String osType,
    String browserType,
    String pageUrl,
    boolean admin,
    boolean crawler
) {

    public AccessLog toEntity(Long postId) {
        AccessLog accessLog = new AccessLog();
        accessLog.setVisitorId(visitorId);
        accessLog.setVisitorHash(visitorHash);
        accessLog.setReferer(truncateUrl(referer));
        accessLog.setOsType(osType);
        accessLog.setBrowserType(browserType);
        accessLog.setPageUrl(truncateUrl(pageUrl));
        accessLog.setPostId(postId);

        return accessLog;
    }

    private String truncateUrl(String url) {
        if (url == null || url.codePointCount(0, url.length()) <= 255) {
            return url;
        }
        return url.substring(0, url.offsetByCodePoints(0, 255));
    }
}
