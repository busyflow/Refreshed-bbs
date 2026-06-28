package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.utils.IWorldTransformProvider;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.Pair;
import org.joml.Matrix4f;

public class FilmBoneWorldProvider implements IWorldTransformProvider
{
    private final UIFilmPanel panel;

    public FilmBoneWorldProvider(UIFilmPanel panel)
    {
        this.panel = panel;
    }

    @Override
    public boolean getWorldMatrix(Matrix4f out)
    {
        UIReplaysEditor replayEditor = this.panel.replayEditor;
        UIKeyframeEditor keyframeEditor = replayEditor.keyframeEditor;

        if (keyframeEditor == null)
        {
            return false;
        }

        Pair<String, TransformSpace> bone = keyframeEditor.getBone();
        Replay replay = replayEditor.getReplay();
        IEntity entity = this.panel.getController().getCurrentEntity();

        if (bone == null || bone.a == null || replay == null || entity == null)
        {
            return false;
        }

        float transition = this.panel.getRunner().isRunning() && replayEditor.getContext() != null
            ? replayEditor.getContext().getTransition()
            : 0F;
        float tick = this.panel.getCursor() + transition;
        Form form = entity.getForm();

        if (form != null)
        {
            replay.properties.applyProperties(form, tick);
        }

        Matrix4f matrix = BaseFilmController.getBoneCompositeMatrix(
            this.panel.getController().getEntities(), entity, replay, 0D, 0D, 0D, transition, bone.a, true
        );

        if (matrix == null)
        {
            return false;
        }

        out.set(matrix);

        return true;
    }
}
