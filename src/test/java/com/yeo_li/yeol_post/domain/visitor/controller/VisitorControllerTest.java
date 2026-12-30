package com.yeo_li.yeol_post.domain.visitor.controller;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yeo_li.yeol_post.domain.post.repository.PostRepository;
import com.yeo_li.yeol_post.domain.user.service.UserOAuth2UserService;
import com.yeo_li.yeol_post.domain.visitor.domain.DailyVisit;
import com.yeo_li.yeol_post.domain.visitor.dto.VisitorCommandFactory;
import com.yeo_li.yeol_post.domain.visitor.facade.AccessLogRepositoryFacade;
import com.yeo_li.yeol_post.domain.visitor.facade.DailyVisitRepositoryFacade;
import com.yeo_li.yeol_post.domain.visitor.repository.DailyVisitRepository;
import com.yeo_li.yeol_post.domain.visitor.repository.ExcludedVisitorRepository;
import com.yeo_li.yeol_post.domain.visitor.service.VisitorService;
import com.yeo_li.yeol_post.domain.visitor.service.VisitorStatsService;
import com.yeo_li.yeol_post.global.config.SecurityConfig;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(properties = {
    "app.frontend.origin=https://blog.yeo-li.com",
    "spring.security.oauth2.client.registration.kakao.redirect-uri={baseUrl}/login/oauth2/code/{registrationId}",
    "spring.security.oauth2.client.registration.kakao.authorization-grant-type=authorization_code"
})
@ContextConfiguration(classes = {
    VisitorController.class, VisitorService.class, DailyVisitRepositoryFacade.class, SecurityConfig.class
})
class VisitorControllerTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DailyVisitRepository dailyVisitRepository;

    @MockitoBean
    private VisitorCommandFactory visitorCommandFactory;

    @MockitoBean
    private AccessLogRepositoryFacade accessLogRepositoryFacade;

    @MockitoBean
    private VisitorStatsService visitorStatsService;

    @MockitoBean
    private ExcludedVisitorRepository excludedVisitorRepository;

    @MockitoBean
    private PostRepository postRepository;

    @MockitoBean
    private UserOAuth2UserService userOAuth2UserService;

    @Test
    void 비로그인_요청에_누적과_최근_30일의_방문자_수를_반환한다() throws Exception {
        LocalDate today = LocalDate.now(SEOUL);
        LocalDate from = today.minusDays(29);
        when(dailyVisitRepository.sumVisitCount()).thenReturn(120L);
        when(dailyVisitRepository.findAllByVisitDateBetween(from, today)).thenReturn(List.of(
            dailyVisit(today, 8), dailyVisit(from.plusDays(2), 12), dailyVisit(from, 4)));

        mvc.perform(get("/api/v1/visitors"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("COMMON200"))
            .andExpect(jsonPath("$.result.totalVisitorCount").value(120))
            .andExpect(jsonPath("$.result.todayVisitorCount").value(8))
            .andExpect(jsonPath("$.result.recentDays").value(hasSize(30)))
            .andExpect(jsonPath("$.result.recentDays[*].date").value(
                is(from.datesUntil(today.plusDays(1)).map(LocalDate::toString).toList())))
            .andExpect(jsonPath("$.result.recentDays[0].visitorCount").value(4))
            .andExpect(jsonPath("$.result.recentDays[1].visitorCount").value(0))
            .andExpect(jsonPath("$.result.recentDays[2].visitorCount").value(12))
            .andExpect(jsonPath("$.result.recentDays[29].visitorCount").value(8));
    }

    @Test
    void 최근_30일에_기록이_없으면_오늘을_포함해_모두_0이다() throws Exception {
        LocalDate today = LocalDate.now(SEOUL);
        when(dailyVisitRepository.sumVisitCount()).thenReturn(17L);
        when(dailyVisitRepository.findAllByVisitDateBetween(today.minusDays(29), today))
            .thenReturn(List.of());

        mvc.perform(get("/api/v1/visitors"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalVisitorCount").value(17))
            .andExpect(jsonPath("$.result.todayVisitorCount").value(0))
            .andExpect(jsonPath("$.result.recentDays").value(hasSize(30)))
            .andExpect(jsonPath("$.result.recentDays[29].date").value(today.toString()))
            .andExpect(jsonPath("$.result.recentDays[*].visitorCount").value(everyItem(is(0))));
    }

    private DailyVisit dailyVisit(LocalDate date, long count) {
        DailyVisit dailyVisit = new DailyVisit();
        dailyVisit.setVisitDate(date);
        dailyVisit.setVisitCount(count);
        return dailyVisit;
    }
}
