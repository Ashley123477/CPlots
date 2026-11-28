package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.*;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.event.CombatLogEvent;
import com.ashley.cplots.packet.*;
import com.ashley.cplots.registry.*;
import com.ashley.cplots.screen.GeometryOptionsInput;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@GameTestHolder("cplots_eighth_review") @PrefixGameTestTemplate(false)
public final class EighthReviewGameTests {
    private static final class CapturedConnection extends ServerGamePacketListenerImpl {
        final List<Packet<?>> sent = new ArrayList<>();
        CapturedConnection(ServerPlayer player) {
            super(player.server, new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }
        @Override public void send(Packet<?> packet) { sent.add(packet); }
        @Override public void send(Packet<?> packet, PacketSendListener listener) { sent.add(packet); }
    }
    private static ServerPlayer player(ServerLevel level, BlockPos pos, GameType mode) {
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "review_actor"), ClientInformation.createDefault()) {
            @Override public boolean hasPermissions(int permission) { return permission <= 2; }
        };
        new CapturedConnection(player); player.gameMode.changeGameModeForPlayer(mode);
        player.setPos(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5); return player;
    }
    private interface Scenario { void run(RegionProfile profile) throws Exception; }
    private static void withPvp(GameTestHelper h, Scenario scenario) throws Exception {
        var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(1, 2, 1));
        var profile = new RegionProfile(level, new Location(level, pos)); profile.setGlobal(true); profile.setPriority(Integer.MAX_VALUE);
        profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW;
        var key = new RegionHelper.RegionKey(level.dimension(), pos); var previous = RegionHelper.allProfiles.put(key, profile);
        boolean enabled = CPlotsConfig.COMMON.enablePVPLoggingDeath.get();
        try { CPlotsConfig.COMMON.enablePVPLoggingDeath.set(true); scenario.run(profile); }
        finally {
            CPlotsConfig.COMMON.enablePVPLoggingDeath.set(enabled);
            if (previous == null) RegionHelper.allProfiles.remove(key); else RegionHelper.allProfiles.put(key, previous);
        }
    }
    private static void logout(ServerPlayer player) { new CombatLogEvent().onPlayerLoggedOutEvent(new PlayerEvent.PlayerLoggedOutEvent(player)); }
    @GameTest(templateNamespace="cplots_eighth_review", template="test_empty")
    public static void logoutKillsFreshProtectedSurvivalPlayerThroughNormalDeathAndSave(GameTestHelper h) throws Exception {
        withPvp(h, profile -> {
            var level = h.getLevel(); var player = player(level, h.absolutePos(new BlockPos(1, 2, 1)), GameType.SURVIVAL);
            var spawn = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); spawn.setAccessible(true);
            h.assertTrue(spawn.getInt(player) > 0, "Regression player lost native join protection");
            for (var tag : List.of(DamageTypeTags.BYPASSES_INVULNERABILITY, DamageTypeTags.BYPASSES_COOLDOWN,
                    DamageTypeTags.BYPASSES_ARMOR, DamageTypeTags.BYPASSES_EFFECTS))
                h.assertTrue(DamageSourceRegistry.COMBAT_LOG.is(tag), "Combat-log damage tag was not loaded: " + tag);
            player.setInvulnerable(true); player.invulnerableTime = 20;
            var lastHurt = LivingEntity.class.getDeclaredField("lastHurt"); lastHurt.setAccessible(true); lastHurt.setFloat(player, Float.MAX_VALUE);
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 4)); player.setAbsorptionAmount(100);
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            boolean keep = level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
            try {
                level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true, level.getServer());
                h.assertTrue(CombatLogEvent.penalizesLogout(player), "Expected survival penalty was disabled"); logout(player);
                h.assertTrue(player.isDeadOrDying() && player.getHealth() <= 0, "Join protection/defenses prevented logout death");
                h.assertTrue(((CapturedConnection) player.connection).sent.stream().anyMatch(packet -> packet instanceof ClientboundPlayerCombatKillPacket), "Normal death handling did not send the death packet");
                h.assertTrue(player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && player.getOffhandItem().getCount() == 1, "Logout penalty consumed a totem instead of bypassing it");
                h.assertValueEqual(player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue(), 0, "Logout penalty damaged armor");
                var saved = player.saveWithoutId(new CompoundTag());
                h.assertTrue(saved.getFloat("Health") <= 0, "Native player save lost the death");
                var reloaded = player(level, player.blockPosition(), GameType.SURVIVAL); reloaded.load(saved);
                h.assertTrue(reloaded.isDeadOrDying(), "Native player reload revived the penalized player");
            } finally { level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(keep, level.getServer()); }
        }); h.succeed();
    }
    @GameTest(templateNamespace="cplots_eighth_review", template="test_empty")
    public static void logoutKeepsCreativeSpectatorDisabledAndNonPvpPlayersAlive(GameTestHelper h) throws Exception {
        withPvp(h, profile -> {
            var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(1, 2, 1));
            for (GameType mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
                var player = player(level, pos, mode); logout(player);
                h.assertTrue(player.isAlive() && player.getHealth() == 20, "Exempt mode was penalized: " + mode);
            }
            var player = player(level, pos, GameType.SURVIVAL); CPlotsConfig.COMMON.enablePVPLoggingDeath.set(false); logout(player);
            h.assertTrue(player.isAlive() && player.getHealth() == 20, "Disabled penalty killed a player");
            CPlotsConfig.COMMON.enablePVPLoggingDeath.set(true);
            for (var rule : List.of(RegionRuleSet.RuleOverrideType.PREVENT, RegionRuleSet.RuleOverrideType.OFF)) {
                profile.getRuleSet().ruleSets[5] = rule; logout(player);
                h.assertTrue(player.isAlive() && player.getHealth() == 20, "Non-PvP rule killed a player: " + rule);
            }
        }); h.succeed();
    }
    private static NetworkEvent.Context context(ServerPlayer operator) {
        var payload = (IPayloadContext) Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(), new Class<?>[]{IPayloadContext.class}, (proxy, method, args) -> {
            if (method.getName().equals("player")) return operator;
            if (method.getName().equals("enqueueWork")) { ((Runnable) args[0]).run(); return CompletableFuture.completedFuture(null); }
            throw new UnsupportedOperationException(method.getName());
        }); return new NetworkEvent.Context(payload);
    }
    private static void send(ServerPlayer operator, MineGeneratorPacket packet) {
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try { packet.toBytes(bytes); new MineGeneratorPacket(bytes).handle(() -> context(operator)); }
        finally { bytes.release(); }
    }
    @GameTest(templateNamespace="cplots_eighth_review", template="test_empty")
    public static void fullOffsetsReachServerSyncAndNativeSaveWithoutLoadingDestination(GameTestHelper h) {
        var level = h.getLevel();
        for (int sign : new int[]{1, -1}) {
            var origin = new BlockPos(-20_000_000 * sign, 64, -20_000_000 * sign);
            level.getChunkAt(origin); var previous = level.getBlockState(origin);
            try {
                level.setBlockAndUpdate(origin, BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
                var mine = (MineGeneratorBlockEntity) level.getBlockEntity(origin);
                var values = GeometryOptionsInput.parse(level, origin,
                        new String[]{Integer.toString(40_000_000 * sign), "0", Integer.toString(40_000_000 * sign), "1", "2", "3"}, null, true);
                var destination = origin.offset(values.offset()); boolean loaded = level.hasChunkAt(destination);
                var operator = player(level, origin, GameType.CREATIVE);
                send(operator, new MineGeneratorPacket("syncregion", origin, values.offset(), values.size(), false));
                send(operator, new MineGeneratorPacket("syncouterlayer", origin, values.offset(), values.size(), true));
                h.assertTrue(mine.getRegionOffset().equals(values.offset()) && mine.getRegionSize().equals(values.size()) && mine.hasOuterLayer(), "Native handler changed full offset or shell");
                h.assertTrue(level.hasChunkAt(destination) == loaded, "Packet handling loaded the distant mine destination");
                var wire = new FriendlyByteBuf(Unpooled.buffer()); var replay = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    new MineGeneratorSyncPacket(origin, mine.getRegionOffset(), mine.getRegionSize(), mine.hasOuterLayer()).toBytes(wire);
                    new MineGeneratorSyncPacket(wire).toBytes(replay); h.assertValueEqual(replay.readBlockPos(), origin, "Sync changed origin");
                    h.assertValueEqual(new BlockPos(replay.readInt(), replay.readInt(), replay.readInt()), values.offset(), "Sync changed full offset");
                    h.assertValueEqual(replay.readBlockPos(), values.size(), "Sync changed size"); h.assertTrue(replay.readBoolean(), "Sync lost shell flag");
                } finally { wire.release(); replay.release(); }
                var saved = mine.saveWithoutMetadata(level.registryAccess());
                var restored = new MineGeneratorBlockEntity(origin, mine.getBlockState()); restored.setLevel(level); restored.loadWithComponents(saved, level.registryAccess());
                h.assertValueEqual(restored.getRegionOffset(), values.offset(), "Native mine reload lost full offset");
                send(operator, new MineGeneratorPacket("syncregion", origin, new BlockPos(67_108_864, 0, 0), values.size(), false));
                h.assertValueEqual(mine.saveWithoutMetadata(level.registryAccess()), saved, "Invalid offset wrapped to valid geometry and changed saved settings");
            } finally { level.setBlockAndUpdate(origin, previous); }
        } h.succeed();
    }
}
