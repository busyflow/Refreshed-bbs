package mchorse.bbs_mod.film;

import com.mojang.blaze3d.systems.RenderSystem;
import io.netty.util.collection.IntObjectHashMap;
import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.renderer.ModelBlockEntityRenderer;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.film.replays.PerLimbService;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.cubic.ik.IKControl;
import mchorse.bbs_mod.cubic.ik.IKControls;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.mixin.LimbAnimatorAccessor;
import mchorse.bbs_mod.mixin.client.ClientPlayerEntityAccessor;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.joml.Vectors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LimbAnimator;
import net.minecraft.entity.MovementType;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

public abstract class BaseFilmController
{
    public final Film film;

    protected IntObjectMap<IEntity> entities = new IntObjectHashMap<>();

    public boolean paused;
    public int exception = -1;

    /* Pose cache: when paused and the tick hasn't changed, skip the expensive
     * applyProperties + applyTargetOverrides pass (pose interpolation, IK target
     * resolution, etc.) since the result is identical to the previous frame. */
    private int lastAppliedTick = Integer.MIN_VALUE;
    private float lastAppliedDelta = Float.NaN;

    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final Vector3f TEMP_VECTOR = new Vector3f();

    /* Rendering helpers */

    public static void renderEntity(FilmControllerContext context)
    {
        IntObjectMap<IEntity> entities = context.entities;
        IEntity entity = context.entity;
        Camera camera = context.camera;
        MatrixStack stack = context.stack;
        float transition = context.transition;

        Form form = entity.getForm();

        if (form == null)
        {
            return;
        }

        if (entity.getDeathTime() >= 20)
        {
            return;
        }

        Vector3d position = Vectors.TEMP_3D.set(
            Lerps.lerp(entity.getPrevX(), entity.getX(), transition),
            Lerps.lerp(entity.getPrevY(), entity.getY(), transition),
            Lerps.lerp(entity.getPrevZ(), entity.getZ(), transition)
        );

        double cx = camera.getPos().x;
        double cy = camera.getPos().y;
        double cz = camera.getPos().z;

        boolean relative = context.replay != null && context.relative;

        if (relative)
        {
            cx = context.replay.keyframes.x.interpolate(0F) + context.replay.relativeOffset.get().x;
            cy = context.replay.keyframes.y.interpolate(0F) + context.replay.relativeOffset.get().y;
            cz = context.replay.keyframes.z.interpolate(0F) + context.replay.relativeOffset.get().z;
        }

        Matrix4f target = null;
        Matrix4f defaultMatrix = getMatrixForRenderWithRotation(entity, cx, cy, cz, transition);
        float opacity = 1F;

        if (!relative)
        {
            Pair<Matrix4f, Float> pair = getTotalMatrix(entities, form.anchor.get(), defaultMatrix, cx, cy, cz, transition, 0);

            target = pair.a;
            opacity = pair.b;
        }

        if (target != null)
        {
            Vector3f v = target.getTranslation(new Vector3f());
            Vector3f v2 = defaultMatrix.getTranslation(new Vector3f());

            position.x += v.x - v2.x;
            position.y += v.y - v2.y;
            position.z += v.z - v2.z;
        }
        else
        {
            target = defaultMatrix;
        }

        Matrix4f targetWorld;

        if (relative)
        {
            targetWorld = new Matrix4f(target);
        }
        else
        {
            Matrix4f defaultWorldMatrix = getMatrixForRenderWithRotation(entity, 0D, 0D, 0D, transition);
            Pair<Matrix4f, Float> pairWorld = getTotalMatrix(entities, form.anchor.get(), defaultWorldMatrix, 0D, 0D, 0D, transition, 0);

            targetWorld = pairWorld.a != null ? pairWorld.a : defaultWorldMatrix;
        }

        BlockPos pos = BlockPos.ofFloored(position.x, position.y + 0.5D, position.z);
        int sky = entity.getWorld().getLightLevel(LightType.SKY, pos);
        int torch = entity.getWorld().getLightLevel(LightType.BLOCK, pos);
        int light = LightmapTextureManager.pack(torch, sky);
        int overlay = OverlayTexture.packUv(OverlayTexture.getU(0F), OverlayTexture.getV(entity.getHurtTimer() > 0));

        FormRenderingContext formContext = new FormRenderingContext()
            .set(FormRenderType.ENTITY, entity, stack, light, overlay, transition)
            .camera(camera)
            .stencilMap(context.map)
            .color(context.color);

        stack.push();

        if (relative)
        {
            stack.peek().getPositionMatrix().identity();
            stack.peek().getNormalMatrix().identity();
        }

        formContext.world.peek().getPositionMatrix().identity();
        formContext.world.peek().getNormalMatrix().identity();
        MatrixStackUtils.multiply(formContext.world, targetWorld);

        MatrixStackUtils.multiply(stack, target);
        FormUtilsClient.render(form, formContext);

        if (UIBaseMenu.renderAxes)
        {
            if (context.bone != null) renderAxes(context.bone, context.space, context.map, form, entity, transition, stack);
            if (context.bone2 != null && context.map == null) renderAxes(context.bone2, context.space2, context.map, form, entity, transition, stack);
        }

        stack.pop();

        if (!relative && context.map == null && opacity > 0F && context.shadowRadius > 0F)
        {
            double shadowX = position.x;
            double shadowY = position.y;
            double shadowZ = position.z;
            FormRenderer renderer = FormUtilsClient.getRenderer(FormUtils.getRoot(form));

            if (renderer != null && !BBSRendering.isIrisShadowPass())
            {
                Vector3f displacement = renderer.getShadowDisplacement(entity, transition);

                if (displacement != null)
                {
                    target.transformDirection(displacement);

                    shadowX += displacement.x;
                    shadowY += displacement.y;
                    shadowZ += displacement.z;
                }
            }

            stack.push();
            stack.translate(shadowX - cx, shadowY - cy, shadowZ - cz);

            ModelBlockEntityRenderer.renderShadow(context.consumers, stack, transition, shadowX, shadowY, shadowZ, 0F, 0F, 0F, context.shadowRadius, opacity);

            stack.pop();
        }

        if (!relative && !context.nameTag.isEmpty() && context.map == null)
        {
            stack.push();
            stack.translate(position.x - cx, position.y - cy, position.z - cz);

            renderNameTag(entity, Text.literal(StringUtils.processColoredText(context.nameTag)), stack, context.consumers, light);

            stack.pop();
        }

        RenderSystem.enableDepthTest();
    }

    private static void renderAxes(String bone, TransformSpace space, StencilMap stencilMap, Form form, IEntity entity, float transition, MatrixStack stack)
    {
        String mapKey = bone != null && bone.contains(PerLimbService.POSE_BONES) ? bone.replace(PerLimbService.POSE_BONES, "") : bone;
        Form root = FormUtils.getRoot(form);
        MatrixCache map = FormUtilsClient.getRenderer(root).collectMatrices(entity, transition);
        Matrix4f matrix = space == TransformSpace.LOCAL ? map.get(mapKey).matrix() : map.get(mapKey).origin();

        if (matrix != null)
        {
            /* LOCAL strips the bone's scale (the gizmo must not inherit it, the
             * form editor does the same); WORLD keeps only the position. */
            if (space == TransformSpace.LOCAL) matrix = MatrixStackUtils.stripScale(matrix);
            else if (space == TransformSpace.WORLD) matrix = new Matrix4f().translation(matrix.getTranslation(new Vector3f()));

            stack.push();
            MatrixStackUtils.multiply(stack, matrix);

            if (stencilMap == null)
            {
                Gizmo.INSTANCE.render(stack);
            }
            else
            {
                Gizmo.INSTANCE.renderStencil(stack, stencilMap);
            }

            RenderSystem.enableDepthTest();
            stack.pop();
        }
    }

    public static Pair<Matrix4f, Float> getTotalMatrix(IntObjectMap<IEntity> entities, Anchor value, Matrix4f defaultMatrix, double cx, double cy, double cz, float transition, int i)
    {
        return getTotalMatrix(entities, value, defaultMatrix, cx, cy, cz, transition, i, false);
    }

    public static Pair<Matrix4f, Float> getTotalMatrix(IntObjectMap<IEntity> entities, Anchor value, Matrix4f defaultMatrix, double cx, double cy, double cz, float transition, int i, boolean fullMatrix)
    {
        /* Stupid recursion stop, I don't think anyone would need more than that */
        if (i > 5)
        {
            return new Pair<>(defaultMatrix, 1F);
        }

        boolean same = value.previous == null || Objects.equals(value, value.previous);
        boolean only = value.x <= 0F && value.previous != null;
        Pair<Matrix4f, Float> result = new Pair<>(null, 1F);

        if (same || only)
        {
            Anchor anchor = same ? value : value.previous;
            Matrix4f matrix = getEntityMatrix(entities, cx, cy, cz, anchor, defaultMatrix, transition, i, fullMatrix);

            matrix = applyAnchorTransform(matrix, anchor);

            if (matrix != defaultMatrix)
            {
                result.a = matrix;
                result.b = 0F;
            }
        }
        else
        {
            Matrix4f matrix = getEntityMatrix(entities, cx, cy, cz, value, defaultMatrix, transition, i, fullMatrix);
            Matrix4f lastMatrix = getEntityMatrix(entities, cx, cy, cz, value.previous, defaultMatrix, transition, i, fullMatrix);

            matrix = applyAnchorTransform(matrix, value);
            lastMatrix = applyAnchorTransform(lastMatrix, value.previous);

            result.a = value.x >= 1F ? matrix : Matrices.lerp(lastMatrix, matrix, value.x);

            if (value.isFadeOut()) result.b = value.x;
            else if (value.isFadeIn()) result.b = 1F - value.x;
            else result.b = 0F;
        }

        return result;
    }

    private static Matrix4f applyAnchorTransform(Matrix4f matrix, Anchor anchor)
    {
        if (matrix == null || anchor == null || anchor.transform.isDefault())
        {
            return matrix;
        }

        return matrix.mul(anchor.transform.createMatrix());
    }

    public static Matrix4f getEntityMatrix(IntObjectMap<IEntity> entities, double cameraX, double cameraY, double cameraZ, Anchor anchor, Matrix4f defaultMatrix, float transition, int i)
    {
        return getEntityMatrix(entities, cameraX, cameraY, cameraZ, anchor, defaultMatrix, transition, i, false);
    }

    public static Matrix4f getEntityMatrix(IntObjectMap<IEntity> entities, double cameraX, double cameraY, double cameraZ, Anchor anchor, Matrix4f defaultMatrix, float transition, int i, boolean fullMatrix)
    {
        IEntity entity = entities.get(anchor.replay);

        if (entity != null)
        {
            Matrix4f basic = getMatrixForRenderWithRotation(entity, cameraX, cameraY, cameraZ, transition);

            Form form = entity.getForm();

            if (form != null)
            {
                Pair<Matrix4f, Float> totalMatrix = getTotalMatrix(entities, form.anchor.get(), basic, cameraX, cameraY, cameraZ, transition, i + 1, fullMatrix);

                if (totalMatrix.a != null)
                {
                    basic = totalMatrix.a;
                }

                MatrixCache map = FormUtilsClient.getRenderer(form).collectMatrices(entity, transition);
                Matrix4f matrix = map.get(anchor.attachment).matrix();

                if (matrix != null)
                {
                    basic.mul(matrix);

                    if (!fullMatrix && anchor.scale)
                    {
                        Matrix3f mat = new Matrix3f();
                        Vector3f v = new Vector3f();
                        basic.get3x3(mat);

                        mat.getColumn(0, v); v.normalize(); mat.setColumn(0, v);
                        mat.getColumn(1, v); v.normalize(); mat.setColumn(1, v);
                        mat.getColumn(2, v); v.normalize(); mat.setColumn(2, v);

                        basic.set3x3(mat);
                    }

                    if (!fullMatrix && anchor.translate)
                    {
                        Vector3f t = new Vector3f();
                        basic.getTranslation(t);
                        basic.set(defaultMatrix);
                        basic.setTranslation(t);
                    }
                }
            }

            return basic;
        }

        return defaultMatrix;
    }

    public static Matrix4f getMatrixForRenderWithRotation(IEntity entity, double cameraX, double cameraY, double cameraZ, float tickDelta)
    {
        double x = Lerps.lerp(entity.getPrevX(), entity.getX(), tickDelta) - cameraX;
        double y = Lerps.lerp(entity.getPrevY(), entity.getY(), tickDelta) - cameraY;
        double z = Lerps.lerp(entity.getPrevZ(), entity.getZ(), tickDelta) - cameraZ;

        Matrix4f matrix = new Matrix4f();

        float bodyYaw = Lerps.lerp(entity.getPrevBodyYaw(), entity.getBodyYaw(), tickDelta);

        matrix.translate((float) x, (float) y, (float) z);
        matrix.rotateY(MathUtils.toRad(-bodyYaw));

        return matrix;
    }

    public static Matrix4f getGizmoBoneCompositeMatrix(
        IntObjectMap<IEntity> entities,
        IEntity entity,
        Replay replay,
        double cameraX,
        double cameraY,
        double cameraZ,
        float transition,
        String bonePath,
        boolean useBoneMatrix
    )
    {
        Matrix4f matrix = getBoneCompositeMatrix(entities, entity, replay, cameraX, cameraY, cameraZ, transition, bonePath, useBoneMatrix);

        return matrix == null ? null : MatrixStackUtils.stripScale(matrix);
    }

    /**
     * The same composite as {@link #getGizmoBoneCompositeMatrix} but with the bone's scale kept.
     * The gizmo drops scale on purpose (a gizmo must not inherit it); world-space transform capture
     * (e.g. the motion path's bone trajectory) needs the full matrix, so it goes through this
     * variant instead.
     */
    public static Matrix4f getBoneCompositeMatrix(
        IntObjectMap<IEntity> entities,
        IEntity entity,
        Replay replay,
        double cameraX,
        double cameraY,
        double cameraZ,
        float transition,
        String bonePath,
        boolean useBoneMatrix
    )
    {
        if (entity == null || entity.getForm() == null || bonePath == null)
        {
            return null;
        }

        Form form = entity.getForm();
        boolean relative = replay != null && replay.relative.get();

        double cx = cameraX;
        double cy = cameraY;
        double cz = cameraZ;

        if (relative && replay != null)
        {
            cx = replay.keyframes.x.interpolate(0F) + replay.relativeOffset.get().x;
            cy = replay.keyframes.y.interpolate(0F) + replay.relativeOffset.get().y;
            cz = replay.keyframes.z.interpolate(0F) + replay.relativeOffset.get().z;
        }

        Matrix4f defaultMatrix = getMatrixForRenderWithRotation(entity, cx, cy, cz, transition);
        Matrix4f target;

        if (!relative)
        {
            Pair<Matrix4f, Float> pair = getTotalMatrix(entities, form.anchor.get(), defaultMatrix, cx, cy, cz, transition, 0);

            target = pair.a != null ? pair.a : defaultMatrix;
        }
        else
        {
            target = defaultMatrix;
        }

        String mapKey = bonePath.contains(PerLimbService.POSE_BONES)
            ? bonePath.replace(PerLimbService.POSE_BONES, "")
            : bonePath;

        Form root = FormUtils.getRoot(form);
        MatrixCache map = FormUtilsClient.getRenderer(root).collectMatrices(entity, transition);
        MatrixCacheEntry entry = map.get(mapKey);
        Matrix4f bone = entry == null ? null : (useBoneMatrix ? entry.matrix() : entry.origin());

        if (bone == null)
        {
            return null;
        }

        return new Matrix4f(target).mul(bone);
    }

    private static void renderNameTag(IEntity entity, Text text, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light)
    {
        boolean sneaking = !entity.isSneaking();
        float hitboxH = (float) entity.getPickingHitbox().h + 0.5F;

        matrices.push();
        matrices.translate(0F, hitboxH, 0F);
        matrices.multiply(MinecraftClient.getInstance().getEntityRenderDispatcher().getRotation());
        matrices.scale(-0.025F, -0.025F, 0.025F);

        Matrix4f matrix4f = matrices.peek().getPositionMatrix();
        TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;

        float opacity = MinecraftClient.getInstance().options.getTextBackgroundOpacity(0.25F);
        int background = (int) (opacity * 255F) << 24;
        float h = (float) (-textRenderer.getWidth(text) / 2);

        textRenderer.draw(text, h, 0, 0x20ffffff, false, matrix4f, vertexConsumers, sneaking ? TextRenderer.TextLayerType.SEE_THROUGH : TextRenderer.TextLayerType.NORMAL, background, light);

        if (sneaking)
        {
            textRenderer.draw(text, h, 0, -1, false, matrix4f, vertexConsumers, TextRenderer.TextLayerType.NORMAL, 0, light);
        }

        matrices.pop();
    }

    /* Film controller */

    public BaseFilmController(Film film)
    {
        this.film = film;
    }

    public IntObjectMap<IEntity> getEntities()
    {
        return this.entities;
    }

    public void togglePause()
    {
        this.paused = !this.paused;
    }

    public void createEntities()
    {
        this.entities.clear();

        if (this.film == null)
        {
            return;
        }

        int i = 0;

        for (Replay replay : this.film.replays.getList())
        {
            if (replay.enabled.get())
            {
                World world = MinecraftClient.getInstance().world;
                IEntity entity = new StubEntity(world);

                entity.setForm(FormUtils.copy(replay.form.get()));
                replay.keyframes.apply(0, entity);
                entity.setPrevX(entity.getX());
                entity.setPrevY(entity.getY());
                entity.setPrevZ(entity.getZ());

                entity.setPrevYaw(entity.getYaw());
                entity.setPrevHeadYaw(entity.getHeadYaw());
                entity.setPrevPitch(entity.getPitch());
                entity.setPrevBodyYaw(entity.getBodyYaw());

                this.entities.put(i, entity);
            }

            i += 1;
        }
    }

    public abstract Map<String, Integer> getActors();

    public abstract int getTick();

    public boolean hasFinished()
    {
        return false;
    }

    public void update()
    {
        this.updateEntities(this.getTick());
    }

    protected void updateEntities(int ticks)
    {
        mchorse.bbs_mod.actions.types.LookActionClip.setContext(this.entities, ticks);

        for (Map.Entry<Integer, IEntity> entry : this.entities.entrySet())
        {
            int i = entry.getKey();
            IEntity entity = entry.getValue();
            List<Replay> replays = this.film.replays.getList();
            Replay replay = CollectionUtils.getSafe(replays, i);

            if (!this.canUpdate(i, replay, entity, UpdateMode.UPDATE))
            {
                continue;
            }

            if (replay != null)
            {
                int replayTick = replay.getTick(ticks);

                this.updateEntityAndForm(entity, replayTick);
                this.applyReplay(replay, replayTick, entity);

                Map<String, Integer> actors = this.getActors();
                boolean spawnedNearActor = false;

                if (actors != null)
                {
                    Integer entityId = actors.get(replay.getId());

                    if (entityId != null)
                    {
                        Entity anEntity = MinecraftClient.getInstance().world.getEntityById(entityId);

                        if (anEntity instanceof ActorEntity actor)
                        {
                            /* Force synchronize entity angles */
                            actor.setYaw(replay.keyframes.yaw.interpolate(replayTick).floatValue());
                            actor.setHeadYaw(replay.keyframes.headYaw.interpolate(replayTick).floatValue());
                            actor.setBodyYaw(replay.keyframes.bodyYaw.interpolate(replayTick).floatValue());
                            actor.setPitch(replay.keyframes.pitch.interpolate(replayTick).floatValue());
                            /* Use the actor's persistent MCEntity wrapper instead of
                             * allocating a fresh one each tick — keeps the wrapper's
                             * cached state (lastVelocity, prevPrevBodyYaw, prevExtraVariables)
                             * coherent with the same wrapper used by ActorEntityRenderer
                             * and ActorEntity.tick, and avoids per-tick GC pressure. */
                            replay.applyClientActions(replayTick, actor.getEntity(), this.film);

                            this.spawnSprintParticles(replay, replayTick, anEntity);
                            spawnedNearActor = true;
                        }
                        else if (anEntity instanceof PlayerEntity player)
                        {
                            double x = replay.keyframes.x.interpolate(replayTick);
                            double y = replay.keyframes.y.interpolate(replayTick);
                            double z = replay.keyframes.z.interpolate(replayTick);
                            double prevX = replay.keyframes.x.interpolate(replayTick - 1);
                            double prevY = replay.keyframes.y.interpolate(replayTick - 1);
                            double prevZ = replay.keyframes.z.interpolate(replayTick - 1);

                            player.setVelocity(x - prevX, y - prevY, z - prevZ);

                            this.spawnSprintParticles(replay, replayTick, player);
                            spawnedNearActor = true;
                        }
                    }
                }

                /* No live actor in the world (preview-only stub entity) —
                 * use the world from the client + the form's hitbox width
                 * so the particles still appear under the editor preview. */
                if (!spawnedNearActor)
                {
                    World world = MinecraftClient.getInstance().world;
                    Form form = replay.form.get();
                    double width = form != null ? form.hitboxWidth.get() : 0.6D;

                    this.spawnSprintParticles(replay, replayTick, world, width);
                }
            }
        }
    }

    public void updateEndWorld()
    {
        int ticks = this.getTick();

        for (Map.Entry<Integer, IEntity> entry : this.entities.entrySet())
        {
            int i = entry.getKey();
            IEntity entity = entry.getValue();
            List<Replay> replays = this.film.replays.getList();
            Replay replay = CollectionUtils.getSafe(replays, i);

            if (!this.canUpdate(i, replay, entity, UpdateMode.UPDATE))
            {
                continue;
            }

            if (replay != null)
            {
                int replayTick = replay.getTick(ticks);

                Map<String, Integer> actors = this.getActors();

                if (actors != null)
                {
                    Integer entityId = actors.get(replay.getId());

                    if (entityId != null)
                    {
                        Entity anEntity = MinecraftClient.getInstance().world.getEntityById(entityId);

                        if (anEntity instanceof PlayerEntity player)
                        {
                            double x = replay.keyframes.x.interpolate(replayTick);
                            double y = replay.keyframes.y.interpolate(replayTick);
                            double z = replay.keyframes.z.interpolate(replayTick);
                            boolean sneaking = replay.keyframes.sneaking.interpolate(replayTick) > 0;

                            Vec3d pos = player.getPos();

                            player.move(MovementType.SELF, new Vec3d(x - pos.x, y - pos.y, z - pos.z));
                            player.setPosition(x, y, z);

                            player.setSneaking(sneaking);
                            player.setOnGround(replay.keyframes.grounded.interpolate(replayTick) > 0);

                            if (player instanceof ClientPlayerEntityAccessor accessor)
                            {
                                accessor.bbs$setIsSneakingPose(sneaking);
                            }

                            if (player instanceof ClientPlayerEntity playerEntity)
                            {
                                playerEntity.input.sneaking = sneaking;
                            }

                            player.fallDistance = replay.keyframes.fall.interpolate(replayTick).floatValue();
                        }
                    }
                }
            }
        }
    }

    protected void updateEntityAndForm(IEntity entity, int tick)
    {
        entity.update();

        if (entity.getForm() != null)
        {
            entity.getForm().update(entity);
        }
    }

    protected void applyReplay(Replay replay, int ticks, IEntity entity)
    {
        replay.keyframes.apply(ticks, entity);
        applyLimbPhaseOffset(replay, entity);
        spawnRecordedMiningParticles(replay, ticks);
        spawnArrowOnBowRelease(replay, entity, ticks);
        replay.applyClientActions(ticks, entity, this.film);
    }

    /**
     * Per-actor snapshot of last-tick item-use state so we can detect
     * the rising→falling edge of {@code isUsingItem} as the bow release
     * trigger. Keyed weakly so dead actors drop out automatically.
     */
    private static final WeakHashMap<IEntity, Boolean> LAST_USING_ITEM = new WeakHashMap<>();
    private static final WeakHashMap<IEntity, Integer> LAST_USE_TIME = new WeakHashMap<>();

    /**
     * When the replay's {@code isUsingItem} transitions from 1→0 with a
     * bow held in the recorded hand, fire an arrow from the actor's eye
     * position with velocity scaled by how much of the use cycle the
     * user got through before releasing. This is what makes replays
     * "shoot arrows like skeletons" — without it the bow draws back
     * (from the item-use channels) but nothing flies out.
     *
     * <p><b>Singleplayer only.</b> Spawning an {@link net.minecraft.entity.projectile.ArrowEntity}
     * client-side without server backing produces a visual stub that
     * doesn't move correctly. To get real physics we route the spawn
     * onto the integrated-server thread via {@code server.execute};
     * dedicated-server BBS playback won't shoot arrows because we have
     * no privileged server hook to call. That's a deferred enhancement.
     *
     * <p>We also gate on {@code BowItem} — crossbow has different
     * release semantics (charge vs. fire) and fishing rod / eating
     * shouldn't shoot anything despite using the same channels.
     */
    private static void spawnArrowOnBowRelease(Replay replay, IEntity entity, int tick)
    {
        if (replay == null || entity == null)
        {
            return;
        }

        if (replay.keyframes.isUsingItem.isEmpty())
        {
            return;
        }

        boolean usingNow = replay.keyframes.isUsingItem.interpolate(tick).doubleValue() > 0.5;
        int useTimeNow = (int) Math.round(replay.keyframes.useTime.interpolate(tick).doubleValue());
        Boolean wasUsing = LAST_USING_ITEM.get(entity);
        Integer lastUseTimeBoxed = LAST_USE_TIME.get(entity);

        /* Update the state tracker BEFORE we early-return on no-transition
         * so subsequent ticks compare against the right baseline. */
        LAST_USING_ITEM.put(entity, usingNow);
        LAST_USE_TIME.put(entity, useTimeNow);

        if (wasUsing == null || !wasUsing || usingNow)
        {
            return;
        }

        int previousUseTime = lastUseTimeBoxed == null ? 0 : lastUseTimeBoxed;

        if (previousUseTime <= 0)
        {
            return;
        }

        /* Read the recorded hand at the previous-tick state (use_time was
         * still ticking up then). The {@code using_hand} channel encodes
         * 0 = main, 1 = off. */
        int recordedHand = (int) Math.round(replay.keyframes.usingHand.interpolate(tick - 1).doubleValue());
        EquipmentSlot slot = recordedHand == 1 ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
        ItemStack heldStack = entity.getEquipmentStack(slot);

        if (heldStack == null || heldStack.isEmpty() || !(heldStack.getItem() instanceof net.minecraft.item.BowItem))
        {
            return;
        }

        if (!(entity instanceof MCEntity wrapper))
        {
            return;
        }

        Entity raw = wrapper.getMcEntity();

        if (!(raw instanceof net.minecraft.entity.LivingEntity living))
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc == null || !mc.isInSingleplayer() || mc.getServer() == null)
        {
            /* Dedicated server / direct connection / pre-server-startup
             * → no integrated server thread to schedule on. Visual stub
             * arrows aren't worth shipping; just no-op silently. */
            return;
        }

        java.util.UUID actorUuid = raw.getUuid();
        net.minecraft.registry.RegistryKey<net.minecraft.world.World> worldKey = raw.getWorld().getRegistryKey();
        int drawTicks = previousUseTime;

        /* Hand off to the server thread. The arrow needs to spawn on
         * ServerWorld for real physics; everything inside this lambda
         * runs server-side so it can call spawnEntity safely. We look
         * the owner up by UUID rather than entity-id because that's the
         * only by-id ServerWorld lookup available in 1.20.1 mappings. */
        mc.getServer().execute(() ->
        {
            net.minecraft.server.world.ServerWorld sw = mc.getServer().getWorld(worldKey);

            if (sw == null)
            {
                return;
            }

            Entity ownerOnServer = sw.getEntity(actorUuid);

            if (!(ownerOnServer instanceof net.minecraft.entity.LivingEntity ownerLiving))
            {
                return;
            }

            /* Draw progress 0..1 — vanilla bow caps at 20 ticks of pull
             * for full draw. The user's intent is "they shoot arrows",
             * so any release spawns one (no min-pull cutoff like real MC
             * which discards <0.1 pulls). Weak pulls still produce slow,
             * near-vertical arrows which looks right. */
            float pullProgress = Math.min(drawTicks / 20F, 1F);
            float velocity = pullProgress * 3F;

            /* 1.20.1's ArrowEntity has no (world, owner, stack) constructor;
             * the (world, owner) variant pulls the default arrow stack
             * internally. That's fine for visual + damage purposes. */
            net.minecraft.entity.projectile.ArrowEntity arrow =
                new net.minecraft.entity.projectile.ArrowEntity(sw, ownerLiving);

            arrow.setVelocity(ownerLiving, ownerLiving.getPitch(), ownerLiving.getYaw(), 0F, velocity, 1F);

            if (pullProgress >= 1F)
            {
                arrow.setCritical(true);
            }

            sw.spawnEntity(arrow);
        });
    }

    /**
     * Spawns the small "chipping" block-mining particles client-side
     * when the replay's mining channel indicates the actor was breaking
     * a block at this tick. Mirrors what {@code ClientPlayerInteractionManager}
     * does for the live local player — without this, replays of mining
     * sequences show nothing while the block is being chipped, only the
     * big block-break burst when it finally pops.
     *
     * <p>Direction defaults to UP because we don't record the hit face;
     * UP gives a reasonable particle stream regardless of which side the
     * player was hitting. If the face matters cosmetically later, we can
     * add a {@code mining_face} channel without breaking existing
     * recordings.
     */
    private static void spawnRecordedMiningParticles(Replay replay, int tick)
    {
        if (replay == null || replay.keyframes.mining.isEmpty())
        {
            return;
        }

        double active = replay.keyframes.mining.interpolate(tick).doubleValue();

        if (active < 0.5)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc == null || mc.particleManager == null)
        {
            return;
        }

        int bx = (int) Math.round(replay.keyframes.miningX.interpolate(tick).doubleValue());
        int by = (int) Math.round(replay.keyframes.miningY.interpolate(tick).doubleValue());
        int bz = (int) Math.round(replay.keyframes.miningZ.interpolate(tick).doubleValue());

        mc.particleManager.addBlockBreakingParticles(new BlockPos(bx, by, bz), net.minecraft.util.math.Direction.UP);
    }

    /**
     * Tracks the LimbAnimator-pos delta we've already poured into each
     * actor so we don't re-apply the offset every tick (which would
     * accumulate without bound). Weak keys so dead actor entities drop
     * out automatically without a manual cleanup.
     *
     * <p>The flow is "set once, top up on change": first tick of playback
     * the entity isn't in the map → we add the full offset. Subsequent
     * ticks compute (current offset − last offset); usually zero so no
     * mutation. If the user edits the offset trackpad mid-playback, the
     * non-zero delta brings the live animator back in step without
     * snapping or accumulating.
     */
    private static final WeakHashMap<IEntity, Float> APPLIED_LIMB_OFFSETS = new WeakHashMap<>();

    /**
     * Re-syncs {@code entity}'s LimbAnimator phase to the current value of
     * {@link Replay#limbPhaseOffset}. Idempotent within a single playback
     * (no-op when the offset hasn't changed since the last call for this
     * entity). Safe when ModernUI / the actor / the animator is missing —
     * any of those skip silently.
     */
    public static void applyLimbPhaseOffset(Replay replay, IEntity entity)
    {
        if (replay == null || entity == null)
        {
            return;
        }

        float target = replay.limbPhaseOffset.get();
        Float current = APPLIED_LIMB_OFFSETS.get(entity);
        float currentValue = current == null ? 0F : current;
        float delta = target - currentValue;

        if (Math.abs(delta) < 1e-6F)
        {
            return;
        }

        LimbAnimator anim = entity.getLimbAnimator();

        if (anim instanceof LimbAnimatorAccessor accessor)
        {
            /* Adding the delta — not setting absolute — preserves
             * everything else MC's LimbAnimator did this tick (the natural
             * speed-from-movement integration, the prevSpeed handoff for
             * interpolation). We're just sliding the cycle along by
             * exactly the change in target. */
            accessor.setPos(accessor.getPos() + delta);
            APPLIED_LIMB_OFFSETS.put(entity, target);
        }
    }

    /**
     * Spawn vanilla sprint dust under {@code replay}'s position when the
     * per-replay {@code particleSprint} flag is on, the actor is sprinting +
     * grounded, and the planar velocity is non-zero. Two overloads so we
     * can either read the source entity's live width or fall back to the
     * form's hitbox width when no actor is in the world. Mirrors vanilla's
     * sprint particle behavior — block dust drawn from the block beneath
     * the actor, jittered across the actor's footprint.
     */
    private void spawnSprintParticles(Replay replay, int ticks, Entity entity)
    {
        if (entity == null)
        {
            return;
        }

        this.spawnSprintParticles(replay, ticks, entity.getWorld(), entity.getWidth());
    }

    private void spawnSprintParticles(Replay replay, int ticks, World world, double width)
    {
        if (replay == null || world == null || !replay.particleSprint.get())
        {
            return;
        }

        if (!replay.enabled.get())
        {
            return;
        }

        if (replay.keyframes.sprinting.interpolate(ticks) <= 0D)
        {
            return;
        }

        if (replay.keyframes.grounded.interpolate(ticks) <= 0D)
        {
            return;
        }

        double vX = replay.keyframes.vX.interpolate(ticks);
        double vZ = replay.keyframes.vZ.interpolate(ticks);

        /* Tiny velocity → not really sprinting; the vanilla effect skips
         * those too. */
        if ((vX * vX + vZ * vZ) < 0.001D)
        {
            return;
        }

        double xPos = replay.keyframes.x.interpolate(ticks);
        double yPos = replay.keyframes.y.interpolate(ticks);
        double zPos = replay.keyframes.z.interpolate(ticks);

        /* Spawn the dust under where the model is actually drawn, not the
         * bare entity x/y/z. The form's transform (the "transform thing"
         * used to shift a model off its true position) is applied inside the
         * model render, so it isn't reflected in the entity position — sprint
         * dust would otherwise appear at the untransformed feet. Convert the
         * transform's local translate into a world offset the same way the
         * renderer orients the model: getMatrixForRenderWithRotation applies
         * rotateY(-bodyYaw), so the same yaw maps (tx,_,tz) onto the ground
         * plane beneath the visible model. Covers the translate (the common
         * case); transform rotation/scale and bone-anchored forms aren't
         * accounted for here. */
        Form form = replay.form.get();

        if (form != null)
        {
            mchorse.bbs_mod.utils.pose.Transform transform = form.transform.get();

            if (transform != null)
            {
                float bodyYaw = MathUtils.toRad(replay.keyframes.bodyYaw.interpolate(ticks).floatValue());
                float cos = (float) Math.cos(bodyYaw);
                float sin = (float) Math.sin(bodyYaw);

                xPos += transform.translate.x * cos - transform.translate.z * sin;
                yPos += transform.translate.y;
                zPos += transform.translate.x * sin + transform.translate.z * cos;
            }
        }

        BlockPos pos = BlockPos.ofFloored(xPos, yPos - 0.2D, zPos);

        if (world.isAir(pos))
        {
            return;
        }

        double x = xPos + (world.random.nextDouble() - 0.5D) * width;
        double y = yPos + 0.1D;
        double z = zPos + (world.random.nextDouble() - 0.5D) * width;

        world.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, world.getBlockState(pos)), x, y, z, 0D, 0.1D, 0D);
    }

    public void startRenderFrame(float transition)
    {
        int currentTick = this.getTick();

        /* When paused and the tick + delta are unchanged from the last frame,
         * the entire applyProperties + applyTargetOverrides pass produces
         * identical results — skip it to avoid redundant pose interpolation,
         * IK target resolution, and per-channel allocations. */
        if (this.paused && currentTick == this.lastAppliedTick && transition == this.lastAppliedDelta)
        {
            return;
        }

        this.lastAppliedTick = currentTick;
        this.lastAppliedDelta = transition;

        for (Map.Entry<Integer, IEntity> entry : this.entities.entrySet())
        {
            int i = entry.getKey();
            IEntity entity = entry.getValue();
            Replay replay = this.film.replays.getList().get(i);

            if (!this.canUpdate(i, replay, entity, UpdateMode.PROPERTIES))
            {
                continue;
            }

            float delta = this.getTransition(entity, transition);
            int tick = replay.getTick(this.getTick());

            /* Apply property */
            Form form1 = entity.getForm();
            replay.properties.applyProperties(form1, tick + delta);
            this.applyTargetOverrides(replay, form1, tick + delta, delta);

            Map<String, Integer> actors = this.getActors();

            if (actors != null)
            {
                Integer entityId = actors.get(replay.getId());

                if (entityId != null)
                {
                    Entity anEntity = MinecraftClient.getInstance().world.getEntityById(entityId);

                    if (anEntity instanceof ActorEntity actor)
                    {
                        Form form = actor.getForm();
                        replay.properties.applyProperties(form, tick + delta);
                        this.applyTargetOverrides(replay, form, tick + delta, delta);
                    }
                    else if (anEntity instanceof PlayerEntity player)
                    {
                        Morph morph = Morph.getMorph(player);

                        if (morph != null)
                        {
                            Form form = morph.getForm();
                            replay.properties.applyProperties(form, tick + delta);
                            this.applyTargetOverrides(replay, form, tick + delta, delta);
                        }

                        float yawHead = replay.keyframes.headYaw.interpolate(tick + delta).floatValue();
                        float yawBody = replay.keyframes.bodyYaw.interpolate(tick + delta).floatValue();
                        float pitch = replay.keyframes.pitch.interpolate(tick + delta).floatValue();

                        player.setYaw(yawHead);
                        player.setHeadYaw(yawHead);
                        player.setPitch(pitch);
                        player.setBodyYaw(yawBody);
                        player.prevYaw = yawHead;
                        player.prevHeadYaw = yawHead;
                        player.prevPitch = pitch;
                        player.prevBodyYaw = yawBody;
                    }
                }
            }
        }
    }

    public void update(Replay replay, Form root, float tick, float transition)
    {
        this.applyTargetOverrides(replay, root, tick, transition);
    }

    private void applyTargetOverrides(Replay replay, Form root, float tick, float transition)
    {
        if (replay == null || root == null)
        {
            return;
        }

        this.clearTargetOverrides(root);

        if (replay.properties == null || replay.properties.properties == null || replay.properties.properties.isEmpty())
        {
            return;
        }

        for (KeyframeChannel<?> channel : replay.properties.properties.values())
        {
            if (channel == null)
            {
                continue;
            }

            String id = channel.getId();

            if (id == null || id.isEmpty())
            {
                continue;
            }

            if (PerLimbService.isIKControlChannel(id))
            {
                this.applyIKControls(root, PerLimbService.parseIKControlFormPath(id), channel, tick);
                continue;
            }

            PerLimbService.IKTargetPath ikPath = PerLimbService.parseIKTargetPath(id);

            if (ikPath != null)
            {
                this.applyOverride(root, ikPath.formPath(), ikPath.controller(), channel, tick, transition, TargetKind.IK);
                continue;
            }

            PerLimbService.PoleTargetPath polePath = PerLimbService.parsePoleTargetPath(id);

            if (polePath != null)
            {
                this.applyOverride(root, polePath.formPath(), polePath.controller(), channel, tick, transition, TargetKind.POLE);
                continue;
            }

            PerLimbService.PhysicsTargetPath physicsPath = PerLimbService.parsePhysicsTargetPath(id);

            if (physicsPath != null)
            {
                this.applyOverride(root, physicsPath.formPath(), physicsPath.rootBone(), channel, tick, transition, TargetKind.PHYSICS);
            }
        }
    }

    private void applyIKControls(Form root, String formPath, KeyframeChannel<?> channel, float tick)
    {
        Form form = formPath == null || formPath.isEmpty() ? root : FormUtils.getForm(root, formPath);

        if (!(form instanceof ModelForm modelForm))
        {
            return;
        }

        KeyframeSegment<?> segment = channel.find(tick);

        if (segment == null)
        {
            return;
        }

        Object value = segment.createInterpolated();

        if (!(value instanceof IKControls controls))
        {
            return;
        }

        for (Map.Entry<String, IKControl> entry : controls.controls.entrySet())
        {
            modelForm.ikControlOverrides.computeIfAbsent(entry.getKey(), (k) -> new IKControl()).copy(entry.getValue());
        }
    }

    private enum TargetKind
    {
        IK, POLE, PHYSICS
    }

    private void applyOverride(Form root, String formPath, String targetId, KeyframeChannel<?> channel, float tick, float transition, TargetKind kind)
    {
        Form form = formPath.isEmpty() ? root : FormUtils.getForm(root, formPath);

        if (form instanceof ModelForm modelForm)
        {
            Vector3f position = resolveTargetPosition(channel, tick, transition);

            if (position != null)
            {
                Map<String, Vector3f> overrides = switch (kind)
                {
                    case IK -> modelForm.ikTargetOverrides;
                    case POLE -> modelForm.poleTargetOverrides;
                    case PHYSICS -> modelForm.physicsTargetOverrides;
                };

                overrides.computeIfAbsent(targetId, (k) -> new Vector3f()).set(position);
            }
        }
    }

    private Vector3f resolveTargetPosition(KeyframeChannel<?> channel, float tick, float transition)
    {
        KeyframeSegment<?> segment = channel.find(tick);

        if (segment == null)
        {
            return null;
        }

        Object v = segment.createInterpolated();

        if (!(v instanceof Anchor anchor))
        {
            return null;
        }

        IEntity targetEntity = this.entities.get(anchor.replay);

        if (targetEntity == null)
        {
            return null;
        }

        Pair<Matrix4f, Float> matrix = getTotalMatrix(this.entities, anchor, IDENTITY, 0D, 0D, 0D, transition, 0, true);
        Matrix4f resolved = matrix.a != null ? matrix.a : IDENTITY;

        return resolved.getTranslation(TEMP_VECTOR);
    }

    private void clearTargetOverrides(Form form)
    {
        if (form instanceof ModelForm modelForm)
        {
            modelForm.ikTargetOverrides.clear();
            modelForm.poleTargetOverrides.clear();
            modelForm.ikControlOverrides.clear();
            modelForm.physicsTargetOverrides.clear();
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            Form child = part.getForm();

            if (child != null)
            {
                this.clearTargetOverrides(child);
            }
        }
    }

    protected float getTransition(IEntity entity, float transition)
    {
        return this.paused ? 0F : transition;
    }

    protected boolean canUpdate(int i, Replay replay, IEntity entity, UpdateMode updateMode)
    {
        if (this.paused && (updateMode == UpdateMode.UPDATE))
        {
            return false;
        }

        return i != this.exception;
    }

    public void render(WorldRenderContext context)
    {
        RenderSystem.enableDepthTest();

        Camera camera = context.camera();
        Vec3d camPos = camera.getPos();
        org.joml.Vector3f camDir = new org.joml.Vector3f(
            (float) Math.sin(-camera.getYaw() * Math.PI / 180F),
            0F,
            (float) Math.cos(-camera.getYaw() * Math.PI / 180F)
        );

        for (Map.Entry<Integer, IEntity> entry : this.entities.entrySet())
        {
            int i = entry.getKey();
            IEntity entity = entry.getValue();
            Replay replay = this.film.replays.getList().get(i);

            if (!this.canUpdate(i, replay, entity, UpdateMode.RENDER))
            {
                continue;
            }

            /* Frustum culling: skip replays that are behind the camera or very
             * far away. This eliminates the full pose + IK + physics + render
             * pipeline for off-screen replays — the single biggest win when
             * many replays are outside the view. */
            float dx = (float) (Lerps.lerp(entity.getPrevX(), entity.getX(), context.tickDelta()) - camPos.x);
            float dz = (float) (Lerps.lerp(entity.getPrevZ(), entity.getZ(), context.tickDelta()) - camPos.z);
            float dot = dx * camDir.x + dz * camDir.z;
            float distSq = dx * dx + dz * dz;

            if (dot < -64F || distSq > 1024F * 1024F)
            {
                continue;
            }

            this.renderEntity(context, replay, entity);
        }
    }

    protected void renderEntity(WorldRenderContext context, Replay replay, IEntity entity)
    {
        if (!replay.actor.get())
        {
            /* Cascade keyframes from this replay's category group (the
             * "folder" the replay sits under in the replay list). When the
             * user keyframes visibility / color / transform on the group,
             * every member inherits those changes — group-as-anchor. */
            List<mchorse.bbs_mod.film.replays.ReplayCategoryGroup> groups = this.film.categoryGroups.peekCascade(replay.category.get());

            float groupTick = replay.getTick(this.getTick()) + getTransition(entity, context.tickDelta());

            /* Visibility — skip render entirely if the group is hidden at
             * the current tick. */
            for (mchorse.bbs_mod.film.replays.ReplayCategoryGroup group : groups)
            {
                if (!group.visible.isEmpty())
                {
                    Boolean visible = group.visible.interpolate(groupTick);

                    if (visible != null && !visible.booleanValue())
                    {
                        return;
                    }
                }
            }

            FilmControllerContext filmContext = getFilmControllerContext(context, replay, entity);

            filmContext.transition = getTransition(entity, context.tickDelta());

            /* Color tint — channel-wise ARGB multiply on top of whatever the
             * replay's own color cascade resolved to. */
            for (mchorse.bbs_mod.film.replays.ReplayCategoryGroup group : groups)
            {
                if (!group.color.isEmpty())
                {
                    mchorse.bbs_mod.utils.colors.Color groupColor = group.color.interpolate(groupTick);

                    if (groupColor != null)
                    {
                        filmContext.color = mulColors(filmContext.color, groupColor.getARGBColor());
                    }
                }
            }

            /* Transform — translate / rotate / scale wrap around the whole
             * render so shadows + nametags follow the group too. */
            int groupTransformsPushed = 0;

            for (mchorse.bbs_mod.film.replays.ReplayCategoryGroup group : groups)
            {
                if (!group.transform.isEmpty())
                {
                    mchorse.bbs_mod.utils.pose.Transform t = group.transform.interpolate(groupTick);

                    if (t != null)
                    {
                        filmContext.stack.push();
                        filmContext.stack.translate(t.translate.x, t.translate.y, t.translate.z);
                        /* Z/Y/X intrinsic rotation order matches the rest of the
                         * codebase ({@link mchorse.bbs_mod.utils.pose.Transform#setupMatrix}). */
                        filmContext.stack.peek().getPositionMatrix().rotateZ(t.rotate.z).rotateY(t.rotate.y).rotateX(t.rotate.x);
                        filmContext.stack.scale(t.scale.x, t.scale.y, t.scale.z);

                        groupTransformsPushed += 1;
                    }
                }
            }

            try
            {
                renderEntity(filmContext);
            }
            finally
            {
                for (int i = 0; i < groupTransformsPushed; i++)
                {
                    filmContext.stack.pop();
                }
            }
        }
    }

    protected FilmControllerContext getFilmControllerContext(WorldRenderContext context, Replay replay, IEntity entity)
    {
        return FilmControllerContext.instance
            .setup(this.entities, entity, replay, context)
            .shadow(replay.shadow.get(), replay.shadowSize.get())
            .nameTag(replay.nameTag.get())
            .relative(replay.relative.get());
    }

    /** Channel-wise (A,R,G,B) multiplication of two packed ARGB colours. */
    private static int mulColors(int c1, int c2)
    {
        int a1 = (c1 >> 24) & 0xFF;
        int r1 = (c1 >> 16) & 0xFF;
        int g1 = (c1 >> 8) & 0xFF;
        int b1 = (c1) & 0xFF;

        int a2 = (c2 >> 24) & 0xFF;
        int r2 = (c2 >> 16) & 0xFF;
        int g2 = (c2 >> 8) & 0xFF;
        int b2 = (c2) & 0xFF;

        int a = (a1 * a2) / 255;
        int r = (r1 * r2) / 255;
        int g = (g1 * g2) / 255;
        int b = (b1 * b2) / 255;

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public void shutdown()
    {}

    public static enum UpdateMode
    {
        UPDATE, RENDER, PROPERTIES;
    }
}
