package com.ashley.cplots.client;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.screen.RentAcceptorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
public final class ClientPayloadHandlers {
    public static void mine(BlockPos pos, BlockPos offset, BlockPos size, boolean outerLayer) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(pos) instanceof MineGeneratorBlockEntity mine) {
            mine.setGeometry(offset, size, outerLayer);
        }
    }
    public static void count(int count) { if (Minecraft.getInstance().screen instanceof RentAcceptorScreen screen) screen.typeCount = count; }
    public static void limit(int limit) { if (Minecraft.getInstance().screen instanceof RentAcceptorScreen screen) screen.typeLimit = limit; }
    public static void warning(String message) { if (Minecraft.getInstance().screen instanceof RentAcceptorScreen screen) screen.setWarningMessage(message); }
}
