package com.ashley.cplots.client;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.screen.MineGeneratorScreenOptions;
import com.ashley.cplots.screen.RegionProtectorOptionsScreen;
import com.ashley.cplots.screen.RentAcceptorScreenOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

public class ClientBlockEventHandlers {

    public static void openMineGeneratorGui(Player player, InteractionHand hand, MineGeneratorBlockEntity mineGenerator) {
        Minecraft.getInstance().setScreen(new MineGeneratorScreenOptions(player, hand, mineGenerator));
    }

    public static void openRentAcceptorGui(Player player, InteractionHand hand, RentAcceptorBlockEntity rentAcceptor) {
        Minecraft.getInstance().setScreen(new RentAcceptorScreenOptions(player, hand, rentAcceptor));
    }

    public static void openRegionProtectorGui(Player player, InteractionHand hand, RegionProtectorBlockEntity protector) {
        Minecraft.getInstance().setScreen(new RegionProtectorOptionsScreen(player, hand, protector));
    }
}
