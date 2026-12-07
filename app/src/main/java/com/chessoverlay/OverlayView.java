// Android custom View, Java 8
// TYPE_APPLICATION_OVERLAY üstünde çizilir, touch almaz
// drawArrow() → ok çiz, clearArrow() → temizle
package com.chessoverlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

public class OverlayView extends View {

    private final Paint arrowPaint;
    private float fx, fy, tx, ty;
    private boolean hasMove = false;

    public OverlayView(Context ctx) {
        super(ctx);
        arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arrowPaint.setColor(Color.argb(200, 0, 255, 100));
        arrowPaint.setStrokeWidth(18f);
        arrowPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        arrowPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void drawArrow(float fromX, float fromY, float toX, float toY) {
        fx = fromX; fy = fromY; tx = toX; ty = toY;
        hasMove = true;
        postInvalidate();
    }

    public void clearArrow() {
        hasMove = false;
        postInvalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!hasMove) return;

        // Gövde çizgisi
        canvas.drawLine(fx, fy, tx, ty, arrowPaint);

        // Ok başı üçgeni
        double angle = Math.atan2(ty - fy, tx - fx);
        float headLen = 52f;
        float headAngle = (float) Math.toRadians(30);

        float ax1 = tx - headLen * (float) Math.cos(angle - headAngle);
        float ay1 = ty - headLen * (float) Math.sin(angle - headAngle);
        float ax2 = tx - headLen * (float) Math.cos(angle + headAngle);
        float ay2 = ty - headLen * (float) Math.sin(angle + headAngle);

        Path head = new Path();
        head.moveTo(tx, ty);
        head.lineTo(ax1, ay1);
        head.lineTo(ax2, ay2);
        head.close();

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setColor(Color.argb(220, 0, 255, 100));
        fillPaint.setStyle(Paint.Style.FILL);
        canvas.drawPath(head, fillPaint);
    }
}
