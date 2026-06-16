package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.types.blocks.PlaceBlockActionClip;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.BedPart;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public class BlockItemMixin
{
    @Inject(method = "place(Lnet/minecraft/item/ItemPlacementContext;Lnet/minecraft/block/BlockState;)Z", at = @At("HEAD"))
    public void onPlace(ItemPlacementContext context, BlockState state, CallbackInfoReturnable<Boolean> info)
    {
        if (context.getPlayer() instanceof ServerPlayerEntity player)
        {
            BlockPos pos = context.getBlockPos();

            BBSMod.getActions().addAction(player, () -> createPlaceClip(pos, state));

            BlockPos otherBedHalf = getOtherBedHalf(pos, state);

            if (otherBedHalf != null)
            {
                BlockState otherState = getOtherBedHalfState(state);

                BBSMod.getActions().addAction(player, () -> createPlaceClip(otherBedHalf, otherState));
            }
        }
    }

    private static PlaceBlockActionClip createPlaceClip(BlockPos pos, BlockState state)
    {
        PlaceBlockActionClip clip = new PlaceBlockActionClip();

        clip.x.set(pos.getX());
        clip.y.set(pos.getY());
        clip.z.set(pos.getZ());
        clip.state.set(state);

        return clip;
    }

    private static BlockPos getOtherBedHalf(BlockPos pos, BlockState state)
    {
        if (!(state.getBlock() instanceof BedBlock))
        {
            return null;
        }

        Direction facing = state.get(BedBlock.FACING);
        BedPart part = state.get(BedBlock.PART);

        return pos.offset(part == BedPart.HEAD ? facing.getOpposite() : facing);
    }

    private static BlockState getOtherBedHalfState(BlockState state)
    {
        BedPart part = state.get(BedBlock.PART);

        return state.with(BedBlock.PART, part == BedPart.HEAD ? BedPart.FOOT : BedPart.HEAD);
    }
}
