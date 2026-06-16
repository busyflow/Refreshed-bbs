package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.CinematicNoiseClip;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.Direction;

/**
 * Shared editor panel for every {@link CinematicNoiseClip} (drift, handheld,
 * drone, impact): a magnitude + frequency trackpad pair. Ease-in/out blending
 * lives on the standard envelope panel above.
 */
public class UICinematicNoiseClip extends UIClip<CinematicNoiseClip>
{
    public UITrackpad amount;
    public UITrackpad frequency;

    public UICinematicNoiseClip(CinematicNoiseClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.amount = new UITrackpad((value) -> this.clip.amount.set(value.floatValue()));
        this.amount.tooltip(UIKeys.CAMERA_PANELS_CINEMATIC_AMOUNT, Direction.BOTTOM);

        this.frequency = new UITrackpad((value) -> this.clip.frequency.set(value.floatValue()));
        this.frequency.tooltip(UIKeys.CAMERA_PANELS_CINEMATIC_FREQUENCY, Direction.BOTTOM);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(UI.column(UIClip.label(UIKeys.CAMERA_PANELS_CINEMATIC_NOISE), UI.row(UIConstants.MARGIN, 0, 20, this.amount, this.frequency)).marginTop(UIConstants.SECTION_GAP));
    }

    @Override
    public void fillData()
    {
        super.fillData();

        this.amount.setValue(this.clip.amount.get());
        this.frequency.setValue(this.clip.frequency.get());
    }
}
