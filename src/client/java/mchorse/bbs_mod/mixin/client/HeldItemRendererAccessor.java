package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HeldItemRenderer.class)
public interface HeldItemRendererAccessor
{
    @Accessor("mainHand")
    public ItemStack bbs$getMainHand();

    @Accessor("mainHand")
    public void bbs$setMainHand(ItemStack stack);

    @Accessor("offHand")
    public ItemStack bbs$getOffHand();

    @Accessor("offHand")
    public void bbs$setOffHand(ItemStack stack);

    @Accessor("equipProgressMainHand")
    public float bbs$getEquipProgressMainHand();

    @Accessor("equipProgressMainHand")
    public void bbs$setEquipProgressMainHand(float progress);

    @Accessor("prevEquipProgressMainHand")
    public float bbs$getPrevEquipProgressMainHand();

    @Accessor("prevEquipProgressMainHand")
    public void bbs$setPrevEquipProgressMainHand(float progress);

    @Accessor("equipProgressOffHand")
    public float bbs$getEquipProgressOffHand();

    @Accessor("equipProgressOffHand")
    public void bbs$setEquipProgressOffHand(float progress);

    @Accessor("prevEquipProgressOffHand")
    public float bbs$getPrevEquipProgressOffHand();

    @Accessor("prevEquipProgressOffHand")
    public void bbs$setPrevEquipProgressOffHand(float progress);
}
