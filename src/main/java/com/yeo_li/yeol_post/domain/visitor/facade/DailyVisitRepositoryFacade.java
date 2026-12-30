package com.yeo_li.yeol_post.domain.visitor.facade;

import com.yeo_li.yeol_post.domain.visitor.domain.DailyVisit;
import com.yeo_li.yeol_post.domain.visitor.repository.DailyVisitRepository;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DailyVisitRepositoryFacade {

    private final DailyVisitRepository dailyVisitRepository;

    public Long countTotalCount() {
        return dailyVisitRepository.sumVisitCount();
    }

    public List<DailyVisit> findByVisitDateBetween(LocalDate from, LocalDate to) {
        return dailyVisitRepository.findAllByVisitDateBetween(from, to);
    }

    public DailyVisit findDailyVisitByVisitDate(LocalDate visitDate) {
        return dailyVisitRepository.findDailyVisitByVisitDate(visitDate);
    }

    public void save(DailyVisit dailyVisit) {
        dailyVisitRepository.save(dailyVisit);
    }

    public void saveAndFlush(DailyVisit dailyVisit) {
        dailyVisitRepository.saveAndFlush(dailyVisit);
    }

}
