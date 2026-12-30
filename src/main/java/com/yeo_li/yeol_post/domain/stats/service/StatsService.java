package com.yeo_li.yeol_post.domain.stats.service;

import com.yeo_li.yeol_post.domain.category.Category;
import com.yeo_li.yeol_post.domain.post.domain.Post;
import com.yeo_li.yeol_post.domain.post.repository.PostRepository;
import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod;
import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod.Unit;
import com.yeo_li.yeol_post.domain.stats.domain.StatsSource;
import com.yeo_li.yeol_post.domain.stats.dto.response.PostStatsResponse;
import com.yeo_li.yeol_post.domain.stats.dto.response.StatsResponse;
import com.yeo_li.yeol_post.domain.stats.repository.StatsRepository;
import com.yeo_li.yeol_post.domain.stats.repository.StatsRepository.Bucket;
import com.yeo_li.yeol_post.domain.stats.repository.StatsRepository.Visits;
import com.yeo_li.yeol_post.global.common.response.code.resultCode.ErrorStatus;
import com.yeo_li.yeol_post.global.common.response.exception.GeneralException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class StatsService {

    private final StatsRepository statsRepository;
    private final PostRepository postRepository;

    public StatsResponse getStats(String from, String to, String requestedUnit) {
        LocalDateTime now = StatsPeriod.now();
        LocalDate today = now.toLocalDate();
        StatsPeriod period = StatsPeriod.parse(from, to, today);
        Unit unit = period.unit(requestedUnit);
        LocalDate recordedFrom = statsRepository.recordedFrom();
        StatsPeriod previous = previousPeriod(period, recordedFrom);

        Visits visits = statsRepository.visits(period, null);
        Visits todayVisits = period.from().equals(today) ? visits
            : statsRepository.visits(new StatsPeriod(today, today), null);
        List<StatsResponse.Post> posts = statsRepository.posts(period, previous).stream()
            .map(post -> new StatsResponse.Post(post.postId(), post.title(), post.categoryId(),
                post.categoryName(), post.publishedAt(), post.readerCount(), post.viewCount(),
                post.previousReaderCount()))
            .toList();
        Map<LocalDateTime, List<StatsResponse.PublishedPost>> publications = publications(period, posts, unit);
        Map<LocalDateTime, Visits> byBucket = visitsByBucket(period, null, unit);
        List<StatsResponse.Bucket> buckets = new ArrayList<>();

        for (LocalDateTime start : period.bucketStarts(unit, now)) {
            Visits bucket = byBucket.getOrDefault(start, Visits.EMPTY);
            Integer hour = unit == Unit.HOUR ? start.getHour() : null;
            buckets.add(new StatsResponse.Bucket(start.toLocalDate(), hour, bucket.visitorCount(),
                bucket.readerCount(), publications.getOrDefault(start, List.of())));
        }

        List<StatsResponse.Source> sources = sources(period, null, visits.visitorCount()).stream()
            .map(source -> new StatsResponse.Source(source.getKey(), source.getValue()))
            .toList();
        return new StatsResponse(recordedFrom, period.from(), period.to(), unit,
            new StatsResponse.Today(todayVisits.visitorCount(), todayVisits.readerCount()),
            summary(period, visits),
            previous == null ? null : summary(previous, statsRepository.visits(previous, null)),
            buckets, posts, sources);
    }

    public PostStatsResponse getPostStats(long postId, String from, String to, String requestedUnit) {
        LocalDateTime now = StatsPeriod.now();
        StatsPeriod period = StatsPeriod.parse(from, to, now.toLocalDate());
        Unit unit = period.unit(requestedUnit);
        Post post = postRepository.findByIdAndIsPublishedTrueAndIsDeletedFalse(postId)
            .orElseThrow(() -> new GeneralException(ErrorStatus.RESOURCE_NOT_FOUND));
        Category category = post.getCategory();
        LocalDateTime publishedAt = post.getPublishedAt();
        PostStatsResponse.Post postInfo = new PostStatsResponse.Post(postId, post.getTitle(),
            category == null ? null : category.getId(), category == null ? null : category.getCategoryName(),
            publishedAt, post.getViews() == null ? 0 : post.getViews());

        LocalDate recordedFrom = statsRepository.recordedFrom();
        StatsPeriod previous = previousPeriod(period, recordedFrom);
        if (publishedAt == null || (previous != null
            && previous.from().isBefore(publishedAt.toLocalDate()))) {
            previous = null;
        }

        Visits visits = statsRepository.visits(period, postId);
        Map<LocalDateTime, Visits> byBucket = visitsByBucket(period, postId, unit);
        List<PostStatsResponse.Bucket> buckets = new ArrayList<>();

        for (LocalDateTime start : period.bucketStarts(unit, now)) {
            Visits bucket = byBucket.getOrDefault(start, Visits.EMPTY);
            Integer hour = unit == Unit.HOUR ? start.getHour() : null;
            buckets.add(new PostStatsResponse.Bucket(start.toLocalDate(), hour, bucket.readerCount(),
                bucket.viewCount()));
        }

        List<PostStatsResponse.Source> sources = sources(period, postId, visits.readerCount()).stream()
            .map(source -> new PostStatsResponse.Source(source.getKey(), source.getValue()))
            .toList();
        return new PostStatsResponse(recordedFrom, period.from(), period.to(), unit, postInfo,
            postSummary(period, postId, visits),
            previous == null ? null : postSummary(previous, postId, statsRepository.visits(previous, postId)),
            buckets, sources);
    }

    private StatsPeriod previousPeriod(StatsPeriod period, LocalDate recordedFrom) {
        StatsPeriod previous = period.previous();
        return recordedFrom == null || previous.from().isBefore(recordedFrom) ? null : previous;
    }

    private StatsResponse.Summary summary(StatsPeriod period, Visits visits) {
        return new StatsResponse.Summary(visits.visitorCount(), visits.readerCount(), visits.viewCount(),
            statsRepository.likes(period, null), statsRepository.comments(period, null),
            statsRepository.subscribers(period));
    }

    private PostStatsResponse.Summary postSummary(StatsPeriod period, long postId, Visits visits) {
        return new PostStatsResponse.Summary(visits.readerCount(), visits.viewCount(),
            statsRepository.likes(period, postId), statsRepository.comments(period, postId));
    }

    private Map<LocalDateTime, List<StatsResponse.PublishedPost>> publications(StatsPeriod period,
        List<StatsResponse.Post> posts, Unit unit) {
        Map<LocalDateTime, List<StatsResponse.PublishedPost>> byBucket = new HashMap<>();
        for (StatsResponse.Post post : posts) {
            if (post.publishedAt() != null && !post.publishedAt().isBefore(period.start())
                && post.publishedAt().isBefore(period.until())) {
                LocalDateTime bucket = unit.bucketOf(post.publishedAt());
                byBucket.computeIfAbsent(bucket, key -> new ArrayList<>())
                    .add(new StatsResponse.PublishedPost(post.postId(), post.title()));
            }
        }
        return byBucket;
    }

    private Map<LocalDateTime, Visits> visitsByBucket(StatsPeriod period, Long postId, Unit unit) {
        return statsRepository.buckets(period, postId, unit).stream()
            .collect(Collectors.toMap(Bucket::start, Bucket::visits));
    }

    private List<Map.Entry<StatsSource, Long>> sources(StatsPeriod period, Long postId, long audience) {
        if (audience == 0) {
            return List.of();
        }

        Map<StatsSource, Long> counts = new EnumMap<>(StatsSource.class);
        long attributed = 0;
        for (StatsRepository.RefererCount row : statsRepository.referers(period, postId)) {
            counts.merge(StatsSource.fromReferer(row.referer()), row.visitorCount(), Long::sum);
            attributed += row.visitorCount();
        }
        if (attributed < audience) {
            counts.merge(StatsSource.DIRECT, audience - attributed, Long::sum);
        }
        return counts.entrySet().stream()
            .sorted(Comparator.<Map.Entry<StatsSource, Long>, Boolean>comparing(
                    entry -> entry.getKey() == StatsSource.OTHER)
                .thenComparing(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                .thenComparing(Map.Entry.comparingByKey()))
            .toList();
    }
}
