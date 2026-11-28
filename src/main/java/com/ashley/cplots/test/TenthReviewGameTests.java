package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.*;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.event.CombatLogEvent;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cplots_tenth_review") @PrefixGameTestTemplate(false)
public final class TenthReviewGameTests {
    private static final class CapturedConnection extends ServerGamePacketListenerImpl {
        final List<Packet<?>> sent = new ArrayList<>();
        CapturedConnection(ServerPlayer player) {
            super(player.server, new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }
        @Override public void send(Packet<?> packet) { sent.add(packet); }
        @Override public void send(Packet<?> packet, PacketSendListener listener) { sent.add(packet); }
    }
    private static ServerPlayer player(ServerLevel level, BlockPos pos, GameType mode) {
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "tenth_actor"), ClientInformation.createDefault()) {
            @Override public boolean hasPermissions(int permission) { return permission <= 2; }
        };
        new CapturedConnection(player); player.gameMode.changeGameModeForPlayer(mode);
        player.setPos(Vec3.atCenterOf(pos)); return player;
    }
    private interface Scenario { void run(RegionProfile profile, BlockPos pos) throws Exception; }
    private static void withRegion(GameTestHelper h, Scenario scenario) throws Exception {
        var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var profile = new RegionProfile(level, new Location(level, pos));
        profile.setOffset(new Location(level, -2, -2, -2)); profile.setSize(new Location(level, 5, 5, 5));
        profile.setPriority(Integer.MAX_VALUE);
        var key = new RegionHelper.RegionKey(level.dimension(), pos); var previous = RegionHelper.allProfiles.put(key, profile);
        try { scenario.run(profile, pos); }
        finally {
            if (previous == null) RegionHelper.allProfiles.remove(key); else RegionHelper.allProfiles.put(key, previous);
            level.getEntitiesOfClass(ItemEntity.class, profile.getRegion()).forEach(Entity::discard);
        }
    }
    private static Projectile projectile(EntityType<?> type, ServerLevel level, Entity owner, BlockPos pos) {
        var projectile = (Projectile) type.create(level); projectile.setOwner(owner);
        projectile.setPos(Vec3.atCenterOf(pos)); projectile.setDeltaMovement(0, 0, 2); return projectile;
    }
    private static boolean impact(Projectile projectile, Entity target) throws Exception {
        var result = new EntityHitResult(target);
        boolean cancelled = EventHooks.onProjectileImpact(projectile, result);
        if (!cancelled) {
            var hit = Projectile.class.getDeclaredMethod("hitTargetOrDeflectSelf", HitResult.class);
            hit.setAccessible(true); hit.invoke(projectile, result);
        }
        return cancelled;
    }
    @GameTest(templateNamespace="cplots_tenth_review", template="test_empty")
    public static void allPlayerProjectileTypesProtectFrameContentsAndEmptyFrames(GameTestHelper h) throws Exception {
        withRegion(h, (profile, pos) -> {
            var level = h.getLevel(); var player = player(level, pos, GameType.SURVIVAL);
            profile.getRuleSet().ruleSets[3] = RegionRuleSet.RuleOverrideType.PREVENT;
            for (var type : List.of(EntityType.ARROW, EntityType.SPECTRAL_ARROW, EntityType.TRIDENT)) {
                for (boolean occupied : List.of(true, false)) {
                    var frame = new ItemFrame(level, pos, Direction.NORTH);
                    if (occupied) frame.setItem(new ItemStack(Items.DIAMOND));
                    var projectile = projectile(type, level, player, pos);
                    try {
                        h.assertTrue(impact(projectile, frame), "Protected impact was allowed: " + type);
                        h.assertFalse(frame.isRemoved(), "Protected frame was destroyed: " + type);
                        h.assertTrue(occupied ? frame.getItem().is(Items.DIAMOND) : frame.getItem().isEmpty(), "Protected frame contents changed: " + type);
                    } finally { frame.discard(); projectile.discard(); }
                }
            }
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, profile.getRegion()).isEmpty(), "Blocked projectiles produced item drops");
        }); h.succeed();
    }
    @GameTest(templateNamespace="cplots_tenth_review", template="test_empty")
    public static void projectilePermissionsPreserveAllowedHitsOwnersAndSeparatePvpRules(GameTestHelper h) throws Exception {
        withRegion(h, (profile, pos) -> {
            var level = h.getLevel(); var player = player(level, pos, GameType.SURVIVAL);
            var frame = new ItemFrame(level, pos, Direction.NORTH);
            try {
                for (var rule : List.of(RegionRuleSet.RuleOverrideType.OFF, RegionRuleSet.RuleOverrideType.ALLOW)) {
                    profile.getRuleSet().ruleSets[3] = rule;
                    frame.setItem(new ItemStack(Items.DIAMOND));
                    var arrow = projectile(EntityType.SPECTRAL_ARROW, level, player, pos);
                    try {
                        h.assertFalse(impact(arrow, frame), "Allowed frame impact was blocked: " + rule);
                        h.assertTrue(frame.getItem().isEmpty(), "Allowed projectile did not run native frame damage");
                    } finally { arrow.discard(); }
                }
                profile.getRuleSet().ruleSets[3] = RegionRuleSet.RuleOverrideType.PREVENT;
                var mob = EntityType.SKELETON.create(level);
                var admin = player(level, pos, GameType.CREATIVE);
                // Ownerless shots (dispensers) are an anonymous actor, like ownerless blasts; mobs and admins stay vanilla.
                var dispensed = projectile(EntityType.SPECTRAL_ARROW, level, null, pos);
                try { h.assertTrue(EventHooks.onProjectileImpact(dispensed, new EntityHitResult(frame)), "Ownerless projectile broke a protected frame"); }
                finally { dispensed.discard(); }
                for (Entity owner : Arrays.asList(mob, admin)) {
                    var arrow = projectile(EntityType.SPECTRAL_ARROW, level, owner, pos);
                    try { h.assertFalse(EventHooks.onProjectileImpact(arrow, new EntityHitResult(frame)), "Mob/admin projectile was newly restricted"); }
                    finally { arrow.discard(); }
                }
                mob.discard();
                var arrow = projectile(EntityType.SPECTRAL_ARROW, level, player, pos);
                try {
                    h.assertFalse(EventHooks.onProjectileImpact(arrow, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)), "Block impact was treated as entity damage");
                    var victim = player(level, pos, GameType.SURVIVAL);
                    profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW;
                    h.assertFalse(EventHooks.onProjectileImpact(arrow, new EntityHitResult(victim)), "Entity rule 3 overrode allowed PvP");
                    player.setPos(Vec3.atCenterOf(pos.east(10)));
                    h.assertTrue(EventHooks.onProjectileImpact(arrow, new EntityHitResult(victim)), "PvP ignored the shooter's endpoint");
                    player.setPos(Vec3.atCenterOf(pos));
                    profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.PREVENT;
                    h.assertTrue(EventHooks.onProjectileImpact(arrow, new EntityHitResult(victim)), "Denied PvP was allowed");
                } finally { arrow.discard(); }
            } finally { frame.discard(); }
        }); h.succeed();
    }
    @GameTest(templateNamespace="cplots_tenth_review", template="test_empty")
    public static void shutdownLogoutPreservesHealthInventoryAndSaveWhileNormalLogoutStillKills(GameTestHelper h) throws Exception {
        withRegion(h, (profile, pos) -> {
            var level = h.getLevel(); var server = level.getServer();
            profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW;
            var running = MinecraftServer.class.getDeclaredField("running"); running.setAccessible(true);
            var stopped = MinecraftServer.class.getDeclaredField("stopped"); stopped.setAccessible(true);
            boolean wasRunning = running.getBoolean(server), wasStopped = stopped.getBoolean(server);
            boolean enabled = CPlotsConfig.COMMON.enablePVPLoggingDeath.get();
            boolean keep = level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
            try {
                CPlotsConfig.COMMON.enablePVPLoggingDeath.set(true);
                level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
                for (boolean[] state : List.of(new boolean[]{false, false}, new boolean[]{true, true}, new boolean[]{false, true})) {
                    var player = player(level, pos, GameType.SURVIVAL);
                    player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7)); player.giveExperienceLevels(12);
                    running.setBoolean(server, state[0]); stopped.setBoolean(server, state[1]);
                    h.assertFalse(CombatLogEvent.penalizesLogout(player), "Shutdown warning/penalty policy stayed enabled");
                    new CombatLogEvent().onPlayerLoggedOutEvent(new PlayerEvent.PlayerLoggedOutEvent(player));
                    h.assertTrue(player.isAlive() && player.getHealth() == 20, "Shutdown logout killed player");
                    h.assertTrue(player.getInventory().getItem(0).getCount() == 7 && player.experienceLevel == 12, "Shutdown logout changed inventory/XP");
                    h.assertFalse(((CapturedConnection) player.connection).sent.stream().anyMatch(packet -> packet instanceof ClientboundPlayerCombatKillPacket), "Shutdown logout sent death packet");
                    var saved = player.saveWithoutId(new CompoundTag());
                    h.assertTrue(saved.getFloat("Health") == 20, "Native save persisted a shutdown death");
                    var reloaded = player(level, pos, GameType.SURVIVAL); reloaded.load(saved);
                    h.assertTrue(reloaded.isAlive() && reloaded.getInventory().getItem(0).getCount() == 7 && reloaded.experienceLevel == 12, "Shutdown player failed native reload");
                    running.setBoolean(server, wasRunning); stopped.setBoolean(server, wasStopped);
                }
                var normal = player(level, pos, GameType.SURVIVAL);
                h.assertTrue(CombatLogEvent.penalizesLogout(normal), "Normal logout penalty was disabled after shutdown checks");
                new CombatLogEvent().onPlayerLoggedOutEvent(new PlayerEvent.PlayerLoggedOutEvent(normal));
                h.assertTrue(normal.isDeadOrDying() && normal.saveWithoutId(new CompoundTag()).getFloat("Health") <= 0, "Normal PvP logout no longer kills/saves death");
            } finally {
                running.setBoolean(server, wasRunning); stopped.setBoolean(server, wasStopped);
                CPlotsConfig.COMMON.enablePVPLoggingDeath.set(enabled);
                level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(keep, server);
            }
        }); h.succeed();
    }
}
