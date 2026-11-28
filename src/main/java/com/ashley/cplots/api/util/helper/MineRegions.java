package com.ashley.cplots.api.util.helper;
import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.*;
public final class MineRegions {
    public static final int WORK_PER_TICK = 8192;
    private static int nextMine;
    private static final Map<Level, Set<MineGeneratorBlockEntity>> MINES = new IdentityHashMap<>();
    public static void add(MineGeneratorBlockEntity mine) { if (mine.getLevel() != null && !mine.getLevel().isClientSide) MINES.computeIfAbsent(mine.getLevel(), ignored -> new HashSet<>()).add(mine); }
    public static void remove(MineGeneratorBlockEntity mine) { var mines = MINES.get(mine.getLevel()); if (mines != null) { mines.remove(mine); if (mines.isEmpty()) MINES.remove(mine.getLevel()); } }
    public static boolean contains(Level level, Vec3 position) { return MINES.getOrDefault(level, Set.of()).stream().anyMatch(mine -> !mine.isRemoved() && mine.getRegion().contains(position)); }
    /** Share a hard cell budget across dimensions, rotating after each 1,024-cell slice. */
    public static int processWork(net.minecraft.server.MinecraftServer server) {
        var mines = MINES.values().stream().flatMap(Set::stream)
                .filter(mine -> !mine.isRemoved() && mine.getLevel().getServer() == server).toList();
        if (mines.isEmpty()) { nextMine = 0; return 0; }
        int used = 0, idle = 0;
        nextMine %= mines.size();
        while (used < WORK_PER_TICK && idle < mines.size()) {
            var mine = mines.get(nextMine);
            nextMine = (nextMine + 1) % mines.size();
            int progress = mine.processWork(Math.min(1024, WORK_PER_TICK - used));
            used += progress;
            idle = progress == 0 ? idle + 1 : 0;
        }
        return used;
    }
    public static void tickWork(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) { processWork(event.getServer()); }
    public static void clear() { MINES.clear(); nextMine = 0; }
}
