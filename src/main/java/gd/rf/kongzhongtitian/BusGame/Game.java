package gd.rf.kongzhongtitian.BusGame;

import gd.rf.kongzhongtitian.BusGame.gfx.Renderer;
import gd.rf.kongzhongtitian.BusGame.gfx.TextRenderer;
import gd.rf.kongzhongtitian.BusGame.input.Input;
import gd.rf.kongzhongtitian.BusGame.state.GameState;
import gd.rf.kongzhongtitian.BusGame.state.MainMenuState;
import gd.rf.kongzhongtitian.BusGame.util.SettingsStore;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.Callbacks;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryUtil;

import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MAJOR;
import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MINOR;
import static org.lwjgl.glfw.GLFW.GLFW_FALSE;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_CORE_PROFILE;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_FORWARD_COMPAT;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_PROFILE;
import static org.lwjgl.glfw.GLFW.GLFW_RESIZABLE;
import static org.lwjgl.glfw.GLFW.GLFW_TRUE;
import static org.lwjgl.glfw.GLFW.GLFW_VISIBLE;
import static org.lwjgl.glfw.GLFW.glfwCreateWindow;
import static org.lwjgl.glfw.GLFW.glfwDefaultWindowHints;
import static org.lwjgl.glfw.GLFW.glfwDestroyWindow;
import static org.lwjgl.glfw.GLFW.glfwGetFramebufferSize;
import static org.lwjgl.glfw.GLFW.glfwGetPrimaryMonitor;
import static org.lwjgl.glfw.GLFW.glfwGetTime;
import static org.lwjgl.glfw.GLFW.glfwGetVideoMode;
import static org.lwjgl.glfw.GLFW.glfwGetWindowSize;
import static org.lwjgl.glfw.GLFW.glfwInit;
import static org.lwjgl.glfw.GLFW.glfwMakeContextCurrent;
import static org.lwjgl.glfw.GLFW.glfwPollEvents;
import static org.lwjgl.glfw.GLFW.glfwSetErrorCallback;
import static org.lwjgl.glfw.GLFW.glfwSetWindowPos;
import static org.lwjgl.glfw.GLFW.glfwSetWindowShouldClose;
import static org.lwjgl.glfw.GLFW.glfwSetWindowSize;
import static org.lwjgl.glfw.GLFW.glfwShowWindow;
import static org.lwjgl.glfw.GLFW.glfwSwapBuffers;
import static org.lwjgl.glfw.GLFW.glfwSwapInterval;
import static org.lwjgl.glfw.GLFW.glfwTerminate;
import static org.lwjgl.glfw.GLFW.glfwWindowHint;
import static org.lwjgl.glfw.GLFW.glfwWindowShouldClose;
import static org.lwjgl.opengl.GL11.GL_BLEND;
import static org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.glBlendFunc;
import static org.lwjgl.opengl.GL11.glClear;
import static org.lwjgl.opengl.GL11.glClearColor;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL11.glViewport;

/**
 * 游戏主类：负责 GLFW 窗口、OpenGL 上下文、主循环与状态切换。
 * 逻辑固定步长 100Hz。
 *
 * 逻辑坐标系统一为 Constants.WINDOW_WIDTH x Constants.WINDOW_HEIGHT，
 * 通过 viewport 拉伸到实际 framebuffer。窗口大小可配置（设置页面），
 * 变更时会同步更新输入坐标的缩放比例，使逻辑坐标与鼠标坐标始终对齐。
 *
 * 帧率控制：
 * 1) 垂直同步开关（vsyncEnabled）：开启时由驱动限制到显示器刷新率。
 * 2) 自定义帧率上限（frameRateLimit）：0 表示不额外限制。
 *    sleep + 高精度 spin 收尾，规避 Windows 定时器精度问题。
 *
 * 配置持久化（SettingsStore）：
 * vsync / frameLimit / lang / windowWidth / windowHeight，
 * 启动时读取，运行时任一变化立即写回。
 */
public class Game {

    private static final Logger LOG = LogManager.getLogger(Game.class);

    private static final float FPS_TEXT_SCALE = 0.7f;
    private static final float FPS_PADDING = 8.0f;
    private static final float FPS_MARGIN = 12.0f;

    private static final double LOGIC_TICKS_PER_SECOND = 100.0;
    private static final double FIXED_STEP = 1.0 / LOGIC_TICKS_PER_SECOND;
    private static final double MAX_FRAME_TIME = 0.25;

    private static final double SPIN_WINDOW = 0.008;

    private static final int MIN_WINDOW_W = 640;
    private static final int MIN_WINDOW_H = 360;

    private long window = MemoryUtil.NULL;
    private Renderer renderer;
    private TextRenderer fpsRenderer;
    private Input input;
    private GameState currentState;
    private boolean vsyncEnabled = true;
    private int frameRateLimit = 0;
    private Lang lang = Lang.ZH;
    private int windowWidth = Constants.WINDOW_WIDTH;
    private int windowHeight = Constants.WINDOW_HEIGHT;

    private boolean suppressSettingsSave = true;

    private final int[] winWidth = new int[1];
    private final int[] winHeight = new int[1];
    private final int[] fbWidth = new int[1];
    private final int[] fbHeight = new int[1];

    private int frameCount;
    private double fpsTimer;
    private int currentFps;

    public void run() {
        try {
            init();
            loop();
        } finally {
            cleanup();
        }
    }

    private void init() {
        LOG.info("初始化 GLFW");
        GLFWErrorCallback.createPrint(System.err).set();
        if (!glfwInit()) {
            LOG.error("无法初始化 GLFW");
            throw new IllegalStateException("无法初始化 GLFW");
        }

        // 先读取配置，决定窗口初始尺寸、垂直同步、帧率上限和语言。
        SettingsStore.Snapshot snap = SettingsStore.load();
        if (snap.hasVsync) {
            vsyncEnabled = snap.vsync;
        }
        if (snap.hasFrameRateLimit) {
            frameRateLimit = snap.frameRateLimit;
        }
        if (snap.hasLang) {
            lang = snap.lang;
        }
        if (snap.hasWindowWidth && snap.hasWindowHeight) {
            windowWidth = Math.max(MIN_WINDOW_W, snap.windowWidth);
            windowHeight = Math.max(MIN_WINDOW_H, snap.windowHeight);
        }
        LOG.info("应用配置: vsync={}, frameLimit={}, lang={}, window={}x{}",
                vsyncEnabled, frameRateLimit, lang, windowWidth, windowHeight);

        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_RESIZABLE, GLFW_FALSE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);

        window = glfwCreateWindow(
                windowWidth,
                windowHeight,
                Constants.WINDOW_TITLE,
                MemoryUtil.NULL,
                MemoryUtil.NULL
        );
        if (window == MemoryUtil.NULL) {
            LOG.error("无法创建 GLFW 窗口");
            throw new IllegalStateException("无法创建 GLFW 窗口");
        }
        LOG.info("窗口创建成功: {}x{}", windowWidth, windowHeight);

        GLFWVidMode vidMode = glfwGetVideoMode(glfwGetPrimaryMonitor());
        if (vidMode != null) {
            glfwSetWindowPos(
                    window,
                    (vidMode.width() - windowWidth) / 2,
                    (vidMode.height() - windowHeight) / 2
            );
            LOG.info("显示器刷新率: {} Hz", vidMode.refreshRate());
        }

        glfwMakeContextCurrent(window);
        GL.createCapabilities();

        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

        glfwGetWindowSize(window, winWidth, winHeight);
        glfwGetFramebufferSize(window, fbWidth, fbHeight);

        input = new Input(window);
        // 逻辑分辨率为 Constants.WINDOW_WIDTH x Constants.WINDOW_HEIGHT，
        // 鼠标坐标是窗口逻辑坐标，需要按比例缩放到逻辑分辨率。
        applyScreenScale();

        renderer = new Renderer(Constants.WINDOW_WIDTH, Constants.WINDOW_HEIGHT);
        fpsRenderer = new TextRenderer(28);
        LOG.info("渲染器初始化完成，窗口: {}x{}，帧缓冲: {}x{}",
                winWidth[0], winHeight[0], fbWidth[0], fbHeight[0]);
        LOG.info("逻辑帧率: {} Hz", (int) LOGIC_TICKS_PER_SECOND);

        applySwapInterval();

        glfwShowWindow(window);
        applySwapInterval();
        LOG.info("窗口 show 后再次应用 swap interval: {}", vsyncEnabled ? 1 : 0);

        suppressSettingsSave = false;

        setState(new MainMenuState(this));
    }

    /**
     * 按「逻辑分辨率 / 窗口尺寸」计算输入缩放比。
     * 窗口越大，同样鼠标像素位移映射到更小的逻辑坐标位移，UI 等比缩放。
     */
    private void applyScreenScale() {
        if (input == null) {
            return;
        }
        float sx = (float) Constants.WINDOW_WIDTH / Math.max(1, windowWidth);
        float sy = (float) Constants.WINDOW_HEIGHT / Math.max(1, windowHeight);
        input.setScreenScale(sx, sy);
    }

    private void loop() {
        double lastTime = glfwGetTime();
        double accumulator = 0.0;
        fpsTimer = lastTime;

        while (!glfwWindowShouldClose(window)) {
            double frameStart = glfwGetTime();

            input.pollFrame();
            glfwPollEvents();

            double now = glfwGetTime();
            double frameTime = now - lastTime;
            lastTime = now;
            if (frameTime > MAX_FRAME_TIME) {
                frameTime = MAX_FRAME_TIME;
            }
            accumulator += frameTime;

            frameCount++;
            if (now - fpsTimer >= 1.0) {
                currentFps = frameCount;
                frameCount = 0;
                fpsTimer = now;
            }

            while (accumulator >= FIXED_STEP) {
                input.beginTick();
                if (currentState != null) {
                    currentState.update((float) FIXED_STEP);
                }
                accumulator -= FIXED_STEP;
            }

            render();
            glfwSwapBuffers(window);
            limitFrameRate(frameStart);
        }
        LOG.info("主循环结束");
    }

    private void limitFrameRate(double frameStart) {
        if (frameRateLimit <= 0) {
            return;
        }
        double targetFrameTime = 1.0 / frameRateLimit;
        double elapsed = glfwGetTime() - frameStart;
        double remaining = targetFrameTime - elapsed;
        if (remaining <= 0.0) {
            return;
        }
        double sleepTime = remaining - SPIN_WINDOW;
        if (sleepTime > 0.0) {
            long nanos = (long) (sleepTime * 1_000_000_000L);
            try {
                Thread.sleep(nanos / 1_000_000L, (int) (nanos % 1_000_000L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        while (glfwGetTime() - frameStart < targetFrameTime) {
            Thread.onSpinWait();
        }
    }

    private void render() {
        glfwGetFramebufferSize(window, fbWidth, fbHeight);
        int w = Math.max(fbWidth[0], 1);
        int h = Math.max(fbHeight[0], 1);

        glViewport(0, 0, w, h);
        glClearColor(0.06f, 0.07f, 0.10f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT);

        // 逻辑坐标固定为 Constants 尺寸，viewport 拉伸到实际 framebuffer。
        renderer.setScreenSize(Constants.WINDOW_WIDTH, Constants.WINDOW_HEIGHT);
        renderer.begin();
        if (currentState != null) {
            currentState.render(renderer);
        }
        drawFps(renderer, Constants.WINDOW_WIDTH);
        renderer.end();
    }

    private void drawFps(Renderer r, int screenW) {
        if (fpsRenderer == null) {
            return;
        }
        String text = "FPS: " + currentFps;
        float textW = fpsRenderer.getWidth(text) * FPS_TEXT_SCALE;
        float textH = fpsRenderer.getHeight(text) * FPS_TEXT_SCALE;
        float boxW = textW + FPS_PADDING * 2.0f;
        float boxH = textH + FPS_PADDING * 2.0f;
        float x = screenW - boxW - FPS_MARGIN;
        float y = FPS_MARGIN;

        r.quad(x, y, boxW, boxH, 0.0f, 0.0f, 0.0f, 0.45f);
        fpsRenderer.draw(r, text, x + FPS_PADDING, y + FPS_PADDING,
                FPS_TEXT_SCALE, 1.0f, 1.0f, 1.0f, 0.95f);
    }

    private void cleanup() {
        LOG.info("开始清理资源");
        if (currentState != null) {
            currentState.exit();
            currentState = null;
        }
        if (fpsRenderer != null) {
            fpsRenderer.dispose();
            fpsRenderer = null;
        }
        if (renderer != null) {
            renderer.dispose();
            renderer = null;
        }
        if (window != MemoryUtil.NULL) {
            Callbacks.glfwFreeCallbacks(window);
            glfwDestroyWindow(window);
            window = MemoryUtil.NULL;
        }
        glfwTerminate();
        GLFWErrorCallback errorCallback = glfwSetErrorCallback(null);
        if (errorCallback != null) {
            errorCallback.free();
        }
        LOG.info("资源清理完成");
    }

    public void setState(GameState state) {
        if (currentState != null) {
            currentState.exit();
        }
        if (input != null) {
            input.clearEvents();
        }
        LOG.info("切换状态: {}", state == null ? "null" : state.getClass().getSimpleName());
        currentState = state;
        if (currentState != null) {
            currentState.enter();
        }
    }

    public void requestClose() {
        LOG.info("收到退出请求");
        if (window != MemoryUtil.NULL) {
            glfwSetWindowShouldClose(window, true);
        }
    }

    private void applySwapInterval() {
        if (window != MemoryUtil.NULL) {
            glfwMakeContextCurrent(window);
            glfwSwapInterval(vsyncEnabled ? 1 : 0);
        }
    }

    public void setVSync(boolean enabled) {
        this.vsyncEnabled = enabled;
        applySwapInterval();
        LOG.info("垂直同步: {} (glfwSwapInterval({}))", enabled ? "开启" : "关闭", enabled ? 1 : 0);
        persistSettings();
    }

    public boolean isVSyncEnabled() {
        return vsyncEnabled;
    }

    public void setFrameRateLimit(int fps) {
        int value = Math.max(0, fps);
        if (value == frameRateLimit) {
            return;
        }
        this.frameRateLimit = value;
        LOG.info("帧率上限: {}", value <= 0 ? "无限制" : value + " FPS");
        persistSettings();
    }

    public int getFrameRateLimit() {
        return frameRateLimit;
    }

    /**
     * 修改窗口大小。
     * 逻辑分辨率始终是 Constants 尺寸，通过 viewport 拉伸到窗口，
     * 同时更新鼠标坐标的缩放比例。
     */
    public void setWindowSize(int width, int height) {
        int w = Math.max(MIN_WINDOW_W, width);
        int h = Math.max(MIN_WINDOW_H, height);
        if (w == windowWidth && h == windowHeight) {
            return;
        }
        windowWidth = w;
        windowHeight = h;
        if (window != MemoryUtil.NULL) {
            glfwSetWindowSize(window, w, h);
        }
        applyScreenScale();
        LOG.info("窗口大小: {}x{}", w, h);
        persistSettings();
    }

    public int getWindowWidth() {
        return windowWidth;
    }

    public int getWindowHeight() {
        return windowHeight;
    }

    public Lang getLang() {
        return lang;
    }

    public void setLang(Lang lang) {
        if (lang != null && lang != this.lang) {
            this.lang = lang;
            persistSettings();
        }
    }

    private void persistSettings() {
        if (suppressSettingsSave) {
            return;
        }
        SettingsStore.save(vsyncEnabled, frameRateLimit, lang, windowWidth, windowHeight);
    }

    public Input getInput() {
        return input;
    }

    public Renderer getRenderer() {
        return renderer;
    }
}
