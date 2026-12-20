package gd.rf.kongzhongtitian.BusGame.state;

import gd.rf.kongzhongtitian.BusGame.Constants;
import gd.rf.kongzhongtitian.BusGame.Game;
import gd.rf.kongzhongtitian.BusGame.Lang;
import gd.rf.kongzhongtitian.BusGame.gfx.Renderer;
import gd.rf.kongzhongtitian.BusGame.gfx.TextRenderer;
import gd.rf.kongzhongtitian.BusGame.input.Input;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_S;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_UP;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_W;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;

/**
 * 设置页面。
 * 包含三项：
 * - 垂直同步开关
 * - 帧率上限（0 表示无限制）
 * - 窗口大小（预设几档）
 *
 * 上下键选择；回车/点击切换当前项；对帧率与窗口大小项可用左右键调整。
 * 所有变更立即写入 settings.properties 并生效（窗口大小会立即调整窗口）。
 */
public class SettingsState extends GameState {

    private static final float BG_R = 0.21f;
    private static final float BG_G = 0.85f;
    private static final float BG_B = 0.91f;

    private static final float OPTION_WIDTH = 640.0f;
    private static final float OPTION_HEIGHT = 64.0f;
    private static final float OPTION_GAP = 14.0f;
    private static final float OPTION_START_Y = 250.0f;

    private static final int OPTION_VSYNC = 0;
    private static final int OPTION_FRAME_LIMIT = 1;
    private static final int OPTION_WINDOW_SIZE = 2;
    private static final int OPTION_COUNT = 3;

    private static final int[] FPS_OPTIONS = {30, 60, 90, 120, 144, 165, 240, 0};

    /** 预设窗口大小，逻辑分辨率固定为 Constants.WINDOW_WIDTH x Constants.WINDOW_HEIGHT。 */
    private static final int[][] WINDOW_SIZE_OPTIONS = {
        {1280, 720},
        {1600, 900},
        {1920, 1080},
        {2560, 1440}
    };

    private final TextRenderer titleRenderer;
    private final TextRenderer bodyRenderer;
    private final Lang lang;

    private int selected = OPTION_VSYNC;

    public SettingsState(Game game, Lang lang) {
        super(game);
        this.lang = lang;
        this.titleRenderer = new TextRenderer(96);
        this.bodyRenderer = new TextRenderer(40);
    }

    @Override
    public void update(float deltaTime) {
        Input input = game.getInput();
        Renderer renderer = game.getRenderer();
        int screenW = renderer != null ? renderer.getScreenWidth() : Constants.WINDOW_WIDTH;
        int screenH = renderer != null ? renderer.getScreenHeight() : Constants.WINDOW_HEIGHT;
        float centerX = screenW * 0.5f;

        float mx = input.getMouseX();
        float my = input.getMouseY();

        int hovered = optionAt(mx, my, centerX);
        if (hovered >= 0) {
            selected = hovered;
        }

        if (input.isKeyPressed(GLFW_KEY_ESCAPE)) {
            game.setState(new MainMenuState(game));
            return;
        }

        if (input.isKeyPressed(GLFW_KEY_UP) || input.isKeyPressed(GLFW_KEY_W)) {
            selected = (selected + OPTION_COUNT - 1) % OPTION_COUNT;
        }
        if (input.isKeyPressed(GLFW_KEY_DOWN) || input.isKeyPressed(GLFW_KEY_S)) {
            selected = (selected + 1) % OPTION_COUNT;
        }

        if (selected == OPTION_FRAME_LIMIT) {
            if (input.isKeyPressed(GLFW_KEY_LEFT)) {
                stepFrameLimit(-1);
            }
            if (input.isKeyPressed(GLFW_KEY_RIGHT)) {
                stepFrameLimit(1);
            }
        } else if (selected == OPTION_WINDOW_SIZE) {
            if (input.isKeyPressed(GLFW_KEY_LEFT)) {
                stepWindowSize(-1);
            }
            if (input.isKeyPressed(GLFW_KEY_RIGHT)) {
                stepWindowSize(1);
            }
        }

        boolean keyboardActivate = input.isKeyPressed(GLFW_KEY_ENTER)
                || input.isKeyPressed(GLFW_KEY_KP_ENTER);
        boolean mouseActivate = input.isMousePressed(GLFW_MOUSE_BUTTON_LEFT) && hovered >= 0;

        if (keyboardActivate || mouseActivate) {
            if (selected == OPTION_VSYNC) {
                game.setVSync(!game.isVSyncEnabled());
            } else if (selected == OPTION_FRAME_LIMIT) {
                stepFrameLimit(1);
            } else if (selected == OPTION_WINDOW_SIZE) {
                stepWindowSize(1);
            }
        }

        if (screenH <= 0 || screenW <= 0) {
            return;
        }
    }

    private void stepFrameLimit(int dir) {
        int current = game.getFrameRateLimit();
        int index = indexOfFps(current);
        if (index < 0) {
            index = dir > 0 ? 0 : FPS_OPTIONS.length - 1;
        } else {
            index = Math.floorMod(index + dir, FPS_OPTIONS.length);
        }
        game.setFrameRateLimit(FPS_OPTIONS[index]);
    }

    private static int indexOfFps(int value) {
        for (int i = 0; i < FPS_OPTIONS.length; i++) {
            if (FPS_OPTIONS[i] == value) {
                return i;
            }
        }
        return -1;
    }

    private void stepWindowSize(int dir) {
        int currentW = game.getWindowWidth();
        int currentH = game.getWindowHeight();
        int index = -1;
        for (int i = 0; i < WINDOW_SIZE_OPTIONS.length; i++) {
            if (WINDOW_SIZE_OPTIONS[i][0] == currentW && WINDOW_SIZE_OPTIONS[i][1] == currentH) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            index = dir > 0 ? 0 : WINDOW_SIZE_OPTIONS.length - 1;
        } else {
            index = Math.floorMod(index + dir, WINDOW_SIZE_OPTIONS.length);
        }
        game.setWindowSize(WINDOW_SIZE_OPTIONS[index][0], WINDOW_SIZE_OPTIONS[index][1]);
    }

    private static int optionAt(float mx, float my, float centerX) {
        float x = centerX - OPTION_WIDTH * 0.5f;
        for (int i = 0; i < OPTION_COUNT; i++) {
            float y = OPTION_START_Y + i * (OPTION_HEIGHT + OPTION_GAP);
            if (mx >= x && mx <= x + OPTION_WIDTH && my >= y && my <= y + OPTION_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void render(Renderer renderer) {
        int w = renderer.getScreenWidth();
        int h = renderer.getScreenHeight();
        float centerX = w * 0.5f;

        renderer.quad(0, 0, w, h, BG_R, BG_G, BG_B, 1.0f);

        String title = lang.isChinese() ? "设置" : "SETTINGS";
        titleRenderer.drawCentered(renderer, title, centerX, 80.0f, 1.0f,
                1.0f, 1.0f, 1.0f, 1.0f);

        renderer.quad(centerX - 260.0f, 200.0f, 520.0f, 2.0f,
                1.0f, 1.0f, 1.0f, 0.5f);

        drawVSyncOption(renderer, centerX, selected == OPTION_VSYNC);
        drawFrameLimitOption(renderer, centerX, selected == OPTION_FRAME_LIMIT);
        drawWindowSizeOption(renderer, centerX, selected == OPTION_WINDOW_SIZE);

        String hint = lang.isChinese()
                ? "上下键选择   回车或点击切换   帧率与窗口大小可用左右键调整   ESC 返回主菜单"
                : "UP / DOWN   ENTER / CLICK TO TOGGLE   LEFT / RIGHT ADJUST   ESC TO GO BACK";
        bodyRenderer.drawCentered(renderer, hint, centerX, h - 100.0f, 0.5f,
                1.0f, 1.0f, 1.0f, 0.9f);
    }

    private void drawVSyncOption(Renderer r, float centerX, boolean focused) {
        float x = centerX - OPTION_WIDTH * 0.5f;
        float y = OPTION_START_Y;

        drawOptionBackground(r, x, y, focused);

        String label = lang.isChinese() ? "垂直同步" : "VSYNC";
        drawOptionLabel(r, label, x, y);

        boolean on = game.isVSyncEnabled();
        String value = on
                ? (lang.isChinese() ? "开启" : "ON")
                : (lang.isChinese() ? "关闭" : "OFF");
        float[] color = on
                ? new float[]{0.25f, 0.75f, 0.45f}
                : new float[]{0.55f, 0.22f, 0.22f};
        drawOptionValue(r, value, x, y, color);
    }

    private void drawFrameLimitOption(Renderer r, float centerX, boolean focused) {
        float x = centerX - OPTION_WIDTH * 0.5f;
        float y = OPTION_START_Y + OPTION_HEIGHT + OPTION_GAP;

        drawOptionBackground(r, x, y, focused);

        String label = lang.isChinese() ? "帧率上限" : "FRAME LIMIT";
        drawOptionLabel(r, label, x, y);

        int limit = game.getFrameRateLimit();
        String value;
        float[] color;
        if (limit <= 0) {
            value = lang.isChinese() ? "无限制" : "UNLIMITED";
            color = new float[]{0.25f, 0.75f, 0.45f};
        } else {
            value = limit + " FPS";
            color = new float[]{0.20f, 0.55f, 0.85f};
        }
        drawOptionValue(r, value, x, y, color);
    }

    private void drawWindowSizeOption(Renderer r, float centerX, boolean focused) {
        float x = centerX - OPTION_WIDTH * 0.5f;
        float y = OPTION_START_Y + (OPTION_HEIGHT + OPTION_GAP) * 2;

        drawOptionBackground(r, x, y, focused);

        String label = lang.isChinese() ? "窗口大小" : "WINDOW SIZE";
        drawOptionLabel(r, label, x, y);

        String value = game.getWindowWidth() + " x " + game.getWindowHeight();
        float[] color = new float[]{0.20f, 0.55f, 0.85f};
        drawOptionValue(r, value, x, y, color);
    }

    private void drawOptionBackground(Renderer r, float x, float y, boolean focused) {
        if (focused) {
            r.quad(x - 2.0f, y - 2.0f, OPTION_WIDTH + 4.0f, OPTION_HEIGHT + 4.0f,
                    1.0f, 1.0f, 1.0f, 0.95f);
            r.quad(x, y, OPTION_WIDTH, OPTION_HEIGHT, 0.13f, 0.42f, 0.55f, 1.0f);
        } else {
            r.quad(x - 2.0f, y - 2.0f, OPTION_WIDTH + 4.0f, OPTION_HEIGHT + 4.0f,
                    1.0f, 1.0f, 1.0f, 0.35f);
            r.quad(x, y, OPTION_WIDTH, OPTION_HEIGHT, 0.05f, 0.16f, 0.20f, 0.9f);
        }
    }

    private void drawOptionLabel(Renderer r, String label, float x, float y) {
        float labelScale = 0.7f;
        float labelH = bodyRenderer.getHeight(label) * labelScale;
        bodyRenderer.draw(r, label, x + 24.0f, y + (OPTION_HEIGHT - labelH) * 0.5f,
                labelScale, 1, 1, 1, 1);
    }

    private void drawOptionValue(Renderer r, String value, float x, float y, float[] color) {
        float valueScale = 0.7f;
        float valueW = bodyRenderer.getWidth(value) * valueScale;
        float valueH = bodyRenderer.getHeight(value) * valueScale;
        float chipW = valueW + 32.0f;
        float chipH = valueH + 16.0f;
        float chipX = x + OPTION_WIDTH - 24.0f - chipW;
        float chipY = y + (OPTION_HEIGHT - chipH) * 0.5f;

        r.quad(chipX, chipY, chipW, chipH, color[0], color[1], color[2], 1.0f);
        bodyRenderer.draw(r, value, chipX + (chipW - valueW) * 0.5f,
                chipY + (chipH - valueH) * 0.5f, valueScale, 1, 1, 1, 1);
    }

    @Override
    public void exit() {
        titleRenderer.dispose();
        bodyRenderer.dispose();
    }
}
