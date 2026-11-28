package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.packet.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.api.security.SecurityHelper;
import com.ashley.ceconomy.block.entity.*;
import com.ashley.ceconomy.screen.handler.*;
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
import net.minecraft.world.entity.Pose;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.payload.AdvancedOpenScreenPayload;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@GameTestHolder("cplots_seventeenth_review") @PrefixGameTestTemplate(false)
public final class SeventeenthReviewGameTests {
    private static final String TEMPLATE="cplots_seventeenth_review";
    private static final class Captured extends ServerGamePacketListenerImpl {
        final List<Packet<?>> sent=new ArrayList<>();
        Captured(ServerPlayer player) {
            super(player.server,new Connection(PacketFlow.SERVERBOUND),player,CommonListenerCookie.createInitial(player.getGameProfile(),false));
        }
        @Override public void send(Packet<?> packet) { sent.add(packet); }
        @Override public void send(Packet<?> packet,PacketSendListener listener) { sent.add(packet); }
    }
    private static ServerPlayer actor(GameTestHelper h,BlockPos pos,GameType mode) {
        var player=new ServerPlayer(h.getLevel().getServer(),h.getLevel(),new GameProfile(UUID.randomUUID(),"creative_override"),ClientInformation.createDefault()) {
            @Override public boolean hasPermissions(int level) { return level<=0; }
        };
        new Captured(player); player.gameMode.changeGameModeForPlayer(mode); player.setPos(Vec3.atCenterOf(pos));
        ((Captured)player.connection).sent.clear(); return player;
    }
    private static BlockHitResult hit(BlockPos pos) { return new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false); }
    private static void click(GameTestHelper h,ServerPlayer player,BlockPos pos) {
        player.setPos(Vec3.atCenterOf(pos.north()));
        player.gameMode.useItemOn(player,h.getLevel(),ItemStack.EMPTY,InteractionHand.MAIN_HAND,hit(pos));
    }
    private static void packet(ServerPlayer actor,PlotPayload packet) {
        var context=(IPayloadContext)Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(),new Class<?>[]{IPayloadContext.class},(proxy,method,args)-> {
            if(method.getName().equals("player")) return actor;
            if(method.getName().equals("enqueueWork")) { ((Runnable)args[0]).run(); return CompletableFuture.completedFuture(null); }
            throw new UnsupportedOperationException(method.getName());
        });
        if(packet instanceof RegionProtectorPacket p) p.handle(()->new NetworkEvent.Context(context));
        else if(packet instanceof RentAcceptorPacket p) p.handle(()->new NetworkEvent.Context(context));
        else if(packet instanceof MineGeneratorPacket p) p.handle(()->new NetworkEvent.Context(context));
        else throw new IllegalArgumentException("Unexpected fixture packet");
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void creativeBypassesOrdinaryRulesWithoutOpAndSurvivalStaysProtected(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        level.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
        var profile=PublicInteractionGameTests.profile(h,pos,new BlockPos(2,2,2));
        var player=actor(h,pos.north(),GameType.SURVIVAL);
        try {
            h.assertFalse(PacketAccess.isAdministrator(player),"Survival has creative override");
            h.assertTrue(NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level,pos,level.getBlockState(pos),player)).isCanceled(),"Survival breaking bypassed protection");
            h.assertTrue(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,hit(pos))).isCanceled(),"Survival chest use bypassed protection");
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            h.assertFalse(player.hasPermissions(2),"Fixture has OP");
            h.assertTrue(PacketAccess.isAdministrator(player),"Creative override requires OP");
            for(int rule=0;rule<5;rule++) h.assertFalse(RegionHelper.handleEventCancellation(null,level,player,new Location(level,pos),rule),"Creative override failed for rule "+rule);
            h.assertFalse(NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level,pos,level.getBlockState(pos),player)).isCanceled(),"Creative breaking needs OP");
            h.assertFalse(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,hit(pos))).isCanceled(),"Creative chest use needs OP");
            player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
            h.assertFalse(PacketAccess.isAdministrator(player),"Spectator received creative override");
            h.assertTrue(RegionHelper.handleEventCancellation(null,level,player,new Location(level,pos),0),"Spectator received protection bypass");
        } finally { PublicInteractionGameTests.remove(profile); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void creativeControlPacketsKeepDistanceAndValidationGuards(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,2,2));
        level.setBlockAndUpdate(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.east(2),BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.south(2),BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
        var protector=(RegionProtectorBlockEntity)level.getBlockEntity(pos); protector.onLoad();
        var rent=(RentAcceptorBlockEntity)level.getBlockEntity(pos.east(2)); rent.onLoad();
        var mine=(MineGeneratorBlockEntity)level.getBlockEntity(pos.south(2));
        var player=actor(h,pos.north(),GameType.CREATIVE);
        packet(player,new RegionProtectorPacket("syncpriority",pos,42));
        h.assertValueEqual(protector.profile.getPriority(),42,"Creative region packet needs OP");
        packet(player,new RentAcceptorPacket("syncautoplotreset",rent.getBlockPos(),true));
        h.assertTrue(rent.autoPlotReset,"Creative rent options need OP");
        packet(player,new MineGeneratorPacket("syncregion",mine.getBlockPos(),BlockPos.ZERO,new BlockPos(2,2,2),true));
        h.assertValueEqual(mine.getRegionSize(),new BlockPos(2,2,2),"Creative mine packet needs OP");
        packet(player,new RegionProtectorPacket("syncpriority",pos,1_000_001));
        h.assertValueEqual(protector.profile.getPriority(),42,"Creative packet bypassed value validation");
        packet(player,new MineGeneratorPacket("syncregion",mine.getBlockPos(),BlockPos.ZERO,BlockPos.ZERO,false));
        h.assertValueEqual(mine.getRegionSize(),new BlockPos(2,2,2),"Creative packet bypassed geometry validation");
        player.setPos(Vec3.atCenterOf(pos.north(20))); packet(player,new RegionProtectorPacket("syncpriority",pos,99));
        h.assertValueEqual(protector.profile.getPriority(),42,"Creative packet bypassed distance guard");
        player.setPos(Vec3.atCenterOf(pos.north()));
        for(var mode:List.of(GameType.SURVIVAL,GameType.SPECTATOR)) {
            player.gameMode.changeGameModeForPlayer(mode); packet(player,new RegionProtectorPacket("syncpriority",pos,99));
            packet(player,new RentAcceptorPacket("syncautoplotreset",rent.getBlockPos(),false));
            h.assertValueEqual(protector.profile.getPriority(),42,"Noncreative altered region options");
            h.assertTrue(rent.autoPlotReset,"Noncreative altered rent options");
        }
        h.succeed();
    }
    private static void opened(GameTestHelper h,ServerPlayer player,BlockPos pos,Class<?> type,Boolean edit) {
        var sent=((Captured)player.connection).sent;
        var opens=sent.stream().filter(p->p instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof AdvancedOpenScreenPayload).toList();
        h.assertValueEqual(opens.size(),1,"Menu did not send exactly one extended open payload");
        h.assertFalse(sent.stream().anyMatch(p->p instanceof ClientboundOpenScreenPacket),"Menu sent position-less vanilla open packet");
        var payload=(AdvancedOpenScreenPayload)((ClientboundCustomPayloadPacket)opens.getFirst()).payload();
        var buffer=new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(payload.additionalData()),h.getLevel().registryAccess());
        try {
            h.assertValueEqual(buffer.readBlockPos(),pos,"Menu omitted block position");
            if(edit!=null) h.assertValueEqual(buffer.readBoolean(),edit,"Menu edit permission differs from server");
            h.assertValueEqual(buffer.readableBytes(),0,"Unexpected menu payload bytes"); buffer.readerIndex(0);
            AbstractContainerMenu reconstructed=payload.menuType().create(payload.windowId(),player.getInventory(),buffer);
            h.assertTrue(type.isInstance(reconstructed) && reconstructed.stillValid(player),"Registered menu factory failed");
        } finally { buffer.release(); }
        h.assertTrue(type.isInstance(player.containerMenu) && player.containerMenu.stillValid(player),"Server menu invalid");
        player.closeContainer(); sent.clear();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void creativeTenantSecurityAndTradingMenusWorkWithoutOp(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,2,2));
        level.setBlockAndUpdate(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.north(),BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var protector=(RegionProtectorBlockEntity)level.getBlockEntity(pos); protector.onLoad();
        var rent=(RentAcceptorBlockEntity)level.getBlockEntity(pos.north()); rent.onLoad();
        protector.profile.setOffset(new Location(level,1,0,0)); protector.profile.setSize(new Location(level,3,2,1));
        protector.profile.setType(com.ashley.cplots.api.util.RegionProfile.Type.COMMERCIAL);
        Arrays.fill(protector.profile.getRuleSet().ruleSets,com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType.PREVENT);
        protector.markUpdated(); protector.checkForRentAcceptors();
        var owner=actor(h,pos,GameType.SURVIVAL); var visitor=actor(h,pos.east(),GameType.SURVIVAL);
        var team=com.ashley.cplots.team.RegionTeam.create("creative_shop_"+UUID.randomUUID(),owner,null);
        rent.rentType="Commercial"; rent.refillRentTime(); rent.setResidentTeam(team);
        level.setBlockAndUpdate(pos.east(),com.ashley.ceconomy.registry.BlockRegistry.TRADING_POST.get().defaultBlockState());
        level.setBlockAndUpdate(pos.east(2),com.ashley.ceconomy.registry.BlockRegistry.BANK.get().defaultBlockState());
        var post=(TradingPostBlockEntity)level.getBlockEntity(pos.east()); var bank=(BankBlockEntity)level.getBlockEntity(pos.east(2));
        com.ashley.cplots.compat.EconomyPlots.synchronize(post); com.ashley.cplots.compat.EconomyPlots.synchronize(bank);
        try {
            h.assertFalse(SecurityHelper.canAccess(visitor,post,SecurityAction.CONFIGURE),"Survival visitor can edit tenant stock");
            h.assertFalse(SecurityHelper.canAccess(visitor,bank,SecurityAction.USE),"Survival visitor can access tenant funds");
            visitor.setShiftKeyDown(true); visitor.setPose(Pose.CROUCHING); click(h,visitor,post.getBlockPos());
            h.assertFalse(((BulkTradeScreenHandler)visitor.containerMenu).canAccessEdit(),"Public customer received edit permission");
            opened(h,visitor,post.getBlockPos(),BulkTradeScreenHandler.class,false);
            visitor.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            for(var action:SecurityAction.values()) {
                h.assertTrue(SecurityHelper.canAccess(visitor,post,action),"Creative post override failed: "+action);
                h.assertTrue(SecurityHelper.canAccess(visitor,bank,action),"Creative bank override failed: "+action);
            }
            click(h,visitor,post.getBlockPos());
            h.assertTrue(((BulkTradeScreenHandler)visitor.containerMenu).canAccessEdit(),"Creative post editor requires OP");
            opened(h,visitor,post.getBlockPos(),BulkTradeScreenHandler.class,true);
            click(h,visitor,rent.getBlockPos()); opened(h,visitor,rent.getBlockPos(),com.ashley.cplots.screen.menu.RentAcceptorMenu.class,null);
            var minePos=pos.south(2); level.setBlockAndUpdate(minePos,BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
            click(h,visitor,minePos); opened(h,visitor,minePos,com.ashley.cplots.screen.menu.MineGeneratorMenu.class,null);
            // An ordinary click loads TradeHelper and exercises the exact native trade entry point in the crash report.
            visitor.setShiftKeyDown(false); visitor.setPose(Pose.STANDING);
            post.setTradeStack(new ItemStack(Items.DIAMOND)); post.setTradeAmount(1); post.setTradePrice(0); post.setBuyMode(false);
            post.setItem(0,new ItemStack(Items.DIAMOND,4)); visitor.getInventory().setItem(9,new ItemStack(com.ashley.ceconomy.registry.ItemRegistry.WALLET.get()));
            click(h,visitor,post.getBlockPos());
            // CEconomy 1.0.3+ trades from the client's click packet; run that server path after the click.
            var result=com.ashley.ceconomy.api.trade.OrdinaryTradeService.trade(post,visitor,1,com.ashley.ceconomy.api.trade.OrdinaryTradeService.ExpectedTerms.of(post,1));
            h.assertFalse(result!=null && result.startsWith("error."),"Creative native trade refused: "+result);
            h.assertValueEqual(visitor.getInventory().countItem(Items.DIAMOND),1,"Creative native trade failed");
            h.assertValueEqual(post.getItem(0).getCount(),3,"Native trade stock debit incorrect");
        } finally { rent.emptyRentTime(); team.delete(); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void creativeOverrideKeepsPvpEndpointRules(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(2,2,2)); var profile=PublicInteractionGameTests.profile(h,pos,new BlockPos(3,2,1));
        var creative=actor(h,pos,GameType.CREATIVE); var other=actor(h,pos.east(),GameType.SURVIVAL);
        try {
            h.assertFalse(RegionHelper.allowsPvp(creative,other),"Creative override bypassed PvP prevention");
            profile.getRuleSet().ruleSets[5]=com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType.ALLOW;
            h.assertTrue(RegionHelper.allowsPvp(creative,other),"Allowed PvP denied");
            other.setPos(Vec3.atCenterOf(pos.east(5)));
            h.assertFalse(RegionHelper.allowsPvp(creative,other),"Creative bypassed destination PvP rule");
        } finally { PublicInteractionGameTests.remove(profile); }
        h.succeed();
    }
}
