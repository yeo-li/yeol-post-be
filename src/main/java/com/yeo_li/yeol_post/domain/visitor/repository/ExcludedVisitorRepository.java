package com.yeo_li.yeol_post.domain.visitor.repository;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ExcludedVisitorRepository {

    private final JdbcClient jdbc;

    public void insertIfAbsent(UUID visitorId) {
        jdbc.sql("""
                INSERT IGNORE INTO excluded_visitor (visitor_id, created_at, updated_at)
                VALUES (:visitorId, UTC_TIMESTAMP(6) + INTERVAL 9 HOUR, UTC_TIMESTAMP(6) + INTERVAL 9 HOUR)
                """)
            .param("visitorId", visitorId.toString())
            .update();
    }

    public boolean exists(UUID visitorId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM excluded_visitor WHERE visitor_id = :visitorId)")
            .param("visitorId", visitorId.toString())
            .query(Boolean.class)
            .single();
    }
}
