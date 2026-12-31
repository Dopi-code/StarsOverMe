package starsoverme.domain.user.service;
// 작성자 : 박도영, 작성일 : 2026-12-31

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import starsoverme.exceptions.BusinessException;
import starsoverme.exceptions.ErrorCode;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class UserPhotoStorageTest {
    private final UserPhotoStorage userPhotoStorage = new UserPhotoStorage();

    @Test
    @DisplayName("저장 : 날짜별 폴더에 겹치지 않는 이름으로 저장하고 접근 경로를 반환한다")
    void store() throws Exception {
        // 실제 사진 파일이 남지 않도록 가짜 파일 사용
        MultipartFile photo = mock(MultipartFile.class);
        given(photo.getOriginalFilename()).willReturn("별 사진.JPG");

        String url = userPhotoStorage.store(photo);

        assertThat(url).matches("/uploads/profiles/\\d{4}/\\d{2}/[0-9a-f-]{36}\\.jpg");
        verify(photo).transferTo(any(Path.class));
    }

    @Test
    @DisplayName("저장 : 허용하지 않는 확장자면 거절한다")
    void store_invalidExtension() {
        assertError(new MockMultipartFile("photo", "virus.exe", null, new byte[]{1}),
                ErrorCode.INVALID_PHOTO_EXTENSION);
    }

    @Test
    @DisplayName("저장 : 빈 파일이면 거절한다")
    void store_empty() {
        assertError(new MockMultipartFile("photo", "star.jpg", null, new byte[0]), ErrorCode.EMPTY_PHOTO);
    }

    private void assertError(MultipartFile photo, ErrorCode errorCode) {
        assertThatThrownBy(() -> userPhotoStorage.store(photo))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}
