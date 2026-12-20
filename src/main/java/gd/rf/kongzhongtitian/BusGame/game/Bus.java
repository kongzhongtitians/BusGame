package gd.rf.kongzhongtitian.BusGame.game;

/**
 * 车辆实体：运行状态、位置、发车配置以及渲染用的屏幕矩形。
 *
 * turnAroundIdx 为折返站索引，-1 表示到线路终点折返。
 * express 表示是否快车。
 *
 * 快车停靠表分上下行两套：
 * - stopAtDown 下行使用（bus.dir > 0）
 * - stopAtUp   上行使用（bus.dir < 0）
 * 非快车两表均为 null（全部停靠）；单向站本身的停靠方向仍由线路
 * 数据的方向属性决定，停靠表只控制快车在同方向内是否跳过。
 */
public final class Bus {
    public int slot;
    public boolean running;
    public float distance;
    public int dir = 1;
    public int nextStop = 1;
    public float stopRemaining;

    public int turnAroundIdx = -1;
    public boolean express = false;
    public boolean[] stopAtDown = null;
    public boolean[] stopAtUp = null;

    public float rectX;
    public float rectY;
    public float rectW;
    public float rectH;
}
