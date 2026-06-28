package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import net.minecraft.entity.LivingEntity;

import java.util.List;

public class Replay extends ValueGroup
{
    public final ValueForm form = new ValueForm("form");
    public final ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");
    public final FormProperties properties = new FormProperties("properties");
    public final Clips actions = new Clips("actions", BBSMod.getFactoryActionClips());

    public final ValueBoolean enabled = new ValueBoolean("enabled", true);
    /**
     * Single-level folder name for the replay list (empty = root). No {@code /} — see {@link #normalizeCategory(String)}.
     */
    public final ValueString category = new ValueString("category", "");
    public final ValueString label = new ValueString("label", "");
    public final ValueString nameTag = new ValueString("name_tag", "");
    public final ValueBoolean shadow = new ValueBoolean("shadow", true);
    public final ValueFloat shadowSize = new ValueFloat("shadow_size", 0.5F);
    public final ValueInt looping = new ValueInt("looping", 0);

    public final ValueBoolean actor = new ValueBoolean("actor", false);
    public final ValueBoolean fp = new ValueBoolean("fp", false);
    public final ValueBoolean relative = new ValueBoolean("relative", false);
    public final ValuePoint relativeOffset = new ValuePoint("relativeOffset", new Point(0, 0, 0));

    public final ValueBoolean axesPreview = new ValueBoolean("axes_preview", false);
    public final ValueString axesPreviewBone = new ValueString("axes_preview_bone", "");

    /** When true and the replay is sprinting + grounded + moving, the
     *  client film controller spits out the vanilla block-dust particles
     *  beneath the actor every tick — same effect the player gets while
     *  sprinting in-game. On by default; the UI exposes it as an inverted
     *  "Disable sprint particles" toggle. */
    public final ValueBoolean particleSprint = new ValueBoolean("particle_sprint", true);

    /**
     * Phase offset added to the actor's LimbAnimator pos at playback,
     * making the arm/leg swing cycle start at a different point in its
     * sine wave. Two replays with identical motion but different offsets
     * look natural-unsynced instead of robot-synced.
     *
     * <p>Auto-captured when a recording starts: the player's live limb
     * pos at that moment becomes the offset, so two replays recorded
     * back-to-back (the second while the first plays back) preserve the
     * unsync the user saw while recording.
     *
     * <p>Also user-controllable — the {@code Randomize limb phase}
     * context-menu action sets random offsets across selected replays
     * for quickly desyncing duplicates that don't have natural offsets
     * (because they came from copy-paste, not separate recordings).
     *
     * <p>Persisted with the replay so the choice survives a leave/rejoin.
     * Values cycle every ~9.43 (one full limb swing), so any real number
     * works; we sample [0, 100) when randomizing.
     */
    public final ValueFloat limbPhaseOffset = new ValueFloat("limb_phase_offset", 0F);

    public Replay(String id)
    {
        super(id);

        this.add(this.form);
        this.add(this.keyframes);
        this.add(this.properties);
        this.add(this.actions);

        this.add(this.enabled);
        this.add(this.category);
        this.add(this.label);
        this.add(this.nameTag);
        this.add(this.shadow);
        this.add(this.shadowSize);
        this.add(this.looping);

        this.add(this.actor);
        this.add(this.fp);
        this.add(this.relative);
        this.add(this.relativeOffset);

        this.add(this.axesPreview);
        this.add(this.axesPreviewBone);

        this.add(this.particleSprint);
        this.add(this.limbPhaseOffset);
    }

    /**
     * Normalizes a user-supplied category: trim, single segment (no {@code /}), empty = root.
     */
    public static String normalizeCategory(String raw)
    {
        if (raw == null)
        {
            return "";
        }

        String s = raw.trim();

        if (s.isEmpty())
        {
            return "";
        }

        s = s.replace('\\', '/');

        StringBuilder builder = new StringBuilder();

        for (String part : s.split("/"))
        {
            String segment = part.trim();

            if (segment.isEmpty())
            {
                continue;
            }

            if (builder.length() > 0)
            {
                builder.append('/');
            }

            builder.append(segment);
        }

        return builder.toString();
    }

    public String getName()
    {
        String label = this.label.get();

        if (!label.isEmpty())
        {
            return label;
        }

        Form form = this.form.get();

        if (form == null)
        {
            return "-";
        }

        return form.getDisplayName();
    }

    public void shift(float tick)
    {
        this.keyframes.shift(tick);
        this.properties.shift(tick);
        this.actions.shift(tick);
    }

    public void applyActions(LivingEntity actor, SuperFakePlayer fakePlayer, Film film, int tick)
    {
        List<Clip> clips = this.actions.getClips(tick);

        for (Clip clip : clips)
        {
            ((ActionClip) clip).apply(actor, fakePlayer, film, this, tick);
        }
    }

    public void applyClientActions(int tick, IEntity entity, Film film)
    {
        tick = this.getTick(tick);

        List<Clip> clips = this.actions.getClips(tick);

        for (Clip clip : clips)
        {
            if (clip instanceof ActionClip actionClip && actionClip.isClient())
            {
                actionClip.applyClient(entity, film, this, tick);
            }
        }

        /* Group-level action clips: apply each matching category group's
         * client action clips to THIS member replay individually (owner =
         * this), so e.g. a single "look" clip placed on a group makes every
         * member look at the target — without copying any clip into the
         * member's own action track. */
        if (film != null)
        {
            for (ReplayCategoryGroup group : film.categoryGroups.peekCascadeActions(this.category.get()))
            {
                for (Clip clip : group.actions.getClips(tick))
                {
                    if (clip instanceof ActionClip actionClip && actionClip.isClient())
                    {
                        actionClip.applyClient(entity, film, this, tick);
                    }
                }
            }
        }
    }

    public int getTick(int tick)
    {
        return this.looping.get() > 0 ? Math.floorMod(tick, this.looping.get()) : tick;
    }
}
