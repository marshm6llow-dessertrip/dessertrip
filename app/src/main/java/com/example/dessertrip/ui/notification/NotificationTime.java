package com.example.dessertrip.ui.notification;

import androidx.annotation.Nullable;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** 알림 시간 문구: 방금 전 / 30분 전 / 2시간 전 / 어제 / 3일 전 / 11월 2일 */
final class NotificationTime {

    private NotificationTime() { }

    static String relative(@Nullable LocalDateTime time, LocalDateTime now) {
        if (time == null) return "";
        long minutes = Duration.between(time, now).toMinutes();
        if (minutes < 1) return "방금 전";
        long days = ChronoUnit.DAYS.between(time.toLocalDate(), now.toLocalDate());
        if (days <= 0) {
            if (minutes < 60) return minutes + "분 전";
            return (minutes / 60) + "시간 전";
        }
        if (days == 1) return "어제";
        if (days <= 30) return days + "일 전";
        return time.getMonthValue() + "월 " + time.getDayOfMonth() + "일";
    }

    static boolean isToday(@Nullable LocalDateTime time, LocalDate today) {
        return time != null && time.toLocalDate().equals(today);
    }
}
