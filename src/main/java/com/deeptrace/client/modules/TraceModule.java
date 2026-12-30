package com.deeptrace.client.modules;

import com.deeptrace.client.gui.ToastManager;
import com.deeptrace.client.module.Category;
import com.deeptrace.client.module.Module;
import com.deeptrace.client.render.Render;
import com.deeptrace.client.setting.BooleanSetting;
import com.deeptrace.client.setting.NumberSetting;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ước lượng "tuổi" thực thể từ Entity ID: server cấp ID tăng dần, nên
 * tuổi ≈ (ID mới nhất - ID của thực thể) / tốc độ tăng ID.
 * Đây chỉ là phỏng đoán, độ chính xác phụ thuộc vào server.
 */
public class TraceModule extends Module {
    private static final int CYAN = 0xFF35E0E0;

    private final NumberSetting required = add(new NumberSetting("Số ô cần (100%)", 20, 5, 100, 1));
    private final NumberSetting signAge = add(new NumberSetting("Ngưỡng dấu hiệu (s)", 120, 30, 3600, 10));
    private final NumberSetting clueAge = add(new NumberSetting("Ngưỡng manh mối (s)", 30, 5, 600, 5));
    private final NumberSetting manualRate = add(new NumberSetting("ID/giây (0 = tự đo)", 0, 0, 500, 1));
    private final BooleanSetting showLog = add(new BooleanSetting("Hiện log", true));

    private static final class Sample {
        final String name;
        final int id;
        final int delta;
        boolean logged;

        Sample(String name, int id, int delta) {
            this.name = name;
            this.id = id;
            this.delta = delta;
        }
    }

    private record Cell(int x, int z) {}

    private record Region(Cell center, int ids, int maxAge) {}

    private final List<Entity> pending = new ArrayList<>();
    private final Set<Integer> seen = new HashSet<>();
    private final Map<Cell, List<Sample>> cells = new HashMap<>();
    private final Deque<long[]> rateHistory = new ArrayDeque<>();
    private final LinkedList<String> log = new LinkedList<>();
    private ClientLevel level;
    private int maxId;
    private int ticks;
    private double rate;
    private int signs;
    private int clues;
    private int narrowCount;
    private Region region;
    private Vec3 guide;

    public TraceModule() {
        super("trace", "Truy vết", "Khoanh vùng dấu hiệu hoạt động của người chơi", Category.SEARCH, -1);
    }

    public int signCount() {
        return signs;
    }

    public void onEntityLoad(Entity entity) {
        pending.add(entity);
    }

    @Override
    protected void onDisable() {
        clearSamples();
    }

    private void clearSamples() {
        cells.clear();
        log.clear();
        region = null;
        guide = null;
        narrowCount = signs = clues = 0;
    }

    /** Chạy mỗi tick kể cả khi module tắt, để mốc "lần đầu nhìn thấy" luôn đúng. */
    public void backgroundTick() {
        if (mc.level != level) {
            level = mc.level;
            seen.clear();
            rateHistory.clear();
            clearSamples();
            maxId = 0;
            rate = 0;
            // Giữ lại các thực thể đã nạp cho thế giới mới
            pending.removeIf(e -> e.level() != level);
        }
        if (level == null || mc.player == null) return;

        // Cập nhật ID tham chiếu trước, rồi mới tính Δ
        for (Entity e : pending) maxId = Math.max(maxId, e.getId());
        for (Entity e : pending) {
            boolean tracked = e instanceof Mob || e instanceof ArmorStand || e instanceof ItemFrame;
            if (!tracked || !seen.add(e.getId())) continue;
            Cell cell = new Cell(e.chunkPosition().x, e.chunkPosition().z);
            List<Sample> list = cells.computeIfAbsent(cell, c -> new ArrayList<>());
            if (list.size() < 64) list.add(new Sample(e.getName().getString(), e.getId(), maxId - e.getId()));
        }
        pending.clear();

        if (++ticks % 20 == 0) {
            updateRate();
            if (isEnabled()) analyze();
        }
    }

    private void updateRate() {
        long now = System.currentTimeMillis();
        if (rateHistory.isEmpty() || maxId > rateHistory.peekLast()[1]) rateHistory.add(new long[] {now, maxId});
        while (rateHistory.size() > 2 && now - rateHistory.peekFirst()[0] > 600_000) rateHistory.removeFirst();
        if (manualRate.get() > 0) {
            rate = manualRate.get();
            return;
        }
        long[] first = rateHistory.peekFirst();
        long[] last = rateHistory.peekLast();
        if (first != null && last != null && last[0] - first[0] >= 30_000 && last[1] > first[1]) {
            rate = (last[1] - first[1]) * 1000.0 / (last[0] - first[0]);
        }
    }

    private int age(Sample s) {
        return rate > 0 ? (int) Math.round(s.delta / rate) : 0;
    }

    private int progress() {
        return Math.min(100, cells.size() * 100 / required.asInt());
    }

    private void addLog(String line) {
        log.addLast(line);
        while (log.size() > 6) log.removeFirst();
    }

    private void analyze() {
        signs = clues = 0;
        guide = null;
        if (rate <= 0) return;

        Map<Cell, Double> weights = new HashMap<>();
        int logged = 0;
        double sumX = 0, sumZ = 0, sum = 0;
        for (Map.Entry<Cell, List<Sample>> entry : cells.entrySet()) {
            for (Sample s : entry.getValue()) {
                int age = age(s);
                if (age < clueAge.asInt()) continue;
                if (age >= signAge.asInt()) signs++;
                else clues++;
                double w = Math.log1p(age);
                weights.merge(entry.getKey(), w, Double::sum);
                sumX += (entry.getKey().x * 16 + 8) * w;
                sumZ += (entry.getKey().z * 16 + 8) * w;
                sum += w;
                if (!s.logged && logged < 3) {
                    s.logged = true;
                    logged++;
                    addLog("Truy vết · " + s.name + " · " + age + "s · Δ " + s.delta + " · ID " + s.id);
                }
            }
        }
        if (sum <= 0) return;
        guide = new Vec3(sumX / sum, mc.player.getY(), sumZ / sum);
        if (progress() < 100) return;

        // Tìm ô tâm có tổng điểm 3×3 cao nhất
        Cell best = null;
        double bestScore = 0;
        for (Cell cell : weights.keySet()) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Cell center = new Cell(cell.x + dx, cell.z + dz);
                    double score = score(weights, center);
                    if (score > bestScore) {
                        bestScore = score;
                        best = center;
                    }
                }
            }
        }
        if (best == null) return;
        // Chỉ đổi vùng khi điểm mới hơn hẳn, tránh nhảy qua lại
        boolean moved = region == null || (!region.center.equals(best) && bestScore > score(weights, region.center) * 1.1);
        Cell center = moved ? best : region.center;

        int ids = 0;
        int maxAge = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (Sample s : cells.getOrDefault(new Cell(center.x + dx, center.z + dz), List.of())) {
                    ids++;
                    maxAge = Math.max(maxAge, age(s));
                }
            }
        }
        region = new Region(center, ids, maxAge);
        if (moved) {
            String text = "Thu hẹp #" + (++narrowCount) + " · X " + (center.x * 16 + 8) + " Z " + (center.z * 16 + 8);
            addLog("Truy vết · " + text);
            ToastManager.show("✔ DeepTrace / " + text);
        }
    }

    private static double score(Map<Cell, Double> weights, Cell center) {
        double total = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                total += weights.getOrDefault(new Cell(center.x + dx, center.z + dz), 0.0);
            }
        }
        return total;
    }

    private Vec3 regionCenter() {
        return new Vec3(region.center.x * 16 + 8, mc.player.getY(), region.center.z * 16 + 8);
    }

    private double horizontalDistance(Vec3 to) {
        return Math.hypot(to.x - mc.player.getX(), to.z - mc.player.getZ());
    }

    @Override
    public void onRenderWorld() {
        if (region == null) return;
        double x = (region.center.x - 1) * 16;
        double z = (region.center.z - 1) * 16;
        double low = level.getMinY();
        double high = Math.max(100, mc.player.getY() + 10);
        Render.box(new AABB(x, low, z, x + 48, high, z + 48), CYAN, 3f);
        for (int i = 16; i < 48; i += 16) {
            Render.line(new Vec3(x + i, high, z), new Vec3(x + i, high, z + 48), 0x9035E0E0, 1.5f);
            Render.line(new Vec3(x, high, z + i), new Vec3(x + 48, high, z + i), 0x9035E0E0, 1.5f);
        }
        Render.line(new Vec3(x + 24, low, z + 24), new Vec3(x + 24, 320, z + 24), CYAN, 4f);
    }

    @Override
    public void onRenderHud(GuiGraphics g) {
        drawStatus(g);
        drawRadar(g);
        if (region != null) {
            Vec3 c = regionCenter();
            Render.label(g, c.add(0, 2, 0), List.of(
                    "Vùng #" + narrowCount + " · " + region.ids + " ID",
                    "3×3 · " + (int) horizontalDistance(c) + " m",
                    "~" + region.maxAge + "s · X " + (int) c.x + " Z " + (int) c.z), 1f, 0.9f, CYAN);
        }
        if (showLog.value) {
            int y = g.guiHeight() - 50 - log.size() * 10;
            for (String line : log) {
                g.fill(4, y - 1, 10 + mc.font.width(line), y + 9, 0x90000000);
                g.drawString(mc.font, line, 7, y, 0xFFB8F4F4, false);
                y += 10;
            }
        }
    }

    private void drawStatus(GuiGraphics g) {
        String state = rate > 0 && progress() >= 100 ? "Đã hiệu chuẩn" : "Đang lấy mẫu · Quét khi bay";
        String count = signs + " dấu hiệu · " + clues + " manh mối";
        String hint = rate <= 0 ? "Đang đo tốc độ ID (cần ≥ 30s)"
                : region != null ? "Đã khoanh vùng · Chưa rõ Y"
                : guide != null ? "Thêm mẫu gần tâm" : "Bay để lấy thêm mẫu";
        g.fill(4, 4, 184, 42, 0xC0101419);
        g.fill(4, 4, 6, 42, CYAN);
        g.drawString(mc.font, state, 10, 8, 0xFFFFFFFF, false);
        g.drawString(mc.font, count, 10, 19, 0xFF35E0E0, false);
        g.drawString(mc.font, hint, 10, 30, 0xFF9AA4B2, false);
    }

    private void drawRadar(GuiGraphics g) {
        int width = 140;
        int x = g.guiWidth() - width - 4;
        int y = 4;
        g.fill(x, y, x + width, y + 138, 0xC0101419);
        g.drawString(mc.font, "Bản đồ ánh sáng", x + 6, y + 5, 0xFFFFFFFF, false);
        String mode = region != null ? "VÙNG" : "ĐANG QUÉT";
        g.drawString(mc.font, mode, x + width - 6 - mc.font.width(mode), y + 16, CYAN, false);

        int cx = x + width / 2;
        int cy = y + 52;
        for (int i = 0; i < 72; i++) {
            double a = Math.PI * 2 * i / 72;
            int px = cx + (int) Math.round(Math.cos(a) * 24);
            int py = cy + (int) Math.round(Math.sin(a) * 24);
            g.fill(px, py, px + 1, py + 1, CYAN);
        }
        Vec3 target = region != null ? regionCenter() : guide != null ? guide : leastSampled();
        float targetYaw = (float) Math.toDegrees(Math.atan2(-(target.x - mc.player.getX()), target.z - mc.player.getZ()));
        float relative = Mth.wrapDegrees(targetYaw - mc.player.getYRot());
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate((float) Math.toRadians(relative));
        for (int i = 0; i < 7; i++) g.fill(-i / 2 - 1, -20 + i, i / 2 + 1, -19 + i, 0xFFFFFFFF);
        g.fill(-1, -13, 1, 6, 0xFFFFFFFF);
        g.pose().popMatrix();

        String[] lines = {
            progress() + "% · Dữ liệu · " + cells.size() + " ô",
            region == null ? "Tâm · --" : "Tâm · " + (int) horizontalDistance(regionCenter()) + " m",
            region == null ? "Chưa thu hẹp" : "Đã thu hẹp còn 3×3 ô",
            region == null ? "X --  Z --" : "X " + (int) regionCenter().x + "  Z " + (int) regionCenter().z
        };
        for (int i = 0; i < lines.length; i++) {
            g.drawCenteredString(mc.font, lines[i], cx, y + 85 + i * 12, 0xFFDDE3EA);
        }
    }

    /** Hướng (trong 8 hướng) có ít ô dữ liệu nhất. */
    private Vec3 leastSampled() {
        int[] counts = new int[8];
        int px = mc.player.chunkPosition().x;
        int pz = mc.player.chunkPosition().z;
        for (Cell c : cells.keySet()) {
            int dx = c.x - px;
            int dz = c.z - pz;
            if ((dx != 0 || dz != 0) && Math.abs(dx) <= 12 && Math.abs(dz) <= 12) {
                counts[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)]++;
            }
        }
        int best = 0;
        for (int i = 1; i < 8; i++) if (counts[i] < counts[best]) best = i;
        double a = best * Math.PI / 4;
        return mc.player.position().add(Math.cos(a) * 128, 0, Math.sin(a) * 128);
    }
}
