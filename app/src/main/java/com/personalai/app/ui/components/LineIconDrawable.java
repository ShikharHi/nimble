package com.personalai.app.ui.components;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** Lightweight, resolution-independent line icons used consistently throughout the app. */
public final class LineIconDrawable extends Drawable {
    private final String name;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color;

    public LineIconDrawable(String name, int color) {
        this.name = name == null ? "" : name;
        this.color = color;
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas canvas) {
        android.graphics.Rect bounds = getBounds();
        if (bounds.width() <= 0 || bounds.height() <= 0) return;
        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f);
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        Path path = new Path();

        switch (name) {
            case "menu":
                canvas.drawLine(4, 6, 20, 6, paint);
                canvas.drawLine(4, 12, 20, 12, paint);
                canvas.drawLine(4, 18, 20, 18, paint);
                break;
            case "add":
                canvas.drawLine(12, 5, 12, 19, paint);
                canvas.drawLine(5, 12, 19, 12, paint);
                break;
            case "more":
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(5, 12, 1.7f, paint);
                canvas.drawCircle(12, 12, 1.7f, paint);
                canvas.drawCircle(19, 12, 1.7f, paint);
                break;
            case "back":
                path.moveTo(14.5f, 5); path.lineTo(7.5f, 12); path.lineTo(14.5f, 19);
                canvas.drawPath(path, paint);
                canvas.drawLine(8, 12, 20, 12, paint);
                break;
            case "chevron":
                path.moveTo(9, 5); path.lineTo(16, 12); path.lineTo(9, 19);
                canvas.drawPath(path, paint);
                break;
            case "send":
                path.moveTo(12, 19); path.lineTo(12, 5);
                path.moveTo(6, 11); path.lineTo(12, 5); path.lineTo(18, 11);
                canvas.drawPath(path, paint);
                break;
            case "stop":
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(6.5f, 6.5f, 17.5f, 17.5f, 2.2f, 2.2f, paint);
                break;
            case "search":
                canvas.drawCircle(10.5f, 10.5f, 6, paint);
                canvas.drawLine(15, 15, 20, 20, paint);
                break;
            case "edit":
                path.moveTo(5, 18.5f); path.lineTo(6.2f, 14);
                path.lineTo(15.8f, 4.5f); path.lineTo(19.5f, 8.2f);
                path.lineTo(10, 17.6f); path.close();
                canvas.drawPath(path, paint);
                canvas.drawLine(5, 18.5f, 10, 17.6f, paint);
                break;
            case "chat":
                path.moveTo(5, 5); path.lineTo(19, 5);
                path.quadTo(21, 5, 21, 7); path.lineTo(21, 16);
                path.quadTo(21, 18, 19, 18); path.lineTo(10, 18);
                path.lineTo(5, 21); path.lineTo(6, 17);
                path.quadTo(3, 16, 3, 14); path.lineTo(3, 7);
                path.quadTo(3, 5, 5, 5); path.close();
                canvas.drawPath(path, paint);
                break;
            case "memory":
                canvas.drawRoundRect(4, 5, 20, 19, 2.5f, 2.5f, paint);
                canvas.drawLine(8, 9, 16, 9, paint);
                canvas.drawLine(8, 13, 16, 13, paint);
                canvas.drawLine(8, 17, 13, 17, paint);
                break;
            case "sparkles":
                path.moveTo(12, 3.5f); path.lineTo(14, 9.5f); path.lineTo(20, 12);
                path.lineTo(14, 14); path.lineTo(12, 20); path.lineTo(10, 14);
                path.lineTo(4, 12); path.lineTo(10, 9.5f); path.close();
                canvas.drawPath(path, paint);
                canvas.drawLine(19, 3.5f, 19, 7, paint);
                canvas.drawLine(17.3f, 5.2f, 20.7f, 5.2f, paint);
                break;
            case "settings":
                canvas.drawCircle(12, 12, 3.2f, paint);
                canvas.drawCircle(12, 12, 8, paint);
                for (int angle = 0; angle < 360; angle += 45) {
                    double radians = Math.toRadians(angle);
                    float x1 = (float) (12 + Math.cos(radians) * 8);
                    float y1 = (float) (12 + Math.sin(radians) * 8);
                    float x2 = (float) (12 + Math.cos(radians) * 10);
                    float y2 = (float) (12 + Math.sin(radians) * 10);
                    canvas.drawLine(x1, y1, x2, y2, paint);
                }
                break;
            case "providers":
                canvas.drawRoundRect(4, 4.5f, 20, 10.5f, 2, 2, paint);
                canvas.drawRoundRect(4, 13.5f, 20, 19.5f, 2, 2, paint);
                canvas.drawLine(8, 7.5f, 8.5f, 7.5f, paint);
                canvas.drawLine(8, 16.5f, 8.5f, 16.5f, paint);
                break;
            case "close":
                canvas.drawLine(6, 6, 18, 18, paint);
                canvas.drawLine(18, 6, 6, 18, paint);
                break;
            case "pending":
                canvas.drawCircle(12, 12, 7, paint);
                canvas.drawLine(12, 7, 12, 12, paint);
                canvas.drawLine(12, 12, 16, 14, paint);
                break;
            default:
                canvas.drawCircle(12, 12, 7, paint);
                break;
        }
        canvas.restore();
    }

    @Override public int getIntrinsicWidth() { return 24; }
    @Override public int getIntrinsicHeight() { return 24; }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
