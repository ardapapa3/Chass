// Android custom View, Java 8
// TYPE_APPLICATION_OVERLAY üstünde çizilir, touch almaz
package com.chessoverlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

public class OverlayView extends View {

    private final Paint arrowPaint;
    private final Paint statusPaint;
    private float fx, fy, tx, ty;
    private boolean hasMove = false;
    private String statusText = null;

    public OverlayView(Context ctx) {
        super(ctx);
        arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arrowPaint.setColor(Color.argb(200, 0, 255, 100));
        arrowPaint.setStrokeWidth(18f);
        arrowPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        arrowPaint.setStrokeCap(Paint.Cap.ROUND);

        statusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        statusPaint.setColor(Color.argb(220, 255, 80, 80));
        statusPaint.setTextSize(36f);
        statusPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void showStatus(String text) {
        statusText = text;
        hasMove = false;
        postInvalidate();
    }

    public void drawArrow(float fromX, float fromY, float toX, float toY) {
        fx = fromX; fy = fromY; tx = toX; ty = toY;
        hasMove = true;
        statusText = null;
        postInvalidate();
    }

    public void clearArrow() {
        hasMove = false;
        statusText = null;
        postInvalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (statusText != null) {
            float cx = getWidth() / 2f;
            float cy = getHeight() * 0.15f;

            Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bgPaint.setColor(Color.argb(180, 0, 0, 0));
            float pad = 20f;
            String[] lines = statusText.split("\n");
            float lineH = statusPaint.getTextSize() + 8f;
            float maxW = 0;
            for (String l : lines) maxW = Math.max(maxW, statusPaint.measureText(l));
            canvas.drawRoundRect(cx - maxW / 2 - pad, cy - statusPaint.getTextSize() - pad,
                    cx + maxW / 2 + pad, cy + (lines.length - 1) * lineH + pad, 16, 16, bgPaint);
            for (int i = 0; i < lines.length; i++) {
                canvas.drawText(lines[i], cx, cy + i * lineH, statusPaint);
            }
        }

        if (!hasMove) return;

        canvas.drawLine(fx, fy, tx, ty, arrowPaint);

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
