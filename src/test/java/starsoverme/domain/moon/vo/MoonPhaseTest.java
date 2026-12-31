package starsoverme.domain.moon.vo;
// 작성자 : 박도영, 작성일 : 2026-12-31

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoonPhaseTest {
    @ParameterizedTest(name = "월령 {0} → {1}")
    @CsvSource({"0.0, 삭", "2.5, 초승달", "7.0, 상현달", "10.3, 차오르는 달", "14.8, 보름달",
            "18.0, 기우는 달", "22.1, 하현달", "26.0, 그믐달", "29.4, 삭"})
    @DisplayName("월령에 가장 가까운 달의 위상을 찾는다 (월말은 다음 달 삭으로 계산)")
    void from(BigDecimal moonAge, String phaseName) {
        assertThat(MoonPhase.from(moonAge).getPhaseName()).isEqualTo(phaseName);
    }
}
