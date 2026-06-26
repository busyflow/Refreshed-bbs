package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Transform;

/**
 * Anchor-like keyframe channels attached to a replay category (the folders
 * shown in the replay list). All replays whose {@link Replay#category} matches
 * this group's id inherit:
 *
 * <ul>
 *   <li>{@link #visible} — when false at the current tick, members are skipped
 *       entirely (matches CML's "group hides all members" semantics).</li>
 *   <li>{@link #color} — multiplied into each member's render color so the
 *       whole group can be tinted at once.</li>
 *   <li>{@link #transform} — pushed onto the matrix stack before each member
 *       renders, so the whole group can be moved / rotated / scaled as one.</li>
 * </ul>
 *
 * Stored under {@code Film.categoryGroups}; keyed by category name. The
 * channels themselves are empty by default, so unless the user keyframes
 * something there's zero render-time overhead.
 */
public class ReplayCategoryGroup extends ValueGroup
{
    /**
     * Visibility channel. When non-empty and interpolates to {@code false} at
     * the current tick, all members of this group are skipped from render.
     */
    public final KeyframeChannel<Boolean> visible = new KeyframeChannel<>("visible", KeyframeFactories.BOOLEAN);

    /**
     * Color overlay channel. Multiplied into each member's render context
     * color (channel-wise ARGB multiplication).
     */
    public final KeyframeChannel<Color> color = new KeyframeChannel<>("color", KeyframeFactories.COLOR);

    /**
     * Transform channel — translate / rotate / scale applied to the whole
     * group as a single rigid body before each member's own keyframes.
     */
    public final KeyframeChannel<Transform> transform = new KeyframeChannel<>("transform", KeyframeFactories.TRANSFORM);

    /**
     * Group-level action clips. Applied to EVERY member replay individually at
     * runtime (see {@code Replay.applyClientActions}) without copying any clip
     * into the members' own action tracks. Lets a single "look" clip on the
     * group make all its members look at a target, edited in one place.
     */
    public final Clips actions = new Clips("actions", BBSMod.getFactoryActionClips());

    public ReplayCategoryGroup(String id)
    {
        super(id);

        this.add(this.visible);
        this.add(this.color);
        this.add(this.transform);
        this.add(this.actions);
    }

    /**
     * @return {@code true} if any of the three channels has at least one
     *         keyframe — used as a cheap "skip cascade entirely" check on
     *         the render hot path.
     */
    public boolean hasAnyKeyframes()
    {
        return !this.visible.isEmpty() || !this.color.isEmpty() || !this.transform.isEmpty();
    }

    /** @return {@code true} if the group has at least one action clip. */
    public boolean hasAnyActions()
    {
        return !this.actions.get().isEmpty();
    }
}
