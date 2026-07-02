package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3d;

import java.util.function.Consumer;

public class UIPoseTransformKeyframeFactory extends UIKeyframeFactory<PoseTransform>
{
    public UITrackpad fix;
    public UIColor color;
    public UIToggle lighting;
    public UIPropTransform transform;

    public UIPoseTransformKeyframeFactory(Keyframe<PoseTransform> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        this.transform = new UIPoseTransforms(this);
        this.transform.enableHotkeys();
        this.transform.setModel();
        this.transform.setTransform(keyframe.getValue());

        this.keys().register(Keys.TRANSFORMATIONS_TOGGLE_FIX, this::toggleFix).category(UIKeys.TRANSFORMS_KEYS_CATEGORY);

        this.fix = new UITrackpad((v) ->
        {
            if (this.transform.getTransform() instanceof PoseTransform)
            {
                UIPoseTransforms.apply(editor, keyframe, (poseT) -> poseT.fix = v.floatValue());
            }
        });
        this.fix.limit(0D, 1D).increment(1D).values(0.1, 0.05D, 0.2D);
        this.fix.tooltip(UIKeys.POSE_CONTEXT_FIX_TOOLTIP);
        this.fix.setValue(keyframe.getValue().fix);

        this.color = new UIColor((c) ->
        {
            if (this.transform.getTransform() instanceof PoseTransform)
            {
                UIPoseTransforms.apply(editor, keyframe, (poseT) -> poseT.color.set(c));
            }
        });
        this.color.withAlpha();
        this.color.setColor(keyframe.getValue().color.getARGBColor());

        this.lighting = new UIToggle(UIKeys.FORMS_EDITORS_GENERAL_LIGHTING, (b) ->
        {
            if (this.transform.getTransform() instanceof PoseTransform)
            {
                UIPoseTransforms.apply(editor, keyframe, (poseT) -> poseT.lighting = b.getValue() ? 0F : 1F);
            }
        });
        this.lighting.h(UIConstants.CONTROL_HEIGHT);
        this.lighting.setValue(keyframe.getValue().lighting == 0F);

        this.scroll.add(UI.label(UIKeys.POSE_CONTEXT_FIX), this.fix, UI.row(this.color, this.lighting), this.transform.marginTop(4));
    }

    @Override
    public void clearInteractionState()
    {
        super.clearInteractionState();

        if (this.transform != null && this.transform.isEditing())
        {
            this.transform.acceptChanges();
        }
    }

    private void toggleFix()
    {
        if (!(this.transform.getTransform() instanceof PoseTransform))
        {
            return;
        }
        float next = this.fix.getValue() >= 0.5F ? 0F : 1F;
        this.fix.setValue(next);
        UIPoseTransforms.apply(this.editor, this.keyframe, (poseT) -> poseT.fix = next);
    }

    public static class UIPoseTransforms extends UIKeyframePropTransform
    {
        private UIPoseTransformKeyframeFactory editor;

        public UIPoseTransforms(UIPoseTransformKeyframeFactory editor)
        {
            this.editor = editor;

            /* PoseTransform.translate is stored in Blockbench pixel units
             * (the renderer divides by 16 in ICubicRenderer.translateGroup),
             * but the gizmo ray drag computes deltas in world blocks. Without
             * this 16× the bone moves 1/16 of what the cursor implies — the
             * "arm barely moves while mouse goes across the screen" case. */
            this.translationScale(16F);
        }

        @Override
        protected boolean supportsLivePlaybackRecording()
        {
            return true;
        }

        @Override
        protected Transform getRecordedTransform(int tick)
        {
            UIKeyframeSheet sheet = this.editor.editor.getGraph().getSheet(this.editor.keyframe);
            Keyframe<?> recorded = UIReplaysEditorUtils.ensureKeyframe(sheet, tick);

            return recorded == null ? null : (PoseTransform) recorded.getValue();
        }

        @Override
        protected void applyToSelection(Consumer<Transform> consumer)
        {
            apply(this.editor.editor, this.editor.keyframe, (poseT) -> consumer.accept(poseT));
        }

        @Override
        protected void applyDuringRecording(int tick, Consumer<Transform> consumer)
        {
            for (UIKeyframeSheet sheet : this.editor.editor.getGraph().getSheets())
            {
                if (sheet.channel.getFactory() != this.editor.keyframe.getFactory() || sheet.selection.getSelected().isEmpty() || sheet.locked)
                {
                    continue;
                }

                Keyframe<PoseTransform> recorded = UIReplaysEditorUtils.ensureKeyframe(sheet, tick);

                if (recorded == null)
                {
                    continue;
                }

                recorded.preNotify();
                consumer.accept(recorded.getValue());
                recorded.postNotify();
                sheet.mirrorInsertToSiblings(tick, recorded.getValue());
            }
        }

        public static void apply(UIKeyframes editor, Keyframe keyframe, Consumer<PoseTransform> consumer)
        {
            for (UIKeyframeSheet sheet : editor.getGraph().getSheets())
            {
                if (sheet.channel.getFactory() != keyframe.getFactory())
                {
                    continue;
                }

                /* Track-level lock — same skip as the whole-pose apply()
                 * in UIPoseKeyframeFactory. Bone-track edits go through
                 * this path so the lock has to be enforced here. */
                if (sheet.locked)
                {
                    continue;
                }

                for (Keyframe kf : sheet.selection.getSelected())
                {
                    if (kf.getValue() instanceof PoseTransform transform)
                    {
                        kf.preNotify();
                        consumer.accept(transform);
                        kf.postNotify();
                    }
                }

                /* Bone-track edits (per-limb tracks under the pose tab) mutate
                 * a PoseTransform object in place — same kind of bypass as
                 * UIPoseKeyframeFactory's whole-pose edits. Push the
                 * post-mutation transform to every sibling at the matching
                 * tick so multi-replay edits stay in sync. */
                sheet.mirrorSelectedValuesToSiblings();
            }
        }

        @Override
        public void pasteTranslation(Vector3d translation)
        {
            super.pasteTranslation(translation);
        }

        @Override
        public void pasteScale(Vector3d scale)
        {
            super.pasteScale(scale);
        }

        @Override
        public void pasteRotation(Vector3d rotation)
        {
            super.pasteRotation(rotation);
        }

        @Override
        public void setT(Axis axis, double x, double y, double z)
        {
            super.setT(axis, x, y, z);
        }

        @Override
        public void setS(Axis axis, double x, double y, double z)
        {
            super.setS(axis, x, y, z);
        }

        @Override
        public void setR(Axis axis, double x, double y, double z)
        {
            super.setR(axis, x, y, z);
        }
    }
}
