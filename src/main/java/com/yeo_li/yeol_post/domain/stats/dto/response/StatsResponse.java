package com.yeo_li.yeol_post.domain.stats.dto.response;

import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod.Unit;
import com.yeo_li.yeol_post.domain.stats.domain.StatsSource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record StatsResponse(
    LocalDate recordedFrom,
    LocalDate from,
    LocalDate to,
    Unit unit,
    Today today,
    Summary summary,
    Summary previous,
    List<Bucket> buckets,
    List<Post> posts,
    List<Source> sources
) {

    public record Today(long visitorCount, long readerCount) {}

    public record Summary(
        long visitorCount, long readerCount, long viewCount, long likeCount,
        long commentCount, long subscriberCount
    ) {}

    public record Bucket(
        LocalDate date, Integer hour, long visitorCount, long readerCount, List<PublishedPost> publishedPosts
    ) {}

    public record PublishedPost(long postId, String title) {}

    public record Post(
        long postId, String title, Long categoryId, String categoryName, LocalDateTime publishedAt,
        long readerCount, long viewCount, Long previousReaderCount
    ) {}

    public record Source(StatsSource source, long visitorCount) {}
}
