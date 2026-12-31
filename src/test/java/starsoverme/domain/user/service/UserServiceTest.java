package starsoverme.domain.user.service;
// 작성자 : 박도영, 작성일 : 2026-12-31

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import starsoverme.domain.auth.entity.AuthEntity;
import starsoverme.domain.auth.repository.RefreshTokenRepository;
import starsoverme.domain.auth.service.EmailVerificationService;
import starsoverme.domain.post.entity.PostStatus;
import starsoverme.domain.post.entity.PostVisibility;
import starsoverme.domain.post.repository.PostPhotoRepository;
import starsoverme.domain.user.dto.UserAlarmUpdateRequest;
import starsoverme.domain.user.dto.UserNicknameUpdateRequest;
import starsoverme.domain.user.dto.UserPasswordUpdateRequest;
import starsoverme.domain.user.dto.UserProfileResponse;
import starsoverme.domain.user.dto.UserPublicProfileResponse;
import starsoverme.domain.user.dto.UserWithdrawRequest;
import starsoverme.domain.user.repository.UserRepository;
import starsoverme.exceptions.BusinessException;
import starsoverme.exceptions.ErrorCode;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

// 마이페이지와 회원 프로필 검증
@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    private static final Long USER_ID = 5L;
    private static final String EMAIL = "star@test.com";
    private static final String PASSWORD = "star1234";
    private static final String ENCODED_PASSWORD = "encoded-star1234";

    @Mock
    UserRepository userRepository;
    @Mock
    PostPhotoRepository postPhotoRepository;
    @Mock
    UserPhotoStorage userPhotoStorage;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    EmailVerificationService emailVerificationService;
    @Mock
    RefreshTokenRepository refreshTokenRepository;
    @InjectMocks
    UserService userService;

    // ===================== 프로필 조회 =====================
    @Test
    @DisplayName("내 정보 : 회원 정보와 활동 개수를 함께 조회한다")
    void getProfile() {
        givenUser();
        UserRepository.UserActivityCount count = mock(UserRepository.UserActivityCount.class);
        given(count.getPostCount()).willReturn(3L);
        given(count.getFollowerCount()).willReturn(2L);
        given(userRepository.countActivity(USER_ID, PostStatus.NORMAL, PostVisibility.PUBLIC)).willReturn(count);

        UserProfileResponse profile = userService.getProfile(USER_ID);

        assertThat(profile.getEmail()).isEqualTo(EMAIL);
        assertThat(profile.getPostCount()).isEqualTo(3L);
        assertThat(profile.getFollowerCount()).isEqualTo(2L);
    }

    @Test
    @DisplayName("내 정보 : 로그인하지 않았으면 LOGIN_REQUIRED 예외")
    void getProfile_guest() {
        assertError(() -> userService.getProfile(null), ErrorCode.LOGIN_REQUIRED);

        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("다른 회원 프로필 : 탈퇴한 회원은 '탈퇴한 회원'으로 표시하고 사진을 숨긴다")
    void getPublicProfile_withdrawn() {
        AuthEntity user = givenUser();
        user.changeProfileImage("/uploads/profiles/star.jpg");
        user.withdraw();
        given(userRepository.countPublicActivity(USER_ID, null, PostStatus.NORMAL, PostVisibility.PUBLIC))
                .willReturn(mock(UserRepository.PublicActivityCount.class));

        UserPublicProfileResponse profile = userService.getPublicProfile(USER_ID, null);

        assertThat(profile.getNickname()).isEqualTo("탈퇴한 회원");
        assertThat(profile.getProfileImageUrl()).isNull();
    }

    @Test
    @DisplayName("내 게시글 : 최신순으로 12개씩 조회하고, 잘못된 페이지 번호는 첫 페이지로 바꾼다")
    void getPostList() {
        PageRequest firstPage = PageRequest.of(0, 12, Sort.by(Sort.Direction.DESC, "createdAt", "postId"));
        given(userRepository.findPostList(USER_ID, USER_ID, PostStatus.NORMAL, PostVisibility.PUBLIC, firstPage))
                .willReturn(new SliceImpl<>(List.of()));

        assertThat(userService.getPostList(USER_ID, -1).getPostList()).isEmpty();

        verify(userRepository).findPostList(
                USER_ID, USER_ID, PostStatus.NORMAL, PostVisibility.PUBLIC, firstPage);
    }

    // ===================== 프로필 수정 =====================
    @Test
    @DisplayName("프로필 사진 : 새 사진을 저장하고 기존 사진은 삭제한다")
    void updatePhoto() {
        AuthEntity user = givenUser();
        user.changeProfileImage("/uploads/profiles/old.jpg");
        MockMultipartFile photo = new MockMultipartFile("photo", "new.jpg", null, new byte[]{1});
        given(userPhotoStorage.store(photo)).willReturn("/uploads/profiles/new.jpg");

        userService.updatePhoto(USER_ID, photo);

        assertThat(user.getProfileImageUrl()).isEqualTo("/uploads/profiles/new.jpg");
        verify(userPhotoStorage).deleteAfterCommit("/uploads/profiles/old.jpg");
    }

    @Test
    @DisplayName("닉네임 : 중복이 아니면 변경한다")
    void updateNickname() {
        AuthEntity user = givenUser();

        userService.updateNickname(USER_ID, new UserNicknameUpdateRequest("달토끼"));

        assertThat(user.getNickname()).isEqualTo("달토끼");
    }

    @Test
    @DisplayName("닉네임 : 다른 회원이 쓰고 있으면 거절하고 기존 닉네임을 유지한다")
    void updateNickname_duplicate() {
        AuthEntity user = givenUser();
        given(userRepository.existsByNicknameAndUserIdNot("달토끼", USER_ID)).willReturn(true);

        assertError(() -> userService.updateNickname(USER_ID, new UserNicknameUpdateRequest("달토끼")),
                ErrorCode.DUPLICATE_NICKNAME);

        assertThat(user.getNickname()).isEqualTo("별지기");
    }

    @Test
    @DisplayName("비밀번호 : 현재 비밀번호와 이메일 인증을 확인하고 암호화해 변경한다")
    void updatePassword() {
        AuthEntity user = givenUser();
        given(passwordEncoder.matches(PASSWORD, ENCODED_PASSWORD)).willReturn(true);
        given(passwordEncoder.encode("moon1234")).willReturn("encoded-moon1234");

        userService.updatePassword(USER_ID, new UserPasswordUpdateRequest(PASSWORD, "moon1234"));

        assertThat(user.getPassword()).isEqualTo("encoded-moon1234");
        verify(emailVerificationService).useVerification(EMAIL);
    }

    @Test
    @DisplayName("비밀번호 : 현재 비밀번호가 틀리면 변경하지 않는다")
    void updatePassword_badPassword() {
        AuthEntity user = givenUser();

        assertError(() -> userService.updatePassword(USER_ID, new UserPasswordUpdateRequest("wrong1234", "moon1234")),
                ErrorCode.BAD_PASSWORD);

        assertThat(user.getPassword()).isEqualTo(ENCODED_PASSWORD);
        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("비밀번호 : 이메일 인증을 하지 않았으면 변경하지 않는다")
    void updatePassword_notVerified() {
        AuthEntity user = givenUser();
        given(passwordEncoder.matches(PASSWORD, ENCODED_PASSWORD)).willReturn(true);
        willThrow(new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED))
                .given(emailVerificationService).useVerification(EMAIL);

        assertError(() -> userService.updatePassword(USER_ID, new UserPasswordUpdateRequest(PASSWORD, "moon1234")),
                ErrorCode.EMAIL_NOT_VERIFIED);

        assertThat(user.getPassword()).isEqualTo(ENCODED_PASSWORD);
    }

    @Test
    @DisplayName("알림 설정 : 항목별 수신 여부를 저장한다")
    void updateAlarms() {
        AuthEntity user = givenUser();

        userService.updateAlarms(USER_ID, new UserAlarmUpdateRequest(false, true, false));

        assertThat(user.isActivityAlarm()).isFalse();
        assertThat(user.isSubscriptionAlarm()).isTrue();
        assertThat(user.isSpotAlarm()).isFalse();
    }

    // ===================== 회원 탈퇴 =====================
    @Test
    @DisplayName("탈퇴 : 팔로우와 리프레시 토큰을 삭제하고 탈퇴 상태로 바꾼다")
    void withdraw() {
        AuthEntity user = givenUser();
        given(passwordEncoder.matches(PASSWORD, ENCODED_PASSWORD)).willReturn(true);

        userService.withdraw(USER_ID, new UserWithdrawRequest(PASSWORD));

        assertThat(user.getStatus()).isEqualTo("WITHDRAWN");
        assertThat(user.getWithdrawnAt()).isNotNull();
        verify(userRepository).deleteFollows(USER_ID);
        verify(refreshTokenRepository).deleteByUser(user);
    }

    @Test
    @DisplayName("탈퇴 : 비밀번호가 틀리면 거절한다")
    void withdraw_badPassword() {
        AuthEntity user = givenUser();

        assertError(() -> userService.withdraw(USER_ID, new UserWithdrawRequest("wrong1234")),
                ErrorCode.BAD_PASSWORD);

        assertNotWithdrawn(user);
    }

    @Test
    @DisplayName("탈퇴 : 자동 갱신 중인 구독이 있으면 거절한다")
    void withdraw_subscribing() {
        AuthEntity user = givenUser();
        given(passwordEncoder.matches(PASSWORD, ENCODED_PASSWORD)).willReturn(true);
        given(userRepository.countRenewingSubscriptions(USER_ID)).willReturn(1L);

        assertError(() -> userService.withdraw(USER_ID, new UserWithdrawRequest(PASSWORD)),
                ErrorCode.ACTIVE_SUBSCRIPTION);

        assertNotWithdrawn(user);
    }

    private AuthEntity givenUser() {
        AuthEntity user = AuthEntity.builder().email(EMAIL).password(ENCODED_PASSWORD).nickname("별지기").build();
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        given(userRepository.findById(USER_ID)).willReturn(Optional.of(user));
        return user;
    }

    private void assertNotWithdrawn(AuthEntity user) {
        assertThat(user.getStatus()).isEqualTo("ACTIVE");
        verify(userRepository, never()).deleteFollows(any());
        verifyNoInteractions(refreshTokenRepository);
    }

    private void assertError(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}
