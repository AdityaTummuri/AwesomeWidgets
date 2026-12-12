import com.adityatummuri.awesomewidgets.kw.Gfx;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayDeque;
import java.util.Deque;

/** Java2D version of Gfx, for testing the engine on a computer. */
final class DesktopGfx implements Gfx {
    static final class F implements Gfx.Font { final java.awt.Font f; F(java.awt.Font f) { this.f = f; } }
    static final class I implements Gfx.Image {
        final BufferedImage b;
        I(BufferedImage b) { this.b = b; }
        public int width() { return b.getWidth(); }
        public int height() { return b.getHeight(); }
    }

    final int W, H;
    final Deque<BufferedImage> layers = new ArrayDeque<>();
    AffineTransform t = new AffineTransform();
    final Deque<AffineTransform> stack = new ArrayDeque<>();
    static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    java.awt.Font fallback = new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 12);

    DesktopGfx(int w, int h) {
        W = w; H = h;
        layers.push(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB));
    }

    BufferedImage result() { return layers.peekLast(); }

    Graphics2D g2() {
        Graphics2D g = layers.peek().createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setTransform(t);
        return g;
    }

    public void save() { stack.push(new AffineTransform(t)); }
    public void restore() { if (!stack.isEmpty()) t = stack.pop(); }
    public void translate(float x, float y) { t.translate(x, y); }
    public void rotate(float deg, float px, float py) { t.rotate(Math.toRadians(deg), px, py); }
    public void scale(float sx, float sy, float px, float py) { t.translate(px, py); t.scale(sx, sy); t.translate(-px, -py); }

    final Deque<float[]> layerModes = new ArrayDeque<>();

    public void beginLayer(int mode, float alpha) {
        layers.push(new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB));
        layerModes.push(new float[]{mode, alpha});
    }

    public void endLayer() {
        float[] lm = layerModes.pop();
        int mode = (int) lm[0];
        float alpha = lm[1];
        BufferedImage top = layers.pop();
        Graphics2D g = layers.peek().createGraphics();
        if (mode == SRC_IN) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_IN, alpha));
        else g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g.drawImage(top, 0, 0, null);
        g.dispose();
    }

    static Color col(int c) { return new Color(c, true); }

    void composite(Graphics2D g, Paint p) {
        if (p.mode == CLEAR) g.setComposite(AlphaComposite.Clear);
        else g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0, Math.min(1, p.alpha))));
    }

    static Shape shape(Path p) {
        Path2D.Float s = new Path2D.Float(Path2D.WIND_NON_ZERO);
        boolean started = false;
        for (float[] o : p.ops) {
            switch ((int) o[0]) {
                case Path.MOVE: s.moveTo(o[1], o[2]); started = true; break;
                case Path.LINE: if (!started) { s.moveTo(o[1], o[2]); started = true; } else s.lineTo(o[1], o[2]); break;
                case Path.CUBIC: s.curveTo(o[1], o[2], o[3], o[4], o[5], o[6]); break;
                case Path.QUAD: s.quadTo(o[1], o[2], o[3], o[4]); break;
                case Path.CLOSE: s.closePath(); break;
                case Path.ARC: {
                    // Java2D angles are counter-clockwise; ours are clockwise like Android
                    Arc2D.Float a = new Arc2D.Float(o[1], o[2], o[3] - o[1], o[4] - o[2], -o[5], -o[6], Arc2D.OPEN);
                    s.append(a, started);
                    started = true;
                    break;
                }
            }
        }
        return s;
    }

    public void draw(Path p, Paint paint) {
        Graphics2D g = g2();
        Shape s = shape(p);
        if (paint.image != null) {
            g.setClip(s);
            java.awt.Rectangle r = s.getBounds();
            BufferedImage b = filtered(((I) paint.image).b, paint);
            float sc = Math.max((float) r.width / b.getWidth(), (float) r.height / b.getHeight());
            int dw = Math.round(b.getWidth() * sc), dh = Math.round(b.getHeight() * sc);
            g.drawImage(b, r.x + (r.width - dw) / 2, r.y + (r.height - dh) / 2, dw, dh, null);
            g.dispose();
            return;
        }
        composite(g, paint);
        if (paint.gradient == GRAD_LINEAR) {
            float x1 = paint.gx1, y1 = paint.gy1;
            if (x1 == paint.gx0 && y1 == paint.gy0) x1 += 1;
            g.setPaint(new java.awt.GradientPaint(paint.gx0, paint.gy0, col(paint.color), x1, y1, col(paint.color2)));
        } else if (paint.gradient == GRAD_RADIAL) {
            g.setPaint(new RadialGradientPaint(new Point2D.Float(paint.gx0, paint.gy0), Math.max(1, paint.gx1),
                    new float[]{0, 1}, new Color[]{col(paint.color), col(paint.color2)}, MultipleGradientPaint.CycleMethod.NO_CYCLE));
        } else {
            g.setColor(col(paint.color));
        }
        if (paint.stroke > 0) {
            g.setStroke(new BasicStroke(paint.stroke, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.draw(s);
        } else {
            g.fill(s);
        }
        g.dispose();
    }

    java.awt.Font jf(Gfx.Font f, float size) {
        java.awt.Font base = f == null ? fallback : ((F) f).f;
        return base.deriveFont(size);
    }

    public void text(String s, float x, float y, Gfx.Font f, float size, Paint paint) {
        if (s.isEmpty()) return;
        Graphics2D g = g2();
        composite(g, paint);
        g.setColor(col(paint.color));
        g.setFont(jf(f, size));
        g.drawString(s, x, y);
        g.dispose();
    }

    public float textWidth(String s, Gfx.Font f, float size) {
        if (s.isEmpty()) return 0;
        return (float) jf(f, size).getStringBounds(s, FRC).getWidth();
    }

    public float[] metrics(Gfx.Font f, float size) {
        LineMetrics m = jf(f, size).getLineMetrics("Hg", FRC);
        return new float[]{m.getAscent(), m.getDescent()};
    }

    BufferedImage filtered(BufferedImage b, Paint p) {
        if (!p.bw && p.tint == 0) return b;
        BufferedImage o = new BufferedImage(b.getWidth(), b.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < b.getHeight(); y++) for (int x = 0; x < b.getWidth(); x++) {
            int c = b.getRGB(x, y), a = c >>> 24;
            int l = (int) (0.299 * ((c >> 16) & 255) + 0.587 * ((c >> 8) & 255) + 0.114 * (c & 255));
            if (p.tint != 0) o.setRGB(x, y, (a * (p.tint >>> 24) / 255) << 24 | (p.tint & 0xFFFFFF));
            else o.setRGB(x, y, a << 24 | l << 16 | l << 8 | l);
        }
        return o;
    }

    public void image(Gfx.Image img, float x, float y, float w, float h, Paint paint) {
        Graphics2D g = g2();
        composite(g, paint);
        BufferedImage b = filtered(((I) img).b, paint);
        g.drawImage(b, new AffineTransform(w / b.getWidth(), 0, 0, h / b.getHeight(), x, y), null);
        g.dispose();
    }

    public Gfx.Font font(byte[] data) {
        try { return new F(java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new ByteArrayInputStream(data))); }
        catch (Exception e) { return null; }
    }

    public Gfx.Image decode(byte[] data) {
        try {
            BufferedImage b = javax.imageio.ImageIO.read(new ByteArrayInputStream(data));
            return b == null ? null : new I(b);
        } catch (Exception e) { return null; }
    }
}
