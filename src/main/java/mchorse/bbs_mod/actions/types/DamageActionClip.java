package mchorse.bbs_mod.actions.types;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.Map;

public class DamageActionClip extends ActionClip
{
    public static List<Replay> replayContext;
    public static Map<String, LivingEntity> actorContext;
    public static ServerPlayerEntity recordingPlayer;
    public static int recordingReplay = -1;

    public final ValueInt target = new ValueInt("target", -1);
    public final ValueFloat damage = new ValueFloat("damage", 0F);

    public DamageActionClip()
    {
        super();

        this.add(this.target);
        this.add(this.damage);
    }

    public static void setPlaybackContext(List<Replay> replays, Map<String, LivingEntity> actors, ServerPlayerEntity player, int exception)
    {
        replayContext = replays;
        actorContext = actors;
        recordingPlayer = player;
        recordingReplay = exception;
    }

    @Override
    public void applyAction(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        float damage = this.damage.get();

        if (damage <= 0F)
        {
            return;
        }

        this.applyPositionRotation(player, replay, tick);

        LivingEntity target = this.resolveTarget(actor);

        if (target != null)
        {
            float before = target.getHealth();
            boolean shieldBlocking = this.isShieldBlocking(target);
            DamageSource source = player.getWorld().getDamageSources().mobAttack(player);

            target.timeUntilRegen = 0;
            target.damage(source, Math.max(0.001F, damage));

            if (shieldBlocking && target.getHealth() >= before)
            {
                return;
            }

            float exact = Math.max(0F, before - damage);

            if (target.getHealth() != exact)
            {
                target.setHealth(exact);
            }
        }
    }

    private boolean isShieldBlocking(LivingEntity target)
    {
        return target.isBlocking() && target.getActiveItem().isOf(Items.SHIELD);
    }

    private LivingEntity resolveTarget(LivingEntity actor)
    {
        int targetIndex = this.target.get();

        if (targetIndex < 0)
        {
            return actor;
        }

        if (targetIndex == recordingReplay)
        {
            return recordingPlayer;
        }

        if (replayContext == null || actorContext == null || targetIndex >= replayContext.size())
        {
            return null;
        }

        Replay replay = replayContext.get(targetIndex);

        return replay == null ? null : actorContext.get(replay.getId());
    }

    @Override
    protected Clip create()
    {
        return new DamageActionClip();
    }
}
