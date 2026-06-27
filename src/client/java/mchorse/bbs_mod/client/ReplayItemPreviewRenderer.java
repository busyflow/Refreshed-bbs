package mchorse.bbs_mod.client;

import mchorse.bbs_mod.actions.types.item.ItemDropActionClip;
import mchorse.bbs_mod.actions.types.item.ItemPickupActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.utils.clips.Clip;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ReplayItemPreviewRenderer
{
    private static final double PICKUP_RADIUS = 1.25D;
    private static final double PICKUP_RADIUS_SQUARED = PICKUP_RADIUS * PICKUP_RADIUS;
    private static final double ITEM_GRAVITY = -0.04D;
    private static final double ITEM_DRAG = 0.98D;
    private static final int ITEM_DESPAWN_AGE = 6000;
    private static final Map<Clip, ItemEntity> PREVIEW_ENTITIES = new IdentityHashMap<>();

    private ReplayItemPreviewRenderer()
    {}

    public static void render(Film film, int tick, WorldRenderContext context)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (film == null || mc == null || mc.world == null || context == null || context.consumers() == null)
        {
            return;
        }

        List<PreviewDrop> drops = collectDrops(film, tick);

        if (drops.isEmpty())
        {
            PREVIEW_ENTITIES.clear();

            return;
        }

        Set<Clip> activeClips = Collections.newSetFromMap(new IdentityHashMap<>());

        for (PreviewDrop drop : drops)
        {
            activeClips.add(drop.clip);
        }

        PREVIEW_ENTITIES.keySet().removeIf((clip) -> !activeClips.contains(clip));

        Vec3d camera = context.camera().getPos();

        for (PreviewDrop drop : drops)
        {
            if (drop.stack.isEmpty())
            {
                continue;
            }

            renderDrop(mc.world, context, camera, drop);
        }
    }

    private static List<PreviewDrop> collectDrops(Film film, int tick)
    {
        List<TimedClip> timedClips = new ArrayList<>();
        List<Replay> replays = film.replays.getList();

        for (Replay replay : replays)
        {
            if (replay == null || !replay.enabled.get())
            {
                continue;
            }

            int replayTick = replay.getTick(tick);

            for (Clip clip : replay.actions.get())
            {
                if (!clip.enabled.get() || clip.tick.get() > replayTick)
                {
                    continue;
                }

                if (clip instanceof ItemDropActionClip || clip instanceof ItemPickupActionClip)
                {
                    timedClips.add(new TimedClip(replay, replayTick, clip));
                }
            }
        }

        timedClips.sort(Comparator
            .comparingInt((TimedClip clip) -> clip.clip.tick.get())
            .thenComparingInt((TimedClip clip) -> clip.clip.layer.get()));

        List<PreviewDrop> drops = new ArrayList<>();

        for (TimedClip timedClip : timedClips)
        {
            Clip clip = timedClip.clip;

            if (clip instanceof ItemDropActionClip drop)
            {
                ItemStack stack = drop.itemStack.get().copy();
                int age = Math.max(0, timedClip.replayTick - clip.tick.get());

                if (!stack.isEmpty() && age < ITEM_DESPAWN_AGE)
                {
                    drops.add(new PreviewDrop(
                        stack,
                        clip,
                        resolveDropPosition(drop, timedClip.replay),
                        new Vec3d(drop.velocityX.get(), drop.velocityY.get(), drop.velocityZ.get()),
                        clip.tick.get(),
                        age
                    ));
                }
            }
            else if (clip instanceof ItemPickupActionClip pickup)
            {
                consumePickup(drops, pickup, timedClip.replay, timedClip.replayTick);
            }
        }

        drops.removeIf((drop) -> drop.stack.isEmpty());

        return drops;
    }

    private static Vec3d resolveDropPosition(ItemDropActionClip clip, Replay replay)
    {
        double x = clip.posX.get();
        double y = clip.posY.get();
        double z = clip.posZ.get();

        if (clip.relative.get())
        {
            int tick = clip.tick.get();

            x += replay.keyframes.x.interpolate(tick);
            y += replay.keyframes.y.interpolate(tick);
            z += replay.keyframes.z.interpolate(tick);
        }

        return new Vec3d(x, y, z);
    }

    private static Vec3d resolvePickupPosition(ItemPickupActionClip clip, Replay replay)
    {
        double x = clip.posX.get();
        double y = clip.posY.get();
        double z = clip.posZ.get();

        if (clip.relative.get())
        {
            int tick = clip.tick.get();

            x += replay.keyframes.x.interpolate(tick);
            y += replay.keyframes.y.interpolate(tick);
            z += replay.keyframes.z.interpolate(tick);
        }

        return new Vec3d(x, y, z);
    }

    private static Vec3d resolvePickerPosition(Replay replay, int tick)
    {
        return new Vec3d(
            replay.keyframes.x.interpolate(tick),
            replay.keyframes.y.interpolate(tick),
            replay.keyframes.z.interpolate(tick)
        );
    }

    private static void consumePickup(List<PreviewDrop> drops, ItemPickupActionClip pickup, Replay replay, int replayTick)
    {
        Vec3d pickupPos = resolvePickupPosition(pickup, replay);
        int pickupTick = Math.min(replayTick, pickup.tick.get());
        Vec3d pickerPos = resolvePickerPosition(replay, pickupTick);
        ItemStack expected = pickup.itemStack.get();
        PreviewDrop closest = null;
        double closestDistance = Double.MAX_VALUE;

        for (PreviewDrop drop : drops)
        {
            if (drop.stack.isEmpty() || !matches(expected, drop.stack))
            {
                continue;
            }

            Vec3d position = drop.getPositionAtTick(pickupTick);
            double distance = position.squaredDistanceTo(pickupPos);
            double pickerDistance = position.squaredDistanceTo(pickerPos);

            if (distance <= PICKUP_RADIUS_SQUARED && pickerDistance <= PICKUP_RADIUS_SQUARED && distance < closestDistance)
            {
                closest = drop;
                closestDistance = distance;
            }
        }

        if (closest == null)
        {
            return;
        }

        int count = expected.isEmpty() ? closest.stack.getCount() : Math.min(expected.getCount(), closest.stack.getCount());

        closest.stack.decrement(Math.max(0, count));
    }

    private static boolean matches(ItemStack expected, ItemStack actual)
    {
        return expected.isEmpty() || ItemStack.canCombine(expected, actual);
    }

    private static void renderDrop(World world, WorldRenderContext context, Vec3d camera, PreviewDrop drop)
    {
        Vec3d position = clampToGround(world, drop.getRenderPosition(context.tickDelta()));
        ItemEntity entity = PREVIEW_ENTITIES.get(drop.clip);

        if (entity == null || entity.getWorld() != world)
        {
            entity = new ItemEntity(world, position.x, position.y, position.z, drop.stack.copy(), drop.velocity.x, drop.velocity.y, drop.velocity.z);
            PREVIEW_ENTITIES.put(drop.clip, entity);
        }

        entity.setPosition(position.x, position.y, position.z);
        entity.setVelocity(drop.velocity);
        entity.setStack(drop.stack.copy());

        BlockPos lightPos = BlockPos.ofFloored(position);
        int sky = world.getLightLevel(LightType.SKY, lightPos);
        int block = world.getLightLevel(LightType.BLOCK, lightPos);
        int light = LightmapTextureManager.pack(block, sky);

        MinecraftClient.getInstance().getEntityRenderDispatcher().render(
            entity,
            position.x - camera.x,
            position.y - camera.y,
            position.z - camera.z,
            0F,
            context.tickDelta(),
            context.matrixStack(),
            context.consumers(),
            light
        );
    }

    private static Vec3d getPosition(PreviewDrop drop)
    {
        return drop.getPosition();
    }

    /**
     * Rest the previewed item on top of the first solid block beneath it,
     * so it settles on the ground like a vanilla item instead of sinking
     * through the floor as the analytical free-fall keeps integrating.
     */
    private static Vec3d clampToGround(World world, Vec3d position)
    {
        BlockPos.Mutable pos = new BlockPos.Mutable(
            MathHelper.floor(position.x),
            MathHelper.floor(position.y),
            MathHelper.floor(position.z)
        );

        while (pos.getY() >= world.getBottomY())
        {
            BlockState state = world.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(world, pos);

            if (!shape.isEmpty())
            {
                double top = pos.getY() + shape.getMax(Direction.Axis.Y);

                return position.y < top ? new Vec3d(position.x, top, position.z) : position;
            }

            pos.move(0, -1, 0);
        }

        return position;
    }

    private static Vec3d simulateItemPosition(Vec3d position, Vec3d velocity, double age)
    {
        double ticks = Math.max(0D, Math.min(age, ITEM_DESPAWN_AGE));

        if (ticks <= 0D)
        {
            return position;
        }

        double dragPower = Math.pow(ITEM_DRAG, ticks);
        double velocitySum = (1D - dragPower) / (1D - ITEM_DRAG);
        double gravitySum = ITEM_GRAVITY * ticks + (ITEM_DRAG * ITEM_GRAVITY / (1D - ITEM_DRAG)) * (ticks - velocitySum);

        return position.add(
            velocity.x * velocitySum,
            velocity.y * velocitySum + gravitySum,
            velocity.z * velocitySum
        );
    }

    private record TimedClip(Replay replay, int replayTick, Clip clip) {}

    private static class PreviewDrop
    {
        private final ItemStack stack;
        private final Clip clip;
        private final Vec3d position;
        private final Vec3d velocity;
        private final int tick;
        private final int age;

        private PreviewDrop(ItemStack stack, Clip clip, Vec3d position, Vec3d velocity, int tick, int age)
        {
            this.stack = stack;
            this.clip = clip;
            this.position = position;
            this.velocity = velocity;
            this.tick = tick;
            this.age = age;
        }

        private Vec3d getPosition()
        {
            return simulateItemPosition(this.position, this.velocity, this.age);
        }

        private Vec3d getRenderPosition(float tickDelta)
        {
            return simulateItemPosition(this.position, this.velocity, this.age + tickDelta);
        }

        private Vec3d getPositionAtTick(int tick)
        {
            return simulateItemPosition(this.position, this.velocity, Math.max(0, tick - this.tick));
        }
    }
}
