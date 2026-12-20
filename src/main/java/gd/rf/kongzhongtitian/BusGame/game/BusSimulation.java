package gd.rf.kongzhongtitian.BusGame.game;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 线路运营核心模拟：乘客生成与老化、车辆运行、上下车、积分、加速区。
 *
 * 本类不负责任何渲染与输入，只维护纯数据与每帧模拟。
 * 发车配置（全程/区间/快车/区间快车）通过 launchBusAt 传入指定车位。
 *
 * 快车停靠表分为下行与上行两套：stopAtDown / stopAtUp。
 * 单向站本身的方向限制仍然生效，停靠表只控制快车在同方向内是否跳过某个站。
 *
 * 上车判定（本轮修正）：
 * 乘客不再「碰到车就上」，而是先判断这辆车是否能把它送到目的地：
 * - 方向一致（已有）；
 * - 折返范围：下行乘客目的地不能超过本车折返站，否则下车点不会被经过；
 *   上行乘客从折返站上行到起点，所有 <= 折返站的目的地都能到达；
 * - 快车停靠表：目的地站必须在本车当前方向的停靠表内，否则会在目的地直接通过；
 * - 折返站始终必停，所以下行乘客去折返站一定可以到达。
 * 不满足条件的乘客留在站台继续等下一辆车，也不扣「挤不上」的分，
 * 只有真正容量已满导致没上车的同方向乘客才扣 -1。
 *
 * 加速区：
 * 1) 下行：风华路思源路口 -> 宁波大学(宁波大学地铁站)，真实 500m，数据 1800m。
 * 2) 上行：庄市大道风华路口 -> 宁波帮博物馆，真实 500m，数据 1800m。
 */
public class BusSimulation {

    private static final Logger LOG = LogManager.getLogger(BusSimulation.class);

    public static final int MODE_FULL = 0;
    public static final int MODE_SHORT = 1;
    public static final int MODE_EXPRESS = 2;
    public static final int MODE_SHORT_EXPRESS = 3;

    public static final int VEHICLE_COUNT = 4;
    public static final int BUS_CAPACITY = 69;

    public static final float BUS_SPEED_M_PER_S = 35_000f / 3600f;
    public static final float STOP_SECONDS_NORMAL = 2.0f;
    public static final float STOP_SECONDS_CALL = 1.0f;
    public static final float SECONDS_PER_BOARD_OR_ALIGHT = 5.0f;

    public static final float PASSENGER_MAX_WAIT_SECONDS = 45f * 60f;

    private static final double PASSENGER_SPAWN_CHANCE = 0.003;
    private static final float DOWN_ONLY_SPAWN_WINDOW_SECONDS = 45f * 60f;

    private static final int SCORE_PER_DELIVERED = 3;
    private static final int SCORE_PENALTY_FULL = -1;
    private static final int SCORE_PENALTY_ABANDON = -10;

    public static final float[] SPEED_OPTIONS = {1f, 10f, 25f, 50f, 100f, 250f, 500f};

    private static final int CLOCK_START_HOUR = 5;
    private static final int CLOCK_START_MINUTE = 45;

    private static final class ExpressZone {
        final String startStationName;
        final String endStationName;
        final int direction;
        final float targetDistanceM;
        int startIdx = -1;
        int endIdx = -1;
        float speedMultiplier = 1.0f;
        boolean valid = false;

        ExpressZone(String startStationName, String endStationName,
                    int direction, float targetDistanceM) {
            this.startStationName = startStationName;
            this.endStationName = endStationName;
            this.direction = direction;
            this.targetDistanceM = targetDistanceM;
        }
    }

    private final BusRoute route;
    private final GameClock clock = new GameClock(CLOCK_START_HOUR, CLOCK_START_MINUTE);
    private final Bus[] buses = new Bus[VEHICLE_COUNT];

    private final List<Passenger>[] waitingPassengers;
    private final List<Passenger>[] onboardPassengers;

    private final List<ExpressZone> expressZones = new ArrayList<>();

    private final int[] turnAroundCandidates;

    private double spawnAccumulator;
    private float operationalElapsedSeconds;
    private int score;
    private int speedIndex = 0;

    @SuppressWarnings("unchecked")
    public BusSimulation(BusRoute route) {
        this.route = route;
        clock.setSpeed(SPEED_OPTIONS[speedIndex]);

        for (int i = 0; i < VEHICLE_COUNT; i++) {
            Bus b = new Bus();
            b.slot = i;
            buses[i] = b;
        }

        int n = route != null ? route.size() : 0;
        waitingPassengers = (List<Passenger>[]) new List<?>[n];
        for (int i = 0; i < n; i++) {
            waitingPassengers[i] = new ArrayList<>();
        }
        onboardPassengers = (List<Passenger>[]) new List<?>[VEHICLE_COUNT];
        for (int i = 0; i < VEHICLE_COUNT; i++) {
            onboardPassengers[i] = new ArrayList<>();
        }

        expressZones.add(new ExpressZone(
                "风华路思源路口",
                "宁波大学(宁波大学地铁站)",
                1, 500f));
        expressZones.add(new ExpressZone(
                "庄市大道风华路口",
                "宁波帮博物馆",
                -1, 500f));

        initExpressZones();
        turnAroundCandidates = buildTurnAroundCandidates();
    }

    private void initExpressZones() {
        if (route == null) {
            return;
        }
        for (ExpressZone zone : expressZones) {
            int s = findStationIndex(zone.startStationName);
            int e = findStationIndex(zone.endStationName);
            if (s < 0 || e < 0) {
                LOG.warn("加速区站点未找到: {} -> {}", zone.startStationName, zone.endStationName);
                continue;
            }
            if (zone.direction > 0 && s >= e) {
                LOG.warn("下行加速区索引顺序异常: {} ({}) -> {} ({})",
                        zone.startStationName, s, zone.endStationName, e);
                continue;
            }
            if (zone.direction < 0 && s <= e) {
                LOG.warn("上行加速区索引顺序异常: {} ({}) -> {} ({})",
                        zone.startStationName, s, zone.endStationName, e);
                continue;
            }
            float actual = Math.abs(route.distanceAt(e) - route.distanceAt(s));
            if (actual <= zone.targetDistanceM) {
                LOG.warn("加速区实际距离不大于目标距离，跳过: {} -> {} actual={} target={}",
                        zone.startStationName, zone.endStationName, actual, zone.targetDistanceM);
                continue;
            }
            zone.startIdx = s;
            zone.endIdx = e;
            zone.speedMultiplier = actual / zone.targetDistanceM;
            zone.valid = true;
            LOG.info("加速区启用: {} -> {} dir={} 实际 {} m，目标 {} m，倍率 {}",
                    zone.startStationName, zone.endStationName, zone.direction,
                    actual, zone.targetDistanceM, zone.speedMultiplier);
        }
    }

    private int[] buildTurnAroundCandidates() {
        if (route == null) {
            return new int[0];
        }
        List<Integer> list = new ArrayList<>();
        for (int i = 1; i < route.size() - 1; i++) {
            if (route.directionAt(i) == BusRoute.StationDirection.BOTH) {
                list.add(i);
            }
        }
        int[] out = new int[list.size()];
        for (int i = 0; i < list.size(); i++) {
            out[i] = list.get(i);
        }
        return out;
    }

    private int findStationIndex(String name) {
        if (name == null || route == null) {
            return -1;
        }
        for (int i = 0; i < route.size(); i++) {
            if (name.equals(route.stations[i])) {
                return i;
            }
        }
        return -1;
    }

    // ---------- 查询 ----------

    public BusRoute getRoute() {
        return route;
    }

    public Bus[] getBuses() {
        return buses;
    }

    public List<Passenger>[] getWaitingPassengers() {
        return waitingPassengers;
    }

    public List<Passenger>[] getOnboardPassengers() {
        return onboardPassengers;
    }

    public GameClock getClock() {
        return clock;
    }

    public int getScore() {
        return score;
    }

    public int[] getTurnAroundCandidates() {
        return turnAroundCandidates;
    }

    public int getSpeedIndex() {
        return speedIndex;
    }

    public boolean hasPendingBus() {
        for (Bus b : buses) {
            if (!b.running) {
                return true;
            }
        }
        return false;
    }

    public boolean isBusPending(int slot) {
        return slot >= 0 && slot < buses.length && !buses[slot].running;
    }

    public void setSpeedIndex(int index) {
        if (index < 0 || index >= SPEED_OPTIONS.length) {
            return;
        }
        speedIndex = index;
        clock.setSpeed(SPEED_OPTIONS[speedIndex]);
    }

    public void changeSpeed(int dir) {
        speedIndex = Math.floorMod(speedIndex + dir, SPEED_OPTIONS.length);
        clock.setSpeed(SPEED_OPTIONS[speedIndex]);
    }

    // ---------- 每帧更新 ----------

    public void update(float deltaTime) {
        if (route == null) {
            return;
        }
        float gameDt = deltaTime * clock.getSpeed();
        operationalElapsedSeconds += gameDt;
        tickPassengerSpawn(gameDt);
        tickPassengerAging(gameDt);
        for (Bus b : buses) {
            updateBus(b, gameDt);
        }
        clock.update(deltaTime);
    }

    // ---------- 发车 ----------

    public boolean launchBusAt(int slot, int mode, int terminalIdx,
                               boolean[] stopAtDown, boolean[] stopAtUp) {
        if (route == null) {
            return false;
        }
        Bus target = null;
        if (slot >= 0 && slot < buses.length) {
            if (!buses[slot].running) {
                target = buses[slot];
            }
        } else {
            for (Bus candidate : buses) {
                if (!candidate.running) {
                    target = candidate;
                    break;
                }
            }
        }
        if (target == null) {
            return false;
        }

        Bus b = target;
        b.running = true;
        b.distance = 0f;
        b.dir = 1;
        b.nextStop = 1;
        b.stopRemaining = 0f;

        switch (mode) {
            case MODE_FULL:
                b.turnAroundIdx = -1;
                b.express = false;
                b.stopAtDown = null;
                b.stopAtUp = null;
                break;
            case MODE_SHORT:
                b.turnAroundIdx = terminalIdx;
                b.express = false;
                b.stopAtDown = null;
                b.stopAtUp = null;
                break;
            case MODE_EXPRESS:
                b.turnAroundIdx = -1;
                b.express = true;
                b.stopAtDown = stopAtDown != null ? stopAtDown.clone() : null;
                b.stopAtUp = stopAtUp != null ? stopAtUp.clone() : null;
                break;
            case MODE_SHORT_EXPRESS:
            default:
                b.turnAroundIdx = terminalIdx;
                b.express = true;
                b.stopAtDown = stopAtDown != null ? stopAtDown.clone() : null;
                b.stopAtUp = stopAtUp != null ? stopAtUp.clone() : null;
                break;
        }
        boardAndAlight(b, 0);
        LOG.info("发车: slot={} mode={} turnAround={} express={}",
                b.slot, mode, b.turnAroundIdx, b.express);
        return true;
    }

    public boolean launchBus(int mode, int terminalIdx, boolean[] stopAt) {
        return launchBusAt(-1, mode, terminalIdx, stopAt, stopAt);
    }

    // ---------- 乘客生成与超时 ----------

    private void tickPassengerSpawn(float gameDt) {
        spawnAccumulator += gameDt;
        while (spawnAccumulator >= 1.0) {
            spawnAccumulator -= 1.0;
            for (int i = 0; i < route.size(); i++) {
                if (Math.random() < PASSENGER_SPAWN_CHANCE) {
                    Passenger p = createRandomPassenger(i);
                    if (p != null) {
                        waitingPassengers[i].add(p);
                    }
                }
            }
        }
    }

    private void tickPassengerAging(float gameDt) {
        for (int i = 0; i < route.size(); i++) {
            List<Passenger> list = waitingPassengers[i];
            if (list.isEmpty()) {
                continue;
            }
            Iterator<Passenger> it = list.iterator();
            while (it.hasNext()) {
                Passenger p = it.next();
                p.waitSeconds += gameDt;
                if (p.waitSeconds >= PASSENGER_MAX_WAIT_SECONDS) {
                    it.remove();
                    score += SCORE_PENALTY_ABANDON;
                }
            }
        }
    }

    private Passenger createRandomPassenger(int origin) {
        BusRoute.StationDirection od = route.directionAt(origin);
        List<Integer> downCandidates = new ArrayList<>();
        List<Integer> upCandidates = new ArrayList<>();

        if (od == BusRoute.StationDirection.BOTH || od == BusRoute.StationDirection.DOWN_ONLY) {
            for (int j = origin + 1; j < route.size(); j++) {
                if (route.directionAt(j) != BusRoute.StationDirection.UP_ONLY) {
                    downCandidates.add(j);
                }
            }
        }
        if (od == BusRoute.StationDirection.BOTH || od == BusRoute.StationDirection.UP_ONLY) {
            for (int j = origin - 1; j >= 0; j--) {
                if (route.directionAt(j) != BusRoute.StationDirection.DOWN_ONLY) {
                    upCandidates.add(j);
                }
            }
        }

        if (downCandidates.isEmpty() && upCandidates.isEmpty()) {
            return null;
        }

        boolean onlyDown = operationalElapsedSeconds < DOWN_ONLY_SPAWN_WINDOW_SECONDS;

        int dir;
        List<Integer> candidates;
        if (onlyDown) {
            if (downCandidates.isEmpty()) {
                return null;
            }
            dir = 1;
            candidates = downCandidates;
        } else if (downCandidates.isEmpty()) {
            dir = -1;
            candidates = upCandidates;
        } else if (upCandidates.isEmpty()) {
            dir = 1;
            candidates = downCandidates;
        } else {
            dir = Math.random() < 0.5 ? 1 : -1;
            candidates = dir == 1 ? downCandidates : upCandidates;
        }

        Passenger p = new Passenger();
        p.origin = origin;
        p.destination = candidates.get((int) (Math.random() * candidates.size()));
        p.direction = dir;
        return p;
    }

    // ---------- 车辆逻辑 ----------

    private void updateBus(Bus bus, float gameDt) {
        if (!bus.running || gameDt <= 0f) {
            return;
        }
        if (bus.stopRemaining > 0f) {
            bus.stopRemaining -= gameDt;
            if (bus.stopRemaining < 0f) {
                bus.stopRemaining = 0f;
            }
            return;
        }

        int n = route.size();
        int turnIdx = (bus.turnAroundIdx >= 0 && bus.turnAroundIdx < n)
                ? bus.turnAroundIdx : n - 1;

        float target = route.distanceAt(bus.nextStop);
        float delta = target - bus.distance;
        float step = BUS_SPEED_M_PER_S * gameDt * currentSpeedMultiplier(bus);
        float dist = Math.abs(delta);

        if (dist <= step) {
            bus.distance = target;
            int arrived = bus.nextStop;

            if (bus.dir > 0 && arrived == turnIdx) {
                int flow = boardAndAlight(bus, arrived);
                bus.dir = -1;
                flow += boardAndAlight(bus, arrived);
                bus.stopRemaining = stopSecondsAt(arrived, flow);
                bus.nextStop = turnIdx - 1;
                return;
            }

            if (bus.dir < 0 && arrived == 0) {
                boardAndAlight(bus, arrived);
                returnToDepot(bus);
                return;
            }

            if (shouldStopForBus(bus, arrived)) {
                int flow = boardAndAlight(bus, arrived);
                bus.stopRemaining = stopSecondsAt(arrived, flow);
            }

            bus.nextStop += bus.dir;
            if (bus.nextStop >= n) {
                bus.dir = -1;
                bus.nextStop = n - 2;
            } else if (bus.nextStop < 0) {
                bus.dir = 1;
                bus.nextStop = 1;
            }
        } else {
            bus.distance += Math.signum(delta) * step;
            if (bus.distance < 0f) {
                bus.distance = 0f;
            }
        }
    }

    private void returnToDepot(Bus bus) {
        onboardPassengers[bus.slot].clear();
        bus.running = false;
        bus.distance = 0f;
        bus.dir = 1;
        bus.nextStop = 1;
        bus.stopRemaining = 0f;
        bus.turnAroundIdx = -1;
        bus.express = false;
        bus.stopAtDown = null;
        bus.stopAtUp = null;
    }

    /**
     * 停靠处理：
     * - 目的地等于本站的车上乘客下车，每人 +3 分；
     * - 站台上同方向且本车能送达目的地的乘客按容量上车；
     *   容量已满时，这部分乘客每人 -1 分；
     * - 本车无法送达目的地的乘客保持原样，不扣分、不上车，继续等待。
     */
    private int boardAndAlight(Bus bus, int stationIndex) {
        int flow = 0;

        List<Passenger> onboard = onboardPassengers[bus.slot];
        Iterator<Passenger> it = onboard.iterator();
        while (it.hasNext()) {
            if (it.next().destination == stationIndex) {
                it.remove();
                score += SCORE_PER_DELIVERED;
                flow++;
            }
        }

        List<Passenger> waiting = waitingPassengers[stationIndex];
        Iterator<Passenger> wit = waiting.iterator();
        while (wit.hasNext()) {
            Passenger p = wit.next();
            if (p.direction != bus.dir) {
                continue;
            }
            if (!busCanReach(bus, p)) {
                continue;
            }
            if (onboard.size() < BUS_CAPACITY) {
                wit.remove();
                onboard.add(p);
                flow++;
            } else {
                score += SCORE_PENALTY_FULL;
            }
        }
        return flow;
    }

    /**
     * 判断这辆车在本次行程中能否把乘客送到目的地。
     * - 折返范围：下行乘客目的地必须 <= 折返站；上行乘客在折返站上行
     *   回起点，所有不在折返站之后（即 >= 0）的目的地都能到达。
     * - 折返站本身始终停靠，所以去折返站的乘客一定可以下车。
     * - 快车：目的地站在当前方向的停靠表里必须为 true。
     * - 非快车（stopAtDown/stopAtUp 为 null）不再受停靠表限制。
     */
    private boolean busCanReach(Bus bus, Passenger p) {
        if (route == null) {
            return false;
        }
        int n = route.size();
        int turnIdx = (bus.turnAroundIdx >= 0 && bus.turnAroundIdx < n)
                ? bus.turnAroundIdx : n - 1;

        if (bus.dir > 0) {
            if (p.destination < 0 || p.destination > turnIdx) {
                return false;
            }
        } else {
            if (p.destination < 0 || p.destination > turnIdx) {
                return false;
            }
        }

        if (bus.express) {
            boolean[] table = bus.dir > 0 ? bus.stopAtDown : bus.stopAtUp;
            if (table != null && p.destination < table.length
                    && !table[p.destination]) {
                return false;
            }
        }
        return true;
    }

    private boolean shouldStopForBus(Bus bus, int index) {
        if (!shouldStop(index, bus.dir)) {
            return false;
        }
        int n = route.size();
        int turnIdx = (bus.turnAroundIdx >= 0 && bus.turnAroundIdx < n)
                ? bus.turnAroundIdx : n - 1;
        if (index == turnIdx) {
            return true;
        }
        if (bus.express) {
            boolean[] table = bus.dir > 0 ? bus.stopAtDown : bus.stopAtUp;
            if (table != null && index < table.length) {
                return table[index];
            }
        }
        return true;
    }

    private boolean shouldStop(int index, int dir) {
        BusRoute.StationDirection d = route.directionAt(index);
        if (d == BusRoute.StationDirection.BOTH) {
            return true;
        }
        if (d == BusRoute.StationDirection.DOWN_ONLY) {
            return dir > 0;
        }
        if (d == BusRoute.StationDirection.UP_ONLY) {
            return dir < 0;
        }
        return false;
    }

    private float stopSecondsAt(int index, int flow) {
        return baseStopSeconds(index) + flow * SECONDS_PER_BOARD_OR_ALIGHT;
    }

    private float baseStopSeconds(int index) {
        String name = route.stations[index];
        if (name != null && name.contains("招呼站")) {
            return STOP_SECONDS_CALL;
        }
        return STOP_SECONDS_NORMAL;
    }

    // ---------- 加速区 ----------

    private float currentSpeedMultiplier(Bus bus) {
        if (route == null || expressZones.isEmpty()) {
            return 1.0f;
        }
        for (ExpressZone zone : expressZones) {
            if (!zone.valid || zone.direction != bus.dir) {
                continue;
            }
            float startDist = route.distanceAt(zone.startIdx);
            float endDist = route.distanceAt(zone.endIdx);
            if (zone.direction > 0) {
                if (bus.distance >= startDist && bus.distance < endDist) {
                    return zone.speedMultiplier;
                }
            } else {
                if (bus.distance > endDist && bus.distance <= startDist) {
                    return zone.speedMultiplier;
                }
            }
        }
        return 1.0f;
    }
}
