package gd.rf.kongzhongtitian.BusGame.state.play;

import gd.rf.kongzhongtitian.BusGame.game.Bus;
import gd.rf.kongzhongtitian.BusGame.game.BusRoute;
import gd.rf.kongzhongtitian.BusGame.game.BusSimulation;
import gd.rf.kongzhongtitian.BusGame.game.Passenger;
import gd.rf.kongzhongtitian.BusGame.gfx.Renderer;
import gd.rf.kongzhongtitian.BusGame.gfx.TextRenderer;
import gd.rf.kongzhongtitian.BusGame.input.Input;

import java.util.List;

/**
 * 线路图渲染：站点、站名标签、等待乘客、运行车辆、图例、分数、悬停提示。
 * 只读取 BusSimulation 的数据，不修改模拟状态。
 *
 * 另外提供静态命中检测（hitTestPendingBus），供 PlayState 判断鼠标是否
 * 落在某个待发车位上。槽位布局是纯函数，与渲染无关。
 *
 * 渲染时 highlightSlot 表示需要用金色描边高亮的待发车位，
 * PlayState 传入「悬停的车位」或「左键选中的车位」。
 */
public class RouteMapRenderer {

    private static final float MAP_TEXT_R = 0.05f;
    private static final float MAP_TEXT_G = 0.20f;
    private static final float MAP_TEXT_B = 0.30f;

    private static final float DOT_BOTH_R = 0.10f;
    private static final float DOT_BOTH_G = 0.35f;
    private static final float DOT_BOTH_B = 0.55f;

    private static final float DOT_DOWN_R = 0.85f;
    private static final float DOT_DOWN_G = 0.25f;
    private static final float DOT_DOWN_B = 0.25f;

    private static final float DOT_UP_R = 0.15f;
    private static final float DOT_UP_G = 0.65f;
    private static final float DOT_UP_B = 0.35f;

    private static final float LABEL_ANGLE_DEG = 55.0f;
    private static final float LABEL_ANGLE_RAD = (float) Math.toRadians(LABEL_ANGLE_DEG);
    private static final float LABEL_SCALE = 0.42f;

    public static final float MAP_LEFT_MARGIN = 160.0f;
    public static final float MAP_RIGHT_MARGIN = 80.0f;
    public static final float MAP_LINE_Y_RATIO = 0.45f;

    private static final float VEHICLE_ICON_W = 40.0f;
    private static final float VEHICLE_ICON_H = 24.0f;
    private static final float VEHICLE_ICON_GAP = 6.0f;
    private static final float VEHICLE_STATION_GAP = 16.0f;

    private static final float RUNNING_BUS_W = 28.0f;
    private static final float RUNNING_BUS_H = 15.0f;
    private static final float RUNNING_BUS_GAP = 8.0f;

    private static final float PASSENGER_ICON_H = 14.0f;
    private static final float PASSENGER_ICON_SPACING = 11.0f;
    private static final float PASSENGER_ICON_Y_OFFSET = 62.0f;
    private static final int PASSENGER_ICON_MAX_SHOWN = 6;

    private static final float CLOCK_MARGIN_X = 16.0f;

    private static final String VEHICLE_MODEL = "DNC6850BEVG4";

    private final TextRenderer hud;
    private final TextRenderer hudSmall;

    public RouteMapRenderer() {
        this.hud = new TextRenderer(32);
        this.hudSmall = new TextRenderer(28);
    }

    /**
     * 计算待发车位图标矩形。布局只依赖 leftMargin 与 lineY，纯函数。
     */
    public static float[][] slotRects(float leftMargin, float lineY) {
        int count = BusSimulation.VEHICLE_COUNT;
        float totalH = count * VEHICLE_ICON_H + (count - 1) * VEHICLE_ICON_GAP;
        float startY = lineY - totalH * 0.5f;
        float rightEdge = leftMargin - VEHICLE_STATION_GAP;
        float x = rightEdge - VEHICLE_ICON_W;

        float[][] rects = new float[count][4];
        for (int i = 0; i < count; i++) {
            rects[i][0] = x;
            rects[i][1] = startY + i * (VEHICLE_ICON_H + VEHICLE_ICON_GAP);
            rects[i][2] = VEHICLE_ICON_W;
            rects[i][3] = VEHICLE_ICON_H;
        }
        return rects;
    }

    /**
     * 判断鼠标位置是否落在某个待发车辆图标上，返回对应 slot，否则 -1。
     */
    public static int hitTestPendingBus(BusSimulation simulation,
                                        float mx, float my,
                                        int screenW, int screenH) {
        if (simulation == null) {
            return -1;
        }
        float leftMargin = MAP_LEFT_MARGIN;
        float lineY = screenH * MAP_LINE_Y_RATIO;
        float[][] slots = slotRects(leftMargin, lineY);
        Bus[] buses = simulation.getBuses();
        for (Bus b : buses) {
            if (b.running) {
                continue;
            }
            float[] s = slots[b.slot];
            if (mx >= s[0] && mx <= s[0] + s[2]
                    && my >= s[1] && my <= s[1] + s[3]) {
                return b.slot;
            }
        }
        return -1;
    }

    public void render(Renderer r, BusSimulation simulation, Input input,
                       boolean showHover, int highlightSlot) {
        BusRoute route = simulation.getRoute();
        if (route == null || route.size() < 2) {
            return;
        }
        int w = r.getScreenWidth();
        int h = r.getScreenHeight();

        float total = route.totalDistance();
        float leftMargin = MAP_LEFT_MARGIN;
        float rightMargin = MAP_RIGHT_MARGIN;
        float usable = w - leftMargin - rightMargin;
        float lineY = h * MAP_LINE_Y_RATIO;

        String title = route.name + "   " + route.size() + " stops   " + formatDistance(total);
        hud.drawCentered(r, title, w * 0.5f, 24f, 0.85f,
                MAP_TEXT_R, MAP_TEXT_G, MAP_TEXT_B, 1.0f);

        r.quad(leftMargin, lineY - 2.0f, usable, 4.0f, 0.10f, 0.35f, 0.55f, 1.0f);

        drawStations(r, route, leftMargin, usable, lineY, total);
        drawWaitingPassengers(r, simulation, input, leftMargin, usable, lineY);
        drawBuses(r, simulation, input, leftMargin, usable, lineY, highlightSlot);
        drawLegend(r, w, h - 96.0f);
        drawScore(r, simulation.getScore(), h);

        hud.drawCentered(r, "right-click a waiting bus: dispatch config   ESC: back",
                w * 0.5f, h - 50f, 0.7f,
                MAP_TEXT_R, MAP_TEXT_G, MAP_TEXT_B, 0.85f);

        if (showHover) {
            drawHoveredStation(r, simulation, input, leftMargin, usable, lineY);
        }
    }

    private void drawStations(Renderer r, BusRoute route,
                              float leftMargin, float usable, float lineY, float total) {
        for (int i = 0; i < route.size(); i++) {
            float t = total > 0f ? route.distanceAt(i) / total : 0f;
            float x = leftMargin + t * usable;

            float dotR;
            float dotG;
            float dotB;
            switch (route.directionAt(i)) {
                case DOWN_ONLY:
                    dotR = DOT_DOWN_R;
                    dotG = DOT_DOWN_G;
                    dotB = DOT_DOWN_B;
                    break;
                case UP_ONLY:
                    dotR = DOT_UP_R;
                    dotG = DOT_UP_G;
                    dotB = DOT_UP_B;
                    break;
                default:
                    dotR = DOT_BOTH_R;
                    dotG = DOT_BOTH_G;
                    dotB = DOT_BOTH_B;
                    break;
            }

            r.quad(x - 7.0f, lineY - 7.0f, 14.0f, 14.0f, dotR, dotG, dotB, 1.0f);
            r.quad(x - 4.0f, lineY - 4.0f, 8.0f, 8.0f, 0.97f, 0.99f, 1.0f, 1.0f);

            String label = (i + 1) + "." + route.stations[i];
            if ((i & 1) == 0) {
                hudSmall.drawRotated(r, label,
                        x + 2.0f, lineY - 16.0f,
                        LABEL_SCALE, -LABEL_ANGLE_RAD,
                        MAP_TEXT_R, MAP_TEXT_G, MAP_TEXT_B, 1.0f);
            } else {
                hudSmall.drawRotated(r, label,
                        x + 2.0f, lineY + 16.0f,
                        LABEL_SCALE, LABEL_ANGLE_RAD,
                        MAP_TEXT_R, MAP_TEXT_G, MAP_TEXT_B, 1.0f);
            }
        }
    }

    // ---------- 等待乘客 ----------

    private static final class HoveredPassenger {
        final Passenger passenger;
        final float x;
        final float y;
        HoveredPassenger(Passenger p, float x, float y) {
            this.passenger = p;
            this.x = x;
            this.y = y;
        }
    }

    private void drawWaitingPassengers(Renderer r, BusSimulation simulation, Input input,
                                       float leftMargin, float usable, float lineY) {
        BusRoute route = simulation.getRoute();
        float total = route.totalDistance();
        float mx = input.getMouseX();
        float my = input.getMouseY();

        HoveredPassenger hovered = null;
        List<Passenger>[] waiting = simulation.getWaitingPassengers();

        for (int i = 0; i < route.size(); i++) {
            List<Passenger> list = waiting[i];
            if (list.isEmpty()) {
                continue;
            }
            float t = total > 0f ? route.distanceAt(i) / total : 0f;
            float sx = leftMargin + t * usable;
            float baseY = lineY - PASSENGER_ICON_Y_OFFSET;

            int shown = Math.min(list.size(), PASSENGER_ICON_MAX_SHOWN);
            float startX = sx - (shown - 1) * PASSENGER_ICON_SPACING * 0.5f;

            for (int k = 0; k < shown; k++) {
                float px = startX + k * PASSENGER_ICON_SPACING;
                boolean hov = Math.abs(mx - px) <= PASSENGER_ICON_SPACING * 0.5f
                        && Math.abs(my - baseY) <= PASSENGER_ICON_H * 0.6f;
                Passenger p = list.get(k);
                boolean aboutToLeave = p.waitSeconds > BusSimulation.PASSENGER_MAX_WAIT_SECONDS * 0.8f;
                drawPersonIcon(r, px, baseY, hov, aboutToLeave);
                if (hov && hovered == null) {
                    hovered = new HoveredPassenger(p, px, baseY);
                }
            }
            if (list.size() > shown) {
                String more = "+" + (list.size() - shown);
                hudSmall.draw(r, more,
                        startX + shown * PASSENGER_ICON_SPACING,
                        baseY - PASSENGER_ICON_H * 0.5f,
                        0.36f, MAP_TEXT_R, MAP_TEXT_G, MAP_TEXT_B, 0.85f);
            }
        }

        if (hovered != null) {
            drawPassengerTooltip(r, route, hovered);
        }
    }

    private void drawPersonIcon(Renderer r, float cx, float cy, boolean hover, boolean aboutToLeave) {
        float h = PASSENGER_ICON_H;
        float headR = h * 0.22f;
        float bodyW = h * 0.34f;
        float bodyH = h * 0.42f;
        float legH = h * 0.28f;

        float cr;
        float cg;
        float cb;
        if (hover) {
            cr = 0.90f;
            cg = 0.55f;
            cb = 0.10f;
        } else if (aboutToLeave) {
            cr = 0.70f;
            cg = 0.20f;
            cb = 0.20f;
        } else {
            cr = 0.10f;
            cg = 0.30f;
            cb = 0.50f;
        }

        r.quad(cx - headR, cy - h * 0.5f, headR * 2f, headR * 2f, cr, cg, cb, 1.0f);

        r.quad(cx - bodyW * 0.5f, cy - h * 0.5f + headR * 2f + 1.0f,
                bodyW, bodyH, cr, cg, cb, 1.0f);

        float legY = cy + h * 0.5f - legH;
        float legW = bodyW * 0.4f;
        r.quad(cx - bodyW * 0.5f + 0.5f, legY, legW, legH, cr, cg, cb, 1.0f);
        r.quad(cx + bodyW * 0.5f - legW - 0.5f, legY, legW, legH, cr, cg, cb, 1.0f);
    }

    private void drawPassengerTooltip(Renderer r, BusRoute route, HoveredPassenger hovered) {
        Passenger p = hovered.passenger;
        String origin = route.stations[p.origin];
        String dest = route.stations[p.destination];
        String dirText = p.direction > 0 ? "DOWN" : "UP";
        String line1 = origin + "  ->  " + dest + "   " + dirText;

        float remain = Math.max(0f, BusSimulation.PASSENGER_MAX_WAIT_SECONDS - p.waitSeconds);
        int remainMin = (int) (remain / 60f);
        int remainSec = (int) (remain % 60f);
        String line2 = String.format("LEAVE IN %02d:%02d", remainMin, remainSec);

        float scale = 0.5f;
        float w1 = hudSmall.getWidth(line1) * scale;
        float w2 = hudSmall.getWidth(line2) * scale;
        float textW = Math.max(w1, w2);
        float textH = hudSmall.getHeight(line1) * scale;
        float panelW = textW + 24.0f;
        float panelH = textH * 2.0f + 20.0f;

        float panelX = hovered.x - panelW * 0.5f;
        float panelY = hovered.y - panelH - 18.0f;

        int screenW = r.getScreenWidth();
        if (panelX < 10.0f) {
            panelX = 10.0f;
        }
        if (panelX + panelW > screenW - 10.0f) {
            panelX = screenW - panelW - 10.0f;
        }
        if (panelY < 10.0f) {
            panelY = hovered.y + 18.0f;
        }

        r.quad(panelX - 1.0f, panelY - 1.0f, panelW + 2.0f, panelH + 2.0f,
                1.0f, 1.0f, 1.0f, 0.9f);
        r.quad(panelX, panelY, panelW, panelH, 0.05f, 0.10f, 0.16f, 0.96f);
        hudSmall.draw(r, line1,
                panelX + (panelW - w1) * 0.5f, panelY + 8.0f,
                scale, 1.0f, 1.0f, 1.0f, 1.0f);
        hudSmall.draw(r, line2,
                panelX + (panelW - w2) * 0.5f, panelY + 12.0f + textH,
                scale, 0.95f, 0.65f, 0.35f, 1.0f);
    }

    // ---------- 车辆 ----------

    private void drawBuses(Renderer r, BusSimulation simulation, Input input,
                           float leftMargin, float usable, float lineY, int highlightSlot) {
        BusRoute route = simulation.getRoute();
        float total = route.totalDistance();
        Bus[] buses = simulation.getBuses();
        List<Passenger>[] onboard = simulation.getOnboardPassengers();
        float[][] slots = slotRects(leftMargin, lineY);

        for (Bus b : buses) {
            if (!b.running) {
                float[] slot = slots[b.slot];
                b.rectX = slot[0];
                b.rectY = slot[1];
                b.rectW = slot[2];
                b.rectH = slot[3];
            } else {
                float t = total > 0f ? b.distance / total : 0f;
                float cx = leftMargin + t * usable;
                b.rectW = RUNNING_BUS_W;
                b.rectH = RUNNING_BUS_H;
                b.rectX = cx - RUNNING_BUS_W * 0.5f;
                if (b.dir < 0) {
                    b.rectY = lineY + RUNNING_BUS_GAP;
                } else {
                    b.rectY = lineY - RUNNING_BUS_GAP - RUNNING_BUS_H;
                }
            }
        }

        float mx = input.getMouseX();
        float my = input.getMouseY();

        int hoveredBus = -1;
        for (int i = 0; i < buses.length; i++) {
            Bus b = buses[i];
            boolean hover = mx >= b.rectX && mx <= b.rectX + b.rectW
                    && my >= b.rectY && my <= b.rectY + b.rectH;
            if (hover) {
                hoveredBus = i;
            } else {
                drawBusIcon(r, b.rectX, b.rectY, b.rectW, b.rectH, false);
                if (!b.running && b.slot == highlightSlot) {
                    drawSelectedOutline(r, b.rectX, b.rectY, b.rectW, b.rectH);
                }
                drawOnboardBadge(r, b, onboard);
            }
        }
        if (hoveredBus >= 0) {
            Bus b = buses[hoveredBus];
            drawBusIcon(r, b.rectX, b.rectY, b.rectW, b.rectH, true);
            if (!b.running && b.slot == highlightSlot) {
                drawSelectedOutline(r, b.rectX, b.rectY, b.rectW, b.rectH);
            }
            drawOnboardBadge(r, b, onboard);
        }

        boolean anyPending = false;
        for (Bus b : buses) {
            if (!b.running) {
                anyPending = true;
                break;
            }
        }
        if (anyPending) {
            float rightEdge = leftMargin - VEHICLE_STATION_GAP;
            r.line(rightEdge, lineY, leftMargin - 7.0f, lineY,
                    2.0f, 0.10f, 0.35f, 0.55f, 0.85f);
        }

        if (hoveredBus >= 0) {
            drawVehicleTooltip(r, buses[hoveredBus], onboard, route);
        }
    }

    /**
     * 高亮待发车位的金色描边，提示可右键发车。
     */
    private void drawSelectedOutline(Renderer r, float x, float y, float w, float h) {
        float t = 2.0f;
        r.quad(x - t, y - t, w + t * 2.0f, t, 1.0f, 0.80f, 0.20f, 1.0f);
        r.quad(x - t, y + h, w + t * 2.0f, t, 1.0f, 0.80f, 0.20f, 1.0f);
        r.quad(x - t, y, t, h, 1.0f, 0.80f, 0.20f, 1.0f);
        r.quad(x + w, y, t, h, 1.0f, 0.80f, 0.20f, 1.0f);
    }

    private void drawOnboardBadge(Renderer r, Bus b, List<Passenger>[] onboard) {
        int count = onboard[b.slot].size();
        if (count <= 0) {
            return;
        }
        String s = String.valueOf(count);
        float scale = 0.4f;
        float tw = hudSmall.getWidth(s) * scale;
        float th = hudSmall.getHeight(s) * scale;
        float bw = tw + 8.0f;
        float bh = th + 4.0f;
        float bx = b.rectX + b.rectW - bw * 0.5f;
        float by;
        if (b.running && b.dir < 0) {
            by = b.rectY + b.rectH + 1.0f;
        } else {
            by = b.rectY - bh - 1.0f;
        }

        float cr = 0.95f;
        float cg = 0.65f;
        float cb = 0.10f;
        if (count >= BusSimulation.BUS_CAPACITY) {
            cr = 0.90f;
            cg = 0.20f;
            cb = 0.20f;
        }
        r.quad(bx, by, bw, bh, cr, cg, cb, 1.0f);
        hudSmall.draw(r, s, bx + (bw - tw) * 0.5f, by + (bh - th) * 0.5f,
                scale, 1.0f, 1.0f, 1.0f, 1.0f);
    }

    private void drawBusIcon(Renderer r, float x, float y, float w, float h, boolean hover) {
        if (hover) {
            r.quad(x, y, w, h, 0.30f, 0.70f, 0.95f, 1.0f);
        } else {
            r.quad(x, y, w, h, 0.10f, 0.40f, 0.60f, 1.0f);
        }

        float windowY = y + 2.5f;
        float windowH = h * 0.34f;
        r.quad(x + 2.5f, windowY, w - 5.0f, windowH,
                0.85f, 0.95f, 1.0f, hover ? 1.0f : 0.85f);

        r.quad(x, y, 1.5f, h, 1.0f, 1.0f, 1.0f, 0.9f);
        r.quad(x + w - 1.5f, y, 1.5f, h, 1.0f, 1.0f, 1.0f, 0.9f);

        float wheelSize = h * 0.26f;
        float wheelY = y + h - wheelSize * 0.5f;
        float wheelInset = w * 0.18f;
        r.quad(x + wheelInset, wheelY, wheelSize, wheelSize, 0.08f, 0.08f, 0.10f, 1.0f);
        r.quad(x + w - wheelInset - wheelSize, wheelY, wheelSize, wheelSize,
                0.08f, 0.08f, 0.10f, 1.0f);
    }

    private void drawVehicleTooltip(Renderer r, Bus b, List<Passenger>[] onboard, BusRoute route) {
        int count = onboard[b.slot].size();
        String line2 = count + " / " + BusSimulation.BUS_CAPACITY + " PASSENGERS";
        String line3 = describeBusMode(b, route);

        float scale = 0.5f;
        float w1 = hudSmall.getWidth(VEHICLE_MODEL) * scale;
        float w2 = hudSmall.getWidth(line2) * scale;
        float w3 = hudSmall.getWidth(line3) * scale;
        float textW = Math.max(Math.max(w1, w2), w3);
        float lineH = hudSmall.getHeight(VEHICLE_MODEL) * scale;
        float panelW = textW + 24.0f;
        float panelH = lineH * 3.0f + 24.0f;

        float panelX = b.rectX + b.rectW + 10.0f;
        float panelY = b.rectY + (b.rectH - panelH) * 0.5f;

        int screenW = r.getScreenWidth();
        if (panelX + panelW > screenW - 10.0f) {
            panelX = b.rectX - panelW - 10.0f;
        }
        if (panelX < 10.0f) {
            panelX = 10.0f;
        }
        if (panelY < 10.0f) {
            panelY = 10.0f;
        }

        r.quad(panelX - 1.0f, panelY - 1.0f, panelW + 2.0f, panelH + 2.0f,
                1.0f, 1.0f, 1.0f, 0.9f);
        r.quad(panelX, panelY, panelW, panelH, 0.05f, 0.10f, 0.16f, 0.96f);
        hudSmall.draw(r, VEHICLE_MODEL,
                panelX + (panelW - w1) * 0.5f, panelY + 8.0f,
                scale, 1.0f, 1.0f, 1.0f, 1.0f);
        hudSmall.draw(r, line2,
                panelX + (panelW - w2) * 0.5f, panelY + 10.0f + lineH,
                scale, 1.0f, 0.85f, 0.55f, 1.0f);
        hudSmall.draw(r, line3,
                panelX + (panelW - w3) * 0.5f, panelY + 12.0f + lineH * 2.0f,
                scale, 0.75f, 0.90f, 1.0f, 1.0f);
    }

    private String describeBusMode(Bus b, BusRoute route) {
        if (!b.running) {
            return "READY";
        }
        int n = route.size();
        int turnIdx = (b.turnAroundIdx >= 0 && b.turnAroundIdx < n) ? b.turnAroundIdx : n - 1;
        return (b.express ? "EXPRESS" : "LOCAL") + "   TURN @ " + (turnIdx + 1);
    }

    // ---------- 图例 / 分数 / 悬停站点 ----------

    private void drawLegend(Renderer r, int w, float y) {
        float scale = 0.5f;
        float itemGap = 24.0f;
        float dotSize = 12.0f;
        String[] labels = {"BOTH", "DOWN", "UP"};
        float[][] colors = {
            {DOT_BOTH_R, DOT_BOTH_G, DOT_BOTH_B},
            {DOT_DOWN_R, DOT_DOWN_G, DOT_DOWN_B},
            {DOT_UP_R, DOT_UP_G, DOT_UP_B}
        };
        String loopInfo = "right-click a waiting bus: dispatch";

        float textH = hudSmall.getHeight("A") * scale;
        float[] widths = new float[labels.length];
        float totalW = 0.0f;
        for (int i = 0; i < labels.length; i++) {
            widths[i] = dotSize + 6.0f + hudSmall.getWidth(labels[i]) * scale;
            totalW += widths[i];
            if (i > 0) {
                totalW += itemGap;
            }
        }
        float loopW = hudSmall.getWidth(loopInfo) * scale;
        totalW += itemGap * 2.0f + loopW;

        float x = (w - totalW) * 0.5f;

        for (int i = 0; i < labels.length; i++) {
            r.quad(x, y + (textH - dotSize) * 0.5f, dotSize, dotSize,
                    colors[i][0], colors[i][1], colors[i][2], 1.0f);
            hudSmall.draw(r, labels[i], x + dotSize + 6.0f, y, scale,
                    MAP_TEXT_R, MAP_TEXT_G, MAP_TEXT_B, 1.0f);
            x += widths[i] + itemGap;
        }
        hudSmall.draw(r, loopInfo, x, y, scale,
                MAP_TEXT_R, MAP_TEXT_G, MAP_TEXT_B, 0.9f);
    }

    private void drawScore(Renderer r, int score, int h) {
        String text = "SCORE: " + score;
        float scale = 0.7f;
        float textW = hudSmall.getWidth(text) * scale;
        float textH = hudSmall.getHeight(text) * scale;
        float boxW = textW + 24.0f;
        float boxH = textH + 16.0f;
        float x = CLOCK_MARGIN_X;
        float y = h - boxH - 24.0f;

        r.quad(x, y, boxW, boxH, 0.0f, 0.0f, 0.0f, 0.55f);
        float cr = 0.10f;
        float cg = 0.35f;
        float cb = 0.55f;
        if (score > 0) {
            cr = 0.15f;
            cg = 0.65f;
            cb = 0.35f;
        } else if (score < 0) {
            cr = 0.85f;
            cg = 0.25f;
            cb = 0.25f;
        }
        r.quad(x, y, 4.0f, boxH, cr, cg, cb, 1.0f);
        hudSmall.draw(r, text,
                x + 12.0f,
                y + (boxH - textH) * 0.5f,
                scale, 1.0f, 1.0f, 1.0f, 1.0f);
    }

    private void drawHoveredStation(Renderer r, BusSimulation simulation, Input input,
                                    float leftMargin, float usable, float lineY) {
        BusRoute route = simulation.getRoute();
        float mx = input.getMouseX();
        float my = input.getMouseY();

        float total = route.totalDistance();
        int hovered = -1;
        float hoveredX = 0f;

        for (int i = 0; i < route.size(); i++) {
            float t = total > 0f ? route.distanceAt(i) / total : 0f;
            float x = leftMargin + t * usable;
            if (Math.abs(mx - x) <= 16f && Math.abs(my - lineY) <= 24f) {
                hovered = i;
                hoveredX = x;
                break;
            }
        }

        if (hovered < 0) {
            return;
        }

        String name = route.stations[hovered];
        String dirLabel;
        switch (route.directionAt(hovered)) {
            case DOWN_ONLY:
                dirLabel = "DOWN";
                break;
            case UP_ONLY:
                dirLabel = "UP";
                break;
            default:
                dirLabel = "BOTH";
                break;
        }

        int waitingCount = simulation.getWaitingPassengers()[hovered].size();
        String info;
        if (hovered > 0) {
            float d = route.distanceAt(hovered) - route.distanceAt(hovered - 1);
            info = name + "   +" + formatDistance(d) + "   " + dirLabel
                    + "   WAITING: " + waitingCount;
        } else {
            info = name + "   " + dirLabel + "   WAITING: " + waitingCount;
        }

        float scale = 0.55f;
        float textW = hudSmall.getWidth(info) * scale;
        float textH = hudSmall.getHeight(info) * scale;
        float panelW = textW + 40.0f;
        float panelH = textH + 28.0f;
        float px = hoveredX - panelW * 0.5f;
        float py = lineY - panelH - 56.0f;

        if (py < 10.0f) {
            py = lineY + 56.0f;
        }

        int screenW = r.getScreenWidth();
        if (px < 10.0f) {
            px = 10.0f;
        }
        if (px + panelW > screenW - 10.0f) {
            px = screenW - panelW - 10.0f;
        }

        r.quad(px - 2.0f, py - 2.0f, panelW + 4.0f, panelH + 4.0f, 0.10f, 0.35f, 0.55f, 0.9f);
        r.quad(px, py, panelW, panelH, 0.05f, 0.10f, 0.16f, 0.95f);
        hudSmall.drawCentered(r, info, px + panelW * 0.5f, py + (panelH - textH) * 0.5f,
                scale, 1, 1, 1, 1);
    }

    private static String formatDistance(float meters) {
        if (meters >= 1000f) {
            return String.format("%.2f KM", meters / 1000f);
        }
        return String.format("%.0f M", meters);
    }

    public void dispose() {
        hud.dispose();
        hudSmall.dispose();
    }
}
