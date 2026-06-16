package mchorse.bbs_mod.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes a handful of {@link LivingEntity} fields that MC keeps {@code protected}
 * or {@code private}. BBS needs them so {@link mchorse.bbs_mod.film.replays.ReplayKeyframes}
 * can replay the item-use lifecycle (bow draw, eating, fishing-rod cast,
 * crossbow charge — anything driven by {@code activeItemStack}/{@code itemUseTimeLeft})
 * accurately on actor entities.
 *
 * <p>{@code activeItemStack} is what {@code isUsingItem()} returns true for once
 * non-empty; {@code itemUseTimeLeft} is the count-down from max-use-time and is what
 * the renderer reads to pose the bow / eating / fishing animation across the swing.
 *
 * <p>{@code handSwingTicks} and {@code handSwinging} are already public on LivingEntity,
 * so they don't need accessors — direct field access works.
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor
{
    @Accessor("activeItemStack")
    ItemStack bbs$getActiveItemStack();

    @Accessor("activeItemStack")
    void bbs$setActiveItemStack(ItemStack stack);

    @Accessor("itemUseTimeLeft")
    int bbs$getItemUseTimeLeft();

    @Accessor("itemUseTimeLeft")
    void bbs$setItemUseTimeLeft(int t);

    @Accessor("preferredHand")
    Hand bbs$getPreferredHand();

    @Accessor("preferredHand")
    void bbs$setPreferredHand(Hand hand);

    @Accessor("lastHandSwingProgress")
    float bbs$getLastHandSwingProgress();

    @Accessor("lastHandSwingProgress")
    void bbs$setLastHandSwingProgress(float progress);

    @Accessor("handSwingProgress")
    float bbs$getHandSwingProgress();

    @Accessor("handSwingProgress")
    void bbs$setHandSwingProgress(float progress);

    @Invoker("getHandSwingDuration")
    int bbs$getHandSwingDuration();
}
