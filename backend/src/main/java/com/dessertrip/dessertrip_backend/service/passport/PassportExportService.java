package com.dessertrip.dessertrip_backend.service.passport;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.entity.collect.Cafe;
import com.dessertrip.dessertrip_backend.entity.collect.Dessert;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.repository.collect.DessertRepository;
import com.dessertrip.dessertrip_backend.service.collect.CurrentUserService;
import com.dessertrip.dessertrip_backend.service.collect.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 디저트 여권 PNG 내보내기 (프리미엄 기능). (담당: 배시온)
 * 고른 도감 항목 1~4개의 사진·카페·날짜·이름·도감 번호로 프롬프트를 채워 Gemini 이미지 모델에 보낸다.
 * DB 를 읽는 동안만 트랜잭션을 쓰고, 오래 걸리는 AI 호출은 트랜잭션 밖에서 한다.
 *
 * 예시 모드 (app.passport.mode):
 *  - auto (기본): API 키가 없거나 AI 생성이 실패하면(결제·한도·키 문제 등) 미리 만든 예시 이미지를 돌려준다.
 *  - demo: 항상 예시 이미지.  - live: 항상 실제 생성 (실패하면 오류).
 *  예시 이미지는 결과의 demo=true 로 알려 주고, 앱은 "예시 이미지"라고 표시한다.
 */
@Service
public class PassportExportService {

    private static final Logger log = LoggerFactory.getLogger(PassportExportService.class);
    public static final int MAX_ITEMS = 4;
    private static final DateTimeFormatter STAMP_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    /** 내보내기 결과. demo=true 면 실제 생성이 아니라 미리 만든 예시 이미지 */
    public record Result(byte[] png, boolean demo) { }

    private static final String DEMO_IMAGE = "passport/demo-passport.jpg";

    /** DB 에서 읽은 한 항목 (영문 변환 전) */
    private record Item(String cafeName, LocalDate date, String dessertName, long number,
                        GeminiClient.InputImage image) { }

    private final CurrentUserService currentUser;
    private final DessertRepository desserts;
    private final FileStorageService files;
    private final GeminiClient gemini;
    private final TransactionTemplate tx;
    private final int dailyLimit;
    private final String mode;   // auto | demo | live
    // 하루 사용 횟수 (발표용 간단 제한: 서버를 다시 켜면 초기화)
    private final Map<String, Integer> usedToday = new ConcurrentHashMap<>();

    public PassportExportService(CurrentUserService currentUser, DessertRepository desserts, FileStorageService files,
                                 GeminiClient gemini, PlatformTransactionManager transactions,
                                 @Value("${app.passport.daily-limit:5}") int dailyLimit,
                                 @Value("${app.passport.mode:auto}") String mode) {
        this.currentUser = currentUser;
        this.desserts = desserts;
        this.files = files;
        this.gemini = gemini;
        this.tx = new TransactionTemplate(transactions);
        this.tx.setReadOnly(true);
        this.dailyLimit = dailyLimit;
        this.mode = mode == null ? "auto" : mode.trim().toLowerCase(Locale.ROOT);
    }

    /** 지금 설정으로는 예시 이미지만 줄 수 있는지 */
    public boolean demoOnly() {
        return "demo".equals(mode) || (!"live".equals(mode) && !gemini.configured());
    }

    public Result export(List<Integer> rawIds) {
        List<Integer> ids = checkIds(rawIds);
        User me = currentUser.get();
        if (demoOnly()) return demo();
        String quotaKey = me.getId() + ":" + LocalDate.now();
        int used = usedToday.getOrDefault(quotaKey, 0);
        if (used >= dailyLimit) {
            throw new ApiException(ErrorCode.TOO_MANY_REQUESTS,
                    "오늘은 여권 만들기를 " + dailyLimit + "번 모두 사용했어요. 내일 다시 만들어 주세요.");
        }

        List<Item> items = tx.execute(status -> load(me.getId(), ids));
        List<PassportPrompt.Entry> entries = toEnglish(items);
        int leftPage = (int) Math.max(1, items.stream().mapToLong(Item::number).max().orElse(1));
        String prompt = PassportPrompt.build(entries, leftPage);

        List<GeminiClient.InputImage> images = new ArrayList<>();
        for (Item it : items) images.add(it.image());
        GeminiClient.OutputImage out;
        try {
            out = gemini.generateImage(prompt, images, "4:3");
        } catch (RuntimeException e) {
            // auto: 결제·한도·키 문제 등으로 AI 생성을 못 하면 예시 이미지로 대신한다 (앱은 '예시'라고 표시)
            if ("auto".equals(mode)) {
                log.warn("passport: AI generation unavailable ({}), returning demo image", e.getMessage());
                return demo();
            }
            throw e;
        }

        usedToday.merge(quotaKey, 1, Integer::sum);
        return new Result(toPng(out), false);
    }

    /** 미리 만든 예시 여권 이미지 (resources/passport/demo-passport.jpg) */
    private Result demo() {
        try (InputStream in = new org.springframework.core.io.ClassPathResource(DEMO_IMAGE).getInputStream()) {
            return new Result(toPng(new GeminiClient.OutputImage("image/jpeg", in.readAllBytes())), true);
        } catch (IOException e) {
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "예시 이미지를 찾을 수 없어요.");
        }
    }

    public int remainingToday() {
        User me = currentUser.get();
        return Math.max(0, dailyLimit - usedToday.getOrDefault(me.getId() + ":" + LocalDate.now(), 0));
    }

    // ---------- DB ----------

    private static List<Integer> checkIds(List<Integer> raw) {
        LinkedHashSet<Integer> ids = new LinkedHashSet<>();
        if (raw != null) for (Integer id : raw) if (id != null && id > 0) ids.add(id);
        if (ids.isEmpty() || ids.size() > MAX_ITEMS) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "dessert_ids",
                    "스티커를 1개에서 " + MAX_ITEMS + "개까지 골라 주세요.");
        }
        return new ArrayList<>(ids);
    }

    private List<Item> load(Integer userId, List<Integer> ids) {
        List<Item> out = new ArrayList<>();
        for (Integer id : ids) {
            Dessert d = desserts.findByIdAndUserId(id, userId)
                    .orElseThrow(() -> new ApiException(ErrorCode.DESSERT_NOT_FOUND));
            Cafe cafe = d.getCafe();
            String name = Dessert.UNNAMED.equals(d.getName()) ? "" : d.getName();
            LocalDate date = d.getVisitDate() != null ? d.getVisitDate()
                    : d.getCreatedAt() != null ? d.getCreatedAt().toLocalDate() : LocalDate.now();
            long number = desserts.countByUserIdAndIdLessThanEqual(userId, d.getId());
            out.add(new Item(cafe == null ? "" : cafe.getName(), date, name, number, photoOf(d)));
        }
        return out;
    }

    /** 기록 원본 사진 첫 장, 없으면 스티커 이미지 */
    private GeminiClient.InputImage photoOf(Dessert d) {
        List<String> candidates = new ArrayList<>(d.imageFileNames());
        if (d.getSticker() != null && d.getSticker().getImgUrl() != null) candidates.add(d.getSticker().getImgUrl());
        for (String name : candidates) {
            try (InputStream in = files.load(name).getInputStream()) {
                return new GeminiClient.InputImage(files.contentType(name), in.readAllBytes());
            } catch (IOException | RuntimeException e) {
                log.warn("passport: cannot read image {} of dessert {}", name, d.getId());
            }
        }
        throw new ApiException(ErrorCode.FILE_NOT_FOUND, "사진이 없는 스티커가 있어요. 다른 스티커를 골라 주세요.");
    }

    // ---------- 글자 (영문 대문자) ----------

    /** 카페·디저트 이름을 한 번의 텍스트 호출로 영문 변환. 실패하면 영문/숫자만 남기는 방식으로 대신한다. */
    private List<PassportPrompt.Entry> toEnglish(List<Item> items) {
        StringBuilder q = new StringBuilder("""
                Convert each Korean cafe name and dessert name to a short natural English name for a passport stamp.
                Rules: translate dessert names (e.g. 딸기 생크림 케이크 -> STRAWBERRY SHORTCAKE, 소금빵 -> SALT BREAD, 휘낭시에 -> FINANCIER),
                for cafe names use the brand's official English name if it has one (e.g. 스타벅스 -> STARBUCKS),
                otherwise romanize the brand and translate generic words (e.g. 카페 달콤 -> CAFE DALKOM, 달콤 베이커리 -> DALKOM BAKERY),
                drop branch suffixes like 강남점/역점 if the name gets too long, keep names already in English.
                Uppercase A-Z, digits, spaces, & and ' only. Max 26 characters each.
                Output exactly one line per item in the form: index|CAFE|DESSERT
                No other text.
                """);
        for (int i = 0; i < items.size(); i++) {
            q.append(i + 1).append('|').append(items.get(i).cafeName()).append('|').append(items.get(i).dessertName()).append('\n');
        }
        String[][] names = new String[items.size()][2];
        String answer = gemini.generateText(q.toString());
        if (answer != null) {
            for (String line : answer.split("\\R")) {
                String[] p = line.trim().split("\\|");
                if (p.length < 3) continue;
                try {
                    int idx = Integer.parseInt(p[0].trim()) - 1;
                    if (idx >= 0 && idx < items.size()) {
                        names[idx][0] = clean(p[1]);
                        names[idx][1] = clean(p[2]);
                    }
                } catch (NumberFormatException ignored) { }
            }
        }
        List<PassportPrompt.Entry> out = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            // 번역 실패 시: 한글은 로마자로 바꿔서라도 남긴다 (예: 소금빵 -> SOGEUMPPANG)
            String cafe = orElse(names[i][0], clean(HangulRomanizer.romanize(it.cafeName())), "DESSERT CAFE");
            String dessert = orElse(names[i][1], clean(HangulRomanizer.romanize(it.dessertName())), "DESSERT");
            out.add(new PassportPrompt.Entry(cafe, it.date().format(STAMP_DATE).toUpperCase(Locale.ENGLISH),
                    dessert, String.format(Locale.ROOT, "%03d", it.number())));
        }
        return out;
    }

    /** 영문 대문자·숫자·공백·&·' 만 남기고 26자로 자른다 (한글은 먼저 HangulRomanizer 로 바꿔 넣는다) */
    private static String clean(String s) {
        if (s == null) return "";
        String ascii = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ENGLISH).replaceAll("[^A-Z0-9 &']", " ").replaceAll("\\s+", " ").trim();
        return ascii.length() > 26 ? ascii.substring(0, 26).trim() : ascii;
    }

    private static String orElse(String a, String b, String fallback) {
        if (a != null && !a.isBlank()) return a;
        if (b != null && !b.isBlank()) return b;
        return fallback;
    }

    // ---------- 결과 ----------

    /** 모델이 JPEG 등으로 줘도 PNG 로 바꿔 돌려준다 (바꿀 수 없으면 받은 그대로) */
    private static byte[] toPng(GeminiClient.OutputImage out) {
        if ("image/png".equalsIgnoreCase(out.mimeType())) return out.bytes();
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(out.bytes()));
            if (img == null) return out.bytes();
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(img, "png", png);
            return png.toByteArray();
        } catch (IOException e) {
            return out.bytes();
        }
    }
}
