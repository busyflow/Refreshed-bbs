package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes {@link ClientPlayerInteractionManager#currentBreakingPos} so
 * BBS can capture the local player's mining target into replay
 * keyframes at record time. Pair with {@link ClientPlayerInteractionManager#isBreakingBlock()}
 * (already public) to decide whether the captured pos is meaningful for
 * that tick.
 */
@Mixin(ClientPlayerInteractionManager.class)
public interface ClientPlayerInteractionManagerAccessor
{
    @Accessor("currentBreakingPos")
    BlockPos bbs$getCurrentBreakingPos();

    @Invoker("syncSelectedSlot")
    void bbs$syncSelectedSlot();
}
