package com.yeo_li.yeol_post.domain.stats.domain;

import com.yeo_li.yeol_post.global.common.response.code.resultCode.ErrorStatus;
import com.yeo_li.yeol_post.global.common.response.exception.GeneralException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.regex.Pattern;

public record StatsPeriod(LocalDate from, LocalDate to) {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Pattern DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    public static StatsPeriod parse(String from, String to, LocalDate today) {
        try {
            if (DATE.matcher(from).matches() && DATE.matcher(to).matches()) {
                StatsPeriod period = new StatsPeriod(LocalDate.parse(from), LocalDate.parse(to));
                if (period.from().getYear() > 0 && !period.from().isAfter(period.to())
                    && !period.to().isAfter(today) && period.days() <= 366) {
                    return period;
                }
            }
        } catch (DateTimeParseException e) {
            throw new GeneralException(ErrorStatus.VALIDATION_ERROR, e);
        }
        throw new GeneralException(ErrorStatus.VALIDATION_ERROR);
    }

    public static LocalDate today() {
        return LocalDate.now(SEOUL);
    }

    public LocalDateTime start() {
        return from.atStartOfDay();
    }

    public LocalDateTime until() {
        return to.plusDays(1).atStartOfDay();
    }

    public StatsPeriod previous() {
        return new StatsPeriod(from.minusDays(days()), from.minusDays(1));
    }

    public Unit unit() {
        return days() <= 62 ? Unit.DAY : Unit.MONTH;
    }

    private long days() {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    public enum Unit {
        DAY, MONTH;

        public LocalDate bucketOf(LocalDate date) {
            return this == DAY ? date : date.withDayOfMonth(1);
        }

        public LocalDate nextBucket(LocalDate date) {
            return this == DAY ? date.plusDays(1) : date.plusMonths(1);
        }
    }
}
