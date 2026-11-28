package com.ashley.cplots.packet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
public final class PacketAccess {
    public static boolean nearby(ServerPlayer player, BlockPos pos) {
        return player != null && pos != null && player.level().hasChunkAt(pos)
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }
    public static boolean administrator(ServerPlayer player, BlockPos pos) {
        return nearby(player, pos) && isAdministrator(player);
    }
    public static boolean isAdministrator(net.minecraft.world.entity.player.Player player) {
        // Creative mode is the original in-world override; it does not depend on server OP status.
        return player != null && player.isCreative();
    }
    public static boolean validRegion(BlockPos size) {
        return size != null && size.getX() > 0 && size.getY() > 0 && size.getZ() > 0
                && size.getX() <= 256 && size.getY() <= 256 && size.getZ() <= 256;
    }
    /** Bounds synchronous block-processing work, independently of protection geometry. */
    public static boolean validOperationRegion(BlockPos size) {
        return validRegion(size) && (long) size.getX() * size.getY() * size.getZ() <= 1_000_000;
    }
    public static boolean validRule(int index, byte override) {
        return index >= 0 && index < 6 && override >= 0 && override <= 2;
    }
    public static boolean validGeometry(ServerPlayer player, BlockPos origin, BlockPos offset, BlockPos size) {
        return player != null && validGeometry(player.level(), origin, offset, size);
    }
    public static boolean validGeometry(net.minecraft.world.level.Level level, BlockPos origin, BlockPos offset, BlockPos size) {
        return level != null && geometryError(level, origin, offset, size) == null;
    }
    public static String geometryError(net.minecraft.world.level.Level level, BlockPos origin, BlockPos offset, BlockPos size) {
        if (origin == null || offset == null) return "missing origin or offset";
        if (!validRegion(size)) return "size axes must each be in [1,256]";
        long x=(long)origin.getX()+offset.getX(), y=(long)origin.getY()+offset.getY(), z=(long)origin.getZ()+offset.getZ();
        if (x < -30_000_000 || x+size.getX()>30_000_000 || z < -30_000_000 || z+size.getZ()>30_000_000)
            return "region exceeds horizontal world bounds";
        if (y < Integer.MIN_VALUE || y+size.getY()>Integer.MAX_VALUE) return "vertical coordinate overflow";
        if (level != null && (y<level.getMinBuildHeight() || y+size.getY()>level.getMaxBuildHeight()))
            return "region exceeds dimension build heights ["+level.getMinBuildHeight()+","+level.getMaxBuildHeight()+")";
        return null;
    }
}
