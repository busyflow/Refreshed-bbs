package org.qualet.refreshedui;

import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.Subscribe;
import mchorse.bbs_mod.api.events.RegisterSourcePacksEvent;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import org.qualet.refreshedui.resources.RefreshedUiAssetsSourcePack;

import java.util.ArrayList;
import java.util.List;

public class RefreshedUiAddon implements BBSAddonMod
{
    public static ValueBoolean showTooltips;
    public static ValueBoolean separateTextScale;
    public static ValueInt textScale;
    public static ValueBoolean animations;
    public static ValueInt animationDuration;
    public static ValueBoolean editorTransitions;
    public static ValueBoolean alternativeTrackpads;
    public static ValueBoolean colourAudioClips;
    public static ValueBoolean tallAudioLayers;
    public static ValueBoolean hideBonesTab;
    public static ValueBoolean defaultHollowDiamonds;
    public static ValueBoolean greyClips;
    public static ValueBoolean audioOnlyGreyClips;
    public static ValueBoolean caxtonNoticeDismissed;

    public static ValueGroup refreshedGroup;
    public static final List<ValueGroup> refreshedSubGroups = new ArrayList<>();

    @Subscribe
    public void registerSourcePacks(RegisterSourcePacksEvent event)
    {
        event.provider.registerFirst(new RefreshedUiAssetsSourcePack());
    }
}
