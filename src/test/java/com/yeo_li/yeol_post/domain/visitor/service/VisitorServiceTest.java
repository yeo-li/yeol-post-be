package com.yeo_li.yeol_post.domain.visitor.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.yeo_li.yeol_post.domain.post.repository.PostRepository;
import com.yeo_li.yeol_post.domain.visitor.command.AccessLogCreateCommand;
import com.yeo_li.yeol_post.domain.visitor.domain.AccessLog;
import com.yeo_li.yeol_post.domain.visitor.dto.VisitorCommandFactory;
import com.yeo_li.yeol_post.domain.visitor.facade.AccessLogRepositoryFacade;
import com.yeo_li.yeol_post.domain.visitor.repository.ExcludedVisitorRepository;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class VisitorServiceTest {

    private final UUID visitorId = UUID.randomUUID();

    @Mock
    private AccessLogRepositoryFacade accessLogRepositoryFacade;
    @Mock
    private VisitorStatsService visitorStatsService;
    @Mock
    private ExcludedVisitorRepository excludedVisitorRepository;
    @Mock
    private PostRepository postRepository;
    @InjectMocks
    private VisitorService visitorService;

    @Test
    void 관리자_브라우저는_로그아웃_후에도_집계에서_제외한다() {
        MockHttpServletRequest request = request();
        request.addUserRole("ADMIN");
        visitorService.saveAccessLog(factory().from(request, "https://blog.yeo-li.com/posts/42"));
        verify(excludedVisitorRepository).insertIfAbsent(visitorId);
        when(excludedVisitorRepository.exists(visitorId)).thenReturn(true);

        visitorService.saveAccessLog(factory().from(request(), "https://blog.yeo-li.com/posts/42"));

        verifyNoInteractions(accessLogRepositoryFacade, visitorStatsService, postRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GoogleBot", "CRAWLER", "spider", "HeadlessChrome", "Chrome-Lighthouse"})
    void 검색_로봇은_접근_로그와_일별_집계에서_제외한다(String userAgent) {
        MockHttpServletRequest request = request();
        request.addHeader("User-Agent", userAgent);

        visitorService.saveAccessLog(factory().from(request, "https://blog.yeo-li.com/"));

        verifyNoInteractions(accessLogRepositoryFacade, visitorStatsService);
    }

    @Test
    void 실제_글의_번호를_저장하고_긴_주소는_자른다() {
        when(postRepository.existsById(42L)).thenReturn(true);
        String landingPage = "https://blog.yeo-li.com/posts/42/?utm=" + "x".repeat(300);
        visitorService.saveAccessLog(new AccessLogCreateCommand(
            visitorId, "hash", "https://naver.com/" + "x".repeat(300),
            null, null, landingPage, false, false));

        ArgumentCaptor<AccessLog> log = ArgumentCaptor.forClass(AccessLog.class);
        verify(accessLogRepositoryFacade).save(log.capture());
        assertThat(log.getValue().getPostId()).isEqualTo(42L);
        assertThat(log.getValue().getPageUrl()).isEqualTo(landingPage.substring(0, 255));
        assertThat(log.getValue().getReferer()).hasSize(255);
        verify(visitorStatsService).saveDailyVisitorKey(visitorId);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://blog.yeo-li.com/?redirect=/posts/42",
        "https://blog.yeo-li.com/#/posts/42",
        "https://blog.yeo-li.com/posts/42/comments",
        "https://blog.yeo-li.com/posts/99999999999999999999999999",
        "https://blog.yeo-li.com/posts/77"
    })
    void 글_경로가_아니거나_없는_글이면_글_번호_없이_기록한다(String pageUrl) {
        visitorService.saveAccessLog(factory().from(request(), pageUrl));

        verify(accessLogRepositoryFacade).save(argThat(log -> log.getPostId() == null));
        verify(visitorStatsService).saveDailyVisitorKey(visitorId);
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("YP-Visitor-Id", visitorId.toString()));
        return request;
    }

    private VisitorCommandFactory factory() {
        VisitorCommandFactory factory = new VisitorCommandFactory();
        ReflectionTestUtils.setField(factory, "visitorHmacSecret", "test-key");
        return factory;
    }
}
