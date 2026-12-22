package vn.wtd.cyberalarm;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Vẽ thử tranh của Scene.java ngay trên máy tính, khỏi cần máy ảo.
 * javac -d build/preview app/src/main/java/vn/wtd/cyberalarm/Scene.java tools/preview/ScenePreview.java
 * java -cp build/preview vn.wtd.cyberalarm.ScenePreview anh.png job:5 news:12 lesson:7
 */
public final class ScenePreview {
    public static void main(String[] a) throws Exception {
        int w = 330, h = 715, n = a.length - 1, cols = Math.min(6, n), rows = (n + cols - 1) / cols;
        BufferedImage out = new BufferedImage(cols * (w + 10), rows * (h + 26), BufferedImage.TYPE_INT_RGB);
        Graphics2D o = out.createGraphics();
        o.setColor(Color.WHITE);
        o.fillRect(0, 0, out.getWidth(), out.getHeight());
        for (int i = 0; i < n; i++) {
            String[] kv = a[i + 1].split(":");
            BufferedImage im = render(kv[0], Integer.parseInt(kv[1]), w * 2, h * 2);
            int x = i % cols * (w + 10), y = i / cols * (h + 26);
            o.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            o.drawImage(im, x, y + 18, w, h, null);
            o.setColor(Color.BLACK);
            o.setFont(new Font("SansSerif", Font.PLAIN, 12));
            o.drawString(a[i + 1], x + 4, y + 13);
        }
        ImageIO.write(out, "png", new File(a[0]));
    }

    static BufferedImage render(String kind, int seed, int w, int h) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(w / 1000.0, w / 1000.0);
        float height = 1000f * h / w;
        Scene.draw(new Scene.Pen() {
            Color c(int v) {
                return new Color(v, true);
            }

            @Override public void vertical(float x, float y, float ww, float hh, int[] colors, float[] stops) {
                Color[] cs = new Color[colors.length];
                for (int i = 0; i < cs.length; i++) cs[i] = c(colors[i]);
                g.setPaint(new LinearGradientPaint(x, y, x, y + hh, stops, cs));
                g.fill(new Rectangle2D.Float(x, y, ww, hh));
            }

            @Override public void glow(float cx, float cy, float r, int color) {
                g.setPaint(new RadialGradientPaint(cx, cy, r, new float[]{0, 0.45f, 1},
                        new Color[]{c(color), c((color & 0xFFFFFF) | ((color >>> 24) * 38 / 100) << 24), c(color & 0xFFFFFF)}));
                g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
            }

            @Override public void circle(float cx, float cy, float r, int color) {
                g.setPaint(c(color));
                g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
            }

            @Override public void poly(float[] xy, int color) {
                Path2D.Float p = new Path2D.Float();
                p.moveTo(xy[0], xy[1]);
                for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
                p.closePath();
                g.setPaint(c(color));
                g.fill(p);
            }

            @Override public void line(float x0, float y0, float x1, float y1, float width, int color) {
                g.setPaint(c(color));
                g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Float(x0, y0, x1, y1));
            }
        }, kind, seed, height);
        // lớp tối phía dưới như trong app, để biết chữ sẽ nằm trên nền ra sao
        g.setPaint(new LinearGradientPaint(0, height * 0.38f, 0, height, new float[]{0, 0.55f, 1},
                new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 178), new Color(0, 0, 0, 240)}));
        g.fill(new Rectangle2D.Float(0, height * 0.38f, 1000, height));
        return im;
    }
}
