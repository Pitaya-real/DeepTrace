package com.deeptrace.client.modules;

import com.deeptrace.client.module.Category;
import com.deeptrace.client.module.Module;
import com.deeptrace.client.render.Render;
import com.deeptrace.client.setting.BooleanSetting;
import com.deeptrace.client.setting.ColorSetting;
import com.deeptrace.client.setting.ModeSetting;
import com.deeptrace.client.setting.NumberSetting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Quét chunk: chép section trên luồng chính, phân tích trên luồng nền. */
public class BaseFinderModule extends Module {
    private static final int UNDERGROUND_Y = 50;
    private static final long RESCAN_MS = 15_000;

    private final ModeSetting mode = add(new ModeSetting("Chế độ", "Cổ điển", "Nâng cao"));
    private final BooleanSetting objects = add(new BooleanSetting("Đánh dấu vật thể", true));
    private final BooleanSetting details = add(new BooleanSetting("Bảng chi tiết", true));
    private final NumberSetting hideNear = add(new NumberSetting("Ẩn bảng khi gần (m)", 5, 0, 64, 1));
    private final NumberSetting range = add(new NumberSetting("Tầm vật thể", 128, 16, 512, 16));
    private final BooleanSetting fill = add(new BooleanSetting("Tô vùng", true));
    private final NumberSetting height = add(new NumberSetting("Độ cao vùng", 60, 4, 200, 4));
    private final NumberSetting size = add(new NumberSetting("Cỡ bảng (%)", 90, 50, 200, 5));
    private final NumberSetting opacity = add(new NumberSetting("Độ đậm bảng (%)", 96, 10, 100, 1));
    private final ColorSetting color = add(new ColorSetting("Màu vùng", "#FFC447FF"));

    private enum Kind { STORAGE, LIGHT, TERRAIN }

    private record Find(BlockPos pos, Kind kind) {}

    private record Result(List<Find> finds, int storage, int light, int terrain, int score, int minY, long time) {}

    private record Section(PalettedContainer<BlockState> states, int baseY) {}

    private record ChunkKey(int x, int z) {}

    private final Map<ChunkKey, Result> results = new ConcurrentHashMap<>();
    private final Map<ChunkKey, Long> requested = new HashMap<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "deeptrace-scan");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private volatile int generation;
    private ClientLevel level;
    private String signature = "";
    private List<Find> visible = List.of();
    private int ticks;

    public BaseFinderModule() {
        super("basefinder", "Tìm căn cứ", "Phân tích địa hình, ánh sáng và cây cối", Category.SEARCH, -1);
    }

    @Override
    protected void onDisable() {
        reset();
    }

    private void reset() {
        generation++;
        results.clear();
        requested.clear();
        visible = List.of();
    }

    @Override
    public void onTick() {
        String current = mode.get();
        if (mc.level != level || !current.equals(signature)) {
            level = mc.level;
            signature = current;
            reset();
        }
        queueScans();
        if (++ticks % 10 == 0) refresh();
    }

    private void queueScans() {
        int radius = Math.min(mc.options.getEffectiveRenderDistance(), range.asInt() / 16 + 1);
        int px = mc.player.chunkPosition().x;
        int pz = mc.player.chunkPosition().z;
        long now = System.currentTimeMillis();
        int budget = 2; // số chunk tối đa mỗi tick
        for (int r = 0; r <= radius && budget > 0; r++) {
            for (int dx = -r; dx <= r && budget > 0; dx++) {
                for (int dz = -r; dz <= r && budget > 0; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    ChunkKey key = new ChunkKey(px + dx, pz + dz);
                    Long last = requested.get(key);
                    if (last != null && now - last < RESCAN_MS) continue;
                    if (!(level.getChunkSource().getChunk(key.x, key.z, ChunkStatus.FULL, false)
                            instanceof LevelChunk chunk)) continue;
                    requested.put(key, now);
                    submit(key, chunk);
                    budget--;
                }
            }
        }
    }

    private void submit(ChunkKey key, LevelChunk chunk) {
        boolean advanced = mode.get().equals("Nâng cao");
        boolean overworld = level.dimension() == Level.OVERWORLD;
        List<Section> sections = new ArrayList<>();
        LevelChunkSection[] all = chunk.getSections();
        for (int i = 0; i < all.length; i++) {
            LevelChunkSection section = all[i];
            if (section.hasOnlyAir()) continue;
            if (!section.getStates().maybeHas(s -> classify(s, 0, advanced, overworld) != null)) continue;
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            sections.add(new Section(section.getStates().copy(), baseY));
        }
        int gen = generation;
        worker.execute(() -> {
            Result result = analyze(key, sections, advanced, overworld);
            if (gen != generation) return;
            if (result.finds.isEmpty()) results.remove(key);
            else results.put(key, result);
        });
    }

    private static Result analyze(ChunkKey key, List<Section> sections, boolean advanced, boolean overworld) {
        List<Find> finds = new ArrayList<>();
        int storage = 0, light = 0, terrain = 0, minY = Integer.MAX_VALUE;
        for (Section section : sections) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int worldY = section.baseY + y;
                        Kind kind = classify(section.states.get(x, y, z), worldY, advanced, overworld);
                        if (kind == null) continue;
                        if (kind == Kind.STORAGE) storage++;
                        else if (kind == Kind.LIGHT) light++;
                        else terrain++;
                        minY = Math.min(minY, worldY);
                        if (finds.size() < 128) {
                            finds.add(new Find(new BlockPos(key.x * 16 + x, worldY, key.z * 16 + z), kind));
                        }
                    }
                }
            }
        }
        int score = storage * 3 + Math.min(light, 20) + Math.min(terrain, 20);
        return new Result(finds, storage, light, terrain, score, minY, System.currentTimeMillis());
    }

    private static Kind classify(BlockState state, int y, boolean advanced, boolean overworld) {
        Block block = state.getBlock();
        if (block instanceof ChestBlock || block instanceof BarrelBlock || block instanceof HopperBlock
                || block instanceof ShulkerBoxBlock || block instanceof SpawnerBlock
                || block instanceof AbstractFurnaceBlock || block instanceof CrafterBlock
                || block instanceof EnderChestBlock || block instanceof DispenserBlock) {
            return Kind.STORAGE;
        }
        if (!advanced) return null;
        if (overworld && y < UNDERGROUND_Y
                && (block == Blocks.TORCH || block == Blocks.WALL_TORCH || block == Blocks.LANTERN
                        || block == Blocks.GLOWSTONE || block == Blocks.SEA_LANTERN
                        || block == Blocks.REDSTONE_LAMP || block == Blocks.JACK_O_LANTERN)) {
            return Kind.LIGHT;
        }
        if (state.is(BlockTags.BEDS) || block == Blocks.CRAFTING_TABLE || block == Blocks.ENCHANTING_TABLE
                || block == Blocks.BREWING_STAND || block == Blocks.BEACON || block == Blocks.FARMLAND
                || state.is(BlockTags.ANVIL) || state.is(BlockTags.SAPLINGS)
                || (block instanceof LeavesBlock && state.getValue(LeavesBlock.PERSISTENT))) {
            return Kind.TERRAIN;
        }
        return null;
    }

    /** Gom danh sách vật thể gần nhất để vẽ, đồng thời bỏ chunk ngoài tầm. */
    private void refresh() {
        double max = range.get();
        results.keySet().removeIf(k -> horizontal(k) > max + 16);
        requested.keySet().removeIf(k -> horizontal(k) > max + 16);
        Vec3 eye = mc.player.position();
        visible = results.values().stream()
                .flatMap(r -> r.finds.stream())
                .filter(f -> f.pos.getCenter().distanceTo(eye) <= max)
                .sorted(Comparator.comparingDouble((Find f) -> f.pos.getCenter().distanceToSqr(eye)))
                .limit(400)
                .toList();
    }

    private double horizontal(ChunkKey k) {
        return Math.hypot(k.x * 16 + 8 - mc.player.getX(), k.z * 16 + 8 - mc.player.getZ());
    }

    private boolean isSuspicious(Result r) {
        return r.score >= 6;
    }

    public int suspiciousCount() {
        return (int) results.entrySet().stream()
                .filter(e -> isSuspicious(e.getValue()) && horizontal(e.getKey()) <= range.get())
                .count();
    }

    @Override
    public void onRenderWorld() {
        if (objects.value) {
            for (Find find : visible) {
                int c = find.kind == Kind.STORAGE ? color.argb()
                        : find.kind == Kind.LIGHT ? 0xFFFFF176 : 0xFF7CE38B;
                Render.box(new AABB(find.pos), c, 1.5f);
            }
        }
        results.forEach((key, result) -> {
            if (!isSuspicious(result) || horizontal(key) > range.get()) return;
            double x = key.x * 16;
            double z = key.z * 16;
            AABB box = new AABB(x, result.minY, z, x + 16, result.minY + height.get(), z + 16);
            if (fill.value) Render.filledBox(box, color.argb(), 2f);
            else Render.box(box, color.argb(), 2f);
        });
    }

    @Override
    public void onRenderHud(GuiGraphics g) {
        results.forEach((key, result) -> {
            if (!isSuspicious(result)) return;
            double distance = horizontal(key);
            if (distance > range.get() || distance < hideNear.get()) return;
            List<String> lines = new ArrayList<>();
            lines.add("Vùng nghi vấn · " + (int) distance + " m");
            if (details.value) {
                lines.add("Chứa đồ/máy " + result.storage + " · Đèn " + result.light + " · Dấu vết " + result.terrain);
                lines.add("X " + (key.x * 16 + 8) + " Y " + result.minY + " Z " + (key.z * 16 + 8));
            }
            Vec3 anchor = new Vec3(key.x * 16 + 8, result.minY + Math.min(height.get(), 8), key.z * 16 + 8);
            Render.label(g, anchor, lines, (float) (size.get() / 100), (float) (opacity.get() / 100), color.argb());
        });
    }
}
