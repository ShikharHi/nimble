package com.personalai.app.ui.components;

public final class LineIconDrawable extends android.graphics.drawable.Drawable {
        private final String name;
        private final int color;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

    public LineIconDrawable(String name, int color) {
            this.name = name;
            this.color = color;
        }

        @Override public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect bounds = getBounds();
            if (bounds.width() <= 0 || bounds.height() <= 0) return;
            canvas.save();
            canvas.translate(bounds.left, bounds.top);
            canvas.scale(bounds.width() / 24f, bounds.height() / 24f);
            paint.setColor(color);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(1.8f);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            android.graphics.Path path = new android.graphics.Path();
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
                    paint.setStyle(android.graphics.Paint.Style.FILL);
                    canvas.drawCircle(5, 12, 1.7f, paint);
                    canvas.drawCircle(12, 12, 1.7f, paint);
                    canvas.drawCircle(19, 12, 1.7f, paint);
                    break;
                case "back":
                    path.moveTo(14.5f, 5); path.lineTo(7.5f, 12); path.lineTo(14.5f, 19);
                    canvas.drawPath(path, paint);
                    canvas.drawLine(8, 12, 20, 12, paint);
                    break;
                case "send":
                    path.moveTo(12, 19); path.lineTo(12, 5);
                    path.moveTo(6, 11); path.lineTo(12, 5); path.lineTo(18, 11);
                    canvas.drawPath(path, paint);
                    break;
                case "stop":
                    paint.setStyle(android.graphics.Paint.Style.FILL);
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
                case "memory":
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

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

