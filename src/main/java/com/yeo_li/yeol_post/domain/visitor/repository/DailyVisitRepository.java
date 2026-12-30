package com.yeo_li.yeol_post.domain.visitor.repository;

import com.yeo_li.yeol_post.domain.visitor.domain.DailyVisit;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface DailyVisitRepository extends JpaRepository<DailyVisit, Long> {

    @Query("SELECT COALESCE(SUM(d.visitCount), 0) FROM DailyVisit d")
    long sumVisitCount();

    List<DailyVisit> findAllByVisitDateBetween(LocalDate from, LocalDate to);

    DailyVisit findDailyVisitByVisitDate(LocalDate visitDate);
}
