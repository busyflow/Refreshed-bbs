package mchorse.bbs_mod.ui.film.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector2i;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;

import io.netty.util.collection.IntObjectHashMap;
import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.actions.types.item.ItemDropActionClip;
import mchorse.bbs_mod.actions.types.item.ItemPickupActionClip;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.client.FirstPersonReplayHands;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmControllerContext;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.replays.PerLimbService;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.mixin.LivingEntityAccessor;
import mchorse.bbs_mod.mixin.client.ClientPlayerInteractionManagerAccessor;
import mchorse.bbs_mod.mixin.client.MinecraftClientAccessor;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.ui.ValueOnionSkin;
import mchorse.bbs_mod.settings.values.ui.ValueMotionPath;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.UIRecordOverlayPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplayList;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.film.utils.UIFilmUndoHandler;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIKeyframePropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UITransformKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.undo.IUndo;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Transform;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;

public class UIFilmController extends UIElement implements GizmoViewport
{
    public static final int CAMERA_MODE_CAMERA = 0;
    public static final int CAMERA_MODE_FREE = 1;
    public static final int CAMERA_MODE_ORBIT = 2;
    public static final int CAMERA_MODE_FIRST_PERSON = 3;
    public static final int CAMERA_MODE_THIRD_PERSON_BACK = 4;
    public static final int CAMERA_MODE_THIRD_PERSON_FRONT = 5;
    public static final int CAMERA_MODE_HANDS_ON_FIRST_PERSON = 6;
    private static final int POV_MODE_COUNT = 7;
    private static final int HOTBAR_SLOTS = 9;
    private static final int HOTBAR_SLOT_SIZE = 22;
    private static final int HOTBAR_SLOT_GAP = 2;
    private static final int HOTBAR_OFFHAND_GAP = 8;
    private static final int HANDS_ON_SWING_RESTART_TICKS = 3;
    private static final int REPLAY_STENCIL_OFFSET = Gizmo.STENCIL_MAX + 1;

    public final UIFilmPanel panel;

    public FilmEditorController editorController;
    private Map<String, Integer> actors;

    /* Character control */
    private IEntity controlled;
    private final Vector2i lastMouse = new Vector2i();
    private int mouseMode;
    private final Vector2f mouseStick = new Vector2f();
    private boolean handsOnAttackHeld;
    private boolean handsOnUseHeld;

    /* Recording state */
    private IEntity previousEntity;
    private Form playerForm;
    private int recordingTick;
    private boolean recording;
    private int recordingCountdown;
    private List<String> recordingGroups;
    private BaseType recordingOld;
    private boolean handsOnActionRecording;
    private Replay handsOnActionUndoReplay;
    private int handsOnActionUndoReplayId = -1;
    private int handsOnActionUndoTick;
    private BaseType handsOnActionUndoOld;
    private int handsOnActionUndoMarker = -1;
    private boolean instantKeyframes;
    private Replay livePlaybackRecordingReplay;
    private Map<Replay, BaseType> livePlaybackRecordingOld = new LinkedHashMap<>();
    private int livePlaybackRecordingUndoMarker = -1;
    private int livePlaybackRecordingLastTick = Integer.MIN_VALUE;
    private int livePlaybackRecordingOverwriteTick = Integer.MIN_VALUE;
    private int livePlaybackRecordingStartTick = Integer.MIN_VALUE;
    private IUndo<ValueGroup> livePlaybackRecordingReturnUndo;
    private int livePlaybackRecordingReturnTick = Integer.MIN_VALUE;
    private Set<KeyframeChannel<?>> livePlaybackRecordingInitialized = new HashSet<>();

    /* Replay and group picking */
    private int hoveredReplayIndex = -1;
    private StencilFormFramebuffer stencil = new StencilFormFramebuffer();
    private StencilMap stencilMap = new StencilMap();
    private final GizmoInteraction gizmo = new GizmoInteraction(this);

    /* Stencil picking throttle — avoids re-rendering all entities + glReadPixels
     * every frame when nothing relevant changed (mouse stationary, not playing). */
    private int stencilPickMouseX = Integer.MIN_VALUE;
    private int stencilPickMouseY = Integer.MIN_VALUE;
    private int stencilPickCursor = Integer.MIN_VALUE;
    private boolean stencilPickAlt = false;
    private boolean stencilPickPlaying = false;
    private boolean stencilDirty = true;
    private float stencilPickViewM30 = Float.NaN;
    private float stencilPickViewM31 = Float.NaN;
    private float stencilPickViewM32 = Float.NaN;

    /* Cached inverse view rotation matrix — avoids allocating + inverting every frame. */
    private final Matrix3f cachedInverseView = new Matrix3f();
    private boolean cachedInverseViewValid = false;

    public final OrbitFilmCameraController orbit = new OrbitFilmCameraController(this);
    private int pov;
    private boolean paused;

    private WorldRenderContext worldRenderContext;

    public UIFilmController(UIFilmPanel panel)
    {
        this.panel = panel;
        this.setPov(BBSSettings.editorCameraMode.get());

        IKey category = UIKeys.FILM_CONTROLLER_KEYS_CATEGORY;

        Supplier<Boolean> hasActor = () -> this.getCurrentEntity() != null;
        Supplier<Boolean> hasTwoOrMoreReplays = () -> this.panel.getData() != null && this.panel.getData().replays.getList().size() >= 2;

        this.keys().register(Keys.FILM_CONTROLLER_START_RECORDING, this::pickRecording).active(hasActor).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_INSERT_FRAME, () ->
        {
            this.insertFrame();
            UIUtils.playClick();
        }).active(hasActor).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_CONTROL, this::toggleControl).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_ORBIT_MODE, this::toggleOrbitMode).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TELEPORT_ORBIT, this::teleportOrbitPivotToReplay).strict().active(() -> this.getPovMode() == CAMERA_MODE_ORBIT).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_ATTACH_ORBIT, () ->
        {
            this.toggleOrbitAttachment();
            UIUtils.playClick();
        }).strict().active(() -> this.getPovMode() == CAMERA_MODE_ORBIT).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_REPLAY_MENU, this::toggleReplayMenu).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_MOVE_REPLAY_TO_CURSOR, () ->
        {
            Area area = this.panel.preview.getViewport();
            UIContext context = this.getContext();
            World world = MinecraftClient.getInstance().world;
            Camera camera = this.panel.getCamera();

            HitResult result = RayTracing.rayTrace(
                world,
                RayTracing.fromVector3d(camera.position),
                RayTracing.fromVector3f(camera.getMouseDirection(context.mouseX, context.mouseY, area.x, area.y, area.w, area.h)),
                512F
            );

            if (result.getType() == HitResult.Type.BLOCK)
            {
                this.panel.replayEditor.moveReplay(result.getPos().x, result.getPos().y, result.getPos().z);
            }
        }).active(hasActor).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_RESTART_ACTIONS, () ->
        {
            this.panel.notifyServer(ActionState.RESTART);
            this.createEntities();
        }).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_ONION_SKIN, () ->
        {
            this.getOnionSkin().enabled.toggle();

            UIUtils.playClick();
        }).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_OPEN_REPLAYS, () ->
        {
            this.panel.showPanel(this.panel.replayEditor);
        }).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_PREV_REPLAY, () -> this.switchReplay(-1)).active(hasTwoOrMoreReplays).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_NEXT_REPLAY, () -> this.switchReplay(1)).active(hasTwoOrMoreReplays).category(category);

        this.noCulling();
    }

    private void switchReplay(int direction)
    {
        List<Replay> list = this.panel.getData().replays.getList();

        int index = list.indexOf(this.getReplay());
        int newIndex = MathUtils.cycler(index + direction, list);
        Replay replay = list.get(newIndex);

        this.panel.replayEditor.setReplay(replay);
        UIUtils.playClick();
    }

    public boolean isInstantKeyframes()
    {
        return this.instantKeyframes;
    }

    public void toggleInstantKeyframes()
    {
        this.instantKeyframes = !this.instantKeyframes;
    }

    public boolean isPaused()
    {
        return this.paused;
    }

    public void setPaused(boolean paused)
    {
        this.paused = paused;
    }

    private void toggleMousePointer(boolean disable)
    {
        net.minecraft.client.util.Window window = MinecraftClient.getInstance().getWindow();

        if (disable)
        {
            GLFW.glfwSetInputMode(window.getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
        }
        else
        {
            GLFW.glfwSetInputMode(window.getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        }
    }

    public ValueOnionSkin getOnionSkin()
    {
        return BBSSettings.editorOnionSkin;
    }

    public ValueMotionPath getMotionPath()
    {
        return BBSSettings.editorMotionPath;
    }

    private int getTick()
    {
        return this.panel.getCursor();
    }

    private Replay getReplay()
    {
        return this.panel.replayEditor.getReplay();
    }

    private int getCurrentReplayIndex()
    {
        if (this.panel.getData() == null)
        {
            return -1;
        }

        Replay replay = this.getReplay();

        return replay == null ? -1 : this.panel.getData().replays.getList().indexOf(replay);
    }

    public StencilFormFramebuffer getStencil()
    {
        return this.stencil;
    }

    public IEntity getCurrentEntity()
    {
        int idx = this.getCurrentReplayIndex();

        return idx < 0 ? null : this.getEntities().get(idx);
    }

    public int getPovMode()
    {
        return Math.floorMod(this.pov, POV_MODE_COUNT);
    }

    public void setPov(int pov)
    {
        int mode = Math.floorMod(pov, POV_MODE_COUNT);
        int previousMode = this.getPovMode();
        boolean wasOrbitEnabled = this.orbit.enabled;

        this.pov = mode;
        this.orbit.enabled = mode > CAMERA_MODE_FREE;

        if (mode != previousMode || !this.orbit.enabled || !wasOrbitEnabled)
        {
            this.orbit.clearMotion();
        }

        BBSSettings.editorCameraMode.set(mode);
    }

    private int getMouseMode()
    {
        return this.mouseMode % 6;
    }

    private void setMouseMode(int mode)
    {
        if (!ClientNetwork.isIsBBSModOnServer() && mode == 0)
        {
            mode = 1;

            this.getContext().notifyError(UIKeys.FILM_CONTROLLER_SERVER_WARNING);
        }

        this.mouseMode = mode;

        if (this.controlled != null)
        {
            /* Restore value of the mouse stick */
            int index = this.getMouseMode() - 1;

            if (index >= 0)
            {
                float[] variables = this.controlled.getExtraVariables();

                this.mouseStick.set(variables[index * 2 + 1], variables[index * 2]);
            }
        }
    }

    private boolean isMouseLookMode()
    {
        return this.getMouseMode() == 0;
    }

    private boolean isHandsOnFirstPersonMode()
    {
        return this.getPovMode() == CAMERA_MODE_HANDS_ON_FIRST_PERSON;
    }

    public boolean isCurrentReplayFirstPerson()
    {
        int mode = this.getPovMode();

        return mode == CAMERA_MODE_FIRST_PERSON || mode == CAMERA_MODE_HANDS_ON_FIRST_PERSON;
    }

    public void createEntities()
    {
        this.finishLivePlaybackRecordingSession();
        this.stopRecording();

        if (this.controlled != null)
        {
            this.toggleControl();
        }

        this.stencilDirty = true;
        this.cachedInverseViewValid = false;

        this.editorController = new FilmEditorController(this.panel.getData(), this);
        this.editorController.createEntities();

        IntObjectMap<IEntity> entities = this.panel.getRunner().getContext().entities;

        entities.clear();
        entities.putAll(this.editorController.getEntities());
    }

    private static final IntObjectMap<IEntity> EMPTY_ENTITIES = new IntObjectHashMap<>();

    public IntObjectMap<IEntity> getEntities()
    {
        return this.editorController == null ? EMPTY_ENTITIES : this.editorController.getEntities();
    }

    public Map<String, Integer> getActors()
    {
        return this.actors;
    }

    public void updateActors(Map<String, Integer> actors)
    {
        this.actors = actors;
    }

    /* Character control state */

    public IEntity getControlled()
    {
        return this.controlled;
    }

    public boolean isControlling()
    {
        return this.controlled != null;
    }

    public void toggleControl()
    {
        this.getContext().unfocus();

        if (this.panel.replayEditor.isVisible())
        {
            this.panel.replayEditor.pickPlayerCategory();
        }

        boolean replacePlayer = ClientNetwork.isIsBBSModOnServer();
        IntObjectMap<IEntity> entities = this.getEntities();

        if (this.controlled != null)
        {
            if (replacePlayer && this.previousEntity != null)
            {
                this.controlled.setForm(this.playerForm);

                entities.put(CollectionUtils.getKey(entities, this.controlled), this.previousEntity);
                this.previousEntity = null;
            }

            this.controlled = null;
        }
        else if (this.panel.replayEditor.replaysList.replays.isSelected())
        {
            this.controlled = this.getCurrentEntity();

            if (replacePlayer && this.controlled != null)
            {
                MCEntity player = Morph.getMorph(MinecraftClient.getInstance().player).entity;

                this.playerForm = player.getForm();
                this.previousEntity = this.controlled;

                player.copy(this.controlled);
                PlayerUtils.teleport(this.controlled.getX(), this.controlled.getY(), this.controlled.getZ(), this.controlled.getHeadYaw(), this.controlled.getBodyYaw(), this.controlled.getPitch());
                entities.put(CollectionUtils.getKey(entities, this.controlled), player);

                this.controlled = player;
            }
        }

        this.setMouseMode(this.mouseMode);
        this.toggleMousePointer(this.controlled != null);

        if (this.controlled == null && this.recording)
        {
            this.stopRecording();
        }
    }

    private boolean canControl()
    {
        UIContext context = this.getContext();

        return this.controlled != null && context != null && !UIOverlay.has(context);
    }

    /* Recording */

    public boolean isPlaying()
    {
        boolean playing = !UIOverlay.has(this.getContext()) && this.panel.isRunning();

        if (this.isPaused())
        {
            playing = true;
        }

        return playing;
    }

    public boolean isRecording()
    {
        return this.recording;
    }

    public int getRecordingCountdown()
    {
        return this.recordingCountdown;
    }

    public List<String> getRecordingGroups()
    {
        return this.recordingGroups;
    }

    private boolean hasTransformRecordingGroup()
    {
        return this.recordingGroups != null && this.recordingGroups.contains(ReplayKeyframes.GROUP_TRANSFORM);
    }

    public boolean isTransformRecording()
    {
        return this.recording
            && this.recordingCountdown <= 0
            && this.hasTransformRecordingGroup();
    }

    public boolean isLivePlaybackRecording()
    {
        return this.livePlaybackRecordingReplay != null;
    }

    public void beginLivePlaybackRecordingSession()
    {
        Replay replay = this.getReplay();

        if (replay == null)
        {
            return;
        }

        if (this.livePlaybackRecordingReplay == replay)
        {
            this.captureLivePlaybackRecordingTargets();

            return;
        }

        this.finishLivePlaybackRecordingSession();

        UIFilmUndoHandler undoHandler = this.panel.getUndoHandler();

        if (undoHandler != null)
        {
            undoHandler.submitUndo();
            undoHandler.getUndoManager().markLastUndoNoMerging();
            this.livePlaybackRecordingUndoMarker = undoHandler.getUndoManager().getCurrentUndoIndex();
        }

        this.livePlaybackRecordingReplay = replay;
        this.livePlaybackRecordingLastTick = Integer.MIN_VALUE;
        this.livePlaybackRecordingStartTick = this.panel.getCursor();
        this.livePlaybackRecordingOverwriteTick = this.livePlaybackRecordingStartTick;
        this.livePlaybackRecordingInitialized.clear();
        this.captureLivePlaybackRecordingTargets();
    }

    public void finishLivePlaybackRecordingSession()
    {
        Replay replay = this.livePlaybackRecordingReplay;
        Map<Replay, BaseType> oldData = new LinkedHashMap<>(this.livePlaybackRecordingOld);
        int undoMarker = this.livePlaybackRecordingUndoMarker;
        int startTick = this.livePlaybackRecordingStartTick;

        if (replay == null || oldData.isEmpty())
        {
            this.clearLivePlaybackRecordingState();
            this.releaseLivePlaybackRecordingInteractions();

            return;
        }

        UIFilmUndoHandler undoHandler = this.panel.getUndoHandler();

        if (undoHandler != null)
        {
            undoHandler.submitUndo();
            undoHandler.getUndoManager().removeAfter(undoMarker);
            undoHandler.getUndoManager().markLastUndoNoMerging();
        }

        Map<Replay, BaseType> newData = new LinkedHashMap<>();

        for (Replay target : oldData.keySet())
        {
            if (target == null)
            {
                continue;
            }

            newData.put(target, target.toData());
        }

        this.clearLivePlaybackRecordingState();

        for (Map.Entry<Replay, BaseType> entry : oldData.entrySet())
        {
            Replay target = entry.getKey();
            BaseType newTargetData = newData.get(target);

            if (target == null || newTargetData == null)
            {
                continue;
            }

            target.fromData(entry.getValue());
            target.preNotify(IValueListener.FLAG_UNMERGEABLE);
            target.fromData(newTargetData);
            target.postNotify(IValueListener.FLAG_UNMERGEABLE);
        }

        if (undoHandler != null)
        {
            undoHandler.submitUndo();
            this.rememberLivePlaybackRecordingUndo(undoHandler, undoMarker, startTick);
        }

        if (this.panel.replayEditor.getReplay() == replay)
        {
            this.panel.replayEditor.setReplay(replay, false, false);
        }

        this.releaseLivePlaybackRecordingInteractions();
    }

    public void clearLivePlaybackRecordingUndoReturn()
    {
        this.livePlaybackRecordingReturnUndo = null;
        this.livePlaybackRecordingReturnTick = Integer.MIN_VALUE;
    }

    public void returnCursorAfterLivePlaybackRecordingUndo(IUndo<ValueGroup> undo)
    {
        if (undo == null || undo != this.livePlaybackRecordingReturnUndo || this.livePlaybackRecordingReturnTick == Integer.MIN_VALUE)
        {
            return;
        }

        if (BBSSettings.recordingReturnPlayheadAfterLiveUndo == null || !BBSSettings.recordingReturnPlayheadAfterLiveUndo.get())
        {
            return;
        }

        this.panel.setCursor(this.livePlaybackRecordingReturnTick);
    }

    private void rememberLivePlaybackRecordingUndo(UIFilmUndoHandler undoHandler, int undoMarker, int startTick)
    {
        if (undoHandler.getUndoManager().getCurrentUndoIndex() <= undoMarker || startTick == Integer.MIN_VALUE)
        {
            return;
        }

        this.livePlaybackRecordingReturnUndo = undoHandler.getUndoManager().getCurrentUndo();
        this.livePlaybackRecordingReturnTick = Math.max(0, startTick);
    }

    private void clearLivePlaybackRecordingState()
    {
        this.livePlaybackRecordingReplay = null;
        this.livePlaybackRecordingOld.clear();
        this.livePlaybackRecordingUndoMarker = -1;
        this.livePlaybackRecordingLastTick = Integer.MIN_VALUE;
        this.livePlaybackRecordingOverwriteTick = Integer.MIN_VALUE;
        this.livePlaybackRecordingStartTick = Integer.MIN_VALUE;
        this.livePlaybackRecordingInitialized.clear();
    }

    private void releaseLivePlaybackRecordingInteractions()
    {
        if (BBSSettings.recordingFreePlayheadAfterLiveRecording == null || !BBSSettings.recordingFreePlayheadAfterLiveRecording.get())
        {
            return;
        }

        this.stopGizmoInteraction();
        this.orbit.stop();
        this.panel.releaseLiveRecordingPlayhead();
    }

    private void captureLivePlaybackRecordingTargets()
    {
        List<Replay> targets = new ArrayList<>(this.panel.replayEditor.getLivePlaybackRecordingTargets());

        if (targets.isEmpty())
        {
            Replay replay = this.getReplay();

            if (replay != null)
            {
                targets.add(replay);
            }
        }

        for (Replay target : targets)
        {
            if (target != null && !this.livePlaybackRecordingOld.containsKey(target))
            {
                this.livePlaybackRecordingOld.put(target, target.toData());
            }
        }
    }

    private void captureLivePlaybackHoldFrame()
    {
        if (this.livePlaybackRecordingReplay == null || this.livePlaybackRecordingOld.isEmpty() || !this.panel.getRunner().isRunning())
        {
            return;
        }

        UIKeyframeEditor keyframeEditor = this.panel.replayEditor.keyframeEditor;

        if (keyframeEditor == null || keyframeEditor.editor == null)
        {
            return;
        }

        int tick = this.panel.getCursor();

        if (tick == this.livePlaybackRecordingLastTick)
        {
            return;
        }

        List<UIKeyframeSheet> selectedSheets = this.getLivePlaybackRecordingSheets(keyframeEditor);

        if (selectedSheets.isEmpty())
        {
            return;
        }

        this.livePlaybackRecordingLastTick = tick;

        for (UIKeyframeSheet sheet : selectedSheets)
        {
            Keyframe<?> keyframe = this.ensureLivePlaybackKeyframe(sheet.channel, tick);

            if (keyframe != null)
            {
                sheet.mirrorInsertToSiblings(tick, keyframe.getValue());
            }
        }
    }

    public void prepareLivePlaybackRecordingTick()
    {
        UIKeyframeEditor keyframeEditor = this.panel.replayEditor.keyframeEditor;

        if (keyframeEditor == null || keyframeEditor.editor == null)
        {
            return;
        }

        this.prepareLivePlaybackRecordingTick(this.getLivePlaybackRecordingSheets(keyframeEditor), this.panel.getCursor());
    }

    private List<UIKeyframeSheet> getLivePlaybackRecordingSheets(UIKeyframeEditor keyframeEditor)
    {
        List<UIKeyframeSheet> selectedSheets = new ArrayList<>();
        Keyframe<?> activeKeyframe = keyframeEditor.editor.getKeyframe();
        IKeyframeFactory<?> activeFactory = activeKeyframe == null ? null : activeKeyframe.getFactory();

        for (UIKeyframeSheet sheet : keyframeEditor.view.getGraph().getSheets())
        {
            if (sheet.locked || sheet.selection.getSelected().isEmpty())
            {
                continue;
            }

            if (!this.isLivePlaybackRecordingFactoryCompatible(activeFactory, sheet.channel.getFactory()))
            {
                continue;
            }

            selectedSheets.add(sheet);
        }

        return selectedSheets;
    }

    private boolean isLivePlaybackRecordingFactoryCompatible(IKeyframeFactory<?> activeFactory, IKeyframeFactory<?> sheetFactory)
    {
        /* Expanded pose rows use PoseTransform while the parent bbs:model row uses Pose. */
        return activeFactory == null
            || sheetFactory == activeFactory
            || activeFactory == KeyframeFactories.POSE && sheetFactory == KeyframeFactories.POSE_TRANSFORM
            || activeFactory == KeyframeFactories.POSE_TRANSFORM && sheetFactory == KeyframeFactories.POSE;
    }

    private void prepareLivePlaybackRecordingTick(List<UIKeyframeSheet> selectedSheets, int tick)
    {
        if (this.livePlaybackRecordingReplay == null || selectedSheets.isEmpty())
        {
            return;
        }

        int from = this.livePlaybackRecordingOverwriteTick;

        for (UIKeyframeSheet sheet : selectedSheets)
        {
            boolean initialized = this.initializeLivePlaybackRecordingChannel(sheet.channel, tick);

            if (!initialized && from != tick)
            {
                this.removeLivePlaybackKeysInRange(sheet.channel, from, tick);
            }

            for (KeyframeChannel sibling : sheet.getSiblings())
            {
                if (sibling != null && sibling.getFactory() == sheet.channel.getFactory())
                {
                    boolean siblingInitialized = this.initializeLivePlaybackRecordingChannel(sibling, tick);

                    if (!siblingInitialized && from != tick)
                    {
                        this.removeLivePlaybackKeysInRange(sibling, from, tick);
                    }
                }
            }
        }

        this.livePlaybackRecordingOverwriteTick = tick;
    }

    private <T> boolean initializeLivePlaybackRecordingChannel(KeyframeChannel<T> channel, int tick)
    {
        if (channel == null || channel.isEmpty() || this.livePlaybackRecordingInitialized.contains(channel))
        {
            return false;
        }

        T value = channel.interpolate(tick);

        this.removeLivePlaybackKeysFrom(channel, tick);

        if (value != null)
        {
            channel.insert(tick, channel.getFactory().copy(value));
        }

        this.livePlaybackRecordingInitialized.add(channel);

        return true;
    }

    private void removeLivePlaybackKeysFrom(KeyframeChannel<?> channel, int tick)
    {
        if (channel == null || channel.isEmpty())
        {
            return;
        }

        List<? extends Keyframe<?>> keyframes = channel.getKeyframes();

        for (int i = keyframes.size() - 1; i >= 0; i--)
        {
            if (keyframes.get(i).getTick() >= tick)
            {
                channel.remove(i);
            }
        }
    }

    private void removeLivePlaybackKeysInRange(KeyframeChannel<?> channel, int from, int to)
    {
        if (channel == null || channel.isEmpty())
        {
            return;
        }

        float min = Math.min(from, to);
        float max = Math.max(from, to);
        boolean forward = to >= from;
        List<? extends Keyframe<?>> keyframes = channel.getKeyframes();

        for (int i = keyframes.size() - 1; i >= 0; i--)
        {
            float keyTick = keyframes.get(i).getTick();
            boolean remove = from == to
                ? Math.abs(keyTick - to) < 0.001F
                : forward
                    ? keyTick > min && keyTick <= max
                    : keyTick >= min && keyTick < max;

            if (remove)
            {
                channel.remove(i);
            }
        }
    }

    private <T> Keyframe<T> ensureLivePlaybackKeyframe(KeyframeChannel<T> channel, int tick)
    {
        if (channel == null || channel.isEmpty())
        {
            return null;
        }

        for (Keyframe<T> keyframe : channel.getKeyframes())
        {
            if (keyframe.getTick() == tick)
            {
                return keyframe;
            }
        }

        KeyframeSegment<T> segment = channel.find(tick);
        T value = segment == null ? channel.interpolate(tick) : segment.createInterpolated();

        if (value != null)
        {
            int index = channel.insert(tick, channel.getFactory().copy(value));

            return channel.get(index);
        }

        return null;
    }

    public void startRecording(List<String> groups)
    {
        if (groups != null && groups.contains("outside"))
        {
            MinecraftClient.getInstance().setScreen(null);

            Replay replay = this.panel.replayEditor.getReplay();
            int index = this.panel.getData().replays.getList().indexOf(replay);

            if (index >= 0)
            {
                BBSModClient.getFilms().startRecording(this.panel.getData(), index, this.panel.getCursor());
            }

            return;
        }

        this.recordingTick = this.getTick();
        this.recording = true;
        this.recordingCountdown = Math.max(0, TimeUtils.toTick(BBSSettings.recordingCountdown.get()));
        this.recordingGroups = groups;
        boolean transformRecording = groups != null && groups.contains(ReplayKeyframes.GROUP_TRANSFORM);

        this.recordingOld = transformRecording ? this.getReplay().properties.toData() : this.getReplay().keyframes.toData();
        this.startHandsOnActionRecording(transformRecording);

        if (transformRecording)
        {
            if (this.controlled != null)
            {
                this.toggleControl();
            }

            this.setMouseMode(0);
        }
        else if (groups != null)
        {
            if (groups.contains(ReplayKeyframes.GROUP_LEFT_STICK))
            {
                this.setMouseMode(1);
            }
            else if (groups.contains(ReplayKeyframes.GROUP_RIGHT_STICK))
            {
                this.setMouseMode(2);
            }
            else if (groups.contains(ReplayKeyframes.GROUP_TRIGGERS))
            {
                this.setMouseMode(3);
            }
            else if (groups.contains(ReplayKeyframes.GROUP_EXTRA1))
            {
                this.setMouseMode(4);
            }
            else if (groups.contains(ReplayKeyframes.GROUP_EXTRA2))
            {
                this.setMouseMode(5);
            }
            else
            {
                this.setMouseMode(0);
            }
        }

        if (!transformRecording && this.controlled == null)
        {
            this.toggleControl();
        }

        this.toggleMousePointer(!transformRecording && this.controlled != null);
    }

    public void stopRecording()
    {
        if (!this.recording)
        {
            return;
        }

        boolean transformRecording = this.hasTransformRecordingGroup();

        this.recording = false;
        this.recordingGroups = null;
        this.stopHandsOnActionRecording(this.recordingCountdown <= 0);

        if (!transformRecording && this.controlled != null)
        {
            this.toggleControl();
        }

        this.panel.setCursor(this.recordingTick);

        if (this.panel.getRunner().isRunning())
        {
            this.panel.togglePlayback();
        }

        if (this.recordingCountdown > 0)
        {
            return;
        }

        Replay replay = this.getReplay();

        if (replay != null && this.recordingOld != null)
        {
            if (transformRecording)
            {
                for (KeyframeChannel<?> channel : replay.properties.properties.values())
                {
                    if (PerLimbService.isPoseBoneChannel(channel.getId()))
                    {
                        channel.simplify();
                    }
                }

                BaseType newData = replay.properties.toData();

                replay.properties.fromData(this.recordingOld);
                replay.properties.preNotify();
                replay.properties.fromData(newData);
                replay.properties.postNotify();

                if (this.panel.replayEditor.getReplay() == replay)
                {
                    this.panel.replayEditor.setReplay(replay, false, false);
                }
            }
            else
            {
                for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
                {
                    channel.simplify();
                }

                BaseType newData = replay.keyframes.toData();

                replay.keyframes.fromData(this.recordingOld);
                replay.keyframes.preNotify();
                replay.keyframes.fromData(newData);
                replay.keyframes.postNotify();
            }

            this.recordingOld = null;
        }

        this.setMouseMode(ClientNetwork.isIsBBSModOnServer() ? 0 : 1);
    }

    private void startHandsOnActionRecording(boolean transformRecording)
    {
        this.handsOnActionRecording = false;

        if (transformRecording || !this.isHandsOnFirstPersonMode() || !ClientNetwork.isIsBBSModOnServer())
        {
            return;
        }

        Replay replay = this.getReplay();
        int index = this.panel.getData().replays.getList().indexOf(replay);

        if (index >= 0)
        {
            this.beginHandsOnActionUndoBundle(replay, index);
            ClientNetwork.sendActionRecording(this.panel.getData().getId(), index, this.recordingTick, this.recordingCountdown, true);
            this.handsOnActionRecording = true;
        }
    }

    private void stopHandsOnActionRecording(boolean apply)
    {
        if (!this.handsOnActionRecording)
        {
            return;
        }

        this.handsOnActionRecording = false;

        Replay replay = this.getReplay();
        int index = this.panel.getData().replays.getList().indexOf(replay);

        if (index >= 0)
        {
            ClientNetwork.sendActionRecording(this.panel.getData().getId(), index, this.recordingTick, apply ? 0 : -1, false);
        }

        if (!apply || index < 0)
        {
            this.clearHandsOnActionUndoBundle();
        }
    }

    private void beginHandsOnActionUndoBundle(Replay replay, int replayId)
    {
        this.clearHandsOnActionUndoBundle();

        if (replay == null)
        {
            return;
        }

        UIFilmUndoHandler undoHandler = this.panel.getUndoHandler();

        if (undoHandler != null)
        {
            undoHandler.submitUndo();
            undoHandler.getUndoManager().markLastUndoNoMerging();
            this.handsOnActionUndoMarker = undoHandler.getUndoManager().getCurrentUndoIndex();
        }

        this.handsOnActionUndoReplay = replay;
        this.handsOnActionUndoReplayId = replayId;
        this.handsOnActionUndoTick = this.recordingTick;
        this.handsOnActionUndoOld = replay.toData();
    }

    public boolean finishHandsOnActionUndoBundle(Replay replay, int replayId, int tick)
    {
        if (this.handsOnActionUndoReplay == null
            || this.handsOnActionUndoReplay != replay
            || this.handsOnActionUndoReplayId != replayId
            || this.handsOnActionUndoTick != tick
            || this.handsOnActionUndoOld == null)
        {
            return false;
        }

        UIFilmUndoHandler undoHandler = this.panel.getUndoHandler();

        if (undoHandler != null)
        {
            undoHandler.submitUndo();
            undoHandler.getUndoManager().removeAfter(this.handsOnActionUndoMarker);
            undoHandler.getUndoManager().markLastUndoNoMerging();
        }

        BaseType oldData = this.handsOnActionUndoOld;
        BaseType newData = replay.toData();

        this.clearHandsOnActionUndoBundle();

        replay.fromData(oldData);
        replay.preNotify(IValueListener.FLAG_UNMERGEABLE);
        replay.fromData(newData);
        replay.postNotify(IValueListener.FLAG_UNMERGEABLE);

        if (undoHandler != null)
        {
            undoHandler.submitUndo();
        }

        if (this.panel.replayEditor.getReplay() == replay)
        {
            this.panel.replayEditor.setReplay(replay, false, false);
        }

        return true;
    }

    private void clearHandsOnActionUndoBundle()
    {
        this.handsOnActionUndoReplay = null;
        this.handsOnActionUndoReplayId = -1;
        this.handsOnActionUndoTick = 0;
        this.handsOnActionUndoOld = null;
        this.handsOnActionUndoMarker = -1;
    }

    /* Input handling */

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.handleHandsOnMouseClicked(context))
        {
            return true;
        }

        if (this.canControl())
        {
            return true;
        }

        boolean gizmoShown = this.canShowGizmo();

        /* Right-click on a limb directly adds a keyframe, bypassing the
         * gizmo and trackball entirely so the user can pick a bone to keyframe
         * without activating any handle. */
        if (context.mouseButton == 1 && BBSSettings.altRightClickLimbKeyframe.get())
        {
            StencilFormFramebuffer stencil = this.getStencil();

            if (stencil.hasPicked())
            {
                Pair<Form, String> pair = stencil.getPicked();

                if (pair != null && pair.a != null)
                {
                    String bone = pair.b == null ? "" : pair.b;

                    UIReplaysEditorUtils.pickForm(this.panel.replayEditor.keyframeEditor, this.panel, pair.a, bone, true);

                    return true;
                }
            }
        }

        /* Gizmo handles beat everything (rendered on top). The trackball
         * sphere is deferred to the very end so its flat screen disc doesn't
         * override actor markers and the viewport's other picks. */
        if (gizmoShown && this.gizmo.mouseClickedHandle(context))
        {
            return true;
        }

        /* Alt pick the replay */
        if (context.mouseButton == 0 && this.hoveredReplayIndex >= 0)
        {
            this.pickReplay(this.hoveredReplayIndex);

            return true;
        }

        if (gizmoShown && this.gizmo.mouseClickedSphere(context))
        {
            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public StencilFormFramebuffer getGizmoStencil()
    {
        return this.stencil;
    }

    @Override
    public Matrix4f getGizmoProjection()
    {
        return this.panel.lastProjection;
    }

    @Override
    public Area getGizmoArea()
    {
        return this.panel.preview.getViewport();
    }

    @Override
    public boolean startGizmo(UIContext context, int stencilIndex)
    {
        float gizmoTransition = this.isPlaying() ? context.getTransition() : 0F;

        return UIReplaysEditorUtils.startFilmGizmo(this.panel, context, stencilIndex, gizmoTransition);
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
        this.panel.replayEditor.pickForm(form, bone);
    }

    private void pickReplay(int index)
    {
        this.stencilDirty = true;
        this.panel.replayEditor.setReplay(this.panel.getData().replays.getList().get(index));

        if (!this.panel.replayEditor.isVisible())
        {
            this.panel.showPanel(this.panel.replayEditor);
        }
    }

    public void stopGizmoInteraction()
    {
        this.gizmo.stop();
    }

    public void prepareLivePlaybackGizmoEdit()
    {
        UIPropTransform transform = UIReplaysEditorUtils.getEditableTransform(this.panel.replayEditor.keyframeEditor);

        if (transform instanceof UIKeyframePropTransform keyframeTransform)
        {
            keyframeTransform.prepareForLivePlaybackGizmo();
            keyframeTransform.prepareActiveEditForLivePlayback(this.getContext());
        }
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (this.isHandsOnInputActive())
        {
            int direction = context.mouseWheel > 0 ? -1 : 1;
            MinecraftClient mc = MinecraftClient.getInstance();

            if (mc.player != null && context.mouseWheel != 0)
            {
                int slot = Math.floorMod(mc.player.getInventory().selectedSlot + direction, HOTBAR_SLOTS);

                this.selectHotbarSlot(slot);

                return true;
            }
        }

        return super.subMouseScrolled(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.handleHandsOnMouseReleased(context))
        {
            return true;
        }

        if (this.canControl())
        {
            return true;
        }

        boolean consumed = this.gizmo.mouseReleased(context);

        this.stopGizmoInteraction();

        this.panel.replayEditor.releaseViewport(context, this.orbit.wasDragged());
        this.orbit.stop();

        if (this.panel.isFlying() && context.mouseButton == 2)
        {
            this.panel.dashboard.orbit.release();
        }

        return consumed || super.subMouseReleased(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (this.isLivePlaybackRecording() && context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            this.finishLivePlaybackRecordingSession();
            UIUtils.playClick();

            return true;
        }

        if (this.handleHandsOnKeyPressed(context))
        {
            return true;
        }

        if (this.canControl())
        {
            if (this.isControlling() && context.isPressed(GLFW.GLFW_KEY_ESCAPE))
            {
                this.toggleControl();
                UIUtils.playClick();

                return true;
            }
            else if (context.getKeyAction() == KeyAction.PRESSED && context.getKeyCode() >= GLFW.GLFW_KEY_1 && context.getKeyCode() <= GLFW.GLFW_KEY_6)
            {
                /* Switch mouse input mode */
                this.setMouseMode(context.getKeyCode() - GLFW.GLFW_KEY_1);

                return true;
            }

            InputUtil.Key utilKey = InputUtil.fromKeyCode(context.getKeyCode(), context.getScanCode());

            if (this.canControlWithKeyboard(utilKey))
            {
                return true;
            }
        }

        /* Z key (no modifiers) teleports the orbit camera to the current
         * replay position.  Direct key check, not a keybind — so Ctrl+Z
         * (undo) cannot accidentally bleed into the orbit camera. */
        if (context.getKeyAction() == KeyAction.PRESSED
            && context.getKeyCode() == GLFW.GLFW_KEY_Z
            && !Window.isCtrlPressed()
            && !Window.isShiftPressed()
            && !Window.isAltPressed()
            && this.orbit.enabled)
        {
            this.teleportOrbitPivotToReplay();

            return true;
        }

        return super.subKeyPressed(context);
    }

    private boolean handleHandsOnMouseClicked(UIContext context)
    {
        if (!this.isHandsOnInputActive())
        {
            return false;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null)
        {
            return true;
        }

        if (context.mouseButton == 0 && this.handleHandsOnHotbarClick(context))
        {
            return true;
        }

        if (context.mouseButton == 0)
        {
            this.handsOnAttackHeld = true;
            mc.options.attackKey.setPressed(true);
            this.triggerHandsOnSwing(mc);
            this.pumpHandsOnAttack(mc);

            return true;
        }
        else if (context.mouseButton == 1)
        {
            this.handsOnUseHeld = true;
            mc.options.useKey.setPressed(true);
            this.pumpHandsOnUse(mc);

            return true;
        }

        return false;
    }

    private boolean handleHandsOnHotbarClick(UIContext context)
    {
        Area area = this.panel.preview.getViewport();

        if (!area.isInside(context))
        {
            return false;
        }

        int y = this.getHandsOnHotbarY(area);

        if (context.mouseY < y || context.mouseY >= y + HOTBAR_SLOT_SIZE)
        {
            return false;
        }

        int offhandX = this.getHandsOnOffhandX(area);

        if (context.mouseX >= offhandX && context.mouseX < offhandX + HOTBAR_SLOT_SIZE)
        {
            this.swapHandsOnItems();

            return true;
        }

        int startX = this.getHandsOnHotbarStartX(area);

        for (int i = 0; i < HOTBAR_SLOTS; i++)
        {
            int x = startX + i * (HOTBAR_SLOT_SIZE + HOTBAR_SLOT_GAP);

            if (context.mouseX >= x && context.mouseX < x + HOTBAR_SLOT_SIZE)
            {
                this.selectHotbarSlot(i);

                return true;
            }
        }

        return false;
    }

    private boolean handleHandsOnMouseReleased(UIContext context)
    {
        if (!this.isHandsOnFirstPersonMode())
        {
            return false;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (context.mouseButton == 0)
        {
            this.handsOnAttackHeld = false;
            mc.options.attackKey.setPressed(false);

            if (mc.interactionManager != null)
            {
                this.pumpHandsOnBlockBreaking(mc, false);
                mc.interactionManager.cancelBlockBreaking();
            }

            return this.recording || this.controlled != null;
        }
        else if (context.mouseButton == 1)
        {
            this.handsOnUseHeld = false;
            mc.options.useKey.setPressed(false);

            if (mc.player != null && mc.interactionManager != null && mc.player.isUsingItem())
            {
                mc.interactionManager.stopUsingItem(mc.player);
            }

            return this.recording || this.controlled != null;
        }

        return false;
    }

    private boolean handleHandsOnKeyPressed(UIContext context)
    {
        if (!this.isHandsOnInputActive())
        {
            return false;
        }

        KeyAction action = context.getKeyAction();

        if (context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            if (this.recording)
            {
                this.stopRecording();
            }
            else if (this.isControlling())
            {
                this.toggleControl();
            }

            UIUtils.playClick();

            return true;
        }

        if (action != KeyAction.PRESSED)
        {
            return false;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null)
        {
            return true;
        }

        GameOptions options = mc.options;

        for (int i = 0; i < HOTBAR_SLOTS; i++)
        {
            if ((context.getKeyCode() == GLFW.GLFW_KEY_1 + i) || options.hotbarKeys[i].matchesKey(context.getKeyCode(), context.getScanCode()))
            {
                this.selectHotbarSlot(i);

                return true;
            }
        }

        if (options.swapHandsKey.matchesKey(context.getKeyCode(), context.getScanCode()))
        {
            this.swapHandsOnItems();

            return true;
        }

        if (context.getKeyCode() == GLFW.GLFW_KEY_Q || options.dropKey.matchesKey(context.getKeyCode(), context.getScanCode()))
        {
            if (mc.player.dropSelectedItem(Window.isCtrlPressed()))
            {
                mc.player.swingHand(Hand.MAIN_HAND);
            }

            return true;
        }

        return false;
    }

    private boolean isHandsOnInputActive()
    {
        UIContext context = this.getContext();

        return this.isHandsOnFirstPersonMode()
            && (this.recording || this.controlled != null)
            && context != null
            && !UIOverlay.has(context);
    }

    private void updateHandsOnGameplayInput()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (!this.isHandsOnInputActive() || mc.player == null)
        {
            this.handsOnAttackHeld = false;
            this.handsOnUseHeld = false;
            mc.options.attackKey.setPressed(false);
            mc.options.useKey.setPressed(false);

            return;
        }

        if (this.handsOnAttackHeld)
        {
            boolean mining = this.isHandsOnMiningTarget(mc);

            mc.options.attackKey.setPressed(mining);

            if (mining)
            {
                this.refreshHandsOnHeldSwing(mc);
                this.pumpHandsOnBlockBreaking(mc, true);
            }
            else
            {
                this.pumpHandsOnBlockBreaking(mc, false);
            }
        }

        if (this.handsOnUseHeld)
        {
            mc.options.useKey.setPressed(true);
            this.pumpHandsOnUse(mc);
        }
    }

    private void pumpHandsOnAttack(MinecraftClient mc)
    {
        if (mc.player == null || mc.interactionManager == null)
        {
            return;
        }

        ((MinecraftClientAccessor) mc).bbs$doAttack();
    }

    private void pumpHandsOnBlockBreaking(MinecraftClient mc, boolean breaking)
    {
        if (mc.player == null || mc.interactionManager == null)
        {
            return;
        }

        ((MinecraftClientAccessor) mc).bbs$handleBlockBreaking(breaking);
    }

    private boolean isHandsOnMiningTarget(MinecraftClient mc)
    {
        return mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK;
    }

    private void triggerHandsOnSwing(MinecraftClient mc)
    {
        if (mc.player == null)
        {
            return;
        }

        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void refreshHandsOnHeldSwing(MinecraftClient mc)
    {
        if (mc.player == null)
        {
            return;
        }

        if (!mc.player.handSwinging || mc.player.handSwingTicks >= HANDS_ON_SWING_RESTART_TICKS)
        {
            this.triggerHandsOnSwing(mc);
        }
    }

    private void pumpHandsOnUse(MinecraftClient mc)
    {
        if (mc.player == null || mc.interactionManager == null)
        {
            return;
        }

        ItemStack mainHandBeforeUse = mc.player.getStackInHand(Hand.MAIN_HAND).copy();

        ((MinecraftClientAccessor) mc).bbs$doItemUse();
        this.forceHandsOnShieldUse(mc, mainHandBeforeUse);
    }

    private void forceHandsOnShieldUse(MinecraftClient mc, ItemStack mainHandBeforeUse)
    {
        if (mc.player == null)
        {
            return;
        }

        Hand shieldHand = this.getHandsOnShieldHand(mc.player.getStackInHand(Hand.MAIN_HAND), mc.player.getStackInHand(Hand.OFF_HAND));

        if (shieldHand == null)
        {
            return;
        }

        if (shieldHand == Hand.OFF_HAND && this.didMainHandConsumeUse(mc, mainHandBeforeUse))
        {
            return;
        }

        if (mc.player.isUsingItem() && !this.isShield(mc.player.getActiveItem()))
        {
            return;
        }

        ItemStack shield = mc.player.getStackInHand(shieldHand);
        boolean alreadyBlocking = mc.player.isUsingItem()
            && mc.player.getActiveHand() == shieldHand
            && this.isShield(mc.player.getActiveItem());

        if (!alreadyBlocking)
        {
            ActionResult result = mc.interactionManager.interactItem(mc.player, shieldHand);
            boolean shieldStarted = result.isAccepted()
                && mc.player.isUsingItem()
                && mc.player.getActiveHand() == shieldHand
                && this.isShield(mc.player.getActiveItem());

            if (!shieldStarted)
            {
                if (mc.player.isUsingItem())
                {
                    mc.player.clearActiveItem();
                }

                mc.player.setCurrentHand(shieldHand);
            }
        }

        if (mc.player instanceof LivingEntityAccessor accessor)
        {
            int maxUseTime = Math.max(1, shield.getMaxUseTime());
            int elapsedUseTime = alreadyBlocking ? Math.max(0, mc.player.getItemUseTime()) : 0;

            accessor.bbs$setLivingFlag(1, true);
            accessor.bbs$setLivingFlag(2, shieldHand == Hand.OFF_HAND);
            accessor.bbs$setActiveItemStack(shield);
            accessor.bbs$setItemUseTimeLeft(Math.max(1, maxUseTime - elapsedUseTime));
        }
    }

    private boolean didMainHandConsumeUse(MinecraftClient mc, ItemStack beforeUse)
    {
        if (mc.player == null || beforeUse == null || beforeUse.isEmpty() || this.isShield(beforeUse))
        {
            return false;
        }

        if (!ItemStack.areEqual(beforeUse, mc.player.getStackInHand(Hand.MAIN_HAND)))
        {
            return true;
        }

        if (beforeUse.getItem() == BBSMod.GUN_ITEM || this.isInstantUseProjectile(beforeUse) || this.isChargedCrossbow(beforeUse))
        {
            return true;
        }

        return beforeUse.getItem() instanceof BlockItem && this.isHandsOnUseTargetingBlock(mc);
    }

    private boolean isHandsOnUseTargetingBlock(MinecraftClient mc)
    {
        return mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK;
    }

    private boolean isInstantUseProjectile(ItemStack stack)
    {
        return stack.isOf(Items.SPLASH_POTION)
            || stack.isOf(Items.LINGERING_POTION)
            || stack.isOf(Items.SNOWBALL)
            || stack.isOf(Items.EGG)
            || stack.isOf(Items.ENDER_PEARL)
            || stack.isOf(Items.EXPERIENCE_BOTTLE);
    }

    private boolean isChargedCrossbow(ItemStack stack)
    {
        return stack.isOf(Items.CROSSBOW) && net.minecraft.item.CrossbowItem.isCharged(stack);
    }

    private Hand getHandsOnShieldHand(ItemStack mainHand, ItemStack offHand)
    {
        if (this.isShield(offHand))
        {
            return Hand.OFF_HAND;
        }

        return this.isShield(mainHand) ? Hand.MAIN_HAND : null;
    }

    private boolean isShield(ItemStack stack)
    {
        return stack != null && stack.isOf(Items.SHIELD);
    }

    private void selectHotbarSlot(int slot)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null)
        {
            return;
        }

        mc.player.getInventory().selectedSlot = Math.floorMod(slot, HOTBAR_SLOTS);

        ClientPlayerInteractionManager interactionManager = mc.interactionManager;

        if (interactionManager != null)
        {
            ((ClientPlayerInteractionManagerAccessor) interactionManager).bbs$syncSelectedSlot();
        }
    }

    private void swapHandsOnItems()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null)
        {
            return;
        }

        ItemStack mainHand = mc.player.getStackInHand(Hand.MAIN_HAND).copy();
        ItemStack offHand = mc.player.getStackInHand(Hand.OFF_HAND).copy();

        mc.player.setStackInHand(Hand.MAIN_HAND, offHand);
        mc.player.setStackInHand(Hand.OFF_HAND, mainHand);

        if (mc.getNetworkHandler() != null)
        {
            mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
        }
    }

    private boolean canControlWithKeyboard(InputUtil.Key utilKey)
    {
        if (!ClientNetwork.isIsBBSModOnServer())
        {
            return false;
        }

        GameOptions options = MinecraftClient.getInstance().options;

        return options.forwardKey.getDefaultKey() == utilKey
            || options.backKey.getDefaultKey() == utilKey
            || options.leftKey.getDefaultKey() == utilKey
            || options.rightKey.getDefaultKey() == utilKey
            || options.sneakKey.getDefaultKey() == utilKey
            || options.sprintKey.getDefaultKey() == utilKey
            || options.jumpKey.getDefaultKey() == utilKey;
    }

    public void pickRecording()
    {
        if (this.panel.replayEditor.getReplay() == null)
        {
            return;
        }

        if (this.recording)
        {
            this.stopRecording();

            return;
        }

        this.toggleMousePointer(false);

        UIRecordOverlayPanel panel = new UIRecordOverlayPanel(
            UIKeys.FILM_CONTROLLER_RECORD_TITLE,
            UIKeys.FILM_CONTROLLER_RECORD_DESCRIPTION,
            this::startRecording,
            this.panel.replayEditor.getCategory() == UIReplaysEditor.ReplayCategory.POSE
        );
        UIIcon icon = new UIIcon(Icons.UPLOAD, (b) -> panel.submit(Arrays.asList("outside")));

        icon.tooltip(UIKeys.FILM_GROUPS_OUTSIDE);
        panel.bar.add(icon);
        panel.keys().register(Keys.RECORDING_GROUP_OUTSIDE, icon::clickItself);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    public Icon getOrbitModeIcon()
    {
        return this.getOrbitModeIcon(this.getPovMode());
    }

    public Icon getOrbitModeIcon(int povMode)
    {
        if (povMode == UIFilmController.CAMERA_MODE_FREE) return Icons.REFRESH;
        else if (povMode == UIFilmController.CAMERA_MODE_ORBIT) return Icons.ORBIT;
        else if (povMode == UIFilmController.CAMERA_MODE_FIRST_PERSON) return Icons.VISIBLE;
        else if (povMode == UIFilmController.CAMERA_MODE_THIRD_PERSON_BACK) return Icons.ARROW_UP;
        else if (povMode == UIFilmController.CAMERA_MODE_THIRD_PERSON_FRONT) return Icons.ARROW_DOWN;
        else if (povMode == UIFilmController.CAMERA_MODE_HANDS_ON_FIRST_PERSON) return Icons.USER;

        return Icons.CAMERA;
    }

    public void teleportOrbitPivotToReplay()
    {
        if (Window.isCtrlPressed() || Window.isShiftPressed() || Window.isAltPressed())
        {
            return;
        }

        this.orbit.teleportPivotToReplay();
    }

    public void toggleOrbitAttachment()
    {
        this.orbit.toggleAttachment();
    }

    public boolean zoomOrbit(double mouseWheel)
    {
        return this.orbit.zoom(mouseWheel);
    }

    public void toggleOrbitMode()
    {
        if (this.controlled != null)
        {
            this.setPov(this.getPovMode() + (Window.isShiftPressed() ? -1 : 1));

            return;
        }

        this.getContext().replaceContextMenu((menu) ->
        {
            menu.autoKeys();

            menu.action(this.getOrbitModeIcon(CAMERA_MODE_CAMERA), UIKeys.FILM_REPLAY_ORBIT_CAMERA, this.pov == CAMERA_MODE_CAMERA, () -> this.setPov(CAMERA_MODE_CAMERA));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_FREE), UIKeys.FILM_REPLAY_ORBIT_FREE, this.pov == CAMERA_MODE_FREE, () -> this.setPov(CAMERA_MODE_FREE));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_ORBIT), UIKeys.FILM_REPLAY_ORBIT_ORBIT, this.pov == CAMERA_MODE_ORBIT, () -> this.setPov(CAMERA_MODE_ORBIT));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_FIRST_PERSON), UIKeys.FILM_REPLAY_ORBIT_FIRST_PERSON, this.pov == CAMERA_MODE_FIRST_PERSON, () -> this.setPov(CAMERA_MODE_FIRST_PERSON));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_THIRD_PERSON_BACK), UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_BACK, this.pov == CAMERA_MODE_THIRD_PERSON_BACK, () -> this.setPov(CAMERA_MODE_THIRD_PERSON_BACK));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_THIRD_PERSON_FRONT), UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_FRONT, this.pov == CAMERA_MODE_THIRD_PERSON_FRONT, () -> this.setPov(CAMERA_MODE_THIRD_PERSON_FRONT));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_HANDS_ON_FIRST_PERSON), UIKeys.FILM_REPLAY_ORBIT_HANDS_ON_FIRST_PERSON, this.pov == CAMERA_MODE_HANDS_ON_FIRST_PERSON, () -> this.setPov(CAMERA_MODE_HANDS_ON_FIRST_PERSON));
        });
    }

    public void toggleReplayMenu()
    {
        if (this.controlled != null)
        {
            return;
        }

        UISimpleContextMenu menu = new UISimpleContextMenu();

        menu.actions.scroll.scrollItemSize = 30;

        this.getContext().replaceContextMenu((manager) ->
        {
            manager.custom(menu);
            manager.autoKeys();

            for (Replay replay : this.panel.getData().replays.getList())
            {
                int color = this.getReplay() == replay ? BBSSettings.primaryColor(0) : 0;

                manager.action(new ReplayContextAction(replay, IKey.raw(replay.getName()), () ->
                {
                    this.panel.replayEditor.setReplay(replay, false, false);

                    UIReplayList list = this.panel.replayEditor.replaysList.replays;

                    list.scrollToReplay(replay);

                    UIUtils.playClick();
                }, color));
            }
        });
    }

    public void handleCamera(Camera camera, float transition)
    {
        if (this.orbit.enabled)
        {
            int mode = this.getPovMode();

            if (mode == CAMERA_MODE_ORBIT)
            {
                this.orbit.setup(camera, transition);
            }
            else if (mode != CAMERA_MODE_FREE)
            {
                this.handleFirstThirdPerson(camera, transition, mode);
            }

            /* While flying, the FOV is driven live by the flight camera, so don't overwrite it.
             * Orbit is the exception: it owns a fixed editor-only FOV so clip FOVs can't bleed in. */
            if (!this.panel.isFlying() || mode == CAMERA_MODE_ORBIT)
            {
                camera.fov = this.getPreviewFov(mode);
            }
        }
    }

    private float getPreviewFov(int mode)
    {
        if (mode == CAMERA_MODE_ORBIT && BBSSettings.editorOrbitFov != null)
        {
            return MathUtils.toRad(BBSSettings.editorOrbitFov.get());
        }

        if (mode == CAMERA_MODE_FIRST_PERSON
            || mode == CAMERA_MODE_THIRD_PERSON_BACK
            || mode == CAMERA_MODE_THIRD_PERSON_FRONT
            || mode == CAMERA_MODE_HANDS_ON_FIRST_PERSON)
        {
            return MathUtils.toRad(MinecraftClient.getInstance().options.getFov().getValue().floatValue());
        }

        return BBSSettings.getFov();
    }

    private void handleFirstThirdPerson(Camera camera, float transition, int mode)
    {
        IEntity controller = this.getCurrentEntity();

        if (controller == null)
        {
            return;
        }

        Vector3d position = new Vector3d();
        Vector3f rotation = new Vector3f();
        float distance = 5F;

        position.set(controller.getPrevX(), controller.getPrevY(), controller.getPrevZ());
        position.lerp(new Vector3d(controller.getX(), controller.getY(), controller.getZ()), transition);
        position.y += controller.getEyeHeight();

        rotation.set(controller.getPrevPitch(), controller.getPrevHeadYaw(), 0);
        rotation.lerp(new Vector3f(controller.getPitch(), controller.getHeadYaw(), 0), transition);

        rotation.x = MathUtils.toRad(rotation.x);
        rotation.y = MathUtils.toRad(rotation.y);

        if (mode == CAMERA_MODE_FIRST_PERSON || mode == CAMERA_MODE_HANDS_ON_FIRST_PERSON)
        {
            camera.position.set(position);
            camera.rotation.set(rotation.x, rotation.y + MathUtils.PI, 0F);

            return;
        }

        boolean back = mode == CAMERA_MODE_THIRD_PERSON_BACK;
        Vector3f rotate = Matrices.rotation(rotation.x * (back ? 1 : -1), (back ? 0F : MathUtils.PI) - rotation.y);
        World world = MinecraftClient.getInstance().world;

        HitResult result = RayTracing.rayTraceEntity(
            world,
            RayTracing.fromVector3d(position),
            RayTracing.fromVector3f(rotate),
            distance
        );

        if (result.getType() == HitResult.Type.BLOCK)
        {
            distance = (float) position.distance(result.getPos().x, result.getPos().y, result.getPos().z) - 0.1F;
        }

        rotate.mul(distance);
        position.add(rotate);

        camera.position.set(position);
        camera.rotation.set(rotation.x * (back ? -1 : 1), rotation.y + (back ? 0 : MathUtils.PI), 0);
    }

    public void insertFrame()
    {
        Replay replay = this.getReplay();

        if (replay == null)
        {
            return;
        }

        UIReplaysEditor.ReplayCategory category = this.panel.replayEditor.getCategory();

        if (category == UIReplaysEditor.ReplayCategory.MODEL)
        {
            return;
        }

        if (category == UIReplaysEditor.ReplayCategory.POSE)
        {
            UIReplaysEditorUtils.insertPoseKeyframesAtTick(replay, this.getTick());
            return;
        }

        /* PLAYER */
        if (Window.isCtrlPressed())
        {
            this.toggleMousePointer(false);

            UIRecordOverlayPanel panel = new UIRecordOverlayPanel(
                UIKeys.FILM_CONTROLLER_INSERT_FRAME_TITLE,
                UIKeys.FILM_CONTROLLER_INSERT_FRAME_DESCRIPTION,
                (groups) ->
                {
                    BaseValue.edit(replay.keyframes, (keyframes) ->
                    {
                        keyframes.record(this.getTick(), this.getCurrentEntity(), groups);
                    });
                }
            );

            panel.onClose((event) -> this.toggleMousePointer(this.controlled != null));

            UIOverlay.addOverlay(this.getContext(), panel);
        }
        else
        {
            List<String> chosenGroups = Arrays.asList(ReplayKeyframes.GROUP_POSITION, ReplayKeyframes.GROUP_ROTATION);

            if (this.mouseMode == 1) chosenGroups = Collections.singletonList(ReplayKeyframes.GROUP_LEFT_STICK);
            else if (this.mouseMode == 2) chosenGroups = Collections.singletonList(ReplayKeyframes.GROUP_RIGHT_STICK);
            else if (this.mouseMode == 3) chosenGroups = Collections.singletonList(ReplayKeyframes.GROUP_TRIGGERS);
            else if (this.mouseMode == 4) chosenGroups = Collections.singletonList(ReplayKeyframes.GROUP_EXTRA1);
            else if (this.mouseMode == 5) chosenGroups = Collections.singletonList(ReplayKeyframes.GROUP_EXTRA2);

            final List<String> groups = chosenGroups;

            BaseValue.edit(replay.keyframes, (keyframes) ->
            {
                keyframes.record(this.getTick(), this.getCurrentEntity(), groups);
            });
        }
    }

    /* Update */

    public void update()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        RunnerCameraController runner = this.panel.getRunner();

        this.updateHandsOnGameplayInput();
        this.handleRecording(runner);

        if (this.editorController != null)
        {
            this.editorController.update();
        }

        if (this.canControl())
        {
            this.updateControls();
        }
    }

    private void handleRecording(RunnerCameraController runner)
    {
        this.captureLivePlaybackHoldFrame();

        if (this.livePlaybackRecordingReplay != null && !runner.isRunning())
        {
            this.finishLivePlaybackRecordingSession();
        }

        if (this.recording)
        {
            if (this.recordingCountdown > 0)
            {
                this.recordingCountdown -= 1;

                if (this.recordingCountdown <= 0)
                {
                    this.panel.togglePlayback();
                }
            }

            if (this.recordingCountdown <= 0)
            {
                boolean stopped = !runner.isRunning();

                if (BBSSettings.editorLoop.get())
                {
                    Vector2i loop = this.panel.getLoopingRange();
                    int min = loop.x;
                    int max = loop.y;
                    int ticks = this.panel.getCursor();

                    if (min >= 0 && max >= 0 && min < max && (ticks >= max - 1 || ticks < min) || stopped)
                    {
                        this.stopRecording();
                    }
                }
                else if (stopped)
                {
                    this.stopRecording();
                }
            }
        }
    }

    private void updateControls()
    {
        IEntity controller = this.controlled;

        if (!this.isMouseLookMode())
        {
            int index = this.getMouseMode() - 1;
            float[] extraVariables = controller.getExtraVariables();

            extraVariables[index * 2] = this.mouseStick.y;
            extraVariables[index * 2 + 1] = this.mouseStick.x;
        }

        if (this.instantKeyframes)
        {
            this.insertFrame();
        }
    }

    /* Render */

    public void renderHUD(UIContext context, Area area)
    {
        FontRenderer font = context.batcher.getFont();
        int mode = this.getMouseMode();

        if (this.controlled != null)
        {
            /* Render helpful guides for sticks and triggers controls */
            if (mode > 0)
            {
                String label = UIKeys.FILM_GROUPS_LEFT_STICK.get();

                if (mode == 2)
                {
                    label = UIKeys.FILM_GROUPS_RIGHT_STICK.get();
                }
                else if (mode == 3)
                {
                    label = UIKeys.FILM_GROUPS_TRIGGERS.get();
                }
                else if (mode == 4)
                {
                    label = UIKeys.FILM_GROUPS_EXTRA_1.get();
                }
                else if (mode == 5)
                {
                    label = UIKeys.FILM_GROUPS_EXTRA_2.get();
                }

                context.batcher.textCard(label, area.x + 5, area.ey() - 5 - font.getHeight(), Colors.WHITE, BBSSettings.primaryColor(Colors.A100));

                int ww = (int) (Math.min(area.w, area.h) * 0.75F);
                int hh = ww;
                int x = area.x + (area.w - ww) / 2;
                int y = area.y + (area.h - hh) / 2;
                int color = Colors.setA(Colors.WHITE, 0.5F);

                context.batcher.outline(x, y, x + ww, y + hh, color);

                int bx = area.x + area.w / 2 + (int) ((this.mouseStick.y) * ww / 2);
                int by = area.y + area.h / 2 + (int) ((this.mouseStick.x) * hh / 2);

                context.batcher.box(bx - 4, by - 4, bx + 4, by + 4, color);
            }
        }

        this.renderHandsOnHotbar(context, area);

        /* Render recording overlay */
        if (this.recording)
        {
            int x = area.x + 5 + 16;
            int y = area.y + 5;

            context.batcher.icon(Icons.SPHERE, Colors.RED | Colors.A100, x, y, 1F, 0F);

            if (this.recordingCountdown <= 0)
            {
                context.batcher.textCard(UIKeys.FILM_CONTROLLER_TICKS.format(this.getTick()).get(), x + 3, y + 4, Colors.WHITE, Colors.A50);
            }
            else
            {
                context.batcher.textCard(String.valueOf(this.recordingCountdown / 20F), x + 3, y + 4, Colors.WHITE, Colors.A50);
            }
        }

        int x = area.ex() - 4;
        int y = area.y + 5;

        if (this.panel.isFlying())
        {
            String label = UIKeys.FILM_CONTROLLER_SPEED.format(this.panel.dashboard.orbit.speed.getValue()).get();
            int w = font.getWidth(label);

            context.batcher.textCard(label, x - w, y, Colors.WHITE, Colors.A50);

            y += font.getHeight() + 7;
        }

        Replay replay = this.panel.replayEditor.getReplay();

        if (replay != null)
        {
            String label = replay.getName();
            int w = font.getWidth(label);

            context.batcher.textCard(label, x - w, y, Colors.WHITE, Colors.A50);

            Form form = replay.form.get();

            if (form != null)
            {
                x -= w + 35;
                y -= 5;

                context.batcher.clip(x, y - 10, 40, 40, context);

                y -= 10;

                FormUtilsClient.renderUI(form, context, x, y, x + 40, y + 40);

                context.batcher.unclip(context);
            }
        }

        this.renderPickingPreview(context, area);

        this.orbit.handleOrbiting(context);
    }

    private void renderHandsOnHotbar(UIContext context, Area area)
    {
        if (!this.isHandsOnFirstPersonMode())
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null)
        {
            return;
        }

        PlayerInventory inventory = mc.player.getInventory();
        int selectedSlot = this.getHandsOnSelectedSlot(inventory);
        int startX = this.getHandsOnHotbarStartX(area);
        int offhandX = this.getHandsOnOffhandX(area);
        int y = this.getHandsOnHotbarY(area);
        ItemStack offhand = this.getHandsOnHandStack(true, mc.player.getOffHandStack());

        this.renderHandsOnItemSlot(context, offhandX, y, offhand, Colors.A100 | Colors.CYAN);

        for (int i = 0; i < HOTBAR_SLOTS; i++)
        {
            int x = startX + i * (HOTBAR_SLOT_SIZE + HOTBAR_SLOT_GAP);
            ItemStack stack = this.getHandsOnHotbarStack(inventory, i, selectedSlot);
            int border = i == selectedSlot ? Colors.A100 | BBSSettings.primaryColor.get() : Colors.LIGHTER_GRAY;

            this.renderHandsOnItemSlot(context, x, y, stack, border);
        }
    }

    private void renderHandsOnItemSlot(UIContext context, int x, int y, ItemStack stack, int border)
    {
        context.batcher.box(x, y, x + HOTBAR_SLOT_SIZE, y + HOTBAR_SLOT_SIZE, border);
        context.batcher.box(x + 1, y + 1, x + HOTBAR_SLOT_SIZE - 1, y + HOTBAR_SLOT_SIZE - 1, Colors.A75);

        if (!stack.isEmpty())
        {
            MatrixStack matrices = context.batcher.getContext().getMatrices();
            var consumers = FormUtilsClient.getProvider();

            matrices.push();
            consumers.setUI(true);
            context.batcher.getContext().drawItem(stack, x + 3, y + 3);
            context.batcher.getContext().drawItemInSlot(context.batcher.getFont().getRenderer(), stack, x + 3, y + 3);
            consumers.setUI(false);
            matrices.pop();
        }
    }

    private int getHandsOnHotbarStartX(Area area)
    {
        int contentWidth = HOTBAR_SLOTS * HOTBAR_SLOT_SIZE + (HOTBAR_SLOTS - 1) * HOTBAR_SLOT_GAP;

        return area.x + (area.w - contentWidth) / 2;
    }

    private int getHandsOnOffhandX(Area area)
    {
        return this.getHandsOnHotbarStartX(area) - HOTBAR_SLOT_SIZE - HOTBAR_OFFHAND_GAP;
    }

    private int getHandsOnHotbarY(Area area)
    {
        return area.y + 10;
    }

    private int getHandsOnSelectedSlot(PlayerInventory inventory)
    {
        Replay replay = this.getReplay();

        if (!this.isHandsOnInputActive() && replay != null && !replay.keyframes.selectedSlot.isEmpty())
        {
            return replay.keyframes.getSelectedSlotAt(this.getHandsOnPreviewTick(replay), inventory.selectedSlot);
        }

        return inventory.selectedSlot;
    }

    private ItemStack getHandsOnHotbarStack(PlayerInventory inventory, int slot, int selectedSlot)
    {
        Replay replay = this.getReplay();

        if (slot == selectedSlot)
        {
            ItemStack stack = this.getHandsOnHandStack(false, inventory.getStack(slot));

            return this.getHandsOnActionHotbarStack(replay, slot, selectedSlot, stack);
        }

        Film film = this.panel.getData();

        if (!this.isHandsOnInputActive() && film != null)
        {
            ItemStack stack = CollectionUtils.getSafe(film.inventory.getStacks(), slot, ItemStack.EMPTY);

            if (stack != null && !stack.isEmpty())
            {
                return stack;
            }
        }

        return this.getHandsOnActionHotbarStack(replay, slot, selectedSlot, inventory.getStack(slot));
    }

    private ItemStack getHandsOnActionHotbarStack(Replay replay, int slot, int selectedSlot, ItemStack fallback)
    {
        if (this.isHandsOnInputActive() || replay == null || slot != selectedSlot)
        {
            return fallback == null ? ItemStack.EMPTY : fallback;
        }

        int previewTick = (int) this.getHandsOnPreviewTick(replay);
        ItemStack stack = fallback == null ? ItemStack.EMPTY : fallback.copy();

        for (Clip clip : replay.actions.get())
        {
            if (!clip.enabled.get() || clip.tick.get() > previewTick)
            {
                continue;
            }

            if (clip instanceof ItemPickupActionClip pickup)
            {
                stack = this.addHandsOnActionStack(stack, pickup.itemStack.get());
            }
            else if (clip instanceof ItemDropActionClip drop)
            {
                stack = this.removeHandsOnActionStack(stack, drop.itemStack.get());
            }
        }

        return stack;
    }

    private ItemStack addHandsOnActionStack(ItemStack base, ItemStack picked)
    {
        if (picked == null || picked.isEmpty())
        {
            return base == null ? ItemStack.EMPTY : base;
        }

        if (base == null || base.isEmpty())
        {
            return picked.copy();
        }

        if (ItemStack.canCombine(base, picked))
        {
            ItemStack copy = base.copy();

            copy.setCount(Math.min(copy.getMaxCount(), copy.getCount() + picked.getCount()));

            return copy;
        }

        return base;
    }

    private ItemStack removeHandsOnActionStack(ItemStack base, ItemStack dropped)
    {
        if (base == null || base.isEmpty() || dropped == null || dropped.isEmpty() || !ItemStack.canCombine(base, dropped))
        {
            return base == null ? ItemStack.EMPTY : base;
        }

        ItemStack copy = base.copy();

        copy.decrement(Math.min(copy.getCount(), dropped.getCount()));

        return copy.isEmpty() ? ItemStack.EMPTY : copy;
    }

    private ItemStack getHandsOnHandStack(boolean offhand, ItemStack fallback)
    {
        Replay replay = this.getReplay();

        if (!this.isHandsOnInputActive() && replay != null)
        {
            KeyframeChannel<ItemStack> channel = offhand ? replay.keyframes.offHand : replay.keyframes.mainHand;

            if (!channel.isEmpty())
            {
                ItemStack stack = channel.interpolate(this.getHandsOnPreviewTick(replay), ItemStack.EMPTY);

                return stack == null ? ItemStack.EMPTY : stack;
            }
        }

        return fallback == null ? ItemStack.EMPTY : fallback;
    }

    private float getHandsOnPreviewTick(Replay replay)
    {
        return replay.getTick(this.panel.getCursor()) + (this.panel.getRunner().isRunning() ? this.getCurrentTransition() : 0F);
    }

    private void renderPickingPreview(UIContext context, Area area)
    {
        if (this.panel.isFlying() || this.worldRenderContext == null)
        {
            return;
        }

        boolean altPressed = Window.isAltPressed();
        boolean isPlaying = this.isPlaying();

        /* Throttle: skip the expensive stencil re-render + glReadPixels when
         * nothing relevant changed since the last pick. The pick result (which
         * entity/bone is under the cursor) only changes when the mouse moves,
         * the timeline cursor advances, Alt is toggled, or playback starts/
         * stops. During playback entities move every frame so we always re-pick. */
        boolean mouseChanged = context.mouseX != this.stencilPickMouseX || context.mouseY != this.stencilPickMouseY;
        boolean cursorChanged = this.panel.getCursor() != this.stencilPickCursor;
        boolean altChanged = altPressed != this.stencilPickAlt;
        boolean playingChanged = isPlaying != this.stencilPickPlaying;
        boolean viewChanged = this.panel.lastView.m30() != this.stencilPickViewM30
            || this.panel.lastView.m31() != this.stencilPickViewM31
            || this.panel.lastView.m32() != this.stencilPickViewM32;
        boolean needRepick = this.stencilDirty || mouseChanged || cursorChanged || altChanged || playingChanged || viewChanged || isPlaying;

        if (!needRepick)
        {
            /* Reuse last pick result — just re-draw the highlight overlay and
             * tooltip without touching the GPU stencil pass at all. */
            this.drawPickOverlay(context, area, altPressed);

            return;
        }

        this.stencilPickMouseX = context.mouseX;
        this.stencilPickMouseY = context.mouseY;
        this.stencilPickCursor = this.panel.getCursor();
        this.stencilPickAlt = altPressed;
        this.stencilPickPlaying = isPlaying;
        this.stencilPickViewM30 = this.panel.lastView.m30();
        this.stencilPickViewM31 = this.panel.lastView.m31();
        this.stencilPickViewM32 = this.panel.lastView.m32();
        this.stencilDirty = false;

        RenderSystem.depthFunc(GL11.GL_LESS);

        /* Cache the global stuff */
        MatrixStackUtils.cacheMatrices();

        RenderSystem.setProjectionMatrix(this.panel.lastProjection, VertexSorter.BY_Z);

        /* Cache the inverse view rotation matrix — only recompute when it changes. */
        if (viewChanged || !this.cachedInverseViewValid)
        {
            this.cachedInverseView.set(this.panel.lastView).invert();
            this.cachedInverseViewValid = true;
        }

        RenderSystem.setInverseViewRotationMatrix(this.cachedInverseView);

        /* Render the stencil */
        MatrixStack worldStack = this.worldRenderContext.matrixStack();

        worldStack.push();
        worldStack.loadIdentity();
        MatrixStackUtils.multiply(worldStack, this.panel.lastView);
        this.renderStencil(this.worldRenderContext, this.getContext(), altPressed);
        worldStack.pop();

        /* Return back to orthographic projection */
        MatrixStackUtils.restoreMatrices();

        RenderSystem.depthFunc(GL11.GL_ALWAYS);

        this.drawPickOverlay(context, area, altPressed);
    }

    /** Draw the picker-preview highlight overlay + tooltip from the cached pick
     *  result without re-rendering the stencil. Called every frame regardless of
     *  whether the stencil was re-rendered this frame. */
    private void drawPickOverlay(UIContext context, Area area, boolean altPressed)
    {
        this.hoveredReplayIndex = -1;

        if (this.canShowGizmo())
        {
            this.gizmo.update(context);
            this.gizmo.renderSphereHighlight(context);
        }

        if (!this.stencil.hasPicked())
        {
            return;
        }

        int index = this.stencil.getIndex();
        Texture texture = this.stencil.getFramebuffer().getMainTexture();
        Pair<Form, String> pair = this.stencil.getPicked();
        int w = texture.width;
        int h = texture.height;

        ShaderProgram previewProgram = BBSShaders.getPickerPreviewProgram();
        Supplier<ShaderProgram> getPickerPreviewProgram = BBSShaders::getPickerPreviewProgram;
        GlUniform target = previewProgram.getUniform("Target");

        if (target != null)
        {
            target.set(index);
        }

        GlUniform highlight = previewProgram.getUniform("HighlightColor");

        if (highlight != null)
        {
            int color = BBSSettings.stencilHighlightColor.get();
            highlight.set(Colors.getR(color), Colors.getG(color), Colors.getB(color), Colors.getA(color));
        }

        RenderSystem.enableBlend();
        context.batcher.texturedBox(getPickerPreviewProgram, texture.id, Colors.WHITE, area.x, area.y, area.w, area.h, 0, h, w, 0, w, h);

        if (altPressed)
        {
            int selectedReplayIndex = this.getCurrentReplayIndex();
            int stencilIndex = index - REPLAY_STENCIL_OFFSET;

            if (stencilIndex >= 0 && stencilIndex < this.panel.getData().replays.getList().size() && stencilIndex != selectedReplayIndex)
            {
                this.hoveredReplayIndex = stencilIndex;

                String label = this.panel.getData().replays.getList().get(stencilIndex).getName();

                context.batcher.textCard(label, context.mouseX + 12, context.mouseY + 8);
            }
            else if (pair != null && pair.a != null)
            {
                String label = pair.a.getFormIdOrName();

                if (!pair.b.isEmpty())
                {
                    label += " - " + pair.b;
                }

                context.batcher.textCard(label, context.mouseX + 12, context.mouseY + 8);
            }
        }
        else if (pair != null && pair.a != null)
        {
            String label = pair.a.getFormIdOrName();

            if (!pair.b.isEmpty())
            {
                label += " - " + pair.b;
            }

            context.batcher.textCard(label, context.mouseX + 12, context.mouseY + 8);
        }
    }

    public void startRenderFrame(float tickDelta)
    {
        if (this.editorController != null)
        {
            this.editorController.startRenderFrame(tickDelta);
        }
    }

    public void renderFrame(WorldRenderContext context)
    {
        this.worldRenderContext = context;

        RenderSystem.enableDepthTest();

        if (this.editorController != null)
        {
            this.editorController.render(context);

            int povMode = this.panel.getController().getPovMode();

            if (povMode != UIFilmController.CAMERA_MODE_CAMERA && BBSSettings.recordingCameraPreview.get())
            {
                Recorder.renderCameraPreview(this.panel.getRunner().getPosition(), context.camera(), context.matrixStack());
            }
        }

        this.renderOrbitCenterMarker(context);

        ValueMotionPath motionPath = this.getMotionPath();

        if (motionPath.enabled.get() && !this.isRecording())
        {
            Replay motionReplay = this.panel.replayEditor.getReplay();

            MotionPath.render(context, motionPath, this, motionReplay, motionReplay == null ? 0F : motionReplay.getTick(this.getTick()));
        }

        if (this.canShowFirstPersonHandGizmo())
        {
            this.renderFirstPersonHandGizmo(context, null);
        }

        Mouse mouse = MinecraftClient.getInstance().mouse;
        int x = (int) mouse.getX();
        int y = (int) mouse.getY();

        if (this.canControl())
        {
            if (this.isMouseLookMode() && ClientNetwork.isIsBBSModOnServer())
            {
                float cursorDeltaX = (x - this.lastMouse.x) / 2F;
                float cursorDeltaY = (y - this.lastMouse.y) / 2F;

                MinecraftClient.getInstance().player.changeLookDirection(cursorDeltaX, cursorDeltaY);
            }
            else
            {
                /* Control sticks and triggers variables */
                float sensitivity = 100F;

                float xx = (y - this.lastMouse.y) / sensitivity;
                float yy = (x - this.lastMouse.x) / sensitivity;

                this.mouseStick.add(xx, yy);
                this.mouseStick.x = MathUtils.clamp(this.mouseStick.x, -1F, 1F);
                this.mouseStick.y = MathUtils.clamp(this.mouseStick.y, -1F, 1F);
            }
        }

        this.lastMouse.set(x, y);

        RenderSystem.disableDepthTest();
    }

    private void renderOrbitCenterMarker(WorldRenderContext context)
    {
        if (this.getPovMode() != CAMERA_MODE_ORBIT || !BBSSettings.editorOrbitCenterMarker.get())
        {
            return;
        }

        Vector3d center = this.orbit.getOrbitCenter(this.getCurrentTransition());

        if (center == null)
        {
            return;
        }

        net.minecraft.client.render.Camera camera = context.camera();
        double x = center.x - camera.getPos().x;
        double y = center.y - camera.getPos().y;
        double z = center.z - camera.getPos().z;
        float distanceScale = BBSSettings.getAxesDistanceScale((float) Math.sqrt(x * x + y * y + z * z));
        MatrixStack stack = context.matrixStack();

        stack.push();
        stack.translate(x, y, z);
        stack.scale(distanceScale, distanceScale, distanceScale);
        Draw.coolerAxes(stack, 0.12F, 0.007F);
        stack.pop();

        RenderSystem.enableDepthTest();
    }

    private float getCurrentTransition()
    {
        UIContext context = this.getContext();

        return context == null ? 0F : context.getTransition();
    }

    public Pair<String, TransformSpace> getBone()
    {
        UIKeyframeEditor keyframeEditor = this.panel.replayEditor.keyframeEditor;

        return keyframeEditor != null ? keyframeEditor.getBone() : null;
    }

    /**
     * Whether the preview gizmo is actually drawn right now — the same gate the
     * renderer uses ({@link BaseFilmController#render}): axes enabled, not
     * recording, and a bone selected. The gizmo interaction must honour it, or
     * its trackball sphere keeps grabbing clicks (and blocking actor markers)
     * after a keyframe is deselected and nothing is rendered.
     */
    private boolean canShowGizmo()
    {
        return UIBaseMenu.renderAxes && (!this.isRecording() || this.canUseLivePlaybackGizmo()) && (this.getBone() != null || this.getFirstPersonHandGizmoHand() != null);
    }

    private boolean canShowFirstPersonHandGizmo()
    {
        return UIBaseMenu.renderAxes && (!this.isRecording() || this.canUseLivePlaybackGizmo()) && this.getFirstPersonHandGizmoHand() != null;
    }

    private boolean canUseLivePlaybackGizmo()
    {
        if (!this.panel.isRunning() || this.panel.replayEditor == null || !this.panel.replayEditor.isVisible())
        {
            return false;
        }

        UIPropTransform transform = UIReplaysEditorUtils.getEditableTransform(this.panel.replayEditor.keyframeEditor);

        return transform instanceof UIKeyframePropTransform;
    }

    public Hand getFirstPersonHandGizmoHand()
    {
        if (this.getPovMode() != CAMERA_MODE_HANDS_ON_FIRST_PERSON || this.panel.replayEditor == null)
        {
            return null;
        }

        UIKeyframeEditor keyframeEditor = this.panel.replayEditor.keyframeEditor;

        if (keyframeEditor == null)
        {
            return null;
        }

        UIKeyframeFactory<?> editor = keyframeEditor.editor;

        if (!(editor instanceof UITransformKeyframeFactory))
        {
            return null;
        }

        UIKeyframeSheet sheet = keyframeEditor.getSheet(editor.getKeyframe());

        if (sheet == null)
        {
            return null;
        }

        if (ReplayKeyframes.FIRST_PERSON_MAIN_HAND.equals(sheet.id))
        {
            return Hand.MAIN_HAND;
        }

        if (ReplayKeyframes.FIRST_PERSON_OFF_HAND.equals(sheet.id))
        {
            return Hand.OFF_HAND;
        }

        return null;
    }

    public Matrix4f getFirstPersonHandGizmoMatrix(UIPropTransform transformEditor)
    {
        return this.getFirstPersonHandGizmoMatrix(transformEditor, false);
    }

    public Matrix4f getFirstPersonHandGizmoMatrix(UIPropTransform transformEditor, boolean fullMatrix)
    {
        Hand hand = this.getFirstPersonHandGizmoHand();

        if (hand == null || transformEditor == null || transformEditor.getTransform() == null)
        {
            return null;
        }

        Transform transform = transformEditor.getTransform();
        Matrix4f matrix = FirstPersonReplayHands.getHandAnchorMatrix(hand);

        if (fullMatrix)
        {
            return MatrixStackUtils.stripScale(matrix.mul(transform.createMatrix()));
        }

        matrix.translate(transform.translate);

        if (transformEditor.getSpace() == TransformSpace.WORLD)
        {
            return new Matrix4f().translation(matrix.getTranslation(new Vector3f()));
        }

        if (transformEditor.getSpace() == TransformSpace.LOCAL)
        {
            matrix = MatrixStackUtils.stripScale(new Matrix4f(FirstPersonReplayHands.getHandAnchorMatrix(hand)).mul(transform.createMatrix()));
        }

        return matrix;
    }

    private void renderFirstPersonHandGizmo(WorldRenderContext context, StencilMap stencilMap)
    {
        Hand hand = this.getFirstPersonHandGizmoHand();

        if (hand == null)
        {
            return;
        }

        UIPropTransform transformEditor = UIReplaysEditorUtils.getEditableTransform(this.panel.replayEditor.keyframeEditor);

        if (transformEditor == null || transformEditor.getTransform() == null)
        {
            return;
        }

        Matrix4f matrix = this.getFirstPersonHandGizmoMatrix(transformEditor);

        if (matrix == null)
        {
            return;
        }

        MatrixStack stack = context.matrixStack();

        RenderSystem.disableDepthTest();
        stack.push();
        stack.loadIdentity();
        MatrixStackUtils.multiply(stack, matrix);

        if (stencilMap == null)
        {
            Gizmo.INSTANCE.render(stack);
        }
        else
        {
            Gizmo.INSTANCE.renderStencil(stack, stencilMap);
        }

        stack.pop();
        RenderSystem.enableDepthTest();
    }

    private void renderStencil(WorldRenderContext renderContext, UIContext context, boolean altPressed)
    {
        Area viewport = this.panel.preview.getViewport();

        if (!viewport.isInside(context) || this.controlled != null)
        {
            this.stencil.clearPicking();

            return;
        }

        IEntity entity = this.getCurrentEntity();

        if (!altPressed && this.canShowFirstPersonHandGizmo())
        {
            this.ensureStencilFramebuffer();

            Texture mainTexture = this.stencil.getFramebuffer().getMainTexture();

            this.stencilMap.setup();
            this.stencil.apply();
            this.renderFirstPersonHandGizmo(renderContext, this.stencilMap);

            int x = (int) ((context.mouseX - viewport.x) / (float) viewport.w * mainTexture.width);
            int y = (int) ((1F - (context.mouseY - viewport.y) / (float) viewport.h) * mainTexture.height);

            this.stencil.pick(x, y);
            this.stencil.unbind(this.stencilMap);

            MinecraftClient.getInstance().getFramebuffer().beginWrite(true);

            return;
        }

        if ((entity == null || (this.isCurrentReplayFirstPerson() && entity == this.getCurrentEntity())) && !altPressed)
        {
            return;
        }

        this.ensureStencilFramebuffer();

        boolean isPlaying = this.isPlaying();
        Texture mainTexture = this.stencil.getFramebuffer().getMainTexture();

        this.stencilMap.setup();
        this.stencil.apply();

        if (altPressed)
        {
            List<Replay> replays = this.panel.getData().replays.getList();
            int selectedReplayIndex = this.getCurrentReplayIndex();
            Pair<String, TransformSpace> bone = this.getBone();

            for (Map.Entry<Integer, IEntity> entry : this.getEntities().entrySet())
            {
                Replay replay = CollectionUtils.getSafe(replays, entry.getKey());

                if (replay == null)
                {
                    continue;
                }

                FilmControllerContext filmContext = FilmControllerContext.instance
                    .setup(this.getEntities(), entry.getValue(), replay, renderContext)
                    .transition(isPlaying ? renderContext.tickDelta() : 0)
                    .stencil(this.stencilMap)
                    .relative(replay.relative.get());

                if (entry.getKey() == selectedReplayIndex)
                {
                    this.stencilMap.objectIndex = replays.size() + REPLAY_STENCIL_OFFSET;
                    this.stencilMap.setIncrement(true);

                    filmContext.bone(bone == null ? null : bone.a, bone == null ? TransformSpace.PARENT : bone.b);
                }
                else
                {
                    this.stencilMap.objectIndex = entry.getKey() + REPLAY_STENCIL_OFFSET;
                    this.stencilMap.setIncrement(false);
                }

                BaseFilmController.renderEntity(filmContext);
            }
        }
        else
        {
            Replay replay = this.panel.replayEditor.getReplay();
            Pair<String, TransformSpace> bone = this.getBone();

            this.stencilMap.setIncrement(true);

            BaseFilmController.renderEntity(FilmControllerContext.instance
                .setup(this.getEntities(), entity, replay, renderContext)
                .transition(isPlaying ? renderContext.tickDelta() : 0)
                .stencil(this.stencilMap)
                .relative(replay.relative.get())
                .bone(bone == null ? null : bone.a, bone == null ? TransformSpace.PARENT : bone.b));
        }

        int x = (int) ((context.mouseX - viewport.x) / (float) viewport.w * mainTexture.width);
        int y = (int) ((1F - (context.mouseY - viewport.y) / (float) viewport.h) * mainTexture.height);

        this.stencil.pick(x, y);
        this.stencil.unbind(this.stencilMap);

        MinecraftClient.getInstance().getFramebuffer().beginWrite(true);
    }

    private void ensureStencilFramebuffer()
    {
        this.stencil.setup(Link.bbs("stencil_film"));

        Texture mainTexture = this.stencil.getFramebuffer().getMainTexture();
        int w = BBSRendering.getVideoWidth();
        int h = BBSRendering.getVideoHeight();

        if (mainTexture.width != w || mainTexture.height != h)
        {
            this.stencil.resizeGUI(w, h);
        }
    }
}
