package gd.rf.kongzhongtitian.BusGame.state.play;

import gd.rf.kongzhongtitian.BusGame.game.BusSimulation;
import gd.rf.kongzhongtitian.BusGame.gfx.Renderer;
import gd.rf.kongzhongtitian.BusGame.gfx.TextRenderer;

/**
 * 左上角时钟与倍速按钮栏。
 * 负责渲染与点击命中检测，倍速状态保存在 BusSimulation 中。
 */
public class ClockAndSpeedBar {

    private static final float CLOCK_TEXT_SCALE = 0.65f;
    private static final float CLOCK_PADDING = 10.0f;
    private static final float CLOCK_MARGIN_X = 16.0f;
    private static final float CLOCK_MARGIN_Y = 16.0f;

    private static final float SPEED_BTN_GAP = 6.0f;
    private static final float SPEED_BTN_PADDING = 10.0f;
    private static final float SPEED_BTN_START_GAP = 12.0f;

    private final TextRenderer hudSmall;

    public ClockAndSpeedBar() {
        this.hudSmall = new TextRenderer(28);
    }

    private float clockBoxWidth() {
        float timeW = hudSmall.getWidth("00:00:00") * CLOCK_TEXT_SCALE;
        return timeW + CLOCK_PADDING * 2.0f;
    }

    private float clockBoxHeight() {
        float textH = hudSmall.getHeight("00:00:00") * CLOCK_TEXT_SCALE;
        return textH + CLOCK_PADDING * 2.0f;
    }

    /**
     * 计算每个倍速按钮的屏幕矩形。索引与 BusSimulation.SPEED_OPTIONS 对应。
     */
    private float[][] speedButtonRects() {
        int count = BusSimulation.SPEED_OPTIONS.length;
        float[][] rects = new float[count][4];
        float startX = CLOCK_MARGIN_X + clockBoxWidth() + SPEED_BTN_START_GAP;
        float y = CLOCK_MARGIN_Y;
        float h = clockBoxHeight();
        float x = startX;
        for (int i = 0; i < count; i++) {
            String label = formatSpeed(BusSimulation.SPEED_OPTIONS[i]);
            float w = hudSmall.getWidth(label) * CLOCK_TEXT_SCALE + SPEED_BTN_PADDING * 2.0f;
            rects[i][0] = x;
            rects[i][1] = y;
            rects[i][2] = w;
            rects[i][3] = h;
            x += w + SPEED_BTN_GAP;
        }
        return rects;
    }

    /**
     * 处理左键点击。命中倍速按钮则切换倍速并返回 true；
     * 命中时钟框也返回 true，避免穿透到地图。
     */
    public boolean handleClick(float mx, float my, BusSimulation simulation) {
        float[][] rects = speedButtonRects();
        for (int i = 0; i < rects.length; i++) {
            if (within(mx, my, rects[i])) {
                simulation.setSpeedIndex(i);
                return true;
            }
        }
        return mx >= CLOCK_MARGIN_X && mx <= CLOCK_MARGIN_X + clockBoxWidth()
                && my >= CLOCK_MARGIN_Y && my <= CLOCK_MARGIN_Y + clockBoxHeight();
    }

    public void render(Renderer r, BusSimulation simulation) {
        float clockW = clockBoxWidth();
        float clockH = clockBoxHeight();
        r.quad(CLOCK_MARGIN_X, CLOCK_MARGIN_Y, clockW, clockH, 0.0f, 0.0f, 0.0f, 0.55f);

        String timeText = simulation.getClock().format();
        float textW = hudSmall.getWidth(timeText) * CLOCK_TEXT_SCALE;
        float textH = hudSmall.getHeight(timeText) * CLOCK_TEXT_SCALE;
        hudSmall.draw(r, timeText,
                CLOCK_MARGIN_X + (clockW - textW) * 0.5f,
                CLOCK_MARGIN_Y + (clockH - textH) * 0.5f,
                CLOCK_TEXT_SCALE, 1.0f, 1.0f, 1.0f, 1.0f);

        float[][] rects = speedButtonRects();
        int active = simulation.getSpeedIndex();
        for (int i = 0; i < rects.length; i++) {
            float[] rect = rects[i];
            String label = formatSpeed(BusSimulation.SPEED_OPTIONS[i]);
            boolean isActive = i == active;

            float bgR;
            float bgG;
            float bgB;
            float bgA;
            if (isActive) {
                bgR = 0.10f;
                bgG = 0.55f;
                bgB = 0.80f;
                bgA = 1.0f;
            } else {
                bgR = 0.0f;
                bgG = 0.0f;
                bgB = 0.0f;
                bgA = 0.55f;
            }
            r.quad(rect[0], rect[1], rect[2], rect[3], bgR, bgG, bgB, bgA);

            float lw = hudSmall.getWidth(label) * CLOCK_TEXT_SCALE;
            float lh = hudSmall.getHeight(label) * CLOCK_TEXT_SCALE;
            float la = isActive ? 1.0f : 0.85f;
            hudSmall.draw(r, label,
                    rect[0] + (rect[2] - lw) * 0.5f,
                    rect[1] + (rect[3] - lh) * 0.5f,
                    CLOCK_TEXT_SCALE, 1.0f, 1.0f, 1.0f, la);
        }
    }

    private static boolean within(float mx, float my, float[] rect) {
        return mx >= rect[0] && mx <= rect[0] + rect[2]
                && my >= rect[1] && my <= rect[1] + rect[3];
    }

    private static String formatSpeed(float s) {
        if (s == (int) s) {
            return (int) s + "x";
        }
        return s + "x";
    }

    public void dispose() {
        hudSmall.dispose();
    }
}
