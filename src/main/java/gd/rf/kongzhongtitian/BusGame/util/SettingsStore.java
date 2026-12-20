package gd.rf.kongzhongtitian.BusGame.util;

import gd.rf.kongzhongtitian.BusGame.Lang;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * 持久化用户设置（垂直同步、帧率上限、窗口大小、界面语言）到 settings.properties。
 *
 * 路径与日志目录同源：
 * Windows: %LOCALAPPDATA%/BusGame/settings.properties
 *          即 C:/Users/<用户>/AppData/Local/BusGame/settings.properties
 * 其他平台: ~/.BusGame/settings.properties
 *
 * 读取与写入都容错：文件缺失、键缺失或值非法时回退到默认值，
 * 写入失败只记录日志，不影响游戏运行。
 *
 * 窗口大小作为初始 GLFW 窗口尺寸，同时也驱动输入坐标到逻辑分辨率
 * （Constants.WINDOW_WIDTH x Constants.WINDOW_HEIGHT）的缩放比例。
 */
public final class SettingsStore {

    private static final Logger LOG = LogManager.getLogger(SettingsStore.class);

    private static final String KEY_VSYNC = "vsync";
    private static final String KEY_FRAME_LIMIT = "frameLimit";
    private static final String KEY_LANG = "lang";
    private static final String KEY_WINDOW_W = "windowWidth";
    private static final String KEY_WINDOW_H = "windowHeight";

    private static final int DEFAULT_WINDOW_W = 1280;
    private static final int DEFAULT_WINDOW_H = 720;
    private static final int MIN_WINDOW_W = 640;
    private static final int MIN_WINDOW_H = 360;

    private SettingsStore() {
    }

    public static Path filePath() {
        String os = System.getProperty("os.name", "").toLowerCase();
        Path dir;
        if (os.contains("win")) {
            String localAppData = System.getenv("LOCALAPPDATA");
            if (localAppData != null && !localAppData.isEmpty()) {
                dir = Paths.get(localAppData, "BusGame");
            } else {
                dir = Paths.get(System.getProperty("user.home"), ".BusGame");
            }
        } else {
            dir = Paths.get(System.getProperty("user.home"), ".BusGame");
        }
        return dir.resolve("settings.properties");
    }

    public static Snapshot load() {
        Snapshot snap = new Snapshot();
        Path path = filePath();
        if (!Files.exists(path)) {
            LOG.info("配置文件不存在，使用默认值: {}", path);
            return snap;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
        } catch (IOException e) {
            LOG.warn("读取配置文件失败，使用默认值: {}", path, e);
            return snap;
        }

        String vsync = props.getProperty(KEY_VSYNC);
        if (vsync != null) {
            snap.vsync = Boolean.parseBoolean(vsync.trim());
            snap.hasVsync = true;
        }

        String frame = props.getProperty(KEY_FRAME_LIMIT);
        if (frame != null) {
            try {
                snap.frameRateLimit = Math.max(0, Integer.parseInt(frame.trim()));
                snap.hasFrameRateLimit = true;
            } catch (NumberFormatException e) {
                LOG.warn("配置项 {} 非法: {}，忽略", KEY_FRAME_LIMIT, frame);
            }
        }

        String lang = props.getProperty(KEY_LANG);
        if (lang != null) {
            try {
                snap.lang = Lang.valueOf(lang.trim().toUpperCase());
                snap.hasLang = true;
            } catch (IllegalArgumentException e) {
                LOG.warn("配置项 {} 非法: {}，忽略", KEY_LANG, lang);
            }
        }

        String ww = props.getProperty(KEY_WINDOW_W);
        if (ww != null) {
            try {
                snap.windowWidth = Math.max(MIN_WINDOW_W, Integer.parseInt(ww.trim()));
                snap.hasWindowWidth = true;
            } catch (NumberFormatException e) {
                LOG.warn("配置项 {} 非法: {}，忽略", KEY_WINDOW_W, ww);
            }
        }
        String wh = props.getProperty(KEY_WINDOW_H);
        if (wh != null) {
            try {
                snap.windowHeight = Math.max(MIN_WINDOW_H, Integer.parseInt(wh.trim()));
                snap.hasWindowHeight = true;
            } catch (NumberFormatException e) {
                LOG.warn("配置项 {} 非法: {}，忽略", KEY_WINDOW_H, wh);
            }
        }

        LOG.info("读取配置: {} (vsync={}, frameLimit={}, lang={}, window={}x{})",
                path,
                snap.hasVsync ? snap.vsync : "default",
                snap.hasFrameRateLimit ? snap.frameRateLimit : "default",
                snap.hasLang ? snap.lang : "default",
                snap.hasWindowWidth ? snap.windowWidth : "default",
                snap.hasWindowHeight ? snap.windowHeight : "default");
        return snap;
    }

    /**
     * 保存配置。windowWidth/windowHeight 会被裁切到最小值。
     */
    public static void save(boolean vsync, int frameRateLimit, Lang lang,
                            int windowWidth, int windowHeight) {
        Path path = filePath();
        Properties props = new Properties();
        props.setProperty(KEY_VSYNC, Boolean.toString(vsync));
        props.setProperty(KEY_FRAME_LIMIT, Integer.toString(Math.max(0, frameRateLimit)));
        props.setProperty(KEY_LANG, lang != null ? lang.name() : Lang.ZH.name());
        props.setProperty(KEY_WINDOW_W,
                Integer.toString(Math.max(MIN_WINDOW_W, windowWidth)));
        props.setProperty(KEY_WINDOW_H,
                Integer.toString(Math.max(MIN_WINDOW_H, windowHeight)));

        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (OutputStream out = Files.newOutputStream(path)) {
                props.store(out, "BusGame settings");
            }
            LOG.info("已保存配置: {} (vsync={}, frameLimit={}, lang={}, window={}x{})",
                    path, vsync, frameRateLimit, lang, windowWidth, windowHeight);
        } catch (IOException e) {
            LOG.warn("写入配置文件失败: {}", path, e);
        }
    }

    /**
     * 兼容旧签名：不更新窗口大小。
     * 保留旧调用点不报错，窗口大小用默认值。
     */
    public static void save(boolean vsync, int frameRateLimit, Lang lang) {
        save(vsync, frameRateLimit, lang, DEFAULT_WINDOW_W, DEFAULT_WINDOW_H);
    }

    public static final class Snapshot {
        public boolean vsync = true;
        public boolean hasVsync;
        public int frameRateLimit = 0;
        public boolean hasFrameRateLimit;
        public Lang lang = Lang.ZH;
        public boolean hasLang;
        public int windowWidth = DEFAULT_WINDOW_W;
        public boolean hasWindowWidth;
        public int windowHeight = DEFAULT_WINDOW_H;
        public boolean hasWindowHeight;
    }
}
