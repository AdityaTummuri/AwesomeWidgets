import com.adityatummuri.awesomewidgets.kw.Engine;
import com.adityatummuri.awesomewidgets.kw.Expr;
import com.adityatummuri.awesomewidgets.kw.Gfx;
import com.adityatummuri.awesomewidgets.kw.Preset;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.util.Calendar;
import java.util.List;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Renders every preset with the app's engine next to KWGT's own thumbnail.
 * usage: Main <widgets dir> <out dir> [dark] [name-filter]
 */
public final class Main {
    static final float UNITS_PER_PX = 1 / 1.5f;   // KWGT editor px → KWGT units (from the analog presets)

    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]), out = new File(a[1]);
        boolean dark = a.length > 2 && a[2].equals("dark");
        String filter = a.length > 3 ? a[3] : "";
        // "preview": save only the widget, at 3 px per unit, with a transparent background
        boolean preview = a.length > 4 && a[4].equals("preview");
        out.mkdirs();
        Preset.defaultIcons = new Preset("icons", new FileInputStream(new File(dir, "Mini_Media_Player.kwgt")));
        Preset robotoSrc = new Preset("roboto", new FileInputStream(new File(dir, "Universal_Media_Player.kwgt")));
        File[] files = dir.listFiles((d, n) -> n.endsWith(".kwgt") && n.contains(filter));
        java.util.Arrays.sort(files);
        int fails = 0;
        for (File f : files) {
            String name = f.getName().replace(".kwgt", "");
            try {
                Preset p = new Preset(name, new FileInputStream(f));
                // thumbnails are converted to PNG beforehand (some are WebP inside a .jpg name)
                float uw = p.widthHint() * UNITS_PER_PX, uh = p.heightHint() * UNITS_PER_PX;
                BufferedImage thumb = preview ? null : ImageIO.read(new File(out.getParentFile(), "thumbs/" + name + ".png"));
                float k = preview ? 3f : thumb.getWidth() / uw;
                int W = preview ? Math.round(uw * k) : thumb.getWidth(), H = Math.round(uh * k);
                DesktopGfx g = new DesktopGfx(W, H);
                Gfx.Font roboto = robotoSrc.font(g, "fonts/Roboto.ttf");
                FakeData data = new FakeData(dark, uw, uh, g);
                Expr x = new Expr(data);
                Engine e = new Engine(p, x, g);
                e.defaultFont = roboto;
                long t0 = System.nanoTime();
                e.loadGlobals();
                g.scale(k, k, 0, 0);
                e.render(uw, uh);
                long ms = (System.nanoTime() - t0) / 1_000_000;
                BufferedImage mine = g.result();
                if (preview) {
                    ImageIO.write(mine, "png", new File(out, name + (dark ? "Dark" : "") + ".kwgt.png"));
                    System.out.printf("%-45s %4d ms%n", name, ms);
                    continue;
                }
                BufferedImage both = new BufferedImage(W * 2 + 12, Math.max(H, thumb.getHeight()), BufferedImage.TYPE_INT_RGB);
                Graphics2D bg = both.createGraphics();
                bg.setColor(new Color(0x7A8290));
                bg.fillRect(0, 0, both.getWidth(), both.getHeight());
                bg.drawImage(mine, 0, 0, null);
                bg.drawImage(thumb, W + 12, 0, null);
                bg.dispose();
                ImageIO.write(both, "png", new File(out, name + (dark ? "-dark" : "") + ".png"));
                System.out.printf("%-45s %4d ms  hits=%d%n", name, ms, e.hits.size());
            } catch (Throwable t) {
                fails++;
                System.out.printf("%-45s FAILED %s%n", name, t);
                t.printStackTrace(System.out);
            }
        }
        System.out.println(fails == 0 ? "all rendered" : fails + " failed");
    }

    static final class FakeData implements Expr.Data {
        final boolean dark;
        final float rw, rh;
        final Calendar now = Calendar.getInstance();
        final Gfx.Image cover, appIcon;

        FakeData(boolean dark, float rw, float rh, DesktopGfx g) throws Exception {
            this.dark = dark; this.rw = rw; this.rh = rh;
            now.set(2026, Calendar.DECEMBER, 12, 10, 9, 30);
            BufferedImage c = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
            Graphics2D cg = c.createGraphics();
            cg.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            cg.setPaint(new java.awt.LinearGradientPaint(0, 0, 0, 512, new float[]{0f, .55f, 1f},
                    new Color[]{new Color(0x2B1E5C), new Color(0xD9487A), new Color(0xFFB36B)}));
            cg.fillRect(0, 0, 512, 512);
            cg.setPaint(new java.awt.RadialGradientPaint(256, 300, 150, new float[]{0f, .45f, 1f},
                    new Color[]{new Color(255, 236, 170, 255), new Color(255, 190, 120, 200), new Color(255, 160, 120, 0)}));
            cg.fillOval(106, 150, 300, 300);
            cg.setColor(new Color(255, 240, 200));
            cg.fillOval(196, 240, 120, 120);
            int[][] hills = {{0x7A2F6B, 340}, {0x4E2260, 380}, {0x2A1748, 430}};
            for (int[] h : hills) {
                java.awt.geom.Path2D.Float hp = new java.awt.geom.Path2D.Float();
                hp.moveTo(0, h[1]);
                for (int x = 0; x <= 512; x += 32) hp.lineTo(x, h[1] + 26 * Math.sin(x / 70.0 + h[1]));
                hp.lineTo(512, 512); hp.lineTo(0, 512); hp.closePath();
                cg.setColor(new Color(h[0])); cg.fill(hp);
            }
            cg.dispose();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            ImageIO.write(c, "png", bo);
            cover = g.decode(bo.toByteArray());
            // a plain music-note app icon (white on transparent; presets tint it)
            BufferedImage ic = new BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB);
            Graphics2D ig = ic.createGraphics();
            ig.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            ig.setColor(Color.WHITE);
            ig.fillOval(18, 58, 28, 24); ig.fillOval(54, 50, 28, 24);
            ig.fillRect(40, 18, 7, 52); ig.fillRect(76, 12, 7, 50);
            ig.fillPolygon(new int[]{40, 83, 83, 40}, new int[]{18, 10, 24, 32}, 4);
            ig.dispose();
            bo.reset();
            ImageIO.write(ic, "png", bo);
            appIcon = g.decode(bo.toByteArray());
        }

        public Calendar now() { return now; }

        public Object get(String fn, String k, List<Object> args) {
            switch (fn) {
                case "si":
                    switch (k) {
                        case "darkmode": case "darkwp": return dark ? 1.0 : 0.0;
                        case "rwidth": return (double) rw;
                        case "rheight": return (double) rh;
                        case "model": return "Pixel 9";
                        case "man": return "Google";
                        case "aver": return 15.0;
                        case "boot": return new Expr.When(now.getTimeInMillis() - (3L * 86400 + 4 * 3600 + 12 * 60) * 1000);
                        case "sysca": case "sysca1": return "#FFD0BCFF";
                        case "sysca2": return "#FFCCC2DC";
                        case "sysca3": return "#FFEFB8C8";
                        case "syscn": case "syscn1": return dark ? "#FF1D1B20" : "#FFFEF7FF";
                        case "syscn2": return "#FF49454F";
                        case "pkgname": return args.size() > 1 ? "Music" : "com.example.music";
                        case "volmusic": return 60.0;
                    }
                    return null;
                case "bi":
                    switch (k) {
                        case "level": return 78.0;
                        case "tempc": case "temp": return 31.0;
                        case "volt": return 4123.0;
                        case "charging": return 0.0;
                    }
                    return null;
                case "rm":
                    switch (k) {
                        case "cused": return 23.0;
                        case "cidle": return 77.0;
                        case "csys": return 9.0;
                        case "cusr": return 14.0;
                        case "fcur": return 1804.0;
                        case "mused": return 5321.0;
                        case "mtot": return 7811.0;
                        case "fsused": return 81234.0;
                        case "fstot": return 116000.0;
                    }
                    return null;
                case "ts": return k.equals("trx") ? "1.2 GB" : "84 MB";
                case "nc": return k.equals("wifi") ? "CONNECTED" : k.equals("dtypes") ? "5G" : "home";
                case "mi":
                    switch (k) {
                        case "state": return "PLAYING";
                        case "title": return "Midnight Drive";
                        case "artist": return "Neon Harbor";
                        case "album": return "Night Lines";
                        case "package": return "com.example.music";
                        case "cover": return cover;
                        case "percent": return 37.0;
                        case "pos": return 83.0;
                        case "len": return 224.0;
                    }
                    return null;
                case "bp": return k.equals("vibrant") ? "#FFD9487A" : "#FF4E2260";
                case "ni": return k.equals("count") ? 2.0 : "icon".equals(args.size() > 1 ? Expr.str(args.get(1)) : "") ? appIcon : null;
                case "wi":
                    switch (k) {
                        case "temp": return 18.0;
                        case "tempu": return "°C";
                        case "cond": return "Partly cloudy";
                        case "icon": return "PCLOUDY";
                    }
                    return null;
                case "wf": return k.equals("max") ? 21.0 : 12.0;
                case "aq": return 42.0;
                case "ai":
                    switch (k) {
                        case "isday": return 1.0;
                        case "sunrise": return new Expr.When(now.getTimeInMillis() - 3 * 3600_000L);
                        case "sunset": return new Expr.When(now.getTimeInMillis() + 6 * 3600_000L);
                    }
                    return null;
            }
            return null;
        }
    }
}
