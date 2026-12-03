package com.dessertrip.dessertrip_backend.service.auth;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.dto.auth.AuthDtos.*;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.entity.collect.UserTitle;
import com.dessertrip.dessertrip_backend.repository.collect.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Pattern PW_PATTERN =
            Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService verificationService;
    private final JwtProvider jwtProvider;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash; // 없는 이메일일 때도 비밀번호 비교 시간을 비슷하게 맞추기 위한 값

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       EmailVerificationService verificationService,
                       JwtProvider jwtProvider) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificationService = verificationService;
        this.jwtProvider = jwtProvider;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    /** 회원가입 */
    @Transactional
    public SignupResponse signup(SignupRequest r) {
        String email = EmailVerificationService.normalizeEmail(r.userEmail());
        String name = validateName(r.userName());
        validatePassword(r.userPassword());

        if (!r.requiredTermsAgreed() || !r.privacyPolicyAgreed() || !r.ageRequirementAgreed()) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "terms", "필수 약관에 모두 동의해야 합니다.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ApiException(ErrorCode.EMAIL_DUPLICATED);
        }
        if (userRepository.existsByName(name)) {
            throw new ApiException(ErrorCode.NICKNAME_DUPLICATED);
        }

        // 이메일 인증을 마친 토큰인지 확인 (1회용, 이메일 일치). 아래 저장이 실패하면 사용 처리도 취소된다.
        verificationService.consume(r.verificationToken(),
                EmailVerificationService.PURPOSE_SIGNUP, email);

        User saved = userRepository.save(new User(
                generateFriendCode(),
                email,
                passwordEncoder.encode(r.userPassword()),
                name,
                defaultTitle()));

        return new SignupResponse(saved.getId(), saved.getEmail(), saved.getName(),
                saved.getFriendCode(), saved.getLevel());
    }

    /** 로그인 */
    @Transactional(readOnly = true)
    public LoginResponse login(String rawEmail, String password) {
        String email = EmailVerificationService.normalizeEmail(rawEmail);
        if (password == null || password.isEmpty()) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }

        User user = userRepository.findByEmail(email).orElse(null);
        String hash = user == null ? dummyHash : user.getPassword();
        boolean matches = passwordEncoder.matches(password, hash);
        if (user == null || !matches) {
            // 이메일이 틀렸는지 비밀번호가 틀렸는지 구분하지 않는다.
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }

        String token = jwtProvider.createAccessToken(user.getId());
        return new LoginResponse(token, "Bearer", jwtProvider.getAccessSeconds(),
                new LoginUser(user.getId(), user.getName(), user.getLevel()));
    }

    /** 비밀번호 재설정 완료 */
    @Transactional
    public MessageResponse resetPassword(String verificationToken, String newPassword) {
        validatePassword(newPassword);

        String email = verificationService.consume(verificationToken,
                EmailVerificationService.PURPOSE_PASSWORD_RESET, null);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException(ErrorCode.VERIFICATION_TOKEN_INVALID));
        user.changePassword(passwordEncoder.encode(newPassword));

        return new MessageResponse("비밀번호가 성공적으로 변경되었습니다.");
    }

    // 회원탈퇴
    @Transactional
    public MessageResponse deleteAccount(Integer userId, DeleteAccountRequest request) {

        // 필수 안내 사항 동의 확인
        if (!request.agreed()) {
            throw ApiException.ofField(
                    ErrorCode.VALIDATION_FAILED,
                    "agreed",
                    "회원탈퇴 안내 사항에 동의해야 합니다."
            );
        }

        // 탈퇴 대상 회원 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ApiException(ErrorCode.INVALID_CREDENTIALS));

        // 회원탈퇴 처리 (소프트 삭제)
        userRepository.delete(user);

        return new MessageResponse("회원탈퇴가 완료되었습니다.");
    }

    @Transactional(readOnly = true)
    public AvailableResponse checkEmail(String rawEmail) {
        return new AvailableResponse(!userRepository.existsByEmail(
                EmailVerificationService.normalizeEmail(rawEmail)));
    }

    /** TODO: 프로필 편집에서는 "본인 현재 닉네임은 사용 가능"으로 처리해야 하므로 JWT 연동 후 보완 */
    @Transactional(readOnly = true)
    public AvailableResponse checkNickname(String rawName) {
        String name = validateName(rawName);
        return new AvailableResponse(!userRepository.existsByName(name));
    }

    // ---------- 내부 ----------

    private String validateName(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.length() < 2 || name.length() > 10) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "user_name", "닉네임은 2~10자여야 합니다.");
        }
        return name;
    }

    private void validatePassword(String pw) {
        if (pw == null || !PW_PATTERN.matcher(pw).matches()) {
            throw new ApiException(ErrorCode.PASSWORD_INVALID_FORMAT);
        }
    }

    /**
     * TODO: 레벨 1 칭호를 정확히 가져오도록 교체(UserTitle 조회). 지금은 가장 먼저 만든 유저의 칭호를 사용한다.
     * (CurrentUserService 도 첫 번째 유저가 있어야 동작하므로 최소 1명은 존재한다고 가정)
     */
    private UserTitle defaultTitle() {
        return userRepository.findFirstByOrderByIdAsc()
                .map(User::getTitle)
                .orElseThrow(() -> new ApiException(ErrorCode.INTERNAL_ERROR, "기본 칭호를 찾을 수 없습니다."));
    }

    /** TODO: 기존 친구 코드 형식과 맞는지 확인. 앱은 '#'으로 시작하는 코드를 요구한다. */
    private String generateFriendCode() {
        for (int i = 0; i < 20; i++) {
            String code = "#" + String.format("%08d", random.nextInt(100_000_000));
            if (userRepository.findByFriendCode(code).isEmpty()) {
                return code;
            }
        }
        throw new ApiException(ErrorCode.INTERNAL_ERROR, "친구 코드를 만들지 못했습니다.");
    }
}
