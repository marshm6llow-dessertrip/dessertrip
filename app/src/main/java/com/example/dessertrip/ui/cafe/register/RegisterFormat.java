package com.example.dessertrip.ui.cafe.register;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.NumberFormat;
import java.util.Locale;

/** 카페 등록 화면의 입력값 모양 맞추기·검사 (서버도 같은 규칙으로 다시 검사한다) */
final class RegisterFormat {

    private RegisterFormat() { }

    static String digits(@Nullable String s) {
        return s == null ? "" : s.replaceAll("[^0-9]", "");
    }

    /** "1234567890" → "123-45-67890" (입력 중에도 자연스럽게) */
    static String businessNumber(@NonNull String raw) {
        String d = digits(raw);
        if (d.length() > 10) d = d.substring(0, 10);
        if (d.length() <= 3) return d;
        if (d.length() <= 5) return d.substring(0, 3) + "-" + d.substring(3);
        return d.substring(0, 3) + "-" + d.substring(3, 5) + "-" + d.substring(5);
    }

    /** 국세청 사업자등록번호 검증번호 규칙 */
    static boolean isValidBusinessNumber(@NonNull String raw) {
        String d = digits(raw);
        if (d.length() != 10) return false;
        int[] w = {1, 3, 7, 1, 3, 7, 1, 3, 5};
        int sum = 0;
        for (int i = 0; i < 9; i++) sum += (d.charAt(i) - '0') * w[i];
        sum += ((d.charAt(8) - '0') * 5) / 10;
        return (10 - sum % 10) % 10 == d.charAt(9) - '0';
    }

    /** 8500 → "8,500" */
    static String price(int won) {
        return NumberFormat.getNumberInstance(Locale.KOREA).format(won);
    }

    /** "8,500" → 8500 (비었거나 너무 크면 -1) */
    static int parsePrice(@Nullable String s) {
        String d = digits(s);
        if (d.isEmpty() || d.length() > 8) return -1;
        return Integer.parseInt(d);
    }

    static String time(int hour, int minute) {
        return String.format(Locale.ROOT, "%02d:%02d", hour, minute);
    }

    /** "12:30" → {12, 30}, 형식이 아니면 null */
    @Nullable
    static int[] parseTime(@Nullable String s) {
        if (s == null || !s.matches("\\d{2}:\\d{2}")) return null;
        return new int[]{Integer.parseInt(s.substring(0, 2)), Integer.parseInt(s.substring(3))};
    }

    /** 전화번호는 숫자 9~11자리 */
    static boolean isValidPhone(@Nullable String s) {
        int n = digits(s).length();
        return n >= 9 && n <= 11;
    }

    /** "대한민국 서울특별시 ..." → "서울특별시 ..." */
    static String cleanAddress(@Nullable String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.startsWith("대한민국 ")) t = t.substring(5);
        return t;
    }
}
