package mchorse.bbs_mod.ui.film;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.actions.types.crowd.CrowdBehaviorActionClip;
import mchorse.bbs_mod.actions.types.crowd.CrowdSpawnActionClip;
import mchorse.bbs_mod.actions.types.crowd.CrowdUtils;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.clips.modifiers.TranslateClip;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.renderer.MorphRenderer;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayCategoryGroup;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.ui.EditorLayoutNode;
import mchorse.bbs_mod.settings.values.ui.ValueEditorLayout;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.IFlightSupported;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.DataTab;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.UIDataTabs;
import mchorse.bbs_mod.ui.dashboard.utils.IUIOrbitKeysHandler;
import mchorse.bbs_mod.ui.film.audio.UIAudioRecorder;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.utils.UIFilmUndoHandler;
import mchorse.bbs_mod.ui.film.utils.undo.UIUndoHistoryOverlay;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UINumberOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.presets.PresetManager;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Vectors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.undo.IUndo;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import org.joml.Matrix4f;
import org.joml.Vector2i;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import mchorse.bbs_mod.ui.framework.background.UIOrbBackground;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import java.util.Set;
import java.util.function.Supplier;

public class UIFilmPanel extends UIDataDashboardPanel<Film> implements IFlightSupported, IUIOrbitKeysHandler, ICursor
{
    private static final int PREVIEW_MODE_EXPORT = 0;
    private static final int PREVIEW_MODE_CUSTOM = 1;
    private static final int PREVIEW_MODE_AUTO = 2;

    private static final Logger LOGGER = LogUtils.getLogger();

    private RunnerCameraController runner;
    private boolean lastRunning;
    private final Position position = new Position(0, 0, 0, 0, 0);
    private final Position lastPosition = new Position(0, 0, 0, 0, 0);

    public UIFilmSelectionPanel selectionPanel;

    public UIElement main;
    public UIElement editArea;
    private final List<UIDraggable> splitterHandles = new ArrayList<>();
    private final List<EditorLayoutNode.SplitterHandleInfo> splitterHandleInfos = new ArrayList<>();
    public UIFilmRecorder recorder;
    public UIFilmPreview preview;

    public UIIcon duplicateFilm;
    public UIIcon advancedCopyFilm;

    /* Main editors */
    public UIClipsPanel cameraEditor;
    public UIReplaysEditor replayEditor;
    public UIClipsPanel actionEditor;

    /* Icon bar buttons */
    public UIIcon openFilmMenu;
    public UIIcon openCameraEditor;
    public UIIcon openReplayEditor;
    public UIIcon openActionEditor;
    public UIIcon openProductionNotes;
    public UIIcon lockLayoutButton;
    public UIIcon layoutPresetsButton;

    /** When true, docking and resizing are disabled; drag handles and their top offset are hidden. */
    private boolean layoutLocked = true;

    private UICopyPasteController layoutPresetsController;

    private Camera camera = new Camera();
    private boolean entered;
    public boolean playerToCamera;

    /* Entity control */
    private UIFilmController controller = new UIFilmController(this);
    private UIFilmUndoHandler undoHandler;

    public final Matrix4f lastView = new Matrix4f();
    public final Matrix4f lastProjection = new Matrix4f();

    private Timer flightEditTime = new Timer(100);
    private long lastTime;
    private double timeSpentActiveAccumulator;
    private final FilmEditorUserActivity filmUserActivity = new FilmEditorUserActivity();

    private List<UIElement> panels = new ArrayList<>();
    private UIElement secretPlay;

    private boolean newFilm;
    private double timelineXMin = Double.NaN;
    private double timelineXMax = Double.NaN;
    private FilmQueueExporter queueExporter;

    /* Docking: layout panels and drag-to-swap/split */
    private final Map<String, UIElement> panelById = new LinkedHashMap<>();
    private final Map<String, UIDraggable> dragHandlesById = new LinkedHashMap<>();
    private static final float DRAG_HANDLE_HEIGHT_NORM = 0.02F;
    private static final float DRAG_HANDLE_TOP_OFFSET_NORM = 0.01F;
    private static final int SPLITTER_HANDLE_PX = 6;
    private static final int DROP_ZONE_CENTER = -1;
    private static final float DROP_EDGE_MARGIN = 0.2F;
    private static final int EDITOR_MIN_SIZE_FOR_PX_HANDLES = 10;
    private static final int DOCK_STACK_TABS_HEIGHT_PX = 20;
    private static final String PANEL_MAIN_ID = "main";
    private static final String PANEL_PREVIEW_ID = "preview";
    private static final String PANEL_EDIT_AREA_ID = "editArea";
    private static final String PANEL_REPLAYS_LIST_ID = "replaysList";
    private static final String PANEL_REPLAY_PROPS_ID = "replayProps";

    /* Inset (px) applied to every docked menu panel so the five panels read as
     * distinct rounded cards with a gap between them, framed by a rounded
     * outline. The frosted fill that goes inside these borders is a later
     * pass; here we just establish the borders and fit content within them. */
    private static final int PANEL_GAP = 4;
    private static final int PANEL_BOX_RADIUS = 10;
    /** Top offset (px) for parameters panels when layout is unlocked (space for drag icon). Used for lock button size too. */
    public static final int EDIT_PANEL_TOP_OFFSET_PX = 20;
    private static final int FILM_TOP_BAR_BUTTON_SIZE = UIDataTabs.TABS_HEIGHT_PX;
    private static final int FILM_TOP_BAR_SEPARATOR_WIDTH = 8;
    private static final int FILM_TOP_BAR_ACTIONS_WIDTH = FILM_TOP_BAR_BUTTON_SIZE * 5 + FILM_TOP_BAR_SEPARATOR_WIDTH;
    private final List<UIDockStackTabs> dockStackTabs = new ArrayList<>();
    private final Map<String, DockStackInfo> dockStackByPanelId = new HashMap<>();
    private UIElement selectedMainEditorPanel;
    private UIElement topBarActions;
    private UIElement topBarSeparator;

    private String draggingPanelId;
    private String dropTargetPanelId;
    private int dropTargetZone = DROP_ZONE_CENTER;

    private static class DockStackInfo
    {
        public final List<String> panelIds;
        public final String activePanelId;
        public final float x;
        public final float y;
        public final float w;
        public final float h;

        public DockStackInfo(List<String> panelIds, String activePanelId, float x, float y, float w, float h)
        {
            this.panelIds = panelIds;
            this.activePanelId = activePanelId;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        public boolean isStacked()
        {
            return this.panelIds.size() > 1;
        }

        public String getAnchorPanelId()
        {
            return this.panelIds.isEmpty() ? "" : this.panelIds.get(0);
        }
    }

    private static class UIDockStackTabs extends UIElement
    {
        private final UIFilmPanel panel;
        private String anchorPanelId;
        private final List<String> panelIds = new ArrayList<>();
        private String activePanelId;

        public UIDockStackTabs(UIFilmPanel panel)
        {
            this.panel = panel;
        }

        public void configure(DockStackInfo info)
        {
            this.anchorPanelId = info.getAnchorPanelId();
            this.panelIds.clear();
            this.panelIds.addAll(info.panelIds);
            this.activePanelId = info.activePanelId;
            this.setVisible(info.isStacked());
        }

        public boolean matches(DockStackInfo info)
        {
            return this.anchorPanelId.equals(info.getAnchorPanelId()) && this.panelIds.equals(info.panelIds);
        }

        @Override
        public boolean subMouseClicked(UIContext context)
        {
            if (!this.isVisible() || context.mouseButton != 0 || !this.area.isInside(context) || this.panelIds.isEmpty())
            {
                return super.subMouseClicked(context);
            }

            int index = this.getTabIndex(context.mouseX);

            if (index >= 0 && index < this.panelIds.size())
            {
                this.panel.activateDockStackTab(this.anchorPanelId, this.panelIds.get(index));

                return true;
            }

            return super.subMouseClicked(context);
        }

        @Override
        public void render(UIContext context)
        {
            if (!this.isVisible() || this.panelIds.isEmpty())
            {
                return;
            }

            int tabSize = this.getTabSize();
            int hovered = this.area.isInside(context.mouseX, context.mouseY) ? this.getTabIndex(context.mouseX) : -1;
            int y = this.area.y;
            int ey = this.area.ey();

            /* Match the pitch-black ruler band from the timeline so the chrome reads as one bar */
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0xff050505);

            for (int i = 0; i < this.panelIds.size(); i++)
            {
                int x = this.area.x + i * tabSize;

                if (x >= this.area.ex())
                {
                    break;
                }

                int ex = Math.min(this.area.ex(), x + tabSize);
                String panelId = this.panelIds.get(i);
                boolean active = panelId.equals(this.activePanelId);
                boolean hover = i == hovered;
                Icon icon = this.panel.getDockPanelIcon(panelId);
                int iconColor = active ? Colors.WHITE : (hover ? Colors.LIGHTEST_GRAY : Colors.mulRGB(Colors.WHITE, 0.75F));

                if (active)
                {
                    int color = BBSSettings.primaryColor.get();

                    context.batcher.box(x, ey - 2, ex, ey, Colors.A100 | color);
                    context.batcher.gradientVBox(x, y, ex, ey - 2, color, Colors.A75 | color);
                }

                context.batcher.icon(icon, iconColor, (x + ex) / 2, (y + ey) / 2, 0.5F, 0.5F);
            }

            super.render(context);
        }

        private int getTabSize()
        {
            return Math.max(1, this.area.h);
        }

        private int getTabIndex(int mouseX)
        {
            int index = (mouseX - this.area.x) / this.getTabSize();

            if (index < 0 || index >= this.panelIds.size())
            {
                return -1;
            }

            return index;
        }

        public String getPanelIdAt(int mouseX)
        {
            if (this.panelIds.isEmpty())
            {
                return this.anchorPanelId;
            }

            int index = this.getTabIndex(mouseX);

            if (index < 0)
            {
                return null;
            }

            return this.panelIds.get(index);
        }
    }

    /**
     * Initialize the camera editor with a camera profile.
     */
    public UIFilmPanel(UIDashboard dashboard)
    {
        super(dashboard);
        this.enableTabs();
        this.playerToCamera = BBSSettings.editorPlayerFollowsCamera.get();

        this.runner = new RunnerCameraController(this, (playing) ->
        {
            this.notifyServer(playing ? ActionState.PLAY : ActionState.PAUSE);
        });
        this.runner.getContext().captureSnapshots();

        this.recorder = new UIFilmRecorder(this);

        this.main = new UIElement();
        this.editArea = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                this.area.render(context.batcher, BBSSettings.editorBackgroundColor());
                super.render(context);
            }
        };
        this.preview = new UIFilmPreview(this);
        this.panelById.put(PANEL_MAIN_ID, this.main);
        this.panelById.put(PANEL_PREVIEW_ID, this.preview);
        this.panelById.put(PANEL_EDIT_AREA_ID, this.editArea);

        /* Editors */
        this.cameraEditor = new UIClipsPanel(this, BBSMod.getFactoryCameraClips()).target(this.editArea);
        this.cameraEditor.full(this.main);

        this.cameraEditor.clips.context((menu) ->
        {
            UIAudioRecorder.addOption(this, menu);
        });

        this.replayEditor = new UIReplaysEditor(this);
        this.replayEditor.full(this.main).setVisible(false);
        this.actionEditor = new UIClipsPanel(this, BBSMod.getFactoryActionClips()).target(this.editArea);
        this.actionEditor.setVisible(false);
        this.replayEditor.attachActionTimeline(this.actionEditor);

        this.panelById.put(PANEL_REPLAYS_LIST_ID, this.replayEditor.replaysList);
        this.panelById.put(PANEL_REPLAY_PROPS_ID, this.replayEditor.replayProperties);
        this.selectedMainEditorPanel = this.cameraEditor;

        /* Icon bar buttons */
        this.openFilmMenu = new UIIcon(Icons.MORE, (b) ->
        {
            this.getContext().replaceContextMenu(this::fillFilmContextMenu);
        });
        this.openFilmMenu.tooltip(UIKeys.FILM_OPTIONS, Direction.BOTTOM);
        this.openCameraEditor = new UIIcon(Icons.FRUSTUM, (b) -> this.showPanel(this.cameraEditor));
        this.openCameraEditor.tooltip(UIKeys.FILM_OPEN_CAMERA_EDITOR, Direction.BOTTOM);
        this.openReplayEditor = new UIIcon(Icons.SCENE, (b) -> this.showPanel(this.replayEditor));
        this.openReplayEditor.tooltip(UIKeys.FILM_OPEN_REPLAY_EDITOR, Direction.BOTTOM);
        this.openActionEditor = new UIIcon(Icons.ACTION, (b) -> this.showPanel(this.replayEditor));
        this.openActionEditor.tooltip(UIKeys.FILM_OPEN_ACTION_EDITOR, Direction.BOTTOM);
        this.openProductionNotes = new UIIcon(Icons.FILE, (b) -> this.openProductionNotes());
        this.openProductionNotes.tooltip(IKey.constant("BBS Production Notes"), Direction.BOTTOM);
        this.lockLayoutButton = new UIIcon(() -> this.layoutLocked ? Icons.LOCKED : Icons.UNLOCKED, (b) -> this.toggleLayoutLock());
        this.updateLockButtonTooltip();

        this.layoutPresetsController = new UICopyPasteController(PresetManager.LAYOUTS, "_CopyFilmLayout")
            .supplier(this::getFilmLayoutPresetData)
            .consumer(this::applyFilmLayoutFromPreset);
        this.layoutPresetsButton = new UIIcon(Icons.LAYOUT, (b) ->
        {
            UIContext ctx = this.getContext();
            this.layoutPresetsController.openPresets(ctx, ctx.mouseX, ctx.mouseY);
        });
        this.layoutPresetsButton.context((menu) -> menu.action(Icons.REFRESH, UIKeys.FILM_LAYOUT_RESET, this::resetFilmLayout));
        this.layoutPresetsButton.tooltip(UIKeys.FILM_LAYOUT_PRESETS, Direction.BOTTOM);

        /* Setup elements */
        this.iconBar.remove(this.openOverlay);
        this.iconBar.remove(this.saveIcon);

        this.topBarActions = new UIElement();
        this.topBarActions.relative(this.tabBar).x(1F, -FILM_TOP_BAR_ACTIONS_WIDTH).w(FILM_TOP_BAR_ACTIONS_WIDTH).h(UIDataTabs.TABS_HEIGHT_PX).row(0).resize();
        this.openOverlay.wh(FILM_TOP_BAR_BUTTON_SIZE, FILM_TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.FILM_TITLE, Direction.BOTTOM);
        this.saveIcon.wh(FILM_TOP_BAR_BUTTON_SIZE, FILM_TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.GENERAL_SAVE, Direction.BOTTOM);
        this.openCameraEditor.wh(FILM_TOP_BAR_BUTTON_SIZE, FILM_TOP_BAR_BUTTON_SIZE);
        this.openReplayEditor.wh(FILM_TOP_BAR_BUTTON_SIZE, FILM_TOP_BAR_BUTTON_SIZE);
        this.openFilmMenu.wh(FILM_TOP_BAR_BUTTON_SIZE, FILM_TOP_BAR_BUTTON_SIZE);
        this.topBarSeparator = new UIElement();
        this.topBarSeparator.wh(FILM_TOP_BAR_SEPARATOR_WIDTH, UIDataTabs.TABS_HEIGHT_PX);
        this.topBarActions.add(new UIRenderable(this::renderTopBarActions), this.openOverlay, this.saveIcon, this.openCameraEditor, this.openReplayEditor, this.topBarSeparator, this.openFilmMenu);
        this.tabBar.add(this.topBarActions);

        this.editor.add(new UIRenderable(this::renderPanelSurfaces), this.main, new UIRenderable(this::renderPanelBorders), new UIRenderable(this::renderIcons), new UIRenderable(this::renderDropZoneHighlight));
        for (String id : this.panelById.keySet())
        {
            UIDraggable handle = this.createPanelDragHandle(id);
            this.dragHandlesById.put(id, handle);
            this.editor.add(handle);
        }
        this.main.add(this.editArea, this.cameraEditor, this.replayEditor, this.preview, this.replayEditor.replaysList, this.replayEditor.replayProperties);
        this.add(this.controller);
        this.overlay.namesList.setFileIcon(Icons.FILM);

        /* Register keybinds */
        IKey modes = UIKeys.CAMERA_EDITOR_KEYS_MODES_TITLE;
        IKey editor = UIKeys.CAMERA_EDITOR_KEYS_EDITOR_TITLE;
        IKey looping = UIKeys.CAMERA_EDITOR_KEYS_LOOPING_TITLE;
        Supplier<Boolean> active = () -> !this.isFlying();

        this.keys().register(Keys.PLAUSE, this::togglePlayback).active(active).category(editor);
        this.keys().register(Keys.NEXT_CLIP, () -> this.setCursor(this.data.camera.findNextTick(this.getCursor()))).active(active).category(editor);
        this.keys().register(Keys.PREV_CLIP, () -> this.setCursor(this.data.camera.findPreviousTick(this.getCursor()))).active(active).category(editor);
        this.keys().register(Keys.NEXT, () -> this.setCursor(this.getCursor() + 1)).active(active).category(editor);
        this.keys().register(Keys.PREV, () -> this.setCursor(this.getCursor() - 1)).active(active).category(editor);
        this.keys().register(Keys.UNDO, this::undo).category(editor);
        this.keys().register(Keys.REDO, this::redo).category(editor);
        this.keys().register(Keys.FLIGHT, this::toggleFlight).active(() -> this.data != null).category(modes);
        this.keys().register(Keys.LOOPING, () ->
        {
            BBSSettings.editorLoop.set(!BBSSettings.editorLoop.get());
            this.getContext().notifyInfo(UIKeys.CAMERA_EDITOR_KEYS_LOOPING_TOGGLE_NOTIFICATION);
        }).active(active).category(looping);
        this.keys().register(Keys.LOOPING_SET_MIN, () -> this.cameraEditor.clips.setLoopMin()).active(active).category(looping);
        this.keys().register(Keys.LOOPING_SET_MAX, () -> this.cameraEditor.clips.setLoopMax()).active(active).category(looping);
        this.keys().register(Keys.JUMP_FORWARD, () -> this.setCursor(this.getCursor() + BBSSettings.editorJump.get())).active(active).category(editor);
        this.keys().register(Keys.JUMP_BACKWARD, () -> this.setCursor(this.getCursor() - BBSSettings.editorJump.get())).active(active).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_CYCLE_EDITORS, () ->
        {
            this.showPanel(MathUtils.cycler(this.getPanelIndex() + (Window.isShiftPressed() ? -1 : 1), this.panels));
            UIUtils.playClick();
        }).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_NEXT_DOCK_TAB, () ->
        {
            if (this.cycleDockStackTab(1))
            {
                UIUtils.playClick();
            }
        }).active(active).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_PREV_DOCK_TAB, () ->
        {
            if (this.cycleDockStackTab(-1))
            {
                UIUtils.playClick();
            }
        }).active(active).category(editor);

        this.selectionPanel = new UIFilmSelectionPanel(this);

        this.fill(null);

        this.setupEditorFlex(false);
        this.flightEditTime.mark();

        this.panels.add(this.cameraEditor);
        this.panels.add(this.replayEditor);

        this.secretPlay = new UIElement();
        this.secretPlay.keys().register(Keys.PLAUSE, this::togglePlayback).active(() -> !this.isFlying() && !this.canBeSeen() && this.data != null).category(editor);

        this.setUndoId("film_panel");
        this.cameraEditor.setUndoId("camera_editor");
        this.replayEditor.setUndoId("replay_editor");
        this.actionEditor.setUndoId("action_editor");

        UIElement element = new UIElement()
        {
            @Override
            protected boolean subMouseScrolled(UIContext context)
            {
                if (Window.isCtrlPressed() && !UIFilmPanel.this.isFlying())
                {
                    int magnitude = Window.isShiftPressed() ? BBSSettings.editorJump.get() : 1;
                    int newCursor = UIFilmPanel.this.getCursor() + (int) Math.copySign(magnitude, context.mouseWheel);

                    UIFilmPanel.this.setCursor(newCursor);

                    return true;
                }

                return super.subMouseScrolled(context);
            }
        };

        this.add(element);
        this.add(new UIFilmPanelUndoKeys(this).full(this));

        IValueListener refreshPreviewOnVideoResolution = (v, f) ->
        {
            if (this.isVisible()) this.applyPreviewSizeToBBS();
        };
        BBSSettings.videoSettings.width.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.videoSettings.height.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewSizeMode.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewCustomWidth.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewCustomHeight.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewResolutionScale.postCallback(refreshPreviewOnVideoResolution);

        this.selectionPanel.relative(this).y(UIDataTabs.TABS_HEIGHT_PX).wTo(this.iconBar.area).h(1F, -UIDataTabs.TABS_HEIGHT_PX);
        this.add(this.selectionPanel);
    }

    public boolean isLayoutLocked()
    {
        return this.layoutLocked;
    }

    /**
     * Grow / shrink the docked panel currently under the mouse by ~10% per
     * step. Only fires when the layout is unlocked — that's the same
     * affordance the user already uses to drag the splitters by hand. When
     * the user holds Ctrl+= / Ctrl+- with their cursor parked over a panel
     * we walk the splitter tree from root, find every splitter that bounds
     * the hovered panel, and nudge its ratio toward the half that contains
     * the panel. Each splitter on the path moves a little — the cumulative
     * effect is "the hovered panel got bigger" without ever touching the
     * global UI scale or any of the panel's neighbours that are off-path.
     *
     * <p>Returns {@code true} when at least one splitter changed, so the
     * caller knows to skip the global UI-scale path (we don't want a single
     * Ctrl+= press to both resize the panel <em>and</em> scale the whole
     * window). When the layout is locked, or the mouse isn't over a docked
     * panel, returns {@code false} and the global behaviour takes over.
     *
     * <p>Ratio adjustment uses a small {@code factor} per splitter (1.10 up
     * / 1/1.10 down), clamped to the splitter's own 0.05..0.95 window so
     * neighbours can never collapse to a sliver. The choice of nudging
     * <em>every</em> on-path splitter (not just the innermost) means deep
     * panels still see a meaningful resize — otherwise growing a leaf 10%
     * would barely move the visible edge when most of the tree above it
     * stays fixed.
     */
    public boolean adjustHoveredPanelSize(int delta)
    {
        if (this.layoutLocked || delta == 0)
        {
            return false;
        }

        UIContext ctx = this.getContext();

        if (ctx == null)
        {
            return false;
        }

        /* Find the most-specific (smallest-area) panel under the mouse —
         * panelById iteration order is insertion order, with the top-level
         * "main" container first. We want the leaf the user is actually
         * hovering, so pick the smallest matching area. */
        String hoveredId = null;
        int smallestArea = Integer.MAX_VALUE;

        for (Map.Entry<String, UIElement> entry : this.panelById.entrySet())
        {
            UIElement panel = entry.getValue();

            if (!panel.isVisible() || !panel.area.isInside(ctx.mouseX, ctx.mouseY))
            {
                continue;
            }

            int a = panel.area.w * panel.area.h;

            if (a < smallestArea)
            {
                smallestArea = a;
                hoveredId = entry.getKey();
            }
        }

        if (hoveredId == null)
        {
            return false;
        }

        ValueEditorLayout layoutSettings = BBSSettings.editorLayoutSettings;
        EditorLayoutNode root = layoutSettings.getFilmLayoutRoot();

        if (root == null)
        {
            return false;
        }

        float factor = delta > 0 ? 1.10F : (1F / 1.10F);
        boolean changed = nudgeSplittersTowardPanel(root, hoveredId, factor);

        if (changed)
        {
            /* Mark the value dirty so JSON-persisted ratios save, and rebuild
             * panel bounds + splitter handles from the new ratios. The
             * setupEditorFlex(true) fast-path covers exactly this case (same
             * splitter count, just different ratios). */
            layoutSettings.setFilmLayoutRoot(root);
            this.setupEditorFlex(true);
        }

        return changed;
    }

    /**
     * Tree-walk helper for {@link #adjustHoveredPanelSize(int)}.
     *
     * <p>For each splitter on the path from {@code node} down to the panel
     * with id {@code panelId}: if the panel sits in the {@code first} child,
     * grow first by raising the ratio; if it sits in {@code second}, grow
     * second by lowering the ratio. Off-path subtrees are untouched.
     *
     * <p>Returns whether <em>any</em> ratio actually moved — used by the
     * caller to gate the layout rebuild and the "consumed the keypress"
     * return value.
     */
    private static boolean nudgeSplittersTowardPanel(EditorLayoutNode node, String panelId, float factor)
    {
        if (!(node instanceof EditorLayoutNode.SplitterNode))
        {
            return false;
        }

        EditorLayoutNode.SplitterNode s = (EditorLayoutNode.SplitterNode) node;

        if (subtreeContainsPanel(s.getFirst(), panelId))
        {
            float oldRatio = s.getRatio();
            float newRatio = mchorse.bbs_mod.utils.MathUtils.clamp(oldRatio * factor, 0.05F, 0.95F);
            boolean moved = Math.abs(newRatio - oldRatio) > 1.0E-5F;

            if (moved)
            {
                s.setRatio(newRatio);
            }

            return nudgeSplittersTowardPanel(s.getFirst(), panelId, factor) || moved;
        }

        if (subtreeContainsPanel(s.getSecond(), panelId))
        {
            float oldRatio = s.getRatio();
            /* Symmetric formula: the second half's size is (1 - ratio). To
             * grow it by `factor`, we shrink (1 - ratio) by `1/factor` — i.e.
             * push the ratio toward 1 (away from second). Inverted vs first. */
            float newRatio = mchorse.bbs_mod.utils.MathUtils.clamp(1F - (1F - oldRatio) * factor, 0.05F, 0.95F);
            boolean moved = Math.abs(newRatio - oldRatio) > 1.0E-5F;

            if (moved)
            {
                s.setRatio(newRatio);
            }

            return nudgeSplittersTowardPanel(s.getSecond(), panelId, factor) || moved;
        }

        return false;
    }

    private static boolean subtreeContainsPanel(EditorLayoutNode node, String panelId)
    {
        if (node == null)
        {
            return false;
        }

        if (node instanceof EditorLayoutNode.PanelNode)
        {
            return ((EditorLayoutNode.PanelNode) node).getPanelId().equals(panelId);
        }

        if (node instanceof EditorLayoutNode.StackNode)
        {
            return ((EditorLayoutNode.StackNode) node).containsPanel(panelId);
        }

        if (node instanceof EditorLayoutNode.SplitterNode)
        {
            EditorLayoutNode.SplitterNode s = (EditorLayoutNode.SplitterNode) node;

            return subtreeContainsPanel(s.getFirst(), panelId) || subtreeContainsPanel(s.getSecond(), panelId);
        }

        return false;
    }

    /** Top offset (px) for parameters panels; 0 when layout locked. */
    public int getEditPanelTopOffsetPx()
    {
        return this.layoutLocked ? 0 : EDIT_PANEL_TOP_OFFSET_PX;
    }

    @Override
    protected int getSidebarWidthPx()
    {
        return 0;
    }

    @Override
    protected int getTabsRightInsetPx()
    {
        return FILM_TOP_BAR_ACTIONS_WIDTH;
    }

    @Override
    public IKey getNewTabLabel()
    {
        return UIKeys.FILM_TABS_NEW_TAB;
    }

    @Override
    public Icon getTabIcon(DataTab tab)
    {
        return tab != null && tab.dataId == null ? Icons.SEARCH : Icons.FILM;
    }

    public void renameFilmId(String from, String to)
    {
        if (from == null || to == null || from.equals(to))
        {
            return;
        }

        if (this.data != null && from.equals(this.data.getId()))
        {
            this.data.setId(to);
        }

        this.onDataRenamed(from, to);
    }

    public void renameFilmFolder(String fromPath, String name)
    {
        if (fromPath == null || name == null || name.trim().isEmpty())
        {
            return;
        }

        String oldPrefix = fromPath + "/";
        int slash = fromPath.lastIndexOf('/');
        String parentPath = slash >= 0 ? fromPath.substring(0, slash + 1) : "";
        String newPrefix = parentPath + name + "/";

        if (this.data != null)
        {
            String id = this.data.getId();

            if (id != null && id.startsWith(oldPrefix))
            {
                this.data.setId(newPrefix + id.substring(oldPrefix.length()));
            }
        }

        this.onDataFolderRenamed(fromPath, name);
    }

    public void deleteFilmIds(Set<String> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return;
        }

        for (String id : ids)
        {
            this.onDataRemoved(id);
        }

        this.updateTabVisibility();
    }

    public void deleteFilmFolders(Set<String> folderPaths)
    {
        if (folderPaths == null || folderPaths.isEmpty())
        {
            return;
        }

        for (String folder : folderPaths)
        {
            if (folder != null && !folder.isEmpty())
            {
                this.onDataFolderRemoved(folder);
            }
        }

        this.updateTabVisibility();
    }

    public void updateTabVisibility()
    {
        boolean hasFilm = this.hasFilmInCurrentTab();

        if (!hasFilm)
        {
            for (UIElement panel : this.panelById.values())
            {
                panel.setVisible(false);
            }
        }
        else
        {
            for (Map.Entry<String, UIElement> entry : this.panelById.entrySet())
            {
                boolean active = PANEL_MAIN_ID.equals(entry.getKey()) || this.isDockPanelActive(entry.getKey());

                entry.getValue().setVisible(active);
            }
        }

        this.updateMainEditorVisibility(hasFilm);

        for (Map.Entry<String, UIDraggable> entry : this.dragHandlesById.entrySet())
        {
            DockStackInfo stack = this.dockStackByPanelId.get(entry.getKey());
            boolean active = stack != null && entry.getKey().equals(stack.activePanelId);

            entry.getValue().setVisible(hasFilm && !this.layoutLocked && active);
        }

        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            tabs.setVisible(hasFilm);
        }

        this.selectionPanel.setVisible(!hasFilm);
    }

    private boolean hasFilmInCurrentTab()
    {
        DataTab tab = this.getCurrentDataTab();

        return tab != null && tab.dataId != null;
    }

    private boolean isDockPanelActive(String panelId)
    {
        DockStackInfo stack = this.dockStackByPanelId.get(panelId);

        return stack != null && panelId.equals(stack.activePanelId);
    }

    private boolean isMainPanelActive()
    {
        DockStackInfo mainStack = this.dockStackByPanelId.get(PANEL_MAIN_ID);

        return mainStack == null || PANEL_MAIN_ID.equals(mainStack.activePanelId);
    }

    private boolean isEditAreaPanelActive()
    {
        DockStackInfo editAreaStack = this.dockStackByPanelId.get(PANEL_EDIT_AREA_ID);

        return editAreaStack == null || PANEL_EDIT_AREA_ID.equals(editAreaStack.activePanelId);
    }

    private void updateMainEditorVisibility(boolean hasFilm)
    {
        UIElement selected = this.selectedMainEditorPanel == null ? this.cameraEditor : this.selectedMainEditorPanel;
        boolean mainActive = this.isMainPanelActive();
        boolean editAreaActive = this.isEditAreaPanelActive();
        boolean visible = hasFilm && (mainActive || editAreaActive);
        boolean cameraVisible = visible && selected == this.cameraEditor;
        boolean replayVisible = visible && selected == this.replayEditor;

        this.cameraEditor.setVisible(cameraVisible);
        this.replayEditor.setVisible(replayVisible);

        this.cameraEditor.setTimelineVisible(mainActive && cameraVisible);
        this.cameraEditor.setPropertiesVisible(editAreaActive && cameraVisible);

        /* The replay editor owns the action timeline toggle, matching BBS FS.
         * Action clips do not behave like a third main editor page. */
        this.replayEditor.setTimelineVisible(mainActive && replayVisible);
        this.replayEditor.setPropertiesVisible(editAreaActive && replayVisible);

        if (replayVisible)
        {
            this.replayEditor.refreshVisibleEditorState();
        }
    }

    private void toggleLayoutLock()
    {
        this.layoutLocked = !this.layoutLocked;
        this.clearPanelDragState();
        this.updateLockButtonTooltip();
        this.setupEditorFlex(true);
        this.refreshEditPanelOffsets();
    }

    private void updateLockButtonTooltip()
    {
        this.lockLayoutButton.tooltip(this.layoutLocked ? UIKeys.FILM_LAYOUT_UNLOCK : UIKeys.FILM_LAYOUT_LOCK, Direction.BOTTOM);
    }

    private Icon getDockPanelIcon(String panelId)
    {
        switch (panelId)
        {
            case PANEL_PREVIEW_ID: return Icons.VIDEO_CAMERA;
            case PANEL_EDIT_AREA_ID: return Icons.EDITOR;
            case PANEL_REPLAYS_LIST_ID: return Icons.LIST;
            case PANEL_REPLAY_PROPS_ID: return Icons.PROPERTIES;
            case PANEL_MAIN_ID: return Icons.FILM;
            default: return Icons.FILE;
        }
    }

    private void refreshEditPanelOffsets()
    {
        this.cameraEditor.refreshEditPanelOffset();
        this.actionEditor.refreshEditPanelOffset();
        this.replayEditor.refreshEditPanelOffset();
    }

    private void activateDockStackTab(String stackPanelId, String panelId)
    {
        if (stackPanelId == null || panelId == null)
        {
            return;
        }

        ValueEditorLayout layout = BBSSettings.editorLayoutSettings;
        EditorLayoutNode root = layout.getFilmLayoutRoot();
        EditorLayoutNode next = EditorLayoutNode.copyWithStackActivePanel(root, stackPanelId, panelId);

        if (next != root)
        {
            layout.setFilmLayoutRoot(next);
            this.setupEditorFlex(true);
        }
    }

    private boolean cycleDockStackTab(int offset)
    {
        if (offset == 0)
        {
            return false;
        }

        DockStackInfo stack = this.resolveDockStackForKeyboardCycle();

        if (stack == null || !stack.isStacked() || stack.panelIds.isEmpty())
        {
            return false;
        }

        int currentIndex = stack.panelIds.indexOf(stack.activePanelId);

        if (currentIndex < 0)
        {
            currentIndex = 0;
        }

        int size = stack.panelIds.size();
        int nextIndex = (currentIndex + offset) % size;

        if (nextIndex < 0)
        {
            nextIndex += size;
        }

        this.activateDockStackTab(stack.getAnchorPanelId(), stack.panelIds.get(nextIndex));

        return true;
    }

    private DockStackInfo resolveDockStackForKeyboardCycle()
    {
        UIContext context = this.getContext();

        if (context == null)
        {
            return null;
        }

        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            if (!tabs.isVisible() || !tabs.area.isInside(context.mouseX, context.mouseY))
            {
                continue;
            }

            DockStackInfo hoveredStack = this.dockStackByPanelId.get(tabs.anchorPanelId);

            if (hoveredStack != null && hoveredStack.isStacked())
            {
                return hoveredStack;
            }
        }

        for (Map.Entry<String, UIElement> entry : this.panelById.entrySet())
        {
            UIElement panel = entry.getValue();

            if (!panel.isVisible() || !panel.area.isInside(context.mouseX, context.mouseY))
            {
                continue;
            }

            DockStackInfo stack = this.dockStackByPanelId.get(entry.getKey());

            if (stack != null && stack.isStacked())
            {
                return stack;
            }
        }

        return null;
    }

    private MapType getFilmLayoutPresetData()
    {
        MapType data = new MapType();
        data.put("film_layout", BBSSettings.editorLayoutSettings.getFilmLayoutRoot().toData());
        return data;
    }

    private void applyFilmLayoutFromPreset(MapType data, int mouseX, int mouseY)
    {
        BaseType layoutData = data.get("film_layout");
        if (layoutData == null)
        {
            return;
        }
        EditorLayoutNode root = EditorLayoutNode.fromData(layoutData);
        if (root != null)
        {
            BBSSettings.editorLayoutSettings.setFilmLayoutRoot(root);
            this.setupEditorFlex(true);
        }
    }

    private void resetFilmLayout()
    {
        this.clearPanelDragState();
        BBSSettings.editorLayoutSettings.setFilmLayoutRoot(EditorLayoutNode.defaultFilmLayout());
        this.setupEditorFlex(true);
    }

    private void setupEditorFlex(boolean resize)
    {
        ValueEditorLayout layout = BBSSettings.editorLayoutSettings;
        EditorLayoutNode originalRoot = layout.getFilmLayoutRoot();
        EditorLayoutNode root = this.ensureFilmLayoutPanels(originalRoot);

        if (root != originalRoot)
        {
            layout.setFilmLayoutRoot(root);
        }

        List<EditorLayoutNode.SplitterNode> splitters = layout.getFilmSplitters();

        if (!this.layoutLocked && resize && splitters.size() == this.splitterHandles.size())
        {
            this.updateEditorFlexBoundsOnly(root);
            this.resize();
            this.resize();
            return;
        }

        List<DockStackInfo> stackInfos = new ArrayList<>();
        this.collectDockStacks(root, 0F, 0F, 1F, 1F, stackInfos);

        for (UIElement el : this.panelById.values())
        {
            el.resetFlex();
        }

        for (UIDraggable h : this.splitterHandles)
        {
            h.removeFromParent();
        }

        this.splitterHandles.clear();

        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            tabs.removeFromParent();
        }

        this.dockStackTabs.clear();
        this.dockStackByPanelId.clear();

        for (UIDraggable h : this.dragHandlesById.values())
        {
            h.resetFlex();
        }

        this.applyPanelBoundsFromStacks(stackInfos);
        this.rebuildDockStackTabs(stackInfos);

        if (this.layoutLocked)
        {
            for (UIDraggable h : this.dragHandlesById.values())
            {
                h.setVisible(false);
            }
        }
        else
        {
            this.splitterHandleInfos.clear();
            EditorLayoutNode.computeSplitterHandles(root, 0F, 0F, 1F, 1F, this.splitterHandleInfos);

            for (int i = 0; i < splitters.size(); i++)
            {
                final int index = i;
                UIDraggable handle = new UIDraggable((context) ->
                {
                    float ratio = this.getSplitterRatioFromMouse(index, context.mouseX, context.mouseY);
                    if (ratio >= 0F)
                    {
                        layout.setFilmSplitterRatio(index, ratio);
                        this.setupEditorFlex(true);
                    }
                });
                handle.hoverOnly().dragEnd(this::applyPreviewSizeToBBS);
                handle.reference(() -> this.getSplitterHandleReferencePosition(index, splitters));
                handle.rendering((context) -> this.renderSplitter(context, index));
                this.applySplitterHandleBounds(handle, this.splitterHandleInfos.get(index));
                this.splitterHandles.add(handle);
                IUIElement insertAfter = index == 0 ? this.main : this.splitterHandles.get(index - 1);
                this.editor.addAfter(insertAfter, handle);
            }

            this.applyDragHandleBoundsFromStacks(stackInfos);
        }

        this.updateTabVisibility();

        if (resize)
        {
            this.resize();
            this.resize();
        }
    }

    private EditorLayoutNode ensureFilmLayoutPanels(EditorLayoutNode root)
    {
        HashSet<String> ids = new HashSet<>();
        this.collectPanelIds(root, ids);

        boolean hasList = ids.contains(PANEL_REPLAYS_LIST_ID);
        boolean hasProps = ids.contains(PANEL_REPLAY_PROPS_ID);

        if (hasList && hasProps)
        {
            return root;
        }

        EditorLayoutNode out = root;

        if (!hasList)
        {
            out = EditorLayoutNode.copyWithInsertSplitAt(out, PANEL_EDIT_AREA_ID, PANEL_REPLAYS_LIST_ID, EditorLayoutNode.EDGE_BOTTOM);
        }

        if (!hasProps)
        {
            out = EditorLayoutNode.copyWithInsertSplitAt(out, PANEL_REPLAYS_LIST_ID, PANEL_REPLAY_PROPS_ID, EditorLayoutNode.EDGE_RIGHT);
        }

        return out;
    }

    private void collectPanelIds(EditorLayoutNode node, HashSet<String> out)
    {
        if (node instanceof EditorLayoutNode.PanelNode)
        {
            out.add(((EditorLayoutNode.PanelNode) node).getPanelId());
        }
        else if (node instanceof EditorLayoutNode.StackNode)
        {
            out.addAll(((EditorLayoutNode.StackNode) node).getPanelIds());
        }
        else if (node instanceof EditorLayoutNode.SplitterNode)
        {
            EditorLayoutNode.SplitterNode s = (EditorLayoutNode.SplitterNode) node;
            this.collectPanelIds(s.getFirst(), out);
            this.collectPanelIds(s.getSecond(), out);
        }
    }

    private void applySplitterHandleBounds(UIDraggable handle, EditorLayoutNode.SplitterHandleInfo info)
    {
        int ew = this.editor.area.w;
        int eh = this.editor.area.h;
        if (ew < EDITOR_MIN_SIZE_FOR_PX_HANDLES || eh < EDITOR_MIN_SIZE_FOR_PX_HANDLES)
        {
            /* Editor not laid out yet (e.g. first open); use normalized bounds so handles are visible. */
            handle.relative(this.editor).x(info.hx).y(info.hy).w(info.hw).h(info.hh);
            return;
        }
        if (info.horizontal)
        {
            float centerY = info.hy + info.hh * 0.5F;
            float hyNew = centerY - (SPLITTER_HANDLE_PX / (2F * eh));
            handle.relative(this.editor).x(info.hx).y(hyNew).w(info.hw).h(SPLITTER_HANDLE_PX);
        }
        else
        {
            float centerX = info.hx + info.hw * 0.5F;
            float hxNew = centerX - (SPLITTER_HANDLE_PX / (2F * ew));
            handle.relative(this.editor).x(hxNew).y(info.hy).w(SPLITTER_HANDLE_PX).h(info.hh);
        }
    }

    private void syncSplitterHandleBounds()
    {
        for (int i = 0; i < this.splitterHandles.size() && i < this.splitterHandleInfos.size(); i++)
        {
            this.applySplitterHandleBounds(this.splitterHandles.get(i), this.splitterHandleInfos.get(i));
        }
    }

    /** @return ratio in [0,1] or -1 if index invalid */
    private float getSplitterRatioFromMouse(int index, int mouseX, int mouseY)
    {
        if (index < 0 || index >= this.splitterHandleInfos.size())
        {
            return -1F;
        }
        EditorLayoutNode.SplitterHandleInfo info = this.splitterHandleInfos.get(index);
        int ex = this.editor.area.x;
        int ey = this.editor.area.y;
        int ew = Math.max(1, this.editor.area.w);
        int eh = Math.max(1, this.editor.area.h);
        float ratio = info.horizontal
            ? (mouseY - (ey + info.py * eh)) / (info.ph * eh)
            : (mouseX - (ex + info.px * ew)) / (info.pw * ew);
        return MathUtils.clamp(ratio, 0.05F, 0.95F);
    }

    private Vector2i getSplitterHandleReferencePosition(int index, List<EditorLayoutNode.SplitterNode> splitters)
    {
        if (index < 0 || index >= this.splitterHandleInfos.size() || index >= splitters.size())
        {
            return new Vector2i(this.editor.area.x, this.editor.area.y);
        }
        EditorLayoutNode.SplitterHandleInfo info = this.splitterHandleInfos.get(index);
        float r = splitters.get(index).getRatio();
        int ex = this.editor.area.x;
        int ey = this.editor.area.y;
        int ew = Math.max(1, this.editor.area.w);
        int eh = Math.max(1, this.editor.area.h);
        int hx = ex + (int) ((info.px + (info.horizontal ? info.pw * 0.5F : r * info.pw)) * ew);
        int hy = ey + (int) ((info.py + (info.horizontal ? r * info.ph : info.ph * 0.5F)) * eh);
        return new Vector2i(hx, hy);
    }

    private void collectDockStacks(EditorLayoutNode node, float x, float y, float w, float h, List<DockStackInfo> out)
    {
        if (node instanceof EditorLayoutNode.PanelNode)
        {
            String panelId = ((EditorLayoutNode.PanelNode) node).getPanelId();
            List<String> ids = new ArrayList<>();
            ids.add(panelId);
            out.add(new DockStackInfo(ids, panelId, x, y, w, h));

            return;
        }

        if (node instanceof EditorLayoutNode.StackNode)
        {
            EditorLayoutNode.StackNode stack = (EditorLayoutNode.StackNode) node;
            out.add(new DockStackInfo(new ArrayList<>(stack.getPanelIds()), stack.getActivePanelId(), x, y, w, h));

            return;
        }

        if (!(node instanceof EditorLayoutNode.SplitterNode))
        {
            return;
        }

        EditorLayoutNode.SplitterNode splitter = (EditorLayoutNode.SplitterNode) node;

        if (splitter.isHorizontal())
        {
            float h1 = h * splitter.getRatio();

            this.collectDockStacks(splitter.getFirst(), x, y, w, h1, out);
            this.collectDockStacks(splitter.getSecond(), x, y + h1, w, h - h1, out);
        }
        else
        {
            float w1 = w * splitter.getRatio();

            this.collectDockStacks(splitter.getFirst(), x, y, w1, h, out);
            this.collectDockStacks(splitter.getSecond(), x + w1, y, w - w1, h, out);
        }
    }

    private void applyPanelBoundsFromStacks(List<DockStackInfo> stackInfos)
    {
        this.dockStackByPanelId.clear();

        for (DockStackInfo info : stackInfos)
        {
            int topOffset = info.isStacked() ? DOCK_STACK_TABS_HEIGHT_PX : 0;

            for (String panelId : info.panelIds)
            {
                UIElement panel = this.panelById.get(panelId);

                if (panel == null)
                {
                    continue;
                }

                /* info.x/y/w/h are normalised (0..1) fractions of the editor,
                 * so the gap must go through the flex pixel-offset argument —
                 * adding it to the fraction would read as hundreds of percent. */
                panel.relative(this.editor).x(info.x, PANEL_GAP).y(info.y, topOffset + PANEL_GAP).w(info.w, -PANEL_GAP * 2).h(info.h, -topOffset - PANEL_GAP * 2);
                this.dockStackByPanelId.put(panelId, info);
            }
        }
    }

    private void rebuildDockStackTabs(List<DockStackInfo> stackInfos)
    {
        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            tabs.removeFromParent();
        }

        this.dockStackTabs.clear();

        for (DockStackInfo info : stackInfos)
        {
            if (!info.isStacked())
            {
                continue;
            }

            UIDockStackTabs tabs = new UIDockStackTabs(this);
            tabs.configure(info);
            tabs.relative(this.editor).x(info.x).y(info.y).w(info.w).h(DOCK_STACK_TABS_HEIGHT_PX);
            this.dockStackTabs.add(tabs);
            this.editor.add(tabs);
        }
    }

    /**
     * Fast path for layout bounds updates: avoid mutating editor children list
     * while rendering by only reconfiguring existing stack tabs.
     */
    private boolean updateDockStackTabsBoundsOnly(List<DockStackInfo> stackInfos)
    {
        List<DockStackInfo> stackedInfos = new ArrayList<>();

        for (DockStackInfo info : stackInfos)
        {
            if (info.isStacked())
            {
                stackedInfos.add(info);
            }
        }

        if (stackedInfos.size() != this.dockStackTabs.size())
        {
            return false;
        }

        for (int i = 0; i < stackedInfos.size(); i++)
        {
            UIDockStackTabs tabs = this.dockStackTabs.get(i);
            DockStackInfo info = stackedInfos.get(i);

            if (!tabs.matches(info))
            {
                return false;
            }
        }

        for (int i = 0; i < stackedInfos.size(); i++)
        {
            UIDockStackTabs tabs = this.dockStackTabs.get(i);
            DockStackInfo info = stackedInfos.get(i);

            tabs.configure(info);
            tabs.relative(this.editor).x(info.x).y(info.y).w(info.w).h(DOCK_STACK_TABS_HEIGHT_PX);
        }

        return true;
    }

    private void applyDragHandleBoundsFromStacks(List<DockStackInfo> stackInfos)
    {
        for (UIDraggable handle : this.dragHandlesById.values())
        {
            handle.setVisible(false);
        }

        int editorHeight = Math.max(1, this.editor.area.h);

        for (DockStackInfo info : stackInfos)
        {
            UIDraggable handle = this.dragHandlesById.get(info.activePanelId);

            if (handle == null)
            {
                continue;
            }

            float tabsOffset = info.isStacked() ? (float) DOCK_STACK_TABS_HEIGHT_PX / editorHeight : 0F;

            handle.relative(this.editor)
                .x(info.x)
                .y(info.y + tabsOffset + DRAG_HANDLE_TOP_OFFSET_NORM)
                .w(info.w)
                .h(DRAG_HANDLE_HEIGHT_NORM);
            handle.setVisible(!this.layoutLocked);
        }
    }

    private void updateEditorFlexBoundsOnly(EditorLayoutNode root)
    {
        List<DockStackInfo> stackInfos = new ArrayList<>();

        this.collectDockStacks(root, 0F, 0F, 1F, 1F, stackInfos);
        this.applyPanelBoundsFromStacks(stackInfos);

        if (!this.updateDockStackTabsBoundsOnly(stackInfos))
        {
            this.rebuildDockStackTabs(stackInfos);
        }

        this.splitterHandleInfos.clear();
        EditorLayoutNode.computeSplitterHandles(root, 0F, 0F, 1F, 1F, this.splitterHandleInfos);
        this.syncSplitterHandleBounds();
        this.applyDragHandleBoundsFromStacks(stackInfos);
        this.updateTabVisibility();
    }

    private void clearPanelDragState()
    {
        this.draggingPanelId = null;
        this.dropTargetPanelId = null;
        this.dropTargetZone = DROP_ZONE_CENTER;
    }

    private void applyPanelDropResult(String dragId, String targetId, int zone)
    {
        ValueEditorLayout layout = BBSSettings.editorLayoutSettings;
        EditorLayoutNode root = layout.getFilmLayoutRoot();
        EditorLayoutNode newRoot = zone == DROP_ZONE_CENTER
            ? EditorLayoutNode.copyWithInsertStackAt(root, targetId, dragId)
            : EditorLayoutNode.copyWithInsertSplitAt(root, targetId, dragId, zone);

        if (newRoot != null && newRoot != root)
        {
            layout.setFilmLayoutRoot(newRoot);
            this.setupEditorFlex(true);
        }
    }

    private UIDraggable createPanelDragHandle(String panelId)
    {
        UIDraggable handle = new UIDraggable((context) ->
        {
            if (this.draggingPanelId == null)
            {
                this.draggingPanelId = panelId;
            }
            this.dropTargetPanelId = null;
            this.dropTargetZone = DROP_ZONE_CENTER;

            for (UIDockStackTabs tabs : this.dockStackTabs)
            {
                if (tabs.isVisible() && tabs.area.isInside(context.mouseX, context.mouseY))
                {
                    String targetPanelId = tabs.getPanelIdAt(context.mouseX);

                    if (targetPanelId != null)
                    {
                        this.dropTargetPanelId = targetPanelId;
                        this.dropTargetZone = DROP_ZONE_CENTER;

                        return;
                    }

                    break;
                }
            }

            for (Map.Entry<String, UIElement> e : this.panelById.entrySet())
            {
                if (!e.getValue().isVisible())
                {
                    continue;
                }

                if (e.getValue().area.isInside(context.mouseX, context.mouseY))
                {
                    this.dropTargetPanelId = e.getKey();
                    this.dropTargetZone = this.computeDropZone(e.getValue().area, context.mouseX, context.mouseY);
                    break;
                }
            }
        });
        handle.dragEnd(() ->
        {
            if (this.draggingPanelId == null || this.dropTargetPanelId == null || this.draggingPanelId.equals(this.dropTargetPanelId))
            {
                this.clearPanelDragState();
                return;
            }
            this.applyPanelDropResult(this.draggingPanelId, this.dropTargetPanelId, this.dropTargetZone);
            this.clearPanelDragState();
        });
        handle.hoverOnly().rendering((context) -> this.renderPanelDragHandle(context, handle));
        return handle;
    }

    private void renderPanelDragHandle(UIContext context, UIDraggable handle)
    {
        boolean active = handle.area.isInside(context) || handle.isDragging();
        int color = active ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.6F);
        int cx = handle.area.mx();
        int cy = handle.area.y + handle.area.h / 2 + 4;
        context.batcher.icon(Icons.ALL_DIRECTIONS, color, cx, cy, 0.5F, 0.5F);
    }

    private int computeDropZone(Area area, int mouseX, int mouseY)
    {
        int ax = area.x;
        int ay = area.y;
        int aw = area.w;
        int ah = area.h;
        float nx = aw <= 0 ? 0.5F : (mouseX - ax) / (float) aw;
        float ny = ah <= 0 ? 0.5F : (mouseY - ay) / (float) ah;
        if (nx < DROP_EDGE_MARGIN)
        {
            return EditorLayoutNode.EDGE_LEFT;
        }
        if (nx > 1F - DROP_EDGE_MARGIN)
        {
            return EditorLayoutNode.EDGE_RIGHT;
        }
        if (ny < DROP_EDGE_MARGIN)
        {
            return EditorLayoutNode.EDGE_TOP;
        }
        if (ny > 1F - DROP_EDGE_MARGIN)
        {
            return EditorLayoutNode.EDGE_BOTTOM;
        }
        return DROP_ZONE_CENTER;
    }

    private void renderDropZoneHighlight(UIContext context)
    {
        if (this.layoutLocked || this.draggingPanelId == null || this.dropTargetPanelId == null)
        {
            return;
        }
        UIElement target = this.panelById.get(this.dropTargetPanelId);
        if (target == null)
        {
            return;
        }
        Area a = target.area;
        int border = BBSSettings.primaryColor(Colors.A50);
        int fill = BBSSettings.primaryColor(Colors.A25);
        if (this.dropTargetZone == DROP_ZONE_CENTER)
        {
            this.renderDropZoneRect(context, a, border, fill);
            return;
        }
        float m = DROP_EDGE_MARGIN;
        int strip = 2;
        switch (this.dropTargetZone)
        {
            case EditorLayoutNode.EDGE_LEFT:
                context.batcher.box(a.x, a.y, a.x + (int) (a.w * m), a.ey(), fill);
                context.batcher.box(a.x + (int) (a.w * m) - strip, a.y, a.x + (int) (a.w * m) + strip, a.ey(), border);
                break;
            case EditorLayoutNode.EDGE_RIGHT:
                context.batcher.box(a.ex() - (int) (a.w * m), a.y, a.ex(), a.ey(), fill);
                context.batcher.box(a.ex() - (int) (a.w * m) - strip, a.y, a.ex() - (int) (a.w * m) + strip, a.ey(), border);
                break;
            case EditorLayoutNode.EDGE_TOP:
                context.batcher.box(a.x, a.y, a.ex(), a.y + (int) (a.h * m), fill);
                context.batcher.box(a.x, a.y + (int) (a.h * m) - strip, a.ex(), a.y + (int) (a.h * m) + strip, border);
                break;
            case EditorLayoutNode.EDGE_BOTTOM:
                context.batcher.box(a.x, a.ey() - (int) (a.h * m), a.ex(), a.ey(), fill);
                context.batcher.box(a.x, a.ey() - (int) (a.h * m) - strip, a.ex(), a.ey() - (int) (a.h * m) + strip, border);
                break;
            default:
                this.renderDropZoneRect(context, a, border, fill);
                break;
        }
    }

    private void renderDropZoneRect(UIContext context, Area a, int border, int fill)
    {
        context.batcher.box(a.x, a.y, a.ex(), a.ey(), fill);
        int t = 2;
        context.batcher.box(a.x, a.y, a.ex(), a.y + t, border);
        context.batcher.box(a.x, a.ey() - t, a.ex(), a.ey(), border);
        context.batcher.box(a.x, a.y, a.x + t, a.ey(), border);
        context.batcher.box(a.ex() - t, a.y, a.ex(), a.ey(), border);
    }

    private void renderSplitter(UIContext context, int index)
    {
        if (index < 0 || index >= this.splitterHandles.size() || index >= this.splitterHandleInfos.size())
        {
            return;
        }
        UIDraggable splitter = this.splitterHandles.get(index);
        EditorLayoutNode.SplitterHandleInfo info = this.splitterHandleInfos.get(index);
        boolean active = splitter.area.isInside(context) || splitter.isDragging();

        if (active)
        {
            int lineColor = BBSSettings.primaryColor(Colors.A50);

            context.batcher.box(splitter.area.x, splitter.area.y, splitter.area.ex(), splitter.area.ey(), lineColor);

            if (info.horizontal)
            {
                int cy = splitter.area.y + splitter.area.h / 2;
                context.batcher.box(splitter.area.x, cy - 1, splitter.area.ex(), cy + 1, lineColor);
            }
            else
            {
                int cx = splitter.area.x + splitter.area.w / 2;
                context.batcher.box(cx - 1, splitter.area.y, cx + 1, splitter.area.ey(), lineColor);
            }
        }
        else
        {
            /* Engraved-look inactive separator: a 1px soft shadow paired with
             * a 1px soft highlight makes panel boundaries clearly readable at
             * a glance without competing with content — easier on the eyes
             * during long sessions than the previous flat hairline. */
            int shadow = 0x55000000;
            int highlight = 0x28ffffff;

            if (info.horizontal)
            {
                int cy = splitter.area.y + splitter.area.h / 2;
                context.batcher.box(splitter.area.x, cy - 1, splitter.area.ex(), cy, shadow);
                context.batcher.box(splitter.area.x, cy, splitter.area.ex(), cy + 1, highlight);
            }
            else
            {
                int cx = splitter.area.x + splitter.area.w / 2;
                context.batcher.box(cx - 1, splitter.area.y, cx, splitter.area.ey(), shadow);
                context.batcher.box(cx, splitter.area.y, cx + 1, splitter.area.ey(), highlight);
            }
        }
    }

    private void fillFilmContextMenu(ContextMenuManager menu)
    {
        if (this.data == null)
        {
            return;
        }

        menu.action(Icons.FILE, IKey.constant("BBS Production Notes"), this::openProductionNotes);
        menu.action(Icons.LAYOUT, UIKeys.FILM_LAYOUT_PRESETS, () ->
        {
            UIContext ctx = this.getContext();
            this.layoutPresetsController.openPresets(ctx, ctx.mouseX, ctx.mouseY);
        });
        menu.action(this.layoutLocked ? Icons.UNLOCKED : Icons.LOCKED, this.layoutLocked ? UIKeys.FILM_LAYOUT_UNLOCK : UIKeys.FILM_LAYOUT_LOCK, this::toggleLayoutLock);
        menu.action(Icons.REFRESH, UIKeys.FILM_LAYOUT_RESET, this::resetFilmLayout);

        menu.action(Icons.LIST, UIKeys.FILM_OPEN_HISTORY, () ->
        {
            UIOverlay.addOverlay(this.getContext(), new UIUndoHistoryOverlay(this), 200, 0.6F);
        });

        menu.action(Icons.ARROW_RIGHT, UIKeys.FILM_MOVE_TITLE, () ->
        {
            UIFilmMoveOverlayPanel panel = new UIFilmMoveOverlayPanel((vector) ->
            {
                int topLayer = this.data.camera.getTopLayer() + 1;
                int duration = this.data.camera.calculateDuration();
                double dx = vector.x;
                double dy = vector.y;
                double dz = vector.z;

                BaseValue.edit(this.data, (__) ->
                {
                    TranslateClip clip = new TranslateClip();

                    clip.layer.set(topLayer);
                    clip.duration.set(duration);
                    clip.translate.get().set(dx, dy, dz);
                    __.camera.addClip(clip);

                    for (Replay replay : __.replays.getList())
                    {
                        for (Keyframe<Double> keyframe : replay.keyframes.x.getKeyframes()) keyframe.setValue(keyframe.getValue() + dx);
                        for (Keyframe<Double> keyframe : replay.keyframes.y.getKeyframes()) keyframe.setValue(keyframe.getValue() + dy);
                        for (Keyframe<Double> keyframe : replay.keyframes.z.getKeyframes()) keyframe.setValue(keyframe.getValue() + dz);

                        replay.actions.shift(dx, dy, dz);
                    }
                });
            });

            UIOverlay.addOverlay(this.getContext(), panel, 200, 0.9F);
        });

        menu.action(Icons.TIME, UIKeys.FILM_INSERT_SPACE_TITLE, () ->
        {
            UINumberOverlayPanel panel = new UINumberOverlayPanel(UIKeys.FILM_INSERT_SPACE_TITLE, UIKeys.FILM_INSERT_SPACE_DESCRIPTION, (d) ->
            {
                if (d.intValue() <= 0)
                {
                    return;
                }

                for (Replay replay : this.data.replays.getList())
                {
                    for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
                    {
                        channel.insertSpace(this.getCursor(), d.intValue());
                    }

                    for (KeyframeChannel channel : replay.properties.properties.values())
                    {
                        channel.insertSpace(this.getCursor(), d.intValue());
                    }
                }
            });

            panel.value.limit(1).integer().setValue(1D);

            UIOverlay.addOverlay(this.getContext(), panel);
        });

        menu.action(Icons.GEAR, UIKeys.FILM_PLAYER_SETTINGS, () ->
        {
            UIOverlay.addOverlay(this.getContext(), new UIFilmPlayerSettingsOverlayPanel(this.getData()), 280, 0.8F);
        });

        menu.action(Icons.HELP, L10n.lang("bbs.ui.film.details.button"), () ->
        {
            UIOverlay.addOverlay(this.getContext(), new UIFilmDetailsOverlayPanel(this.getData()), 300, 260);
        });
    }

    @Override
    protected boolean shouldAutoOpenListOnFirstResize()
    {
        return false;
    }

    @Override
    public void resize()
    {
        super.resize();
        this.updateTabVisibility();

        if (this.editor.area.w >= EDITOR_MIN_SIZE_FOR_PX_HANDLES && this.editor.area.h >= EDITOR_MIN_SIZE_FOR_PX_HANDLES)
        {
            if (!this.layoutLocked && this.splitterHandles.size() == this.splitterHandleInfos.size())
            {
                this.syncSplitterHandleBounds();
            }
            this.editor.resize();
        }

        boolean anySplitterDragging = this.splitterHandles.stream().anyMatch(UIDraggable::isDragging);
        if (!this.recorder.isExporting() && !anySplitterDragging
            && this.preview.area.w >= 2 && this.preview.area.h >= 2)
        {
            this.applyPreviewSizeToBBS();
        }
    }

    public FilmQueueExporter getQueueExporter()
    {
        return this.queueExporter;
    }

    public void startQueueExportFromOpenTabs()
    {
        UIContext context = this.getContext();

        if (this.recorder.isExporting() || this.queueExporter != null)
        {
            return;
        }

        FilmQueueExporter exporter = FilmQueueExporter.fromOpenTabs(this);

        if (exporter == null)
        {
            if (context != null)
            {
                context.notifyError(UIKeys.FILM_RENDER_QUEUE_EMPTY);
            }

            return;
        }

        this.queueExporter = exporter;

        if (context != null)
        {
            context.notifyInfo(UIKeys.FILM_RENDER_QUEUE_STARTED.format(exporter.totalCount()));
        }

        exporter.start();
    }

    public void clearQueueExporter(FilmQueueExporter exporter)
    {
        if (this.queueExporter == exporter)
        {
            this.queueExporter = null;
        }
    }

    /**
     * Sets BBS fake window size to export resolution (from video settings).
     * Use when starting record, or when entering F1 fullscreen in film panel.
     */
    public static void applyExportSizeToBBS()
    {
        int w = Math.max(2, BBSSettings.videoSettings.width.get());
        int h = Math.max(2, BBSSettings.videoSettings.height.get());
        if (w % 2 != 0) w++;
        if (h % 2 != 0) h++;
        BBSRendering.setCustomSize(true, w, h);
    }

    /**
     * Restores BBS fake window size to the preview block size. Call after recording
     * ends so the preview is no longer at export resolution.
     */
    public void restorePreviewSize()
    {
        this.applyPreviewSizeToBBS();
    }

    /**
     * Applies the preview or export size to BBSRendering. When the camera editor is
     * visible, uses export resolution so the preview matches export proportions.
     * Otherwise uses the UI preview area size. Called when the user finishes resizing
     * the preview, when the panel is laid out, and when switching to/from camera editor.
     */
    private void applyPreviewSizeToBBS()
    {
        if (this.recorder.isExporting())
        {
            return;
        }

        int w;
        int h;

        int previewMode = BBSSettings.editorPreviewSizeMode.get();

        if (previewMode == PREVIEW_MODE_EXPORT)
        {
            w = Math.max(2, BBSSettings.videoSettings.width.get());
            h = Math.max(2, BBSSettings.videoSettings.height.get());
        }
        else if (previewMode == PREVIEW_MODE_CUSTOM)
        {
            w = Math.max(2, BBSSettings.editorPreviewCustomWidth.get());
            h = Math.max(2, BBSSettings.editorPreviewCustomHeight.get());
        }
        else
        {
            float scale = BBSSettings.editorPreviewResolutionScale.get();

            if (this.cameraEditor.isVisible())
            {
                int previewW = Math.max(2, this.preview.area.w);
                int previewH = Math.max(2, this.preview.area.h);
                int exportW = Math.max(2, BBSSettings.videoSettings.width.get());
                int exportH = Math.max(2, BBSSettings.videoSettings.height.get());
                Vector2i resized = Vectors.resize(exportW / (float) exportH, previewW, previewH);

                w = Math.max(2, (int) (resized.x * scale));
                h = Math.max(2, (int) (resized.y * scale));
            }
            else
            {
                int previewW = this.preview.area.w;
                int previewH = this.preview.area.h;
                w = Math.max(2, (int) (previewW * scale));
                h = Math.max(2, (int) (previewH * scale));
            }
        }

        if (w % 2 != 0) w++;
        if (h % 2 != 0) h++;

        boolean applied = w != BBSRendering.getVideoWidth() || h != BBSRendering.getVideoHeight();
        LOGGER.info("[BBS film] applyPreviewSizeToBBS mode={} cameraEditor={} -> w={} h={} applied={}",
            previewMode, this.cameraEditor.isVisible(), w, h, applied);

        if (applied)
        {
            BBSRendering.setCustomSize(true, w, h);
        }
    }

    public void pickClip(Clip clip, UIClipsPanel panel)
    {
        if (panel == this.cameraEditor)
        {
            this.setFlight(false);
        }
    }

    public int getPanelIndex()
    {
        for (int i = 0; i < this.panels.size(); i++)
        {
            if (this.panels.get(i).isVisible())
            {
                return i;
            }
        }

        return -1;
    }

    public void showPanel(int index)
    {
        this.showPanel(this.panels.get(index));
    }

    public void showPanel(UIElement element)
    {
        int index = this.getPanelIndex();

        if (index >= 0)
        {
            this.captureTimelineViewport(this.panels.get(index));
        }

        this.selectedMainEditorPanel = element;
        this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
        this.applyTimelineViewport(element);

        this.applyPreviewSizeToBBS();

        if (this.isFlying())
        {
            this.toggleFlight();
        }
    }

    private void captureTimelineViewport(UIElement panel)
    {
        if (panel == this.cameraEditor)
        {
            this.timelineXMin = this.cameraEditor.clips.scale.getMinValue();
            this.timelineXMax = this.cameraEditor.clips.scale.getMaxValue();
        }
        else if (panel == this.actionEditor)
        {
            this.timelineXMin = this.actionEditor.clips.scale.getMinValue();
            this.timelineXMax = this.actionEditor.clips.scale.getMaxValue();
        }
        else if (panel == this.replayEditor && this.replayEditor.keyframeEditor != null)
        {
            this.timelineXMin = this.replayEditor.keyframeEditor.view.getXAxis().getMinValue();
            this.timelineXMax = this.replayEditor.keyframeEditor.view.getXAxis().getMaxValue();
        }
    }

    private void applyTimelineViewport(UIElement panel)
    {
        if (Double.isNaN(this.timelineXMin) || Double.isNaN(this.timelineXMax) || this.timelineXMin >= this.timelineXMax)
        {
            return;
        }

        if (panel == this.cameraEditor)
        {
            this.cameraEditor.clips.scale.view(this.timelineXMin, this.timelineXMax);
        }
        else if (panel == this.actionEditor)
        {
            this.actionEditor.clips.scale.view(this.timelineXMin, this.timelineXMax);
        }
        else if (panel == this.replayEditor && this.replayEditor.keyframeEditor != null)
        {
            this.replayEditor.keyframeEditor.view.getXAxis().view(this.timelineXMin, this.timelineXMax);
        }
    }

    public UIFilmController getController()
    {
        return this.controller;
    }

    public UIFilmUndoHandler getUndoHandler()
    {
        return this.undoHandler;
    }

    public RunnerCameraController getRunner()
    {
        return this.runner;
    }

    @Override
    protected UICRUDOverlayPanel createOverlayPanel()
    {
        UIFilmOverlayPanel crudPanel = new UIFilmOverlayPanel(this.getTitle(), this, this::pickData);

        this.advancedCopyFilm = new UIIcon(Icons.SHIFT_BACKWARD, (b) -> this.openAdvancedCopyPrompt(crudPanel));
        this.advancedCopyFilm.tooltip(UIKeys.FILM_ADVANCED_COPY, Direction.LEFT);
        crudPanel.icons.addBefore(crudPanel.rename, this.advancedCopyFilm);

        this.duplicateFilm = new UIIcon(Icons.SCENE, (b) ->
        {
            UIPromptOverlayPanel panel = new UIPromptOverlayPanel(
                UIKeys.GENERAL_DUPE,
                UIKeys.PANELS_MODALS_DUPE,
                (str) -> this.dupeData(crudPanel.namesList.getPath(str).toString())
            );

            panel.text.setText(crudPanel.namesList.getCurrentFirst().getLast());
            panel.text.filename();

            UIOverlay.addOverlay(this.getContext(), panel);
        });

        crudPanel.icons.add(this.duplicateFilm);

        return crudPanel;
    }

    private void openAdvancedCopyPrompt(UIFilmOverlayPanel crudPanel)
    {
        Film current = this.getData();

        if (current == null)
        {
            return;
        }

        String sourceId = current.getId();

        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(
            UIKeys.FILM_ADVANCED_COPY_TITLE,
            UIKeys.FILM_ADVANCED_COPY_DESCRIPTION,
            (str) -> this.advancedCopyTo(sourceId, crudPanel.namesList.getPath(str).toString())
        );

        if (sourceId != null && !sourceId.isEmpty())
        {
            panel.text.setText(new DataPath(sourceId).getLast());
        }

        panel.text.filename();

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void dupeData(String name)
    {
        if (this.getData() != null && !this.overlay.namesList.hasInHierarchy(name))
        {
            this.save();
            this.overlay.namesList.addFile(name);

            Film data = this.createDuplicateFilm(name, this.data);

            this.fill(data);
            this.save();
        }
    }

    public void dupeCurrentFilmTo(String name)
    {
        this.dupeData(name);
    }

    public void dupeFilmTo(String sourceId, String name)
    {
        if (name == null || name.trim().isEmpty())
        {
            return;
        }

        Film current = this.getData();

        if (current != null && (sourceId == null || sourceId.equals(current.getId())))
        {
            this.dupeData(name);

            return;
        }

        if (sourceId == null || sourceId.trim().isEmpty() || this.overlay.namesList.hasInHierarchy(name))
        {
            return;
        }

        this.save();

        this.getType().getRepository().load(sourceId, (loaded) ->
        {
            Film source = (Film) loaded;

            if (source == null)
            {
                return;
            }

            Film duplicated = this.createDuplicateFilm(name, source);

            this.fill(duplicated);
            this.save();
            this.requestNames();
        });
    }

    /**
     * "Type writer" / batched-editing duplicate. Creates a full copy of the
     * currently-loaded film and shifts every replay's keyframes, property
     * keyframes, action clips, camera clips, and category-group keyframes
     * back by the current cursor tick, so the moment the user is looking at
     * lands at tick 0 in the new film.
     *
     * <p>The point is to let users animate in batches: animate up to tick N
     * in the original, advanced-copy at tick N → new film starts where the
     * old one left off, original stays as a safe checkpoint. Same shift
     * model as the "Offset replay times" feature, but applied to the whole
     * film and capturing the cursor-tick state as the new tick-0 anchor so
     * playback starts from the right pose / camera / properties.
     *
     * <p>No-op when {@code sourceId} doesn't match the currently-loaded film
     * (the cursor only makes sense for the current editor), when the name is
     * empty, or when the name collides with an existing film.
     */
    public void advancedCopyTo(String sourceId, String name)
    {
        if (name == null || name.trim().isEmpty())
        {
            return;
        }

        Film current = this.getData();

        /* Cursor tick is bound to the currently-loaded film, so advanced
         * copy only makes sense when {@code sourceId} matches it. The
         * sibling button in {@link UIFilmSelectionPanel} disables itself
         * when no film is loaded; this guard catches the edge case where
         * the user somehow triggers the path on a different film. */
        if (current == null || (sourceId != null && !sourceId.equals(current.getId())))
        {
            return;
        }

        if (this.overlay.namesList.hasInHierarchy(name))
        {
            return;
        }

        int offset = Math.max(0, this.getCursor());

        /* Persist any in-memory edits on the source film before we
         * snapshot it via toData — otherwise unflushed changes wouldn't
         * make it into the copy. */
        this.save();

        Film copy = new Film();
        copy.fromData(current.toData());
        copy.setId(name);
        copy.stampCreationTimeNow();

        if (offset > 0)
        {
            shiftFilmBackward(copy, offset);
        }

        /* Persist the copy directly through the repository instead of
         * loading it into the current panel. Going through fill() would
         * swap the current tab's film out from under the user; writing
         * straight to the repo keeps the original tab untouched and lets
         * the new tab below pull a fresh copy from disk. */
        this.getType().getRepository().save(copy.getId(), copy.toData().asMap());

        this.overlay.namesList.addFile(name);
        this.requestNames();

        /* Open the copy in a new tab so the original film stays loaded in
         * its current tab — the user can flip between the two without
         * losing their place. switchTab() will save the original (still
         * live as this.data) and pin the current tab's dataId to the
         * original's id before it loads the copy into the new tab. Falls
         * back to the legacy "replace current view" behaviour when tabs
         * aren't available, which shouldn't happen for the film panel
         * (UIFilmPanel calls enableTabs() in its constructor) but is
         * cheap to keep as a safety net. */
        if (this.areTabsEnabled())
        {
            this.tabs.add(new DataTab(name));
            this.switchTab(this.tabs.size() - 1);
        }
        else
        {
            this.fill(copy);
            this.save();
        }
    }

    /**
     * Shifts every time-indexed thing on {@code film} backward by
     * {@code offset} so the source tick {@code offset} becomes tick 0 in
     * the result. See {@link #shiftKeyframeChannelBackward}, {@link
     * #shiftClipsBackward} for the per-container rules — both preserve the
     * interpolated state at the source cursor as a tick-0 anchor and drop
     * anything that lived entirely in the now-past region.
     */
    private static void shiftFilmBackward(Film film, int offset)
    {
        for (Replay replay : film.replays.getList())
        {
            shiftReplayBackward(replay, offset);
        }

        shiftClipsBackward(film.camera, offset);

        for (ReplayCategoryGroup group : film.categoryGroups.getAllGroups())
        {
            shiftKeyframeChannelBackward(group.visible, offset);
            shiftKeyframeChannelBackward(group.color, offset);
            shiftKeyframeChannelBackward(group.transform, offset);
        }
    }

    /**
     * Shifts a replay's keyframe channels, property keyframes, and action
     * clips backward by {@code offset}. Each subsystem uses the same
     * per-container rule (see {@link #shiftKeyframeChannelBackward} and
     * {@link #shiftClipsBackward}) so a replay round-tripped through this
     * looks identical at the new tick 0 to what it looked like at the
     * source cursor tick.
     */
    private static void shiftReplayBackward(Replay replay, int offset)
    {
        for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
        {
            shiftKeyframeChannelBackward(channel, offset);
        }

        for (KeyframeChannel<?> channel : replay.properties.properties.values())
        {
            shiftKeyframeChannelBackward(channel, offset);
        }

        shiftClipsBackward(replay.actions, offset);
    }

    /**
     * Shifts every keyframe on {@code channel} backward by {@code offset},
     * drops keyframes that landed at tick &lt; 0, and (if needed) inserts
     * an anchor keyframe at tick 0 carrying the value the channel held at
     * the source cursor tick. The anchor preserves the interpolated state
     * at the cursor as the starting state of the new film — without it,
     * channels whose first surviving keyframe is after tick 0 would lose
     * the slope into that keyframe and snap on first frame.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void shiftKeyframeChannelBackward(KeyframeChannel channel, int offset)
    {
        if (channel == null || channel.isEmpty())
        {
            return;
        }

        /* Sample the value at the source cursor tick BEFORE we mutate the
         * channel — this is the value that should appear at tick 0 in the
         * shifted channel. Captured here so we don't lose it when keyframes
         * get shifted into negative space and dropped below. */
        Object anchorValue = channel.interpolate(offset);

        for (Object obj : channel.getKeyframes())
        {
            Keyframe keyframe = (Keyframe) obj;
            keyframe.setTick(keyframe.getTick() - offset);
        }

        /* Drop everything that's now in negative-tick territory. Walk in
         * reverse so the indices we still need don't shift under us as we
         * remove. The channel's list is kept sorted by tick (and we just
         * applied a uniform shift, so order is preserved), which means the
         * negative-tick keyframes are a contiguous prefix. */
        List<?> all = new ArrayList<>(channel.getKeyframes());

        for (int i = all.size() - 1; i >= 0; i--)
        {
            Keyframe keyframe = (Keyframe) all.get(i);

            if (keyframe.getTick() < 0F)
            {
                channel.remove(i);
            }
        }

        /* Insert the tick-0 anchor only when needed: either the channel
         * is now empty (everything was in the past, but we still want the
         * value at the cursor as a starting state) or the first remaining
         * keyframe sits strictly after tick 0 (we need the value at tick 0
         * to anchor the segment leading into that keyframe). If a keyframe
         * landed exactly at tick 0, it's already the anchor and we leave
         * it alone. */
        if (anchorValue == null)
        {
            return;
        }

        List<?> remaining = channel.getKeyframes();

        if (remaining.isEmpty())
        {
            channel.insert(0F, anchorValue);
        }
        else
        {
            Keyframe first = (Keyframe) remaining.get(0);

            if (first.getTick() > 0F)
            {
                channel.insert(0F, anchorValue);
            }
        }
    }

    /**
     * Shifts every clip in {@code clips} backward by {@code offset}.
     * Clips that ended before the new tick 0 are removed; clips that
     * straddle tick 0 get trimmed (start at 0 and lose the leading
     * portion); clips entirely in the future shift by exactly
     * {@code -offset}. We avoid calling {@link Clips#shift(float)} because
     * {@code Clip.tick} is a {@code ValueInt} with {@code min = 0} — a
     * naive shift would clamp every negative new-tick to 0 and silently
     * collapse multiple historical clips on top of each other.
     */
    private static void shiftClipsBackward(Clips clips, int offset)
    {
        if (clips == null)
        {
            return;
        }

        List<Clip> toRemove = new ArrayList<>();

        /* Snapshot the live list before mutation — {@link Clips#get()}
         * returns an unmodifiable view, but the underlying list may be
         * resized by remove() calls below; copying keeps iteration safe. */
        for (Clip clip : new ArrayList<>(clips.get()))
        {
            int originalTick = clip.tick.get();
            int duration = clip.duration.get();
            int newTick = originalTick - offset;
            int newEnd = newTick + duration;

            if (newEnd <= 0)
            {
                /* The clip ended before the new tick 0 — it's history,
                 * drop it entirely. Without this, the ValueInt clamp would
                 * pile every past clip onto tick 0 with their full original
                 * duration, completely wrecking the timeline. */
                toRemove.add(clip);
            }
            else if (newTick < 0)
            {
                /* The clip straddles the new tick 0 — start it at 0 and
                 * shorten its duration so its end tick is preserved. The
                 * leading portion (which used to play before the cursor)
                 * is gone, but the user is editing forward from here so
                 * that's the intent. */
                int trimAmount = -newTick;

                /* Audio clips need their file-position offset bumped by the
                 * trim amount so the audio resumes from where the source
                 * cursor sat instead of restarting from the file's start.
                 * Without this the timeline shrinks correctly but the audio
                 * plays the wrong slice — the trimmed-away leading portion
                 * gets replayed at the new tick 0. Mirrors the offset
                 * adjustment {@link AudioClip#shiftLeft(int)} does when the
                 * user drags an audio clip's left edge inward. */
                if (clip instanceof AudioClip audioClip)
                {
                    audioClip.offset.set(audioClip.offset.get() + trimAmount);
                }

                clip.tick.set(0);
                clip.duration.set(newEnd);
            }
            else
            {
                clip.tick.set(newTick);
            }
        }

        for (Clip clip : toRemove)
        {
            clips.remove(clip);
        }
    }

    private Film createDuplicateFilm(String name, Film source)
    {
        Film data = new Film();
        Position position = new Position();
        IdleClip idle = new IdleClip();
        int tick = this.getCursor();

        position.set(this.getCamera());
        idle.duration.set(BBSSettings.getDefaultDuration());
        idle.position.set(position);
        data.camera.addClip(idle);
        data.setId(name);
        data.stampCreationTimeNow();

        for (Replay replay : source.replays.getList())
        {
            Replay copy = new Replay(replay.getId());

            copy.form.set(FormUtils.copy(replay.form.get()));

            for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
            {
                if (!channel.isEmpty())
                {
                    KeyframeChannel newChannel = (KeyframeChannel) copy.keyframes.get(channel.getId());

                    newChannel.insert(0, channel.interpolate(tick));
                }
            }

            for (Map.Entry<String, KeyframeChannel> entry : replay.properties.properties.entrySet())
            {
                KeyframeChannel channel = entry.getValue();

                if (channel.isEmpty())
                {
                    continue;
                }

                KeyframeChannel newChannel = new KeyframeChannel(channel.getId(), channel.getFactory());
                KeyframeSegment segment = channel.find(tick);

                if (segment != null)
                {
                    newChannel.insert(0, segment.createInterpolated());
                }

                if (!newChannel.isEmpty())
                {
                    copy.properties.properties.put(newChannel.getId(), newChannel);
                    copy.properties.add(newChannel);
                }
            }

            data.replays.add(copy);
        }

        return data;
    }

    @Override
    public void open()
    {
        super.open();

        Recorder recorder = BBSModClient.getFilms().stopRecording();

        if (recorder == null || recorder.hasNotStarted())
        {
            this.notifyServer(ActionState.RESTART);

            return;
        }

        this.applyRecordedKeyframes(recorder, this.data);
    }

    public void receiveActions(String filmId, int replayId, int tick, BaseType clips)
    {
        Film film = this.data;

        if (film != null && film.getId().equals(filmId) && CollectionUtils.inRange(film.replays.getList(), replayId))
        {
            Replay replay = film.replays.getList().get(replayId);

            BaseValue.edit(replay, IValueListener.FLAG_UNMERGEABLE, (rp) ->
            {
                Clips newClips = new Clips("", BBSMod.getFactoryActionClips());

                newClips.fromData(clips);
                rp.actions.copyOver(newClips, tick);
            });

            this.controller.finishHandsOnActionUndoBundle(replay, replayId, tick);

            if (this.replayEditor.getReplay() == replay)
            {
                this.actionEditor.setClips(replay.actions);
            }
        }

        this.save();
    }

    public void applyRecordedKeyframes(Recorder recorder, Film film)
    {
        int replayId = recorder.exception;
        Replay rp = CollectionUtils.getSafe(film.replays.getList(), replayId);
        List<Replay> addedMobReplays = new ArrayList<>();

        if (rp != null)
        {
            BaseValue.edit(film, (f) ->
            {
                rp.keyframes.copyOver(recorder.keyframes, 0);

                Form form = rp.form.get();

                if (form != null)
                {
                    for (Map.Entry<String, KeyframeChannel> entry : recorder.properties.properties.entrySet())
                    {
                        KeyframeChannel channel = rp.properties.getOrCreate(form, entry.getKey());

                        if (channel != null && entry.getValue() != null)
                        {
                            channel.copyOver(entry.getValue(), 0);
                        }
                    }
                }

                f.inventory.fromData(recorder.inventory.toData());
                f.hp.set(recorder.hp);
                f.hunger.set(recorder.hunger);
                f.xpLevel.set(recorder.xpLevel);
                f.xpProgress.set(recorder.xpProgress);

                for (Recorder.MobRecording recording : recorder.mobRecordings)
                {
                    if (recording.form == null || recording.keyframes.x.isEmpty())
                    {
                        continue;
                    }

                    Replay mobReplay = f.replays.addReplay();

                    mobReplay.label.set(recording.label);
                    mobReplay.category.set("Mobs");
                    mobReplay.form.set(FormUtils.copy(recording.form));
                    mobReplay.keyframes.copyOver(recording.keyframes, 0);
                    addedMobReplays.add(mobReplay);
                }
            });

            if (!addedMobReplays.isEmpty())
            {
                this.refreshReplayViewsAfterMobRecording(addedMobReplays.get(0));
            }
        }
    }

    private void refreshReplayViewsAfterMobRecording(Replay focus)
    {
        if (this.replayEditor == null || this.replayEditor.replaysList == null)
        {
            return;
        }

        this.replayEditor.replaysList.replays.refreshReplayList();
        this.replayEditor.replaysList.grid.refreshReplayList();
        this.replayEditor.replaysList.scene.refreshReplayList();

        if (focus != null)
        {
            this.replayEditor.setReplay(focus);
            this.replayEditor.replaysList.getActiveList().scrollToReplay(focus);
        }

        this.controller.createEntities();
        this.replayEditor.updateChannelsList();
    }

    @Override
    public void appear()
    {
        super.appear();

        BBSRendering.setCustomSize(true);
        MorphRenderer.hidePlayer = true;

        CameraController cameraController = this.getCameraController();

        this.fillData();
        this.setFlight(false);
        cameraController.add(this.runner);

        this.warmUpPlayback();

        if (this.getContext() != null)
        {
            this.getContext().menu.getRoot().add(this.secretPlay);
        }
    }

    /**
     * Pre-warm the audio pipeline so the first F6 doesn't freeze.
     */
    private void warmUpPlayback()
    {
        List<Link> links = new ArrayList<>();
        Film film = this.getData();

        if (film != null)
        {
            for (AudioClip clip : film.camera.getClips(AudioClip.class))
            {
                Link link = clip.audio.get();

                if (link != null)
                {
                    links.add(link);
                }
            }
        }

        BBSModClient.getSounds().warmUp(links);
    }

    @Override
    public void close()
    {
        if (this.queueExporter != null)
        {
            this.queueExporter.cancel();
        }

        super.close();

        BBSRendering.setCustomSize(false);
        MorphRenderer.hidePlayer = false;

        CameraController cameraController = this.getCameraController();

        this.cameraEditor.embedView(null);
        this.setFlight(false);
        cameraController.remove(this.runner);

        this.disableContext();
        this.replayEditor.close();

        this.notifyServer(ActionState.STOP);
    }

    @Override
    public void disappear()
    {
        super.disappear();

        BBSRendering.setCustomSize(false);
        MorphRenderer.hidePlayer = false;

        this.setFlight(false);
        this.getCameraController().remove(this.runner);

        this.disableContext();
        this.secretPlay.removeFromParent();
    }

    private void disableContext()
    {
        this.runner.getContext().shutdown();
    }

    @Override
    public boolean needsBackground()
    {
        return true;
    }

    @Override
    public boolean canPause()
    {
        return false;
    }

    @Override
    public boolean canRefresh()
    {
        return false;
    }

    @Override
    public ContentType getType()
    {
        return ContentType.FILMS;
    }

    @Override
    public IKey getTitle()
    {
        return UIKeys.FILM_TITLE;
    }

    private void openProductionNotes()
    {
        if (this.data == null)
        {
            return;
        }

        UIOverlay.addOverlay(this.getContext(), new UIFilmProductionNotesOverlayPanel(this.data), 360, 0.82F);
    }

    @Override
    public void fillDefaultData(Film data)
    {
        super.fillDefaultData(data);

        IdleClip clip = new IdleClip();
        Camera camera = new Camera();
        MinecraftClient mc = MinecraftClient.getInstance();

        camera.set(mc.player, MathUtils.toRad(mc.options.getFov().getValue()));

        clip.layer.set(8);
        clip.duration.set(BBSSettings.getDefaultDuration());
        clip.fromCamera(camera);
        data.camera.addClip(clip);

        data.stampCreationTimeNow();

        this.newFilm = true;
    }

    @Override
    public void fill(Film data)
    {
        this.notifyServer(ActionState.STOP);
        super.fill(data);
        this.notifyServer(ActionState.RESTART);
    }

    @Override
    protected void fillData(Film data)
    {
        if (this.data != null)
        {
            this.disableContext();
        }

        if (data != null)
        {
            this.undoHandler = new UIFilmUndoHandler(this);

            data.preCallback(this.undoHandler::handlePreValues);
        }
        else
        {
            this.undoHandler = null;
        }

        this.openFilmMenu.setEnabled(data != null);
        this.openCameraEditor.setEnabled(data != null);
        this.openReplayEditor.setEnabled(data != null);
        this.openActionEditor.setEnabled(data != null);
        this.openProductionNotes.setEnabled(data != null);
        this.duplicateFilm.setEnabled(data != null);
        this.advancedCopyFilm.setEnabled(data != null);

        this.actionEditor.setClips(null);
        this.runner.setWork(data == null ? null : data.camera);
        this.cameraEditor.setClips(data == null ? null : data.camera);
        this.replayEditor.setFilm(data);
        this.cameraEditor.pickClip(null);
        this.controller.clearLivePlaybackRecordingUndoReturn();

        this.fillData();
        this.controller.createEntities();

        if (this.newFilm)
        {
            Clip main = this.data.camera.get(0);

            this.cameraEditor.clips.setSelected(main);
            this.cameraEditor.pickClip(main);
        }

        this.entered = data != null;
        this.newFilm = false;

        if (data != null)
        {
            this.filmUserActivity.onFilmOpened();
        }
        else
        {
            this.filmUserActivity.reset();
        }

        this.updateTabVisibility();
    }

    @Override
    public void fillNames(Collection<String> names)
    {
        super.fillNames(names);

        if (this.selectionPanel != null)
        {
            this.selectionPanel.fillNames(names);
        }
    }

    public void undo()
    {
        this.controller.finishLivePlaybackRecordingSession();

        if (this.data == null || this.undoHandler == null)
        {
            return;
        }

        IUndo<ValueGroup> undo = this.undoHandler.getUndoManager().getCurrentUndo();

        if (this.undoHandler.getUndoManager().undo(this.data))
        {
            this.controller.returnCursorAfterLivePlaybackRecordingUndo(undo);
            UIUtils.playClick();
        }
    }

    public void redo()
    {
        if (this.data != null && this.undoHandler.getUndoManager().redo(this.data)) UIUtils.playClick();
    }

    public boolean isFlying()
    {
        return this.dashboard.orbitUI.canControl();
    }

    public void toggleFlight()
    {
        this.setFlight(!this.isFlying());
    }

    /**
     * Set flight mode
     */
    public void setFlight(boolean flight)
    {
        if (!this.isRunning() || !flight)
        {
            if (!flight)
            {
                this.persistFlightFov();
                if (this.undoHandler != null)
                {
                    this.undoHandler.getUndoManager().markLastUndoNoMerging();
                }
                else
                {
                    this.lastPosition.set(Position.ZERO);
                }
            }
            else
            {
                this.lastPosition.set(Position.ZERO);
            }

            this.runner.setManual(flight ? this.position : null);
            this.dashboard.orbitUI.setControl(flight);
        }
    }

    private void persistFlightFov()
    {
        if (BBSSettings.fov != null)
        {
            BBSSettings.fov.set(this.position.angle.fov);
        }
    }

    public Vector2i getLoopingRange()
    {
        Clip clip = this.cameraEditor.getClip();

        int min = -1;
        int max = -1;

        if (clip != null)
        {
            min = clip.tick.get();
            max = min + clip.duration.get();
        }

        UIClips clips = this.cameraEditor.clips;

        if (clips.loopMin != clips.loopMax && clips.loopMin >= 0 && clips.loopMin < clips.loopMax)
        {
            min = clips.loopMin;
            max = clips.loopMax;
        }

        max = Math.min(max, this.data.camera.calculateDuration());

        return new Vector2i(min, max);
    }

    @Override
    public void update()
    {
        if (this.getContext() != null && this.secretPlay.getParent() == null)
        {
            this.getContext().menu.getRoot().add(this.secretPlay);
        }

        this.playerToCamera = BBSSettings.editorPlayerFollowsCamera.get();
        this.controller.update();

        if (this.playerToCamera && this.data != null && !this.controller.isControlling())
        {
            this.teleportToCamera();
        }

        super.update();
    }

    /* Rendering code */

    @Override
    public void renderPanelBackground(UIContext context)
    {
        super.renderPanelBackground(context);

        Texture texture = BBSRendering.getTexture();

        if (texture != null)
        {
            context.batcher.box(0, 0, context.menu.width, context.menu.height, Colors.A100);

            int w = context.menu.width;
            int h = context.menu.height;
            Vector2i resize = Vectors.resize(texture.width / (float) texture.height, w, h);
            Area area = new Area();

            area.setSize(resize.x, resize.y);
            area.setPos((w - area.w) / 2, (h - area.h) / 2);

            context.batcher.texturedBox(texture.id, Colors.WHITE, area.x, area.y, area.w, area.h, 0, texture.height, texture.width, 0, texture.width, texture.height);
        }

        this.updateLogic(context);
    }

    @Override
    protected void renderBackground(UIContext context)
    {
        super.renderBackground(context);

        /* Three frosted chrome panels framing the editor — the top film-tab
         * bar, the right icon column and the bottom preview toolbar — drawn
         * behind their buttons so they read as the same rounded glass cards as
         * the five docked menus. */
        if (this.tabBar != null) this.renderChromePanel(context, this.tabBar.area, 0, 0);
        if (this.preview != null && this.preview.icons != null) this.renderChromePanel(context, this.preview.getToolbarArea(), 6, 2);

    }

    private void renderTopBarActions(UIContext context)
    {
        if (this.topBarActions == null || !this.topBarActions.isVisible())
        {
            return;
        }

        this.renderTopBarButton(context, this.openOverlay, false);
        this.renderTopBarButton(context, this.saveIcon, false);
        this.renderTopBarButton(context, this.openCameraEditor, this.cameraEditor.isVisible());
        this.renderTopBarButton(context, this.openReplayEditor, this.replayEditor.isVisible());
        this.renderTopBarSeparator(context);
        this.renderTopBarButton(context, this.openFilmMenu, false);
    }

    private void renderTopBarButton(UIContext context, UIIcon button, boolean active)
    {
        if (button == null || !button.isVisible())
        {
            return;
        }

        Area area = button.area;
        boolean hover = area.isInside(context.mouseX, context.mouseY);

        if (active)
        {
            UIDashboardPanels.renderHighlight(context.batcher, area, Direction.BOTTOM);
        }
        else if (hover)
        {
            context.batcher.box(area.x, area.y, area.ex(), area.ey(), BBSSettings.color(BBSSettings.raisedSurface(), Colors.A25));
        }
    }

    private void renderTopBarSeparator(UIContext context)
    {
        if (this.topBarSeparator == null || !this.topBarSeparator.isVisible())
        {
            return;
        }

        Area area = this.topBarSeparator.area;
        int x = area.mx();

        context.batcher.box(x, area.y + 3, x + 1, area.ey() - 3, BBSSettings.dividerColor());
    }

    /**
     * Draw everything on the screen
     */
    @Override
    public void render(UIContext context)
    {
        if (this.lastTime == 0)
        {
            this.lastTime = System.currentTimeMillis();
        }

        long now = System.currentTimeMillis();
        long diff = now - this.lastTime;

        this.lastTime = now;

        if (this.getData() != null)
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (this.filmUserActivity.shouldAccumulateActiveTime(mc, context, now))
            {
                this.timeSpentActiveAccumulator += diff;
            }

            /* Batch updates to once per second to avoid undo history pollution
             * and reduce set() overhead; display already refreshes every 1s */
            if (this.timeSpentActiveAccumulator >= 1000)
            {
                long ticks = (long) (this.timeSpentActiveAccumulator / 50);

                this.getData().timeSpentActive.set(this.getData().timeSpentActive.get() + ticks);
                this.timeSpentActiveAccumulator -= ticks * 50;
            }
        }

        if (this.controller.isControlling())
        {
            context.mouseX = context.mouseY = -1;
        }

        this.controller.orbit.update(context);

        if (this.undoHandler != null)
        {
            this.undoHandler.submitUndo();
        }

        if (this.queueExporter != null)
        {
            this.queueExporter.tick(context);
        }

        this.updateLogic(context);

        this.area.render(context.batcher, BBSSettings.baseSurface());

        if (this.editor.isVisible())
        {
            this.preview.area.render(context.batcher, Colors.A75);
        }

        BBSSettings.lightInputs = true;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSSettings.lightInputs = false;
        }

        if (this.entered)
        {
            ClientPlayerEntity player = MinecraftClient.getInstance().player;
            Vec3d pos = player.getPos();
            Vector3d cameraPos = this.camera.position;
            double distance = cameraPos.distance(pos.x, pos.y, pos.z);
            int value = MinecraftClient.getInstance().options.getViewDistance().getValue();

            if (distance > value * 12)
            {
                this.getContext().notifyError(UIKeys.FILM_TELEPORT_DESCRIPTION);
            }

            this.entered = false;
        }
    }

    /**
     * Update logic for such components as repeat fixture, minema recording,
     * sync mode, flight mode, etc.
     */
    private void updateLogic(UIContext context)
    {
        Clip clip = this.cameraEditor.getClip();

        /* Loop fixture */
        if (BBSSettings.editorLoop.get() && this.isRunning())
        {
            Vector2i loop = this.getLoopingRange();
            int min = loop.x;
            int max = loop.y;
            int ticks = this.getCursor();

            if (!this.recorder.isRecording() && !this.controller.isRecording() && min >= 0 && max >= 0 && min < max && (ticks >= max - 1 || ticks < min))
            {
                this.setCursor(min);
            }
        }

        /* Animate flight mode */
        if (this.dashboard.orbitUI.canControl())
        {
            this.dashboard.orbit.apply(this.position);

            Position current = new Position(this.getCamera());
            boolean check = this.flightEditTime.check();

            if (this.cameraEditor.getClip() != null && this.cameraEditor.isVisible() && this.controller.getPovMode() != UIFilmController.CAMERA_MODE_FREE)
            {
                if (!this.lastPosition.equals(current) && check)
                {
                    this.cameraEditor.editClip(current);
                }
            }

            if (check)
            {
                this.lastPosition.set(current);
            }
        }
        else
        {
            this.dashboard.orbit.setup(this.getCamera());
        }

        /* Rewind playback back to 0 */
        if (this.lastRunning && !this.isRunning())
        {
            this.lastRunning = this.runner.isRunning();

            if (BBSSettings.editorRewind.get())
            {
                this.setCursor(0);
                this.notifyServer(ActionState.RESTART);
            }
        }
    }

    /**
     * Draw icons for indicating different active states (like syncing
     * or flight mode)
     */
    private void renderIcons(UIContext context)
    {
        int x = this.iconBar.area.ex() - 18;
        int y = this.iconBar.area.ey() - EDIT_PANEL_TOP_OFFSET_PX * 2 - 20;

        if (BBSSettings.editorLoop.get())
        {
            context.batcher.icon(Icons.REFRESH, x, y);
        }
    }

    private void renderPanelSurfaces(UIContext context)
    {
        this.editor.area.render(context.batcher, BBSSettings.baseSurface());

        for (UIElement panel : this.panelById.values())
        {
            if (panel.isVisible() && panel != this.preview)
            {
                panel.area.render(context.batcher, BBSSettings.deepSurface());
            }
        }
    }

    private void renderPanelBorders(UIContext context)
    {
        if (!BBSSettings.interfaceShadows.get())
        {
            return;
        }

        int fade = Colors.setA(Colors.A100, 0F);

        for (UIElement panel : this.panelById.values())
        {
            if (!panel.isVisible() || panel == this.preview)
            {
                continue;
            }

            Area a = panel.area;

            context.batcher.gradientVBox(a.x, a.y, a.ex(), a.y + 4, Colors.A25, fade);
            context.batcher.gradientVBox(a.x, a.ey() - 4, a.ex(), a.ey(), fade, Colors.A25);
            context.batcher.gradientHBox(a.x, a.y, a.x + 4, a.ey(), Colors.A25, fade);
            context.batcher.gradientHBox(a.ex() - 4, a.y, a.ex(), a.ey(), fade, Colors.A25);
        }
    }

    /**
     * Frosted card behind a piece of editor chrome (top film-tab bar, right
     * icon column, bottom preview toolbar) so it reads as the same rounded
     * glass panel as the five docked menus. {@code padX}/{@code padY} grow the
     * card a touch past tight button rows. Same fill + sheen + hair outline as
     * the older chrome controls still use.
     */
    private void renderChromePanel(UIContext context, Area a, int padX, int padY)
    {
        if (a == null)
        {
            return;
        }

        int x = a.x - padX;
        int y = a.y - padY;
        int w = a.w + padX * 2;
        int h = a.h + padY * 2;

        if (w <= 0 || h <= 0)
        {
            return;
        }

        int fill = UIOrbBackground.isFlat() ? UIOrbBackground.getFlatColor(0xff) : UIOrbBackground.getPanelTint(0x8c);
        int hair = Colors.setA(Colors.WHITE, 0.16F);

        Batcher2D.pushBackdropBypass();

        try
        {
            if (UIOrbBackground.isFlat())
            {
                context.batcher.flatBox(x, y, x + w, y + h, fill);
            }
            else
            {
                context.batcher.roundBox(x, y, w, h, fill, PANEL_BOX_RADIUS);
            }

            if (!UIOrbBackground.isFlat())
            {
                context.batcher.gradientRoundBox(x, y, w, h, 0x14ffffff, 0x00ffffff, PANEL_BOX_RADIUS);
            }
        }
        finally
        {
            Batcher2D.popBackdropBypass();
        }

        if (!UIOrbBackground.isFlat())
        {
            context.batcher.roundOutline(x, y, x + w, y + h, hair, 1, PANEL_BOX_RADIUS);
        }
    }

    private void renderDividers(UIContext context)
    {
        this.renderTopBarSeparator(context);
    }

    @Override
    public void startRenderFrame(float tickDelta)
    {
        super.startRenderFrame(tickDelta);

        this.controller.startRenderFrame(tickDelta);
    }

    @Override
    public void renderInWorld(WorldRenderContext context)
    {
        super.renderInWorld(context);

        if (!BBSRendering.isIrisShadowPass())
        {
            this.lastProjection.set(RenderSystem.getProjectionMatrix());
            this.lastView.set(context.matrixStack().peek().getPositionMatrix());
        }

        this.controller.renderFrame(context);
        this.renderCrowdSpawnBox(context);
    }

    private void renderCrowdSpawnBox(WorldRenderContext context)
    {
        if (this.data == null || this.replayEditor == null || this.actionEditor == null || !this.actionEditor.isVisible())
        {
            return;
        }

        Clip actionClip = this.actionEditor.getClip();
        double w;
        double h;
        double d;

        if (actionClip instanceof CrowdSpawnActionClip clip)
        {
            w = Math.max(0.1D, clip.boxX.get());
            h = Math.max(0.05D, clip.boxY.get());
            d = Math.max(0.1D, clip.boxZ.get());
        }
        else if (actionClip instanceof CrowdBehaviorActionClip clip)
        {
            w = Math.max(0.1D, clip.areaX.get());
            h = Math.max(0.05D, clip.areaY.get());
            d = Math.max(0.1D, clip.areaZ.get());
        }
        else
        {
            return;
        }

        Replay replay = this.replayEditor.getReplay();

        if (replay == null)
        {
            return;
        }

        Vec3d center = CrowdUtils.replayPosition(replay, this.getCursor());
        Vec3d camera = context.camera().getPos();
        double x = center.x - camera.x - w / 2D;
        double y = center.y - camera.y;
        double z = center.z - camera.z - d / 2D;
        double handle = Math.max(0.16D, Math.min(Math.min(w, h + 0.1D), d) * 0.08D);

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();

        Draw.renderBox(context.matrixStack(), x, y, z, w, h, d, 0.1F, 0.8F, 1F, 0.55F);
        Draw.renderBox(context.matrixStack(), x + w - handle / 2D, y + h / 2D - handle / 2D, z + d / 2D - handle / 2D, handle, handle, handle, 1F, 0.2F, 0.2F, 0.85F);
        Draw.renderBox(context.matrixStack(), x + w / 2D - handle / 2D, y + h - handle / 2D, z + d / 2D - handle / 2D, handle, handle, handle, 0.2F, 1F, 0.2F, 0.85F);
        Draw.renderBox(context.matrixStack(), x + w / 2D - handle / 2D, y + h / 2D - handle / 2D, z + d - handle / 2D, handle, handle, handle, 0.2F, 0.4F, 1F, 0.85F);

        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
    }

    /* IUICameraWorkDelegate implementation */

    public void notifyServer(ActionState state)
    {
        if (this.data == null || !ClientNetwork.isIsBBSModOnServer())
        {
            return;
        }

        String id = this.data.getId();
        int tick = this.getCursor();

        ClientNetwork.sendActionState(id, state, tick);
    }

    public Camera getCamera()
    {
        return this.camera;
    }

    public Camera getWorldCamera()
    {
        return BBSModClient.getCameraController().camera;
    }

    public CameraController getCameraController()
    {
        return BBSModClient.getCameraController();
    }

    @Override
    public int getCursor()
    {
        return this.runner.ticks;
    }

    @Override
    public void setCursor(int value)
    {
        this.flightEditTime.mark();
        this.lastPosition.set(Position.ZERO);

        this.runner.ticks = Math.max(0, value);

        this.notifyServer(ActionState.SEEK);
    }

    public void releaseLiveRecordingPlayhead()
    {
        if (this.cameraEditor != null && this.cameraEditor.clips != null)
        {
            this.cameraEditor.clips.clearInteractionState();
        }

        if (this.actionEditor != null && this.actionEditor.clips != null)
        {
            this.actionEditor.clips.clearInteractionState();
        }

        if (this.replayEditor != null)
        {
            this.replayEditor.clearPendingViewportPick();

            if (this.replayEditor.keyframeEditor != null)
            {
                this.replayEditor.keyframeEditor.clearInteractionState();
            }
        }

        this.releaseLiveRecordingFocus();
    }

    private void releaseLiveRecordingFocus()
    {
        UIContext context = this.getContext();

        if (context == null)
        {
            return;
        }

        if (!(context.activeElement instanceof UIElement element))
        {
            return;
        }

        if (this.isLiveRecordingElement(this.cameraEditor, element)
            || this.isLiveRecordingElement(this.actionEditor, element)
            || this.isLiveRecordingElement(this.replayEditor, element))
        {
            context.unfocus();
        }
    }

    private boolean isLiveRecordingElement(UIElement parent, UIElement element)
    {
        return parent != null && (parent == element || parent.isDescendant(element));
    }

    public boolean isRunning()
    {
        return this.runner.isRunning();
    }

    public void togglePlayback()
    {
        this.setFlight(false);

        this.runner.toggle(this.getCursor());
        this.lastRunning = this.runner.isRunning();

        if (!this.runner.isRunning())
        {
            this.controller.finishLivePlaybackRecordingSession();
        }

        if (this.runner.isRunning())
        {
            this.controller.prepareLivePlaybackGizmoEdit();
            this.cameraEditor.clips.scale.shiftIntoMiddle(this.getCursor());

            if (this.replayEditor.keyframeEditor != null)
            {
                this.replayEditor.keyframeEditor.view.getXAxis().shiftIntoMiddle(this.getCursor());
            }
        }
    }

    public boolean canUseKeybinds()
    {
        return !this.isFlying();
    }

    public void fillData()
    {
        this.cameraEditor.fillData();
        this.actionEditor.fillData();

        if (this.replayEditor.keyframeEditor != null && this.replayEditor.keyframeEditor.editor != null)
        {
            this.replayEditor.keyframeEditor.editor.update();
        }
    }

    public void teleportToCamera()
    {
        Camera camera = this.getCamera();
        Vector3d cameraPos = camera.position;
        double x = cameraPos.x;
        double y = cameraPos.y;
        double z = cameraPos.z;

        PlayerUtils.teleport(x, y, z, MathUtils.toDeg(camera.rotation.y) - 180F, MathUtils.toDeg(camera.rotation.x));
    }

    public void setPlayerToCamera(boolean value)
    {
        this.playerToCamera = value;
        BBSSettings.editorPlayerFollowsCamera.set(value);
    }

    public boolean checkShowNoCamera()
    {
        boolean noCamera = this.getData().camera.calculateDuration() <= 0;

        if (noCamera)
        {
            UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(
                UIKeys.FILM_NO_CAMERA_TITLE,
                UIKeys.FILM_NO_CAMERA_DESCRIPTION
            ));
        }

        return noCamera;
    }

    public void updateActors(String filmId, Map<String, Integer> actors)
    {
        if (this.data != null && this.data.getId().equals(filmId))
        {
            this.controller.updateActors(actors);
        }
    }

    @Override
    public boolean handleKeyPressed(UIContext context)
    {
        if (this.controller.isLivePlaybackRecording() && context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            this.controller.finishLivePlaybackRecordingSession();
            UIUtils.playClick();

            return true;
        }

        return this.controller.orbit.keyPressed(context, this.preview.area);
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        this.showPanel(data.getInt("panel"));
        this.setCursor(data.getInt("tick"));
        this.controller.createEntities();
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.putInt("panel", this.getPanelIndex());
        data.putInt("tick", this.getCursor());
    }

    @Override
    protected boolean canSave(UIContext context)
    {
        return !this.recorder.isRecording();
    }
}
