package com.yeo_li.yeol_post.domain.stats.domain;

import com.yeo_li.yeol_post.global.common.response.code.resultCode.ErrorStatus;
import com.yeo_li.yeol_post.global.common.response.exception.GeneralException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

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

    public static LocalDateTime now() {
        return LocalDateTime.now(SEOUL);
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
        long days = days();
        if (days == 1) {
            return Unit.HOUR;
        }
        return days <= 92 ? Unit.DAY : Unit.MONTH;
    }

    public Unit unit(String requestedUnit) {
        if (requestedUnit == null) {
            return unit();
        }
        if (Unit.HOUR.name().equals(requestedUnit) && days() <= 30) {
            return Unit.HOUR;
        }
        throw new GeneralException(ErrorStatus.VALIDATION_ERROR);
    }

    public List<LocalDateTime> bucketStarts(Unit unit, LocalDateTime now) {
        LocalDateTime lastBucket = unit.bucketOf(to.equals(now.toLocalDate())
            ? now : to.atTime(LocalTime.MAX));
        return Stream.iterate(unit.bucketOf(start()), bucket -> !bucket.isAfter(lastBucket),
                unit::nextBucket)
            .toList();
    }

    private long days() {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    public enum Unit {
        HOUR, DAY, MONTH;

        public LocalDateTime bucketOf(LocalDateTime dateTime) {
            return switch (this) {
                case HOUR -> dateTime.truncatedTo(ChronoUnit.HOURS);
                case DAY -> dateTime.toLocalDate().atStartOfDay();
                case MONTH -> dateTime.toLocalDate().withDayOfMonth(1).atStartOfDay();
            };
        }

        public LocalDateTime nextBucket(LocalDateTime bucket) {
            return switch (this) {
                case HOUR -> bucket.plusHours(1);
                case DAY -> bucket.plusDays(1);
                case MONTH -> bucket.plusMonths(1);
            };
        }
    }
}
