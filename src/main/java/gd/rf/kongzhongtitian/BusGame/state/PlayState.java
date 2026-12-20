package gd.rf.kongzhongtitian.BusGame.state;

import gd.rf.kongzhongtitian.BusGame.Constants;
import gd.rf.kongzhongtitian.BusGame.Game;
import gd.rf.kongzhongtitian.BusGame.game.BusRoute;
import gd.rf.kongzhongtitian.BusGame.game.BusSimulation;
import gd.rf.kongzhongtitian.BusGame.gfx.Renderer;
import gd.rf.kongzhongtitian.BusGame.gfx.TextRenderer;
import gd.rf.kongzhongtitian.BusGame.input.Input;
import gd.rf.kongzhongtitian.BusGame.state.play.ClockAndSpeedBar;
import gd.rf.kongzhongtitian.BusGame.state.play.DispatchDialog;
import gd.rf.kongzhongtitian.BusGame.state.play.RouteMapRenderer;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_A;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_D;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_S;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_UP;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_W;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT;

/**
 * 游戏场景协调器。
 *
 * 发车交互（本轮修正）：
 * 1) 对着待发车位图标右键 → 直接打开发车配置面板（发给该车）。
 *    不再要求先左键选中，避免「以为对着车右键就行」却打不开的情况。
 * 2) 左键点击待发车位 → 选中该车（金色描边），之后在任意位置右键
 *    也会为这辆选中的车打开发车配置面板；若鼠标同时悬停在另一辆
 *    待发车上，右键优先发给悬停的那辆。
 * 3) 空白处右键且没有选中任何待发车 → 什么都不做。
 * 4) 悬停的待发车位会显示金色描边，提示可右键发车。
 *
 * 其余职责已拆分：
 * - BusSimulation       线路运营模拟（乘客、车辆、积分、加速区）
 * - DispatchDialog      发车配置对话框
 * - RouteMapRenderer    线路图、站点、车辆、乘客、图例、悬停提示、槽位命中检测
 * - ClockAndSpeedBar    时钟与倍速按钮
 *
 * route 为 null 时走内置演示场景（WASD 移动方块）。
 */
public class PlayState extends GameState {

    private static final float PLAYER_SIZE = 48.0f;
    private static final float MOVE_SPEED = 320.0f;

    private static final float MENU_BG_R = 0.21f;
    private static final float MENU_BG_G = 0.85f;
    private static final float MENU_BG_B = 0.91f;

    private final BusRoute route;
    private final BusSimulation simulation;
    private final RouteMapRenderer mapRenderer;
    private final ClockAndSpeedBar clockBar;
    private final DispatchDialog dispatchDialog;

    /** 左键点击选中的待发车位；-1 表示未选中。 */
    private int selectedBusSlot = -1;
    /** 本帧鼠标悬停的待发车位；-1 表示未悬停。 */
    private int hoveredPendingSlot = -1;

    // 演示场景专用
    private TextRenderer demoHud;
    private TextRenderer demoHudSmall;
    private float playerX = Constants.WINDOW_WIDTH * 0.5f;
    private float playerY = Constants.WINDOW_HEIGHT * 0.5f;
    private float time;

    public PlayState(Game game, BusRoute route) {
        super(game);
        this.route = route;
        if (route != null) {
            this.simulation = new BusSimulation(route);
            this.mapRenderer = new RouteMapRenderer();
            this.clockBar = new ClockAndSpeedBar();
            this.dispatchDialog = new DispatchDialog(simulation);
        } else {
            this.simulation = null;
            this.mapRenderer = null;
            this.clockBar = null;
            this.dispatchDialog = null;
            this.demoHud = new TextRenderer(32);
            this.demoHudSmall = new TextRenderer(28);
        }
    }

    public PlayState(Game game) {
        this(game, null);
    }

    @Override
    public void update(float deltaTime) {
        time += deltaTime;
        Input input = game.getInput();

        if (route == null) {
            updateDemo(deltaTime, input);
            return;
        }

        // 已发车的选中车位自动清除选中。
        if (selectedBusSlot >= 0 && !simulation.isBusPending(selectedBusSlot)) {
            selectedBusSlot = -1;
        }

        if (dispatchDialog.isOpen()) {
            hoveredPendingSlot = -1;
            dispatchDialog.update(input);
            return;
        }

        if (input.isKeyPressed(GLFW_KEY_ESCAPE)) {
            game.setState(new MainMenuState(game));
            return;
        }

        float mx = input.getMouseX();
        float my = input.getMouseY();
        hoveredPendingSlot = RouteMapRenderer.hitTestPendingBus(
                simulation, mx, my, Constants.WINDOW_WIDTH, Constants.WINDOW_HEIGHT);

        // 左键：优先倍速按钮；否则更新选中状态（点击空白取消选中）。
        if (input.isMousePressed(GLFW_MOUSE_BUTTON_LEFT)) {
            if (!clockBar.handleClick(mx, my, simulation)) {
                selectedBusSlot = hoveredPendingSlot;
            }
        }

        // 右键：对着待发车直接打开；否则若有选中的待发车，也为它打开。
        if (input.isMousePressed(GLFW_MOUSE_BUTTON_RIGHT)) {
            int target = hoveredPendingSlot;
            if (target < 0 && selectedBusSlot >= 0 && simulation.isBusPending(selectedBusSlot)) {
                target = selectedBusSlot;
            }
            if (target >= 0) {
                dispatchDialog.open(target);
                return;
            }
        }

        if (input.isKeyPressed(GLFW_KEY_UP) || input.isKeyPressed(GLFW_KEY_W)) {
            simulation.changeSpeed(1);
        }
        if (input.isKeyPressed(GLFW_KEY_DOWN) || input.isKeyPressed(GLFW_KEY_S)) {
            simulation.changeSpeed(-1);
        }

        simulation.update(deltaTime);
    }

    private void updateDemo(float deltaTime, Input input) {
        if (input.isKeyPressed(GLFW_KEY_ESCAPE)) {
            game.setState(new MainMenuState(game));
            return;
        }

        float dx = 0.0f;
        float dy = 0.0f;
        if (input.isKeyDown(GLFW_KEY_A) || input.isKeyDown(GLFW_KEY_LEFT)) {
            dx -= 1.0f;
        }
        if (input.isKeyDown(GLFW_KEY_D) || input.isKeyDown(GLFW_KEY_RIGHT)) {
            dx += 1.0f;
        }
        if (input.isKeyDown(GLFW_KEY_W) || input.isKeyDown(GLFW_KEY_UP)) {
            dy -= 1.0f;
        }
        if (input.isKeyDown(GLFW_KEY_S) || input.isKeyDown(GLFW_KEY_DOWN)) {
            dy += 1.0f;
        }

        if (dx != 0.0f && dy != 0.0f) {
            float inverse = (float) (1.0 / Math.sqrt(2.0));
            dx *= inverse;
            dy *= inverse;
        }

        playerX += dx * MOVE_SPEED * deltaTime;
        playerY += dy * MOVE_SPEED * deltaTime;

        float half = PLAYER_SIZE * 0.5f;
        playerX = Math.max(half, Math.min(Constants.WINDOW_WIDTH - half, playerX));
        playerY = Math.max(half, Math.min(Constants.WINDOW_HEIGHT - half, playerY));
    }

    @Override
    public void render(Renderer renderer) {
        int w = renderer.getScreenWidth();
        int h = renderer.getScreenHeight();

        if (route != null) {
            renderer.quad(0, 0, w, h, MENU_BG_R, MENU_BG_G, MENU_BG_B, 1.0f);
            // 金色描边优先给悬停的待发车；没有悬停时用选中状态。
            int highlight = hoveredPendingSlot >= 0 ? hoveredPendingSlot : selectedBusSlot;
            mapRenderer.render(renderer, simulation, game.getInput(),
                    !dispatchDialog.isOpen(), highlight);
            clockBar.render(renderer, simulation);
            if (dispatchDialog.isOpen()) {
                dispatchDialog.render(renderer);
            }
        } else {
            renderDemoScene(renderer, w, h);
        }
    }

    private void renderDemoScene(Renderer renderer, int w, int h) {
        renderer.quad(0, 0, w, h, 0.07f, 0.09f, 0.12f, 1.0f);

        float gridSize = 64.0f;
        for (float x = 0; x < w; x += gridSize) {
            renderer.quad(x, 0, 1.0f, h, 1.0f, 1.0f, 1.0f, 0.035f);
        }
        for (float y = 0; y < h; y += gridSize) {
            renderer.quad(0, y, w, 1.0f, 1.0f, 1.0f, 1.0f, 0.035f);
        }

        float half = PLAYER_SIZE * 0.5f;
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 4.0);

        renderer.quad(playerX - half - 8.0f, playerY - half - 8.0f,
                PLAYER_SIZE + 16.0f, PLAYER_SIZE + 16.0f,
                0.25f, 0.55f, 1.0f, 0.10f + 0.12f * pulse);

        renderer.quad(playerX - half - 2.0f, playerY - half - 2.0f,
                PLAYER_SIZE + 4.0f, PLAYER_SIZE + 4.0f,
                0.60f, 0.85f, 1.0f, 1.0f);

        renderer.quad(playerX - half, playerY - half, PLAYER_SIZE, PLAYER_SIZE,
                0.18f, 0.40f, 0.85f, 1.0f);

        renderer.quad(playerX - half + 8.0f, playerY - half + 8.0f,
                PLAYER_SIZE - 16.0f, PLAYER_SIZE - 16.0f,
                0.55f, 0.80f, 1.0f, 1.0f);

        demoHud.draw(renderer, "DEMO SCENE", 24.0f, 24.0f, 0.8f, 0.50f, 0.62f, 0.80f, 1.0f);
        demoHudSmall.draw(renderer, "WASD OR ARROWS TO MOVE   ESC TO RETURN",
                24.0f, 64.0f, 0.65f, 0.40f, 0.45f, 0.55f, 1.0f);
    }

    @Override
    public void exit() {
        if (mapRenderer != null) {
            mapRenderer.dispose();
        }
        if (clockBar != null) {
            clockBar.dispose();
        }
        if (dispatchDialog != null) {
            dispatchDialog.dispose();
        }
        if (demoHud != null) {
            demoHud.dispose();
            demoHud = null;
        }
        if (demoHudSmall != null) {
            demoHudSmall.dispose();
            demoHudSmall = null;
        }
    }
}
