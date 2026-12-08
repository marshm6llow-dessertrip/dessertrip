package com.example.dessertrip.ui.archive.plate;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.example.dessertrip.R;

/**
 * 점선 한 줄 (플레이트 화면의 탑승권 절취선, 앨범 제본선). (담당: 배시온)
 * 뷰가 가로로 길면 가로 점선, 세로로 길면 세로 점선을 가운데에 그린다.
 */
public class DashedLineView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DashedLineView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float density = getResources().getDisplayMetrics().density;
        int color = 0xFF756658;
        float length = 4 * density, gap = 3 * density, thickness = density;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.DashedLineView);
            color = a.getColor(R.styleable.DashedLineView_dashColor, color);
            length = a.getDimension(R.styleable.DashedLineView_dashLength, length);
            gap = a.getDimension(R.styleable.DashedLineView_dashGap, gap);
            thickness = a.getDimension(R.styleable.DashedLineView_dashThickness, thickness);
            a.recycle();
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(thickness);
        paint.setPathEffect(new DashPathEffect(new float[]{length, gap}, 0));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        if (w >= h) canvas.drawLine(0, h / 2f, w, h / 2f, paint);
        else canvas.drawLine(w / 2f, 0, w / 2f, h, paint);
    }
}
