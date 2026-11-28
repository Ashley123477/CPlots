package com.ashley.cplots.api.util.helper;



import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

public class NotifyHelper {

    public static void notifyHotbar(Player player, ChatFormatting format, String text) {
        if (player instanceof ServerPlayer serverPlayer) {
            Component actionBarText = Component.literal(format + text); // Use Component.literal for action bar text
            ClientboundSetActionBarTextPacket packet = new ClientboundSetActionBarTextPacket(actionBarText);
            serverPlayer.connection.send(packet);
        }
    }

    public static void errorHotbar(Player player, String text) {
        notifyHotbar(player, ChatFormatting.RED, text);
    }

    public static void warnHotbar(Player player, String text) {
        notifyHotbar(player, ChatFormatting.GOLD, text);

        // Create a SoundProfile for the warning sound
        player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 0.5F);
    }

    public static void warnChat(Player player, String text) {
        if (!player.level().isClientSide()) {
            player.sendSystemMessage(Component.literal(ChatFormatting.GOLD + text)); // Send system message
        }

        // Create a SoundProfile for the warning sound
        player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 0.5F);
    }

    public static void successHotbar(Player player, String text) {
        notifyHotbar(player, ChatFormatting.GREEN, text);

        // Create a SoundProfile for the success sound
        player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
    }
}
