package com.example.dessertrip.ui.cafe.register;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;
import androidx.core.content.FileProvider;

import com.example.dessertrip.R;
import com.example.dessertrip.ui.collect.core.image.BitmapLoader;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 카페 등록 문의를 메일로 만든다. (담당: 배시온)
 * 받는 사람 = 팀 메일(R.string.cafe_inquiry_email), 본문 = 입력 내용 템플릿, 첨부 = 카페·메뉴 사진.
 * 사진은 메일 용량(보통 25MB) 안에 들어가도록 긴 변 1600px JPEG 로 줄여 앱 캐시에 사본을 만든 뒤 공유한다.
 */
final class CafeInquiryMail {

    private static final String CACHE_DIR = "cafe_inquiry";
    private static final int MAX_EDGE = 1600;
    private static final int JPEG_QUALITY = 82;

    private CafeInquiryMail() { }

    static String subject(@NonNull CafeRegisterDraft d) {
        return "[디저트립 카페 등록 문의] " + d.name;
    }

    /** 메일 본문 (팀이 보고 그대로 등록할 수 있는 모양) */
    static String body(@NonNull CafeRegisterDraft d) {
        StringBuilder b = new StringBuilder();
        b.append("디저트립 카페 등록 문의입니다.\n");
        b.append("첨부한 사진과 아래 내용으로 등록을 부탁드려요.\n\n");

        b.append("■ 기본 정보\n");
        line(b, "카페 이름", d.name);
        line(b, "한줄소개", d.intro);
        line(b, "주소", d.addressDetail.isEmpty() ? d.address : d.address + ", " + d.addressDetail);
        if (d.hasLocation()) {
            line(b, "지도 위치", String.format(Locale.ROOT, "https://maps.google.com/?q=%.6f,%.6f", d.latitude, d.longitude));
        }
        line(b, "사업자등록번호", RegisterFormat.businessNumber(d.businessNumber));
        b.append("\n");

        b.append("■ 메뉴 (").append(d.menus.size()).append("개)\n");
        for (int i = 0; i < d.menus.size(); i++) {
            CafeRegisterDraft.Menu m = d.menus.get(i);
            b.append(i + 1).append(". ").append(m.name);
            if (m.signature) b.append("  ★대표 메뉴");
            b.append("\n   ").append(m.category).append(" · ").append(RegisterFormat.price(m.price)).append("원")
                    .append(" · 사진 ").append(menuFileName(i)).append("\n");
            if (m.description != null && !m.description.trim().isEmpty()) {
                b.append("   ").append(m.description.trim()).append("\n");
            }
        }
        b.append("\n");

        b.append("■ 운영 정보\n");
        line(b, "영업시간", d.openTime + " ~ " + d.closeTime + " (" + openDays(d) + ")");
        line(b, "정기 휴무", closedDays(d));
        line(b, "브레이크 타임", d.hasBreak ? d.breakStart + " ~ " + d.breakEnd : "없음");
        line(b, "매장 전화번호", d.phone);
        line(b, "웹사이트 / SNS", d.website.isEmpty() ? "없음" : d.website);
        line(b, "편의 정보", amenities(d));
        b.append("\n");

        b.append("■ 문의하신 분\n");
        line(b, "성함", d.ownerName);
        line(b, "연락받을 번호", d.ownerPhone.isEmpty() ? "(메일로 연락)" : d.ownerPhone);
        if (!d.memo.isEmpty()) line(b, "남긴 말", d.memo);
        line(b, "개인정보 수집·이용 동의", "동의함 (" + new SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(new Date()) + ")");
        b.append("\n");

        b.append("■ 첨부 사진\n");
        for (int i = 0; i < d.photos.size(); i++) {
            b.append("- ").append(cafeFileName(i)).append(i == 0 ? " (대표 사진)" : "").append("\n");
        }
        for (int i = 0; i < d.menus.size(); i++) {
            b.append("- ").append(menuFileName(i)).append(" (").append(d.menus.get(i).name).append(")\n");
        }
        b.append("\n— 디저트립 앱에서 작성된 문의입니다.\n");
        return b.toString();
    }

    /**
     * 사진을 줄여서 캐시에 저장하고, 메일 앱이 읽을 수 있는 주소 목록을 돌려준다.
     * 파일 작업이므로 백그라운드 스레드에서 부른다.
     */
    @WorkerThread
    static ArrayList<Uri> prepareAttachments(@NonNull Context context, @NonNull CafeRegisterDraft d) throws IOException {
        File dir = new File(context.getCacheDir(), CACHE_DIR);
        if (dir.exists()) {
            File[] old = dir.listFiles();
            if (old != null) for (File f : old) //noinspection ResultOfMethodCallIgnored
                f.delete();
        } else if (!dir.mkdirs()) {
            throw new IOException("cannot create " + dir);
        }
        ArrayList<Uri> uris = new ArrayList<>();
        String authority = context.getPackageName() + ".cafeinquiry";
        for (int i = 0; i < d.photos.size(); i++) {
            uris.add(FileProvider.getUriForFile(context, authority, shrink(context, d.photos.get(i), new File(dir, cafeFileName(i)))));
        }
        for (int i = 0; i < d.menus.size(); i++) {
            uris.add(FileProvider.getUriForFile(context, authority, shrink(context, d.menus.get(i).photo, new File(dir, menuFileName(i)))));
        }
        return uris;
    }

    /**
     * "보내기" 화면.
     * mailOnly = true: 메일 앱만 바로 뜨게 거른다 (mailto 기준). 기기·메일 앱에 따라 이 방식으로 Gmail 을 못 찾는 경우가 있어서,
     * 실패하면 mailOnly = false 로 다시 만들어 공유 앱 고르기 창(Gmail 포함)을 띄운다.
     */
    static Intent buildIntent(@NonNull Context context, @NonNull CafeRegisterDraft d, @NonNull ArrayList<Uri> attachments,
                              boolean mailOnly) {
        Intent send = new Intent(Intent.ACTION_SEND_MULTIPLE);
        send.setType("image/jpeg");
        send.putExtra(Intent.EXTRA_EMAIL, new String[]{context.getString(R.string.cafe_inquiry_email)});
        send.putExtra(Intent.EXTRA_SUBJECT, subject(d));
        send.putExtra(Intent.EXTRA_TEXT, body(d));
        send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, attachments);
        // 첨부 사진을 메일 앱이 읽을 수 있게 권한을 넘긴다 (ClipData 에도 넣어야 모든 기기에서 전달된다)
        if (!attachments.isEmpty()) {
            ClipData clip = ClipData.newRawUri("photo", attachments.get(0));
            for (int i = 1; i < attachments.size(); i++) clip.addItem(new ClipData.Item(attachments.get(i)));
            send.setClipData(clip);
        }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (mailOnly) {
            // 메신저·드라이브 말고 메일 앱만 고를 수 있게
            send.setSelector(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")));
            return send;
        }
        Intent chooser = Intent.createChooser(send, "메일 앱을 골라 주세요");
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return chooser;
    }

    private static File shrink(Context context, Uri source, File target) throws IOException {
        Bitmap bitmap = BitmapLoader.load(context.getContentResolver(), source, MAX_EDGE);
        try (OutputStream out = new FileOutputStream(target)) {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) throw new IOException("jpeg encode failed");
        } finally {
            bitmap.recycle();
        }
        return target;
    }

    static String cafeFileName(int index) { return "cafe_" + (index + 1) + ".jpg"; }

    static String menuFileName(int index) { return "menu_" + (index + 1) + ".jpg"; }

    private static void line(StringBuilder b, String label, String value) {
        b.append("- ").append(label).append(": ").append(value == null ? "" : value).append("\n");
    }

    private static String openDays(CafeRegisterDraft d) {
        List<String> days = new ArrayList<>();
        for (int i = 0; i < 7; i++) if (!d.closedDays[i]) days.add(CafeRegisterDraft.DAY_NAMES[i]);
        return days.size() == 7 ? "매일" : String.join("·", days);
    }

    private static String closedDays(CafeRegisterDraft d) {
        List<String> days = new ArrayList<>();
        for (int i = 0; i < 7; i++) if (d.closedDays[i]) days.add(CafeRegisterDraft.DAY_NAMES[i]);
        return days.isEmpty() ? "없음" : "매주 " + String.join(", ", days) + "요일";
    }

    private static String amenities(CafeRegisterDraft d) {
        List<String> list = new ArrayList<>();
        if (d.takeout) list.add("포장 가능");
        if (d.dineIn) list.add("매장 이용");
        if (d.parking) list.add("주차 가능");
        return list.isEmpty() ? "선택 안 함" : String.join(", ", list);
    }
}
