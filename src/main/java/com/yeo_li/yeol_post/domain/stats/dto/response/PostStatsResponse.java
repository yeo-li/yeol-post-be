package com.yeo_li.yeol_post.domain.stats.dto.response;

import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod.Unit;
import com.yeo_li.yeol_post.domain.stats.domain.StatsSource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PostStatsResponse(
    LocalDate recordedFrom,
    LocalDate from,
    LocalDate to,
    Unit unit,
    Post post,
    Summary summary,
    Summary previous,
    List<Bucket> buckets,
    List<Source> sources
) {

    public record Post(
        long postId, String title, Long categoryId, String categoryName, LocalDateTime publishedAt,
        long totalViewCount
    ) {}

    public record Summary(long readerCount, long viewCount, long likeCount, long commentCount) {}

    public record Bucket(LocalDate date, Integer hour, long readerCount, long viewCount) {}

    public record Source(StatsSource source, long readerCount) {}
}
