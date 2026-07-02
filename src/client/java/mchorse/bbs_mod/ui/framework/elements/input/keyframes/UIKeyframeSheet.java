package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

public class UIKeyframeSheet extends UIKeyframeElement
{
    /* Meta data */
    public final String id;
    private Icon icon;

    public final KeyframeChannel channel;
    public final KeyframeSelection selection;
    public final BaseValueBasic property;
    public final boolean isBoneTrack;

    /** Premiere-style track lock — when true, every mutation method on
     *  this sheet (insert, value edit, tick drag, delete, interpolation
     *  change, sort) short-circuits as a no-op. Selecting / hovering /
     *  scrolling are unaffected so the row is still inspectable; only
     *  destructive ops are guarded. The lock toggles via a small icon
     *  on the row's track-name strip (see {@link
     *  mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeDopeSheet#renderSheetLabel}).
     *  UI-only state — not persisted to the film file; resets on editor
     *  rebuild so the lock acts as a session safety toggle rather than
     *  long-term metadata. */
    public boolean locked = false;

    /** Resolver for equivalent keyframe channels on other replays. Called on
     *  every mirror op so the sibling list stays accurate even when the
     *  multi-replay selection changes after the keyframe editor was built
     *  — without this the user would have to re-click a keyframe each
     *  time they Ctrl-click another replay in the list to get the new
     *  replay to receive mirrored edits. Defaults to empty (no mirroring
     *  in single-replay mode). */
    private Function<UIKeyframeSheet, List<KeyframeChannel>> siblingResolver = (s) -> Collections.emptyList();
    /** Set for sheets that have no backing form property (e.g. the IK controls track), so the editor can find the owning form. */
    public Form form;

    public UIKeyframeSheet(int color, boolean separator, KeyframeChannel channel, BaseValueBasic property)
    {
        this(channel.getId(), IKey.constant(property != null ? FormUtils.getForm(property).getTrackName(channel.getId()) : channel.getId()), color, separator, channel, property, false);
    }

    public UIKeyframeSheet(String id, IKey title, int color, boolean separator, KeyframeChannel channel, BaseValueBasic property)
    {
        this(id, title, color, separator, channel, property, false);
    }

    public UIKeyframeSheet(String id, IKey title, int color, boolean separator, KeyframeChannel channel, BaseValueBasic property, boolean isBoneTrack)
    {
        super(title, color);

        this.id = id;
        this.separator = separator;

        this.channel = channel;
        this.selection = new KeyframeSelection(channel);
        this.property = property;
        this.isBoneTrack = isBoneTrack;

        /* Inherit the lock state from the underlying channel so an editor
         * rebuild (switch replays, refresh, etc.) brings the previous
         * lock back with the new sheet. The channel survives the
         * rebuild, the sheet doesn't. */
        this.locked = channel.locked;
    }

    public UIKeyframeSheet icon(Icon icon)
    {
        this.icon = icon;

        return this;
    }

    public UIKeyframeSheet form(Form form)
    {
        this.form = form;

        return this;
    }

    public Icon getIcon()
    {
        return this.icon;
    }

    /** Attach a static list of sibling channels — convenience wrapper around
     *  {@link #siblingResolver(Function)}. Prefer the resolver form when the
     *  sibling list can change after this sheet is built (e.g. when the
     *  user adds / removes replays from the row-level selection). */
    public UIKeyframeSheet siblings(List<KeyframeChannel> siblings)
    {
        final List<KeyframeChannel> snapshot = siblings == null ? Collections.emptyList() : siblings;

        this.siblingResolver = (s) -> snapshot;

        return this;
    }

    /** Attach a dynamic resolver — called on every mirror op so the sibling
     *  list always reflects the current multi-replay selection. Pass
     *  {@code null} to disable mirroring. */
    public UIKeyframeSheet siblingResolver(Function<UIKeyframeSheet, List<KeyframeChannel>> resolver)
    {
        this.siblingResolver = resolver == null ? (s) -> Collections.emptyList() : resolver;

        return this;
    }

    public List<KeyframeChannel> getSiblings()
    {
        List<KeyframeChannel> resolved = this.siblingResolver.apply(this);

        return resolved == null ? Collections.emptyList() : resolved;
    }

    /** Insert (or overwrite) a keyframe at {@code tick} with a copy of
     *  {@code value} on every sibling. {@code KeyframeChannel.insert} is
     *  idempotent — it overwrites the existing keyframe value at an exact
     *  tick match — so this is safe whether the sibling already has a
     *  keyframe at that tick or not. No-op when no siblings are attached. */
    public void mirrorInsertToSiblings(float tick, Object value)
    {
        if (value == null || this.locked)
        {
            return;
        }

        List<KeyframeChannel> siblings = this.getSiblings();

        if (siblings.isEmpty())
        {
            return;
        }

        IKeyframeFactory factory = this.channel.getFactory();

        for (KeyframeChannel sibling : siblings)
        {
            if (sibling == null || sibling.getFactory() != factory)
            {
                continue;
            }

            sibling.insert(tick, factory.copy(value));
        }
    }

    /** After the primary sheet's selected keyframes have been updated, push
     *  each one's final value to every sibling at the same tick. Creates
     *  sibling keyframes on demand so the result is visible in playback
     *  regardless of whether the sibling already had a keyframe there.
     *  Public so the pose editor can call it after in-place mutations to
     *  the {@link mchorse.bbs_mod.utils.pose.Pose} object — those bypass
     *  the {@link #setValue} path. */
    public void mirrorSelectedValuesToSiblings()
    {
        if (this.locked)
        {
            return;
        }

        List<KeyframeChannel> siblings = this.getSiblings();

        if (siblings.isEmpty())
        {
            return;
        }

        IKeyframeFactory factory = this.channel.getFactory();

        for (Keyframe primary : this.selection.getSelected())
        {
            float tick = primary.getTick();
            Object newVal = primary.getValue();

            /* Defensive: factory.copy(null) NPEs for object factories like
             * Pose / ItemStack. Skip ticks whose value hasn't materialised
             * yet rather than tearing down the whole mirror pass. */
            if (newVal == null)
            {
                continue;
            }

            for (KeyframeChannel sibling : siblings)
            {
                if (sibling == null || sibling.getFactory() != factory)
                {
                    continue;
                }

                sibling.insert(tick, factory.copy(newVal));
            }
        }
    }

    /** Snapshot the ticks of currently-selected keyframes. Call this BEFORE
     *  a destructive operation (remove / clear) so the ticks can be used
     *  to find the matching sibling keyframes afterwards. */
    public List<Float> snapshotSelectedTicks()
    {
        List<Keyframe> selected = this.selection.getSelected();

        if (selected.isEmpty())
        {
            return Collections.emptyList();
        }

        List<Float> ticks = new ArrayList<>(selected.size());

        for (Keyframe kf : selected)
        {
            ticks.add(kf.getTick());
        }

        return ticks;
    }

    /** Remove sibling keyframes at each of the given ticks. Used to mirror
     *  primary keyframe deletes — the caller is expected to capture the
     *  ticks via {@link #snapshotSelectedTicks} before the primary delete
     *  fires. No-op when no siblings are attached. */
    public void mirrorRemoveFromSiblings(List<Float> ticks)
    {
        if (ticks == null || ticks.isEmpty())
        {
            return;
        }

        List<KeyframeChannel> siblings = this.getSiblings();

        if (siblings.isEmpty())
        {
            return;
        }

        IKeyframeFactory factory = this.channel.getFactory();

        for (KeyframeChannel sibling : siblings)
        {
            if (sibling == null || sibling.getFactory() != factory)
            {
                continue;
            }

            for (Float tick : ticks)
            {
                removeAtTick(sibling, tick);
            }
        }
    }

    /** Remove the first keyframe on {@code channel} whose tick matches
     *  {@code tick} (within a small epsilon, to absorb any float drift
     *  introduced by repeated relative shifts during a drag). */
    private static void removeAtTick(KeyframeChannel channel, float tick)
    {
        List kfs = channel.getKeyframes();

        for (int i = 0; i < kfs.size(); i++)
        {
            Keyframe kf = (Keyframe) kfs.get(i);

            if (Math.abs(kf.getTick() - tick) < 0.001F)
            {
                channel.remove(i);

                return;
            }
        }
    }

    private static Keyframe findOrInsertAtTick(KeyframeChannel channel, float tick, Object value)
    {
        List kfs = channel.getKeyframes();

        for (Object object : kfs)
        {
            Keyframe keyframe = (Keyframe) object;

            if (Math.abs(keyframe.getTick() - tick) < 0.001F)
            {
                return keyframe;
            }
        }

        int index = channel.insert(tick, value);

        return index < 0 || index >= channel.getKeyframes().size() ? null : (Keyframe) channel.get(index);
    }

    /** Shift sibling keyframes at each old tick by {@code diff}. Used to
     *  mirror tick-drag motion — the caller passes the primary keyframes'
     *  pre-shift ticks so we know which sibling keyframes to advance.
     *  Sibling channels are intentionally left unsorted here (matching the
     *  primary's in-drag behavior); {@link #sort()} re-sorts both when the
     *  drag is finalized. */
    public void mirrorShiftSiblingTicks(List<Float> oldTicks, float diff, boolean dirty)
    {
        if (oldTicks == null || oldTicks.isEmpty())
        {
            return;
        }

        List<KeyframeChannel> siblings = this.getSiblings();

        if (siblings.isEmpty())
        {
            return;
        }

        IKeyframeFactory factory = this.channel.getFactory();

        for (KeyframeChannel sibling : siblings)
        {
            if (sibling == null || sibling.getFactory() != factory)
            {
                continue;
            }

            for (Float oldTick : oldTicks)
            {
                shiftAtTick(sibling, oldTick, diff, dirty);
            }
        }
    }

    private static void shiftAtTick(KeyframeChannel channel, float oldTick, float diff, boolean dirty)
    {
        List kfs = channel.getKeyframes();

        for (int i = 0; i < kfs.size(); i++)
        {
            Keyframe kf = (Keyframe) kfs.get(i);

            if (Math.abs(kf.getTick() - oldTick) < 0.001F)
            {
                kf.setTick(oldTick + diff, dirty);

                return;
            }
        }
    }

    public List<Integer> sort()
    {
        if (this.locked)
        {
            return new ArrayList<>(this.selection.getIndices());
        }

        List<Keyframe> selected = this.selection.getSelected();
        List<Integer> lastSelection = new ArrayList<>(this.selection.getIndices());

        this.channel.sort();
        this.selection.clear();

        List keyframes = this.channel.getKeyframes();

        for (Keyframe keyframe : selected)
        {
            this.selection.add(keyframes.indexOf(keyframe));
        }

        /* Sibling channels may be unsorted after in-drag tick shifts (see
         * setTickBy) — finalize them in step with the primary so segment
         * lookup / interpolation reads remain valid for the next op. */
        for (KeyframeChannel sibling : this.getSiblings())
        {
            if (sibling != null)
            {
                sibling.sort();
            }
        }

        return lastSelection;
    }

    public void setTickBy(float diff, boolean dirty)
    {
        if (this.locked)
        {
            return;
        }

        if (!dirty)
        {
            for (Keyframe keyframe : this.selection.getSelected())
            {
                keyframe.setTick(keyframe.getTick() + diff, false);
            }

            return;
        }

        List<KeyframeChannel> siblings = this.getSiblings();

        if (siblings.isEmpty())
        {
            for (Keyframe keyframe : this.selection.getSelected())
            {
                keyframe.setTick(keyframe.getTick() + diff, dirty);
            }

            return;
        }

        /* Snapshot pre-shift ticks so sibling keyframes (which live at the
         * same ticks via the insert mirror) can be located by their old
         * tick and shifted by the same diff. The sort() pass at drag end
         * finalizes the sibling channels. */
        List<Float> oldTicks = this.snapshotSelectedTicks();

        for (Keyframe keyframe : this.selection.getSelected())
        {
            keyframe.setTick(keyframe.getTick() + diff, dirty);
        }

        this.mirrorShiftSiblingTicks(oldTicks, diff, dirty);
    }

    public void setDuration(float duration)
    {
        if (this.locked)
        {
            return;
        }

        for (Keyframe keyframe : this.selection.getSelected())
        {
            keyframe.setDuration(duration);
        }

        this.mirrorSelectedExtrasToSiblings();
    }

    public void setValue(Object value, Object selectedValue, boolean dirty)
    {
        if (this.locked)
        {
            return;
        }

        Number valueNumber = value instanceof Number ? (Number) value : 0D;

        for (Keyframe keyframe : this.selection.getSelected())
        {
            if (selectedValue instanceof Double)
            {
                keyframe.setValue((double) keyframe.getValue() + valueNumber.doubleValue() - (double) selectedValue, dirty);
            }
            else if (selectedValue instanceof Float)
            {
                keyframe.setValue((float) keyframe.getValue() + valueNumber.floatValue() - (float) selectedValue, dirty);
            }
            else if (selectedValue instanceof Integer)
            {
                keyframe.setValue((int) keyframe.getValue() + valueNumber.intValue() - (int) selectedValue, dirty);
            }
            else if (selectedValue instanceof Long)
            {
                keyframe.setValue((long) keyframe.getValue() + valueNumber.longValue() - (long) selectedValue, dirty);
            }
            else
            {
                keyframe.setValue(this.channel.getFactory().copy(value), dirty);
            }
        }

        this.mirrorSelectedValuesToSiblings();
    }

    public void setInterpolation(Interpolation interpolation)
    {
        if (this.locked)
        {
            return;
        }

        for (Keyframe keyframe : this.selection.getSelected())
        {
            if ("selected_slot".equals(this.id))
            {
                keyframe.getInterpolation().setInterp(Interpolations.CONST);
            }
            else
            {
                keyframe.getInterpolation().copy(interpolation);
            }
        }

        this.mirrorSelectedExtrasToSiblings();
    }

    /** Mirror keyframe metadata that lives outside the value itself:
     *  duration, interpolation, marker color and point shape. */
    public void mirrorSelectedExtrasToSiblings()
    {
        if (this.locked)
        {
            return;
        }

        List<KeyframeChannel> siblings = this.getSiblings();

        if (siblings.isEmpty())
        {
            return;
        }

        IKeyframeFactory factory = this.channel.getFactory();

        for (Keyframe primary : this.selection.getSelected())
        {
            Object value = primary.getValue();

            if (value == null)
            {
                continue;
            }

            for (KeyframeChannel sibling : siblings)
            {
                if (sibling == null || sibling.getFactory() != factory)
                {
                    continue;
                }

                Keyframe mirrored = findOrInsertAtTick(sibling, primary.getTick(), factory.copy(value));

                if (mirrored == null)
                {
                    continue;
                }

                mirrored.setDuration(primary.getDuration());
                mirrored.getInterpolation().copy(primary.getInterpolation());
                mirrored.setColor(primary.getColor() == null ? null : primary.getColor().copy());
                mirrored.setShape(primary.getShape());
            }
        }
    }

    public void remove(Keyframe keyframe)
    {
        if (this.locked)
        {
            return;
        }

        int index = this.channel.getKeyframes().indexOf(keyframe);

        if (index >= 0)
        {
            /* Capture the tick BEFORE removal so we can find the matching
             * sibling keyframes — once the primary keyframe is gone we have
             * no anchor to locate them. */
            float tick = keyframe.getTick();

            this.selection.remove(index);
            this.channel.remove(index);

            List<KeyframeChannel> siblings = this.getSiblings();

            if (!siblings.isEmpty())
            {
                IKeyframeFactory factory = this.channel.getFactory();

                for (KeyframeChannel sibling : siblings)
                {
                    if (sibling == null || sibling.getFactory() != factory)
                    {
                        continue;
                    }

                    removeAtTick(sibling, tick);
                }
            }
        }
    }
}
