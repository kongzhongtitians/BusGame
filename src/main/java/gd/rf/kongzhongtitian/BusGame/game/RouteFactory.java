package gd.rf.kongzhongtitian.BusGame.game;

/**
 * 按 id 构造线路数据。id 为 null 或未知时返回 null。
 */
public final class RouteFactory {

    private RouteFactory() {
    }

    public static BusRoute create(String id) {
        if (id == null) {
            return null;
        }
        if ("310".equals(id)) {
            return Route310.create();
        }
        return null;
    }
}