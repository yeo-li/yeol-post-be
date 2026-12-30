package com.yeo_li.yeol_post.domain.visitor.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "방문자 통계 응답")
public record VisitorResponse(
    @Schema(description = "누적 방문자 수", example = "20240")
    Long totalVisitorCount,
    @Schema(description = "오늘 방문자 수", example = "312")
    Long todayVisitorCount,
    @Schema(description = "한국 시간 기준 오늘을 포함한 최근 30일의 방문자 수, 오래된 날짜순")
    List<DailyVisitorCount> recentDays
) {

    public record DailyVisitorCount(LocalDate date, long visitorCount) {}
}
