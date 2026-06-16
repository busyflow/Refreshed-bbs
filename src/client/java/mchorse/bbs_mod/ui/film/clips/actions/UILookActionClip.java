package mchorse.bbs_mod.ui.film.clips.actions;

import mchorse.bbs_mod.actions.types.LookActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.utils.keyframes.UIFilmKeyframes;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.List;

/**
 * Editor for a {@link LookActionClip}. Mirrors the {@code UIKeyframeClip}
 * pattern: a "Target" picker for the actor to look at sits in the clip's
 * properties panel, and an "Edit" button embeds a full keyframe editor
 * with four sheets — yaw, pitch, headYaw, bodyYaw — that the user
 * animates with the normal interpolation curves (linear / cubic / bezier /
 * step). Each blend is 0..1: {@code 0} = leave that channel unchanged,
 * {@code 1} = snap fully to the look-at angle.
 */
public class UILookActionClip extends UIActionClip<LookActionClip>
{
    private static final int[] CHANNEL_COLORS = {
        Colors.YELLOW,  /* yaw */
        Colors.CYAN,    /* pitch */
        Colors.RED,     /* headYaw */
        Colors.MAGENTA  /* bodyYaw */
    };

    private UIButton target;
    private UIButton edit;
    private UIKeyframeEditor keyframes;

    public UILookActionClip(LookActionClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.target = new UIButton(IKey.constant("Target: (none)"), (b) -> this.openTargetPicker());
        this.target.tooltip(IKey.constant("Pick the actor (replay) this clip looks at."));

        this.keyframes = new UIKeyframeEditor((consumer) -> new UIFilmKeyframes(this.editor, consumer));
        this.keyframes.view.rulerRenderer((context) ->
            UIReplaysEditor.renderRuler(context, this.keyframes.view, (UIClipsPanel) this.editor, (Clips) this.clip.getParent(), this.clip.tick.get())
        );
        this.keyframes.view.duration(() -> this.clip.duration.get());
        this.keyframes.setUndoId("look_action_keyframes");

        this.edit = new UIButton(UIKeys.GENERAL_EDIT, (b) ->
        {
            this.editor.embedView(this.keyframes);
            this.populateSheets();
            this.keyframes.view.resetView();
            this.keyframes.view.getGraph().clearSelection();
        });
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(UIClip.label(IKey.constant("Target")).marginTop(UIConstants.SECTION_GAP));
        this.panels.add(this.target);

        this.panels.add(UI.column(UIClip.label(IKey.constant("Look keyframes")), this.edit).marginTop(UIConstants.SECTION_GAP));
    }

    @Override
    protected void addEnvelopes()
    {}

    @Override
    public void fillData()
    {
        super.fillData();

        this.refreshTargetLabel();

        /* Keep the embedded keyframe editor in sync with the clip's
         * channels — when the user has the editor open and switches
         * between clips this re-binds the sheets to the new clip. */
        this.populateSheets();
    }

    private void populateSheets()
    {
        this.keyframes.view.removeAllSheets();

        KeyframeChannel<Float>[] channels = this.clip.channels;
        String[] labels = {"yaw", "pitch", "headYaw", "bodyYaw"};

        for (int i = 0; i < channels.length; i++)
        {
            UIKeyframeSheet sheet = new UIKeyframeSheet(
                channels[i].getId(),
                IKey.constant(labels[i]),
                CHANNEL_COLORS[i],
                false,
                channels[i],
                null
            );

            this.keyframes.view.addSheet(sheet);
        }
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
            return "(none)";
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
            menu.action(Icons.REMOVE, IKey.constant("(none)"), () -> this.applyTarget(-1));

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
        this.editor.editMultiple(this.clip.target, (t) -> t.set(index));
        this.refreshTargetLabel();
    }
}
