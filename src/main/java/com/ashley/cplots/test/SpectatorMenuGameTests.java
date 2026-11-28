package com.ashley.cplots.test;

import com.ashley.cplots.api.util.RentAcceptorWrapper;
import com.ashley.cplots.block.*;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.screen.menu.*;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.network.payload.AdvancedOpenScreenPayload;
import java.util.*;

/** Exercises vanilla's spectator branch and the real menu-open packet path. */
@GameTestHolder("cplots_menus") @PrefixGameTestTemplate(false)
public final class SpectatorMenuGameTests {
    private static final class CapturedConnection extends ServerGamePacketListenerImpl {
        final List<Packet<?>> sent = new ArrayList<>();
        CapturedConnection(ServerPlayer player) {
            super(player.server, new Connection(PacketFlow.SERVERBOUND), player,
                    CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }
        @Override public void send(Packet<?> packet) { sent.add(packet); }
        @Override public void send(Packet<?> packet, PacketSendListener listener) { sent.add(packet); }
        boolean openedScreen() {
            return sent.stream().anyMatch(packet -> packet instanceof ClientboundOpenScreenPacket
                    || packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof AdvancedOpenScreenPayload);
        }
    }
    private static ServerPlayer player(GameTestHelper h, GameType mode) {
        var player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(),
                new GameProfile(UUID.randomUUID(), "menu_regression"), ClientInformation.createDefault()) {
            @Override public boolean hasPermissions(int level) { return level <= 2; }
        };
        new CapturedConnection(player);
        player.gameMode.changeGameModeForPlayer(mode);
        ((CapturedConnection)player.connection).sent.clear();
        return player;
    }
    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }
    private static void interact(GameTestHelper h, ServerPlayer player, BlockPos relative) {
        BlockPos pos = h.absolutePos(relative);
        player.setPos(pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5);
        player.gameMode.useItemOn(player, h.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit(pos));
    }
    private static void assertPayload(GameTestHelper h, ServerPlayer player, BlockPos pos, Class<?> menuClass) {
        var connection = (CapturedConnection)player.connection;
        var opens = connection.sent.stream().filter(packet -> packet instanceof ClientboundCustomPayloadPacket custom
                && custom.payload() instanceof AdvancedOpenScreenPayload).toList();
        h.assertValueEqual(opens.size(), 1, "Authorized " + player.gameMode.getGameModeForPlayer() + " " + menuClass.getSimpleName()
                + " interaction did not send exactly one position-bearing screen payload (server menu " + player.containerMenu.getClass().getSimpleName() + ")");
        h.assertFalse(connection.sent.stream().anyMatch(packet -> packet instanceof ClientboundOpenScreenPacket),
                "Authorized interaction sent the vanilla screen packet without extra data");
        var payload = (AdvancedOpenScreenPayload)((ClientboundCustomPayloadPacket)opens.getFirst()).payload();
        var buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(payload.additionalData()), h.getLevel().registryAccess());
        try {
            h.assertValueEqual(buffer.readBlockPos(), pos, "Menu payload omitted or changed the real block position");
            h.assertValueEqual(buffer.readableBytes(), 0, "Unexpected menu payload data");
            buffer.readerIndex(0);
            AbstractContainerMenu reconstructed = payload.menuType().create(payload.windowId(), player.getInventory(), buffer);
            h.assertTrue(menuClass.isInstance(reconstructed) && reconstructed.stillValid(player),
                    "Registered client menu factory failed with the authorized position payload");
        } finally { buffer.release(); }
        h.assertTrue(menuClass.isInstance(player.containerMenu) && player.containerMenu.stillValid(player),
                "Authorized server menu did not open or was invalid");
        player.closeContainer(); connection.sent.clear();
    }
    @GameTest(templateNamespace="cplots_menus", template="test_empty", timeoutTicks=100)
    public static void spectatorShortcutDeniesCustomMenusAndAuthorizedOpensKeepPayload(GameTestHelper h) {
        var rentPos = new BlockPos(1,1,1); var minePos = rentPos.east(2); var regionPos = rentPos.south(2);
        h.setBlock(rentPos, BlockRegistry.RENT_ACCEPTOR.get());
        h.setBlock(minePos, BlockRegistry.MINE_GENERATOR.get());
        h.setBlock(regionPos, BlockRegistry.REGION_PROTECTOR.get());
        var spectator = player(h, GameType.SPECTATOR);
        var captured = (CapturedConnection)spectator.connection;
        for (var relative : List.of(rentPos, minePos, regionPos)) {
            var pos = h.absolutePos(relative);
            var state = h.getLevel().getBlockState(pos);
            var provider = state.getMenuProvider(h.getLevel(), pos);
            if (!relative.equals(regionPos)) {
                h.assertTrue(provider != null, "Fixture lacks the vanilla menu provider shortcut");
                h.assertTrue(provider.createMenu(1, spectator.getInventory(), spectator) == null,
                        "Provider constructed a transactional/configuration menu for a spectator");
            } else h.assertTrue(provider == null, "Region Protector unexpectedly exposes a container provider");
            // This is ServerPlayerGameMode's actual spectator branch, not helper.useBlock/handleUse.
            interact(h, spectator, relative);
            h.assertTrue(spectator.containerMenu == spectator.inventoryMenu, "Spectator acquired a custom menu");
            h.assertFalse(captured.openedScreen(), "Spectator shortcut sent a client-crashing screen packet");
            h.assertTrue(spectator.openMenu(provider).isEmpty(), "Direct spectator provider open bypassed denial");
            h.assertFalse(captured.openedScreen(), "Direct spectator open sent a screen packet");
            InteractionResult result;
            if (state.getBlock() instanceof RentAcceptorBlock rent) result = rent.handleUse(state, h.getLevel(), pos, spectator, InteractionHand.MAIN_HAND, hit(pos));
            else if (state.getBlock() instanceof MineGeneratorBlock mine) result = mine.handleUse(state, h.getLevel(), pos, spectator, InteractionHand.MAIN_HAND, hit(pos));
            else result = ((RegionProtectorBlock)state.getBlock()).handleUse(state, h.getLevel(), pos, spectator, InteractionHand.MAIN_HAND, hit(pos));
            h.assertValueEqual(result, InteractionResult.FAIL, "Direct spectator configuration interaction was allowed");
        }
        var rent = (RentAcceptorBlockEntity)h.getBlockEntity(rentPos);
        h.assertTrue(new RentAcceptorWrapper(rent).createMenu(1, spectator.getInventory(), spectator) == null,
                "Rent wrapper bypassed spectator denial");
        var operator = player(h, GameType.CREATIVE); operator.setShiftKeyDown(true);
        operator.setPose(net.minecraft.world.entity.Pose.CROUCHING);
        interact(h, operator, rentPos); assertPayload(h, operator, h.absolutePos(rentPos), RentAcceptorMenu.class);
        interact(h, operator, minePos); assertPayload(h, operator, h.absolutePos(minePos), MineGeneratorMenu.class);
        var resident = player(h, GameType.SURVIVAL);
        interact(h, resident, rentPos); assertPayload(h, resident, h.absolutePos(rentPos), RentAcceptorMenu.class);
        h.succeed();
    }
}
