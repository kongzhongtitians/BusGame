package gd.rf.kongzhongtitian.BusGame.state;

import gd.rf.kongzhongtitian.BusGame.Constants;
import gd.rf.kongzhongtitian.BusGame.Game;
import gd.rf.kongzhongtitian.BusGame.Lang;
import gd.rf.kongzhongtitian.BusGame.game.BusRoute;
import gd.rf.kongzhongtitian.BusGame.game.RouteFactory;
import gd.rf.kongzhongtitian.BusGame.gfx.Renderer;
import gd.rf.kongzhongtitian.BusGame.gfx.TextRenderer;
import gd.rf.kongzhongtitian.BusGame.input.Input;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_A;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_D;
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
 * 关卡选择页面：从左往右四个栏目 —— 城市 / 线路 / 任务 / 任务详情。
 * 任务里带 routeId 的会在线路图中显示对应线路。
 */
public class LevelSelectState extends GameState {

    private static final float BG_R = 0.21f;
    private static final float BG_G = 0.85f;
    private static final float BG_B = 0.91f;

    private static final float MARGIN_X = 40.0f;
    private static final float MARGIN_TOP = 130.0f;
    private static final float MARGIN_BOTTOM = 100.0f;
    private static final float COL_GAP = 16.0f;

    private static final float HEADER_H = 52.0f;
    private static final float ITEM_H = 46.0f;
    private static final float ITEM_GAP = 6.0f;
    private static final float LIST_PAD = 8.0f;

    private static final float COL0_WIDTH = 200.0f;
    private static final float COL1_WIDTH = 200.0f;
    private static final float COL2_WIDTH = 260.0f;

    private static final float START_BTN_WIDTH = 260.0f;
    private static final float START_BTN_HEIGHT = 56.0f;
    private static final float START_BTN_BOTTOM = 24.0f;

    private final Lang lang;
    private final TextRenderer titleRenderer;
    private final TextRenderer bodyRenderer;

    private final City[] cities;
    private int selectedCity;
    private int selectedLine;
    private int selectedMission;
    private int focusedColumn;

    // ---------- 数据模型 ----------

    private static final class Mission {
        final String zh;
        final String en;
        final String descZh;
        final String descEn;
        final String routeId;

        Mission(String zh, String en, String descZh, String descEn) {
            this(zh, en, descZh, descEn, null);
        }

        Mission(String zh, String en, String descZh, String descEn, String routeId) {
            this.zh = zh;
            this.en = en;
            this.descZh = descZh;
            this.descEn = descEn;
            this.routeId = routeId;
        }

        String name(Lang lang) {
            return lang.isChinese() ? zh : en;
        }

        String desc(Lang lang) {
            return lang.isChinese() ? descZh : descEn;
        }
    }

    private static final class Line {
        final String zh;
        final String en;
        final Mission[] missions;

        Line(String zh, String en, Mission[] missions) {
            this.zh = zh;
            this.en = en;
            this.missions = missions;
        }

        String name(Lang lang) {
            return lang.isChinese() ? zh : en;
        }
    }

    private static final class City {
        final String zh;
        final String en;
        final Line[] lines;

        City(String zh, String en, Line[] lines) {
            this.zh = zh;
            this.en = en;
            this.lines = lines;
        }

        String name(Lang lang) {
            return lang.isChinese() ? zh : en;
        }
    }

    public LevelSelectState(Game game, Lang lang) {
        super(game);
        this.lang = lang;
        this.titleRenderer = new TextRenderer(96);
        this.bodyRenderer = new TextRenderer(40);
        this.cities = buildCities();
    }

    private static City[] buildCities() {
        return new City[]{
            new City("北京", "BEIJING", new Line[]{
                new Line("特8路", "LINE T8", new Mission[]{
                    new Mission("环路挑战", "RING ROAD RUN",
                            "沿三环路跑完一圈，别忘了在每一个站点停靠。",
                            "Drive one full loop of the ring road and stop at every station."),
                }),
            }),
            new City("宁波", "NINGBO", new Line[]{
                new Line("310路", "LINE 310", new Mission[]{
                    new Mission("随机客流", "RANDOM PASSENGERS",
                            "每站上车的乘客数和他们要去的地点都是随机的。",
                            "At every stop, both the number of boarding passengers and their destinations are random.",
                            "310"),
                }),
            }),
        };
    }

    private Line[] currentLines() {
        return cities[selectedCity].lines;
    }

    private Mission[] currentMissions() {
        return currentLines()[selectedLine].missions;
    }

    private void selectCity(int index) {
        if (index < 0 || index >= cities.length || index == selectedCity) {
            return;
        }
        selectedCity = index;
        selectedLine = 0;
        selectedMission = 0;
    }

    private void selectLine(int index) {
        if (index < 0 || index >= currentLines().length || index == selectedLine) {
            return;
        }
        selectedLine = index;
        selectedMission = 0;
    }

    private void selectMission(int index) {
        if (index < 0 || index >= currentMissions().length) {
            return;
        }
        selectedMission = index;
    }

    private void startSelectedMission() {
        Mission mission = currentMissions()[selectedMission];
        BusRoute route = RouteFactory.create(mission.routeId);
        game.setState(new PlayState(game, route));
    }

    // ---------- 更新 ----------

    @Override
    public void update(float deltaTime) {
        Input input = game.getInput();
        Renderer renderer = game.getRenderer();
        int screenW = renderer != null ? renderer.getScreenWidth() : Constants.WINDOW_WIDTH;
        int screenH = renderer != null ? renderer.getScreenHeight() : Constants.WINDOW_HEIGHT;

        float[] colX = computeColumnXs(screenW);
        float panelY = MARGIN_TOP;
        float panelH = screenH - MARGIN_TOP - MARGIN_BOTTOM;
        float[] startBtn = computeStartButtonRect(colX, panelH);

        float mx = input.getMouseX();
        float my = input.getMouseY();

        if (input.isMousePressed(GLFW_MOUSE_BUTTON_LEFT)) {
            if (hoverStart(mx, my, startBtn)) {
                startSelectedMission();
                return;
            }
            if (within(mx, my, colX[0], panelY, getColumnWidth(0, screenW), panelH)) {
                focusedColumn = 0;
                int idx = hitItem(my, panelY, cities.length);
                if (idx >= 0) {
                    selectCity(idx);
                }
                return;
            }
            if (within(mx, my, colX[1], panelY, getColumnWidth(1, screenW), panelH)) {
                focusedColumn = 1;
                int idx = hitItem(my, panelY, currentLines().length);
                if (idx >= 0) {
                    selectLine(idx);
                }
                return;
            }
            if (within(mx, my, colX[2], panelY, getColumnWidth(2, screenW), panelH)) {
                focusedColumn = 2;
                int idx = hitItem(my, panelY, currentMissions().length);
                if (idx >= 0) {
                    selectMission(idx);
                }
                return;
            }
            if (within(mx, my, colX[3], panelY, getColumnWidth(3, screenW), panelH)) {
                focusedColumn = 3;
                return;
            }
        }

        if (input.isKeyPressed(GLFW_KEY_ESCAPE)) {
            game.setState(new MainMenuState(game));
            return;
        }
        if (input.isKeyPressed(GLFW_KEY_LEFT) || input.isKeyPressed(GLFW_KEY_A)) {
            focusedColumn = Math.max(0, focusedColumn - 1);
        }
        if (input.isKeyPressed(GLFW_KEY_RIGHT) || input.isKeyPressed(GLFW_KEY_D)) {
            focusedColumn = Math.min(3, focusedColumn + 1);
        }
        if (input.isKeyPressed(GLFW_KEY_UP) || input.isKeyPressed(GLFW_KEY_W)) {
            stepSelection(-1);
        }
        if (input.isKeyPressed(GLFW_KEY_DOWN) || input.isKeyPressed(GLFW_KEY_S)) {
            stepSelection(1);
        }
        if (input.isKeyPressed(GLFW_KEY_ENTER) || input.isKeyPressed(GLFW_KEY_KP_ENTER)) {
            if (focusedColumn == 3) {
                startSelectedMission();
            } else {
                focusedColumn++;
            }
        }
    }

    private void stepSelection(int dir) {
        switch (focusedColumn) {
            case 0:
                selectCity((selectedCity + dir + cities.length) % cities.length);
                break;
            case 1: {
                int n = currentLines().length;
                selectLine((selectedLine + dir + n) % n);
                break;
            }
            case 2: {
                int n = currentMissions().length;
                selectMission((selectedMission + dir + n) % n);
                break;
            }
            default:
                break;
        }
    }

    private int hitItem(float mouseY, float panelY, int count) {
        float listY = panelY + HEADER_H + LIST_PAD;
        for (int i = 0; i < count; i++) {
            float iy = listY + i * (ITEM_H + ITEM_GAP);
            if (mouseY >= iy && mouseY <= iy + ITEM_H) {
                return i;
            }
        }
        return -1;
    }

    private static boolean within(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static boolean hoverStart(float mx, float my, float[] btn) {
        return mx >= btn[0] && mx <= btn[0] + START_BTN_WIDTH
                && my >= btn[1] && my <= btn[1] + START_BTN_HEIGHT;
    }

    // ---------- 布局 ----------

    private static float[] computeColumnXs(int screenWidth) {
        float totalUsed = MARGIN_X * 2 + COL0_WIDTH + COL1_WIDTH + COL2_WIDTH + COL_GAP * 3;
        float col3Width = screenWidth - totalUsed;
        if (col3Width < 200.0f) {
            col3Width = 200.0f;
        }
        float[] xs = new float[4];
        xs[0] = MARGIN_X;
        xs[1] = xs[0] + COL0_WIDTH + COL_GAP;
        xs[2] = xs[1] + COL1_WIDTH + COL_GAP;
        xs[3] = xs[2] + COL2_WIDTH + COL_GAP;
        return xs;
    }

    private static float getColumnWidth(int index, int screenWidth) {
        switch (index) {
            case 0:
                return COL0_WIDTH;
            case 1:
                return COL1_WIDTH;
            case 2:
                return COL2_WIDTH;
            case 3:
            default: {
                float totalUsed = MARGIN_X * 2 + COL0_WIDTH + COL1_WIDTH + COL2_WIDTH + COL_GAP * 3;
                float w = screenWidth - totalUsed;
                return Math.max(w, 200.0f);
            }
        }
    }

    private static float[] computeStartButtonRect(float[] colX, float panelH) {
        float detailX = colX[3];
        float detailW = getColumnWidth(3, Constants.WINDOW_WIDTH);
        float btnX = detailX + (detailW - START_BTN_WIDTH) * 0.5f;
        float btnY = MARGIN_TOP + panelH - START_BTN_HEIGHT - START_BTN_BOTTOM;
        return new float[]{btnX, btnY};
    }

    // ---------- 渲染 ----------

    @Override
    public void render(Renderer renderer) {
        int screenW = renderer.getScreenWidth();
        int screenH = renderer.getScreenHeight();
        float centerX = screenW * 0.5f;

        renderer.quad(0, 0, screenW, screenH, BG_R, BG_G, BG_B, 1.0f);

        String title = lang.isChinese() ? "选择关卡" : "SELECT LEVEL";
        titleRenderer.drawCentered(renderer, title, centerX, 20.0f, 0.5f, 1, 1, 1, 1);

        float[] colX = computeColumnXs(screenW);
        float panelY = MARGIN_TOP;
        float panelH = screenH - MARGIN_TOP - MARGIN_BOTTOM;

        drawListColumn(renderer, colX[0], panelY, getColumnWidth(0, screenW), panelH, 0,
                lang.isChinese() ? "城市" : "CITY", cityNames(), selectedCity);
        drawListColumn(renderer, colX[1], panelY, getColumnWidth(1, screenW), panelH, 1,
                lang.isChinese() ? "线路" : "LINE", lineNames(), selectedLine);
        drawListColumn(renderer, colX[2], panelY, getColumnWidth(2, screenW), panelH, 2,
                lang.isChinese() ? "任务" : "MISSION", missionNames(), selectedMission);
        drawDetailColumn(renderer, colX[3], panelY, getColumnWidth(3, screenW), panelH);

        String hint = lang.isChinese()
                ? "← → 切换栏目    ↑ ↓ 选择   回车确认   ESC 返回"
                : "LEFT / RIGHT  COLUMN   UP / DOWN  SELECT   ENTER  CONFIRM   ESC  BACK";
        bodyRenderer.drawCentered(renderer, hint, centerX, screenH - 60.0f, 0.55f,
                1, 1, 1, 0.9f);
    }

    private String[] cityNames() {
        String[] out = new String[cities.length];
        for (int i = 0; i < cities.length; i++) {
            out[i] = cities[i].name(lang);
        }
        return out;
    }

    private String[] lineNames() {
        Line[] lines = currentLines();
        String[] out = new String[lines.length];
        for (int i = 0; i < lines.length; i++) {
            out[i] = lines[i].name(lang);
        }
        return out;
    }

    private String[] missionNames() {
        Mission[] missions = currentMissions();
        String[] out = new String[missions.length];
        for (int i = 0; i < missions.length; i++) {
            out[i] = missions[i].name(lang);
        }
        return out;
    }

    private void drawPanel(Renderer r, float x, float y, float w, float h, boolean focused) {
        if (focused) {
            r.quad(x - 2.0f, y - 2.0f, w + 4.0f, h + 4.0f, 1.0f, 1.0f, 1.0f, 0.95f);
        } else {
            r.quad(x - 2.0f, y - 2.0f, w + 4.0f, h + 4.0f, 1.0f, 1.0f, 1.0f, 0.35f);
        }
        r.quad(x, y, w, h, 0.05f, 0.13f, 0.16f, focused ? 0.95f : 0.85f);
    }

    private void drawHeader(Renderer r, float x, float y, float w, String text) {
        r.quad(x, y, w, HEADER_H, 1.0f, 1.0f, 1.0f, 0.12f);
        float scale = 0.7f;
        float th = bodyRenderer.getHeight(text) * scale;
        bodyRenderer.drawCentered(r, text, x + w * 0.5f, y + (HEADER_H - th) * 0.5f,
                scale, 1, 1, 1, 1);
    }

    private void drawListColumn(Renderer r, float x, float y, float w, float h, int columnIndex,
                                String header, String[] items, int selected) {
        boolean focused = focusedColumn == columnIndex;
        drawPanel(r, x, y, w, h, focused);
        drawHeader(r, x, y, w, header);

        float itemY = y + HEADER_H + LIST_PAD;
        float itemW = w - LIST_PAD * 2;
        for (int i = 0; i < items.length; i++) {
            float iy = itemY + i * (ITEM_H + ITEM_GAP);
            if (iy + ITEM_H > y + h) {
                break;
            }
            boolean active = i == selected;
            drawItem(r, x + LIST_PAD, iy, itemW, ITEM_H, items[i], active, focused && active);
        }
    }

    private void drawItem(Renderer r, float x, float y, float w, float h, String text,
                          boolean selected, boolean focused) {
        if (selected) {
            float fr = focused ? 0.13f : 0.10f;
            float fg = focused ? 0.42f : 0.30f;
            float fb = focused ? 0.55f : 0.40f;
            r.quad(x, y, w, h, fr, fg, fb, 1.0f);
        } else {
            r.quad(x, y, w, h, 1.0f, 1.0f, 1.0f, 0.04f);
        }
        float scale = 0.6f;
        float th = bodyRenderer.getHeight(text) * scale;
        bodyRenderer.drawCentered(r, text, x + w * 0.5f, y + (h - th) * 0.5f,
                scale, 1, 1, 1, selected ? 1.0f : 0.85f);
    }

    private void drawDetailColumn(Renderer r, float x, float y, float w, float h) {
        boolean focused = focusedColumn == 3;
        drawPanel(r, x, y, w, h, focused);
        drawHeader(r, x, y, w, lang.isChinese() ? "任务详情" : "DETAIL");

        Mission mission = currentMissions()[selectedMission];

        float contentX = x + LIST_PAD + 8.0f;
        float contentY = y + HEADER_H + 24.0f;
        float contentW = w - (LIST_PAD + 8.0f) * 2.0f;

        String name = mission.name(lang);
        float nameScale = 0.8f;
        bodyRenderer.draw(r, name, contentX, contentY, nameScale, 1, 1, 1, 1);
        contentY += bodyRenderer.getHeight(name) * nameScale + 12.0f;

        r.quad(contentX, contentY, contentW, 1.0f, 1, 1, 1, 0.35f);
        contentY += 20.0f;

        float descScale = 0.6f;
        float lineHeight = bodyRenderer.getHeight("A") * descScale + 6.0f;
        drawWrapped(r, mission.desc(lang), contentX, contentY, contentW, lineHeight, descScale);

        if (mission.routeId != null) {
            BusRoute route = RouteFactory.create(mission.routeId);
            if (route != null) {
                String info = lang.isChinese()
                        ? route.name + "  共 " + route.size() + " 站  全长 " + formatDistance(route.totalDistance())
                        : route.name + "  " + route.size() + " STOPS  " + formatDistance(route.totalDistance());
                float infoScale = 0.55f;
                float iy = contentY + lineHeight * 3.0f;
                bodyRenderer.draw(r, info, contentX, iy, infoScale, 0.7f, 0.9f, 1.0f, 1.0f);
            }
        }

        float btnX = x + (w - START_BTN_WIDTH) * 0.5f;
        float btnY = y + h - START_BTN_HEIGHT - START_BTN_BOTTOM;

        Input input = game.getInput();
        float mx = input.getMouseX();
        float my = input.getMouseY();
        boolean hover = hoverStart(mx, my, new float[]{btnX, btnY});

        float fillR = hover ? 0.32f : 0.18f;
        float fillG = hover ? 0.78f : 0.55f;
        float fillB = hover ? 0.58f : 0.40f;
        float borderAlpha = hover ? 1.0f : 0.85f;

        r.quad(btnX - 2.0f, btnY - 2.0f, START_BTN_WIDTH + 4.0f, START_BTN_HEIGHT + 4.0f,
                1, 1, 1, borderAlpha);
        r.quad(btnX, btnY, START_BTN_WIDTH, START_BTN_HEIGHT, fillR, fillG, fillB, 1.0f);

        String btnText = lang.isChinese() ? "开始游戏" : "START GAME";
        float btnScale = 0.7f;
        float btnTextH = bodyRenderer.getHeight(btnText) * btnScale;
        bodyRenderer.drawCentered(r, btnText, btnX + START_BTN_WIDTH * 0.5f,
                btnY + (START_BTN_HEIGHT - btnTextH) * 0.5f, btnScale, 1, 1, 1, 1);
    }

    private float drawWrapped(Renderer r, String text, float x, float y, float maxWidth,
                              float lineHeight, float scale) {
        if (text == null || text.isEmpty()) {
            return y;
        }
        float fullWidth = bodyRenderer.getWidth(text) * scale;
        if (fullWidth <= maxWidth) {
            bodyRenderer.draw(r, text, x, y, scale, 1, 1, 1, 1);
            return y + lineHeight;
        }

        StringBuilder line = new StringBuilder();
        float cy = y;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            String candidate = line.toString() + ch;
            if (line.length() > 0 && bodyRenderer.getWidth(candidate) * scale > maxWidth) {
                bodyRenderer.draw(r, line.toString(), x, cy, scale, 1, 1, 1, 1);
                cy += lineHeight;
                line.setLength(0);
            }
            line.append(ch);
        }
        if (line.length() > 0) {
            bodyRenderer.draw(r, line.toString(), x, cy, scale, 1, 1, 1, 1);
            cy += lineHeight;
        }
        return cy;
    }

    private static String formatDistance(float meters) {
        if (meters >= 1000f) {
            return String.format("%.2f KM", meters / 1000f);
        }
        return String.format("%.0f M", meters);
    }

    @Override
    public void exit() {
        titleRenderer.dispose();
        bodyRenderer.dispose();
    }
}