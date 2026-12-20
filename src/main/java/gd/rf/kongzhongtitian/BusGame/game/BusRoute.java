package gd.rf.kongzhongtitian.BusGame.game;

/**
 * 公交线路数据：站点名称、方向与相邻站间距（米）。
 * 缺少的间距用 DEFAULT_GAP_M 补齐。
 * 方向枚举表示该站点在哪些方向停靠：
 * - BOTH      双向站
 * - DOWN_ONLY 仅下行方向停靠（单向站）
 * - UP_ONLY   仅上行方向停靠（单向站）
 */
public class BusRoute {

    private static final float DEFAULT_GAP_M = 500f;

    public enum StationDirection {
        BOTH,
        DOWN_ONLY,
        UP_ONLY
    }

    public final String id;
    public final String name;
    public final String[] stations;
    public final float[] gaps;
    public final float[] cumulativeDistances;
    public final StationDirection[] directions;

    public BusRoute(String id, String name, String[] stations, float[] gaps) {
        this(id, name, stations, gaps, null);
    }

    public BusRoute(String id, String name, String[] stations, float[] gaps,
                    StationDirection[] directions) {
        this.id = id;
        this.name = name;
        this.stations = stations;
        this.gaps = gaps;
        int n = stations.length;

        this.directions = new StationDirection[n];
        for (int i = 0; i < n; i++) {
            if (directions != null && i < directions.length && directions[i] != null) {
                this.directions[i] = directions[i];
            } else {
                this.directions[i] = StationDirection.BOTH;
            }
        }

        this.cumulativeDistances = new float[n];
        this.cumulativeDistances[0] = 0f;
        for (int i = 1; i < n; i++) {
            float gap = (i - 1 < gaps.length) ? gaps[i - 1] : DEFAULT_GAP_M;
            this.cumulativeDistances[i] = this.cumulativeDistances[i - 1] + gap;
        }
    }

    public int size() {
        return stations.length;
    }

    public float totalDistance() {
        return cumulativeDistances[size() - 1];
    }

    public float distanceAt(int index) {
        return cumulativeDistances[index];
    }

    public StationDirection directionAt(int index) {
        return directions[index];
    }
}
