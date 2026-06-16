package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.function.Consumer;

public class UITransformKeyframeFactory extends UIKeyframeFactory<Transform>
{
    public UIPropTransform transform;
    public UIToggle visible;

    public UITransformKeyframeFactory(Keyframe<Transform> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        this.visible = new UIToggle(UIKeys.FORMS_EDITORS_GENERAL_VISIBLE, (b) ->
        {
            UIPoseTransforms.apply(this.editor, this.keyframe, (transform) -> transform.visible = b.getValue());
        });
        this.visible.setValue(keyframe.getValue().visible);

        this.transform = new UIPoseTransforms(this);
        this.transform.enableHotkeys();
        this.transform.setTransform(keyframe.getValue());

        this.scroll.add(this.visible);
        this.scroll.add(this.transform);
    }

    public static class UIPoseTransforms extends UIKeyframePropTransform
    {
        private UITransformKeyframeFactory editor;

        public UIPoseTransforms(UITransformKeyframeFactory editor)
        {
            this.editor = editor;
        }

        public static void apply(UIKeyframes editor, Keyframe keyframe, Consumer<Transform> consumer)
        {
            UIKeyframeSheet source = editor.getGraph().getSheet(keyframe);
            boolean firstPersonHand = isFirstPersonHandSheet(source);

            for (UIKeyframeSheet sheet : editor.getGraph().getSheets())
            {
                if (sheet.channel.getFactory() != keyframe.getFactory())
                {
                    continue;
                }

                if (firstPersonHand && sheet != source)
                {
                    continue;
                }

                if (sheet.locked)
                {
                    continue;
                }

                for (Keyframe kf : sheet.selection.getSelected())
                {
                    if (kf.getValue() instanceof Transform transform)
                    {
                        kf.preNotify();
                        consumer.accept(transform);
                        kf.postNotify();
                    }
                }
            }
        }

        private static boolean isFirstPersonHandSheet(UIKeyframeSheet sheet)
        {
            return sheet != null
                && (ReplayKeyframes.FIRST_PERSON_MAIN_HAND.equals(sheet.id)
                    || ReplayKeyframes.FIRST_PERSON_OFF_HAND.equals(sheet.id));
        }

        @Override
        protected boolean supportsLivePlaybackRecording()
        {
            return isFirstPersonHandSheet(this.editor.editor.getGraph().getSheet(this.editor.keyframe));
        }

        @Override
        protected Transform getRecordedTransform(int tick)
        {
            UIKeyframeSheet sheet = this.editor.editor.getGraph().getSheet(this.editor.keyframe);

            if (!isFirstPersonHandSheet(sheet))
            {
                return null;
            }

            Keyframe<Transform> recorded = UIReplaysEditorUtils.ensureKeyframe(sheet, tick);

            return recorded == null ? null : recorded.getValue();
        }

        @Override
        protected void applyToSelection(Consumer<Transform> consumer)
        {
            apply(this.editor.editor, this.editor.keyframe, consumer);
        }

        @Override
        protected void applyDuringRecording(int tick, Consumer<Transform> consumer)
        {
            UIKeyframeSheet sheet = this.editor.editor.getGraph().getSheet(this.editor.keyframe);

            if (!isFirstPersonHandSheet(sheet) || sheet.locked)
            {
                return;
            }

            Keyframe<Transform> recorded = UIReplaysEditorUtils.ensureKeyframe(sheet, tick);

            if (recorded == null)
            {
                return;
            }

            recorded.preNotify();
            consumer.accept(recorded.getValue());
            recorded.postNotify();
            sheet.mirrorInsertToSiblings(tick, recorded.getValue());
        }
    }
}
