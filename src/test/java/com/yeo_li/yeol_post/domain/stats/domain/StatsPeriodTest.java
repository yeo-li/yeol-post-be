package com.yeo_li.yeol_post.domain.stats.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod.Unit;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class StatsPeriodTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);

    @Test
    void 양끝을_포함해_62일까지_일별_63일부터_월별이다() {
        StatsPeriod daily = StatsPeriod.parse("2026-01-01", "2026-03-03", TODAY);
        StatsPeriod monthly = StatsPeriod.parse("2026-01-01", "2026-03-04", TODAY);

        assertThat(daily.unit()).isEqualTo(Unit.DAY);
        assertThat(monthly.unit()).isEqualTo(Unit.MONTH);
        assertThat(daily.previous()).isEqualTo(
            new StatsPeriod(LocalDate.of(2025, 10, 31), LocalDate.of(2025, 12, 31)));
    }

    @Test
    void 최대_366일을_허용하고_다음날_자정을_종료_경계로_사용한다() {
        StatsPeriod period = StatsPeriod.parse("2024-01-01", "2024-12-31", TODAY);

        assertThat(period.unit()).isEqualTo(Unit.MONTH);
        assertThat(period.until()).isEqualTo(LocalDate.of(2025, 1, 1).atStartOfDay());
    }
}
