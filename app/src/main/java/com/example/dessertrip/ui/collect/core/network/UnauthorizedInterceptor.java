package com.example.dessertrip.ui.collect.core.network;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

public class UnauthorizedInterceptor implements Interceptor {
    private final SessionEvents events;

    public UnauthorizedInterceptor(SessionEvents events) { this.events = events; }

    @Override public Response intercept(Chain chain) throws IOException {
        Response response = chain.proceed(chain.request());
        if (response.code() == 401 && !isAuthEndpoint(chain.request())) {
            events.notifyUnauthorized();
        }
        return response;
    }

    // 로그인, 회원가입, 인증번호, 비밀번호 재설정, 닉네임 중복 확인은 일반 오류 처리 (세션 만료 x)
    private boolean isAuthEndpoint(okhttp3.Request request) {
        return request.url().encodedPath().startsWith("/api/v1/auth/");
    }
}
