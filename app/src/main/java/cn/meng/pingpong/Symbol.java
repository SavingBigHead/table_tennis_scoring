package cn.meng.pingpong;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Small vector icons, drawn without font or network dependencies. */
final class Symbol extends Drawable {
    final String kind;
    final Paint p = new Paint(3);
    final int color;
    Symbol(String kind, int color) { this.kind = kind; this.color = color; }
    @Override public void draw(Canvas canvas) {
        canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        p.setColor(color); p.setStrokeWidth(1.8f); p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        Path path = new Path();
        switch (kind) {
            case "paddle":
                canvas.save(); canvas.rotate(35, 12, 12);
                p.setStyle(Paint.Style.FILL); canvas.drawOval(new RectF(5, 2, 19, 17), p);
                canvas.drawRoundRect(new RectF(10, 14, 14, 23), 1.5f, 1.5f, p);
                canvas.restore();
                p.setStyle(Paint.Style.FILL); canvas.drawCircle(20, 4, 2.3f, p); break;
            case "score":
                canvas.drawRoundRect(new RectF(3, 5, 21, 20), 3, 3, p);
                canvas.drawLine(12, 5, 12, 20, p); canvas.drawLine(8, 3, 8, 7, p); canvas.drawLine(16, 3, 16, 7, p);
                canvas.drawLine(7, 11, 7, 15, p); canvas.drawLine(16, 11, 16, 15, p); break;
            case "history":
                canvas.drawArc(new RectF(4, 4, 21, 21), 215, 300, false, p);
                path.moveTo(3, 4); path.lineTo(3, 9); path.lineTo(8, 9); canvas.drawPath(path, p);
                canvas.drawLine(12, 8, 12, 13, p); canvas.drawLine(12, 13, 16, 15, p); break;
            case "undo":
                path.moveTo(9, 5); path.lineTo(3, 11); path.lineTo(9, 17);
                path.moveTo(3, 11); path.lineTo(14, 11); path.cubicTo(21, 11, 22, 20, 15, 20); canvas.drawPath(path, p); break;
            case "swap":
                path.moveTo(3, 8); path.lineTo(21, 8); path.lineTo(17, 4);
                path.moveTo(21, 16); path.lineTo(3, 16); path.lineTo(7, 20); canvas.drawPath(path, p); break;
            case "plus": canvas.drawLine(12, 5, 12, 19, p); canvas.drawLine(5, 12, 19, 12, p); break;
            case "more":
                p.setStyle(Paint.Style.FILL); for (int y = 5; y <= 19; y += 7) canvas.drawCircle(12, y, 1.8f, p); break;
            case "moon":
                path.moveTo(17, 3); path.cubicTo(5, 0, 0, 17, 11, 21); path.cubicTo(18, 23, 23, 17, 22, 13);
                path.cubicTo(15, 18, 9, 9, 17, 3); canvas.drawPath(path, p); break;
            case "sun":
                canvas.drawCircle(12, 12, 4, p);
                for (int i = 0; i < 8; i++) { canvas.save(); canvas.rotate(i * 45, 12, 12); canvas.drawLine(12, 2, 12, 4, p); canvas.restore(); } break;
            case "back":
                path.moveTo(14, 5); path.lineTo(7, 12); path.lineTo(14, 19); canvas.drawPath(path, p); break;
            case "chevron":
                path.moveTo(9, 6); path.lineTo(15, 12); path.lineTo(9, 18); canvas.drawPath(path, p); break;
            case "check":
                path.moveTo(5, 12); path.lineTo(10, 17); path.lineTo(20, 7); canvas.drawPath(path, p); break;
            case "trophy":
                path.moveTo(7, 3); path.lineTo(17, 3); path.lineTo(17, 10); path.cubicTo(17, 17, 7, 17, 7, 10); path.close();
                path.moveTo(7, 6); path.lineTo(3, 6); path.cubicTo(3, 12, 5, 13, 8, 13);
                path.moveTo(17, 6); path.lineTo(21, 6); path.cubicTo(21, 12, 19, 13, 16, 13);
                path.moveTo(12, 15); path.lineTo(12, 21); path.moveTo(8, 21); path.lineTo(16, 21); canvas.drawPath(path, p); break;
            case "ball": canvas.drawCircle(12, 12, 8, p); canvas.drawArc(new RectF(5, 5, 19, 19), 220, 70, false, p); break;
        }
        canvas.restore();
    }
    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { p.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
