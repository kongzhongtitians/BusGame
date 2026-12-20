package gd.rf.kongzhongtitian.BusGame.state.play;

import gd.rf.kongzhongtitian.BusGame.Constants;
import gd.rf.kongzhongtitian.BusGame.game.BusRoute;
import gd.rf.kongzhongtitian.BusGame.game.BusSimulation;
import gd.rf.kongzhongtitian.BusGame.gfx.Renderer;
import gd.rf.kongzhongtitian.BusGame.gfx.TextRenderer;
import gd.rf.kongzhongtitian.BusGame.input.Input;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;

/**
 * 发车配置对话框。
 * 由 PlayState 在「右键选中待发车」时打开，targetSlot 记录要发的车位。
 *
 * 快车与区间快车支持上下行各自独立的停靠表：
 * - 顶部「下行停靠 / 上行停靠」两个 Tab 切换当前编辑方向；
 * - 点击站点格子切换该方向是否停靠；
 * - 单向站只能在其服务方向内编辑（DOWN_ONLY 仅下行，UP_ONLY 仅上行）；
 * - 折返站始终停靠，任何方向都不可取消。
 *
 * 全程车与区间车不显示停靠表（全部停靠）。
 * 折返站选择只在区间车与区间快车下出现，候选为双向站。
 */
public class DispatchDialog {

    private static final float DIALOG_W = 960.0f;
    private static final float DIALOG_H = 680.0f;
    private static final float MODE_BTN_W = 200.0f;
    private static final float MODE_BTN_H = 44.0f;
    private static final float MODE_BTN_GAP = 12.0f;
    private static final float STOP_CELL_W = 220.0f;
    private static final float STOP_CELL_H = 40.0f;
    private static final float STOP_CELL_GAP_X = 8.0f;
    private static final float STOP_CELL_GAP_Y = 4.0f;
    private static final int STOP_COLS = 4;

    private static final int DIR_DOWN = 0;
    private static final int DIR_UP = 1;

    private final BusSimulation simulation;
    private final TextRenderer hud;
    private final TextRenderer hudSmall;

    private boolean open = false;
    private int targetSlot = -1;
    private int mode = BusSimulation.MODE_FULL;
    private int terminalIdx = -1;

    /** 下行停靠表。 */
    private boolean[] stopAtDown = null;
    /** 上行停靠表。 */
    private boolean[] stopAtUp = null;
    /** 当前编辑方向：DIR_DOWN 或 DIR_UP。 */
    private int editDirection = DIR_DOWN;

    public DispatchDialog(BusSimulation simulation) {
        this.simulation = simulation;
        this.hud = new TextRenderer(32);
        this.hudSmall = new TextRenderer(28);
    }

    public boolean isOpen() {
        return open;
    }

    public void open(int targetSlot) {
        BusRoute route = simulation.getRoute();
        if (route == null || !simulation.isBusPending(targetSlot)) {
            return;
        }
        this.targetSlot = targetSlot;
        this.open = true;
        this.mode = BusSimulation.MODE_FULL;
        this.editDirection = DIR_DOWN;

        int[] candidates = simulation.getTurnAroundCandidates();
        this.terminalIdx = candidates.length > 0 ? candidates[0] : -1;

        if (stopAtDown == null || stopAtDown.length != route.size()) {
            stopAtDown = new boolean[route.size()];
        }
        if (stopAtUp == null || stopAtUp.length != route.size()) {
            stopAtUp = new boolean[route.size()];
        }
        for (int i = 0; i < stopAtDown.length; i++) {
            stopAtDown[i] = true;
            stopAtUp[i] = true;
        }
    }

    public void close() {
        open = false;
        targetSlot = -1;
    }

    public void update(Input input) {
        if (!open) {
            return;
        }
        BusRoute route = simulation.getRoute();
        if (route == null) {
            close();
            return;
        }
        int w = Constants.WINDOW_WIDTH;
        int h = Constants.WINDOW_HEIGHT;

        if (input.isKeyPressed(GLFW_KEY_ESCAPE)) {
            close();
            return;
        }
        if (input.isKeyPressed(GLFW_KEY_ENTER) || input.isKeyPressed(GLFW_KEY_KP_ENTER)) {
            launchAndClose();
            return;
        }

        if (!input.isMousePressed(GLFW_MOUSE_BUTTON_LEFT)) {
            return;
        }

        float mx = input.getMouseX();
        float my = input.getMouseY();

        // 发车模式按钮
        for (int i = 0; i < 4; i++) {
            float[] rect = modeButtonRect(w, h, i);
            if (within(mx, my, rect)) {
                boolean needsTerminal = i == BusSimulation.MODE_SHORT
                        || i == BusSimulation.MODE_SHORT_EXPRESS;
                if (needsTerminal && simulation.getTurnAroundCandidates().length == 0) {
                    return;
                }
                mode = i;
                if (needsTerminal && terminalIdx < 0
                        && simulation.getTurnAroundCandidates().length > 0) {
                    terminalIdx = simulation.getTurnAroundCandidates()[0];
                }
                return;
            }
        }

        // 折返站左右箭头
        if (mode == BusSimulation.MODE_SHORT || mode == BusSimulation.MODE_SHORT_EXPRESS) {
            float[][] arrows = terminalArrowRects(w, h);
            if (within(mx, my, arrows[0])) {
                cycleTerminal(-1);
                return;
            }
            if (within(mx, my, arrows[1])) {
                cycleTerminal(1);
                return;
            }
        }

        // 快车停靠表：方向 Tab
        if (isExpressMode()) {
            for (int dir = 0; dir < 2; dir++) {
                float[] rect = directionTabRect(w, h, dir);
                if (within(mx, my, rect)) {
                    editDirection = dir;
                    return;
                }
            }
        }

        // 快车停靠表：站点格子
        if (isExpressMode() && stopAtDown != null && stopAtUp != null) {
            float baseY = stopGridBaseY(w, h);
            int effectiveTurn = effectiveTurnIdx(route);
            for (int i = 0; i < route.size(); i++) {
                float[] rect = stopCellRect(w, h, i, baseY);
                if (!within(mx, my, rect)) {
                    continue;
                }
                BusRoute.StationDirection d = route.directionAt(i);
                if (!canEditStop(d)) {
                    return;
                }
                if (i == effectiveTurn) {
                    return;
                }
                if (editDirection == DIR_DOWN) {
                    stopAtDown[i] = !stopAtDown[i];
                } else {
                    stopAtUp[i] = !stopAtUp[i];
                }
                return;
            }
        }

        if (within(mx, my, cancelButtonRect(w, h))) {
            close();
            return;
        }
        if (within(mx, my, launchButtonRect(w, h))) {
            launchAndClose();
        }
    }

    private boolean isExpressMode() {
        return mode == BusSimulation.MODE_EXPRESS
                || mode == BusSimulation.MODE_SHORT_EXPRESS;
    }

    /**
     * 当前编辑方向下该站是否可编辑：
     * - BOTH     两个方向都可编辑；
     * - DOWN_ONLY 只在下行编辑时可编辑；
     * - UP_ONLY  只在上行编辑时可编辑。
     */
    private boolean canEditStop(BusRoute.StationDirection d) {
        if (d == BusRoute.StationDirection.BOTH) {
            return true;
        }
        if (d == BusRoute.StationDirection.DOWN_ONLY) {
            return editDirection == DIR_DOWN;
        }
        return editDirection == DIR_UP;
    }

    /**
     * 当前模式下实际折返站索引：
     * - 快车（无区间）：到线路终点折返，返回 n-1；
     * - 区间快车：返回 terminalIdx；
     * - 其他模式返回 -1（不显示折返标记）。
     */
    private int effectiveTurnIdx(BusRoute route) {
        if (route == null) {
            return -1;
        }
        if (mode == BusSimulation.MODE_EXPRESS) {
            return route.size() - 1;
        }
        if (mode == BusSimulation.MODE_SHORT_EXPRESS) {
            return terminalIdx;
        }
        return -1;
    }

    private void launchAndClose() {
        simulation.launchBusAt(targetSlot, mode, terminalIdx, stopAtDown, stopAtUp);
        close();
    }

    private void cycleTerminal(int dir) {
        int[] candidates = simulation.getTurnAroundCandidates();
        if (candidates.length == 0) {
            return;
        }
        int idx = 0;
        for (int i = 0; i < candidates.length; i++) {
            if (candidates[i] == terminalIdx) {
                idx = i;
                break;
            }
        }
        idx = Math.floorMod(idx + dir, candidates.length);
        terminalIdx = candidates[idx];
    }

    // ---------- 布局 ----------

    private static float dialogX(int w) {
        return (w - DIALOG_W) * 0.5f;
    }

    private static float dialogY(int h) {
        return (h - DIALOG_H) * 0.5f;
    }

    private static float[] modeButtonRect(int w, int h, int index) {
        float totalW = 4 * MODE_BTN_W + 3 * MODE_BTN_GAP;
        float startX = dialogX(w) + (DIALOG_W - totalW) * 0.5f;
        float y = dialogY(h) + 65.0f;
        float x = startX + index * (MODE_BTN_W + MODE_BTN_GAP);
        return new float[]{x, y, MODE_BTN_W, MODE_BTN_H};
    }

    private static float[][] terminalArrowRects(int w, int h) {
        float btnW = 48.0f;
        float btnH = 48.0f;
        float centerY = dialogY(h) + 120.0f + 16.0f;
        float leftX = dialogX(w) + DIALOG_W * 0.5f - 220.0f;
        float rightX = dialogX(w) + DIALOG_W * 0.5f + 220.0f - btnW;
        return new float[][]{
            {leftX, centerY, btnW, btnH},
            {rightX, centerY, btnW, btnH}
        };
    }

    private float stopGridTitleY(int h) {
        if (mode == BusSimulation.MODE_SHORT_EXPRESS) {
            return dialogY(h) + 200.0f;
        }
        return dialogY(h) + 145.0f;
    }

    private float stopGridBaseY(int w, int h) {
        if (mode == BusSimulation.MODE_SHORT_EXPRESS) {
            return dialogY(h) + 240.0f;
        }
        return dialogY(h) + 180.0f;
    }

    private float[] directionTabRect(int w, int h, int index) {
        float tabW = 110.0f;
        float tabH = 30.0f;
        float gap = 6.0f;
        float rightEdge = dialogX(w) + DIALOG_W - 30.0f;
        float startX = rightEdge - tabW * 2 - gap;
        float y = stopGridTitleY(h) - 4.0f;
        float x = startX + index * (tabW + gap);
        return new float[]{x, y, tabW, tabH};
    }

    private static float[] stopCellRect(int w, int h, int index, float baseY) {
        int col = index % STOP_COLS;
        int row = index / STOP_COLS;
        float totalW = STOP_COLS * STOP_CELL_W + (STOP_COLS - 1) * STOP_CELL_GAP_X;
        float startX = dialogX(w) + (DIALOG_W - totalW) * 0.5f;
        float x = startX + col * (STOP_CELL_W + STOP_CELL_GAP_X);
        float y = baseY + row * (STOP_CELL_H + STOP_CELL_GAP_Y);
        return new float[]{x, y, STOP_CELL_W, STOP_CELL_H};
    }

    private static float[] cancelButtonRect(int w, int h) {
        float bw = 200.0f;
        float bh = 52.0f;
        float y = dialogY(h) + DIALOG_H - 70.0f;
        float x = dialogX(w) + DIALOG_W * 0.5f - bw - 20.0f;
        return new float[]{x, y, bw, bh};
    }

    private static float[] launchButtonRect(int w, int h) {
        float bw = 200.0f;
        float bh = 52.0f;
        float y = dialogY(h) + DIALOG_H - 70.0f;
        float x = dialogX(w) + DIALOG_W * 0.5f + 20.0f;
        return new float[]{x, y, bw, bh};
    }

    // ---------- 渲染 ----------

    public void render(Renderer r) {
        if (!open) {
            return;
        }
        int w = r.getScreenWidth();
        int h = r.getScreenHeight();

        r.quad(0, 0, w, h, 0.0f, 0.0f, 0.0f, 0.65f);

        float px = dialogX(w);
        float py = dialogY(h);

        r.quad(px - 2.0f, py - 2.0f, DIALOG_W + 4.0f, DIALOG_H + 4.0f,
                1.0f, 1.0f, 1.0f, 1.0f);
        r.quad(px, py, DIALOG_W, DIALOG_H, 0.07f, 0.13f, 0.20f, 1.0f);

        String titleText = targetSlot >= 0
                ? "发车配置  （车位 " + (targetSlot + 1) + "）"
                : "发车配置";
        hud.drawCentered(r, titleText, px + DIALOG_W * 0.5f, py + 15.0f, 0.75f,
                1.0f, 1.0f, 1.0f, 1.0f);

        drawModeButtons(r, w, h);

        BusRoute route = simulation.getRoute();
        if (mode == BusSimulation.MODE_FULL) {
            hudSmall.drawCentered(r,
                    "下行全程，到终点（" + route.stations[route.size() - 1] + "）折返上行，回到起点停场。",
                    px + DIALOG_W * 0.5f, py + 200.0f, 0.6f, 0.85f, 0.92f, 1.0f, 1.0f);
        } else if (mode == BusSimulation.MODE_SHORT || mode == BusSimulation.MODE_SHORT_EXPRESS) {
            drawTerminalSelector(r, w, h, route);
        }

        if (isExpressMode()) {
            drawDirectionTabs(r, w, h);
            drawStopGrid(r, w, h, route);
        }

        drawBottomButtons(r, w, h);
    }

    private void drawModeButtons(Renderer r, int w, int h) {
        String[] labels = {"全程车", "区间车", "快车", "区间快车"};
        int[] modes = {
            BusSimulation.MODE_FULL,
            BusSimulation.MODE_SHORT,
            BusSimulation.MODE_EXPRESS,
            BusSimulation.MODE_SHORT_EXPRESS
        };
        int candidateCount = simulation.getTurnAroundCandidates().length;
        for (int i = 0; i < labels.length; i++) {
            float[] rect = modeButtonRect(w, h, i);
            boolean active = modes[i] == mode;
            boolean disabled = (modes[i] == BusSimulation.MODE_SHORT
                    || modes[i] == BusSimulation.MODE_SHORT_EXPRESS) && candidateCount == 0;

            float bgR;
            float bgG;
            float bgB;
            float bgA;
            if (disabled) {
                bgR = 0.12f;
                bgG = 0.14f;
                bgB = 0.18f;
                bgA = 0.7f;
            } else if (active) {
                bgR = 0.20f;
                bgG = 0.58f;
                bgB = 0.85f;
                bgA = 1.0f;
            } else {
                bgR = 0.15f;
                bgG = 0.22f;
                bgB = 0.30f;
                bgA = 1.0f;
            }
            r.quad(rect[0], rect[1], rect[2], rect[3], bgR, bgG, bgB, bgA);

            float scale = 0.6f;
            float textH = hudSmall.getHeight(labels[i]) * scale;
            float textColor = disabled ? 0.55f : 1.0f;
            hudSmall.drawCentered(r, labels[i], rect[0] + rect[2] * 0.5f,
                    rect[1] + (rect[3] - textH) * 0.5f, scale,
                    textColor, textColor, textColor, 1.0f);
        }
    }

    private void drawTerminalSelector(Renderer r, int w, int h, BusRoute route) {
        float px = dialogX(w);
        float py = dialogY(h);

        hudSmall.draw(r, "折返站（仅双向站可选）：",
                px + DIALOG_W * 0.5f - 340.0f, py + 120.0f,
                0.55f, 0.85f, 0.92f, 1.0f, 1.0f);

        String stationName = (terminalIdx >= 0 && terminalIdx < route.size())
                ? route.stations[terminalIdx]
                : "—";
        hudSmall.drawCentered(r, stationName, px + DIALOG_W * 0.5f, py + 132.0f,
                0.7f, 1.0f, 1.0f, 0.7f, 1.0f);

        float[][] arrows = terminalArrowRects(w, h);
        for (int i = 0; i < 2; i++) {
            r.quad(arrows[i][0], arrows[i][1], arrows[i][2], arrows[i][3],
                    0.20f, 0.42f, 0.55f, 1.0f);
            String arrow = i == 0 ? "<" : ">";
            float scale = 0.85f;
            float textH = hudSmall.getHeight(arrow) * scale;
            hudSmall.drawCentered(r, arrow, arrows[i][0] + arrows[i][2] * 0.5f,
                    arrows[i][1] + (arrows[i][3] - textH) * 0.5f, scale,
                    1.0f, 1.0f, 1.0f, 1.0f);
        }
    }

    private void drawDirectionTabs(Renderer r, int w, int h) {
        float titleY = stopGridTitleY(h);
        hudSmall.draw(r, "点击站点切换停靠状态（单向站只在对应方向可编辑）：",
                dialogX(w) + 30.0f, titleY, 0.5f,
                0.85f, 0.92f, 1.0f, 1.0f);

        String[] labels = {"下行停靠", "上行停靠"};
        for (int dir = 0; dir < 2; dir++) {
            float[] rect = directionTabRect(w, h, dir);
            boolean active = editDirection == dir;
            float bgR;
            float bgG;
            float bgB;
            if (active) {
                bgR = 0.20f;
                bgG = 0.58f;
                bgB = 0.85f;
            } else {
                bgR = 0.15f;
                bgG = 0.22f;
                bgB = 0.30f;
            }
            r.quad(rect[0], rect[1], rect[2], rect[3], bgR, bgG, bgB, 1.0f);
            float scale = 0.5f;
            float textH = hudSmall.getHeight(labels[dir]) * scale;
            float textColor = active ? 1.0f : 0.8f;
            hudSmall.drawCentered(r, labels[dir], rect[0] + rect[2] * 0.5f,
                    rect[1] + (rect[3] - textH) * 0.5f, scale,
                    textColor, textColor, textColor, 1.0f);
        }
    }

    private void drawStopGrid(Renderer r, int w, int h, BusRoute route) {
        float baseY = stopGridBaseY(w, h);
        int effectiveTurn = effectiveTurnIdx(route);
        for (int i = 0; i < route.size(); i++) {
            float[] rect = stopCellRect(w, h, i, baseY);
            BusRoute.StationDirection d = route.directionAt(i);
            boolean editable = canEditStop(d);
            boolean isTerminal = (i == effectiveTurn);
            boolean selectedThisDir = (editDirection == DIR_DOWN)
                    ? (stopAtDown != null && i < stopAtDown.length && stopAtDown[i])
                    : (stopAtUp != null && i < stopAtUp.length && stopAtUp[i]);

            float bgR;
            float bgG;
            float bgB;
            if (!editable) {
                // 当前编辑方向该站不可编辑：灰暗显示
                bgR = 0.18f;
                bgG = 0.20f;
                bgB = 0.24f;
            } else if (isTerminal) {
                bgR = 0.55f;
                bgG = 0.40f;
                bgB = 0.15f;
            } else if (selectedThisDir) {
                bgR = 0.20f;
                bgG = 0.55f;
                bgB = 0.80f;
            } else {
                bgR = 0.35f;
                bgG = 0.15f;
                bgB = 0.15f;
            }
            r.quad(rect[0], rect[1], rect[2], rect[3], bgR, bgG, bgB, 1.0f);

            String text = (i + 1) + "." + route.stations[i];
            if (d == BusRoute.StationDirection.DOWN_ONLY) {
                text = text + "（仅下行）";
            } else if (d == BusRoute.StationDirection.UP_ONLY) {
                text = text + "（仅上行）";
            } else if (isTerminal) {
                text = text + "（折返）";
            }

            float scale = 0.4f;
            float textH = hudSmall.getHeight(text) * scale;
            float textColor = editable ? 1.0f : 0.55f;
            hudSmall.draw(r, text, rect[0] + 6.0f,
                    rect[1] + (rect[3] - textH) * 0.5f, scale,
                    textColor, textColor, textColor, 1.0f);
        }
    }

    private void drawBottomButtons(Renderer r, int w, int h) {
        float[] cancel = cancelButtonRect(w, h);
        r.quad(cancel[0], cancel[1], cancel[2], cancel[3], 0.35f, 0.20f, 0.20f, 1.0f);
        float scale = 0.7f;
        float textH = hudSmall.getHeight("取消") * scale;
        hudSmall.drawCentered(r, "取消", cancel[0] + cancel[2] * 0.5f,
                cancel[1] + (cancel[3] - textH) * 0.5f, scale,
                1.0f, 1.0f, 1.0f, 1.0f);

        float[] launch = launchButtonRect(w, h);
        r.quad(launch[0], launch[1], launch[2], launch[3], 0.20f, 0.65f, 0.40f, 1.0f);
        float textH2 = hudSmall.getHeight("发车") * scale;
        hudSmall.drawCentered(r, "发车", launch[0] + launch[2] * 0.5f,
                launch[1] + (launch[3] - textH2) * 0.5f, scale,
                1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static boolean within(float mx, float my, float[] rect) {
        return mx >= rect[0] && mx <= rect[0] + rect[2]
                && my >= rect[1] && my <= rect[1] + rect[3];
    }

    public void dispose() {
        hud.dispose();
        hudSmall.dispose();
    }
}
