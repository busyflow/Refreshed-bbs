package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor
{
    @Invoker("doAttack")
    boolean bbs$doAttack();

    @Invoker("doItemUse")
    void bbs$doItemUse();

    @Invoker("handleBlockBreaking")
    void bbs$handleBlockBreaking(boolean breaking);
}
