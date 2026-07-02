package mchorse.bbs_mod.actions.types.item;

import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.mc.ValueItemStack;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.ItemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;

import java.util.Objects;
import java.util.function.Predicate;

public abstract class ItemActionClip extends ActionClip
{
    public static final String REPLAY_ITEM_TAG = "bbs_replay_item";
    private static final String REPLAY_ITEM_FILM_TAG_PREFIX = "bbs_replay_item_film_";
    private static final String REPLAY_ITEM_REPLAY_TAG_PREFIX = "bbs_replay_item_";
    private static final String REPLAY_ITEM_DROP_TAG_PREFIX = "bbs_replay_item_drop_";

    public final ValueItemStack itemStack = new ValueItemStack("stack");
    public final ValueBoolean hand = new ValueBoolean("hand", true);

    public ItemActionClip()
    {
        super();

        this.add(this.itemStack);
        this.add(this.hand);
    }

    protected static void tagReplayItem(ItemEntity entity, Film film, Replay replay, Clip clip, int tick)
    {
        entity.addCommandTag(REPLAY_ITEM_TAG);
        entity.addCommandTag(getFilmItemTag(film));
        entity.addCommandTag(getReplayItemTag(replay));
        entity.addCommandTag(getDropEventTag(replay, clip, tick));
    }

    public static boolean isReplayItem(ItemEntity entity)
    {
        return entity.getCommandTags().contains(REPLAY_ITEM_TAG);
    }

    protected static boolean isReplayItem(ItemEntity entity, Film film)
    {
        return entity.getCommandTags().contains(REPLAY_ITEM_TAG)
            && (film == null || entity.getCommandTags().contains(getFilmItemTag(film)) || !hasTagWithPrefix(entity, REPLAY_ITEM_FILM_TAG_PREFIX));
    }

    protected static boolean isReplayItem(ItemEntity entity, Film film, Replay replay)
    {
        return entity.getCommandTags().contains(REPLAY_ITEM_TAG)
            && entity.getCommandTags().contains(getReplayItemTag(replay))
            && (film == null || entity.getCommandTags().contains(getFilmItemTag(film)) || !hasTagWithPrefix(entity, REPLAY_ITEM_FILM_TAG_PREFIX));
    }

    protected static void removeReplayItemsForDrop(ServerWorld world, Film film, Replay replay, Clip clip, int tick)
    {
        String dropTag = getDropEventTag(replay, clip, tick);

        removeReplayItems(world, (item) -> item.getCommandTags().contains(dropTag));
    }

    public static void removeReplayItemsForFilm(ServerWorld world, Film film)
    {
        String filmTag = getFilmItemTag(film);

        removeReplayItems(world, (item) ->
            film == null
                || item.getCommandTags().contains(filmTag)
                || !hasTagWithPrefix(item, REPLAY_ITEM_FILM_TAG_PREFIX)
        );
    }

    private static void removeReplayItems(ServerWorld world, Predicate<ItemEntity> predicate)
    {
        if (world == null || predicate == null)
        {
            return;
        }

        double radius = 30000000D;
        Box box = new Box(-radius, world.getBottomY(), -radius, radius, world.getTopY(), radius);

        for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, box, (item) -> isReplayItem(item) && predicate.test(item)))
        {
            item.discard();
        }
    }

    private static boolean hasTagWithPrefix(ItemEntity entity, String prefix)
    {
        for (String tag : entity.getCommandTags())
        {
            if (tag.startsWith(prefix))
            {
                return true;
            }
        }

        return false;
    }

    private static String getFilmItemTag(Film film)
    {
        String id = film == null ? "unknown" : film.getId();

        return REPLAY_ITEM_FILM_TAG_PREFIX + Integer.toHexString(id == null ? 0 : id.hashCode());
    }

    private static String getReplayItemTag(Replay replay)
    {
        String id = replay == null ? "unknown" : replay.getId();

        return REPLAY_ITEM_REPLAY_TAG_PREFIX + Integer.toHexString(id == null ? 0 : id.hashCode());
    }

    private static String getDropEventTag(Replay replay, Clip clip, int tick)
    {
        String replayId = replay == null ? "unknown" : replay.getId();
        String clipId = clip == null ? "unknown" : clip.getId();
        String clipClass = clip == null ? "unknown" : clip.getClass().getName();
        int clipTick = clip == null ? 0 : clip.tick.get();
        int clipLayer = clip == null ? 0 : clip.layer.get();

        return REPLAY_ITEM_DROP_TAG_PREFIX + Integer.toHexString(Objects.hash(replayId, clipId, clipClass, clipTick, clipLayer, tick));
    }
}
