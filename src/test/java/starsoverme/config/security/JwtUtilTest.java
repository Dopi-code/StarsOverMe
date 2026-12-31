package starsoverme.config.security;
// 작성자 : 박도영, 작성일 : 2026-12-31

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;
import starsoverme.exceptions.BusinessException;
import starsoverme.exceptions.ErrorCode;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 토큰 생성·검증과 쿠키 설정 검증
class JwtUtilTest {
    private static final String TEST_SECRET = "test-secret-key-for-auth-unit-test-only";
    private static final Duration ACCESS = Duration.ofMinutes(30);
    private static final Duration REFRESH = Duration.ofDays(14);

    private final JwtUtil jwtUtil = new JwtUtil(TEST_SECRET, ACCESS.toMillis(), REFRESH.toMillis());

    @Test
    @DisplayName("액세스 토큰 : 회원 ID 와 등급이 담긴다")
    void generateToken() {
        Claims claims = jwtUtil.validateToken(jwtUtil.generateToken(5L, "PREMIUM"), "access");

        assertThat(claims.getSubject()).isEqualTo("5");
        assertThat(claims.get("role", String.class)).isEqualTo("PREMIUM");
    }

    @Test
    @DisplayName("검증 : 리프레시 토큰을 액세스 토큰 자리에 쓰면 INVALID_TOKEN 예외")
    void validateToken_wrongType() {
        String refreshToken = jwtUtil.generateRefreshToken(5L);

        assertThatThrownBy(() -> jwtUtil.validateToken(refreshToken, "access"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    @Test
    @DisplayName("검증 : 만료된 토큰은 거절한다")
    void validateToken_expired() {
        String expired = new JwtUtil(TEST_SECRET, -1000, -1000).generateToken(5L, "FREE");

        assertThatThrownBy(() -> jwtUtil.validateToken(expired, "access"))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("검증 : 다른 키로 서명한 위조 토큰은 거절한다")
    void validateToken_forged() {
        String forged = new JwtUtil("another-secret-key-for-forged-token-test", ACCESS.toMillis(), REFRESH.toMillis())
                .generateToken(5L, "ADMIN");

        assertThatThrownBy(() -> jwtUtil.validateToken(forged, "access"))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("쿠키 : 두 토큰 모두 HttpOnly 이고 유효 시간이 토큰과 같다")
    void createCookies() {
        ResponseCookie access = jwtUtil.createAccessTokenCookie("access");
        ResponseCookie refresh = jwtUtil.createRefreshTokenCookie("refresh");

        assertThat(access.isHttpOnly()).isTrue();
        assertThat(access.getMaxAge()).isEqualTo(ACCESS);
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getMaxAge()).isEqualTo(REFRESH);
    }
}
