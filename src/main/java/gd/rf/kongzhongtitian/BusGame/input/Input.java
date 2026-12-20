package gd.rf.kongzhongtitian.BusGame.input;

import java.util.Arrays;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_LAST;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LAST;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;
import static org.lwjgl.glfw.GLFW.GLFW_RELEASE;
import static org.lwjgl.glfw.GLFW.glfwSetCursorPosCallback;
import static org.lwjgl.glfw.GLFW.glfwSetKeyCallback;
import static org.lwjgl.glfw.GLFW.glfwSetMouseButtonCallback;

/**
 * 输入管理器。
 *
 * 事件模型：
 * - GLFW 回调中把按下事件记到 pendingKeyPresses / pendingButtonPresses；
 * - 每个逻辑 tick 开始前（beginTick）把 pending 合并（OR）到 justPressed，再清空 pending；
 * - isKeyPressed / isMousePressed 从 justPressed 读取一次就清除。
 *
 * 修复「关闭垂直同步后帧数飙到 2000+ 但所有按钮间歇性失灵」：
 * 旧实现把 beginFrame 挂在渲染帧上，每个渲染帧都会用 pending 覆盖 justPressed。
 * 关闭垂直同步后渲染帧率远高于 100Hz 逻辑频率，一个渲染帧内往往一个逻辑 tick 都不执行，
 * justPressed 里的按下事件还没被任何 update 读到，就被下一帧的 beginFrame 覆盖成空，
 * 于是绝大多数点击被丢弃，按钮表现为间歇性失灵。
 *
 * 现在把「合并 pending」下沉到 beginTick，只在逻辑 tick 里发生，并采用 OR 合并
 * 保留尚未被消费的事件：高帧率下即使连续多个渲染帧没有逻辑 tick，点击也不会丢。
 * 另外新增 clearEvents，状态切换时清空残留事件，避免按键被带入新状态造成幽灵触发。
 */
public class Input {

    private final boolean[] keys = new boolean[GLFW_KEY_LAST + 1];
    private final boolean[] prevKeys = new boolean[GLFW_KEY_LAST + 1];
    private final boolean[] buttons = new boolean[GLFW_MOUSE_BUTTON_LAST + 1];
    private final boolean[] prevButtons = new boolean[GLFW_MOUSE_BUTTON_LAST + 1];

    private final boolean[] pendingKeyPresses = new boolean[GLFW_KEY_LAST + 1];
    private final boolean[] pendingButtonPresses = new boolean[GLFW_MOUSE_BUTTON_LAST + 1];

    private final boolean[] justPressedKeys = new boolean[GLFW_KEY_LAST + 1];
    private final boolean[] justPressedButtons = new boolean[GLFW_MOUSE_BUTTON_LAST + 1];

    private double rawMouseX;
    private double rawMouseY;
    private float scaleX = 1.0f;
    private float scaleY = 1.0f;

    public Input(long window) {
        glfwSetKeyCallback(window, (handle, key, scancode, action, mods) -> {
            if (key < 0 || key > GLFW_KEY_LAST) {
                return;
            }
            if (action == GLFW_PRESS) {
                keys[key] = true;
                pendingKeyPresses[key] = true;
            } else if (action == GLFW_RELEASE) {
                keys[key] = false;
            }
        });

        glfwSetMouseButtonCallback(window, (handle, button, action, mods) -> {
            if (button < 0 || button > GLFW_MOUSE_BUTTON_LAST) {
                return;
            }
            if (action == GLFW_PRESS) {
                buttons[button] = true;
                pendingButtonPresses[button] = true;
            } else if (action == GLFW_RELEASE) {
                buttons[button] = false;
            }
        });

        glfwSetCursorPosCallback(window, (handle, x, y) -> {
            rawMouseX = x;
            rawMouseY = y;
        });
    }

    /**
     * 每个渲染帧在 glfwPollEvents 之前调用：
     * 备份上一帧的键鼠状态，供 isKeyReleased 使用。
     * 不触碰 pending / justPressed，避免高帧率下把未消费的按下事件冲掉。
     */
    public void pollFrame() {
        System.arraycopy(keys, 0, prevKeys, 0, keys.length);
        System.arraycopy(buttons, 0, prevButtons, 0, buttons.length);
    }

    /**
     * 每个逻辑 tick 开始调用：
     * 把累积的按下事件合并到 justPressed（OR），保留尚未被消费的旧事件。
     */
    public void beginTick() {
        for (int i = 0; i < pendingKeyPresses.length; i++) {
            if (pendingKeyPresses[i]) {
                justPressedKeys[i] = true;
            }
        }
        for (int i = 0; i < pendingButtonPresses.length; i++) {
            if (pendingButtonPresses[i]) {
                justPressedButtons[i] = true;
            }
        }
        Arrays.fill(pendingKeyPresses, false);
        Arrays.fill(pendingButtonPresses, false);
    }

    /**
     * 清空所有尚未消费的按下事件。状态切换时调用，避免事件被带入新状态。
     */
    public void clearEvents() {
        Arrays.fill(pendingKeyPresses, false);
        Arrays.fill(pendingButtonPresses, false);
        Arrays.fill(justPressedKeys, false);
        Arrays.fill(justPressedButtons, false);
    }

    public void setScreenScale(float sx, float sy) {
        this.scaleX = sx;
        this.scaleY = sy;
    }

    public boolean isKeyDown(int key) {
        return key >= 0 && key <= GLFW_KEY_LAST && keys[key];
    }

    public boolean isKeyPressed(int key) {
        if (key < 0 || key > GLFW_KEY_LAST) {
            return false;
        }
        if (justPressedKeys[key]) {
            justPressedKeys[key] = false;
            return true;
        }
        return false;
    }

    public boolean isKeyReleased(int key) {
        return key >= 0 && key <= GLFW_KEY_LAST && !keys[key] && prevKeys[key];
    }

    public boolean isMouseDown(int button) {
        return button >= 0 && button <= GLFW_MOUSE_BUTTON_LAST && buttons[button];
    }

    public boolean isMousePressed(int button) {
        if (button < 0 || button > GLFW_MOUSE_BUTTON_LAST) {
            return false;
        }
        if (justPressedButtons[button]) {
            justPressedButtons[button] = false;
            return true;
        }
        return false;
    }

    public float getMouseX() {
        return (float) rawMouseX * scaleX;
    }

    public float getMouseY() {
        return (float) rawMouseY * scaleY;
    }
}
