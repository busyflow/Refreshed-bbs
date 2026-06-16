package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.CinematicMoveClip;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.Direction;

/**
 * Shared editor panel for every {@link CinematicMoveClip} (push, boom, truck,
 * crane, reveal, dutch, whip, zoom): just a magnitude trackpad. The easing of
 * the move (ramp-in, hold, ramp-out and the interpolations used) is driven by
 * the standard envelope panel above, so there's no separate interpolation here.
 */
public class UICinematicMoveClip extends UIClip<CinematicMoveClip>
{
    public UITrackpad amount;

    public UICinematicMoveClip(CinematicMoveClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.amount = new UITrackpad((value) -> this.clip.amount.set(value.floatValue()));
        this.amount.tooltip(UIKeys.CAMERA_PANELS_CINEMATIC_AMOUNT, Direction.BOTTOM);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(UI.column(UIClip.label(UIKeys.CAMERA_PANELS_CINEMATIC_MOVE), this.amount).marginTop(UIConstants.SECTION_GAP));
    }

    @Override
    public void fillData()
    {
        super.fillData();

        this.amount.setValue(this.clip.amount.get());
    }
}
