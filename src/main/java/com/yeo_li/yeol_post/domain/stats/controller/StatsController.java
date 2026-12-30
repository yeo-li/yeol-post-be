package com.yeo_li.yeol_post.domain.stats.controller;

import com.yeo_li.yeol_post.domain.stats.dto.response.PostStatsResponse;
import com.yeo_li.yeol_post.domain.stats.dto.response.StatsResponse;
import com.yeo_li.yeol_post.domain.stats.service.StatsService;
import com.yeo_li.yeol_post.global.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stats")
@Tag(name = "Stats", description = "관리자 통계 API")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @GetMapping
    @Operation(summary = "전체 통계 조회", description = "관리자 전용. 한국 시간 기준 시작일과 종료일을 포함합니다.")
    public ApiResponse<StatsResponse> getStats(
        @Parameter(schema = @Schema(type = "string", format = "date")) @RequestParam("from") String from,
        @Parameter(schema = @Schema(type = "string", format = "date")) @RequestParam("to") String to,
        @Parameter(description = "30일 이하의 기간을 시간별로 조회", schema = @Schema(allowableValues = "HOUR"))
        @RequestParam(value = "unit", required = false) String unit) {
        return ApiResponse.onSuccess(statsService.getStats(from, to, unit));
    }

    @GetMapping("/posts/{postId}")
    @Operation(summary = "글 하나 통계 조회", description = "관리자 전용. 공개 글의 기간별 통계를 반환합니다.")
    public ApiResponse<PostStatsResponse> getPostStats(
        @PathVariable("postId") long postId,
        @Parameter(schema = @Schema(type = "string", format = "date")) @RequestParam("from") String from,
        @Parameter(schema = @Schema(type = "string", format = "date")) @RequestParam("to") String to,
        @Parameter(description = "30일 이하의 기간을 시간별로 조회", schema = @Schema(allowableValues = "HOUR"))
        @RequestParam(value = "unit", required = false) String unit) {
        return ApiResponse.onSuccess(statsService.getPostStats(postId, from, to, unit));
    }
}
