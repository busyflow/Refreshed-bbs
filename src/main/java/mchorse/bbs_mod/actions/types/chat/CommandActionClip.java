package mchorse.bbs_mod.actions.types.chat;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.command.ServerCommandSource;

public class CommandActionClip extends ActionClip
{
    public final ValueString command = new ValueString("command", "");

    public CommandActionClip()
    {
        this.add(this.command);
    }

    @Override
    public void applyAction(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        this.applyPositionRotation(player, replay, tick);

        String command = this.command.get();

        /* Run at op permission (level 4) so op-gated commands like /damage, /summon, /effect work
         * from a replay's command clip. The actor entity's own command source defaults to level 0,
         * which silently fails those commands — e.g. another replay's "/damage <me> ..." would do
         * nothing while recording as a different replay. Keep the actor (when present) as the source
         * entity so @s / relative coords still resolve from its position. */
        ServerCommandSource source = (actor == null
            ? player.getCommandSource()
            : actor.getCommandSource()).withLevel(4);

        player.getServer().getCommandManager().executeWithPrefix(source, command);
    }

    @Override
    protected Clip create()
    {
        return new CommandActionClip();
    }
}