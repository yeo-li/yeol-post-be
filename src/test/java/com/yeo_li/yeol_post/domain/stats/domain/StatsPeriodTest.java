package com.yeo_li.yeol_post.domain.stats.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod.Unit;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StatsPeriodTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);

    @Test
    void 양끝을_포함해_1일은_시간별_2일부터_92일까지는_일별_93일부터_월별이다() {
        StatsPeriod hourly = StatsPeriod.parse("2026-01-01", "2026-01-01", TODAY);
        StatsPeriod twoDays = StatsPeriod.parse("2026-01-01", "2026-01-02", TODAY);
        StatsPeriod daily = StatsPeriod.parse("2026-01-01", "2026-04-02", TODAY);
        StatsPeriod monthly = StatsPeriod.parse("2026-01-01", "2026-04-03", TODAY);

        assertThat(hourly.unit()).isEqualTo(Unit.HOUR);
        assertThat(twoDays.unit()).isEqualTo(Unit.DAY);
        assertThat(daily.unit()).isEqualTo(Unit.DAY);
        assertThat(monthly.unit()).isEqualTo(Unit.MONTH);
        assertThat(daily.previous()).isEqualTo(
            new StatsPeriod(LocalDate.of(2025, 10, 1), LocalDate.of(2025, 12, 31)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 12, 23})
    void 오늘_시간별_버킷은_현재_시간까지_채운다(int hour) {
        StatsPeriod period = new StatsPeriod(TODAY, TODAY);

        assertThat(period.bucketStarts(period.unit(), TODAY.atTime(hour, 42)))
            .hasSize(hour + 1)
            .extracting(LocalDateTime::getHour)
            .startsWith(0)
            .endsWith(hour);
    }

    @Test
    void 지난_날의_시간별_버킷은_자정부터_23시까지_채운다() {
        LocalDate yesterday = TODAY.minusDays(1);
        StatsPeriod period = new StatsPeriod(yesterday, yesterday);

        assertThat(period.bucketStarts(period.unit(), TODAY.atStartOfDay()))
            .hasSize(24)
            .startsWith(yesterday.atStartOfDay())
            .endsWith(yesterday.atTime(23, 0));
    }

    @Test
    void 시간별_요청은_최대_30일까지_일자마다_시간_칸을_반환한다() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        StatsPeriod period = new StatsPeriod(from, from.plusDays(29));
        Unit unit = period.unit("HOUR");

        assertThat(unit).isEqualTo(Unit.HOUR);
        assertThat(period.bucketStarts(unit, TODAY.atStartOfDay()))
            .hasSize(720)
            .startsWith(from.atStartOfDay())
            .endsWith(period.to().atTime(23, 0));
    }

    @Test
    void 오늘까지_여러_날을_조회하면_지난_날은_23시까지_오늘은_현재_시간까지_채운다() {
        LocalDate yesterday = TODAY.minusDays(1);
        StatsPeriod period = new StatsPeriod(yesterday, TODAY);
        var buckets = period.bucketStarts(period.unit("HOUR"), TODAY.atTime(2, 15));

        assertThat(buckets)
            .hasSize(27)
            .startsWith(yesterday.atStartOfDay())
            .endsWith(yesterday.atTime(23, 0), TODAY.atStartOfDay(), TODAY.atTime(1, 0), TODAY.atTime(2, 0));
    }

    @Test
    void 최대_366일을_허용하고_다음날_자정을_종료_경계로_사용한다() {
        StatsPeriod period = StatsPeriod.parse("2024-01-01", "2024-12-31", TODAY);

        assertThat(period.unit()).isEqualTo(Unit.MONTH);
        assertThat(period.until()).isEqualTo(LocalDate.of(2025, 1, 1).atStartOfDay());
    }
}
