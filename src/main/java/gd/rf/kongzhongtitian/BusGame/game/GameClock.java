package gd.rf.kongzhongtitian.BusGame.game;

/**
 * 简单的游戏内时钟。
 * 以 24 小时制表示，默认 1 真实秒 = 1 游戏秒（speed = 1.0），
 * 可通过 setSpeed 设置加速倍率。
 *
 * hour 和 minute 统一基于“从 00:00 起的累计总分钟数”计算。
 * 早期版本 hour 用 elapsed / 3600、minute 用 startMinute + elapsed / 60，
 * 起点 05:45 时 minute 天然提前了 45 分钟，导致 hour 和 minute 进位点
 * 不一致：5:59 后 minute 先回绕到 5:00，要等 elapsed 跨过 3600 才跳小时。
 */
public class GameClock {

    private final int startHour;
    private final int startMinute;
    private double elapsedGameSeconds;
    private float speed = 1.0f;

    public GameClock(int startHour, int startMinute) {
        this.startHour = Math.floorMod(startHour, 24);
        this.startMinute = Math.floorMod(startMinute, 60);
    }

    public void update(float deltaTime) {
        elapsedGameSeconds += deltaTime * speed;
    }

    public void setSpeed(float speed) {
        if (speed > 0f) {
            this.speed = speed;
        }
    }

    public float getSpeed() {
        return speed;
    }

    /** 从 00:00 起的累计游戏分钟数（含起点 hour/minute 的偏移）。 */
    private long totalMinutes() {
        return startHour * 60L + startMinute
                + (long) Math.floor(elapsedGameSeconds / 60.0);
    }

    public int getHour() {
        return (int) Math.floorMod(totalMinutes() / 60L, 24L);
    }

    public int getMinute() {
        return (int) Math.floorMod(totalMinutes(), 60L);
    }

    public int getSecond() {
        return Math.floorMod((int) Math.floor(elapsedGameSeconds), 60);
    }

    public String format() {
        return String.format("%02d:%02d:%02d", getHour(), getMinute(), getSecond());
    }
}