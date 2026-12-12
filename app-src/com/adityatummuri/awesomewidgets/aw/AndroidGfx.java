package com.adityatummuri.awesomewidgets.aw;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;

import com.adityatummuri.awesomewidgets.kw.Gfx;

import java.io.File;
import java.io.FileOutputStream;

/** Gfx on an Android Canvas. */
final class AndroidGfx implements Gfx {
    static final class AFont implements Gfx.Font {
        final Typeface tf;
        AFont(Typeface tf) { this.tf = tf; }
    }

    static final class AImage implements Gfx.Image {
        final Bitmap b;
        AImage(Bitmap b) { this.b = b; }
        public int width() { return b.getWidth(); }
        public int height() { return b.getHeight(); }
    }

    final Canvas c;
    final File cacheDir;
    final android.graphics.Paint tp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.SUBPIXEL_TEXT_FLAG);
    static int fontSeq;

    AndroidGfx(Canvas c, File cacheDir) {
        this.c = c;
        this.cacheDir = cacheDir;
    }

    public void save() { c.save(); }
    public void restore() { c.restore(); }
    public void translate(float x, float y) { c.translate(x, y); }
    public void rotate(float deg, float px, float py) { c.rotate(deg, px, py); }
    public void scale(float sx, float sy, float px, float py) { c.scale(sx, sy, px, py); }

    private final java.util.ArrayDeque<int[]> layers = new java.util.ArrayDeque<>();

    public void endLayer() {
        c.restoreToCount(layers.pop()[0]);
    }

    /** Android composites a layer with the paint given when it is opened. */
    public void beginLayer(int mode, float alpha) {
        android.graphics.Paint lp = new android.graphics.Paint();
        lp.setAlpha(Math.round(Math.max(0, Math.min(1, alpha)) * 255));
        if (mode == SRC_IN) lp.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        int id = c.saveLayer(null, lp);
        layers.push(new int[]{id});
    }

    static android.graphics.Path path(Path p) {
        android.graphics.Path a = new android.graphics.Path();
        boolean started = false;
        for (float[] o : p.ops) {
            switch ((int) o[0]) {
                case Path.MOVE: a.moveTo(o[1], o[2]); started = true; break;
                case Path.LINE: if (!started) { a.moveTo(o[1], o[2]); started = true; } else a.lineTo(o[1], o[2]); break;
                case Path.CUBIC: a.cubicTo(o[1], o[2], o[3], o[4], o[5], o[6]); break;
                case Path.QUAD: a.quadTo(o[1], o[2], o[3], o[4]); break;
                case Path.CLOSE: a.close(); break;
                case Path.ARC: a.arcTo(new RectF(o[1], o[2], o[3], o[4]), o[5], o[6], !started); started = true; break;
            }
        }
        return a;
    }

    android.graphics.Paint paint(Paint p) {
        android.graphics.Paint a = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
        a.setColor(p.color);
        if (p.alpha < 1) a.setAlpha(Math.round(a.getAlpha() * Math.max(0, p.alpha)));
        if (p.stroke > 0) {
            a.setStyle(android.graphics.Paint.Style.STROKE);
            a.setStrokeWidth(p.stroke);
            a.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        }
        switch (p.mode) {
            case CLEAR: a.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR)); break;
            case MULTIPLY: a.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)); break;
            case LIGHTEN: a.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)); break;
            case DARKEN: a.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DARKEN)); break;
            case SCREEN: a.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN)); break;
        }
        switch (p.gradient) {
            case GRAD_LINEAR: {
                float x1 = p.gx1, y1 = p.gy1;
                if (x1 == p.gx0 && y1 == p.gy0) x1 += 1;
                a.setShader(new LinearGradient(p.gx0, p.gy0, x1, y1, p.color, p.color2, Shader.TileMode.CLAMP));
                break;
            }
            case GRAD_RADIAL:
                a.setShader(new RadialGradient(p.gx0, p.gy0, Math.max(1, p.gx1), p.color, p.color2, Shader.TileMode.CLAMP));
                break;
            case GRAD_SWEEP: {
                SweepGradient s = new SweepGradient(p.gx0, p.gy0, new int[]{p.color, p.color2, p.color}, null);
                Matrix m = new Matrix();
                m.setRotate(-90, p.gx0, p.gy0);
                s.setLocalMatrix(m);
                a.setShader(s);
                break;
            }
        }
        if (p.shadowColor != 0 && p.shadowRadius > 0) a.setShadowLayer(p.shadowRadius, p.shadowDx, p.shadowDy, p.shadowColor);
        if (p.bw) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0);
            a.setColorFilter(new ColorMatrixColorFilter(cm));
        } else if (p.tint != 0) {
            a.setColorFilter(new PorterDuffColorFilter(p.tint, PorterDuff.Mode.SRC_IN));
        }
        return a;
    }

    public void draw(Path p, Paint paint) {
        android.graphics.Path ap = path(p);
        android.graphics.Paint a = paint(paint);
        if (paint.image != null) {
            Bitmap b = ((AImage) paint.image).b;
            RectF r = new RectF();
            ap.computeBounds(r, true);
            BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float sc = Math.max(r.width() / b.getWidth(), r.height() / b.getHeight());
            Matrix m = new Matrix();
            m.setScale(sc, sc);
            m.postTranslate(r.left + (r.width() - b.getWidth() * sc) / 2, r.top + (r.height() - b.getHeight() * sc) / 2);
            sh.setLocalMatrix(m);
            a.setShader(sh);
            a.setStyle(android.graphics.Paint.Style.FILL);
            a.setColor(0xFF000000);
        }
        c.drawPath(ap, a);
    }

    android.graphics.Paint text(Gfx.Font f, float size) {
        tp.setTypeface(f == null ? Typeface.DEFAULT : ((AFont) f).tf);
        tp.setTextSize(size);
        return tp;
    }

    public void text(String s, float x, float y, Gfx.Font f, float size, Paint paint) {
        if (s.isEmpty()) return;
        android.graphics.Paint a = paint(paint);
        a.setTypeface(f == null ? Typeface.DEFAULT : ((AFont) f).tf);
        a.setTextSize(size);
        a.setSubpixelText(true);
        c.drawText(s, x, y, a);
    }

    public float textWidth(String s, Gfx.Font f, float size) {
        return s.isEmpty() ? 0 : text(f, size).measureText(s);
    }

    public float[] metrics(Gfx.Font f, float size) {
        android.graphics.Paint.FontMetrics m = text(f, size).getFontMetrics();
        return new float[]{-m.ascent, m.descent};
    }

    public void image(Gfx.Image img, float x, float y, float w, float h, Paint paint) {
        Bitmap b = ((AImage) img).b;
        android.graphics.Paint a = paint(paint);
        c.drawBitmap(b, null, new RectF(x, y, x + w, y + h), a);
    }

    public Gfx.Font font(byte[] data) {
        // Typeface needs a file before API 26's Typeface.Builder(FileDescriptor); a cache file works on all versions.
        try {
            File f = new File(cacheDir, "kwfont-" + Integer.toHexString(java.util.Arrays.hashCode(data)) + ".ttf");
            if (!f.exists() || f.length() != data.length) {
                try (FileOutputStream o = new FileOutputStream(f)) { o.write(data); }
            }
            return new AFont(Typeface.createFromFile(f));
        } catch (Exception e) {
            return null;
        }
    }

    public Gfx.Image decode(byte[] data) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        int s = 1;
        while (o.outWidth / (s * 2) >= 512 && o.outHeight / (s * 2) >= 512) s *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = s;
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        return b == null ? null : new AImage(b);
    }
}
