package gd.rf.kongzhongtitian.BusGame.game;

/**
 * 乘客实体：起点站、目的站、乘车方向与已等待时间。
 * direction > 0 表示下行，< 0 表示上行。
 */
public final class Passenger {
    public int origin;
    public int destination;
    public int direction;
    public float waitSeconds;
}
