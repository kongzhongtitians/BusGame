package gd.rf.kongzhongtitian.BusGame.game;

/**
 * 宁波 310 路固定数据。
 * 站点结构：
 * - 1 ~ 26：双向站
 * - 27、28：下行单向站
 * - 29、30、31：上行单向站
 * - 32：双向站（宁波大学，上行回路接入点）
 * 下行：1 -> ... -> 26 -> 27 -> 28 -> 29 -> 30 -> 31 -> 32
 * 上行：32 -> 30 -> 31 -> ... 注意这里上行沿 29/30/31 反向，再经 32 回到 26，
 * 其中 32 到 26 距离 500 米，构成上行回路。
 */
public final class Route310 {

    private Route310() {
    }

    public static BusRoute create() {
        String[] stations = new String[]{
            "公交联勤站",
            "骆驼菜场(招呼站)",
            "明德书院",
            "新兴岚湾一期(招呼站)",
            "镇海区妇幼保健院西(招呼站)",
            "东邑小区",
            "东邑北路",
            "东邑北路静远西路口",
            "镇海市民广场",
            "镇海市民广场西",
            "永平西路西大河路口",
            "新城菜市场",
            "吾悦小区",
            "吾悦广场",
            "宁波植物园北",
            "永茂东路桂平路口",
            "永茂东路爱登路口",
            "宁波植物园东",
            "兴海南路逸夫路口",
            "芳辰丽阳",
            "庄市中兴中学",
            "万科广场",
            "江南第一学堂",
            "同心路(万科城)",
            "同心路庄市大道口",
            "宁波帮博物馆",
            "商帮文化公园",
            "风华路思源路口",
            "庄市大道风华路口",
            "毓秀路庄市大道口",
            "宁大学生二村",
            "宁波大学(宁波大学地铁站)"
        };
        float[] gaps = new float[]{
            500, 200, 500, 400, 300, 400, 600, 600, 300, 1200,
            700, 800, 400, 400, 300, 600, 1100, 300, 800, 600,
            300, 200, 500, 600, 800, 700, 600, 500,
            400, 500, 400
        };
        BusRoute.StationDirection B = BusRoute.StationDirection.BOTH;
        BusRoute.StationDirection D = BusRoute.StationDirection.DOWN_ONLY;
        BusRoute.StationDirection U = BusRoute.StationDirection.UP_ONLY;
        BusRoute.StationDirection[] directions = new BusRoute.StationDirection[]{
            B, B, B, B, B, B, B, B, B, B,
            B, B, B, B, B, B, B, B, B, B,
            B, B, B, B, B, B,
            D, D,
            U, U, U,
            B
        };
        return new BusRoute("310", "宁波 310 路", stations, gaps, directions);
    }
}
