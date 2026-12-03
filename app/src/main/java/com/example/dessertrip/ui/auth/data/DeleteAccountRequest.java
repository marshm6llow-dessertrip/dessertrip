package com.example.dessertrip.ui.auth.data;

public class DeleteAccountRequest {
    private final boolean agreed;
    // 탈퇴 사유는 선택 사항. null이면 Gson이 JSON에서 빼고 보낸다
    private final String reason;

    public DeleteAccountRequest(boolean agreed, String reason) {
        this.agreed = agreed;
        this.reason = reason;
    }
}