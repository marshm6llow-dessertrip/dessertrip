package com.dessertrip.dessertrip_backend.service.collect;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.repository.collect.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.ZoneId;
import java.util.Date;

/**
 * "지금 요청한 사용자". 로그인 토큰(JWT)이 있으면 토큰의 사용자를 쓴다.
 * 토큰이 아예 없는 요청은 개발 편의를 위해 user 테이블의 첫 번째 유저로 처리한다. (운영 전에 제거)
 */
@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public User get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth != null && auth.getPrincipal() instanceof Integer userId) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ApiException(ErrorCode.INVALID_TOKEN,
                            "인증 정보가 올바르지 않거나 만료되었습니다. 다시 로그인해 주세요."));

            // 비밀번호 재설정 전 발급된 토큰은 무효
            if (auth.getDetails() instanceof Date issuedAt && user.getPasswordChangedAt() != null) {
                long changed = user.getPasswordChangedAt()
                        .atZone(ZoneId.systemDefault()).toEpochSecond();
                if (issuedAt.getTime() / 1000 < changed) {
                    throw new ApiException(ErrorCode.INVALID_TOKEN,
                            "비밀번호가 변경되었습니다. 다시 로그인해 주세요.");
                }
            }
            return user;
        }

        // 토큰 검증 실패면 거부
        if (hasAuthorizationHeader()) {
            throw new ApiException(ErrorCode.INVALID_TOKEN,
                    "인증 정보가 올바르지 않거나 만료되었습니다. 다시 로그인해 주세요.");
        }

        return userRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED,
                        "사용자 정보가 없습니다. user 테이블에 사용자를 먼저 등록해 주세요."));
    }

    private boolean hasAuthorizationHeader() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            return request.getHeader("Authorization") != null;
        }
        return false;
    }
}