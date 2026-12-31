package starsoverme.config.security;
// 작성자 : 박도영, 작성일 : 2026-12-31

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import starsoverme.domain.auth.entity.AuthEntity;
import starsoverme.domain.auth.entity.TokenEntity;
import starsoverme.domain.auth.repository.RefreshTokenRepository;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

// 요청마다 쿠키의 토큰으로 회원을 식별하고, 만료되면 재발급하는지 검증
@ExtendWith(MockitoExtension.class)
class JwtFilterTest {
    private static final String TEST_SECRET = "test-secret-key-for-auth-unit-test-only";
    private static final Long USER_ID = 5L;

    @Mock
    RefreshTokenRepository refreshTokenRepository;

    private final JwtUtil jwtUtil = new JwtUtil(
            TEST_SECRET, Duration.ofMinutes(30).toMillis(), Duration.ofDays(14).toMillis());
    private final JwtUtil expiredJwtUtil = new JwtUtil(TEST_SECRET, -1000, -1000);
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("액세스 토큰이 유효하면 회원 ID 와 등급을 등록하고 DB 는 조회하지 않는다")
    void validAccessToken() throws Exception {
        filter(new Cookie("accessToken", jwtUtil.generateToken(USER_ID, "ADMIN")));

        assertLogin("ROLE_ADMIN");
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    @DisplayName("액세스 토큰이 만료되고 리프레시 토큰이 유효하면 새로 발급하고 로그인 처리한다")
    void reissue() throws Exception {
        String refreshToken = jwtUtil.generateRefreshToken(USER_ID);
        givenSavedToken(refreshToken, "ACTIVE");

        filter(new Cookie("accessToken", expiredJwtUtil.generateToken(USER_ID, "FREE")),
                new Cookie("refreshToken", refreshToken));

        assertLogin("ROLE_FREE");
        String newToken = response.getCookie("accessToken").getValue();
        assertThat(jwtUtil.validateToken(newToken, "access").getSubject()).isEqualTo("5");
    }

    @Test
    @DisplayName("DB 에 없는 리프레시 토큰이면 재발급하지 않는다")
    void reissue_notSaved() throws Exception {
        String refreshToken = jwtUtil.generateRefreshToken(USER_ID);
        given(refreshTokenRepository.findByTokenValue(refreshToken)).willReturn(Optional.empty());

        filter(new Cookie("refreshToken", refreshToken));

        assertAnonymous();
    }

    @Test
    @DisplayName("정지 회원이면 리프레시 토큰이 있어도 재발급하지 않는다")
    void reissue_suspended() throws Exception {
        String refreshToken = jwtUtil.generateRefreshToken(USER_ID);
        givenSavedToken(refreshToken, "SUSPENDED");

        filter(new Cookie("refreshToken", refreshToken));

        assertAnonymous();
    }

    @Test
    @DisplayName("토큰이 없으면 비회원으로 통과시킨다")
    void noToken() throws Exception {
        filter();

        assertAnonymous();
    }

    // 필터를 실행하고, 어떤 경우든 다음 단계로 넘어가는지 확인
    private void filter(Cookie... cookies) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(cookies);
        MockFilterChain chain = new MockFilterChain();

        new JwtFilter(jwtUtil, refreshTokenRepository).doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
    }

    private void givenSavedToken(String refreshToken, String status) {
        AuthEntity user = AuthEntity.builder().email("star@test.com").build();
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        user.changeStatus(status, null);
        given(refreshTokenRepository.findByTokenValue(refreshToken))
                .willReturn(Optional.of(TokenEntity.builder().tokenValue(refreshToken).user(user).build()));
    }

    private void assertLogin(String role) {
        Authentication login = SecurityContextHolder.getContext().getAuthentication();
        assertThat(login.getPrincipal()).isEqualTo(USER_ID);
        assertThat(login.getAuthorities()).extracting("authority").containsExactly(role);
    }

    private void assertAnonymous() {
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(response.getCookie("accessToken")).isNull();
    }
}
