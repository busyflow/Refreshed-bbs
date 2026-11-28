package org.qualet.refreshedui.mixin.client;

import mchorse.bbs_mod.settings.Settings;
import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.settings.ui.UIValueMap;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UISliderTrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import org.qualet.refreshedui.RefreshedUiAddon;
import org.qualet.refreshedui.client.ui.UIContrastColor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(UISettingsOverlayPanel.class)
public abstract class UISettingsOverlayPanelMixin
{
    @Shadow
    private UIIcon currentModule;

    @Shadow
    @Final
    private Map<String, UIIcon> moduleButtons;

    @Shadow
    private Settings settings;

    @Shadow
    private ValueGroup category;

    @Shadow
    private String filter;

    @Shadow
    public UIScrollView options;

    @Redirect(
        method = "renderBackground",
        at = @At(value = "INVOKE", target = "Lmchorse/bbs_mod/ui/framework/elements/utils/Batcher2D;box(FFFFI)V", ordinal = 0)
    )
    private void refreshedui$insetSide(Batcher2D batcher, float x1, float y1, float x2, float y2, int color)
    {
        batcher.box(x1 + 1, y1, x2, y2 - 1, color);
    }

    /** Active module: adaptive contrast icon over the primary highlight. */
    @Inject(method = "renderBackground", at = @At("TAIL"))
    private void refreshedui$blackenActiveModule(UIContext context, CallbackInfo ci)
    {
        int activeColor = UIContrastColor.onPrimary();

        for (UIIcon icon : this.moduleButtons.values())
        {
            icon.active(icon == this.currentModule).activeColor(activeColor);
        }
    }

    /**
     * Render the sections of the dedicated "refreshed" category.
     */
    @Inject(method = "refresh", at = @At("TAIL"))
    private void refreshedui$renderRefreshedSections(CallbackInfo ci)
    {
        if (this.category == null || !"refreshed".equals(this.category.getId()) || !this.filter.isEmpty())
        {
            return;
        }

        this.options.removeAll();

        for (ValueGroup subGroup : RefreshedUiAddon.refreshedSubGroups)
        {
            this.options.add(new UISettingsOverlayPanel.UISectionHeader((UISettingsOverlayPanel) (Object) this, subGroup));

            for (BaseValue value : subGroup.getAll())
            {
                if (!value.isVisible())
                {
                    continue;
                }

                for (UIElement element : UIValueMap.create(value, (UIElement) (Object) this))
                {
                    if (value == RefreshedUiAddon.animationDuration || value == RefreshedUiAddon.textScale)
                    {
                        for (UISliderTrackpad slider : element.getChildren(UISliderTrackpad.class))
                        {
                            slider.forcedLabel(() -> Math.round(slider.getValue()) + "%");
                        }
                    }

                    this.options.add(element);
                }
            }
        }

        this.options.resize();
    }
}
