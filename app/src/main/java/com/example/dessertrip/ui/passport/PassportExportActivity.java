package com.example.dessertrip.ui.passport;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.databinding.ActivityPassportExportBinding;
import com.example.dessertrip.databinding.ItemPassportPickBinding;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;
import com.example.dessertrip.ui.collect.core.network.AuthInterceptor;
import com.example.dessertrip.ui.collect.data.ArchiveItemDto;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 디저트 여권 만들기 (프리미엄, AI). (담당: 배시온)
 * 1) 도감 스티커를 1~4개 고른다 (고른 순서가 여권 배치 순서)
 * 2) POST /api/v1/passport-export → 서버가 Gemini 로 여권 이미지를 만들어 PNG 로 돌려준다 (수십 초)
 * 3) 미리 보기 → 갤러리 저장 / 공유
 * 예시 모드: 서버에 AI 결제·키가 없으면 미리 만든 예시 이미지가 오고(응답 헤더 X-Passport-Demo: true),
 *          결과 화면에 "예시 이미지"라고 표시한다. 저장 파일 이름도 dessert-passport-example-… 로 구분한다.
 */
public class PassportExportActivity extends AppCompatActivity {

    private static final int MAX = 4;
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private ActivityPassportExportBinding b;
    private final List<ArchiveItemDto> items = new ArrayList<>();
    private final List<Long> picked = new ArrayList<>();   // 고른 순서대로 (디저트 id)
    private final PickAdapter adapter = new PickAdapter();
    private final Handler main = new Handler(Looper.getMainLooper());
    private OkHttpClient http;
    @Nullable private Call running;
    @Nullable private byte[] resultPng;
    @Nullable private Uri savedUri;
    private int remainingToday = -1;
    private boolean demoMode;          // 서버가 예시 모드인지 (quota 응답)
    private boolean resultIsDemo;      // 지금 보여 주는 결과가 예시 이미지인지

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityPassportExportBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(b.passportRoot, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        http = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(DessertApplication.container(this).tokenStore))
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(180, TimeUnit.SECONDS)      // AI 이미지 생성 대기
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();

        b.rvPassportPick.setLayoutManager(new GridLayoutManager(this, 3));
        b.rvPassportPick.setAdapter(adapter);
        b.btnPassportBack.setOnClickListener(v -> finish());
        b.btnPassportMake.setOnClickListener(v -> make());
        b.btnPassportAgain.setOnClickListener(v -> showPicker());
        b.btnPassportSave.setOnClickListener(v -> {
            Uri uri = saveToGallery();
            if (uri != null) Toast.makeText(this, "갤러리의 Pictures/Dessertrip 에 저장했어요", Toast.LENGTH_SHORT).show();
        });
        b.btnPassportShare.setOnClickListener(v -> share());

        updateHint();
        updateMakeButton();
        loadStickers();
        loadQuota();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (running != null) running.cancel();
    }

    // ---------- 1. 스티커 고르기 ----------

    private void loadStickers() {
        DessertApplication.container(this).repository.getArchive(new ApiCallback<List<ArchiveItemDto>>() {
            @Override public void onSuccess(List<ArchiveItemDto> data) {
                if (isFinishing()) return;
                items.clear();
                if (data != null) for (ArchiveItemDto d : data) if (d.stickerUrl != null) items.add(d);
                adapter.notifyDataSetChanged();
                b.tvPassportEmpty.setText("도감에 스티커가 없어요\n먼저 디저트를 기록해 주세요");
                b.tvPassportEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override public void onError(ApiError error) {
                if (isFinishing()) return;
                b.tvPassportEmpty.setText(error.userMessage);
                b.tvPassportEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    private void loadQuota() {
        Request req = new Request.Builder().url(BuildConfig.BASE_URL + "api/v1/passport-export/quota").get().build();
        http.newCall(req).enqueue(new Callback() {
            @Override public void onFailure(@NonNull Call call, @NonNull IOException e) { }

            @Override public void onResponse(@NonNull Call call, @NonNull Response res) throws IOException {
                try (ResponseBody body = res.body()) {
                    if (!res.isSuccessful() || body == null) return;
                    JsonObject o = JsonParser.parseString(body.string()).getAsJsonObject();
                    int remaining = o.has("remaining_today") ? o.get("remaining_today").getAsInt() : -1;
                    boolean demo = o.has("demo") && o.get("demo").getAsBoolean();
                    main.post(() -> { remainingToday = remaining; demoMode = demo; updateHint(); updateMakeButton(); });
                } catch (RuntimeException ignored) { }
            }
        });
    }

    private void toggle(ArchiveItemDto item) {
        if (picked.remove(item.id)) {
            adapter.notifyDataSetChanged();   // 순서 번호가 바뀌므로 전체 갱신
        } else if (picked.size() >= MAX) {
            Toast.makeText(this, "스티커는 " + MAX + "개까지 고를 수 있어요", Toast.LENGTH_SHORT).show();
            return;
        } else {
            picked.add(item.id);
            adapter.notifyDataSetChanged();
        }
        updateMakeButton();
    }

    private void updateHint() {
        String text = "여권에 찍을 스티커를 최대 " + MAX + "개 골라 주세요";
        if (demoMode) text += " · 지금은 예시 모드예요";
        else if (remainingToday >= 0) text += " · 오늘 " + remainingToday + "번 남았어요";
        b.tvPassportHint.setText(text);
    }

    private void updateMakeButton() {
        b.btnPassportMake.setText("여권 만들기 (" + picked.size() + "/" + MAX + ")");
        b.btnPassportMake.setEnabled(!picked.isEmpty() && (demoMode || remainingToday != 0));
    }

    // ---------- 2. 만들기 ----------

    private void make() {
        if (picked.isEmpty() || running != null) return;
        StringBuilder ids = new StringBuilder();
        for (Long id : picked) { if (ids.length() > 0) ids.append(','); ids.append(id); }
        RequestBody body = RequestBody.create("{\"dessert_ids\":[" + ids + "]}", JSON);
        Request req = new Request.Builder().url(BuildConfig.BASE_URL + "api/v1/passport-export").post(body).build();

        showLoading();
        running = http.newCall(req);
        running.enqueue(new Callback() {
            @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                main.post(() -> {
                    running = null;
                    if (isFinishing() || call.isCanceled()) return;
                    showPicker();
                    Toast.makeText(PassportExportActivity.this,
                            "서버 응답이 없어요. 서버가 켜져 있는지 확인해 주세요.", Toast.LENGTH_LONG).show();
                });
            }

            @Override public void onResponse(@NonNull Call call, @NonNull Response res) throws IOException {
                byte[] bytes;
                String error = null;
                try (ResponseBody rb = res.body()) {
                    bytes = rb == null ? null : rb.bytes();
                }
                if (!res.isSuccessful() || bytes == null) {
                    error = errorMessage(bytes, res.code());
                    bytes = null;
                }
                final byte[] png = bytes;
                final String message = error;
                final boolean demo = "true".equalsIgnoreCase(res.header("X-Passport-Demo"));
                main.post(() -> {
                    running = null;
                    if (isFinishing()) return;
                    if (png == null) {
                        showPicker();
                        Toast.makeText(PassportExportActivity.this, message, Toast.LENGTH_LONG).show();
                        return;
                    }
                    showResult(png, demo);
                    loadQuota();
                });
            }
        });
    }

    private static String errorMessage(@Nullable byte[] body, int code) {
        if (body != null) {
            try {
                JsonObject o = JsonParser.parseString(new String(body, "UTF-8")).getAsJsonObject();
                if (o.has("message") && !o.get("message").isJsonNull()) return o.get("message").getAsString();
            } catch (Exception ignored) { }
        }
        return "여권을 만들지 못했어요. (" + code + ")";
    }

    // ---------- 3. 결과 ----------

    private void showLoading() {
        b.layoutPassportLoading.setVisibility(View.VISIBLE);
        b.btnPassportMake.setEnabled(false);
    }

    private void showPicker() {
        resultPng = null;
        savedUri = null;
        resultIsDemo = false;
        b.tvPassportDemoNote.setVisibility(View.GONE);
        b.layoutPassportLoading.setVisibility(View.GONE);
        b.ivPassportResult.setVisibility(View.GONE);
        b.ivPassportResult.setImageDrawable(null);
        b.rvPassportPick.setVisibility(View.VISIBLE);
        b.btnPassportMake.setVisibility(View.VISIBLE);
        b.layoutPassportActions.setVisibility(View.GONE);
        updateMakeButton();
    }

    private void showResult(byte[] png, boolean demo) {
        Bitmap bitmap = BitmapFactory.decodeByteArray(png, 0, png.length);
        if (bitmap == null) {
            showPicker();
            Toast.makeText(this, "이미지를 열 수 없어요. 다시 시도해 주세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        resultPng = png;
        savedUri = null;
        resultIsDemo = demo;
        b.tvPassportDemoNote.setVisibility(demo ? View.VISIBLE : View.GONE);
        b.layoutPassportLoading.setVisibility(View.GONE);
        b.rvPassportPick.setVisibility(View.GONE);
        b.tvPassportEmpty.setVisibility(View.GONE);
        b.ivPassportResult.setImageBitmap(bitmap);
        b.ivPassportResult.setVisibility(View.VISIBLE);
        b.btnPassportMake.setVisibility(View.GONE);
        b.layoutPassportActions.setVisibility(View.VISIBLE);
    }

    /** 갤러리(Pictures/Dessertrip)에 PNG 저장. 이미 저장했으면 그 주소를 돌려준다. */
    @Nullable
    private Uri saveToGallery() {
        if (resultPng == null) return null;
        if (savedUri != null) return savedUri;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(this, "Android 10 이상에서 저장할 수 있어요", Toast.LENGTH_SHORT).show();
            return null;
        }
        String name = (resultIsDemo ? "dessert-passport-example-" : "dessert-passport-") + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".png";
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Dessertrip");
        values.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) {
            Toast.makeText(this, "저장하지 못했어요", Toast.LENGTH_SHORT).show();
            return null;
        }
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new IOException("no stream");
            out.write(resultPng);
        } catch (IOException e) {
            getContentResolver().delete(uri, null, null);
            Toast.makeText(this, "저장하지 못했어요", Toast.LENGTH_SHORT).show();
            return null;
        }
        values.clear();
        values.put(MediaStore.Images.Media.IS_PENDING, 0);
        getContentResolver().update(uri, values, null, null);
        savedUri = uri;
        return uri;
    }

    /** 갤러리에 저장한 뒤 그 이미지를 공유 */
    private void share() {
        Uri uri = saveToGallery();
        if (uri == null) return;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("image/png");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, "디저트 여권 공유"));
    }

    // ---------- 목록 ----------

    private final class PickAdapter extends RecyclerView.Adapter<PickAdapter.Holder> {

        final class Holder extends RecyclerView.ViewHolder {
            final ItemPassportPickBinding v;
            Holder(ItemPassportPickBinding v) { super(v.getRoot()); this.v = v; }
        }

        @NonNull @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemPassportPickBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            ArchiveItemDto item = items.get(position);
            Glide.with(h.v.ivPickSticker).load(item.stickerUrl).into(h.v.ivPickSticker);
            h.v.tvPickName.setText(item.name);
            int order = picked.indexOf(item.id);
            h.v.pickCard.setSelected(order >= 0);
            h.v.tvPickOrder.setVisibility(order >= 0 ? View.VISIBLE : View.GONE);
            if (order >= 0) h.v.tvPickOrder.setText(String.valueOf(order + 1));
            h.v.getRoot().setOnClickListener(x -> toggle(item));
        }

        @Override
        public int getItemCount() { return items.size(); }
    }
}
