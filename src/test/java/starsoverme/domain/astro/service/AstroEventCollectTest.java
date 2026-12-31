package starsoverme.domain.astro.service;
// 작성자 : 박도영, 작성일 : 2026-12-31

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import starsoverme.domain.astro.client.AstroEventClient;
import starsoverme.domain.astro.dto.AstroEventResponse;
import starsoverme.domain.astro.entity.AstroEventEntity;
import starsoverme.domain.astro.repository.AstroEventRepository;
import starsoverme.domain.auth.service.AuthService;
import starsoverme.exceptions.BusinessException;
import starsoverme.exceptions.ErrorCode;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

// 천문현상 수집 검증 (알림과 조회는 AstroEventServiceTest)
@ExtendWith(MockitoExtension.class)
class AstroEventCollectTest {
    private static final int COLLECT_MONTHS = 24;
    private static final YearMonth JANUARY = YearMonth.of(LocalDate.now(ZoneId.of("Asia/Seoul")).getYear(), 1);

    @Mock
    AstroEventClient astroEventClient;
    @Mock
    AstroEventRepository astroEventRepository;
    @Mock
    AuthService authService;
    @Mock
    ApplicationEventPublisher publisher;
    @InjectMocks
    AstroEventService astroEventService;
    @Captor
    ArgumentCaptor<List<AstroEventEntity>> captor;

    @Test
    @DisplayName("수집 : 월 요약은 1일 0시로, 일별 현상은 발생 시각으로 저장한다")
    void collectAstroEvent() {
        int year = JANUARY.getYear();
        given(astroEventClient.getAstroEventList(any())).willReturn(List.of());
        given(astroEventClient.getAstroEventList(JANUARY)).willReturn(List.of(
                new AstroEventResponse.Item(year + "01", null, "1월의 천문현상", "유성우를\n볼 수 있습니다."),
                new AstroEventResponse.Item(year + "0104", "5:30", null, "사분의자리 유성우 극대")));

        astroEventService.collectAstroEvent();

        verify(astroEventRepository).saveAll(captor.capture());
        AstroEventEntity monthly = captor.getValue().get(0);
        assertThat(monthly.isMonthly()).isTrue();
        assertThat(monthly.getOccurredAt()).isEqualTo(JANUARY.atDay(1).atStartOfDay());
        assertThat(monthly.getDescription()).isEqualTo("유성우를볼 수 있습니다.");
        AstroEventEntity daily = captor.getValue().get(1);
        assertThat(daily.isMonthly()).isFalse();
        assertThat(daily.getEventName()).isEqualTo("사분의자리 유성우 극대");
        assertThat(daily.getOccurredAt()).isEqualTo(JANUARY.atDay(4).atTime(5, 30));
    }

    @Test
    @DisplayName("수집 : 이미 저장된 달은 API 를 호출하지 않는다")
    void collectAstroEvent_alreadySaved() {
        given(astroEventRepository.existsByOccurredAtGreaterThanEqualAndOccurredAtLessThan(any(), any()))
                .willReturn(true);

        astroEventService.collectAstroEvent();

        verifyNoInteractions(astroEventClient);
        verify(astroEventRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("수집 : 한 달이 실패해도 나머지 달은 저장한다")
    void collectAstroEvent_continuesOnFailure() {
        given(astroEventClient.getAstroEventList(any())).willReturn(List.of(
                new AstroEventResponse.Item(JANUARY.getYear() + "0104", null, null, "망")));
        given(astroEventClient.getAstroEventList(JANUARY))
                .willThrow(new BusinessException(ErrorCode.WEATHER_API_ERROR));

        astroEventService.collectAstroEvent();

        verify(astroEventClient, times(COLLECT_MONTHS)).getAstroEventList(any());
        verify(astroEventRepository, times(COLLECT_MONTHS - 1)).saveAll(any());
    }
}
