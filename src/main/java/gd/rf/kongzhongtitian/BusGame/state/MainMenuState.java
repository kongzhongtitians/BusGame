package gd.rf.kongzhongtitian.BusGame.state;

import gd.rf.kongzhongtitian.BusGame.Constants;
import gd.rf.kongzhongtitian.BusGame.Game;
import gd.rf.kongzhongtitian.BusGame.Lang;
import gd.rf.kongzhongtitian.BusGame.gfx.Renderer;
import gd.rf.kongzhongtitian.BusGame.gfx.TextRenderer;
import gd.rf.kongzhongtitian.BusGame.input.Input;
import gd.rf.kongzhongtitian.BusGame.ui.Button;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_S;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_UP;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_W;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;

/**
 * 主菜单：纯色背景、标题、五个按钮（含设置与语言切换）以及帮助面板。
 * 支持中英文切换。语言状态保存在 Game 级别，跨状态切换保持。
 * 点击开始游戏进入关卡选择页面。
 */
public class MainMenuState extends GameState {

    private static final float BUTTON_WIDTH = 420.0f;
    private static final float BUTTON_HEIGHT = 56.0f;
    private static final float BUTTON_GAP = 16.0f;
    private static final float BUTTON_START_Y = 240.0f;

    private static final float BG_R = 0.21f;
    private static final float BG_G = 0.85f;
    private static final float BG_B = 0.91f;

    private final Button[] buttons = new Button[5];
    private final float[][] particles = new float[72][5];
    private final TextRenderer titleRenderer;
    private final TextRenderer bodyRenderer;

    private Lang lang;
    private int selected;
    private boolean showHelp;
    private float time;

    public MainMenuState(Game game) {
        super(game);
        this.lang = game.getLang();
        titleRenderer = new TextRenderer(96);
        bodyRenderer = new TextRenderer(40);
        initButtons();
        initParticles();
    }

    private void initButtons() {
        float bx = (Constants.WINDOW_WIDTH - BUTTON_WIDTH) * 0.5f;
        for (int i = 0; i < buttons.length; i++) {
            float by = BUTTON_START_Y + i * (BUTTON_HEIGHT + BUTTON_GAP);
            buttons[i] = new Button(bx, by, BUTTON_WIDTH, BUTTON_HEIGHT, "");
        }
    }

    private void initParticles() {
        for (float[] p : particles) {
            p[0] = (float) Math.random() * Constants.WINDOW_WIDTH;
            p[1] = (float) Math.random() * Constants.WINDOW_HEIGHT;
            p[2] = 2.0f + (float) Math.random() * 3.0f;
            p[3] = 6.0f + (float) Math.random() * 22.0f;
            p[4] = 0.10f + (float) Math.random() * 0.20f;
        }
    }

    private String buttonLabel(int index) {
        boolean zh = lang.isChinese();
        switch (index) {
            case 0:
                return zh ? "开始游戏" : "START GAME";
            case 1:
                return zh ? "设置" : "SETTINGS";
            case 2:
                return zh ? "玩法说明" : "HOW TO PLAY";
            case 3:
                return zh ? "ENGLISH" : "中文";
            case 4:
                return zh ? "退出游戏" : "QUIT";
            default:
                return "";
        }
    }

    @Override
    public void update(float deltaTime) {
        time += deltaTime;

        Input input = game.getInput();

        for (float[] p : particles) {
            p[1] -= p[3] * deltaTime;
            if (p[1] < -20.0f) {
                p[1] = Constants.WINDOW_HEIGHT + 20.0f;
                p[0] = (float) Math.random() * Constants.WINDOW_WIDTH;
            }
        }

        float mouseX = input.getMouseX();
        float mouseY = input.getMouseY();
        for (int i = 0; i < buttons.length; i++) {
            buttons[i].update(mouseX, mouseY);
            if (buttons[i].isHovered()) {
                selected = i;
            }
        }

        if (showHelp) {
            if (input.isKeyPressed(GLFW_KEY_ESCAPE)
                    || input.isKeyPressed(GLFW_KEY_ENTER)
                    || input.isKeyPressed(GLFW_KEY_KP_ENTER)) {
                showHelp = false;
            }
            return;
        }

        if (input.isKeyPressed(GLFW_KEY_UP) || input.isKeyPressed(GLFW_KEY_W)) {
            selected = (selected + buttons.length - 1) % buttons.length;
        }
        if (input.isKeyPressed(GLFW_KEY_DOWN) || input.isKeyPressed(GLFW_KEY_S)) {
            selected = (selected + 1) % buttons.length;
        }

        if (input.isKeyPressed(GLFW_KEY_ENTER) || input.isKeyPressed(GLFW_KEY_KP_ENTER)) {
            activate(selected);
        }

        if (input.isMousePressed(GLFW_MOUSE_BUTTON_LEFT)) {
            for (int i = 0; i < buttons.length; i++) {
                if (buttons[i].isHovered()) {
                    activate(i);
                    break;
                }
            }
        }
    }

    private void activate(int index) {
        switch (index) {
            case 0 -> game.setState(new LevelSelectState(game, lang));
            case 1 -> game.setState(new SettingsState(game, lang));
            case 2 -> showHelp = true;
            case 3 -> {
                lang = lang.toggle();
                game.setLang(lang);
            }
            case 4 -> game.requestClose();
            default -> {
            }
        }
    }

    @Override
    public void render(Renderer renderer) {
        int w = renderer.getScreenWidth();
        int h = renderer.getScreenHeight();
        float centerX = w * 0.5f;

        renderer.quad(0, 0, w, h, BG_R, BG_G, BG_B, 1.0f);

        for (float[] p : particles) {
            renderer.quad(p[0], p[1], p[2], p[2], 1.0f, 1.0f, 1.0f, p[4]);
        }

        String title = "BusGame";
        titleRenderer.drawCentered(renderer, title, centerX, 70.0f, 1.0f,
                1.0f, 1.0f, 1.0f, 1.0f);

        for (int i = 0; i < buttons.length; i++) {
            drawButton(renderer, buttons[i], i == selected, i);
        }

        String hint = lang.isChinese()
                ? "上下方向键切换   回车确认"
                : "UP / DOWN TO NAVIGATE   ENTER TO SELECT";
        bodyRenderer.drawCentered(renderer, hint, centerX, h - 60.0f, 0.7f,
                1.0f, 1.0f, 1.0f, 0.9f);

        if (showHelp) {
            drawHelp(renderer, w, h);
        }
    }

    private void drawButton(Renderer renderer, Button button, boolean active, int index) {
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3.0 + index * 0.6);

        if (active) {
            renderer.quad(button.x - 6.0f, button.y - 6.0f, button.w + 12.0f, button.h + 12.0f,
                    1.0f, 1.0f, 1.0f, 0.25f + 0.15f * pulse);
        }

        float borderA = active ? 1.0f : 0.85f;
        renderer.quad(button.x - 2.0f, button.y - 2.0f, button.w + 4.0f, button.h + 4.0f,
                1.0f, 1.0f, 1.0f, borderA);

        if (active) {
            renderer.quad(button.x, button.y, button.w, button.h,
                    0.13f, 0.42f, 0.55f, 1.0f);
        } else {
            renderer.quad(button.x, button.y, button.w, button.h,
                    0.16f, 0.68f, 0.78f, 1.0f);
        }

        String label = buttonLabel(index);
        bodyRenderer.drawCentered(renderer, label,
                button.x + button.w * 0.5f,
                button.y + (button.h - bodyRenderer.getHeight(label) * 0.85f) * 0.5f,
                0.85f,
                1.0f, 1.0f, 1.0f, 1.0f);
    }

    private void drawHelp(Renderer renderer, int w, int h) {
        renderer.quad(0, 0, w, h, 0.0f, 0.0f, 0.0f, 0.72f);

        float panelWidth = 760.0f;
        float panelHeight = 500.0f;
        float px = (w - panelWidth) * 0.5f;
        float py = (h - panelHeight) * 0.5f;

        renderer.quad(px - 2.0f, py - 2.0f, panelWidth + 4.0f, panelHeight + 4.0f,
                1.0f, 1.0f, 1.0f, 1.0f);
        renderer.quad(px, py, panelWidth, panelHeight, 0.08f, 0.18f, 0.22f, 1.0f);

        String title = lang.isChinese() ? "玩法说明" : "HOW TO PLAY";
        bodyRenderer.drawCentered(renderer, title, w * 0.5f, py + 30.0f, 1.2f,
                1.0f, 1.0f, 1.0f, 1.0f);

        renderer.quad(px + 60.0f, py + 110.0f, panelWidth - 120.0f, 2.0f,
                1.0f, 1.0f, 1.0f, 0.5f);

        float lineY = py + 140.0f;
        float lineStep = 60.0f;
        float textScale = 0.75f;

        String header1 = lang.isChinese() ? "主菜单" : "MAIN MENU";
        bodyRenderer.draw(renderer, header1, px + 60.0f, lineY, textScale,
                1.0f, 1.0f, 1.0f, 1.0f);
        lineY += lineStep;

        String[] lines1 = lang.isChinese()
                ? new String[]{"↑ / ↓   切换选项", "回车 / 点击   确认"}
                : new String[]{"UP / DOWN   MOVE SELECTION", "ENTER / CLICK   ACTIVATE"};
        for (String line : lines1) {
            bodyRenderer.draw(renderer, line, px + 100.0f, lineY, textScale,
                    1.0f, 1.0f, 1.0f, 0.92f);
            lineY += lineStep;
        }

        lineY += 20.0f;
        String header2 = lang.isChinese() ? "关卡选择" : "LEVEL SELECT";
        bodyRenderer.draw(renderer, header2, px + 60.0f, lineY, textScale,
                1.0f, 1.0f, 1.0f, 1.0f);
        lineY += lineStep;

        String[] lines2 = lang.isChinese()
                ? new String[]{"左右键   切换栏目", "任务详情中回车或点击按钮开始"}
                : new String[]{"LEFT / RIGHT   SWITCH COLUMN", "PRESS ENTER ON DETAIL TO START"};
        for (String line : lines2) {
            bodyRenderer.draw(renderer, line, px + 100.0f, lineY, textScale,
                    1.0f, 1.0f, 1.0f, 0.92f);
            lineY += lineStep;
        }

        String closeHint = lang.isChinese()
                ? "按 ESC 或回车关闭"
                : "PRESS ESC OR ENTER TO CLOSE";
        bodyRenderer.drawCentered(renderer, closeHint, w * 0.5f,
                py + panelHeight - 70.0f, 0.65f,
                1.0f, 1.0f, 1.0f, 0.85f);
    }

    @Override
    public void exit() {
        titleRenderer.dispose();
        bodyRenderer.dispose();
    }
}
