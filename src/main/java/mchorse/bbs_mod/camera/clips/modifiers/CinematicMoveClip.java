package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.ClipContext;

/**
 * Base for the cinematic "eased move" camera clips (push-in, boom, truck,
 * crane, reveal, dutch, whip, zoom). Each offsets the camera by {@code amount}.
 *
 * <p>The shaping of the move — how it eases in, holds, and eases out — is left
 * entirely to the clip's {@code envelope}: set the fade-in/out durations and
 * pick the {@code pre}/{@code post} interpolations, and the envelope ramps the
 * full move to its goal within those ticks. The clip itself just applies the
 * full offset; the envelope's factor blends it against the base camera.</p>
 */
public abstract class CinematicMoveClip extends CameraClip
{
    public final ValueFloat amount = new ValueFloat("amount", 1F);

    public CinematicMoveClip(float defaultAmount)
    {
        super();

        this.amount.set(defaultAmount);

        this.add(this.amount);
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        /* Full offset — the envelope (CameraClip#apply) shapes the ramp. */
        this.applyMove(position, 1F, this.amount.get());
    }

    /** Offset {@code position} by the factor {@code t} (0..1) and {@code amount}. */
    protected abstract void applyMove(Position position, float t, float amount);
}
