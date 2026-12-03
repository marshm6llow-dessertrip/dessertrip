package com.example.dessertrip.data;

import androidx.annotation.Nullable;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * 구글 영업시간(요일별 여는·닫는 시각)으로 "다음에 언제 열고/닫는지" 문구를 만든다. (담당: 배시온)
 * 예) 영업 종료 → "오전 10:00에 영업 시작", "내일 오전 10:00에 영업 시작", "수요일 오전 11:00에 영업 시작"
 *     영업 중   → "오후 10:00에 영업 종료"
 *
 * 시각은 "일요일 0시부터 몇 분째인지"(0 ~ 10079)로 다룬다.
 */
public final class OpeningHoursText {

    public static final int MINUTES_PER_WEEK = 7 * 24 * 60;
    public static final int NO_CLOSE = -1; // 닫는 시각 없음 = 24시간 영업

    private static final String[] DAY_NAMES = {"일요일", "월요일", "화요일", "수요일", "목요일", "금요일", "토요일"};

    /** 한 번의 영업 구간 (여는 시각, 닫는 시각). 단위: 주 시작부터 분 */
    public static final class Period {
        public final int open;
        public final int close;

        public Period(int open, int close) {
            this.open = open;
            this.close = close;
        }
    }

    private OpeningHoursText() { }

    /**
     * 다음 변화 문구.
     * @param openNow 구글이 알려준 지금 영업 여부 (null이면 영업 구간으로 직접 계산)
     * @return null이면 표시할 문구 없음 (영업시간 정보 없음)
     */
    @Nullable
    public static String nextChange(@Nullable List<Period> periods, @Nullable Integer utcOffsetMinutes,
                                    @Nullable Boolean openNow, long nowMillis) {
        if (periods == null || periods.isEmpty()) return null;
        for (Period p : periods) {
            if (p.close == NO_CLOSE) return "24시간 영업";
        }
        int now = minuteOfWeek(nowMillis, utcOffsetMinutes);
        boolean open = openNow != null ? openNow : isOpenAt(periods, now);

        int best = Integer.MAX_VALUE;
        for (Period p : periods) {
            int target = open ? p.close : p.open;
            int diff = Math.floorMod(target - now, MINUTES_PER_WEEK);
            if (diff == 0) diff = MINUTES_PER_WEEK; // 지금 막 바뀐 시각은 다음 주로
            if (diff < best) best = diff;
        }
        if (best == Integer.MAX_VALUE) return null;
        int target = (now + best) % MINUTES_PER_WEEK;
        return dayPrefix(now, best, target) + timeText(target % (24 * 60))
                + (open ? "에 영업 종료" : "에 영업 시작");
    }

    /** 영업 구간 안에 있는지 (자정을 넘기는 구간 포함) */
    static boolean isOpenAt(List<Period> periods, int now) {
        for (Period p : periods) {
            int length = Math.floorMod(p.close - p.open, MINUTES_PER_WEEK);
            int since = Math.floorMod(now - p.open, MINUTES_PER_WEEK);
            if (since < length) return true;
        }
        return false;
    }

    /** 오늘이면 "", 내일이면 "내일 ", 그 뒤면 "수요일 " */
    private static String dayPrefix(int now, int diff, int target) {
        int today = now / (24 * 60);
        int targetDay = target / (24 * 60);
        int days = Math.floorMod(targetDay - today, 7);
        if (days == 0 && diff < 24 * 60) return "";
        if (days == 1) return "내일 ";
        return DAY_NAMES[targetDay] + " ";
    }

    /** 600 → "오전 10:00", 930 → "오후 3:30", 720 → "오후 12:00", 0 → "오전 12:00" */
    static String timeText(int minuteOfDay) {
        int hour = minuteOfDay / 60;
        int minute = minuteOfDay % 60;
        String ampm = hour < 12 ? "오전" : "오후";
        int h12 = hour % 12 == 0 ? 12 : hour % 12;
        return String.format(Locale.KOREA, "%s %d:%02d", ampm, h12, minute);
    }

    /** 카페 현지 시각 기준 "일요일 0시부터 몇 분째". 오프셋을 모르면 기기 시간대 */
    static int minuteOfWeek(long nowMillis, @Nullable Integer utcOffsetMinutes) {
        Calendar c = Calendar.getInstance(utcOffsetMinutes != null
                ? TimeZone.getTimeZone("UTC") : TimeZone.getDefault());
        c.setTimeInMillis(utcOffsetMinutes != null ? nowMillis + utcOffsetMinutes * 60_000L : nowMillis);
        int day = c.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY; // 일요일 = 0
        return day * 24 * 60 + c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    /** 구글 요일 이름(SUNDAY 등) → 0~6 */
    static int dayIndex(String googleDayName) {
        switch (googleDayName) {
            case "SUNDAY": return 0;
            case "MONDAY": return 1;
            case "TUESDAY": return 2;
            case "WEDNESDAY": return 3;
            case "THURSDAY": return 4;
            case "FRIDAY": return 5;
            default: return 6; // SATURDAY
        }
    }
}
