package mchorse.bbs_mod.ui.film.clips.actions;

import mchorse.bbs_mod.actions.types.DamageActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.List;

public class UIDamageActionClip extends UIActionClip<DamageActionClip>
{
    public UIButton target;
    public UITrackpad damage;

    public UIDamageActionClip(DamageActionClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.target = new UIButton(IKey.constant("Target: owner"), (b) -> this.openTargetPicker());
        this.damage = new UITrackpad((v) -> this.editor.editMultiple(this.clip.damage, (damage) -> damage.set(v.floatValue())));
        this.damage.limit(0F);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(UI.label(IKey.constant("Target")).marginTop(UIConstants.SECTION_GAP), this.target);
        this.panels.add(UI.label(UIKeys.ACTIONS_ATTACK_DAMAGE).marginTop(UIConstants.SECTION_GAP), this.damage);
    }

    @Override
    public void fillData()
    {
        super.fillData();

        this.refreshTargetLabel();
        this.damage.setValue(this.clip.damage.get());
    }

    private void refreshTargetLabel()
    {
        int index = this.clip.target.get();

        this.target.label = IKey.constant("Target: " + this.targetName(index));
    }

    private String targetName(int index)
    {
        if (index < 0)
        {
            return "owner";
        }

        Film film = this.editor.getFilm();

        if (film == null)
        {
            return "#" + index;
        }

        List<Replay> replays = film.replays.getList();

        if (index >= replays.size())
        {
            return "#" + index + " (missing)";
        }

        return replays.get(index).getName();
    }

    private void openTargetPicker()
    {
        Film film = this.editor.getFilm();

        if (film == null)
        {
            return;
        }

        List<Replay> replays = film.replays.getList();

        this.getContext().replaceContextMenu((menu) ->
        {
            menu.action(Icons.USER, IKey.constant("owner"), () -> this.applyTarget(-1));

            for (int i = 0; i < replays.size(); i++)
            {
                final int index = i;
                Replay replay = replays.get(i);

                menu.action(Icons.USER, IKey.constant(replay.getName()), () -> this.applyTarget(index));
            }
        });
    }

    private void applyTarget(int index)
    {
        this.editor.editMultiple(this.clip.target, (target) -> target.set(index));
        this.refreshTargetLabel();
    }
}
