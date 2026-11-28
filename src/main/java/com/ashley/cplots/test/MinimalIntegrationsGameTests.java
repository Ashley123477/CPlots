package com.ashley.cplots.test;

import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cplots_minimal_integrations") @PrefixGameTestTemplate(false)
public final class MinimalIntegrationsGameTests {
    @GameTest(templateNamespace="cplots_minimal_integrations",template="test_empty")
    public static void fallbackTeamsAndWalletRentWorkWithOnlyCeconomy(GameTestHelper h) throws Exception {
        for(String mod:List.of("ftbteams","ftblibrary","architectury","curios","corpse","tacz"))
            h.assertFalse(ModList.get().isLoaded(mod),"Minimal fixture includes optional mod: "+mod);
        var pos=h.absolutePos(new BlockPos(2,2,2)); var level=h.getLevel();
        level.setBlockAndUpdate(pos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var rent=(RentAcceptorBlockEntity)level.getBlockEntity(pos); rent.onLoad();
        rent.rentType="Residential"; rent.fileKey=""; rent.maxRentHours=1; rent.costToFillRentTime=100; rent.markUpdated();
        var player=PublicInteractionGameTests.actor(h,pos.north());
        String name="minimal_"+UUID.randomUUID().toString().substring(0,6);
        var dispatcher=level.getServer().getCommands().getDispatcher();
        h.assertTrue(dispatcher.getRoot().getChild("cplots").getChild("team")!=null,"Fallback team commands missing without FTB Teams");
        dispatcher.execute("cplots team create "+name,player.createCommandSourceStack());
        var team=RegionTeamHelper.getTeam(player); h.assertTrue(team!=null && team.isOfficer(player),"Fallback team ownership failed");
        try {
            var wallet=new ItemStack(com.ashley.ceconomy.registry.ItemRegistry.WALLET.get());
            wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(),500L); player.getInventory().setItem(9,wallet);
            h.assertTrue(RentPayments.pay(player,rent)==null,"Rent payment needs optional integrations");
            h.assertValueEqual(wallet.get(DataComponentRegistry.WALLET_CURRENCY.get()),400L,"Wallet debit incorrect without Curios");
            dispatcher.execute("cplots team rename "+name+"x",player.createCommandSourceStack());
            h.assertValueEqual(rent.residentTeamName,name+"x","Fallback rename failed without FTB Teams");
            h.assertValueEqual(rent.getSecurityProfile().getOwnerID(),player.getUUID(),"Rent security failed without optional integrations");
        } finally { rent.emptyRentTime(); team.delete(); }
        h.succeed();
    }
}
