package com.ottimizza.telefono;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Anello col punteggio di salute del telefono (0-100). */
public class ScoreView extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sub = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float shown = 0;   // valore animato
    private int score = -1;    // -1 = mai controllato
    private String label = "Tocca \"Controlla\"";

    public ScoreView(Context c) {
        super(c);
        float d = c.getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(14 * d);
        track.setColor(Ui.CARD2);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(14 * d);
        arc.setStrokeCap(Paint.Cap.ROUND);
        num.setColor(Ui.TEXT);
        num.setTextAlign(Paint.Align.CENTER);
        num.setTypeface(Typeface.DEFAULT_BOLD);
        sub.setColor(Ui.SUB);
        sub.setTextAlign(Paint.Align.CENTER);
    }

    static int colorFor(int s) {
        return s >= 80 ? Ui.GOOD : s >= 55 ? Ui.WARN : Ui.BAD;
    }

    static String nameFor(int s) {
        return s >= 90 ? "Ottimo" : s >= 80 ? "Buono" : s >= 55 ? "Da migliorare" : "Da sistemare";
    }

    void setScore(int s, boolean animate) {
        score = s;
        label = s < 0 ? "Tocca \"Controlla\"" : nameFor(s);
        if (s < 0) {
            shown = 0;
            invalidate();
            return;
        }
        if (!animate) {
            shown = s;
            invalidate();
            return;
        }
        ValueAnimator va = ValueAnimator.ofFloat(0, s);
        va.setDuration(900);
        va.addUpdateListener(a -> {
            shown = (float) a.getAnimatedValue();
            invalidate();
        });
        va.start();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int size = (int) (190 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(resolveSize(size, w), size);
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float r = Math.min(getWidth(), getHeight()) / 2f - 12 * d;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        box.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(box, 135, 270, false, track);
        if (score >= 0) {
            arc.setColor(colorFor((int) shown));
            c.drawArc(box, 135, 270 * shown / 100f, false, arc);
        }
        num.setTextSize(52 * d);
        c.drawText(score < 0 ? "–" : String.valueOf(Math.round(shown)), cx, cy + 14 * d, num);
        sub.setTextSize(14 * d);
        c.drawText(label, cx, cy + 42 * d, sub);
    }
}
