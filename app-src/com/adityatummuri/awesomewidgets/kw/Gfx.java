package com.adityatummuri.awesomewidgets.kw;

import java.util.ArrayList;
import java.util.List;

/** What the engine needs from a canvas. Android and the desktop test harness each implement it. */
public interface Gfx {

    interface Font {}

    interface Image {
        int width();
        int height();
    }

    int OVER = 0, CLEAR = 1, MULTIPLY = 2, LIGHTEN = 3, SRC_IN = 4, DARKEN = 5, SCREEN = 6;

    /** Gradient kinds for Paint.gradient. */
    int GRAD_NONE = 0, GRAD_LINEAR = 1, GRAD_RADIAL = 2, GRAD_SWEEP = 3;

    final class Paint {
        public int color = 0xFFFFFFFF;
        public float stroke;          // 0 = fill
        public int mode = OVER;
        public int gradient = GRAD_NONE;
        public int color2;
        public float gx0, gy0, gx1, gy1;   // linear: from/to; radial/sweep: centre (gx0,gy0), radius gx1
        public int shadowColor;
        public float shadowRadius, shadowDx, shadowDy;
        public Image image;           // fills the shape with this picture (cover-cropped)
        public int tint;              // colorize filter colour (0 = none)
        public boolean bw;            // greyscale filter
        public float alpha = 1f;
    }

    /** Device-independent path. */
    final class Path {
        public static final int MOVE = 0, LINE = 1, CUBIC = 2, QUAD = 3, CLOSE = 4, ARC = 5;
        public final List<float[]> ops = new ArrayList<>();

        public Path move(float x, float y) { ops.add(new float[]{MOVE, x, y}); return this; }
        public Path line(float x, float y) { ops.add(new float[]{LINE, x, y}); return this; }
        public Path cubic(float a, float b, float c, float d, float e, float f) { ops.add(new float[]{CUBIC, a, b, c, d, e, f}); return this; }
        public Path quad(float a, float b, float c, float d) { ops.add(new float[]{QUAD, a, b, c, d}); return this; }
        public Path close() { ops.add(new float[]{CLOSE}); return this; }
        /** Arc of the oval in (l,t,r,b) from start for sweep degrees; joins with a line (or starts the path when first). */
        public Path arc(float l, float t, float r, float b, float start, float sweep) {
            ops.add(new float[]{ARC, l, t, r, b, start, sweep});
            return this;
        }

        public Path roundRect(float x, float y, float w, float h, float r) {
            r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
            if (r == 0) return move(x, y).line(x + w, y).line(x + w, y + h).line(x, y + h).close();
            move(x + r, y);
            line(x + w - r, y);
            arc(x + w - 2 * r, y, x + w, y + 2 * r, -90, 90);
            line(x + w, y + h - r);
            arc(x + w - 2 * r, y + h - 2 * r, x + w, y + h, 0, 90);
            line(x + r, y + h);
            arc(x, y + h - 2 * r, x + 2 * r, y + h, 90, 90);
            line(x, y + r);
            arc(x, y, x + 2 * r, y + 2 * r, 180, 90);
            return close();
        }

        public Path oval(float x, float y, float w, float h) {
            return arc(x, y, x + w, y + h, 0, 180).arc(x, y, x + w, y + h, 180, 180).close();
        }
    }

    void save();
    void restore();
    void translate(float x, float y);
    void rotate(float deg, float px, float py);
    void scale(float sx, float sy, float px, float py);

    /** Starts drawing into a new transparent layer; on endLayer it is composited with mode (OVER or SRC_IN) and alpha (0..1). */
    void beginLayer(int mode, float alpha);
    void endLayer();

    void draw(Path p, Paint paint);
    /** Draws one line of text with its baseline at y, starting at x. */
    void text(String s, float x, float y, Font f, float size, Paint paint);
    float textWidth(String s, Font f, float size);
    /** {ascent, descent}, both positive. */
    float[] metrics(Font f, float size);
    void image(Image img, float x, float y, float w, float h, Paint paint);

    Font font(byte[] data);
    Image decode(byte[] data);
}
