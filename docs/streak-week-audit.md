# 기존 스트릭 주차 확인

`weekly_streak`의 실제 시작일을 서울 시간으로 읽어 저장된 연도와 주차를 ISO 주차와 비교한다.
다음 쿼리에서 반환되는 행이 주차 보정 대상이다. 시간대 설정과 조회는 같은 MySQL 세션에서 실행한다.

```sql
SET SESSION time_zone = '+09:00';

WITH streak_weeks AS (
    SELECT id, start_date_time, year, week_number,
           YEARWEEK(start_date_time, 3) AS iso_year_week
    FROM weekly_streak
)
SELECT id, start_date_time, year, week_number,
       iso_year_week DIV 100 AS expected_year,
       MOD(iso_year_week, 100) AS expected_week_number
FROM streak_weeks
WHERE year <> iso_year_week DIV 100
   OR week_number <> MOD(iso_year_week, 100)
ORDER BY start_date_time DESC, id DESC;
```

`streak_status`를 대조할 때는 실제 주간 기록과 상태 생성 시각을 함께 확인한다.
월요일에 초기화된 상태는 직전 주의 기록이므로 생성 시각의 주차만으로 기존 상태를 보정하면 안 된다.
