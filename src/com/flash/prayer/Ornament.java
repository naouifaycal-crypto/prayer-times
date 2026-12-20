package com.flash.prayer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * زخرفة إسلامية مرسومة بالبرمجة (بلا صور)، تُستعمل كفاصل أو كنجمة خماسية/ثمانية.
 *
 * النوع LINE: خط رفيع ينتهي عند الجانبين بنقطتين، وفي وسطه «خاتم» إسلامي
 *             (مربّعان متقاطعان بزاوية 45° + معيّن ممتلئ في القلب).
 * النوع STAR: خاتم صغير مستقلّ يُوضع بجانب العناوين.
 */
public class Ornament extends View {

    public static final int LINE = 0;
    public static final int STAR = 1;

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hair = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float d;

    private int type = LINE;

    public Ornament(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        fill.setStyle(Paint.Style.FILL);
        hair.setStyle(Paint.Style.STROKE);
    }

    public Ornament type(int t) {
        type = t;
        return this;
    }

    public Ornament color(int c) {
        stroke.setColor(c);
        fill.setColor(c);
        hair.setColor(c);
        return this;
    }

    /** هامش يمنع قصّ الزخرفة عند حدود العرض. */
    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getMode(widthSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(widthSpec) : Math.round(200 * d);
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightSpec)
                : Math.round((type == STAR ? 15 : 20) * d);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float cy = h / 2f;
        float cx = w / 2f;
        float unit = d;

        if (type == STAR) {
            float r = Math.min(w, h) * 0.38f;
            stroke.setStrokeWidth(Math.max(1f, 1.1f * unit));
            khatim(canvas, cx, cy, r, false);
            return;
        }

        float r = Math.min(h * 0.30f, 7.5f * unit);
        float gap = r * 2.4f;

        // الخطّان الجانبيان يتلاشيان تدريجيًا نحو الحافة.
        hair.setStrokeWidth(Math.max(1f, 0.9f * unit));
        hair.setAlpha(110);
        canvas.drawLine(unit, cy, Math.max(unit, cx - gap), cy, hair);
        canvas.drawLine(Math.min(w - unit, cx + gap), cy, w - unit, cy, hair);
        hair.setAlpha(255);

        // نقطتان صغيرتان على طرفي الخاتم.
        fill.setAlpha(150);
        canvas.drawCircle(cx - gap - 1.1f * r, cy, 1.1f * unit, fill);
        canvas.drawCircle(cx + gap + 1.1f * r, cy, 1.1f * unit, fill);
        fill.setAlpha(255);

        stroke.setStrokeWidth(Math.max(1f, 1.15f * unit));
        khatim(canvas, cx, cy, r, true);
    }

    /** خاتم إسلامي: مربّعان متقاطعان + معيّن ممتلئ في القلب. */
    private void khatim(Canvas canvas, float cx, float cy, float r, boolean withCore) {
        square(cx, cy, r, 0f);
        canvas.drawPath(path, stroke);
        square(cx, cy, r, 45f);
        canvas.drawPath(path, stroke);

        if (!withCore) return;
        float k = r * 0.30f;
        path.reset();
        path.moveTo(cx, cy - k);
        path.lineTo(cx + k, cy);
        path.lineTo(cx, cy + k);
        path.lineTo(cx - k, cy);
        path.close();
        canvas.drawPath(path, fill);
    }

    private void square(float cx, float cy, float r, float deg) {
        path.reset();
        double a = Math.toRadians(deg + 45);
        for (int i = 0; i < 4; i++) {
            double t = a + i * Math.PI / 2;
            float x = cx + (float) (Math.cos(t) * r);
            float y = cy + (float) (Math.sin(t) * r);
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
    }
}
