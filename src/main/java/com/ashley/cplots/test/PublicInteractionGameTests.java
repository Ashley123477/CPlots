package com.ashley.cplots.test;

import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.api.security.SecurityHelper;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.screen.handler.*;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.*;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.compat.EconomyPlots;
import com.ashley.cplots.persistence.PersistentPlots;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cplots_public_interactions") @PrefixGameTestTemplate(false)
public final class PublicInteractionGameTests {
    static ServerPlayer actor(GameTestHelper h,BlockPos pos) {
        var player=new ServerPlayer(h.getLevel().getServer(),h.getLevel(),new GameProfile(UUID.randomUUID(),"customer"),ClientInformation.createDefault());
        new ServerGamePacketListenerImpl(player.server,new Connection(PacketFlow.SERVERBOUND),player,CommonListenerCookie.createInitial(player.getGameProfile(),false)) {
            @Override public void send(Packet<?> packet) { }
            @Override public void send(Packet<?> packet,PacketSendListener listener) { }
        };
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL); player.setPos(Vec3.atCenterOf(pos)); return player;
    }
    static RegionProfile profile(GameTestHelper h,BlockPos start,BlockPos size) {
        var p=new RegionProfile(h.getLevel(),new Location(h.getLevel(),start));
        p.setOffset(new Location(h.getLevel(),0,0,0)); p.setSize(new Location(h.getLevel(),size));
        p.setPriority(Integer.MAX_VALUE); p.setType(RegionProfile.Type.RESIDENTIAL);
        Arrays.fill(p.getRuleSet().ruleSets,RegionRuleSet.RuleOverrideType.PREVENT);
        RegionHelper.allProfiles.put(new RegionHelper.RegionKey(h.getLevel().dimension(),start),p); return p;
    }
    static void remove(RegionProfile p) { RegionHelper.allProfiles.values().removeIf(value->value==p); }
    private static void trade(GameTestHelper h,ServerPlayer customer,TradingPostBlockEntity post) {
        var level=h.getLevel(); var pos=post.getBlockPos();
        post.setTradeStack(new ItemStack(Items.DIAMOND)); post.setTradeAmount(1); post.setTradePrice(0);
        post.setBuyMode(false); post.setItem(0,new ItemStack(Items.DIAMOND,4));
        customer.getInventory().clearContent(); customer.setShiftKeyDown(false); customer.setPose(Pose.STANDING);
        customer.getInventory().setItem(9,new ItemStack(com.ashley.ceconomy.registry.ItemRegistry.WALLET.get()));
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        h.assertTrue(customer.gameMode.useItemOn(customer,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,hit).consumesAction(),"Native trading click blocked");
        // CEconomy 1.0.3+ trades from the client's click packet, not the server-side click; run that server path.
        var result=com.ashley.ceconomy.api.trade.OrdinaryTradeService.trade(post,customer,1,com.ashley.ceconomy.api.trade.OrdinaryTradeService.ExpectedTerms.of(post,1));
        h.assertFalse(result!=null && result.startsWith("error."),"Native trade refused: "+result);
        h.assertValueEqual(customer.getInventory().countItem(Items.DIAMOND),1,"Native trade did not deliver goods");
        h.assertValueEqual(post.getItem(0).getCount(),3,"Native trade did not consume stock");
        customer.getInventory().selected=8; // Empty hand: sneak-use must reach the block's bulk menu.
        customer.setShiftKeyDown(true); customer.setPose(Pose.CROUCHING);
        customer.gameMode.useItemOn(customer,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(customer.containerMenu instanceof BulkTradeScreenHandler,"Bulk trade menu blocked");
        var menu=(BulkTradeScreenHandler)customer.containerMenu;
        h.assertTrue(menu.stillValid(customer),"Public trade menu closes immediately");
        h.assertFalse(menu.canAccessEdit(),"Customer received edit permission");
        h.assertValueEqual(menu.getContainerSize(),0,"Public menu exposes stock slots");
        h.assertFalse(new EditTradeScreenHandler(9,customer.getInventory(),post).stillValid(customer),"Customer can access stock/edit menu");
        customer.closeContainer(); customer.setShiftKeyDown(false); customer.setPose(Pose.STANDING);
    }
    @GameTest(templateNamespace="cplots_public_interactions",template="test_empty")
    public static void publicTradesIgnoreEveryPlotUseRule(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,3,2));
        level.setBlockAndUpdate(pos,com.ashley.ceconomy.registry.BlockRegistry.TRADING_POST.get().defaultBlockState());
        var post=(TradingPostBlockEntity)level.getBlockEntity(pos); var customer=actor(h,pos.north());
        post.setSecurityOwner(UUID.randomUUID(),"shop_owner");
        var p=profile(h,pos,new BlockPos(1,2,1));
        try {
            for(var type:RegionProfile.Type.values()) {
                p.setType(type);
                h.assertTrue(RegionHelper.handleEventCancellation(null,level,customer,new Location(level,pos),2),"Fixture does not prevent block use");
                trade(h,customer,post);
            }
            p.setGlobal(true); trade(h,customer,post); p.setGlobal(false);
            remove(p); trade(h,customer,post);
        } finally { remove(p); }
        h.succeed();
    }
    @GameTest(templateNamespace="cplots_public_interactions",template="test_empty")
    public static void publicTradesKeepTenantSecurityAndOrdinaryProtection(GameTestHelper h) {
        var level=h.getLevel(); var pos=new BlockPos(1,2,1);
        PersistentPlots.pause(false); h.setBlock(pos,BlockRegistry.REGION_PROTECTOR.get()); h.setBlock(pos.north(),BlockRegistry.RENT_ACCEPTOR.get());
        var control=(RegionProtectorBlockEntity)h.getBlockEntity(pos); var rent=(RentAcceptorBlockEntity)h.getBlockEntity(pos.north());
        control.onLoad(); rent.onLoad(); var p=control.profile;
        p.setType(RegionProfile.Type.COMMERCIAL); p.setOffset(new Location(level,1,0,0)); p.setSize(new Location(level,3,2,1));
        Arrays.fill(p.getRuleSet().ruleSets,RegionRuleSet.RuleOverrideType.PREVENT); control.markUpdated(); control.checkForRentAcceptors();
        var owner=actor(h,h.absolutePos(pos)); var customer=actor(h,h.absolutePos(pos.east()));
        var team=RegionTeam.create("public_shop_"+UUID.randomUUID(),owner,null);
        rent.rentType="Commercial"; rent.refillRentTime(); rent.regionRuleSetOverride.ruleSets[2]=RegionRuleSet.RuleOverrideType.ALLOW; rent.setResidentTeam(team);
        h.setBlock(pos.east(),com.ashley.ceconomy.registry.BlockRegistry.TRADING_POST.get());
        h.setBlock(pos.east(2),com.ashley.ceconomy.registry.BlockRegistry.BANK.get()); h.setBlock(pos.east(3),Blocks.CHEST);
        var post=(TradingPostBlockEntity)h.getBlockEntity(pos.east()); EconomyPlots.synchronize(post);
        h.assertTrue(SecurityHelper.canAccess(owner,post,SecurityAction.CONFIGURE),"Tenant owner lost configuration");
        for(var action:List.of(SecurityAction.CONFIGURE,SecurityAction.BREAK,SecurityAction.EXTEND_NETWORK))
            h.assertFalse(SecurityHelper.canAccess(customer,post,action),"Customer gained "+action);
        trade(h,customer,post);
        for(int dx:List.of(2,3)) {
            var target=h.absolutePos(pos.east(dx)); var hit=new BlockHitResult(Vec3.atCenterOf(target),Direction.UP,target,false);
            h.assertTrue(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(customer,InteractionHand.MAIN_HAND,target,hit)).isCanceled(),"Ordinary protected block use became public");
        }
        h.setBlock(pos,Blocks.AIR); h.setBlock(pos.north(),Blocks.AIR); h.succeed();
    }
    @GameTest(templateNamespace="cplots_public_interactions",template="test_empty")
    public static void allCustomNpcsPermitBothInteractionPathsAndHands(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,3,2)); var customer=actor(h,pos.north());
        var p=profile(h,pos,new BlockPos(1,3,1)); int checked=0;
        try {
            var villager=EntityType.VILLAGER.create(level); villager.setPos(Vec3.atBottomCenterOf(pos));
            for(var hand:InteractionHand.values()) {
                h.assertTrue(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(customer,hand,villager)).isCanceled(),"Ordinary entity interaction became public");
                h.assertTrue(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteractSpecific(customer,hand,villager,Vec3.ZERO)).isCanceled(),"Ordinary specific interaction became public");
            }
            for(var type:BuiltInRegistries.ENTITY_TYPE) {
                if(!BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("customnpcs")) continue;
                var npc=type.create(level);
                if(!ModCompat.isInstance(npc,"noppes.npcs.entity.EntityNPCInterface")) continue;
                npc.setPos(Vec3.atBottomCenterOf(pos)); checked++;
                for(var hand:InteractionHand.values()) {
                    h.assertFalse(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(customer,hand,npc)).isCanceled(),"NPC interaction blocked: "+type+"/"+hand);
                    h.assertFalse(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteractSpecific(customer,hand,npc,Vec3.ZERO)).isCanceled(),"NPC specific interaction blocked: "+type+"/"+hand);
                }
                h.assertTrue(NeoForge.EVENT_BUS.post(new AttackEntityEvent(customer,npc)).isCanceled(),"Public interaction removed NPC damage protection");
            }
            if(com.ashley.cplots.main.CPlots.isModLoaded("customnpcs")) h.assertTrue(checked>0,"No native CustomNPCs tested");
            com.ashley.cplots.main.CPlots.LOGGER.info("Public interaction matrix checked {} native CustomNPC entity types",checked);
        } finally { remove(p); }
        h.succeed();
    }
}
