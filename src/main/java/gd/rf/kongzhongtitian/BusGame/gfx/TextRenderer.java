package gd.rf.kongzhongtitian.BusGame.gfx;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 用 AWT 把文字渲染为 OpenGL 纹理，支持中英文与抗锯齿。
 * 文本以白色绘制，绘制时通过颜色乘法着色。
 * 提供 draw 与 drawRotated 两种方式，drawRotated 可绕锚点旋转任意角度。
 *
 * 重要：缓存使用 LRU 上限。此前的无上限 HashMap 在时钟、FPS、积分等
 * 高频变化文本下，每秒都会新增条目并创建新 OpenGL 纹理，
 * 长时间运行会持续占用驱动 / 堆外内存，最终可能导致整个系统内存耗尽。
 * 现在缓存超过上限时会移除最久未使用的条目，并在移除时 dispose 对应纹理。
 */
public class TextRenderer {

    private static final Logger LOG = LogManager.getLogger(TextRenderer.class);

    private static final int MAX_CACHE_SIZE = 512;

    private final Font font;
    private final Map<String, Entry> cache;

    private static class Entry {
        final Texture texture;
        final float width;
        final float height;
        Entry(Texture texture, float width, float height) {
            this.texture = texture;
            this.width = width;
            this.height = height;
        }
    }

    public TextRenderer(int size) {
        Font f = new Font("Microsoft YaHei", Font.BOLD, size);
        if (!f.canDisplay('中')) {
            f = new Font("SimSun", Font.BOLD, size);
        }
        if (!f.canDisplay('中')) {
            f = new Font("Dialog", Font.BOLD, size);
        }
        this.font = f;

        this.cache = new LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
                if (size() > MAX_CACHE_SIZE) {
                    Entry e = eldest.getValue();
                    if (e != null && e.texture != null) {
                        e.texture.dispose();
                    }
                    return true;
                }
                return false;
            }
        };
    }

    private Entry getEntry(String text) {
        Entry e = cache.get(text);
        if (e != null) {
            return e;
        }

        BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = tmp.createGraphics();
        g2d.setFont(font);
        FontMetrics fm = g2d.getFontMetrics();
        int w = Math.max(1, fm.stringWidth(text));
        int h = Math.max(1, fm.getHeight());
        int ascent = fm.getAscent();
        g2d.dispose();

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        g2d = img.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2d.setFont(font);
        g2d.setColor(Color.WHITE);
        g2d.drawString(text, 0, ascent);
        g2d.dispose();

        e = new Entry(new Texture(img), w, h);
        cache.put(text, e);
        if (cache.size() == MAX_CACHE_SIZE) {
            LOG.debug("TextRenderer 缓存达到上限 {}", MAX_CACHE_SIZE);
        }
        return e;
    }

    public float getWidth(String text) {
        if (text == null || text.isEmpty()) {
            return 0.0f;
        }
        return getEntry(text).width;
    }

    public float getHeight(String text) {
        if (text == null || text.isEmpty()) {
            return 0.0f;
        }
        return getEntry(text).height;
    }

    public void draw(Renderer r, String text, float x, float y, float scale,
                     float cr, float cg, float cb, float ca) {
        if (text == null || text.isEmpty()) {
            return;
        }
        Entry e = getEntry(text);
        r.quadTexture(e.texture.getId(),
                x, y, e.width * scale, e.height * scale,
                0, 0, 1, 1,
                cr, cg, cb, ca);
    }

    public void drawCentered(Renderer r, String text, float centerX, float y, float scale,
                             float cr, float cg, float cb, float ca) {
        if (text == null || text.isEmpty()) {
            return;
        }
        Entry e = getEntry(text);
        float x = centerX - e.width * scale * 0.5f;
        r.quadTexture(e.texture.getId(),
                x, y, e.width * scale, e.height * scale,
                0, 0, 1, 1,
                cr, cg, cb, ca);
    }

    public void drawRotated(Renderer r, String text, float anchorX, float anchorY,
                            float scale, float angleRad,
                            float cr, float cg, float cb, float ca) {
        if (text == null || text.isEmpty()) {
            return;
        }
        Entry e = getEntry(text);
        float w = e.width * scale;
        float h = e.height * scale;
        float cos = (float) Math.cos(angleRad);
        float sin = (float) Math.sin(angleRad);

        float x0 = anchorX;
        float y0 = anchorY;
        float x1 = anchorX + w * cos;
        float y1 = anchorY + w * sin;
        float x2 = anchorX + w * cos - h * sin;
        float y2 = anchorY + w * sin + h * cos;
        float x3 = anchorX - h * sin;
        float y3 = anchorY + h * cos;

        r.quadTextureCorners(e.texture.getId(),
                x0, y0, x1, y1, x2, y2, x3, y3,
                0, 0, 1, 1,
                cr, cg, cb, ca);
    }

    public void dispose() {
        LOG.info("TextRenderer.dispose() 释放缓存纹理 {} 个", cache.size());
        for (Entry e : cache.values()) {
            e.texture.dispose();
        }
        cache.clear();
    }
}
