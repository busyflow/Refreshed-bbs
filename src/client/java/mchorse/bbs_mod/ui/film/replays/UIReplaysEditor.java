package mchorse.bbs_mod.ui.film.replays;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.SoundBuffer;
import mchorse.bbs_mod.audio.Waveform;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.CameraUtils;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.ik.ModelIKRuntime;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.PerLimbService;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.UIFilmPreview;
import mchorse.bbs_mod.ui.film.clips.renderer.IUIClipRenderer;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.film.replays.overlays.UIAnimationToPoseOverlayPanel;
import mchorse.bbs_mod.ui.film.replays.overlays.UIKeyframeSheetFilterOverlayPanel;
import mchorse.bbs_mod.ui.film.utils.keyframes.UIFilmKeyframes;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeDopeSheet;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

public class UIReplaysEditor extends UIElement {

    private static final Map<String, Integer> COLORS = new HashMap<>();
    private static final Map<String, Icon> ICONS = new HashMap<>();
    private static final List<String> FIRST_PERSON_CHANNELS = java.util.Arrays.asList(
            ReplayKeyframes.FIRST_PERSON_MAIN_HAND,
            ReplayKeyframes.FIRST_PERSON_OFF_HAND
    );
    private static String lastFilm = "";
    private static int lastReplay;

    public UIReplaysListPanel replaysList;
    public UIReplayPropertiesPanel replayProperties;

    public UIElement iconBar;
    public Map<ReplayCategory, UIIcon> tabButtons = new HashMap<>();
    private ReplayCategory category = ReplayCategory.PLAYER;

    /** Width of the vertical category bar on the left (ported from bbs-fs 2.3.1+). */
    private static final int CATEGORY_BAR_WIDTH = 20;

    /* Keyframes */
    public UIKeyframeEditor keyframeEditor;
    private UIClipsPanel actionTimeline;
    private UIIcon actionsToggle;
    private boolean actionsMode;
    private boolean refreshChannelsOnVisible;

    /* Clips */
    private UIFilmPanel filmPanel;
    private Film film;
    private Replay replay;
    /** When non-null the editor is in "group mode" — keyframeEditor is backed
     *  by this group's three anchor-style channels instead of a single replay. */
    private mchorse.bbs_mod.film.replays.ReplayCategoryGroup categoryGroup;
    private Pair<Form, String> pendingPick;
    private boolean timelineVisible = true;
    private boolean propertiesVisible = true;
    private Set<String> keys = new LinkedHashSet<>();
    private final Map<String, Set<String>> expandedPoseTabsByReplay = new HashMap<>();

    public enum ReplayCategory {
        PLAYER(
                Icons.PLAYER,
                L10n.lang("bbs.ui.film.replays.category.player"),
                L10n.lang("bbs.ui.film.replays.category.player.tooltip")
        ),
        MODEL(
                Icons.BLOCK,
                L10n.lang("bbs.ui.film.replays.category.model"),
                L10n.lang("bbs.ui.film.replays.category.model.tooltip")
        ),
        POSE(
                Icons.POSE,
                L10n.lang("bbs.ui.film.replays.category.pose"),
                L10n.lang("bbs.ui.film.replays.category.pose.tooltip")
        ),
        FIRST_PERSON(
                Icons.FIRST_PERSON,
                L10n.lang("bbs.ui.film.replays.category.first_person"),
                L10n.lang("bbs.ui.film.replays.category.first_person.tooltip")
        ),
        IK(
                Icons.LIMB,
                L10n.lang("bbs.ui.film.replays.category.ik"),
                L10n.lang("bbs.ui.film.replays.category.ik.tooltip")
        );

        public final Icon icon;
        public final IKey label;
        public final IKey tooltip;

        private ReplayCategory(Icon icon, IKey label, IKey tooltip) {
            this.icon = icon;
            this.label = label;
            this.tooltip = tooltip;
        }
    }

    static {
        COLORS.put("x", Colors.RED);
        COLORS.put("y", Colors.GREEN);
        COLORS.put("z", Colors.BLUE);
        COLORS.put("vX", Colors.RED);
        COLORS.put("vY", Colors.GREEN);
        COLORS.put("vZ", Colors.BLUE);
        COLORS.put("yaw", Colors.YELLOW);
        COLORS.put("pitch", Colors.CYAN);
        COLORS.put("bodyYaw", Colors.MAGENTA);

        COLORS.put("stick_lx", Colors.RED);
        COLORS.put("stick_ly", Colors.GREEN);
        COLORS.put("stick_rx", Colors.RED);
        COLORS.put("stick_ry", Colors.GREEN);
        COLORS.put("trigger_l", Colors.RED);
        COLORS.put("trigger_r", Colors.GREEN);
        COLORS.put("extra1_x", Colors.RED);
        COLORS.put("extra1_y", Colors.GREEN);
        COLORS.put("extra2_x", Colors.RED);
        COLORS.put("extra2_y", Colors.GREEN);

        COLORS.put("visible", Colors.WHITE & Colors.RGB);
        COLORS.put("pose", Colors.RED);
        COLORS.put("pose_overlay", Colors.ORANGE);
        COLORS.put("transform", Colors.GREEN);
        COLORS.put("transform_overlay", 0xaaff00);
        COLORS.put("color", Colors.INACTIVE);
        COLORS.put("lighting", Colors.YELLOW);
        COLORS.put("shape_keys", Colors.PINK);
        COLORS.put("actions", Colors.MAGENTA);

        COLORS.put("item_main_hand", Colors.ORANGE);
        COLORS.put("item_off_hand", Colors.ORANGE);
        COLORS.put("item_head", Colors.ORANGE);
        COLORS.put("item_chest", Colors.ORANGE);
        COLORS.put("item_legs", Colors.ORANGE);
        COLORS.put("item_feet", Colors.ORANGE);
        COLORS.put(ReplayKeyframes.FIRST_PERSON_MAIN_HAND, Colors.CYAN);
        COLORS.put(ReplayKeyframes.FIRST_PERSON_OFF_HAND, Colors.CYAN);
        COLORS.put("selected_slot", Colors.CYAN);
        COLORS.put("is_using_item", Colors.YELLOW);
        COLORS.put("using_hand", Colors.CYAN);
        COLORS.put("use_time", Colors.GREEN);
        COLORS.put("hand_swing_ticks", Colors.ORANGE);
        COLORS.put("swing_hand", Colors.CYAN);
        COLORS.put("mining", Colors.YELLOW);
        COLORS.put("mining_x", Colors.RED);
        COLORS.put("mining_y", Colors.GREEN);
        COLORS.put("mining_z", Colors.BLUE);

        COLORS.put("user1", Colors.RED);
        COLORS.put("user2", Colors.ORANGE);
        COLORS.put("user3", Colors.GREEN);
        COLORS.put("user4", Colors.BLUE);
        COLORS.put("user5", Colors.RED);
        COLORS.put("user6", Colors.ORANGE);

        COLORS.put("frequency", Colors.RED);
        COLORS.put("count", Colors.GREEN);

        COLORS.put("walk", Colors.YELLOW);

        COLORS.put("settings", Colors.MAGENTA);
        COLORS.put("offset_x", Colors.RED);
        COLORS.put("offset_y", Colors.GREEN);
        COLORS.put("offset_z", Colors.BLUE);

        ICONS.put("x", Icons.X);
        ICONS.put("y", Icons.Y);
        ICONS.put("z", Icons.Z);

        ICONS.put("pitch", Icons.VERTICAL);
        ICONS.put("headYaw", Icons.HORIZONTAL);

        ICONS.put("visible", Icons.VISIBLE);
        ICONS.put("texture", Icons.MATERIAL);
        ICONS.put("pose", Icons.POSE);
        ICONS.put("transform", Icons.ALL_DIRECTIONS);
        ICONS.put("color", Icons.BUCKET);
        ICONS.put("lighting", Icons.LIGHT);
        ICONS.put("actions", Icons.CONVERT);
        ICONS.put("shape_keys", Icons.HEART_ALT);
        ICONS.put("text", Icons.FONT);

        ICONS.put("stick_lx", Icons.LEFT_STICK);
        ICONS.put("stick_rx", Icons.RIGHT_STICK);
        ICONS.put("trigger_l", Icons.TRIGGER);
        ICONS.put("extra1_x", Icons.CURVES);
        ICONS.put("extra2_x", Icons.CURVES);
        ICONS.put("item_main_hand", Icons.LIMB);
        ICONS.put("item_off_hand", Icons.LIMB);
        ICONS.put("selected_slot", Icons.KEY_CAP);
        ICONS.put("is_using_item", Icons.POINTER);
        ICONS.put("using_hand", Icons.FIRST_PERSON);
        ICONS.put("use_time", Icons.TIME);
        ICONS.put("hand_swing_ticks", Icons.LIMB);
        ICONS.put("swing_hand", Icons.FIRST_PERSON);
        ICONS.put("mining", Icons.BLOCK);
        ICONS.put("mining_x", Icons.X);
        ICONS.put("mining_y", Icons.Y);
        ICONS.put("mining_z", Icons.Z);
        ICONS.put(ReplayKeyframes.FIRST_PERSON_MAIN_HAND, Icons.FIRST_PERSON);
        ICONS.put(ReplayKeyframes.FIRST_PERSON_OFF_HAND, Icons.FIRST_PERSON);
        ICONS.put("walk", Icons.LIMB);

        ICONS.put("user1", Icons.PARTICLE);

        ICONS.put("paused", Icons.TIME);
        ICONS.put("frequency", Icons.STOPWATCH);
        ICONS.put("count", Icons.BUCKET);

        ICONS.put("settings", Icons.GEAR);
    }

    public static Icon getIcon(String key) {
        String topLevel = StringUtils.fileName(key);

        return ICONS.getOrDefault(topLevel, Icons.NONE);
    }

    public static int getColor(String key) {
        String topLevel = StringUtils.fileName(key);

        if (topLevel.startsWith("pose_overlay")) {
            return COLORS.get("pose_overlay");
        }
        if (topLevel.startsWith("transform_overlay")) {
            return COLORS.get("transform_overlay");
        }

        if (COLORS.containsKey(topLevel)) {
            return COLORS.get(topLevel);
        }
        return Colors.BLUE;
    }

    public static boolean renderBackground(
            UIContext context,
            UIKeyframes keyframes,
            Clips camera,
            int clipOffset
    ) {
        if (!BBSSettings.audioWaveformVisibleInKeyframes.get()) {
            return false;
        }

        Scale scale = keyframes.getXAxis();
        boolean renderedOnce = false;

        for (Clip clip : camera.get()) {
            if (clip instanceof AudioClip audioClip) {
                Link link = audioClip.audio.get();

                if (link == null) {
                    continue;
                }

                SoundBuffer buffer = BBSModClient.getSounds().get(link, true);

                if (buffer == null || buffer.getWaveform() == null) {
                    continue;
                }

                Waveform wave = buffer.getWaveform();

                if (wave != null) {
                    int audioOffset = audioClip.offset.get();
                    float offset = audioClip.tick.get() - clipOffset;
                    int duration = Math.min((int) (wave.getDuration() * 20), clip.duration.get());

                    int x1 = (int) scale.to(offset);
                    int x2 = (int) scale.to(offset + duration);

                    wave.render(
                            context.batcher,
                            Colors.WHITE,
                            x1,
                            keyframes.area.y + 15,
                            x2 - x1,
                            20,
                            TimeUtils.toSeconds(audioOffset),
                            TimeUtils.toSeconds(audioOffset + duration)
                    );

                    renderedOnce = true;
                }
            }
        }

        return renderedOnce;
    }

    public static void renderRuler(
            UIContext context,
            UIKeyframes keyframes,
            UIClipsPanel clipsPanel,
            Clips camera,
            int clipOffset
    ) {
        Area area = keyframes.graphArea;
        int rulerBottom = TimelineRulerRenderer.getRulerBottom(area);

        if (rulerBottom <= area.y)
        {
            return;
        }

        context.batcher.clip(area.x, area.y, area.ex(), rulerBottom, context);

        renderRulerAudio(context, keyframes, camera, clipOffset, area, rulerBottom);
        renderRulerClipGradient(context, keyframes, clipsPanel, clipOffset, area, rulerBottom);

        context.batcher.unclip(context);
    }

    private static boolean renderRulerAudio(
            UIContext context,
            UIKeyframes keyframes,
            Clips camera,
            int clipOffset,
            Area area,
            int rulerBottom
    ) {
        if (!BBSSettings.audioWaveformVisibleInKeyframes.get()) {
            return false;
        }

        Scale scale = keyframes.getXAxis();
        boolean renderedOnce = false;
        int y = area.y + 1;
        int h = Math.max(1, rulerBottom - y - 1);

        for (Clip clip : camera.get()) {
            if (!(clip instanceof AudioClip audioClip)) {
                continue;
            }

            Link link = audioClip.audio.get();

            if (link == null) {
                continue;
            }

            SoundBuffer buffer = BBSModClient.getSounds().get(link, true);

            if (buffer == null || buffer.getWaveform() == null) {
                continue;
            }

            Waveform wave = buffer.getWaveform();
            int audioOffset = audioClip.offset.get();
            float offset = audioClip.tick.get() - clipOffset;
            int duration = Math.min((int) (wave.getDuration() * 20), clip.duration.get());
            int x1 = (int) scale.to(offset);
            int x2 = (int) scale.to(offset + duration);

            if (x2 <= area.x || x1 >= area.ex()) {
                continue;
            }

            wave.render(
                    context.batcher,
                    Colors.WHITE,
                    x1,
                    y,
                    x2 - x1,
                    h,
                    TimeUtils.toSeconds(audioOffset),
                    TimeUtils.toSeconds(audioOffset + duration)
            );

            renderedOnce = true;
        }

        return renderedOnce;
    }

    private static void renderRulerClipGradient(
            UIContext context,
            UIKeyframes keyframes,
            UIClipsPanel clipsPanel,
            int clipOffset,
            Area area,
            int rulerBottom
    ) {
        Clip clip = clipsPanel.getClip();

        if (clip == null || clip instanceof AudioClip || !BBSSettings.editorClipPreview.get()) {
            return;
        }

        Scale scale = keyframes.getXAxis();
        int x1 = (int) scale.to(clip.tick.get() - clipOffset);
        int x2 = (int) scale.to(clip.tick.get() + clip.duration.get() - clipOffset);

        if (x2 <= area.x || x1 >= area.ex()) {
            return;
        }

        int color = clipsPanel.clips.getFactory().getData(clip).color;
        int left = Math.max(area.x, x1);
        int right = Math.min(area.ex(), x2);
        int top = area.y + 1;
        int bottom = Math.max(top + 1, rulerBottom - 1);

        if (bottom <= top) {
            return;
        }

        context.batcher.gradientVBox(left, top, right, bottom, Colors.setA(color, 0.03F), Colors.setA(color, 0.78F));
        context.batcher.box(left, Math.max(top, bottom - 2), right, bottom, Colors.setA(color, 0.92F));
    }

    public UIReplaysEditor(UIFilmPanel filmPanel) {
        this.filmPanel = filmPanel;
        this.replayProperties = new UIReplayPropertiesPanel(filmPanel);
        this.replaysList = new UIReplaysListPanel(filmPanel, (l) -> this.setReplay(l.isEmpty() ? null : l.get(0), false, false), this.replayProperties.getFormConsumer());
        this.replayProperties.attachReplayList(this.replaysList);

        this.iconBar = new UIElement();
        this.iconBar.relative(this).x(0).y(0).w(CATEGORY_BAR_WIDTH).h(1F).column(0).stretch();

        this.iconBar.add(
                new UIRenderable(context -> {
                    /* Vertical category bar background spanning the full height (ported from bbs-fs 2.3.1+). */
                    Area area = this.iconBar.area;

                    /* Paint the full bar height (including behind the bottom-pinned action toggle) so the
                     * toggle sits on the same continuous bar as the category icons, with no distinct box. */
                    context.batcher.box(area.x, area.y, area.ex(), area.ey(), UIKeyframes.RULER_COLOR);

                    /* Active tab indicator: accent bar on the LEFT edge of the active icon. */
                    UIIcon activeIcon = this.actionsMode ? null : this.tabButtons.get(this.category);

                    if (activeIcon != null && activeIcon.getParent() != null) {
                        int color = BBSSettings.primaryColor.get();
                        Area iconArea = activeIcon.area;

                        context.batcher.box(iconArea.x, iconArea.y, iconArea.x + 2, iconArea.ey(), Colors.A100 | color);
                        context.batcher.box(iconArea.x + 2, iconArea.y, iconArea.ex(), iconArea.ey(), Colors.A75 | color);
                    }
                })
        );

        for (ReplayCategory category : ReplayCategory.values()) {
            UIIcon button = new UIIcon(category.icon, b -> this.setCategory(category));

            button.tooltip(category.tooltip, Direction.RIGHT);
            this.iconBar.add(button);
            this.tabButtons.put(category, button);
        }

        /* Toggle button: when on, all pose tabs auto-expand by default for any
         * replay that has not been visited yet (or has no saved tab state). */
        UIIcon expandPoseTabsButton = new UIIcon(Icons.ARROW_DOWN, b -> this.togglePoseTabsDefaultExpansion());

        expandPoseTabsButton.tooltip(UIKeys.FILM_REPLAY_EXPAND_POSE_TABS, Direction.RIGHT);
        this.iconBar.add(expandPoseTabsButton);

        this.actionsToggle = new UIIcon(Icons.ACTION, b -> this.toggleActionsMode());
        this.actionsToggle.iconColor(Colors.WHITE).hoverColor(Colors.WHITE).activeColor(Colors.WHITE);
        this.actionsToggle.tooltip(UIKeys.FILM_OPEN_ACTION_EDITOR, Direction.RIGHT);

        /* Action-editor toggle pinned to the bottom of the vertical category bar
         * (separate mode, not another keyframe tab) — like bbs-fs 2.3.1+.
         * It is added on top of the bar via bringBarToFront() below so the bar
         * background never covers it. */
        this.layoutActionsToggle();

        this.setCategory(ReplayCategory.PLAYER);

        this.keys()
                .register(Keys.REPLAYS_TAB_1, () -> this.setCategory(ReplayCategory.PLAYER))
                .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys()
                .register(Keys.REPLAYS_TAB_2, () -> this.setCategory(ReplayCategory.MODEL))
                .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys()
                .register(Keys.REPLAYS_TAB_3, () -> this.setCategory(ReplayCategory.POSE))
                .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys()
                .register(Keys.REPLAYS_TAB_4, () -> this.setCategory(ReplayCategory.FIRST_PERSON))
                .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys()
                .register(Keys.REPLAYS_TAB_5, () -> this.setCategory(ReplayCategory.IK))
                .category(UIKeys.FILM_REPLAY_TITLE);

        this.bringBarToFront();
        this.markContainer();
    }

    private void setCategory(ReplayCategory c) {
        boolean changed = this.category != c;

        this.category = c;

        if (this.actionsMode)
        {
            this.setActionsMode(false);
        }

        if (!changed && this.keyframeEditor != null)
        {
            this.updateActionsToggleState();

            return;
        }

        this.updateChannelsList();
    }

    @Override
    public void setVisible(boolean visible) {
        boolean wasVisible = this.isVisible();

        super.setVisible(visible);

        /* Returning to the replay editor (e.g. after toggling to the camera editor with `) must
         * rebuild the dope sheet — otherwise the keyframe panel comes back blank (no tracks / names)
         * until a category tab is re-clicked. Only on an actual hidden->visible transition. */
        if (visible && !wasVisible) {
            this.refreshChannelsOnVisible = true;
        }
    }

    public void refreshVisibleEditorState()
    {
        if (!this.isVisible())
        {
            return;
        }

        if (this.refreshChannelsOnVisible)
        {
            this.refreshChannelsOnVisible = false;
            this.updateChannelsList();
        }

        this.updateTimelineModeVisibility();
        this.resize();
    }

    /**
     * Toggle the "Expand pose tabs by default" setting. When turning ON we also
     * expand every pose tab in the current replay immediately so the user sees
     * the change. When turning OFF we leave the current state alone — the user
     * can collapse tabs manually if they want them collapsed right now.
     */
    private void togglePoseTabsDefaultExpansion() {
        if (BBSSettings.expandPoseTabsByDefault == null) {
            return;
        }

        BBSSettings.expandPoseTabsByDefault.toggle();

        if (BBSSettings.expandPoseTabsByDefault.get() && this.keyframeEditor != null && this.replay != null) {
            UIKeyframeDopeSheet dopeSheet = this.keyframeEditor.view.getDopeSheet();
            Set<String> expanded = new HashSet<>(dopeSheet.getExpandedPoseTabIds());

            for (UIKeyframeSheet parent : dopeSheet.getPoseTabParents()) {
                expanded.add(parent.id);
            }

            this.expandedPoseTabsByReplay.put(this.replay.getId(), expanded);
            this.updateChannelsList();
        }
    }

    public ReplayCategory getCategory() {
        return this.category;
    }

    public void pickPlayerCategory()
    {
        if (this.category != ReplayCategory.PLAYER)
        {
            this.setCategory(ReplayCategory.PLAYER);
        }
    }

    private int getLabelWidth() {
        return this.keyframeEditor != null ? this.keyframeEditor.view.getLabelWidth() : UIKeyframes.LABEL_WIDTH_DEFAULT;
    }

    public void setFilm(Film film) {
        this.savePoseTabState(this.replay);
        this.expandedPoseTabsByReplay.clear();
        this.film = film;
        this.filmPanel.getController().orbit.reset();

        if (film != null) {
            List<Replay> replays = film.replays.getList();
            int index = film.getId().equals(lastFilm) ? lastReplay : 0;

            if (!CollectionUtils.inRange(replays, index)) {
                index = 0;
            }

            this.replaysList.replays.refreshReplayList();
            this.setReplay(replays.isEmpty() ? null : replays.get(index), true, false);
        }
    }

    public Replay getReplay() {
        return this.replay;
    }

    public void setReplay(Replay replay) {
        this.setReplay(replay, true, false);
    }

    public void setReplay(Replay replay, boolean select, boolean resetOrbit) {
        this.filmPanel.getController().finishLivePlaybackRecordingSession();

        /* Leaving group-edit mode whenever a replay is (re-)selected. */
        this.categoryGroup = null;

        this.savePoseTabState(this.replay);
        this.replay = replay;

        if (resetOrbit) {
            this.filmPanel.getController().orbit.reset();
        }

        this.replayProperties.setReplay(replay);
        this.filmPanel.actionEditor.setClips(replay == null ? null : replay.actions);
        /* Mirror clip add / edit / remove across the cross-replay
         * selection. The provider is re-evaluated by the editor on every
         * mirror operation so it always reflects the current selection
         * — same pattern keyframe mirroring uses via
         * {@link #collectMirrorTargets()}. */
        this.filmPanel.actionEditor.setMirrorClipsProvider(this::collectActionMirrorClips);
        this.updateChannelsList();

        if (select && replay != null) {
            this.replaysList.replays.scrollToReplay(replay);

            /* Mirror the selection into the grid view too. In compact mode
             * the grid's per-column lists are independent UIReplayList
             * instances — the main `replays` field above is hidden in that
             * mode, so its scrollToReplay does nothing visible. Without this
             * call, alt-picking a replay from the 3D scene wouldn't paint
             * the selection highlight on any visible row.
             *
             * Safe to call unconditionally: when the grid has no columns
             * yet (list mode never built one) it short-circuits, and the
             * grid clears stale per-column selections on every call which
             * also doubles as ghost-selection cleanup. */
            if (this.replaysList.grid != null) {
                this.replaysList.grid.scrollToReplay(replay);
            }

            /* Scene-collection outliner is a third independent view (also a
             * UIReplayList). Without syncing it, alt-picking a replay from the
             * 3D scene wouldn't move the highlight while the scene view is open. */
            if (this.replaysList.scene != null) {
                this.replaysList.scene.scrollToReplay(replay);
            }
        }
    }

    /**
     * Switch the keyframe editor into "group mode" — the dope sheet shows the
     * three anchor-style channels (visible / color / transform) from the
     * given category group instead of any replay's keyframes.
     *
     * Keyframing here cascades to every replay whose {@link Replay#category}
     * matches via {@link mchorse.bbs_mod.film.BaseFilmController}.
     */
    public void setCategoryGroup(mchorse.bbs_mod.film.replays.ReplayCategoryGroup group) {
        /* Clear replay-side state so the editor doesn't try to render a
         * replay-specific panel underneath the group keyframes. */
        this.savePoseTabState(this.replay);
        this.replay = null;
        this.categoryGroup = group;

        this.replayProperties.setReplay(null);
        /* Bind the action editor to the GROUP's own action track so it opens
         * and edits there when a group is selected. Clips added here are
         * applied to every member replay at runtime (see
         * Replay.applyClientActions) without living in any member's track. */
        this.filmPanel.actionEditor.setClips(group == null ? null : group.actions);
        this.updateChannelsList();
    }

    public mchorse.bbs_mod.film.replays.ReplayCategoryGroup getCategoryGroup() {
        return this.categoryGroup;
    }

    public void moveReplay(double x, double y, double z) {
        if (this.replay != null) {
            int cursor = this.filmPanel.getCursor();

            this.replay.keyframes.x.insert(cursor, x);
            this.replay.keyframes.y.insert(cursor, y);
            this.replay.keyframes.z.insert(cursor, z);
        }
    }

    public void updateChannelsList() {
        UIKeyframes lastEditor = this.keyframeEditor != null ? this.keyframeEditor.view : null;

        if (this.keyframeEditor != null) {
            this.keyframeEditor.removeFromParent();
            this.keyframeEditor = null;
        }

        /* Group-edit mode: build a tiny dope sheet from the group's three
         * anchor-style channels and bail out before any replay-specific
         * track plumbing. Falls through cleanly to the existing flow if
         * the group has been cleared. */
        if (this.replay == null && this.categoryGroup != null) {
            this.buildGroupChannelsList(lastEditor);
            return;
        }

        if (this.replay == null) {
            return;
        }

        this.updateIKTab();

        List<UIKeyframeSheet> sheets = new ArrayList<>();
        Map<UIKeyframeSheet, List<UIKeyframeSheet>> poseTabs = new HashMap<>();
        Map<UIKeyframeSheet, Integer> poseTabDepths = new HashMap<>();
        boolean tabsEnabled = BBSSettings.editorReplayTabs.get();

        try {
            this.collectCuratedSheets(sheets, tabsEnabled);
            this.collectFirstPersonSheets(sheets, tabsEnabled);
            this.collectWalkSheet(sheets, tabsEnabled);
            this.collectFormPropertySheets(sheets, tabsEnabled, poseTabs, poseTabDepths);
            this.collectIKSheets(sheets, tabsEnabled);
        } catch (Exception e) {
            sheets.clear();
            poseTabs.clear();
            poseTabDepths.clear();

            this.collectCuratedSheets(sheets, false);
            this.collectWalkSheet(sheets, false);
        }

        this.keys.clear();

        for (UIKeyframeSheet sheet : sheets) {
            this.keys.add(sheet.isBoneTrack ? sheet.title.get() : StringUtils.fileName(sheet.id));
        }

        Set<String> disabled = BBSSettings.disabledSheets.get();

        sheets.removeIf(v -> {
            String filterKey = v.isBoneTrack ? v.title.get() : StringUtils.fileName(v.id);
            for (String s : disabled) {
                if (filterKey.equals(s) || v.id.equals(s) || v.id.endsWith("/" + s)) {
                    return true;
                }
            }

            return false;
        });

        Form lastForm = null;

        for (UIKeyframeSheet sheet : sheets) {
            Form form = sheet.property == null ? null : FormUtils.getForm(sheet.property);

            if (!Objects.equals(lastForm, form)) {
                sheet.separator = true;
            }

            lastForm = form;
        }

        /* Wire up multi-replay mirroring with a DYNAMIC resolver: the sibling
         * list is recomputed from the current row-level selection on every
         * mirror op (insert / value edit / delete / tick drag / pose
         * mutation). This is what makes the mirror survive multi-select
         * changes without requiring the user to re-click a keyframe —
         * Ctrl-clicking another replay updates the selection, and the next
         * edit immediately propagates to that replay. Channels are matched
         * by id and factory across both Replay.keyframes (xyz, yaw, walk,
         * items, armor, …) and Replay.properties (form-bound channels —
         * pose, transform, color, bone tracks, …). The resolver returns an
         * empty list in single-select mode, so the single-replay editing
         * path is untouched. */
        for (UIKeyframeSheet sheet : sheets) {
            sheet.siblingResolver((s) -> this.collectSiblingsFor(s, this.collectMirrorTargets()));
        }

        if (this.replay != null) {
            this.keyframeEditor = new UIKeyframeEditor(consumer
                    -> new UIFilmKeyframes(this.filmPanel.cameraEditor, consumer).absolute()
            )
                    .target(this.filmPanel.editArea)
                    .editPanelTopOffset(this.filmPanel::getEditPanelTopOffsetPx);
            this.keyframeEditor.relative(this).x(CATEGORY_BAR_WIDTH).y(0).w(1F, -CATEGORY_BAR_WIDTH).h(1F);
            this.keyframeEditor.setUndoId("replay_keyframe_editor");
            this.keyframeEditor.setTimelineVisible(this.timelineVisible && !this.actionsMode);
            this.keyframeEditor.setPropertiesVisible(this.propertiesVisible && !this.actionsMode);

            /* Vertical category bar is fixed-width; pin the action toggle to its bottom. */
            this.layoutActionsToggle();

            /* Reset */
            if (lastEditor != null) {
                this.keyframeEditor.view.copyViewport(lastEditor);
            }

            this.keyframeEditor.view.rulerRenderer(context ->
                    renderRuler(context, this.keyframeEditor.view, this.filmPanel.cameraEditor, this.film.camera, 0)
            );
            this.keyframeEditor.view.duration(() -> this.film.camera.calculateDuration());
            this.keyframeEditor.view.context(menu -> {
                if (this.replay.form.get() instanceof ModelForm modelForm) {
                    int mouseY = this.getContext().mouseY;
                    UIKeyframeSheet sheet = this.keyframeEditor.view.getGraph().getSheet(mouseY);

                    if (sheet != null
                            && sheet.channel.getFactory() == KeyframeFactories.POSE
                            && sheet.id.equals("pose")) {
                        menu.action(Icons.POSE, UIKeys.FILM_REPLAY_CONTEXT_ANIMATION_TO_KEYFRAMES, () -> {
                            ModelInstance model = ModelFormRenderer.getModel(modelForm);

                            if (model != null) {
                                UIOverlay.addOverlay(
                                        this.getContext(),
                                        new UIAnimationToPoseOverlayPanel(
                                                (animationKey, onlyKeyframes, length, step) -> {
                                                    int current = this.filmPanel.getCursor();
                                                    IEntity entity = this.filmPanel.getController().getCurrentEntity();

                                                    UIReplaysEditorUtils.animationToPoseKeyframes(
                                                            this.keyframeEditor,
                                                            sheet,
                                                            modelForm,
                                                            entity,
                                                            current,
                                                            animationKey,
                                                            onlyKeyframes,
                                                            length,
                                                            step
                                                    );
                                                },
                                                modelForm,
                                                sheet
                                        ),
                                        200,
                                        197
                                );
                            }
                        });
                    }

                    boolean isPoseTrack
                            = sheet != null
                            && sheet.channel.getFactory() == KeyframeFactories.POSE
                            && (sheet.id.equals("pose")
                            || sheet.id.endsWith(FormUtils.PATH_SEPARATOR + "pose"))
                            && !sheet.id.contains("pose_overlay");

                    Form sheetForm = sheet != null && sheet.property != null ? FormUtils.getForm(sheet.property) : null;
                    boolean limbTracksOn = sheetForm instanceof ModelForm m && m.boneTracks.get();

                    if (isPoseTrack && sheet.selection.hasAny() && limbTracksOn) {
                        ModelForm poseModelForm = sheetForm instanceof ModelForm m ? m : modelForm;
                        menu.action(Icons.LIMB, UIKeys.FILM_REPLAY_CONTEXT_POSES_TO_LIMBS, () -> {
                            UIReplaysEditorUtils.posesToLimbTracks(this.replay, sheet, poseModelForm);

                            sheet.selection.removeSelected();
                            this.updateChannelsList();
                        });
                    }

                    boolean isLimbTrack
                            = sheet != null
                            && sheet.channel.getFactory() == KeyframeFactories.POSE_TRANSFORM
                            && PerLimbService.isPoseBoneChannel(sheet.id);

                    if (isLimbTrack && sheet.selection.hasAny()) {
                        menu.action(Icons.POSE, UIKeys.FILM_REPLAY_CONTEXT_LIMBS_TO_POSE, () -> {
                            UIReplaysEditorUtils.limbTracksToPose(this.replay, sheet);

                            sheet.selection.removeSelected();
                            this.updateChannelsList();
                        });
                    }
                }

                if (this.keyframeEditor.view.getGraph() instanceof UIKeyframeDopeSheet) {
                    menu.action(Icons.FILTER, UIKeys.FILM_REPLAY_FILTER_SHEETS, () -> {
                        Set<String> disabledSet = BBSSettings.disabledSheets.get();
                        Map<String, Integer> keyToColor = new HashMap<>();
                        for (UIKeyframeSheet sheet : this.keyframeEditor.view.getGraph().getSheets()) {
                            String k = sheet.isBoneTrack
                                    ? sheet.title.get()
                                    : StringUtils.fileName(sheet.id);
                            keyToColor.put(k, sheet.color);
                        }
                        UIKeyframeSheetFilterOverlayPanel panel = new UIKeyframeSheetFilterOverlayPanel(
                                disabledSet,
                                this.keys,
                                keyToColor
                        );

                        UIOverlay.addOverlay(this.getContext(), panel, 240, 0.9F);

                        panel.onClose(e -> {
                            BBSSettings.disabledSheets.set(disabledSet);
                            this.updateChannelsList();
                        });
                    });
                }
            });

            for (UIKeyframeSheet sheet : sheets) {
                this.keyframeEditor.view.addSheet(sheet);
            }

            String replayId = this.replay == null ? "" : this.replay.getId();
            Set<String> expandedPoseIds;

            if (this.expandedPoseTabsByReplay.containsKey(replayId)) {
                expandedPoseIds = this.expandedPoseTabsByReplay.get(replayId);
            } else if (BBSSettings.expandPoseTabsByDefault != null && BBSSettings.expandPoseTabsByDefault.get()) {
                /* No saved tab state for this replay yet — auto-expand every
                 * pose tab so the user sees them open by default. */
                expandedPoseIds = new HashSet<>();
                for (UIKeyframeSheet parent : poseTabs.keySet()) {
                    expandedPoseIds.add(parent.id);
                }
            } else {
                expandedPoseIds = Collections.emptySet();
            }

            this.keyframeEditor.view.getDopeSheet().configurePoseTabs(poseTabs, poseTabDepths, expandedPoseIds);

            this.add(this.keyframeEditor);
            /* Icon bar AND the action toggle on top so they overlay the track-names column, and so
             * the bottom-pinned toggle stays clickable (otherwise the re-added bar covers it and the
             * first click lands on the bar/track instead of the toggle). */
            this.bringBarToFront();
        }

        this.resize();
        this.updateTimelineModeVisibility();

        if (this.keyframeEditor != null && lastEditor == null) {
            this.keyframeEditor.view.resetView();
        }
    }

    /**
     * Other replays (excluding the active one) whose channel edits should
     * mirror the active sheet. Empty when only the active replay is
     * selected — keeps every existing single-select edit path untouched.
     */
    /**
     * Action-clip tracks ({@code replay.actions}) of every other replay
     * in the current cross-replay selection. Returned to the action
     * editor as a {@link java.util.function.Supplier} so it always
     * reflects the live selection — add a clip while two replays are
     * selected and the second one gets a mirror; deselect the second
     * before the next edit and the mirror simply stops propagating
     * (the listener's lookup misses).
     */
    private java.util.List<mchorse.bbs_mod.utils.clips.Clips> collectActionMirrorClips() {
        List<Replay> targets = this.collectMirrorTargets();

        if (targets.isEmpty()) {
            return Collections.emptyList();
        }

        java.util.List<mchorse.bbs_mod.utils.clips.Clips> result = new ArrayList<>(targets.size());

        for (Replay other : targets) {
            if (other != null && other.actions != null) {
                result.add(other.actions);
            }
        }

        return result;
    }

    private List<Replay> collectMirrorTargets() {
        if (this.replay == null || this.replaysList == null || this.replaysList.replays == null) {
            return Collections.emptyList();
        }

        /* Grid view scopes selection per-column — the hidden full-tree
         * `replays` list never receives those clicks, so reading selection
         * from it always reports <=1 replay in grid mode. Pull from the grid
         * aggregate instead so multi-replay keyframe / lock mirroring works
         * across cross-column selections built with Shift/Ctrl. */
        int viewMode = BBSSettings.replayListViewMode.get();
        List<Replay> selected;

        if (viewMode == 1 && this.replaysList.grid != null)
        {
            selected = this.replaysList.grid.getAllSelectedReplays();
        }
        else if (viewMode == 2)
        {
            selected = this.replaysList.scene.getSelectedReplays();
        }
        else
        {
            selected = this.replaysList.replays.getSelectedReplays();
        }

        if (selected.size() <= 1) {
            return Collections.emptyList();
        }

        List<Replay> targets = new ArrayList<>(selected.size() - 1);

        for (Replay other : selected) {
            if (other != this.replay) {
                targets.add(other);
            }
        }

        return targets;
    }

    public List<Replay> getLivePlaybackRecordingTargets() {
        if (this.replay == null) {
            return Collections.emptyList();
        }

        List<Replay> targets = new ArrayList<>();

        targets.add(this.replay);
        targets.addAll(this.collectMirrorTargets());

        return targets;
    }

    /**
     * Sibling channels to mirror this sheet's edits to. Every channel id is
     * tried against both {@code Replay.keyframes} (xyz, yaw, walk, items,
     * armor, …) and {@code Replay.properties} (form-bound channels — pose,
     * transform, color, shape_keys, bone tracks, …). Siblings whose factory
     * doesn't match the active sheet are skipped, so mismatched forms /
     * absent properties never crash and never produce phantom mirror data.
     */
    private List<KeyframeChannel> collectSiblingsFor(UIKeyframeSheet sheet, List<Replay> targets) {
        if (targets.isEmpty() || sheet == null || sheet.id == null) {
            return Collections.emptyList();
        }

        List<KeyframeChannel> siblings = new ArrayList<>(targets.size());

        for (Replay other : targets) {
            KeyframeChannel sibling = findSiblingChannel(other, sheet);

            if (sibling != null) {
                siblings.add(sibling);
            }
        }

        return siblings;
    }

    /**
     * Find the channel on {@code other} that matches {@code sheet} by id
     * and factory. Tries {@code Replay.keyframes} first (covers every
     * built-in id like {@code item_main_hand}, {@code x}, {@code walk}),
     * then {@code Replay.properties.getOrCreate} for form-bound channels
     * that the other replay's form naturally exposes (pose, transform,
     * color, bone tracks, …). If neither resolves — common case: other
     * replay has a different / simpler form so the active form-bound path
     * doesn't exist on it — falls through to a force-create on
     * {@code Replay.properties} with the active sheet's factory. This is
     * what makes pose mirroring "always work" across multi-selected
     * replays with mismatched form structures: data lands somewhere
     * stable, plays back when the form supports it, and stays inert
     * (skipped by {@code applyProperty}) when it doesn't. Returns
     * {@code null} only when a colliding channel with a different factory
     * is already parked at the id — never overwritten, no surprises.
     */
    private static KeyframeChannel findSiblingChannel(Replay other, UIKeyframeSheet sheet) {
        String id = sheet.id;
        mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory expected = sheet.channel.getFactory();

        if (other.keyframes.get(id) instanceof KeyframeChannel ch && ch.getFactory() == expected) {
            return ch;
        }

        Form otherForm = other.form.get();

        if (otherForm != null) {
            KeyframeChannel ch = other.properties.getOrCreate(otherForm, id);

            if (ch != null && ch.getFactory() == expected) {
                return ch;
            }
        }

        /* Force-create the property channel with the active sheet's
         * factory. registerChannel returns the existing channel if one
         * already sits at this id — we filter that case via the factory
         * check below to avoid overwriting a wrong-factory channel. */
        KeyframeChannel forced = other.properties.registerChannel(id, expected);

        if (forced != null && forced.getFactory() == expected) {
            return forced;
        }

        return null;
    }

    /**
     * Build a small dope sheet for the currently-selected category group.
     * Shares the same UIKeyframeEditor plumbing (cursor sync, undo, viewport)
     * as the replay editor — just with three sheets instead of dozens.
     */
    private void buildGroupChannelsList(UIKeyframes lastEditor) {
        mchorse.bbs_mod.film.replays.ReplayCategoryGroup group = this.categoryGroup;

        if (group == null) {
            return;
        }

        List<UIKeyframeSheet> sheets = new ArrayList<>();
        int visibleColor = COLORS.getOrDefault("visible", Colors.WHITE & Colors.RGB);
        int transformColor = COLORS.getOrDefault("transform", Colors.GREEN);
        int colorColor = COLORS.getOrDefault("color", Colors.INACTIVE);

        UIKeyframeSheet visibleSheet = new UIKeyframeSheet(
                "visible",
                IKey.constant("visible"),
                visibleColor,
                false,
                group.visible,
                null
        );
        Icon visibleIcon = ICONS.get("visible");
        if (visibleIcon != null) {
            visibleSheet.icon(visibleIcon);
        }
        sheets.add(visibleSheet);

        UIKeyframeSheet transformSheet = new UIKeyframeSheet(
                "transform",
                IKey.constant("transform"),
                transformColor,
                false,
                group.transform,
                null
        );
        sheets.add(transformSheet);

        UIKeyframeSheet colorSheet = new UIKeyframeSheet(
                "color",
                IKey.constant("color"),
                colorColor,
                false,
                group.color,
                null
        );
        sheets.add(colorSheet);

        this.keys.clear();
        for (UIKeyframeSheet sheet : sheets) {
            this.keys.add(sheet.id);
        }

        this.keyframeEditor = new UIKeyframeEditor(consumer
                -> new UIFilmKeyframes(this.filmPanel.cameraEditor, consumer).absolute()
        )
                .target(this.filmPanel.editArea)
                .editPanelTopOffset(this.filmPanel::getEditPanelTopOffsetPx);
        this.keyframeEditor.relative(this).x(CATEGORY_BAR_WIDTH).y(0).w(1F, -CATEGORY_BAR_WIDTH).h(1F);
        this.keyframeEditor.setUndoId("replay_group_keyframe_editor");
        this.keyframeEditor.setTimelineVisible(this.timelineVisible && !this.actionsMode);
        this.keyframeEditor.setPropertiesVisible(this.propertiesVisible && !this.actionsMode);

        this.layoutActionsToggle();

        if (lastEditor != null) {
            this.keyframeEditor.view.copyViewport(lastEditor);
        }

        this.keyframeEditor.view.duration(() -> this.film.camera.calculateDuration());

        for (UIKeyframeSheet sheet : sheets) {
            this.keyframeEditor.view.addSheet(sheet);
        }

        this.keyframeEditor.view.getDopeSheet().configurePoseTabs(
                java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(),
                java.util.Collections.emptySet()
        );

        this.add(this.keyframeEditor);

        if (this.iconBar.getParent() != null) {
            this.iconBar.removeFromParent();
        }
        this.add(this.iconBar);

        this.resize();
        this.updateTimelineModeVisibility();

        if (lastEditor == null) {
            this.keyframeEditor.view.resetView();
        }
    }

    private void collectCuratedSheets(List<UIKeyframeSheet> sheets, boolean tabsEnabled) {
        if (!tabsEnabled || this.category == ReplayCategory.PLAYER) {
            for (String key : ReplayKeyframes.CURATED_CHANNELS) {
                BaseValue value = this.replay.keyframes.get(key);
                KeyframeChannel channel = (KeyframeChannel) value;

                sheets.add(
                        new UIKeyframeSheet(getColor(key), false, channel, null).icon(ICONS.get(key))
                );
            }
        }
    }

    private void collectFirstPersonSheets(List<UIKeyframeSheet> sheets, boolean tabsEnabled) {
        if (!tabsEnabled || this.category != ReplayCategory.FIRST_PERSON) {
            return;
        }

        for (String key : FIRST_PERSON_CHANNELS) {
            BaseValue value = this.replay.keyframes.get(key);

            if (value instanceof KeyframeChannel channel) {
                sheets.add(
                        new UIKeyframeSheet(getColor(key), false, channel, null).icon(ICONS.get(key))
                );
            }
        }
    }

    private void collectWalkSheet(List<UIKeyframeSheet> sheets, boolean tabsEnabled) {
        if (tabsEnabled && this.category != ReplayCategory.POSE) {
            return;
        }

        BaseValue value = this.replay.keyframes.get("walk");

        if (value instanceof KeyframeChannel channel) {
            sheets.add(
                    new UIKeyframeSheet(getColor("walk"), false, channel, null).icon(ICONS.get("walk"))
            );
        }
    }

    private void collectFormPropertySheets(
            List<UIKeyframeSheet> sheets,
            boolean tabsEnabled,
            Map<UIKeyframeSheet, List<UIKeyframeSheet>> poseTabs,
            Map<UIKeyframeSheet, Integer> poseTabDepths
    ) {
        Form lastForm = null;
        List<UIKeyframeSheet> formSheets = new ArrayList<>();

        Form rootForm = this.replay.form.get();

        for (String key : FormUtils.collectPropertyPaths(rootForm)) {
            BaseValueBasic formProperty = FormUtils.getProperty(rootForm, key);

            if (formProperty == null) {
                continue;
            }

            KeyframeChannel property = this.replay.properties.getOrCreate(rootForm, key);
            String name = StringUtils.fileName(key);
            boolean isPose = FormUtils.isPoseProperty(name);

            if (property != null
                    && (!tabsEnabled
                    || (this.category == ReplayCategory.MODEL && !isPose)
                    || (this.category == ReplayCategory.POSE && isPose))) {
                Form form = formProperty.getParent() instanceof Form ? (Form) formProperty.getParent() : null;

                if (form == null) {
                    continue;
                }

                if (form != lastForm) {
                    if (lastForm != null) {
                        this.flushForm(sheets, formSheets, lastForm, tabsEnabled, poseTabs, poseTabDepths);
                    }

                    lastForm = form;
                }

                UIKeyframeSheet sheet = new UIKeyframeSheet(
                        getColor(key),
                        false,
                        property,
                        formProperty
                );

                formSheets.add(sheet.icon(getIcon(key)));
            }
        }

        if (lastForm != null) {
            this.flushForm(sheets, formSheets, lastForm, tabsEnabled, poseTabs, poseTabDepths);
        }
    }

    /** IK tracks live in their own category; they are not form properties, so collect them by walking the form tree. */
    private void collectIKSheets(List<UIKeyframeSheet> sheets, boolean tabsEnabled) {
        if (tabsEnabled && this.category != ReplayCategory.IK) {
            return;
        }

        this.collectIKSheets(sheets, this.replay.form.get());
    }

    private void collectIKSheets(List<UIKeyframeSheet> sheets, Form form) {
        if (form == null) {
            return;
        }

        if (form instanceof ModelForm modelForm) {
            UIReplaysEditorUtils.addIKControlSheet(modelForm, this.replay.properties, sheets);
            UIReplaysEditorUtils.addIKTargetSheets(modelForm, this.replay.properties, sheets);
            UIReplaysEditorUtils.addPoleTargetSheets(modelForm, this.replay.properties, sheets);
        }

        for (BodyPart part : form.parts.getAllTyped()) {
            this.collectIKSheets(sheets, part.getForm());
        }
    }

    /** Show the IK tab only when the record actually has IK; bounce an active IK category back to Model when it does not. */
    private void updateIKTab() {
        UIIcon button = this.tabButtons.get(ReplayCategory.IK);

        if (button == null) {
            return;
        }

        boolean hasIK = this.formHasIK(this.replay.form.get());
        boolean present = button.getParent() != null;

        if (hasIK && !present) {
            this.iconBar.add(button);
            this.iconBar.resize();
        } else if (!hasIK && present) {
            button.removeFromParent();
            this.iconBar.resize();
        }

        if (!hasIK && this.category == ReplayCategory.IK) {
            this.category = ReplayCategory.MODEL;
        }
    }

    private boolean formHasIK(Form form) {
        if (form == null) {
            return false;
        }

        if (form instanceof ModelForm modelForm) {
            ModelInstance model = ModelFormRenderer.getModel(modelForm);

            if (model != null) {
                model.form = modelForm;

                if (!ModelIKRuntime.getControllers(model).isEmpty()) {
                    return true;
                }
            }
        }

        for (BodyPart part : form.parts.getAllTyped()) {
            if (this.formHasIK(part.getForm())) {
                return true;
            }
        }

        return false;
    }

    private void flushForm(
            List<UIKeyframeSheet> sheets,
            List<UIKeyframeSheet> formSheets,
            Form form,
            boolean tabsEnabled,
            Map<UIKeyframeSheet, List<UIKeyframeSheet>> poseTabs,
            Map<UIKeyframeSheet, Integer> poseTabDepths
    ) {
        String path = FormUtils.getPath(form);
        String poseId = path.isEmpty() ? "pose" : path + FormUtils.PATH_SEPARATOR + "pose";
        UIKeyframeSheet poseSheet = null;

        for (UIKeyframeSheet sheet : formSheets)
        {
            if (poseId.equals(sheet.id) && sheet.channel.getFactory() == KeyframeFactories.POSE)
            {
                poseSheet = sheet;
                break;
            }
        }

        List<UIKeyframeSheet> orderedFormSheets = new ArrayList<>(formSheets);
        formSheets.clear();

        if (form instanceof ModelForm modelForm) {
            if (!tabsEnabled || this.category == ReplayCategory.MODEL) {
                List<UIKeyframeSheet> physicsSheets = new ArrayList<>();
                UIReplaysEditorUtils.addPhysicsTargetSheets(modelForm, this.replay.properties, physicsSheets);
                orderedFormSheets.addAll(physicsSheets);
            }

            if (!tabsEnabled || this.category == ReplayCategory.POSE) {
                List<UIKeyframeSheet> boneSheets = new ArrayList<>();
                Map<String, Integer> depthBySheetId = new HashMap<>();
                UIReplaysEditorUtils.addBoneTrackSheets(modelForm, this.replay.properties, boneSheets, depthBySheetId);

                for (UIKeyframeSheet boneSheet : boneSheets)
                {
                    Integer depth = depthBySheetId.get(boneSheet.id);
                    poseTabDepths.put(boneSheet, depth == null ? 0 : depth);
                }

                if (poseSheet != null && !boneSheets.isEmpty())
                {
                    poseTabs.put(poseSheet, boneSheets);

                    int poseIndex = orderedFormSheets.indexOf(poseSheet);

                    if (poseIndex >= 0)
                    {
                        orderedFormSheets.addAll(poseIndex + 1, boneSheets);
                    }
                    else
                    {
                        orderedFormSheets.addAll(boneSheets);
                    }
                }
                else
                {
                    orderedFormSheets.addAll(boneSheets);
                }
            }
        }

        sheets.addAll(orderedFormSheets);
    }

    private void savePoseTabState(Replay replay)
    {
        if (replay == null || this.keyframeEditor == null)
        {
            return;
        }

        this.expandedPoseTabsByReplay.put(replay.getId(), this.keyframeEditor.view.getDopeSheet().getExpandedPoseTabIds());
    }

    /**
     * Re-applies keyframe parameters panel position (e.g. after layout lock
     * toggle).
     */
    public void refreshEditPanelOffset() {
        if (this.keyframeEditor != null) {
            this.keyframeEditor.refreshEditPanelOffset();
        }

        if (this.replaysList != null)
        {
            this.replaysList.refreshEditPanelOffset();
        }

        if (this.replayProperties != null)
        {
            this.replayProperties.refreshEditPanelOffset();
        }
    }

    public void setTimelineVisible(boolean visible)
    {
        this.timelineVisible = visible;
        this.updateTimelineModeVisibility();
    }

    public void setPropertiesVisible(boolean visible)
    {
        this.propertiesVisible = visible;
        this.updateTimelineModeVisibility();
    }

    public void attachActionTimeline(UIClipsPanel actionTimeline)
    {
        this.actionTimeline = actionTimeline;
        actionTimeline.relative(this).x(CATEGORY_BAR_WIDTH).y(0).w(1F, -CATEGORY_BAR_WIDTH).h(1F);
        this.add(actionTimeline);
        this.bringBarToFront();
        this.updateTimelineModeVisibility();
    }

    private void toggleActionsMode()
    {
        this.setActionsMode(!this.actionsMode);
    }

    public void setActionsMode(boolean actionsMode)
    {
        if (this.actionsMode == actionsMode)
        {
            this.updateActionsToggleState();

            return;
        }

        this.actionsMode = actionsMode;
        this.updateTimelineModeVisibility();
        this.updateActionsToggleState();
    }

    private void updateTimelineModeVisibility()
    {
        boolean keyframes = !this.actionsMode;

        if (this.keyframeEditor != null)
        {
            this.keyframeEditor.setTimelineVisible(this.timelineVisible && keyframes);
            this.keyframeEditor.setPropertiesVisible(this.propertiesVisible && keyframes);
        }

        if (this.actionTimeline != null)
        {
            this.actionTimeline.setVisible((this.timelineVisible || this.propertiesVisible) && this.actionsMode);
            this.actionTimeline.setTimelineVisible(this.timelineVisible && this.actionsMode);
            this.actionTimeline.setPropertiesVisible(this.propertiesVisible && this.actionsMode);
        }

        this.updateActionsToggleState();
    }

    private void updateActionsToggleState()
    {
        if (this.actionsToggle != null)
        {
            this.actionsToggle.active(this.actionsMode);
        }
    }

    private void bringBarToFront()
    {
        if (this.iconBar.getParent() != null)
        {
            this.iconBar.removeFromParent();
        }

        this.add(this.iconBar);

        /* Keep the bottom-pinned action toggle on top of the bar background. */
        if (this.actionsToggle != null)
        {
            if (this.actionsToggle.getParent() != null)
            {
                this.actionsToggle.removeFromParent();
            }

            this.add(this.actionsToggle);
            this.layoutActionsToggle();
        }
    }

    private void layoutActionsToggle()
    {
        if (this.actionsToggle != null)
        {
            this.actionsToggle.relative(this).x(0).y(1F, -20).wh(CATEGORY_BAR_WIDTH, 20);
        }
    }

    public void pickForm(Form form, String bone) {
        UIReplaysEditorUtils.pickForm(this.keyframeEditor, this.filmPanel, form, bone);
    }

    public boolean clickViewport(UIContext context, Area area) {
        /* Duplicator tool: left-click in the viewport drops a deep-clone of
         * the currently-selected replay onto the clicked block surface, with
         * every position keyframe shifted by (click - first_position) so the
         * duplicate's motion path is identical, just translated. Intercepts
         * before the regular click pipeline so it can't conflict with gizmo
         * dragging or stencil-pick selection. Stays on after the drop so the
         * user can place multiple copies — toggle the button to leave. */
        UIFilmPreview previewBar = this.filmPanel.preview;

        if (previewBar != null
            && previewBar.duplicatorActive
            && context.mouseButton == 0
            && area.isInside(context))
        {
            Replay source = this.replay;

            if (source == null || this.film == null)
            {
                return true;
            }

            World world = MinecraftClient.getInstance().world;
            Camera camera = this.filmPanel.getCamera();

            if (world == null || camera == null)
            {
                return true;
            }

            BlockHitResult hit = RayTracing.rayTrace(
                world,
                RayTracing.fromVector3d(camera.position),
                RayTracing.fromVector3f(
                    CameraUtils.getMouseDirection(
                        camera.projection,
                        camera.view,
                        context.mouseX,
                        context.mouseY,
                        area.x,
                        area.y,
                        area.w,
                        area.h
                    )
                ),
                256F
            );

            if (hit.getType() == HitResult.Type.MISS)
            {
                /* No block under the cursor — silently no-op so the user
                 * doesn't get a phantom duplicate floating mid-air. */
                return true;
            }

            /* Duplicate from the source's current visible position, not its
             * first recorded keyframe, so the clicked point becomes exactly
             * where the replay appears under the playhead. */
            int tick = this.filmPanel.getCursor();
            double ox = source.keyframes.x.interpolate(tick);
            double oy = source.keyframes.y.interpolate(tick);
            double oz = source.keyframes.z.interpolate(tick);

            double tx = hit.getPos().x - ox;
            double ty = hit.getPos().y - oy;
            double tz = hit.getPos().z - oz;

            Replay copy = new Replay(String.valueOf(this.film.replays.getList().size()));
            copy.copy(source);

            translateKeyframeChannel(copy.keyframes.x, tx);
            translateKeyframeChannel(copy.keyframes.y, ty);
            translateKeyframeChannel(copy.keyframes.z, tz);

            /* If after the copy the destination channel ended up empty,
             * insert a single keyframe at the click site so the duplicate
             * has an anchored position rather than collapsing to 0,0,0. */
            ensureKeyframe(copy.keyframes.x, hit.getPos().x);
            ensureKeyframe(copy.keyframes.y, hit.getPos().y);
            ensureKeyframe(copy.keyframes.z, hit.getPos().z);

            this.film.replays.preNotify();
            this.film.replays.add(copy);
            this.film.replays.sync();
            this.film.replays.postNotify();

            this.replaysList.replays.refreshReplayList();
            this.setReplay(copy, true, false);
            this.filmPanel.getController().createEntities();
            this.updateChannelsList();

            return true;
        }

        StencilFormFramebuffer stencil = this.filmPanel.getController().getStencil();

        if (area.isInside(context) && context.mouseButton == 2 && this.filmPanel.getController().orbit.enabled) {
            this.filmPanel.getController().orbit.start(context);

            return true;
        }

        /* In orbit mode left-drag rotates the camera anywhere, even over a form.
         * The form selection is deferred to release, so a click still selects but a
         * drag orbits instead of being swallowed by the form under the cursor. */
        if (area.isInside(context) && context.mouseButton == 0 && this.filmPanel.getController().orbit.enabled) {
            this.pendingPick = stencil.hasPicked() ? stencil.getPicked() : null;
            this.filmPanel.getController().orbit.start(context);

            return true;
        }

        if (stencil.hasPicked()) {
            Pair<Form, String> pair = stencil.getPicked();

            if (pair != null && (context.mouseButton < 2 || (context.mouseButton == 2 && Window.isCtrlPressed()))) {
                if (!this.isVisible()) {
                    this.filmPanel.showPanel(this);
                }

                if (UIReplaysEditorUtils.pickFormWithOffers(context, pair, (form, bone, insert) ->
                        UIReplaysEditorUtils.pickForm(this.keyframeEditor, this.filmPanel, form, bone, insert))) {
                    return true;
                }
            }
        } else if (context.mouseButton == 1 && this.isVisible()) {
            World world = MinecraftClient.getInstance().world;
            Camera camera = this.filmPanel.getCamera();

            BlockHitResult blockHitResult = RayTracing.rayTrace(
                    world,
                    RayTracing.fromVector3d(camera.position),
                    RayTracing.fromVector3f(
                            CameraUtils.getMouseDirection(
                                    camera.projection,
                                    camera.view,
                                    context.mouseX,
                                    context.mouseY,
                                    area.x,
                                    area.y,
                                    area.w,
                                    area.h
                            )
                    ),
                    256F
            );

            if (blockHitResult.getType() != HitResult.Type.MISS) {
                Vector3d vec = new Vector3d(
                        blockHitResult.getPos().x,
                        blockHitResult.getPos().y,
                        blockHitResult.getPos().z
                );

                if (Window.isShiftPressed()) {
                    vec = new Vector3d(
                            Math.floor(vec.x) + 0.5D,
                            Math.round(vec.y),
                            Math.floor(vec.z) + 0.5D
                    );
                }

                final Vector3d finalVec = vec;

                context.replaceContextMenu(menu -> {
                    float pitch = 0F;
                    float yaw = MathUtils.toDeg(camera.rotation.y);

                    menu.action(Icons.ADD, UIKeys.FILM_REPLAY_CONTEXT_ADD, ()
                            -> this.replaysList.replays.addReplay(finalVec, pitch, yaw)
                    );
                    menu.action(Icons.POINTER, UIKeys.FILM_REPLAY_CONTEXT_MOVE_HERE, ()
                            -> this.moveReplay(finalVec.x, finalVec.y, finalVec.z)
                    );
                });

                return true;
            }
        }

        if (area.isInside(context) && this.filmPanel.getController().orbit.enabled) {
            this.filmPanel.getController().orbit.start(context);

            return true;
        }

        return false;
    }

    private void jumpToNearestPoseBoneKeyframe(String bone)
    {
        if (bone == null || bone.isEmpty() || this.category != ReplayCategory.POSE || this.keyframeEditor == null)
        {
            return;
        }

        UIKeyframeDopeSheet dopeSheet = this.keyframeEditor.view.getDopeSheet();

        if (dopeSheet.getExpandedPoseTabIds().isEmpty())
        {
            return;
        }

        int currentTick = this.filmPanel.getCursor();
        Keyframe nearest = null;
        float nearestDistance = Float.MAX_VALUE;

        for (UIKeyframeSheet sheet : this.keyframeEditor.view.getGraph().getSheets())
        {
            if (!sheet.isBoneTrack)
            {
                continue;
            }

            PerLimbService.PoseBonePath path = PerLimbService.parsePoseBonePath(sheet.id);

            if (path == null || !bone.equals(path.bone()))
            {
                continue;
            }

            for (Object object : sheet.channel.getKeyframes())
            {
                Keyframe keyframe = (Keyframe) object;
                float distance = Math.abs(keyframe.getTick() - currentTick);

                if (distance < nearestDistance)
                {
                    nearest = keyframe;
                    nearestDistance = distance;
                }
            }
        }

        if (nearest != null)
        {
            this.filmPanel.setCursor(Math.max(0, Math.round(nearest.getTick())));
        }
    }

    public void releaseViewport(UIContext context, boolean dragged) {
        Pair<Form, String> pending = this.pendingPick;

        this.pendingPick = null;

        if (pending == null || dragged || context.mouseButton != 0) {
            return;
        }

        if (!this.isVisible()) {
            this.filmPanel.showPanel(this);
        }

        UIReplaysEditorUtils.pickFormWithOffers(context, pending, (form, bone, insert) ->
                UIReplaysEditorUtils.pickForm(this.keyframeEditor, this.filmPanel, form, bone, insert));
    }

    public void clearPendingViewportPick()
    {
        this.pendingPick = null;
    }

    /* ------------------------------------------------------------------ *
     * Duplicator-tool helpers. Kept package-private so the (small, focused)
     * keyframe-translation logic lives next to the click handler that uses
     * it without bloating Replay or KeyframeChannel with editor-specific
     * conveniences.
     * ------------------------------------------------------------------ */

    /** Add {@code delta} to every keyframe value in the channel in-place.
     *  Empty channels are left alone — see {@link #ensureKeyframe}. */
    private static void translateKeyframeChannel(KeyframeChannel<Double> channel, double delta)
    {
        if (delta == 0D)
        {
            return;
        }

        for (Keyframe<Double> kf : channel.getKeyframes())
        {
            Double v = kf.getValue();
            kf.setValue((v == null ? 0D : v) + delta);
        }
    }

    /** If the channel has no keyframes, insert one at tick 0 with the given
     *  value so the duplicate has an anchored position rather than collapsing
     *  to 0,0,0 at playback. */
    private static void ensureKeyframe(KeyframeChannel<Double> channel, double value)
    {
        java.util.List<Keyframe<Double>> all = channel.getKeyframes();

        if (all == null || all.isEmpty())
        {
            channel.insert(0, value);
        }
    }

    public void close() {
        if (this.film != null) {
            lastFilm = this.film.getId();
            Replay r = this.getReplay();

            lastReplay = r == null ? 0 : this.film.replays.getList().indexOf(r);
        }
    }

    public void teleport() {
        if (this.filmPanel.getData() == null) {
            return;
        }

        Replay replay = this.getReplay();

        if (replay != null) {
            int tick = this.filmPanel.getCursor();
            double x = replay.keyframes.x.interpolate(tick);
            double y = replay.keyframes.y.interpolate(tick);
            double z = replay.keyframes.z.interpolate(tick);
            float yaw = replay.keyframes.yaw.interpolate(tick).floatValue();
            float headYaw = replay.keyframes.headYaw.interpolate(tick).floatValue();
            float bodyYaw = replay.keyframes.bodyYaw.interpolate(tick).floatValue();
            float pitch = replay.keyframes.pitch.interpolate(tick).floatValue();
            ClientPlayerEntity player = MinecraftClient.getInstance().player;

            PlayerUtils.teleport(x, y, z, headYaw, pitch);
            player.setYaw(yaw);
            player.setHeadYaw(headYaw);
            player.setBodyYaw(bodyYaw);
            player.setPitch(pitch);
        }
    }

    @Override
    public void render(UIContext context) {
        /* Hide category bar when tabs are disabled or "edit track" overlay is open */
        this.iconBar.setVisible(
            this.timelineVisible
            && BBSSettings.editorReplayTabs.get()
                && (this.keyframeEditor == null || !this.keyframeEditor.view.isEditing())
        );
        this.actionsToggle.setVisible(this.timelineVisible && (this.keyframeEditor == null || !this.keyframeEditor.view.isEditing()));

        UIReplaysEditorUtils.configureFilmHotkeyDrag(this.filmPanel, context);
        this.renderActionsToggleBackground(context);

        super.render(context);
    }

    private void renderActionsToggleBackground(UIContext context)
    {
        if (this.actionsToggle == null || !this.actionsToggle.isVisible())
        {
            return;
        }

        /* Match the category icons: no distinct box/border when idle (the bar shows through). Only
         * paint a primary fill when actions mode is active, or a subtle tint on hover. */
        if (this.actionsMode)
        {
            int color = BBSSettings.primaryColor.get();
            Area area = this.actionsToggle.area;

            context.batcher.box(area.x, area.y, area.x + 2, area.ey(), Colors.A100 | color);
            context.batcher.box(area.x + 2, area.y, area.ex(), area.ey(), Colors.A75 | color);
        }
        else if (this.actionsToggle.area.isInside(context.mouseX, context.mouseY))
        {
            this.actionsToggle.area.render(context.batcher, BBSSettings.primaryColor(Colors.A50));
        }
    }

    @Override
    public void resize() {
        super.resize();

        /* Update iconBar width when resizing */
        if (this.keyframeEditor != null) {
            this.layoutActionsToggle();
        }
    }

    @Override
    public void applyUndoData(MapType data) {
        super.applyUndoData(data);

        List<Integer> selection = DataStorageUtils.intListFromData(data.getList("selection"));
        List<Integer> currentIndices = this.replaysList.replays.getCurrentIndices();

        this.setReplay(
                CollectionUtils.getSafe(this.film.replays.getList(), data.getInt("replay")),
                true,
                false
        );

        currentIndices.clear();
        currentIndices.addAll(selection);
        this.replaysList.replays.update();
    }

    @Override
    public void collectUndoData(MapType data) {
        super.collectUndoData(data);

        int index = this.film.replays.getList().indexOf(this.getReplay());

        data.putInt("replay", index);
        data.put(
                "selection",
                DataStorageUtils.intListToData(this.replaysList.replays.getCurrentIndices())
        );
    }
}
