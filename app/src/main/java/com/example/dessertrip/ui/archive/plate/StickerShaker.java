package com.example.dessertrip.ui.archive.plate;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Random;

/**
 * 휴대폰을 흔들면 앨범 위 스티커가 흔들린다. (담당: 배시온)
 * - 가속도 센서로 흔들기를 감지한다 (화면이 보일 때만 start, 안 보이면 stop).
 * - 스티커는 자기가 붙어 있는 페이지(왼쪽 / 오른쪽) 안에서만 움직인다. 가운데 제본선을 넘지 않는다.
 *
 * 스티커 ImageView 의 기본 기울기는 setTag(Float) 로 넣어 두면 흔든 뒤 그 각도로 돌아온다.
 */
public final class StickerShaker implements SensorEventListener {

    public interface Listener {
        void onShake();
    }

    private static final float SHAKE_G = 2.0f;        // 중력의 2배 이상 가속하면 흔든 것으로 본다
    private static final long MIN_GAP_MS = 450;       // 한 번 흔들 때 여러 번 감지되지 않게

    @Nullable private final SensorManager sensors;
    @Nullable private final Sensor accelerometer;
    private final Listener listener;
    private long lastShake;
    private boolean running;

    public StickerShaker(@NonNull Context context, @NonNull Listener listener) {
        this.listener = listener;
        sensors = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
    }

    public void start() {
        if (running || sensors == null || accelerometer == null) return;
        running = sensors.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
    }

    public void stop() {
        if (!running || sensors == null) return;
        sensors.unregisterListener(this);
        running = false;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float gx = event.values[0] / SensorManager.GRAVITY_EARTH;
        float gy = event.values[1] / SensorManager.GRAVITY_EARTH;
        float gz = event.values[2] / SensorManager.GRAVITY_EARTH;
        double g = Math.sqrt(gx * gx + gy * gy + gz * gz);
        if (g < SHAKE_G) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastShake < MIN_GAP_MS) return;
        lastShake = now;
        listener.onShake();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    // ----- 스티커 움직이기 -----

    /** 앨범(스티커가 들어 있는 FrameLayout) 안의 스티커들을 각자 페이지 안에서 흔든다 */
    public static void shakeStickers(@Nullable ViewGroup album, @NonNull Random random) {
        if (album == null) return;
        int w = album.getWidth(), h = album.getHeight();
        if (w <= 0 || h <= 0) return;
        float edge = 6 * album.getResources().getDisplayMetrics().density;

        for (int i = 0; i < album.getChildCount(); i++) {
            View v = album.getChildAt(i);
            if (!(v instanceof ImageView) || v.getWidth() <= 0) continue;   // 스티커만 (말풍선·안내 글자는 제외)
            float[] page = pageBounds(v, w, h, edge);
            float rangeX = (page[2] - page[0]) * 0.35f;
            float rangeY = (page[3] - page[1]) * 0.25f;
            float nx = clamp(v.getX() + (random.nextFloat() * 2 - 1) * rangeX, page[0], page[2]);
            float ny = clamp(v.getY() + (random.nextFloat() * 2 - 1) * rangeY, page[1], page[3]);
            float base = v.getTag() instanceof Float ? (Float) v.getTag() : 0f;
            float wobble = (random.nextBoolean() ? 1 : -1) * (8 + random.nextFloat() * 10);

            v.animate().cancel();
            v.animate()
                    .x(nx).y(ny)
                    .rotation(base + wobble)
                    .setDuration(320)
                    .setInterpolator(new OvershootInterpolator(1.8f))
                    .withEndAction(() -> v.animate().rotation(base).setDuration(260)
                            .setInterpolator(new OvershootInterpolator(2.5f)).start())
                    .start();
        }
    }

    /**
     * 스티커 중심이 있는 페이지 안에서 스티커 왼쪽 위 모서리가 갈 수 있는 범위 {minX, minY, maxX, maxY}.
     * 왼쪽 페이지 = 앨범 왼쪽 절반, 오른쪽 페이지 = 오른쪽 절반.
     */
    public static float[] pageBounds(@NonNull View sticker, int albumWidth, int albumHeight, float edge) {
        float mid = albumWidth / 2f;
        boolean left = sticker.getX() + sticker.getWidth() / 2f < mid;
        float minX = left ? edge : mid + edge;
        float maxX = (left ? mid - edge : albumWidth - edge) - sticker.getWidth();
        float minY = edge;
        float maxY = albumHeight - edge - sticker.getHeight();
        return new float[]{minX, minY, Math.max(minX, maxX), Math.max(minY, maxY)};
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
