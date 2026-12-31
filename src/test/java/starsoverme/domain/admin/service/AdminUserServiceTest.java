package starsoverme.domain.admin.service;
// 작성자 : 박도영, 작성일 : 2026-12-31

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import starsoverme.domain.admin.dto.AdminUserListResponse;
import starsoverme.domain.admin.dto.PostReportListResponse;
import starsoverme.domain.admin.dto.PostReportProcessRequest;
import starsoverme.domain.admin.repository.AdminRepository;
import starsoverme.domain.admin.repository.AdminRepository.UserPostCount;
import starsoverme.domain.auth.entity.AuthEntity;
import starsoverme.domain.auth.repository.AuthRepository;
import starsoverme.domain.auth.repository.RefreshTokenRepository;
import starsoverme.domain.post.entity.PostEntity;
import starsoverme.domain.post.repository.PostRepository;
import starsoverme.domain.report.entity.ReportEntity;
import starsoverme.domain.report.entity.ReportStatus;
import starsoverme.exceptions.BusinessException;
import starsoverme.exceptions.ErrorCode;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

// 회원 정지·해제, 회원 목록, 신고 상태 변경 검증 (신고 처리 알림은 AdminServiceTest)
@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {
    private static final Long USER_ID = 5L;
    private static final Long REPORT_ID = 100L;
    private static final Pageable PAGEABLE = PageRequest.of(0, 10);

    @Mock
    AdminRepository adminRepository;
    @Mock
    PostRepository postRepository;
    @Mock
    AuthRepository authRepository;
    @Mock
    ApplicationEventPublisher publisher;
    @Mock
    RefreshTokenRepository refreshTokenRepository;
    @InjectMocks
    AdminService adminService;

    // ===================== 회원 관리 =====================
    @Test
    @DisplayName("정지 : 상태와 사유를 저장하고 리프레시 토큰을 삭제한다")
    void suspendUser() {
        AuthEntity user = givenUser("ACTIVE");

        adminService.suspendUser(USER_ID, "광고 게시글 반복 등록");

        assertThat(user.getStatus()).isEqualTo("SUSPENDED");
        assertThat(user.getSuspendReason()).isEqualTo("광고 게시글 반복 등록");
        verify(refreshTokenRepository).deleteByUser(user);
    }

    @Test
    @DisplayName("정지 : 관리자는 정지할 수 없다")
    void suspendUser_admin() {
        AuthEntity admin = givenUser("ACTIVE");
        admin.changeRole("ADMIN");

        assertError(() -> adminService.suspendUser(USER_ID, "사유"), ErrorCode.BAD_TARGET);

        assertThat(admin.getStatus()).isEqualTo("ACTIVE");
        verify(refreshTokenRepository, never()).deleteByUser(any());
    }

    @Test
    @DisplayName("정지 : 이미 정지되었거나 탈퇴한 회원은 거절하고 상태를 유지한다")
    void suspendUser_notActive() {
        for (String status : List.of("SUSPENDED", "WITHDRAWN")) {
            AuthEntity user = givenUser(status);

            assertError(() -> adminService.suspendUser(USER_ID, "사유"), ErrorCode.ALREADY_SUSPENDED);

            assertThat(user.getStatus()).isEqualTo(status);
        }
    }

    @Test
    @DisplayName("정지 해제 : 정지 회원을 정상 상태로 되돌린다")
    void activeUser() {
        AuthEntity user = givenUser("SUSPENDED");

        adminService.activeUser(USER_ID, null);

        assertThat(user.getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("정지 해제 : 탈퇴 회원은 되살릴 수 없다")
    void activeUser_withdrawn() {
        AuthEntity user = givenUser("WITHDRAWN");

        assertError(() -> adminService.activeUser(USER_ID, null), ErrorCode.NOT_SUSPEND_STATUS);

        assertThat(user.getStatus()).isEqualTo("WITHDRAWN");
    }

    @Test
    @DisplayName("회원 목록 : 게시글 수를 합치고, 게시글이 없는 회원은 0 으로 표시한다")
    void getUserSummary() {
        AuthEntity writer = userOf(5L, "ACTIVE");
        AuthEntity reader = userOf(6L, "ACTIVE");
        UserPostCount count = mock(UserPostCount.class);
        given(count.getUserId()).willReturn(5L);
        given(count.getPostCount()).willReturn(3L);
        given(count.getReportedPostCount()).willReturn(1L);
        given(authRepository.searchUsers("별", "FREE", "ACTIVE", PAGEABLE))
                .willReturn(new PageImpl<>(List.of(writer, reader), PAGEABLE, 12));
        given(adminRepository.countPostsByUserIds(List.of(5L, 6L))).willReturn(List.of(count));

        AdminUserListResponse result = adminService.getUserSummary("별", "FREE", "ACTIVE", PAGEABLE);

        assertThat(result.getUserList()).extracting("postCount").containsExactly(3L, 0L);
        assertThat(result.getUserList()).extracting("reportedPostCount").containsExactly(1L, 0L);
        assertThat(result.getPagination())
                .hasFieldOrPropertyWithValue("totalPage", 2)
                .hasFieldOrPropertyWithValue("totalElements", 12L);
    }

    // ===================== 신고 관리 =====================
    @Test
    @DisplayName("신고 확인 : 접수 상태를 처리중으로 바꾼다")
    void viewReport() {
        ReportEntity report = reportOf(10L);
        given(adminRepository.findByReportIdAndStatus(REPORT_ID, ReportStatus.PENDING))
                .willReturn(Optional.of(report));

        adminService.viewReport(REPORT_ID);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("신고 처리 : 확인하지 않은(접수 상태) 신고는 바로 처리할 수 없다")
    void processReport_pending() {
        ReportEntity report = reportOf(10L);
        given(adminRepository.findById(REPORT_ID)).willReturn(Optional.of(report));

        assertError(() -> adminService.processReport(requestOf(10L), REPORT_ID), ErrorCode.BAD_REPORT_STATUS);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.PENDING);
        verifyNoInteractions(postRepository, publisher);
    }

    @Test
    @DisplayName("신고 처리 : 신고된 게시글과 다른 게시글 ID 면 거절한다")
    void processReport_otherPost() {
        ReportEntity report = reportOf(10L);
        report.startReportProcess();
        given(adminRepository.findById(REPORT_ID)).willReturn(Optional.of(report));

        assertError(() -> adminService.processReport(requestOf(99L), REPORT_ID), ErrorCode.BAD_POST);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.IN_PROGRESS);
        verifyNoInteractions(postRepository, publisher);
    }

    @Test
    @DisplayName("신고 목록 : 상태를 고르면 그 상태만, 고르지 않으면 전체를 조회한다")
    void getPostReportSummary() {
        given(adminRepository.findAllByStatus(ReportStatus.PENDING, PAGEABLE))
                .willReturn(new PageImpl<>(List.of(), PAGEABLE, 0));
        given(adminRepository.findAllBy(PAGEABLE)).willReturn(new PageImpl<>(List.of(), PAGEABLE, 25));

        PostReportListResponse pending = adminService.getPostReportSummary(ReportStatus.PENDING, PAGEABLE);
        PostReportListResponse all = adminService.getPostReportSummary(null, PAGEABLE);

        assertThat(pending.getPagination()).hasFieldOrPropertyWithValue("totalElements", 0L);
        assertThat(all.getPagination())
                .hasFieldOrPropertyWithValue("totalElements", 25L)
                .hasFieldOrPropertyWithValue("totalPage", 3);
    }

    private AuthEntity givenUser(String status) {
        AuthEntity user = userOf(USER_ID, status);
        given(authRepository.findById(USER_ID)).willReturn(Optional.of(user));
        return user;
    }

    private AuthEntity userOf(Long userId, String status) {
        AuthEntity user = AuthEntity.builder().email("star@test.com").nickname("별지기").build();
        ReflectionTestUtils.setField(user, "userId", userId);
        user.changeStatus(status, null);
        return user;
    }

    private ReportEntity reportOf(Long postId) {
        PostEntity post = PostEntity.builder().build();
        ReflectionTestUtils.setField(post, "postId", postId);
        return ReportEntity.builder().post(post).reporter(userOf(3L, "ACTIVE")).reason("신고 사유").build();
    }

    // 요청 DTO 에 생성자나 setter 가 없어 필드에 직접 값을 넣음
    private PostReportProcessRequest requestOf(Long postId) {
        PostReportProcessRequest request = new PostReportProcessRequest();
        ReflectionTestUtils.setField(request, "postId", postId);
        return request;
    }

    private void assertError(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}
