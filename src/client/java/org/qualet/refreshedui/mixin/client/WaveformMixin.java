package org.qualet.refreshedui.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.audio.Waveform;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.qualet.refreshedui.RefreshedUiAddon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Waveform.class)
public abstract class WaveformMixin
{
    @Shadow
    private int height;

    /**
     * Scale up waveform amplitude vertically so audio waveforms in thicker/taller audio bars
     * (and across timeline strips) are vertically wider/taller and fill the bar proportionally.
     */
    @WrapOperation(
        method = "render(Lmchorse/bbs_mod/ui/framework/elements/utils/Batcher2D;IIIIIFF)V",
        at = @At(value = "INVOKE", target = "Lmchorse/bbs_mod/ui/framework/elements/utils/Batcher2D;box(FFFFI)V")
    )
    private void refreshedui$boostWaveformAmplitude(Batcher2D batcher, float x1, float y1, float x2, float y2, int color, Operation<Void> original,
        Batcher2D b, int c, int x, int y, int w, int h, float startTime, float endTime)
    {
        float span = y2 - y1;

        // Only scale waveform peak/average boxes, skip full-height cue lines
        if (span < h && span > 0)
        {
            float scale = 2.4F;

            if (RefreshedUiAddon.tallAudioLayers != null && RefreshedUiAddon.tallAudioLayers.get())
            {
                scale = 2.8F;
            }

            float midY = (y1 + y2) / 2F;
            float maxHalf = Math.max(1F, (h - 2) / 2F);
            float halfH = Math.min(maxHalf, (span / 2F) * scale);

            y1 = midY - halfH;
            y2 = midY + halfH;
        }

        original.call(batcher, x1, y1, x2, y2, color);
    }

    /**
     * Scale up preview tile amplitude as well when non-detailed preview mode is active.
     */
    @WrapOperation(
        method = "getPreviewTile(I)Lmchorse/bbs_mod/graphics/texture/Texture;",
        at = @At(value = "INVOKE", target = "Lmchorse/bbs_mod/utils/resources/Pixels;drawRect(IIIII)V")
    )
    private void refreshedui$boostPreviewTileAmplitude(Pixels pixels, int x, int y, int w, int h, int color, Operation<Void> original)
    {
        if (h < this.height && h > 0)
        {
            float scale = 2.4F;

            if (RefreshedUiAddon.tallAudioLayers != null && RefreshedUiAddon.tallAudioLayers.get())
            {
                scale = 2.8F;
            }

            int newH = Math.min(this.height - 2, Math.round(h * scale));
            y = (this.height - newH) / 2;
            h = newH;
        }

        original.call(pixels, x, y, w, h, color);
    }
}
