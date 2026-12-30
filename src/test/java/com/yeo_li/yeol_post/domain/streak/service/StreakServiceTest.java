package com.yeo_li.yeol_post.domain.streak.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.yeo_li.yeol_post.domain.streak.domain.StreakStatus;
import com.yeo_li.yeol_post.domain.streak.domain.WeeklyStreak;
import com.yeo_li.yeol_post.domain.streak.facade.StreakStatusRepositoryFacade;
import com.yeo_li.yeol_post.domain.streak.facade.WeeklyStreakRepositoryFacade;
import com.yeo_li.yeol_post.domain.streak.repository.WeeklyStreakRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StreakServiceTest {

    @Mock
    private WeeklyStreakRepositoryFacade weeklyStreakRepositoryFacade;

    @Mock
    private StreakStatusRepositoryFacade streakStatusRepositoryFacade;

    @Mock
    private WeeklyStreakRepository weeklyStreakRepository;

    @InjectMocks
    private StreakService streakService;

    @ParameterizedTest
    @CsvSource({
        "2025-12-29T05:59:59, 2025-12-22T06:00, 2025, 52",
        "2025-12-29T06:00:00, 2025-12-29T06:00, 2026, 1",
        "2026-01-01T14:00:00, 2025-12-29T06:00, 2026, 1",
        "2026-01-05T06:00:00, 2026-01-05T06:00, 2026, 2",
        "2026-12-28T06:00:00, 2026-12-28T06:00, 2026, 53",
        "2027-01-01T12:00:00, 2026-12-28T06:00, 2026, 53",
        "2027-01-04T06:00:00, 2027-01-04T06:00, 2027, 1"
    })
    void 연말_경계에서도_주간_기록과_스트릭_상태는_같은_ISO_주차를_저장한다(
        LocalDateTime eventTime, LocalDateTime expectedStart, int expectedYear, int expectedWeek) {
        when(streakStatusRepositoryFacade.findLatest())
            .thenReturn(StreakStatus.builder().currentStreakLength(2).maxStreakLength(3).build());

        streakService.createWeeklyStreak(eventTime);
        streakService.createStreakStatus(eventTime);
        streakService.createInitStreakStatus(eventTime);

        ArgumentCaptor<WeeklyStreak> weekly = ArgumentCaptor.forClass(WeeklyStreak.class);
        verify(weeklyStreakRepository).save(weekly.capture());
        assertThat(weekly.getValue().getStartDateTime()).isEqualTo(expectedStart);
        assertThat(weekly.getValue().getYear()).isEqualTo(expectedYear);
        assertThat(weekly.getValue().getWeekNumber()).isEqualTo(expectedWeek);

        ArgumentCaptor<StreakStatus> statuses = ArgumentCaptor.forClass(StreakStatus.class);
        verify(streakStatusRepositoryFacade, times(2)).save(statuses.capture());
        assertThat(statuses.getAllValues()).allSatisfy(status -> {
            assertThat(status.getYear()).isEqualTo(expectedYear);
            assertThat(status.getWeekNumber()).isEqualTo(expectedWeek);
        });
    }
}
