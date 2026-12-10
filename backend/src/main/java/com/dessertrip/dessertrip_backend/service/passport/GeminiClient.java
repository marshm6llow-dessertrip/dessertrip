package com.dessertrip.dessertrip_backend.service.passport;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gemini API (generateContent) 호출. (담당: 배시온)
 * - API 키는 application-local.properties 의 app.gemini.api-key (커밋 금지)
 * - 모델 ID 는 설정으로 바꿀 수 있다 (AI Studio 에서 고른 모델과 같게)
 */
@Component
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    /** 요청에 넣을 이미지 한 장 */
    public record InputImage(String mimeType, byte[] bytes) { }

    /** 모델이 돌려준 이미지 */
    public record OutputImage(String mimeType, byte[] bytes) { }

    private final String apiKey;
    private final String baseUrl;
    private final String imageModel;
    private final String textModel;
    private final RestClient http;

    public GeminiClient(@Value("${app.gemini.api-key:}") String apiKey,
                        @Value("${app.gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl,
                        @Value("${app.gemini.image-model:gemini-3-pro-image}") String imageModel,
                        @Value("${app.gemini.text-model:gemini-2.5-flash-lite}") String textModel) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.baseUrl = baseUrl;
        this.imageModel = imageModel;
        this.textModel = textModel;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(150));   // 이미지 생성은 수십 초 걸릴 수 있다
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public boolean configured() {
        // 예시 설정 파일의 '여기에_Gemini_API_키' 같은 자리표시자는 키가 없는 것으로 본다
        return !apiKey.isEmpty() && apiKey.chars().allMatch(c -> c > 32 && c < 127);
    }

    /** 이미지 + 글 → 이미지 1장. 비율 설정이 거부되면 설정 없이 한 번 더 시도한다. */
    public OutputImage generateImage(String prompt, List<InputImage> images, String aspectRatio) {
        requireKey();
        List<Object> parts = new ArrayList<>();
        for (InputImage img : images) {
            parts.add(Map.of("inline_data", Map.of(
                    "mime_type", img.mimeType(),
                    "data", Base64.getEncoder().encodeToString(img.bytes()))));
        }
        parts.add(Map.of("text", prompt));

        Map<String, Object> withRatio = new LinkedHashMap<>();
        withRatio.put("responseModalities", List.of("TEXT", "IMAGE"));
        withRatio.put("imageConfig", Map.of("aspectRatio", aspectRatio));
        try {
            return extractImage(call(imageModel, parts, withRatio));
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() != 400) throw toApiException(e);
            log.warn("Gemini rejected imageConfig, retrying without it: {}", shorten(e.getResponseBodyAsString()));
        }
        try {
            return extractImage(call(imageModel, parts, Map.of("responseModalities", List.of("TEXT", "IMAGE"))));
        } catch (RestClientResponseException e) {
            throw toApiException(e);
        }
    }

    /** 글 → 글 (이름 영문 변환 등). 실패하면 null */
    public String generateText(String prompt) {
        if (!configured()) return null;
        try {
            Map<?, ?> res = call(textModel, List.of(Map.of("text", prompt)), null);
            for (Map<?, ?> part : parts(res)) {
                Object t = part.get("text");
                if (t instanceof String s && !s.isBlank()) return s;
            }
        } catch (RuntimeException e) {
            log.warn("Gemini text call failed: {}", e.getMessage());
        }
        return null;
    }

    // ---------- 내부 ----------

    private Map<?, ?> call(String model, List<Object> parts, Map<String, Object> generationConfig) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("contents", List.of(Map.of("role", "user", "parts", parts)));
        if (generationConfig != null) body.put("generationConfig", generationConfig);
        Map<?, ?> res = http.post()
                .uri(baseUrl + "/models/" + model + ":generateContent")
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
        if (res == null) throw new ApiException(ErrorCode.INTERNAL_ERROR, "AI 응답이 비어 있어요.");
        return res;
    }

    private OutputImage extractImage(Map<?, ?> res) {
        for (Map<?, ?> part : parts(res)) {
            Object inline = part.containsKey("inlineData") ? part.get("inlineData") : part.get("inline_data");
            if (inline instanceof Map<?, ?> m && m.get("data") instanceof String data) {
                Object mime = m.containsKey("mimeType") ? m.get("mimeType") : m.get("mime_type");
                return new OutputImage(mime instanceof String s ? s : "image/png", Base64.getDecoder().decode(data));
            }
        }
        log.warn("Gemini returned no image: {}", shorten(String.valueOf(res)));
        throw new ApiException(ErrorCode.INTERNAL_ERROR, "AI가 이미지를 만들지 못했어요. 다시 시도해 주세요.");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<?, ?>> parts(Map<?, ?> res) {
        List<Map<?, ?>> out = new ArrayList<>();
        if (!(res.get("candidates") instanceof List<?> candidates)) return out;
        for (Object c : candidates) {
            if (!(c instanceof Map<?, ?> cm) || !(cm.get("content") instanceof Map<?, ?> content)) continue;
            if (!(content.get("parts") instanceof List<?> ps)) continue;
            for (Object p : ps) if (p instanceof Map<?, ?> pm) out.add(pm);
        }
        return out;
    }

    private void requireKey() {
        if (!configured()) {
            throw new ApiException(ErrorCode.INTERNAL_ERROR,
                    "AI 키가 설정되지 않았어요. 서버의 application-local.properties 에 app.gemini.api-key 를 넣어 주세요.");
        }
    }

    private static ApiException toApiException(RestClientResponseException e) {
        HttpStatusCode code = e.getStatusCode();
        log.warn("Gemini error {}: {}", code.value(), shorten(e.getResponseBodyAsString()));
        if (code.value() == 429) {
            return new ApiException(ErrorCode.TOO_MANY_REQUESTS,
                    "AI 사용 한도를 넘었거나 결제(크레딧)가 연결되지 않았어요. 잠시 후 다시 시도해 주세요.");
        }
        if (code.value() == 401 || code.value() == 403) {
            return new ApiException(ErrorCode.INTERNAL_ERROR, "AI 키가 올바르지 않거나 권한이 없어요.");
        }
        if (code.value() == 404) {
            return new ApiException(ErrorCode.INTERNAL_ERROR, "AI 모델 이름을 찾을 수 없어요. app.gemini.image-model 설정을 확인해 주세요.");
        }
        return new ApiException(ErrorCode.INTERNAL_ERROR, "AI 이미지 생성에 실패했어요. (" + code.value() + ")");
    }

    private static String shorten(String s) {
        if (s == null) return "";
        return s.length() > 500 ? s.substring(0, 500) + "…" : s;
    }
}
