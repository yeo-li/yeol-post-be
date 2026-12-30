package com.yeo_li.yeol_post.domain.visitor.service;

import com.yeo_li.yeol_post.domain.post.repository.PostRepository;
import com.yeo_li.yeol_post.domain.visitor.command.AccessLogCreateCommand;
import com.yeo_li.yeol_post.domain.visitor.dto.response.VisitorResponse;
import com.yeo_li.yeol_post.domain.visitor.facade.AccessLogRepositoryFacade;
import com.yeo_li.yeol_post.domain.visitor.facade.DailyVisitRepositoryFacade;
import com.yeo_li.yeol_post.domain.visitor.repository.ExcludedVisitorRepository;
import java.net.URI;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VisitorService {

    private static final Pattern POST_PATH = Pattern.compile("/posts/([0-9]+)/?");

    private final AccessLogRepositoryFacade accessLogRepositoryFacade;
    private final DailyVisitRepositoryFacade dailyVisitRepositoryFacade;
    private final VisitorStatsService visitorStatsService;
    private final ExcludedVisitorRepository excludedVisitorRepository;
    private final PostRepository postRepository;


    // 방문자 접근 기록 수집 기능
    @Transactional
    public void saveAccessLog(AccessLogCreateCommand command) {
        if (command.admin()) {
            excludedVisitorRepository.insertIfAbsent(command.visitorId());
            return;
        }
        if (command.crawler() || excludedVisitorRepository.exists(command.visitorId())) {
            return;
        }

        Long postId = parsePostId(command.pageUrl());
        if (postId != null && !postRepository.existsById(postId)) {
            postId = null;
        }
        accessLogRepositoryFacade.save(command.toEntity(postId));
        visitorStatsService.saveDailyVisitorKey(command.visitorId());
    }

    private Long parsePostId(String pageUrl) {
        if (pageUrl == null) {
            return null;
        }
        try {
            URI uri = URI.create(pageUrl.split("[?#]", 2)[0]);
            if (uri.getHost() == null || !("https".equalsIgnoreCase(uri.getScheme())
                || "http".equalsIgnoreCase(uri.getScheme()))) {
                return null;
            }
            Matcher matcher = POST_PATH.matcher(uri.getRawPath());
            return matcher.matches() ? Long.parseLong(matcher.group(1)) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // 하루 방문자 수 및 누적 방문자 수 조회 기능
    public VisitorResponse getVisitorCount() {
        Long totalVisitorCount = dailyVisitRepositoryFacade.countTotalCount();
        Long todayVisitorCount = dailyVisitRepositoryFacade.countTodayCount(LocalDate.now());
        return new VisitorResponse(totalVisitorCount, todayVisitorCount);
    }
}
