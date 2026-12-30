package com.yeo_li.yeol_post.domain.stats.repository;

import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod;
import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod.Unit;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StatsRepository {

    private static final String VISIT_COUNTS = """
        COUNT(DISTINCT a.visitor_id) AS visitor_count,
        COUNT(DISTINCT CASE WHEN a.post_id IS NOT NULL THEN a.visitor_id END) AS reader_count,
        COUNT(a.post_id) AS view_count
        """;
    private static final String VISITS_IN_PERIOD = """
        FROM access_log a
        WHERE a.created_at >= :start AND a.created_at < :until
          AND NOT EXISTS (SELECT 1 FROM excluded_visitor e WHERE e.visitor_id = a.visitor_id)
        """;
    private static final String POST_FILTER = " AND a.post_id = :postId\n";

    private static final String INTERNAL_REFERERS =
        "^https?://(blog[.]yeo-li[.]com|api[.]yeo-li[.]com|kauth[.]kakao[.]com|accounts[.]kakao[.]com)"
            + "[.]?(:[0-9]+)?([/?#]|$)";

    private final JdbcClient jdbc;

    public LocalDate recordedFrom() {
        return jdbc.sql("""
                SELECT DATE(a.created_at)
                FROM access_log a
                WHERE a.created_at IS NOT NULL
                  AND NOT EXISTS (SELECT 1 FROM excluded_visitor e WHERE e.visitor_id = a.visitor_id)
                ORDER BY a.created_at
                LIMIT 1
                """)
            .query(LocalDate.class)
            .optional()
            .orElse(null);
    }

    public Visits visits(StatsPeriod period, Long postId) {
        return forPeriod("SELECT " + VISIT_COUNTS + VISITS_IN_PERIOD + postFilter(postId),
            period, postId)
            .query((rs, rowNum) -> new Visits(rs.getLong("visitor_count"),
                rs.getLong("reader_count"), rs.getLong("view_count")))
            .single();
    }

    public List<Bucket> buckets(StatsPeriod period, Long postId, Unit unit) {
        String dateExpression = switch (unit) {
            case HOUR, DAY -> "DATE_FORMAT(a.created_at, '%Y-%m-%d')";
            case MONTH -> "DATE_FORMAT(a.created_at, '%Y-%m-01')";
        };
        String hourExpression = unit == Unit.HOUR ? "HOUR(a.created_at)" : "0";
        String sql = "SELECT " + dateExpression + " AS bucket_date, " + hourExpression + " AS bucket_hour, "
            + VISIT_COUNTS + VISITS_IN_PERIOD + postFilter(postId)
            + " GROUP BY bucket_date, bucket_hour";
        return forPeriod(sql, period, postId)
            .query((rs, rowNum) -> new Bucket(
                LocalDate.parse(rs.getString("bucket_date")).atTime(rs.getInt("bucket_hour"), 0),
                new Visits(rs.getLong("visitor_count"), rs.getLong("reader_count"),
                    rs.getLong("view_count"))))
            .list();
    }

    public List<RankedPost> posts(StatsPeriod period, StatsPeriod previous) {
        return forPeriod("""
                SELECT p.id AS post_id, p.title, p.category_id, c.category_name, p.published_at,
                       COALESCE(r.reader_count, 0) AS reader_count,
                       COALESCE(r.view_count, 0) AS view_count,
                       COALESCE(r.previous_reader_count, 0) AS previous_reader_count
                FROM post p
                LEFT JOIN category c ON c.id = p.category_id
                LEFT JOIN (
                    SELECT a.post_id,
                           COUNT(DISTINCT CASE WHEN a.created_at >= :start THEN a.visitor_id END) AS reader_count,
                           COUNT(CASE WHEN a.created_at >= :start THEN 1 END) AS view_count,
                           COUNT(DISTINCT CASE WHEN a.created_at < :start THEN a.visitor_id END) AS previous_reader_count
                    FROM access_log a
                    WHERE a.created_at >= :previousStart AND a.created_at < :until
                      AND a.post_id IS NOT NULL
                      AND NOT EXISTS (SELECT 1 FROM excluded_visitor e WHERE e.visitor_id = a.visitor_id)
                    GROUP BY a.post_id
                ) r ON r.post_id = p.id
                WHERE p.is_published = TRUE AND p.is_deleted = FALSE
                ORDER BY reader_count DESC, view_count DESC, p.published_at DESC, p.id DESC
                """, period, null)
            .param("previousStart", previous == null ? period.start() : previous.start())
            .query((rs, rowNum) -> new RankedPost(
                rs.getLong("post_id"), rs.getString("title"), rs.getObject("category_id", Long.class),
                rs.getString("category_name"), rs.getObject("published_at", LocalDateTime.class),
                rs.getLong("reader_count"), rs.getLong("view_count"),
                previous == null ? null : rs.getLong("previous_reader_count")))
            .list();
    }

    public List<RefererCount> referers(StatsPeriod period, Long postId) {
        String readerFilter = postId == null ? "" : """
                  AND b.visitor_id IN (
                      SELECT v.visitor_id FROM access_log v
                      WHERE v.post_id = :postId AND v.created_at >= :start AND v.created_at < :until
                  )
                """;
        String sql = """
            SELECT a.referer, COUNT(*) AS visitor_count
            FROM access_log a
            JOIN (
                SELECT b.id, ROW_NUMBER() OVER (
                    PARTITION BY b.visitor_id ORDER BY b.created_at, b.id
                ) AS visit_order
                FROM access_log b
                WHERE b.created_at >= :start AND b.created_at < :until
                  AND NOT EXISTS (SELECT 1 FROM excluded_visitor e WHERE e.visitor_id = b.visitor_id)
                  AND (b.referer IS NULL OR NOT REGEXP_LIKE(LOWER(TRIM(b.referer)), :internalReferers))
            """ + readerFilter + """
            ) first_visit ON first_visit.id = a.id AND first_visit.visit_order = 1
            GROUP BY a.referer
            """;
        return forPeriod(sql, period, postId)
            .param("internalReferers", INTERNAL_REFERERS)
            .query((rs, rowNum) -> new RefererCount(rs.getString("referer"),
                rs.getLong("visitor_count")))
            .list();
    }

    public long likes(StatsPeriod period, Long postId) {
        return forPeriod("""
                SELECT COUNT(*)
                FROM likes a
                JOIN user u ON u.id = a.user_id
                WHERE a.created_at >= :start AND a.created_at < :until
                  AND u.role <> 'ADMIN'
                """ + postFilter(postId), period, postId)
            .query(Long.class)
            .single();
    }

    public long comments(StatsPeriod period, Long postId) {
        return forPeriod("""
                SELECT COUNT(*)
                FROM comment a
                LEFT JOIN user u ON u.id = a.user_id
                WHERE a.created_at >= :start AND a.created_at < :until
                  AND a.deleted_at IS NULL
                  AND (u.id IS NULL OR u.role <> 'ADMIN')
                """ + postFilter(postId), period, postId)
            .query(Long.class)
            .single();
    }

    public long subscribers(StatsPeriod period) {
        return forPeriod("""
                SELECT COUNT(*) FROM subscription
                WHERE subscribed_at >= :start AND subscribed_at < :until
                """, period, null)
            .query(Long.class)
            .single();
    }

    private String postFilter(Long postId) {
        return postId == null ? "" : POST_FILTER;
    }

    private JdbcClient.StatementSpec forPeriod(String sql, StatsPeriod period, Long postId) {
        JdbcClient.StatementSpec statement = jdbc.sql(sql)
            .param("start", period.start())
            .param("until", period.until());
        return postId == null ? statement : statement.param("postId", postId);
    }

    public record Visits(long visitorCount, long readerCount, long viewCount) {

        public static final Visits EMPTY = new Visits(0, 0, 0);
    }

    public record Bucket(LocalDateTime start, Visits visits) {}

    public record RankedPost(
        long postId, String title, Long categoryId, String categoryName, LocalDateTime publishedAt,
        long readerCount, long viewCount, Long previousReaderCount
    ) {}

    public record RefererCount(String referer, long visitorCount) {}
}
