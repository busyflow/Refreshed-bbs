package org.qualet.refreshedui.mixin;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.settings.SettingsBuilder;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import org.qualet.refreshedui.LockedValueBoolean;
import org.qualet.refreshedui.RefreshedUiAddon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Mixin(BBSSettings.class)
public abstract class BBSSettingsMixin
{
    @Inject(
        method = "register",
        at = @At(
            value = "INVOKE",
            target = "Lmchorse/bbs_mod/settings/SettingsBuilder;category(Ljava/lang/String;Lmchorse/bbs_mod/ui/utils/icons/Icon;)Lmchorse/bbs_mod/settings/SettingsBuilder;",
            ordinal = 2,
            shift = At.Shift.BEFORE
        )
    )
    private static void refreshedui$registerAppearanceSettings(SettingsBuilder builder, CallbackInfo ci)
    {
        ValueBoolean tooltips = new ValueBoolean("show_tooltips", true);
        ValueBoolean separateTextScale = new ValueBoolean("separate_text_scale", true);
        ValueInt textScale = new ValueInt("text_scale", 125, 50, 200);
        ValueBoolean alternativeTrackpads = new ValueBoolean("alternative_trackpads", true);
        textScale.slider(5);

        ValueGroup appearance = new ValueGroup("refreshed_appearance");
        appearance.add(tooltips);
        appearance.add(separateTextScale);
        appearance.add(textScale);
        appearance.add(alternativeTrackpads);

        ValueBoolean animations = new ValueBoolean("animations", true);
        ValueInt animationDuration = new ValueInt("animation_duration", 100, 0, 200);
        ValueBoolean editorTransitions = new ValueBoolean("editor_transitions", false);
        animationDuration.slider(10);

        ValueGroup animGroup = new ValueGroup("refreshed_animations");
        animGroup.add(animations);
        animGroup.add(animationDuration);
        animGroup.add(editorTransitions);

        ValueBoolean colourAudioClips = new ValueBoolean("colour_audio_clips", true);
        ValueBoolean tallAudioLayers = new ValueBoolean("tall_audio_layers", true);
        ValueBoolean hideBonesTab = new ValueBoolean("hide_bones_tab", true);
        ValueBoolean defaultHollowDiamonds = new ValueBoolean("default_hollow_diamonds", true);
        ValueBoolean greyClips = new ValueBoolean("grey_clips", true);
        ValueBoolean audioOnlyGreyClips = new ValueBoolean("audio_only_grey_clips", true);
        ValueBoolean caxtonNoticeDismissed = new ValueBoolean("caxton_notice_dismissed", false);
        caxtonNoticeDismissed.invisible();

        ValueGroup timeline = new ValueGroup("refreshed_timeline");
        timeline.add(colourAudioClips);
        timeline.add(tallAudioLayers);
        timeline.add(hideBonesTab);
        timeline.add(defaultHollowDiamonds);
        timeline.add(greyClips);
        timeline.add(audioOnlyGreyClips);
        timeline.add(caxtonNoticeDismissed);

        builder.category("refreshed", Icons.BRUSH);
        ValueGroup topCategory = builder.getCategory();
        topCategory.add(appearance);
        topCategory.add(animGroup);
        topCategory.add(timeline);

        RefreshedUiAddon.showTooltips = tooltips;
        RefreshedUiAddon.separateTextScale = separateTextScale;
        RefreshedUiAddon.textScale = textScale;
        RefreshedUiAddon.alternativeTrackpads = alternativeTrackpads;
        RefreshedUiAddon.animations = animations;
        RefreshedUiAddon.animationDuration = animationDuration;
        RefreshedUiAddon.editorTransitions = editorTransitions;
        RefreshedUiAddon.colourAudioClips = colourAudioClips;
        RefreshedUiAddon.tallAudioLayers = tallAudioLayers;

        try
        {
            BBSSettings.class.getField("tallAudioLayers").set(null, tallAudioLayers);
        }
        catch (Throwable ignored)
        {}

        RefreshedUiAddon.hideBonesTab = hideBonesTab;
        RefreshedUiAddon.defaultHollowDiamonds = defaultHollowDiamonds;
        RefreshedUiAddon.greyClips = greyClips;
        RefreshedUiAddon.audioOnlyGreyClips = audioOnlyGreyClips;
        RefreshedUiAddon.caxtonNoticeDismissed = caxtonNoticeDismissed;
        RefreshedUiAddon.refreshedGroup = topCategory;

        RefreshedUiAddon.refreshedSubGroups.clear();
        RefreshedUiAddon.refreshedSubGroups.add(appearance);
        RefreshedUiAddon.refreshedSubGroups.add(animGroup);
        RefreshedUiAddon.refreshedSubGroups.add(timeline);
    }

    @Redirect(
        method = "register",
        at = @At(value = "INVOKE", target = "Lmchorse/bbs_mod/settings/SettingsBuilder;getBoolean(Ljava/lang/String;Z)Lmchorse/bbs_mod/settings/values/numeric/ValueBoolean;")
    )
    private static ValueBoolean refreshedui$lockInterfaceDepth(SettingsBuilder builder, String id, boolean defaultValue)
    {
        if (!refreshedui$LOCKED.contains(id) || !"personalization".equals(builder.getCategory().getId()))
        {
            return builder.getBoolean(id, defaultValue);
        }

        ValueBoolean value = new LockedValueBoolean(id);

        builder.register(value);

        return value;
    }

    @Unique
    private static final Set<String> refreshedui$LOCKED = Set.of("interface_shadows", "interface_highlights", "interface_glow");
}
