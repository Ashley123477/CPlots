package com.ashley.cplots.mixin;

import com.ashley.cplots.api.util.helper.PistonResolverPreview;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(PistonStructureResolver.class)
public abstract class PistonStructureResolverMixin implements PistonResolverPreview {
    @Shadow @Final private boolean extending;
    @Shadow @Final private BlockPos pistonPos;
    @Shadow @Final private Direction pistonDirection;
    @Unique private boolean cplots$preview;
    @Override public void cplots$previewRetraction() { cplots$preview=true; }

    @Redirect(method={"resolve","addBlockLine","addBranchingBlocks"}, at=@At(value="INVOKE", target="Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState cplots$readAfterHeadRemoval(Level level,BlockPos pos) {
        var state=level.getBlockState(pos);
        return cplots$preview && !extending && pos.equals(pistonPos.relative(pistonDirection)) && state.is(Blocks.PISTON_HEAD)
                ? Blocks.AIR.defaultBlockState() : state;
    }
}
