package starsoverme.domain.moon.service;
// 작성자 : 박도영, 작성일 : 2026-12-31

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import starsoverme.domain.moon.client.MoonClient;
import starsoverme.domain.moon.client.MoonRiseSetClient;
import starsoverme.domain.moon.dto.MoonRiseSetResponse;
import starsoverme.domain.moon.repository.MoonRepository;
import starsoverme.domain.region.entity.RegionEntity;
import starsoverme.domain.region.repository.RegionRepository;
import starsoverme.domain.weather.entity.WeatherInfoEntity;
import starsoverme.exceptions.BusinessException;
import starsoverme.exceptions.ErrorCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

// 일주일치 월령, 월출·월몰 수집 검증 (실제 API 는 호출하지 않음)
@ExtendWith(MockitoExtension.class)
class MoonServiceTest {
    private static final Long REGION_ID = 1L;
    private static final int COLLECT_DAYS = 7;
    private static final BigDecimal MOON_AGE = new BigDecimal("14.8");
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

    @Mock
    MoonClient moonClient;
    @Mock
    MoonRiseSetClient moonRiseSetClient;
    @Mock
    MoonRepository moonRepository;
    @Mock
    RegionRepository regionRepository;
    @InjectMocks
    MoonService moonService;

    @BeforeEach
    void setUp() {
        RegionEntity region = RegionEntity.builder()
                .regionName("서울")
                .latitude(new BigDecimal("37.5665"))
                .longitude(new BigDecimal("126.9780"))
                .build();
        ReflectionTestUtils.setField(region, "regionId", REGION_ID);
        given(regionRepository.findAll()).willReturn(List.of(region));
    }

    @Test
    @DisplayName("월령 : 날씨 행이 없으면 일주일치를 0시 행으로 만들어 월령과 위상을 저장한다")
    void collectMoonAge() {
        given(moonClient.getMoonAge(any())).willReturn(MOON_AGE);

        moonService.collectMoonAge();

        List<WeatherInfoEntity> savedList = savedWeathers(COLLECT_DAYS);
        assertThat(savedList).extracting(WeatherInfoEntity::getTargetAt).containsExactlyElementsOf(
                IntStream.range(0, COLLECT_DAYS).mapToObj(i -> TODAY.plusDays(i).atStartOfDay()).toList());
        assertThat(savedList).allSatisfy(weather -> {
            assertThat(weather.getMoonAge()).isEqualTo(MOON_AGE);
            assertThat(weather.getMoonPhase()).isEqualTo("보름달");
        });
    }

    @Test
    @DisplayName("월령 : 이미 모두 저장되어 있으면 API 를 호출하지 않는다")
    void collectMoonAge_alreadySaved() {
        List<WeatherInfoEntity> weatherList = weekWeathers();
        weatherList.forEach(weather -> weather.updateMoonAge(MOON_AGE));
        given(moonRepository.findAllByTargetAtGreaterThanEqualAndTargetAtLessThan(any(), any()))
                .willReturn(weatherList);

        moonService.collectMoonAge();

        verifyNoInteractions(moonClient);
        verify(moonRepository, never()).save(any());
    }

    @Test
    @DisplayName("월령 : 하루가 실패해도 나머지 날짜는 저장한다")
    void collectMoonAge_continuesOnFailure() {
        given(moonClient.getMoonAge(any())).willReturn(MOON_AGE);
        given(moonClient.getMoonAge(TODAY)).willThrow(new BusinessException(ErrorCode.WEATHER_API_ERROR));

        moonService.collectMoonAge();

        assertThat(savedWeathers(COLLECT_DAYS - 1)).extracting(WeatherInfoEntity::getTargetAt)
                .doesNotContain(TODAY.atStartOfDay());
    }

    @Test
    @DisplayName("월출·월몰 : 시각으로 바꿔 저장하고, 달이 지지 않는 날은 비워 둔다")
    void collectMoonRiseSet() {
        given(moonRiseSetClient.getMoonRiseSet(any(), any(), any()))
                .willReturn(new MoonRiseSetResponse.Item("2112  ", "----  "));

        moonService.collectMoonRiseSet();

        assertThat(savedWeathers(COLLECT_DAYS)).allSatisfy(weather -> {
            assertThat(weather.getMoonrise()).isEqualTo(LocalTime.of(21, 12));
            assertThat(weather.getMoonset()).isNull();
        });
    }

    @Test
    @DisplayName("월출·월몰 : 같은 날짜에 값이 있으면 API 호출 없이 복사한다")
    void collectMoonRiseSet_copy() {
        List<WeatherInfoEntity> filledList = weekWeathers();
        filledList.forEach(weather -> weather.updateMoonRiseSet(LocalTime.of(18, 0), LocalTime.of(6, 30)));
        WeatherInfoEntity empty = weatherOf(TODAY);
        given(moonRepository.findAllByRegionIdAndTargetAtGreaterThanEqualAndTargetAtLessThan(
                eq(REGION_ID), any(), any()))
                .willReturn(IntStream.rangeClosed(0, COLLECT_DAYS)
                        .mapToObj(i -> i == COLLECT_DAYS ? empty : filledList.get(i)).toList());

        moonService.collectMoonRiseSet();

        assertThat(empty.getMoonrise()).isEqualTo(LocalTime.of(18, 0));
        assertThat(empty.getMoonset()).isEqualTo(LocalTime.of(6, 30));
        verifyNoInteractions(moonRiseSetClient);
    }

    private List<WeatherInfoEntity> weekWeathers() {
        return IntStream.range(0, COLLECT_DAYS).mapToObj(i -> weatherOf(TODAY.plusDays(i))).toList();
    }

    private WeatherInfoEntity weatherOf(LocalDate date) {
        return WeatherInfoEntity.builder().regionId(REGION_ID).targetAt(date.atStartOfDay()).build();
    }

    private List<WeatherInfoEntity> savedWeathers(int count) {
        ArgumentCaptor<WeatherInfoEntity> captor = ArgumentCaptor.forClass(WeatherInfoEntity.class);
        verify(moonRepository, times(count)).save(captor.capture());
        return captor.getAllValues();
    }
}
