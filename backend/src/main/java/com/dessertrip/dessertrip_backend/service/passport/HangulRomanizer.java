package com.dessertrip.dessertrip_backend.service.passport;

/**
 * 한글 → 로마자 (국어의 로마자 표기법 기본 규칙, 글자 단위). (담당: 배시온)
 * 여권 글자 번역(Gemini)이 실패했을 때만 쓰는 대비책이라 받침 소리 변화 같은 세부 규칙은 넣지 않았다.
 * 예: "카페 달콤" -> "kape dalkom", "소금빵" -> "sogeumppang". 한글이 아닌 글자는 그대로 둔다.
 */
final class HangulRomanizer {

    private static final String[] INITIAL = {
            "g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h"};
    private static final String[] MEDIAL = {
            "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo",
            "u", "wo", "we", "wi", "yu", "eu", "ui", "i"};
    private static final String[] FINAL = {
            "", "k", "k", "k", "n", "n", "n", "t", "l", "k", "m", "l", "l", "l", "p", "l",
            "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t"};

    private HangulRomanizer() { }

    static String romanize(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0xAC00 && c <= 0xD7A3) {
                int code = c - 0xAC00;
                int fin = code % 28, med = (code / 28) % 21, ini = code / 28 / 21;
                String start = INITIAL[ini];
                // 앞 글자 받침이 ㄹ 이고 이번 첫소리도 ㄹ 이면 "ll" (예: 달래 -> dallae)
                if (ini == 5 && out.length() > 0 && out.charAt(out.length() - 1) == 'l') start = "l";
                out.append(start).append(MEDIAL[med]).append(FINAL[fin]);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
