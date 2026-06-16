package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.client.ReplayItemPreviewRenderer;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import java.util.List;
import java.util.Map;

public class WorldFilmController extends BaseFilmController
{
    protected CameraClipContext context;
    protected Position position = new Position();

    public int tick;
    public int duration;

    public WorldFilmController(Film film)
    {
        super(film);

        this.createEntities();

        this.duration = this.calculatePlaybackDuration(film);
        this.context = new CameraClipContext();
        this.context.clips = film.camera;
    }

    private int calculatePlaybackDuration(Film film)
    {
        int duration = film.camera.calculateDuration();
        Replay replay = film.getFirstPersonReplay();

        if (replay == null)
        {
            return duration;
        }

        duration = Math.max(duration, replay.actions.calculateDuration());

        for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
        {
            if (!channel.isEmpty())
            {
                duration = Math.max(duration, (int) Math.ceil(channel.getLength()) + 1);
            }
        }

        return duration;
    }

    @Override
    public Map<String, Integer> getActors()
    {
        return BBSModClient.getFilms().actors.get(this.film.getId());
    }

    @Override
    public int getTick()
    {
        return this.tick;
    }

    @Override
    public boolean hasFinished()
    {
        return this.tick >= this.duration;
    }

    @Override
    public void update()
    {
        if (!this.paused)
        {
            this.tick += 1;
        }

        super.update();
    }

    @Override
    public void render(WorldRenderContext context)
    {
        super.render(context);

        int tick = Math.max(this.tick, 0);

        Map<String, Integer> actors = this.getActors();

        if (actors == null || actors.isEmpty())
        {
            ReplayItemPreviewRenderer.render(this.film, tick, context);
        }

        List<Clip> clips = this.context.clips.getClips(tick);

        if (clips.isEmpty())
        {
            return;
        }

        this.context.clipData.clear();
        this.context.setup(tick, context.tickDelta());

        for (Clip clip : clips)
        {
            this.context.apply(clip, this.position);
        }

        this.context.currentLayer = 0;

        AudioClientClip.manageSounds(this.context);
    }

    @Override
    public void shutdown()
    {
        this.context.shutdown();
    }
}
