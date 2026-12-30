package com.yeo_li.yeol_post.domain.stats.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.yeo_li.yeol_post.domain.post.domain.Post;
import com.yeo_li.yeol_post.domain.post.repository.PostRepository;
import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod;
import com.yeo_li.yeol_post.domain.stats.domain.StatsPeriod.Unit;
import com.yeo_li.yeol_post.domain.stats.repository.StatsRepository;
import com.yeo_li.yeol_post.domain.stats.repository.StatsRepository.Bucket;
import com.yeo_li.yeol_post.domain.stats.repository.StatsRepository.RankedPost;
import com.yeo_li.yeol_post.domain.stats.repository.StatsRepository.RefererCount;
import com.yeo_li.yeol_post.domain.stats.repository.StatsRepository.Visits;
import com.yeo_li.yeol_post.domain.stats.service.StatsService;
import com.yeo_li.yeol_post.domain.user.service.UserOAuth2UserService;
import com.yeo_li.yeol_post.global.common.response.exception.GlobalExceptionHandler;
import com.yeo_li.yeol_post.global.config.SecurityConfig;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(properties = {
    "app.frontend.origin=https://blog.yeo-li.com",
    "spring.security.oauth2.client.registration.kakao.redirect-uri={baseUrl}/login/oauth2/code/{registrationId}",
    "spring.security.oauth2.client.registration.kakao.authorization-grant-type=authorization_code"
})
@ContextConfiguration(classes = {
    StatsController.class, StatsService.class, SecurityConfig.class, GlobalExceptionHandler.class
})
class StatsControllerTest {

    private static final String STATS = "/api/v1/stats";
    private static final String POST_STATS = "/api/v1/stats/posts/{postId}";
    private static final LocalDate FROM = LocalDate.of(2026, 1, 1);
    private static final LocalDate TO = LocalDate.of(2026, 1, 3);
    private static final StatsPeriod PERIOD = new StatsPeriod(FROM, TO);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private StatsRepository statsRepository;

    @MockitoBean
    private PostRepository postRepository;

    @MockitoBean
    private UserOAuth2UserService userOAuth2UserService;

    @Test
    void 비로그인_요청은_카카오_로그인으로_이동한다() throws Exception {
        mvc.perform(get(STATS))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", endsWith("/oauth2/authorization/kakao")));
        mvc.perform(get(POST_STATS, 42))
            .andExpect(status().isFound());
    }

    @Test
    @WithMockUser(roles = "USER")
    void 일반_회원은_통계를_조회할_수_없다() throws Exception {
        mvc.perform(get(STATS)).andExpect(status().isForbidden());
        mvc.perform(get(POST_STATS, 42)).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 전체_통계는_빈_날과_비교_불가능한_기간을_표시한다() throws Exception {
        when(statsRepository.recordedFrom()).thenReturn(FROM);
        when(statsRepository.visits(PERIOD, null)).thenReturn(new Visits(5, 3, 4));
        LocalDate today = StatsPeriod.now().toLocalDate();
        when(statsRepository.visits(new StatsPeriod(today, today), null))
            .thenReturn(new Visits(7, 6, 9));
        when(statsRepository.buckets(PERIOD, null, Unit.DAY))
            .thenReturn(List.of(new Bucket(FROM.atStartOfDay(), new Visits(5, 3, 4))));
        when(statsRepository.posts(PERIOD, null))
            .thenReturn(List.of(new RankedPost(42, "공개 글", 3L, "개발", FROM.atStartOfDay(), 3, 4, null)));
        when(statsRepository.referers(PERIOD, null))
            .thenReturn(List.of(new RefererCount("https://others.example", 2),
                new RefererCount("https://www.google.co.kr/search", 1),
                new RefererCount("android-app://com.google.android.googlequicksearchbox/", 1)));

        MvcResult daily = mvc.perform(get(STATS).param("from", FROM.toString()).param("to", TO.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.is_success").value(true))
            .andExpect(jsonPath("$.code").value("COMMON200"))
            .andExpect(jsonPath("$.result.unit").value("DAY"))
            .andExpect(jsonPath("$.result.today.visitorCount").value(7))
            .andExpect(jsonPath("$.result.summary.visitorCount").value(5))
            .andExpect(jsonPath("$.result.summary.readerCount").value(3))
            .andExpect(jsonPath("$.result.previous").value(nullValue()))
            .andExpect(jsonPath("$.result.posts[0].previousReaderCount").value(nullValue()))
            .andExpect(jsonPath("$.result.buckets[0].publishedPosts[0].postId").value(42))
            .andExpect(jsonPath("$.result.buckets[0].hour").value(nullValue()))
            .andExpect(jsonPath("$.result.buckets[1].visitorCount").value(0))
            .andExpect(jsonPath("$.result.buckets[2].date").value(TO.toString()))
            .andExpect(jsonPath("$.result.sources[0].source").value("GOOGLE"))
            .andExpect(jsonPath("$.result.sources[0].visitorCount").value(2))
            .andExpect(jsonPath("$.result.sources[1].source").value("DIRECT"))
            .andExpect(jsonPath("$.result.sources[1].visitorCount").value(1))
            .andExpect(jsonPath("$.result.sources[2].source").value("OTHER"))
            .andExpect(jsonPath("$.result.sources[2].visitorCount").value(2))
            .andReturn();

        when(statsRepository.buckets(PERIOD, null, Unit.HOUR)).thenReturn(List.of(
            new Bucket(FROM.plusDays(1).atStartOfDay(), new Visits(2, 2, 2)),
            new Bucket(FROM.atStartOfDay(), new Visits(3, 1, 2))));

        MvcResult hourly = mvc.perform(get(STATS).param("from", FROM.toString()).param("to", TO.toString())
                .param("unit", "HOUR"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.unit").value("HOUR"))
            .andExpect(jsonPath("$.result.buckets").value(hasSize(72)))
            .andExpect(jsonPath("$.result.buckets[0].visitorCount").value(3))
            .andExpect(jsonPath("$.result.buckets[0].publishedPosts[0].postId").value(42))
            .andExpect(jsonPath("$.result.buckets[1].visitorCount").value(0))
            .andExpect(jsonPath("$.result.buckets[23].hour").value(23))
            .andExpect(jsonPath("$.result.buckets[24].date").value(FROM.plusDays(1).toString()))
            .andExpect(jsonPath("$.result.buckets[24].hour").value(0))
            .andExpect(jsonPath("$.result.buckets[24].visitorCount").value(2))
            .andExpect(jsonPath("$.result.buckets[71].date").value(TO.toString()))
            .andExpect(jsonPath("$.result.buckets[71].hour").value(23))
            .andReturn();

        assertThat(resultWithoutBuckets(hourly)).isEqualTo(resultWithoutBuckets(daily));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 글_통계는_출간일_전_비교를_숨기고_기존_누적_조회수를_반환한다() throws Exception {
        Post post = new Post();
        post.setTitle("공개 글");
        post.setPublishedAt(LocalDateTime.of(2025, 12, 31, 9, 0));
        post.setViews(167L);
        when(postRepository.findByIdAndIsPublishedTrueAndIsDeletedFalse(42L))
            .thenReturn(Optional.of(post));
        when(statsRepository.recordedFrom()).thenReturn(FROM.minusDays(10));
        when(statsRepository.visits(PERIOD, 42L)).thenReturn(new Visits(2, 2, 3));
        when(statsRepository.referers(PERIOD, 42L))
            .thenReturn(List.of(new RefererCount("https://search.naver.com", 1)));

        MvcResult daily = mvc.perform(get(POST_STATS, 42).param("from", FROM.toString()).param("to", TO.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.post.totalViewCount").value(167))
            .andExpect(jsonPath("$.result.summary.viewCount").value(3))
            .andExpect(jsonPath("$.result.buckets[0].hour").value(nullValue()))
            .andExpect(jsonPath("$.result.buckets[0].viewCount").value(0))
            .andExpect(jsonPath("$.result.previous").value(nullValue()))
            .andExpect(jsonPath("$.result.sources[0].source").value("NAVER"))
            .andExpect(jsonPath("$.result.sources[0].readerCount").value(1))
            .andExpect(jsonPath("$.result.sources[1].source").value("DIRECT"))
            .andExpect(jsonPath("$.result.sources[1].readerCount").value(1))
            .andReturn();

        when(statsRepository.buckets(PERIOD, 42L, Unit.HOUR)).thenReturn(List.of(
            new Bucket(FROM.atTime(11, 0), new Visits(1, 1, 2)),
            new Bucket(TO.atTime(11, 0), new Visits(1, 1, 1))));
        MvcResult hourly = mvc.perform(get(POST_STATS, 42).param("from", FROM.toString())
                .param("to", TO.toString()).param("unit", "HOUR"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.unit").value("HOUR"))
            .andExpect(jsonPath("$.result.buckets").value(hasSize(72)))
            .andExpect(jsonPath("$.result.buckets[11].viewCount").value(2))
            .andExpect(jsonPath("$.result.buckets[35].viewCount").value(0))
            .andExpect(jsonPath("$.result.buckets[59].date").value(TO.toString()))
            .andExpect(jsonPath("$.result.buckets[59].hour").value(11))
            .andExpect(jsonPath("$.result.buckets[59].viewCount").value(1))
            .andReturn();

        assertThat(resultWithoutBuckets(hourly)).isEqualTo(resultWithoutBuckets(daily));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 하루_전체_통계는_시간마다_방문자와_출간한_글을_표시한다() throws Exception {
        StatsPeriod period = new StatsPeriod(FROM, FROM);
        LocalDate today = StatsPeriod.now().toLocalDate();
        when(statsRepository.recordedFrom()).thenReturn(FROM);
        when(statsRepository.visits(period, null)).thenReturn(new Visits(2, 1, 3));
        when(statsRepository.visits(new StatsPeriod(today, today), null)).thenReturn(Visits.EMPTY);
        when(statsRepository.buckets(period, null, Unit.HOUR))
            .thenReturn(List.of(new Bucket(FROM.atTime(8, 0), new Visits(2, 1, 3))));
        when(statsRepository.posts(period, null))
            .thenReturn(List.of(new RankedPost(42, "공개 글", 3L, "개발", FROM.atTime(9, 30), 1, 3, null)));

        mvc.perform(get(STATS).param("from", FROM.toString()).param("to", FROM.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.unit").value("HOUR"))
            .andExpect(jsonPath("$.result.buckets").value(hasSize(24)))
            .andExpect(jsonPath("$.result.buckets[0].date").value(FROM.toString()))
            .andExpect(jsonPath("$.result.buckets[0].hour").value(0))
            .andExpect(jsonPath("$.result.buckets[8].visitorCount").value(2))
            .andExpect(jsonPath("$.result.buckets[8].publishedPosts").isEmpty())
            .andExpect(jsonPath("$.result.buckets[9].visitorCount").value(0))
            .andExpect(jsonPath("$.result.buckets[9].publishedPosts[0].postId").value(42))
            .andExpect(jsonPath("$.result.buckets[23].hour").value(23));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 하루_글_통계는_시간별_독자와_조회수를_표시한다() throws Exception {
        StatsPeriod period = new StatsPeriod(FROM, FROM);
        Post post = new Post();
        post.setTitle("공개 글");
        post.setPublishedAt(FROM.atStartOfDay());
        when(postRepository.findByIdAndIsPublishedTrueAndIsDeletedFalse(42L))
            .thenReturn(Optional.of(post));
        when(statsRepository.recordedFrom()).thenReturn(FROM);
        when(statsRepository.visits(period, 42L)).thenReturn(new Visits(2, 2, 4));
        when(statsRepository.buckets(period, 42L, Unit.HOUR)).thenReturn(List.of(
            new Bucket(FROM.atTime(23, 0), new Visits(2, 2, 3)),
            new Bucket(FROM.atStartOfDay(), new Visits(1, 1, 1))));

        mvc.perform(get(POST_STATS, 42).param("from", FROM.toString()).param("to", FROM.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.unit").value("HOUR"))
            .andExpect(jsonPath("$.result.buckets").value(hasSize(24)))
            .andExpect(jsonPath("$.result.buckets[0].hour").value(0))
            .andExpect(jsonPath("$.result.buckets[0].readerCount").value(1))
            .andExpect(jsonPath("$.result.buckets[1].viewCount").value(0))
            .andExpect(jsonPath("$.result.buckets[23].date").value(FROM.toString()))
            .andExpect(jsonPath("$.result.buckets[23].hour").value(23))
            .andExpect(jsonPath("$.result.buckets[23].readerCount").value(2))
            .andExpect(jsonPath("$.result.buckets[23].viewCount").value(3));
    }

    @ParameterizedTest
    @CsvSource({
        "HOUR, 2026-01-31",
        "DAY, 2026-01-03",
        "MONTH, 2026-01-03",
        "hour, 2026-01-03",
        "'', 2026-01-03"
    })
    @WithMockUser(roles = "ADMIN")
    void 허용되지_않는_단위나_시간별_기간은_두_API_모두_400을_반환한다(
        String unit, String to) throws Exception {
        mvc.perform(get(STATS).param("from", FROM.toString()).param("to", to).param("unit", unit))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION400"));
        mvc.perform(get(POST_STATS, 42).param("from", FROM.toString()).param("to", to).param("unit", unit))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION400"));
    }

    @ParameterizedTest
    @CsvSource({
        "2026-1-01, 2026-01-03",
        "2026-02-30, 2026-03-01",
        "2026-01-03, 2026-01-01",
        "2026-01-01, 9999-01-01",
        "2024-01-01, 2025-01-02",
        "2026-01-01+09:00, 2026-01-03",
        "0000-01-01, 0000-01-03"
    })
    @WithMockUser(roles = "ADMIN")
    void 날짜가_잘못되면_400을_반환한다(String from, String to) throws Exception {
        mvc.perform(get(STATS).param("from", from).param("to", to))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION400"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 필수_파라미터와_글_번호_오류는_400을_반환한다() throws Exception {
        mvc.perform(get(STATS).param("to", TO.toString()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION400"));
        mvc.perform(get(POST_STATS, "bad").param("from", FROM.toString()).param("to", TO.toString()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION400"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 예상하지_못한_서버_오류는_내부_예외_메시지를_반환하지_않는다() throws Exception {
        when(statsRepository.recordedFrom())
            .thenThrow(new DataAccessResourceFailureException("SELECT visitor_id FROM access_log"));

        mvc.perform(get(STATS).param("from", FROM.toString()).param("to", TO.toString()))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.code").value("GLOBAL500"))
            .andExpect(jsonPath("$.message").value("서버 오류"))
            .andExpect(jsonPath("$.result").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 조회할_수_없는_글은_404를_반환한다() throws Exception {
        mvc.perform(get(POST_STATS, 42).param("from", FROM.toString()).param("to", TO.toString()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RESOURCE404"));
    }

    private ObjectNode resultWithoutBuckets(MvcResult response) throws Exception {
        ObjectNode result = (ObjectNode) objectMapper.readTree(response.getResponse().getContentAsByteArray())
            .get("result");
        return result.remove(List.of("unit", "buckets"));
    }
}
