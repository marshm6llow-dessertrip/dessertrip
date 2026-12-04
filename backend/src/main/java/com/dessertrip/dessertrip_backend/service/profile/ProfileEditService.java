package com.dessertrip.dessertrip_backend.service.profile;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.common.collect.FileUrlResolver;
import com.dessertrip.dessertrip_backend.dto.collect.ProfileResponse;
import com.dessertrip.dessertrip_backend.dto.profile.ProfileUpdateRequest;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.service.auth.AuthService;
import com.dessertrip.dessertrip_backend.service.collect.CollectionService;
import com.dessertrip.dessertrip_backend.service.collect.CurrentUserService;
import com.dessertrip.dessertrip_backend.service.collect.FileStorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 프로필 편집: 닉네임·한줄소개·프로필 사진. (담당: 배시온)
 * - 닉네임 규칙(2~10자)과 중복 확인은 회원가입과 같은 AuthService.checkNickname 을 쓴다. 지금 내 닉네임 그대로면 통과.
 * - 프로필 사진은 친구 화면들이 user.profile_img_url 을 그대로 내려주므로 전체 주소로 저장한다.
 */
@Service
public class ProfileEditService {

    public static final int MAX_DESCRIPTION = 50;
    private static final String FILE_PATH_MARK = "/api/files/";

    private final CurrentUserService currentUser;
    private final AuthService authService;
    private final FileStorageService files;
    private final FileUrlResolver urls;
    private final CollectionService collectionService;

    public ProfileEditService(CurrentUserService currentUser, AuthService authService, FileStorageService files,
                              FileUrlResolver urls, CollectionService collectionService) {
        this.currentUser = currentUser;
        this.authService = authService;
        this.files = files;
        this.urls = urls;
        this.collectionService = collectionService;
    }

    @Transactional
    public ProfileResponse update(ProfileUpdateRequest req, MultipartFile image) {
        User me = currentUser.get();

        String name = me.getName();
        if (req != null && req.userName() != null) {
            String wanted = req.userName().trim();
            if (!wanted.equals(me.getName())) {
                // 규칙에 안 맞으면 여기서 VALIDATION_FAILED(user_name) 가 난다
                if (!authService.checkNickname(wanted).available()) {
                    throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "user_name", "이미 사용 중인 닉네임이에요.");
                }
            }
            name = wanted;
        }

        String description = me.getDescription();
        if (req != null && req.userDescription() != null) {
            String d = req.userDescription().trim();
            if (d.codePointCount(0, d.length()) > MAX_DESCRIPTION) {
                throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "user_description",
                        "한줄소개는 " + MAX_DESCRIPTION + "자 이내로 써 주세요.");
            }
            description = d.isEmpty() ? null : d;
        }

        String oldImage = me.getProfileImgUrl();
        String newImage = oldImage;
        String storedFile = null;
        if (image != null && !image.isEmpty()) {
            storedFile = files.store(image, "image");
            newImage = urls.toUrl(storedFile);
        } else if (req != null && req.removeImage()) {
            newImage = null;
        }

        try {
            me.updateProfile(name, description);
            me.changeProfileImage(newImage);
        } catch (RuntimeException e) {
            if (storedFile != null) files.deleteQuietly(storedFile);
            throw e;
        }
        // 바뀐 예전 사진 파일 정리 (우리 서버에 올린 파일일 때만)
        if (oldImage != null && !oldImage.equals(newImage)) {
            int i = oldImage.indexOf(FILE_PATH_MARK);
            if (i >= 0) files.deleteQuietly(oldImage.substring(i + FILE_PATH_MARK.length()));
        }
        return collectionService.profile();
    }
}
