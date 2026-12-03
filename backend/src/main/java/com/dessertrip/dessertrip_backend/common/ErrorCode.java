package com.dessertrip.dessertrip_backend.common;

import org.springframework.http.HttpStatus;

/** 오류 코드 목록. 작성 방식: 대문자 스네이크(UPPER_SNAKE_CASE). 기능을 추가할 때 여기와 API 명세서를 함께 수정한다. */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다."),
    INVALID_JSON(HttpStatus.BAD_REQUEST, "요청 본문이 올바른 JSON 형식이 아닙니다."),
    INVALID_CONTENT_TYPE(HttpStatus.BAD_REQUEST, "지원하지 않는 Content-Type 입니다."),
    EMAIL_DUPLICATED(HttpStatus.BAD_REQUEST, "이미 가입된 이메일입니다."),

    // ---- 인증(가입/로그인/비밀번호 재설정)에서 추가 ----
    NICKNAME_DUPLICATED(HttpStatus.BAD_REQUEST, "이미 사용 중인 닉네임입니다."),
    PASSWORD_INVALID_FORMAT(HttpStatus.BAD_REQUEST, "비밀번호는 영문, 숫자, 특수문자를 포함한 8자 이상이어야 합니다."),
    VERIFICATION_CODE_INVALID(HttpStatus.BAD_REQUEST, "인증번호가 올바르지 않습니다."),
    VERIFICATION_CODE_EXPIRED(HttpStatus.BAD_REQUEST, "인증번호가 만료되었습니다."),
    VERIFICATION_TOKEN_INVALID(HttpStatus.BAD_REQUEST, "이메일 인증이 만료되었거나 올바르지 않습니다."),
    VERIFICATION_ATTEMPTS_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "인증 시도 횟수를 초과했습니다. 인증번호를 다시 받아 주세요."),
    RESEND_TOO_FAST(HttpStatus.TOO_MANY_REQUESTS, "잠시 후 다시 요청해 주세요."),
    LOGIN_ATTEMPTS_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "로그인 시도가 너무 많습니다. 잠시 후 다시 시도해 주세요."),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."),

    // ---- 도감/스티커 기능에서 추가 ----
    INVALID_IMAGE_TYPE(HttpStatus.BAD_REQUEST, "허용되지 않는 이미지 형식입니다."),
    IMAGE_TOO_LARGE(HttpStatus.BAD_REQUEST, "이미지 용량이 너무 큽니다."),
    TOO_MANY_PHOTOS(HttpStatus.BAD_REQUEST, "사진 개수가 허용 범위를 넘었습니다."),
    PAYLOAD_TOO_LARGE(HttpStatus.BAD_REQUEST, "요청 본문이 너무 큽니다."),
    PLATE_FULL(HttpStatus.BAD_REQUEST, "접시에 올릴 수 있는 스티커 개수를 넘었어요."),

    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "인증 정보가 올바르지 않거나 만료되었습니다. 다시 로그인해 주세요."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),

    NOT_FOUND(HttpStatus.NOT_FOUND, "대상을 찾을 수 없습니다."),
    DESSERT_NOT_FOUND(HttpStatus.NOT_FOUND, "디저트를 찾을 수 없습니다."),
    STICKER_NOT_FOUND(HttpStatus.NOT_FOUND, "스티커를 찾을 수 없습니다."),
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "파일을 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "허용되지 않는 요청 방식입니다."),

    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus getStatus() { return status; }

    public String getDefaultMessage() { return defaultMessage; }
}