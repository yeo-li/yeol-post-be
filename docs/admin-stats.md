# 관리자 통계 운영

Liquibase 020은 기존 방문 로그에서 글 URL의 경로를 확인해 존재하는 글의 ID를 채운다.
배포 이후에는 관리자 세션으로 방문 기록 API를 호출한 브라우저가 자동으로 통계에서
제외된다. 이전 관리자 브라우저도 제외하려면 020을 적용한 다음 아래 쿼리로 후보를 확인한다.

```sql
SELECT a.visitor_id AS visitorId,
       COUNT(*) AS totalViews,
       SUM(CASE WHEN a.page_url LIKE 'https://blog.yeo-li.com/admin%' THEN 1 ELSE 0 END) AS adminViews,
       MIN(a.created_at) AS firstAt,
       MAX(a.created_at) AS lastAt
FROM access_log a
GROUP BY a.visitor_id
HAVING adminViews > 0
ORDER BY adminViews DESC;
```

관리 화면 기록이 1~2회뿐인 후보는 건너뛰고, 관리자 소유로 확인한 브라우저만 등록한다.
잘못 등록했다면 `excluded_visitor`에서 해당 ID를 삭제하면 기존 방문이 다시 집계된다.

```sql
INSERT IGNORE INTO excluded_visitor (visitor_id, created_at, updated_at)
VALUES (:confirmedVisitorId, UTC_TIMESTAMP(6) + INTERVAL 9 HOUR, UTC_TIMESTAMP(6) + INTERVAL 9 HOUR);
```
