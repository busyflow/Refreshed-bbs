package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.modifiers.EntityClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.Replays;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.IExpression;
import mchorse.bbs_mod.math.MathBuilder;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.overlays.UIReplaysOverlayPanel;
import mchorse.bbs_mod.ui.forms.UIFormPalette;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIPanelBase;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UILabelList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIFolderOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UINumberOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.NaturalOrderComparator;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * This GUI is responsible for drawing replays available in the director thing
 */
public class UIReplayList extends UIList<ReplayListEntry>
{
    private static String LAST_OFFSET = "0";
    private static final ProcessReplaysState PROCESS_STATE = new ProcessReplaysState();

    public UIFilmPanel panel;
    private final Consumer<Form> formConsumer;

    /** Category names whose replay rows are hidden (headers stay visible). */
    protected final Set<String> collapsedCategories = new HashSet<>();

    /* Grid-view scoping. When non-null this list builds only entries inside the
     * given top-level category subtree (or only category-less replays when set
     * to ""). Null = normal full-tree behaviour, untouched. Used by
     * UIReplayGrid to put each top-level group in its own column without
     * forking this class. */
    public String rootCategoryFilter = null;

    /* Optional hook fired at the end of every {@link #refreshReplayList()}
     * call. UIReplayGrid uses it so that mutations triggered from a column's
     * own context menu (rename / paste / delete-category) can prompt a full
     * grid-structure refresh — otherwise a renamed top-level category would
     * leave its column showing empty results. Null = no hook (default). */
    public Runnable onAfterRefresh;

    /** Row index whose selection collapse was deferred so that a plain
     *  left-click on an already-selected replay can begin a multi-row drag
     *  without losing the rest of the selection. -1 when no defer is pending.
     *  See {@link #subMouseClicked} and {@link #subMouseReleased}. */
    private int pendingDeferredCollapseIndex = -1;

    private int pendingFolderClickIndex = -1;

    /** Set while building the context menu when the cursor is on a category folder row. */
    private String contextFolderCategoryName;

    private static class ProcessReplaysState
    {
        public String expression = "v";
        public List<String> properties = new ArrayList<>(Arrays.asList("x"));
        public boolean advanced;
        public boolean fill = false;
        public int lookAtTarget = -1;

        public NormalOperation operation = NormalOperation.RANDOM;
        public double randomMin = -1;
        public double randomMax = 1;
        public double lineOffset = 1;
        public double size = 3;
        public double shift = 1;

        /* Rotation modifier state. Persists between opens of the process
         * overlay so the user doesn't have to re-type angles when
         * iterating. Mode defaults to OFF so the rotation section is
         * effectively dormant until the user opts in by clicking the
         * mode button. */
        public ReplayBatchProcessor.RotateMode rotateMode = ReplayBatchProcessor.RotateMode.OFF;
        public double rotateYaw = 0;
        public double rotatePitch = 0;
        public double rotateRoll = 0;
    }

    public UIReplayList(Consumer<List<Replay>> callback, Consumer<Form> formConsumer, UIFilmPanel panel)
    {
        super((entries) -> callback.accept(replaysFromEntries(entries)));

        this.formConsumer = formConsumer;
        this.panel = panel;

        this.multi().sorting();
        this.context((menu) ->
        {
            Film film = this.panel.getData();

            menu.action(Icons.ADD, UIKeys.SCENE_REPLAYS_CONTEXT_ADD, this::addReplay);

            if (film != null)
            {
                menu.action(Icons.FOLDER, UIKeys.SCENE_REPLAYS_CONTEXT_ADD_CATEGORY, this::openAddCategoryOverlay);
            }

            if (film != null && this.contextFolderCategoryName != null)
            {
                String cat = this.contextFolderCategoryName;

                /* Edit the category as if it were an actor — visible /
                 * transform / color channels cascade to every member at
                 * render time. */
                menu.action(Icons.POSE, UIKeys.SCENE_REPLAYS_CONTEXT_EDIT_GROUP, () -> this.editCategoryGroup(cat));

                menu.action(Icons.EDIT, UIKeys.GENERAL_RENAME, () -> this.openRenameCategoryOverlay(cat));
                menu.action(Icons.COPY, UIKeys.SCENE_REPLAYS_CONTEXT_COPY_GROUP, () -> this.copyReplayCategory(cat));
                menu.action(Icons.TRASH, UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE_CATEGORY, () -> this.removeReplayCategory(cat));
            }

            if (this.hasReplaySelection())
            {
                menu.action(Icons.COPY, UIKeys.SCENE_REPLAYS_CONTEXT_COPY, this::copyReplay);
            }

            MapType copyReplay = Window.getClipboardMap("_CopyReplay");

            if (copyReplay != null)
            {
                menu.action(Icons.PASTE, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE, this::pasteReplayFromClipboard);
            }

            MapType copyCategory = Window.getClipboardMap("_CopyReplayCategory");

            if (film != null && copyCategory != null)
            {
                String target = this.contextFolderCategoryName == null ? "" : this.contextFolderCategoryName;

                menu.action(Icons.FOLDER, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_GROUP, () -> this.pasteReplayCategoryFromClipboard(target));
            }

            if (film != null)
            {
                int duration = film.camera.calculateDuration();

                if (duration > 0)
                {
                    menu.action(Icons.PLAY, UIKeys.SCENE_REPLAYS_CONTEXT_FROM_CAMERA, () -> this.fromCamera(duration));
                }
            }

            menu.action(Icons.BLOCK, UIKeys.SCENE_REPLAYS_CONTEXT_FROM_MODEL_BLOCK, this::fromModelBlock);

            if (this.hasReplaySelection())
            {
                boolean shift = Window.isShiftPressed();
                MapType data = Window.getClipboardMap("_CopyKeyframes");

                if (film != null && this.hasReplayCategoryNames())
                {
                    menu.action(Icons.SHIFT_TO, UIKeys.SCENE_REPLAYS_CONTEXT_MOVE_TO_CATEGORY, this::openMoveToCategoryContextMenu);
                }

                /* "Move to top" — promotes every selected replay to the head
                 * of the film's global replay list, preserving their
                 * visible relative order. Category membership is kept, so a
                 * categorised replay lands at the top of its own category
                 * section rather than the absolute top of the rendered list
                 * (use "Move to group…" → none to also strip the category). */
                if (film != null)
                {
                    menu.action(Icons.MOVE_UP, UIKeys.SCENE_REPLAYS_CONTEXT_MOVE_TO_TOP, this::moveSelectedReplaysToTop);
                }

                menu.action(Icons.ALL_DIRECTIONS, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS, this::processReplays);
                menu.action(Icons.TIME, UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME, this::offsetTimeReplays);

                if (this.getSelectedReplays().size() > 1)
                {
                    menu.action(Icons.MATERIAL, UIKeys.SCENE_REPLAYS_CONTEXT_RANDOM_TEXTURES, this::openRandomTexturesOverlay);
                }

                /* "Randomize limb phase" — desyncs the arm/leg swing cycles
                 * of selected replays by giving each a different starting
                 * point in its limb wave. Fixes the robot-march look when
                 * you've duplicated a replay (which copies the per-replay
                 * limbPhaseOffset along with everything else, so the dupes
                 * walk in lockstep until you do something like this).
                 * Available even for single-replay selections — handy for
                 * one-off "wiggle this one out of phase". */
                menu.action(Icons.LIMB, UIKeys.SCENE_REPLAYS_CONTEXT_RANDOMIZE_LIMB_PHASE, this::randomizeLimbPhase);

                if (data != null)
                {
                    menu.action(Icons.PASTE, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_KEYFRAMES, this::pasteKeyframesToReplaysFromClipboard);
                }

                menu.action(Icons.DUPE, UIKeys.SCENE_REPLAYS_CONTEXT_DUPE, () ->
                {
                    if (Window.isShiftPressed() || shift)
                    {
                        this.dupeReplay();
                    }
                    else
                    {
                        UINumberOverlayPanel numberPanel = new UINumberOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_DUPE, UIKeys.SCENE_REPLAYS_CONTEXT_DUPE_DESCRIPTION, (n) ->
                        {
                            for (int i = 0; i < n; i++)
                            {
                                this.dupeReplay();
                            }
                        });

                        numberPanel.value.limit(1).integer();
                        numberPanel.value.setValue(1D);

                        UIOverlay.addOverlay(this.getContext(), numberPanel);
                    }
                });
                menu.action(Icons.REMOVE, UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE, this::removeReplay);
            }
        });

        this.keys().register(Keys.DELETE, this::removeReplay)
            .inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE)
            .active(this::hasReplaySelection)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.COPY, this::copyReplay)
            .inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_COPY)
            .active(this::hasReplaySelection)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.PASTE, () ->
        {
            this.pasteReplayFromClipboard();
        }).inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_PASTE)
            .active(() -> Window.getClipboardMap("_CopyReplay") != null && this.panel != null && this.panel.getData() != null)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.REPLAYS_DUPE, this::dupeReplay)
            .inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_DUPE)
            .active(this::hasReplaySelection)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.REPLAYS_SELECT_ALL, this::selectAllReplays)
            .inside()
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.FORMS_EDIT, () ->
        {
            Replay r = this.getSelectedReplayFirst();
            if (r != null)
            {
                this.openFormEditor(r.form, true, null);
            }
        }).inside()
            .category(UIKeys.FILM_REPLAY_TITLE);
    }

    private void selectAllReplays()
    {
        if (!this.multi)
        {
            return;
        }

        this.current.clear();

        for (int i = 0; i < this.list.size(); i++)
        {
            ReplayListEntry e = this.list.get(i);

            if (e.isReplay())
            {
                this.current.add(i);
            }
        }

        if (this.callback != null && !this.current.isEmpty())
        {
            this.callback.accept(this.getCurrent());
        }
    }

    @Override
    public UIContextMenu createContextMenu(UIContext context)
    {
        this.contextFolderCategoryName = null;

        int idx = this.getIndexAtCursor(context);

        if (this.exists(idx))
        {
            ReplayListEntry e = this.list.get(idx);

            if (e.isFolder())
            {
                String cat = Replay.normalizeCategory(e.folderName);

                if (!cat.isEmpty())
                {
                    this.contextFolderCategoryName = cat;
                }
            }
        }

        try
        {
            return super.createContextMenu(context);
        }
        finally
        {
            this.contextFolderCategoryName = null;
        }
    }

    /**
     * Whether the folder row for the given category name is the currently-
     * active group-edit target in the replay editor. Drives the primary-color
     * row highlight in {@link #renderElementPart}.
     */
    protected boolean isActiveCategoryGroup(String folderName)
    {
        if (folderName == null || this.panel == null || this.panel.replayEditor == null)
        {
            return false;
        }

        mchorse.bbs_mod.film.replays.ReplayCategoryGroup active = this.panel.replayEditor.getCategoryGroup();

        if (active == null)
        {
            return false;
        }

        return Replay.normalizeCategory(folderName).equals(active.getId());
    }

    /**
     * Switch the replay editor into "group mode" — the dope sheet shows the
     * category's anchor-style keyframe channels (visible / transform / color)
     * so the user can keyframe them at the current cursor like any actor.
     * Cascade is applied at render time in {@code BaseFilmController}.
     */
    /* Package-private so {@link UIReplayGrid} can re-use the same flow from
     * its column-header context menu in compact mode. */
    void editCategoryGroup(String normalizedName)
    {
        Film film = this.panel.getData();

        if (film == null || normalizedName == null || normalizedName.isEmpty())
        {
            return;
        }

        mchorse.bbs_mod.film.replays.ReplayCategoryGroup group = film.categoryGroups.getOrCreate(normalizedName);

        if (group != null && this.panel.replayEditor != null)
        {
            this.panel.replayEditor.setCategoryGroup(group);
        }
    }

    /**
     * Remove a category from the film and move all replays in it to root.
     */
    /* Package-private — see comment on {@link #editCategoryGroup}. */
    void removeReplayCategory(String normalizedName)
    {
        Film film = this.panel.getData();

        if (film == null || normalizedName.isEmpty())
        {
            return;
        }

        Set<String> names = new HashSet<>(film.replayCategoryNames.get());

        names.removeIf((name) -> isSameOrChild(Replay.normalizeCategory(name), normalizedName));
        film.replayCategoryNames.set(names);

        for (Replay r : film.replays.getList())
        {
            if (isSameOrChild(Replay.normalizeCategory(r.category.get()), normalizedName))
            {
                r.category.set("");
            }
        }

        /* Drop the per-category anchor-style keyframes too so deleted
         * categories don't leave orphan data in the film file. */
        film.categoryGroups.deletePrefix(normalizedName);

        this.collapsedCategories.removeIf((name) -> isSameOrChild(name, normalizedName));
        this.refreshReplayList();
        this.updateFilmEditor();
    }

    /* Package-private — see comment on {@link #editCategoryGroup}. */
    void openRenameCategoryOverlay(String rawCategory)
    {
        String category = Replay.normalizeCategory(rawCategory);

        if (category.isEmpty())
        {
            return;
        }

        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(UIKeys.GENERAL_RENAME, IKey.constant(category), (text) ->
        {
            this.renameReplayCategory(category, text);
        });

        panel.text.setText(categoryLeaf(category));
        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void renameReplayCategory(String rawCategory, String rawName)
    {
        Film film = this.panel.getData();
        String category = Replay.normalizeCategory(rawCategory);
        String next = Replay.normalizeCategory(rawName);

        if (film == null || category.isEmpty() || next.isEmpty())
        {
            return;
        }

        if (!next.contains("/"))
        {
            next = joinCategory(categoryParent(category), next);
        }

        if (next.equals(category) || next.startsWith(category + "/"))
        {
            return;
        }

        String parent = categoryParent(next);
        String leaf = categoryLeaf(next);
        String target = this.uniqueCategoryPath(film, parent, leaf, category);

        this.renameReplayCategoryTo(category, target);
    }

    private void renameReplayCategoryTo(String category, String target)
    {
        Film film = this.panel.getData();

        if (film == null || category.isEmpty() || target.isEmpty() || category.equals(target))
        {
            return;
        }

        List<Replay> selected = new ArrayList<>(this.getSelectedReplays());
        Set<String> names = new HashSet<>();

        for (String name : film.replayCategoryNames.get())
        {
            String normalized = Replay.normalizeCategory(name);

            if (normalized.isEmpty())
            {
                continue;
            }

            names.add(rewriteCategoryPrefix(normalized, category, target));
        }

        names.add(target);
        film.replayCategoryNames.set(names);

        for (Replay replay : film.replays.getList())
        {
            String replayCategory = Replay.normalizeCategory(replay.category.get());

            if (isSameOrChild(replayCategory, category))
            {
                replay.category.set(rewriteCategoryPrefix(replayCategory, category, target));
            }
        }

        film.categoryGroups.renamePrefix(category, target);
        this.rewriteCollapsedCategories(category, target);
        this.refreshReplayList();
        this.restoreReplaySelection(selected);
        this.updateFilmEditor();

        if (this.panel.replayEditor != null && this.panel.replayEditor.getCategoryGroup() != null)
        {
            String active = this.panel.replayEditor.getCategoryGroup().getId();

            if (isSameOrChild(active, category))
            {
                this.editCategoryGroup(rewriteCategoryPrefix(active, category, target));
            }
        }
    }

    private static List<Replay> replaysFromEntries(List<ReplayListEntry> entries)
    {
        List<Replay> out = new ArrayList<>();

        for (ReplayListEntry e : entries)
        {
            if (e.isReplay())
            {
                out.add(e.replay);
            }
        }

        return out;
    }

    /**
     * Ensure the replay row is visible and selected (expands its category if needed).
     */
    public void scrollToReplay(Replay replay)
    {
        if (replay == null)
        {
            return;
        }

        String cat = Replay.normalizeCategory(replay.category.get());

        boolean needsRefresh = false;
        if (!cat.isEmpty())
        {
            /* Uncollapse the target category and all its parent categories
             * so the replay becomes visible. Track if anything changed. */
            String[] segments = cat.split("/");
            StringBuilder path = new StringBuilder();

            for (String segment : segments)
            {
                if (path.length() > 0)
                {
                    path.append('/');
                }

                path.append(segment);
                needsRefresh |= this.collapsedCategories.remove(path.toString());
            }
        }

        /* Only refresh if we actually uncollapsed a category. If all parent
         * categories were already expanded, we can search the existing list
         * without the expensive rebuild — this avoids the O(n*m) cost of
         * iterating all replays for each category in appendCategoryEntries. */
        if (needsRefresh)
        {
            this.refreshReplayList();
        }

        for (int i = 0; i < this.list.size(); i++)
        {
            ReplayListEntry e = this.list.get(i);

            if (e.isReplay() && e.replay == replay)
            {
                this.pick(i);
                this.scroll.setScroll(i * this.scroll.scrollItemSize);

                return;
            }
        }
    }

    private void restoreReplaySelection(List<Replay> replays)
    {
        this.current.clear();

        for (Replay r : replays)
        {
            for (int i = 0; i < this.list.size(); i++)
            {
                ReplayListEntry e = this.list.get(i);

                if (e.isReplay() && e.replay == r)
                {
                    this.addIndex(i);

                    break;
                }
            }
        }

        if (this.callback != null && !this.current.isEmpty())
        {
            this.callback.accept(this.getCurrent());
        }
    }

    /**
     * Add every given replay to this list's current selection (without
     * clearing existing picks). Replays that aren't present in the current
     * visible entry list are silently skipped — covers the case where a grid-
     * column-filtered list is asked to select a replay belonging to another
     * column. Used by the lasso tool to land a multi-replay selection
     * without going through {@code scrollToReplay} (which clears).
     */
    public void selectReplays(List<Replay> replays)
    {
        if (replays == null || replays.isEmpty())
        {
            return;
        }

        boolean changed = false;

        for (Replay r : replays)
        {
            for (int i = 0; i < this.list.size(); i++)
            {
                ReplayListEntry e = this.list.get(i);

                if (e.isReplay() && e.replay == r && !this.current.contains(i))
                {
                    this.addIndex(i);
                    changed = true;
                    break;
                }
            }
        }

        if (changed && this.callback != null)
        {
            this.callback.accept(this.getCurrent());
        }
    }

    public List<Replay> getSelectedReplays()
    {
        List<Replay> out = new ArrayList<>();

        for (int i : this.current)
        {
            if (this.exists(i))
            {
                ReplayListEntry e = this.list.get(i);

                if (e.isReplay())
                {
                    out.add(e.replay);
                }
            }
        }

        return out;
    }

    public Replay getSelectedReplayFirst()
    {
        for (int i : this.current)
        {
            if (this.exists(i))
            {
                ReplayListEntry e = this.list.get(i);

                if (e.isReplay())
                {
                    return e.replay;
                }
            }
        }

        return null;
    }

    public boolean hasReplaySelection()
    {
        return this.getSelectedReplayFirst() != null;
    }

    /**
     * Selected replays in current visible list order.
     */
    private List<Replay> getSelectedReplaysInViewOrder()
    {
        List<Replay> out = new ArrayList<>();

        for (int i = 0; i < this.list.size(); i++)
        {
            if (!this.current.contains(i))
            {
                continue;
            }

            ReplayListEntry e = this.list.get(i);

            if (e.isReplay())
            {
                out.add(e.replay);
            }
        }

        return out;
    }

    /**
     * Replay index in currently visible replay rows (folder rows ignored).
     */
    private int getVisibleReplayIndex(Replay replay)
    {
        int index = 0;

        for (ReplayListEntry e : this.list)
        {
            if (!e.isReplay())
            {
                continue;
            }

            if (e.replay == replay)
            {
                return index;
            }

            index += 1;
        }

        return -1;
    }

    /**
     * Global index of the first selected replay in {@link Film#replays}, or {@code -1}.
     */
    public int getGlobalReplayIndex()
    {
        Replay r = this.getSelectedReplayFirst();
        Film film = this.panel.getData();

        if (r == null || film == null)
        {
            return -1;
        }

        return film.replays.getList().indexOf(r);
    }

    public void refreshReplayList()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            this.clear();

            return;
        }

        TreeSet<String> categories = this.collectCategoryNames(film);

        this.collapsedCategories.removeIf((name) -> !categories.contains(name));

        List<Replay> all = film.replays.getList();
        List<ReplayListEntry> entries = new ArrayList<>();

        if (this.rootCategoryFilter != null)
        {
            this.buildFilteredEntries(entries, all, categories);
            this.setList(entries);

            if (this.onAfterRefresh != null)
            {
                this.onAfterRefresh.run();
            }

            return;
        }

        this.appendCategoryEntries(entries, all, categories, "", 0);

        for (Replay r : all)
        {
            if (Replay.normalizeCategory(r.category.get()).isEmpty())
            {
                entries.add(ReplayListEntry.replay(r));
            }
        }

        this.setList(entries);

        if (this.onAfterRefresh != null)
        {
            this.onAfterRefresh.run();
        }
    }

    /* Grid-view variant of {@link #refreshReplayList}: emits only entries that
     * live inside {@link #rootCategoryFilter}. An empty filter means
     * "category-less replays only" (the implicit root column). */
    private void buildFilteredEntries(List<ReplayListEntry> entries, List<Replay> all, TreeSet<String> categories)
    {
        String filter = this.rootCategoryFilter;

        if (filter.isEmpty())
        {
            for (Replay r : all)
            {
                if (Replay.normalizeCategory(r.category.get()).isEmpty())
                {
                    entries.add(ReplayListEntry.replay(r));
                }
            }

            return;
        }

        /* Nested subfolders one level below `filter` (recursion handles deeper). */
        this.appendCategoryEntries(entries, all, categories, filter, 0);

        /* Replays directly in this category appear after the nested folders,
         * matching the order used by the full-tree path. */
        for (Replay r : all)
        {
            if (filter.equals(Replay.normalizeCategory(r.category.get())))
            {
                entries.add(ReplayListEntry.replay(r, 0));
            }
        }
    }

    private void appendCategoryEntries(List<ReplayListEntry> entries, List<Replay> all, TreeSet<String> categories, String parent, int depth)
    {
        int indent = depth * 12;

        for (String c : categories)
        {
            if (!categoryParent(c).equals(parent))
            {
                continue;
            }

            entries.add(ReplayListEntry.folder(c, indent));

            if (this.collapsedCategories.contains(c))
            {
                continue;
            }

            this.appendCategoryEntries(entries, all, categories, c, depth + 1);

            for (Replay r : all)
            {
                if (c.equals(Replay.normalizeCategory(r.category.get())))
                {
                    entries.add(ReplayListEntry.replay(r, indent + 12));
                }
            }
        }
    }

    /**
     * All category folder names: explicit empty folders plus names used by replays.
     */
    private TreeSet<String> collectCategoryNames(Film film)
    {
        TreeSet<String> categories = new TreeSet<>((a, b) -> NaturalOrderComparator.compare(true, a, b));

        for (String s : film.replayCategoryNames.get())
        {
            String c = Replay.normalizeCategory(s);

            if (!c.isEmpty())
            {
                addCategoryWithParents(categories, c);
            }
        }

        for (Replay r : film.replays.getList())
        {
            String c = Replay.normalizeCategory(r.category.get());

            if (!c.isEmpty())
            {
                addCategoryWithParents(categories, c);
            }
        }

        return categories;
    }

    private boolean hasReplayCategoryNames()
    {
        Film film = this.panel.getData();

        return film != null && !this.collectCategoryNames(film).isEmpty();
    }

    private static void addCategoryWithParents(Set<String> categories, String category)
    {
        String normalized = Replay.normalizeCategory(category);

        if (normalized.isEmpty())
        {
            return;
        }

        StringBuilder path = new StringBuilder();

        for (String segment : normalized.split("/"))
        {
            if (path.length() > 0)
            {
                path.append('/');
            }

            path.append(segment);
            categories.add(path.toString());
        }
    }

    private static String categoryParent(String category)
    {
        String normalized = Replay.normalizeCategory(category);
        int slash = normalized.lastIndexOf('/');

        return slash < 0 ? "" : normalized.substring(0, slash);
    }

    private static String categoryLeaf(String category)
    {
        String normalized = Replay.normalizeCategory(category);
        int slash = normalized.lastIndexOf('/');

        return slash < 0 ? normalized : normalized.substring(slash + 1);
    }

    private static String joinCategory(String parent, String child)
    {
        parent = Replay.normalizeCategory(parent);
        child = Replay.normalizeCategory(child);

        if (parent.isEmpty())
        {
            return child;
        }

        return child.isEmpty() ? parent : parent + "/" + child;
    }

    private static boolean isSameOrChild(String category, String parent)
    {
        category = Replay.normalizeCategory(category);
        parent = Replay.normalizeCategory(parent);

        return !parent.isEmpty() && (category.equals(parent) || category.startsWith(parent + "/"));
    }

    private String uniqueCategoryPath(Film film, String parent, String leaf, String allowedExistingPrefix)
    {
        TreeSet<String> categories = this.collectCategoryNames(film);
        String baseLeaf = Replay.normalizeCategory(leaf);

        if (baseLeaf.contains("/"))
        {
            baseLeaf = categoryLeaf(baseLeaf);
        }

        if (baseLeaf.isEmpty())
        {
            baseLeaf = "Group";
        }

        String candidate = joinCategory(parent, baseLeaf);
        int i = 2;

        while (categories.contains(candidate) && !isSameOrChild(candidate, allowedExistingPrefix))
        {
            candidate = joinCategory(parent, baseLeaf + " " + i);
            i += 1;
        }

        return candidate;
    }

    /**
     * Update {@link Replay#category} and uncollapse the folder; does not refresh the list (for use before index-based ops).
     */
    private void assignReplayCategoryValue(Replay replay, String rawCategory)
    {
        String cat = Replay.normalizeCategory(rawCategory);

        replay.category.set(cat);

        if (!cat.isEmpty())
        {
            this.collapsedCategories.remove(cat);
        }
    }

    private void openAddCategoryOverlay()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        /* Snapshot the selection before the overlay opens so it survives any
         * UI interaction inside the textbox. On confirm, every replay that
         * was selected gets auto-assigned to the new group — saves an extra
         * "create then drag" step. */
        List<Replay> autoAssignTargets = new ArrayList<>(this.getSelectedReplays());

        UITextbox box = new UITextbox(1000, (s) -> {});
        box.setText("");
        box.placeholder(UIKeys.SCENE_REPLAYS_ADD_CATEGORY_PLACEHOLDER);

        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.SCENE_REPLAYS_ADD_CATEGORY_TITLE, UIKeys.SCENE_REPLAYS_ADD_CATEGORY_DESCRIPTION, (ok) ->
        {
            if (!ok)
            {
                return;
            }

            String cat = Replay.normalizeCategory(box.getText());

            if (cat.isEmpty())
            {
                return;
            }

            Set<String> names = new HashSet<>(film.replayCategoryNames.get());

            names.add(cat);
            film.replayCategoryNames.set(names);
            this.collapsedCategories.remove(cat);

            if (!autoAssignTargets.isEmpty())
            {
                /* applyReplayCategory already refreshes the list, restores
                 * the selection, and updates the film editor — so we skip
                 * the manual refresh/update calls below in that case. */
                this.applyReplayCategory(autoAssignTargets, cat);
            }
            else
            {
                this.refreshReplayList();
                this.updateFilmEditor();
            }
        });

        box.relative(panel.confirm).y(-1F, -5).w(1F).h(20);
        panel.confirm.w(1F, -10);
        panel.content.add(box);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    /**
     * Second context menu: pick target category (replaces main replay context menu).
     */
    private void openMoveToCategoryContextMenu()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        List<Replay> selected = new ArrayList<>(this.getSelectedReplays());

        if (selected.isEmpty())
        {
            return;
        }

        UIContext context = this.getContext();

        if (context == null)
        {
            return;
        }

        context.replaceContextMenu((add) ->
        {
            add.action(Icons.ARROW_DOWN, UIKeys.SCENE_REPLAYS_CATEGORY_NONE, () -> this.applyReplayCategory(selected, ""));

            for (String c : this.collectCategoryNames(film))
            {
                final String cat = c;

                add.action(Icons.FOLDER, IKey.raw(cat), () -> this.applyReplayCategory(selected, cat));
            }
        });
    }

    private void applyReplayCategory(List<Replay> selected, String rawCategory)
    {
        String cat = Replay.normalizeCategory(rawCategory);

        for (Replay r : selected)
        {
            r.category.set(cat);
        }

        if (!cat.isEmpty())
        {
            this.collapsedCategories.remove(cat);
        }

        this.refreshReplayList();
        this.restoreReplaySelection(selected);
        this.updateFilmEditor();
    }

    @Override
    public boolean isSelected()
    {
        return this.hasReplaySelection();
    }

    @Override
    protected boolean sortElements()
    {
        return false;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.isFiltering())
        {
            return super.subMouseClicked(context);
        }

        if (this.scroll.mouseClicked(context))
        {
            return true;
        }

        /* Middle-click anywhere on a group's row (a member replay OR the folder header itself)
         * collapses that group, so you don't have to scroll up to the folder arrow to close it. */
        if (this.area.isInside(context) && context.mouseButton == 2)
        {
            int index = this.scroll.getIndex(context.mouseX, context.mouseY);

            if (this.exists(index))
            {
                ReplayListEntry entry = this.list.get(index);
                String category = entry.isFolder()
                    ? entry.folderName
                    : (entry.isReplay() && entry.replay != null ? entry.replay.category.get() : null);
                String normalized = category == null ? "" : Replay.normalizeCategory(category);

                if (!normalized.isEmpty() && !this.collapsedCategories.contains(normalized))
                {
                    this.collapsedCategories.add(normalized);
                    this.refreshReplayList();

                    return true;
                }
            }
        }

        if (this.area.isInside(context) && context.mouseButton == 0)
        {
            int index = this.scroll.getIndex(context.mouseX, context.mouseY);

            if (this.exists(index))
            {
                ReplayListEntry entry = this.list.get(index);

                if (entry.isFolder())
                {
                    this.pendingFolderClickIndex = index;
                    this.dragging = index;
                    this.dragTime = System.currentTimeMillis();

                    return true;
                }

                /* Defer the "click collapses selection to this row" behavior
                 * when the user plain-clicks (no Shift / Ctrl) on a row that
                 * is already part of a multi-selection. This lets a follow-up
                 * mouse-drag carry the whole selection — without the defer,
                 * applySelectionOnClick would collapse to one row and only
                 * that row would drag. If no actual drop happens, the collapse
                 * is applied on mouseReleased so plain click still behaves
                 * the standard way. */
                boolean shiftOrCtrl = Window.isShiftPressed() || Window.isCtrlPressed();
                boolean deferCollapse = entry.isReplay()
                    && !shiftOrCtrl
                    && this.current.size() > 1
                    && this.current.contains(index);

                if (deferCollapse)
                {
                    this.pendingDeferredCollapseIndex = index;
                }
                else
                {
                    this.applySelectionOnClick(index);
                }

                if (this.sorting && entry.isReplay() && (this.current.size() == 1 || deferCollapse))
                {
                    this.dragging = index;
                    this.dragTime = System.currentTimeMillis();
                }

                if (this.callback != null)
                {
                    this.callback.accept(this.getCurrent());

                    return true;
                }
            }
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        boolean dropHappened = false;

        if (this.sorting && !this.isFiltering())
        {
            if (this.isDragging())
            {
                /* Cross-column drag-drop (grid view only). Each column is its
                 * own {@link UIReplayList} with its own {@code rootCategoryFilter},
                 * so a row dragged from column A would otherwise resolve its
                 * release inside column A's scroll area as "past the last row →
                 * move to root" (index == -2). Intercept that here when the
                 * release actually landed over a different column's container
                 * and reassign the replay's category to the destination column
                 * instead. Folder rows fall through to the existing folder-
                 * move plumbing — it already handles cross-category moves and
                 * recursive renames. */
                if (BBSSettings.replayListViewMode.get() == 1
                    && this.exists(this.dragging)
                    && this.list.get(this.dragging).isReplay()
                    && this.panel != null
                    && this.panel.replayEditor != null
                    && this.panel.replayEditor.replaysList != null
                    && this.panel.replayEditor.replaysList.grid != null)
                {
                    String destCategory = this.panel.replayEditor.replaysList.grid.categoryAt(context.mouseX, context.mouseY);

                    /* Only redirect when the cursor is over a DIFFERENT
                     * column than this list's own root filter. Releasing back
                     * onto the source column falls through to the normal
                     * within-list reorder / drop path below. */
                    if (destCategory != null
                        && !destCategory.equals(this.rootCategoryFilter))
                    {
                        List<Replay> targets = this.collectDragTargets();

                        if (!targets.isEmpty())
                        {
                            this.applyReplayCategory(targets, destCategory);
                            this.dragging = -1;
                            this.pendingDeferredCollapseIndex = -1;
                            this.pendingFolderClickIndex = -1;
                            this.scroll.mouseReleased(context);

                            return super.subMouseReleased(context);
                        }
                    }
                }

                int index = this.scroll.getIndex(context.mouseX, context.mouseY);

                /* Past the last row (empty padding below short lists): move to root — no root replay row to drop on. */
                if (index == -2)
                {
                    ReplayListEntry dragged = this.list.get(this.dragging);

                    if (dragged.isFolder())
                    {
                        dropHappened = this.moveReplayCategory(dragged.folderName, "");
                    }
                    else
                    {
                        List<Replay> targets = this.collectDragTargets();

                        if (!targets.isEmpty())
                        {
                            this.applyReplayCategory(targets, "");
                            dropHappened = true;
                        }
                    }
                }
                else if (index != this.dragging && this.exists(index))
                {
                    ReplayListEntry a = this.list.get(this.dragging);
                    ReplayListEntry b = this.list.get(index);

                    if (a.isFolder())
                    {
                        String target = b.isFolder() ? b.folderName : b.replay.category.get();

                        dropHappened = this.moveReplayCategory(a.folderName, target);
                    }
                    else if (a.isReplay() && b.isFolder())
                    {
                        this.dropReplaysOntoCategory(index);
                        dropHappened = true;
                    }
                    else if (a.isReplay() && b.isReplay())
                    {
                        this.handleSwap(this.dragging, index);
                        dropHappened = true;
                    }
                }
            }

            this.dragging = -1;
        }

        if (!dropHappened && this.pendingFolderClickIndex != -1 && this.exists(this.pendingFolderClickIndex))
        {
            this.toggleAndEditFolder(this.pendingFolderClickIndex);
        }

        /* Honor the deferred plain-click collapse only when no actual drop
         * happened — otherwise the drop is the resolution of the click and
         * the selection state was used as drag input, not as a click target. */
        if (!dropHappened && this.pendingDeferredCollapseIndex != -1 && this.exists(this.pendingDeferredCollapseIndex))
        {
            int idx = this.pendingDeferredCollapseIndex;

            this.applySelectionOnClick(idx);

            if (this.callback != null)
            {
                this.callback.accept(this.getCurrent());
            }
        }

        this.pendingDeferredCollapseIndex = -1;
        this.pendingFolderClickIndex = -1;

        this.scroll.mouseReleased(context);

        return super.subMouseReleased(context);
    }

    /**
     * Replays moved by the current drag. If the dragged row belongs to a
     * multi-selection we move the whole selection; otherwise just the dragged
     * row. Falls back to an empty list if neither is valid.
     */
    private List<Replay> collectDragTargets()
    {
        if (!this.exists(this.dragging))
        {
            return List.of();
        }

        ReplayListEntry draggedEntry = this.list.get(this.dragging);

        if (!draggedEntry.isReplay())
        {
            return List.of();
        }

        if (this.current.contains(this.dragging) && this.current.size() > 1)
        {
            List<Replay> selected = this.getSelectedReplays();

            if (!selected.isEmpty())
            {
                return new ArrayList<>(selected);
            }
        }

        return new ArrayList<>(List.of(draggedEntry.replay));
    }

    /** Drag a replay row onto a category header to assign that category.
     *  When the dragged row is part of a multi-selection, the whole selection
     *  is moved at once (see {@link #collectDragTargets}). */
    private void dropReplaysOntoCategory(int folderIndex)
    {
        ReplayListEntry folderEntry = this.list.get(folderIndex);

        if (!folderEntry.isFolder())
        {
            return;
        }

        List<Replay> targets = this.collectDragTargets();

        if (targets.isEmpty())
        {
            return;
        }

        this.applyReplayCategory(targets, folderEntry.folderName);
    }

    private void toggleAndEditFolder(int index)
    {
        ReplayListEntry entry = this.list.get(index);

        if (!entry.isFolder())
        {
            return;
        }

        String name = Replay.normalizeCategory(entry.folderName);

        if (this.collapsedCategories.contains(name))
        {
            this.collapsedCategories.remove(name);
        }
        else
        {
            this.collapsedCategories.add(name);
        }

        List<Replay> keep = new ArrayList<>(this.getSelectedReplays());
        this.refreshReplayList();
        this.restoreReplaySelection(keep);
        this.update();

        if (!name.isEmpty())
        {
            this.editCategoryGroup(name);
        }
    }

    private boolean moveReplayCategory(String rawCategory, String rawParent)
    {
        Film film = this.panel.getData();
        String category = Replay.normalizeCategory(rawCategory);
        String parent = Replay.normalizeCategory(rawParent);

        if (film == null || category.isEmpty())
        {
            return false;
        }

        if (parent.equals(category) || parent.startsWith(category + "/"))
        {
            return false;
        }

        String target = this.uniqueCategoryPath(film, parent, categoryLeaf(category), category);

        if (target.isEmpty() || target.equals(category))
        {
            return false;
        }

        List<Replay> selected = new ArrayList<>(this.getSelectedReplays());
        Set<String> names = new HashSet<>();

        for (String name : film.replayCategoryNames.get())
        {
            String normalized = Replay.normalizeCategory(name);

            if (normalized.isEmpty())
            {
                continue;
            }

            names.add(rewriteCategoryPrefix(normalized, category, target));
        }

        names.add(target);
        film.replayCategoryNames.set(names);

        for (Replay replay : film.replays.getList())
        {
            String replayCategory = Replay.normalizeCategory(replay.category.get());

            if (isSameOrChild(replayCategory, category))
            {
                replay.category.set(rewriteCategoryPrefix(replayCategory, category, target));
            }
        }

        film.categoryGroups.renamePrefix(category, target);
        this.rewriteCollapsedCategories(category, target);
        this.refreshReplayList();
        this.restoreReplaySelection(selected);
        this.updateFilmEditor();

        if (this.panel.replayEditor != null && this.panel.replayEditor.getCategoryGroup() != null)
        {
            String active = this.panel.replayEditor.getCategoryGroup().getId();

            if (isSameOrChild(active, category))
            {
                this.editCategoryGroup(rewriteCategoryPrefix(active, category, target));
            }
        }

        return true;
    }

    private void rewriteCollapsedCategories(String oldPrefix, String newPrefix)
    {
        Set<String> rewritten = new HashSet<>();

        for (String collapsed : this.collapsedCategories)
        {
            rewritten.add(rewriteCategoryPrefix(collapsed, oldPrefix, newPrefix));
        }

        this.collapsedCategories.clear();
        this.collapsedCategories.addAll(rewritten);
    }

    private static String rewriteCategoryPrefix(String category, String oldPrefix, String newPrefix)
    {
        category = Replay.normalizeCategory(category);
        oldPrefix = Replay.normalizeCategory(oldPrefix);
        newPrefix = Replay.normalizeCategory(newPrefix);

        if (category.equals(oldPrefix))
        {
            return newPrefix;
        }

        if (category.startsWith(oldPrefix + "/"))
        {
            return newPrefix + category.substring(oldPrefix.length());
        }

        return category;
    }

    @Override
    protected void handleSwap(int from, int to)
    {
        Film data = this.panel.getData();
        Replays replays = data.replays;
        List<Replay> all = replays.getList();

        ReplayListEntry ef = this.list.get(from);
        ReplayListEntry et = this.list.get(to);

        if (!ef.isReplay() || !et.isReplay())
        {
            return;
        }

        this.assignReplayCategoryValue(ef.replay, et.replay.category.get());

        int globalFrom = all.indexOf(ef.replay);
        int globalTo = all.indexOf(et.replay);

        if (globalFrom < 0 || globalTo < 0)
        {
            return;
        }

        Replay value = all.get(globalFrom);

        data.preNotify(IValueListener.FLAG_UNMERGEABLE);

        replays.remove(value);
        replays.add(globalTo, value);
        replays.sync();

        for (Replay replay : replays.getList())
        {
            if (replay.properties.get("anchor") instanceof KeyframeChannel<?> channel && channel.getFactory() == KeyframeFactories.ANCHOR)
            {
                KeyframeChannel<Anchor> keyframeChannel = (KeyframeChannel<Anchor>) channel;

                for (Keyframe<Anchor> keyframe : keyframeChannel.getKeyframes())
                {
                    keyframe.getValue().replay = MathUtils.remapIndex(keyframe.getValue().replay, globalFrom, globalTo);
                }
            }
        }

        for (Clip clip : data.camera.get())
        {
            if (clip instanceof EntityClip entityClip)
            {
                entityClip.selector.set(MathUtils.remapIndex(entityClip.selector.get(), globalFrom, globalTo));
            }
        }

        data.postNotify(IValueListener.FLAG_UNMERGEABLE);

        this.refreshReplayList();
        this.updateFilmEditor();

        for (int i = 0; i < this.list.size(); i++)
        {
            ReplayListEntry e = this.list.get(i);

            if (e.isReplay() && e.replay == value)
            {
                this.pick(i);

                break;
            }
        }
    }

    /**
     * Promote every selected replay to the head of the film's global replay
     * list, preserving their relative order as they appear in the current
     * view. Single right-click on an unselected row also works: the right-
     * click selection model in {@link UIList} ensures the row under the
     * cursor is part of {@code current} by the time this runs.
     *
     * <p>Implementation mirrors {@link #handleSwap}'s reorder plumbing —
     * each move is a {@code remove + insert} against {@code Film.replays},
     * the whole batch sandwiched in a single
     * {@code preNotify(FLAG_UNMERGEABLE) / postNotify} pair so undo treats
     * it as one atomic step. After every individual move we walk the same
     * remap surface as drag-reorder (each replay's anchor channel and
     * every camera {@code EntityClip} selector) so any keyframe / clip
     * that referenced an absolute replay index keeps pointing at the
     * right replay after the permutation.
     *
     * <p>The remap has to be applied per-move rather than once at the end
     * because each remove/insert shifts the indices of subsequent moves —
     * a multi-replay batch is a composition of single-element rotations,
     * not a free permutation. Applying {@code MathUtils.remapIndex} once
     * per move handles that composition correctly.
     *
     * <p>Category membership is intentionally untouched. A replay sitting
     * in {@code "actors/extras"} stays in that category after the move,
     * which means visually it lands at the top of its own category section
     * rather than the absolute top of the rendered list. To also strip
     * the category the user should chain this with "Move to group…" →
     * "None" — keeping the two actions separate preserves composability
     * with the grouping flow and matches what drag-reorder does (drag
     * within a category never reassigns its parent folder either).
     */
    private void moveSelectedReplaysToTop()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        /* View-order snapshot — keeps the user's visible top-to-bottom
         * arrangement intact after the move, regardless of click order
         * during multi-select. Returns Replay instances only, so a mixed
         * folder + replay selection is harmless (folder rows are
         * filtered out by the helper). */
        List<Replay> selected = this.getSelectedReplaysInViewOrder();

        if (selected.isEmpty())
        {
            return;
        }

        Replays replays = film.replays;

        film.preNotify(IValueListener.FLAG_UNMERGEABLE);

        for (int i = 0; i < selected.size(); i++)
        {
            Replay r = selected.get(i);
            int from = replays.getList().indexOf(r);
            int to = i;

            if (from < 0 || from == to)
            {
                /* Already at the target slot — no remove/insert needed,
                 * and remapping with from == to is a no-op anyway. Skip
                 * to keep the loop tight when the user picks a contiguous
                 * top-of-list block and clicks "move to top" redundantly. */
                continue;
            }

            replays.remove(r);
            replays.add(to, r);

            for (Replay replay : replays.getList())
            {
                if (replay.properties.get("anchor") instanceof KeyframeChannel<?> channel
                        && channel.getFactory() == KeyframeFactories.ANCHOR)
                {
                    KeyframeChannel<Anchor> keyframeChannel = (KeyframeChannel<Anchor>) channel;

                    for (Keyframe<Anchor> keyframe : keyframeChannel.getKeyframes())
                    {
                        keyframe.getValue().replay = MathUtils.remapIndex(keyframe.getValue().replay, from, to);
                    }
                }
            }

            for (Clip clip : film.camera.get())
            {
                if (clip instanceof EntityClip entityClip)
                {
                    entityClip.selector.set(MathUtils.remapIndex(entityClip.selector.get(), from, to));
                }
            }
        }

        replays.sync();
        film.postNotify(IValueListener.FLAG_UNMERGEABLE);

        this.refreshReplayList();
        this.restoreReplaySelection(selected);
        this.updateFilmEditor();
    }

    private void pasteToReplays(MapType data)
    {
        UIReplaysEditor replayEditor = this.panel.replayEditor;
        List<Replay> selectedReplays = replayEditor.replaysList.replays.getSelectedReplays();

        if (data == null)
        {
            return;
        }

        Map<String, UIKeyframes.PastedKeyframes> parsedKeyframes = UIKeyframes.parseKeyframes(data);

        if (parsedKeyframes.isEmpty())
        {
            return;
        }

        UINumberOverlayPanel offsetPanel = new UINumberOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_KEYFRAMES_TITLE, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_KEYFRAMES_DESCRIPTION, (n) ->
        {
            int tick = this.panel.getCursor();

            for (Replay replay : selectedReplays)
            {
                int randomOffset = (int) (n.intValue() * Math.random());

                for (Map.Entry<String, UIKeyframes.PastedKeyframes> entry : parsedKeyframes.entrySet())
                {
                    String id = entry.getKey();
                    UIKeyframes.PastedKeyframes pastedKeyframes = entry.getValue();
                    KeyframeChannel channel = this.findPasteChannel(replay, id, pastedKeyframes);

                    if (channel == null)
                    {
                        continue;
                    }

                    float min = Float.MAX_VALUE;

                    for (Keyframe kf : pastedKeyframes.keyframes)
                    {
                        min = Math.min(kf.getTick(), min);
                    }

                    for (Keyframe kf : pastedKeyframes.keyframes)
                    {
                        float finalTick = tick + (kf.getTick() - min) + randomOffset;
                        int idx = channel.insert(finalTick, kf.getValue());
                        Keyframe inserted = channel.get(idx);

                        inserted.copy(kf);
                        inserted.setTick(finalTick);
                    }

                    channel.sort();
                }
            }
        });

        UIOverlay.addOverlay(this.getContext(), offsetPanel);
    }

    private KeyframeChannel findPasteChannel(Replay replay, String id, UIKeyframes.PastedKeyframes pastedKeyframes)
    {
        BaseValue value = replay.keyframes.get(id);
        KeyframeChannel channel = value instanceof KeyframeChannel ? (KeyframeChannel) value : null;

        if (channel != null && channel.getFactory() == pastedKeyframes.factory)
        {
            return channel;
        }

        Form form = replay.form.get();

        if (form != null)
        {
            channel = replay.properties.getOrCreate(form, id);

            if (channel != null && channel.getFactory() == pastedKeyframes.factory)
            {
                return channel;
            }
        }

        channel = replay.properties.registerChannel(id, pastedKeyframes.factory);

        return channel != null && channel.getFactory() == pastedKeyframes.factory ? channel : null;
    }

    /**
     * Assigns a fresh random {@code limbPhaseOffset} to every selected
     * replay, so a row of duplicated walkers stops looking like a
     * marching band. The offsets are sampled uniformly in [0, 9.43) —
     * exactly one full limb-swing cycle, so any value within the range
     * lands on a unique phase. Setting persists with the replay
     * (it's a ValueFloat on Replay) so leave/rejoin keeps the desync.
     *
     * <p>Single-replay selections also work — gives that one actor an
     * arbitrary phase, useful when matching a recorded buddy who's
     * already at some non-zero phase.
     */
    private void randomizeLimbPhase()
    {
        List<Replay> selected = this.getSelectedReplays();

        if (selected.isEmpty())
        {
            return;
        }

        /* One full cycle of cos(pos * 0.6662) is 2π/0.6662 ≈ 9.43. We
         * sample a touch wider (10.0) so floating-point rounding never
         * accidentally clips two replays to the same phase. */
        Random random = new Random();

        for (Replay replay : selected)
        {
            replay.limbPhaseOffset.set((float) (random.nextDouble() * 10.0));
        }
    }

    private void openRandomTexturesOverlay()
    {
        List<Replay> selected = new ArrayList<>(this.getSelectedReplays());

        if (selected.size() < 2)
        {
            return;
        }

        UIFolderOverlayPanel panel = new UIFolderOverlayPanel(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_TITLE, UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_DESCRIPTION, (folder) ->
        {
            this.applyRandomTextures(folder, selected, this.getContext());
        }).confirmLabel(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_APPLY);

        UIOverlay.addOverlay(this.getContext(), panel, 320, 0.8F);
    }

    private void applyRandomTextures(Link folder, List<Replay> replays, UIContext context)
    {
        if (folder == null || folder.source.isEmpty())
        {
            context.notifyError(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_ERROR);

            return;
        }

        List<Link> textures = this.collectTextures(folder);

        if (textures.isEmpty())
        {
            context.notifyError(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_ERROR);

            return;
        }

        int applied = 0;
        Random random = new Random();

        for (Replay replay : replays)
        {
            Form form = replay.form.get();

            if (form == null)
            {
                continue;
            }

            Form copy = FormUtils.copy(form);
            BaseValue property = FormUtils.getProperty(copy, "texture");

            if (property instanceof ValueLink valueLink)
            {
                valueLink.set(textures.get(random.nextInt(textures.size())));
                replay.form.set(copy);
                applied += 1;
            }
        }

        if (applied == 0)
        {
            context.notifyError(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_ERROR);

            return;
        }

        this.updateFilmEditor();
    }

    private List<Link> collectTextures(Link folder)
    {
        List<Link> textures = new ArrayList<>();

        for (Link link : BBSMod.getProvider().getLinksFromPath(folder, false))
        {
            if (!link.path.endsWith("/") && link.path.endsWith(".png"))
            {
                textures.add(link);
            }
        }

        return textures;
    }

    private void processReplays()
    {
        Replay first = this.getSelectedReplayFirst();

        if (first == null)
        {
            return;
        }

        UIProcessReplaysPanel panel = new UIProcessReplaysPanel(first);

        /* Height bumped to fit the always-visible rotation modifier
         * section (header + Mode + Yaw + Pitch + Roll = 5 rows ≈ 116px
         * + margins) below the operation's own params and hint. The
         * 320×320 original was sized exactly to the pre-modifier content
         * and was clipping the rotation rows under the confirm button.
         * 600 leaves comfortable slack for the new section without
         * dominating the screen at standard GUI scale. */
        UIOverlay.addOverlay(this.getContext(), panel, 320, 600);
    }

    private static List<String> collectProcessChannelIds(Replay replay)
    {
        ArrayList<String> out = new ArrayList<>();
        HashSet<String> added = new HashSet<>();

        for (String id : ReplayKeyframes.CURATED_CHANNELS)
        {
            BaseValue baseValue = replay.keyframes.get(id);

            if (baseValue instanceof KeyframeChannel<?> channel && KeyframeFactories.isNumeric(channel.getFactory()))
            {
                out.add(id);
                added.add(id);
            }
        }

        for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
        {
            if (!KeyframeFactories.isNumeric(channel.getFactory()) || added.contains(channel.getId()))
            {
                continue;
            }

            out.add(channel.getId());
        }

        return out;
    }

    private class UIProcessReplaysPanel extends UIConfirmOverlayPanel
    {
        private final UIStringList properties = new UIStringList(null)
        {
            @Override
            protected void renderElementPart(UIContext context, String element, int i, int x, int y, boolean hover, boolean selected)
            {
                int h = this.scroll.scrollItemSize;
                int color = UIReplaysEditor.getColor(element);
                Icon icon = UIReplaysEditor.getIcon(element);

                context.batcher.box(x, y, x + 2, y + h, Colors.A100 | color);
                context.batcher.gradientHBox(x + 2, y, x + 24, y + h, Colors.A25 | color, color);
                context.batcher.icon(icon, x + 2, y + h / 2F, 0F, 0.5F);
                context.batcher.textShadow(this.elementToString(context, i, element), x + 24, y + (h - context.batcher.getFont().getHeight()) / 2, hover ? Colors.HIGHLIGHT : Colors.WHITE);
            }
        };

        private final UIPanelBase<UIElement> modes = new UIPanelBase<>(Direction.TOP);
        private final UINormalProcessView normal = new UINormalProcessView();
        private final UIAdvancedProcessView advanced = new UIAdvancedProcessView();

        public UIProcessReplaysPanel(Replay first)
        {
            super(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_TITLE, IKey.EMPTY, null);

            this.message.setVisible(false);

            this.properties.scroll.scrollItemSize = 16;

            for (String id : collectProcessChannelIds(first))
            {
                this.properties.add(id);
            }

            this.properties.background().multi();
            this.properties.update();

            if (!PROCESS_STATE.properties.isEmpty())
            {
                this.properties.setCurrentScroll(PROCESS_STATE.properties.get(0));
            }

            for (String property : PROCESS_STATE.properties)
            {
                this.properties.addIndex(this.properties.getList().indexOf(property));
            }

            this.modes.registerPanel(this.normal, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_MODE_NORMAL, Icons.SHAPES);
            this.modes.registerPanel(this.advanced, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_MODE_ADVANCED, Icons.CODE);
            this.modes.setPanel(PROCESS_STATE.advanced ? this.advanced : this.normal);

            UIElement body = new UIElement();
            body.relative(this.content).xy(6, 6).w(1F, -12).h(1F, -40);

            this.modes.relative(body).x(0).y(0).w(1F, -126).h(1F);

            this.properties.relative(body).x(1F, -120).y(20).w(120).h(1F, -20);

            this.confirm.w(1F, -10);
            this.content.add(body);
            body.add(this.modes, this.properties);
        }

        @Override
        public void confirm()
        {
            if (this.apply())
            {
                super.confirm();
            }
        }

        private boolean apply()
        {
            UIContext context = this.getContext();

            if (context == null)
            {
                context = UIReplayList.this.getContext();
            }

            if (context == null)
            {
                return false;
            }

            List<String> selectedProperties = new ArrayList<>(this.properties.getCurrent());

            List<ReplayBatchProcessor.VisibleReplay> visible = this.collectVisibleReplays();

            if (visible.isEmpty())
            {
                return false;
            }

            boolean isAdvanced = this.modes.view == this.advanced;

            PROCESS_STATE.advanced = isAdvanced;

            if (isAdvanced)
            {
                if (selectedProperties.isEmpty())
                {
                    context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_NO_CHANNELS);

                    return false;
                }

                PROCESS_STATE.properties = new ArrayList<>(selectedProperties);

                if (!this.applyAdvanced(context, visible, selectedProperties))
                {
                    return false;
                }
            }
            else
            {
                NormalOperation operation = this.normal.getSelectedOperation();

                if (operation == null)
                {
                    operation = NormalOperation.RANDOM;
                }

                if (operation != NormalOperation.LOOK_AT && selectedProperties.isEmpty())
                {
                    context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_NO_CHANNELS);

                    return false;
                }

                if (operation == NormalOperation.FIT_HEIGHT && !selectedProperties.contains("y"))
                {
                    context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_NEED_Y_CHANNEL);

                    return false;
                }

                PROCESS_STATE.properties = new ArrayList<>(selectedProperties);

                if (!this.applyNormal(context, visible, selectedProperties))
                {
                    return false;
                }
            }

            UIReplayList.this.updateFilmEditor();

            return true;
        }

        private List<ReplayBatchProcessor.VisibleReplay> collectVisibleReplays()
        {
            List<Replay> selected = UIReplayList.this.getSelectedReplaysInViewOrder();
            List<Replay> visible = new ArrayList<>();
            int min = Integer.MAX_VALUE;

            for (Replay replay : selected)
            {
                int visibleI = UIReplayList.this.getVisibleReplayIndex(replay);

                if (visibleI < 0)
                {
                    continue;
                }

                min = Math.min(min, visibleI);
                visible.add(replay);
            }

            if (min == Integer.MAX_VALUE || visible.isEmpty())
            {
                return new ArrayList<>();
            }

            List<ReplayBatchProcessor.VisibleReplay> out = new ArrayList<>();

            for (Replay replay : visible)
            {
                int visibleI = UIReplayList.this.getVisibleReplayIndex(replay);
                out.add(new ReplayBatchProcessor.VisibleReplay(replay, visibleI, visibleI - min));
            }

            return out;
        }

        private boolean applyAdvanced(UIContext context, List<ReplayBatchProcessor.VisibleReplay> selected, List<String> selectedProperties)
        {
            String expressionText = this.advanced.expression.getText();
            ReplayBatchProcessor.Error error = ReplayBatchProcessor.applyAdvanced(selected, selectedProperties, expressionText);

            if (error == ReplayBatchProcessor.Error.INVALID_EXPRESSION)
            {
                context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_INVALID_EXPRESSION);
                return false;
            }

            return error == null;
        }

        private boolean applyNormal(UIContext context, List<ReplayBatchProcessor.VisibleReplay> selected, List<String> selectedProperties)
        {
            NormalOperation operation = this.normal.getSelectedOperation();

            if (operation == null)
            {
                operation = NormalOperation.RANDOM;
            }

            PROCESS_STATE.operation = operation;

            if (operation == NormalOperation.RANDOM)
            {
                PROCESS_STATE.randomMin = this.normal.randomMin.getValue();
                PROCESS_STATE.randomMax = this.normal.randomMax.getValue();
            }
            else if (operation == NormalOperation.LINE)
            {
                PROCESS_STATE.lineOffset = this.normal.lineOffset.getValue();
            }
            else if (operation == NormalOperation.SQUARE || operation == NormalOperation.SQUARE_OUTLINE || operation == NormalOperation.CUBE || operation == NormalOperation.CIRCLE || operation == NormalOperation.CIRCLE_OUTLINE || operation == NormalOperation.SPHERE)
            {
                PROCESS_STATE.size = this.normal.size.getValue();
            }
            else if (operation == NormalOperation.SHIFT)
            {
                PROCESS_STATE.shift = this.normal.shift.getValue();
            }

            /* Rotation modifier is always read regardless of which
             * operation is selected — it stacks on top of any of them
             * (CIRCLE → SPREAD rotation = radial outward, RANDOM → RANDOM
             * rotation = chaotic dispersal, etc.). When mode is OFF the
             * backend short-circuits, so this is free. */
            PROCESS_STATE.rotateYaw = this.normal.rotateYaw.getValue();
            PROCESS_STATE.rotatePitch = this.normal.rotatePitch.getValue();
            PROCESS_STATE.rotateRoll = this.normal.rotateRoll.getValue();

            ReplayBatchProcessor.NormalParams params = new ReplayBatchProcessor.NormalParams();
            params.randomMin = PROCESS_STATE.randomMin;
            params.randomMax = PROCESS_STATE.randomMax;
            params.lineOffset = PROCESS_STATE.lineOffset;
            params.size = PROCESS_STATE.size;
            params.shift = PROCESS_STATE.shift;
            params.fill = PROCESS_STATE.fill;
            params.lookAtTarget = this.resolveLookAtTargetReplay();
            params.groundProvider = operation == NormalOperation.FIT_HEIGHT ? this.createGroundProvider() : null;
            params.rotateMode = PROCESS_STATE.rotateMode;
            params.rotateYaw = PROCESS_STATE.rotateYaw;
            params.rotatePitch = PROCESS_STATE.rotatePitch;
            params.rotateRoll = PROCESS_STATE.rotateRoll;

            ReplayBatchProcessor.Error error = ReplayBatchProcessor.applyNormal(selected, selectedProperties, operation.op, params);

            if (error == ReplayBatchProcessor.Error.NEED_TWO_CHANNELS)
            {
                context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_NEED_TWO_CHANNELS);
                return false;
            }
            else if (error == ReplayBatchProcessor.Error.NEED_THREE_CHANNELS)
            {
                context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_NEED_THREE_CHANNELS);
                return false;
            }
            else if (error == ReplayBatchProcessor.Error.NEED_Y_CHANNEL)
            {
                context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_NEED_Y_CHANNEL);
                return false;
            }
            else if (error == ReplayBatchProcessor.Error.NEED_TARGET)
            {
                context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_NO_TARGET);
                return false;
            }
            else if (error == ReplayBatchProcessor.Error.NO_WORLD)
            {
                context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_NO_WORLD);
                return false;
            }
            else if (error == ReplayBatchProcessor.Error.NEED_POSITION_CHANNELS)
            {
                context.notifyError(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ERROR_NEED_THREE_CHANNELS);
                return false;
            }

            return error == null;
        }

        private ReplayBatchProcessor.GroundProvider createGroundProvider()
        {
            MinecraftClient mc = MinecraftClient.getInstance();
            World world = mc.world;

            if (world == null)
            {
                return null;
            }

            HashMap<Long, Double> cache = new HashMap<>();

            return (x, z) ->
            {
                int bx = (int) Math.floor(x);
                int bz = (int) Math.floor(z);
                long key = (((long) bx) << 32) ^ (bz & 0xffffffffL);

                Double cached = cache.get(key);

                if (cached != null)
                {
                    return cached;
                }

                double top = world.getTopY() + 5;
                Vec3d pos = new Vec3d(x, top, z);
                BlockHitResult result = RayTracing.rayTrace(world, pos, new Vec3d(0D, -1D, 0D), top - world.getBottomY() + 5D);

                double y = Double.NaN;

                if (result != null && result.getType() != HitResult.Type.MISS)
                {
                    y = result.getPos().y;
                }

                cache.put(key, y);

                return y;
            };
        }

        private Replay resolveLookAtTargetReplay()
        {
            if (PROCESS_STATE.operation != NormalOperation.LOOK_AT)
            {
                return null;
            }

            Film film = UIReplayList.this.panel.getData();

            if (film == null)
            {
                return null;
            }

            List<Replay> replays = film.replays.getList();
            int index = PROCESS_STATE.lookAtTarget;

            if (index < 0 || index >= replays.size())
            {
                return null;
            }

            return replays.get(index);
        }

        private class UINormalProcessView extends UIElement
        {
            private final UILabelList<NormalOperation> operations;

            private final UITrackpad randomMin;
            private final UITrackpad randomMax;
            private final UITrackpad lineOffset;
            private final UITrackpad size;
            private final UITrackpad shift;
            private final UIToggle fill;
            private final UIButton lookAtTarget;
            /* Rotation modifier UI — lives in its own section below the
             * operation params and stays visible regardless of which
             * operation is picked. */
            private final UIElement rotationSection = new UIElement();
            private final UITrackpad rotateYaw;
            private final UITrackpad rotatePitch;
            private final UITrackpad rotateRoll;
            /** Cycles between {@link ReplayBatchProcessor.RotateMode} values
             *  on each click. Label is kept in sync by
             *  {@link #updateRotateModeLabel()}. */
            private final UIButton rotateMode;

            private final UIElement params = new UIElement();
            private final UIText hint = new UIText(IKey.EMPTY).padding(0, 0).lineHeight(10);

            public UINormalProcessView()
            {
                super();

                this.operations = new UILabelList<>((l) -> this.updateOperation())
                {
                    @Override
                    protected void renderElementPart(UIContext context, mchorse.bbs_mod.ui.utils.Label<NormalOperation> element, int i, int x, int y, boolean hover, boolean selected)
                    {
                        int h = this.scroll.scrollItemSize;
                        Icon icon = element.value.icon;

                        context.batcher.icon(icon, x + 3, y + (h - 16) / 2F);
                        context.batcher.textShadow(element.title.get(), x + 22, y + (h - context.batcher.getFont().getHeight()) / 2, hover ? Colors.HIGHLIGHT : Colors.WHITE);
                    }
                };
                this.operations.background();
                this.operations.scroll.scrollItemSize = UIConstants.CONTROL_HEIGHT;

                for (NormalOperation operation : NormalOperation.values())
                {
                    this.operations.add(operation.title, operation);
                }

                this.randomMin = new UITrackpad();
                this.randomMin.limit(-10000, 10000, false);
                this.randomMin.setValue(PROCESS_STATE.randomMin);

                this.randomMax = new UITrackpad();
                this.randomMax.limit(-10000, 10000, false);
                this.randomMax.setValue(PROCESS_STATE.randomMax);

                this.lineOffset = new UITrackpad();
                this.lineOffset.limit(-10000, 10000, false);
                this.lineOffset.setValue(PROCESS_STATE.lineOffset);

                this.size = new UITrackpad();
                this.size.limit(0, 10000, false);
                this.size.setValue(PROCESS_STATE.size);

                this.shift = new UITrackpad();
                this.shift.limit(-10000, 10000, false);
                this.shift.setValue(PROCESS_STATE.shift);

                this.fill = new UIToggle(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_FILL, PROCESS_STATE.fill, (b) -> PROCESS_STATE.fill = b.getValue());
                this.fill.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_FILL_TOOLTIP);

                this.lookAtTarget = new UIButton(IKey.EMPTY, (b) -> this.openLookAtTargetMenu());
                this.lookAtTarget.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_LOOK_AT_TARGET_TOOLTIP);

                /* Rotation modifier trackpads cover the full -360..360
                 * range. We don't normalize here — the backend composes
                 * cos/sin so 720° is equivalent to 0° and the user can
                 * dial intuitively without thinking about wrap-around.
                 * Interpretation depends on rotateMode: FIXED uses the
                 * value as-is, SPREAD treats it as the total range across
                 * the selection, RANDOM treats it as the symmetric range. */
                this.rotateYaw = new UITrackpad((v) -> PROCESS_STATE.rotateYaw = v);
                this.rotateYaw.limit(-360, 360, false);
                this.rotateYaw.setValue(PROCESS_STATE.rotateYaw);

                this.rotatePitch = new UITrackpad((v) -> PROCESS_STATE.rotatePitch = v);
                this.rotatePitch.limit(-360, 360, false);
                this.rotatePitch.setValue(PROCESS_STATE.rotatePitch);

                this.rotateRoll = new UITrackpad((v) -> PROCESS_STATE.rotateRoll = v);
                this.rotateRoll.limit(-360, 360, false);
                this.rotateRoll.setValue(PROCESS_STATE.rotateRoll);

                this.rotateMode = new UIButton(IKey.EMPTY, (b) -> this.cycleRotateMode());
                this.rotateMode.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_ROTATION_MODE);

                int opsHeight = UIConstants.CONTROL_HEIGHT * NormalOperation.values().length;

                this.operations.relative(this).xy(0, 0).w(1F).h(opsHeight);
                this.params.relative(this.operations).y(1F, UIConstants.MARGIN * 2).w(1F).h(UIConstants.CONTROL_HEIGHT * 2 + UIConstants.MARGIN);
                this.hint.relative(this.params).y(1F, UIConstants.MARGIN).w(1F);

                this.buildRotationSection();

                this.add(this.operations, this.params, this.hint, this.rotationSection);

                this.operations.setCurrentValue(PROCESS_STATE.operation);
                this.updateOperation();
                this.updateRotateModeLabel();
            }

            /**
             * Build the always-visible rotation modifier panel below the
             * hint text. Five rows: header, mode, yaw, pitch, roll —
             * stacked manually because {@code UI.row} only does
             * horizontal layout and this section needs vertical stacking.
             */
            private void buildRotationSection()
            {
                int rowH = UIConstants.CONTROL_HEIGHT;
                int margin = UIConstants.MARGIN;
                int step = rowH + margin;

                /* Section header — reuses the standard UI.label helper
                 * for consistent styling with other section labels. */
                UILabel header = UI.label(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_ROTATION, UIConstants.CONTROL_HEIGHT);
                header.relative(this.rotationSection).x(0).y(0).w(1F).h(rowH);

                UILabel modeLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_ROTATION_MODE, 56);
                UIElement modeRow = UI.row(modeLabel, this.rotateMode);
                modeRow.relative(this.rotationSection).x(0).y(step).w(1F).h(rowH).resize();

                UILabel yawLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_YAW, 56);
                UIElement yawRow = UI.row(yawLabel, this.rotateYaw);
                yawRow.relative(this.rotationSection).x(0).y(step * 2).w(1F).h(rowH).resize();

                UILabel pitchLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_PITCH, 56);
                UIElement pitchRow = UI.row(pitchLabel, this.rotatePitch);
                pitchRow.relative(this.rotationSection).x(0).y(step * 3).w(1F).h(rowH).resize();

                UILabel rollLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_ROLL, 56);
                UIElement rollRow = UI.row(rollLabel, this.rotateRoll);
                rollRow.relative(this.rotationSection).x(0).y(step * 4).w(1F).h(rowH).resize();

                /* 5 rows × (rowH + margin) − margin for the trailing gap
                 * that doesn't exist. */
                int sectionHeight = step * 5 - margin;

                this.rotationSection.relative(this.hint).y(1F, margin * 2).w(1F).h(sectionHeight);
                this.rotationSection.add(header, modeRow, yawRow, pitchRow, rollRow);
            }

            private void updateOperation()
            {
                NormalOperation operation = null;
                mchorse.bbs_mod.ui.utils.Label<NormalOperation> operationLabel = this.operations.getCurrentFirst();

                if (operationLabel != null)
                {
                    operation = operationLabel.value;
                }

                this.params.removeAll();
                int rows = 0;

                if (operation == NormalOperation.RANDOM)
                {
                    UILabel minLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_MIN, 36);
                    UILabel maxLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_MAX, 36);
                    UIElement row = UI.row(minLabel, this.randomMin, maxLabel, this.randomMax);
                    row.relative(this.params).w(1F).h(UIConstants.CONTROL_HEIGHT).resize();
                    this.params.add(row);
                    rows = 1;
                    this.hint.text(operation.hint);
                }
                else if (operation == NormalOperation.LINE)
                {
                    UILabel offsetLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_OFFSET, 56);
                    UIElement row = UI.row(offsetLabel, this.lineOffset);
                    row.relative(this.params).w(1F).h(UIConstants.CONTROL_HEIGHT).resize();
                    this.params.add(row);
                    rows = 1;
                    this.hint.text(operation.hint);
                }
                else if (operation == NormalOperation.SQUARE || operation == NormalOperation.SQUARE_OUTLINE)
                {
                    UILabel sizeLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_SIZE, 56);
                    UIElement row1 = UI.row(sizeLabel, this.size);
                    row1.relative(this.params).w(1F).h(UIConstants.CONTROL_HEIGHT).resize();
                    this.params.add(row1);
                    rows = 1;
                    this.hint.text(operation.hint);
                }
                else if (operation == NormalOperation.CUBE || operation == NormalOperation.SPHERE)
                {
                    UILabel sizeLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_SIZE, 56);
                    UIElement row = UI.row(sizeLabel, this.size);
                    row.relative(this.params).w(1F).h(UIConstants.CONTROL_HEIGHT).resize();
                    this.params.add(row);
                    rows = 1;
                    this.hint.text(operation.hint);
                }
                else if (operation == NormalOperation.CIRCLE || operation == NormalOperation.CIRCLE_OUTLINE)
                {
                    UILabel sizeLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_SIZE, 56);
                    UIElement row = UI.row(sizeLabel, this.size);
                    row.relative(this.params).w(1F).h(UIConstants.CONTROL_HEIGHT).resize();
                    this.params.add(row);
                    rows = 1;
                    this.hint.text(operation.hint);
                }
                else if (operation == NormalOperation.FIT_HEIGHT)
                {
                    this.hint.text(operation.hint);
                }
                else if (operation == NormalOperation.LOOK_AT)
                {
                    UILabel targetLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_LOOK_AT_TARGET, 56);
                    this.updateLookAtTargetLabel();
                    UIElement row = UI.row(targetLabel, this.lookAtTarget);
                    row.relative(this.params).w(1F).h(UIConstants.CONTROL_HEIGHT).resize();
                    this.params.add(row);
                    rows = 1;
                    this.hint.text(operation.hint);
                }
                else if (operation == NormalOperation.SHIFT)
                {
                    UILabel shiftLabel = this.paramLabel(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_PARAM_SHIFT, 56);
                    UIElement row = UI.row(shiftLabel, this.shift);
                    row.relative(this.params).w(1F).h(UIConstants.CONTROL_HEIGHT).resize();
                    this.params.add(row);
                    rows = 1;
                    this.hint.text(operation.hint);
                }
                else
                {
                    this.hint.text(IKey.EMPTY);
                }

                int y = UIConstants.CONTROL_HEIGHT + UIConstants.MARGIN;
                boolean showFill = operation == NormalOperation.CUBE || operation == NormalOperation.SPHERE;

                if (showFill)
                {
                    this.fill.relative(this.params).x(0).y(y).w(1F).h(UIConstants.CONTROL_HEIGHT);
                    this.params.add(this.fill);
                    rows += 1;
                }

                int height = rows <= 0 ? 0 : rows * UIConstants.CONTROL_HEIGHT + (rows - 1) * UIConstants.MARGIN;
                this.params.h(height);
                this.resize();
            }

            private NormalOperation getSelectedOperation()
            {
                mchorse.bbs_mod.ui.utils.Label<NormalOperation> operationLabel = this.operations.getCurrentFirst();

                return operationLabel == null ? null : operationLabel.value;
            }

            private void updateLookAtTargetLabel()
            {
                Film film = UIReplayList.this.panel.getData();

                if (film == null)
                {
                    this.lookAtTarget.label = IKey.constant("-");
                    return;
                }

                List<Replay> replays = film.replays.getList();
                int index = PROCESS_STATE.lookAtTarget;

                if (index < 0 || index >= replays.size())
                {
                    this.lookAtTarget.label = IKey.constant("-");
                    return;
                }

                this.lookAtTarget.label = IKey.constant(replays.get(index).getName());
            }

            private void openLookAtTargetMenu()
            {
                UIContext context = this.getContext();

                if (context == null)
                {
                    return;
                }

                Film film = UIReplayList.this.panel.getData();

                if (film == null)
                {
                    return;
                }

                context.replaceContextMenu((manager) ->
                {
                    manager.autoKeys();

                    List<Replay> replays = film.replays.getList();

                    for (int i = 0; i < replays.size(); i++)
                    {
                        int index = i;
                        Replay replay = replays.get(i);
                        manager.action(Icons.FILM, IKey.constant(replay.getName()), () ->
                        {
                            PROCESS_STATE.lookAtTarget = index;
                            this.updateLookAtTargetLabel();
                        });
                    }
                });
            }

            /** Sync the mode button's label with {@code PROCESS_STATE.rotateMode}.
             *  Called when the panel first opens and after each click that
             *  cycles the value. */
            private void updateRotateModeLabel()
            {
                IKey label;

                switch (PROCESS_STATE.rotateMode)
                {
                    case FIXED:
                        label = UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ROTATION_MODE_FIXED;
                        break;
                    case SPREAD:
                        label = UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ROTATION_MODE_SPREAD;
                        break;
                    case RANDOM:
                        label = UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ROTATION_MODE_RANDOM;
                        break;
                    case OFF:
                    default:
                        label = UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_ROTATION_MODE_OFF;
                        break;
                }

                this.rotateMode.label = label;
            }

            /** Cycle through {@link ReplayBatchProcessor.RotateMode} values
             *  on each click — OFF → FIXED → SPREAD → RANDOM → OFF. The
             *  modulo wrap means adding new modes later just appends; no
             *  reorder required. */
            private void cycleRotateMode()
            {
                ReplayBatchProcessor.RotateMode[] modes = ReplayBatchProcessor.RotateMode.values();
                int next = (PROCESS_STATE.rotateMode.ordinal() + 1) % modes.length;

                PROCESS_STATE.rotateMode = modes[next];

                this.updateRotateModeLabel();
            }

            private UILabel paramLabel(IKey key, int width)
            {
                UILabel label = UI.label(key, UIConstants.CONTROL_HEIGHT);
                label.w(width);

                return label.labelAnchor(0F, 0.5F);
            }

        }

        private class UIAdvancedProcessView extends UIElement
        {
            private final UITextbox expression = new UITextbox((t) -> PROCESS_STATE.expression = t);
            private final UIText description = new UIText(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_DESCRIPTION).padding(0, 0);

            public UIAdvancedProcessView()
            {
                super();

                this.expression.setText(PROCESS_STATE.expression);
                this.expression.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_EXPRESSION_TOOLTIP);
                this.expression.relative(this).xy(0, 0).w(1F).h(20);
                this.description.relative(this.expression).y(1F, 6).w(1F);

                this.add(this.expression, this.description);
            }
        }
    }

    private enum NormalOperation
    {
        RANDOM(ReplayBatchProcessor.Operation.RANDOM, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_RANDOM, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_RANDOM, Icons.SIX_STAR),
        LINE(ReplayBatchProcessor.Operation.LINE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_LINE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_LINE, Icons.LINE),
        SQUARE(ReplayBatchProcessor.Operation.SQUARE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_SQUARE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_SHAPES, Icons.SQUARE),
        SQUARE_OUTLINE(ReplayBatchProcessor.Operation.SQUARE_OUTLINE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_SQUARE_OUTLINE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_SHAPES, Icons.OUTLINE),
        CUBE(ReplayBatchProcessor.Operation.CUBE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_CUBE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_CUBE, Icons.BLOCK),
        CIRCLE(ReplayBatchProcessor.Operation.CIRCLE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_CIRCLE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_SHAPES, Icons.CIRCLE),
        CIRCLE_OUTLINE(ReplayBatchProcessor.Operation.CIRCLE_OUTLINE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_CIRCLE_OUTLINE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_SHAPES, Icons.OUTLINE_SPHERE),
        SPHERE(ReplayBatchProcessor.Operation.SPHERE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_SPHERE, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_SPHERE, Icons.SPHERE),
        FIT_HEIGHT(ReplayBatchProcessor.Operation.FIT_HEIGHT, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_FIT_HEIGHT, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_FIT_HEIGHT, Icons.ARROW_DOWN),
        LOOK_AT(ReplayBatchProcessor.Operation.LOOK_AT, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_LOOK_AT, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_LOOK_AT, Icons.LOOKING),
        SHIFT(ReplayBatchProcessor.Operation.SHIFT, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_OP_SHIFT, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS_HINT_SHIFT, Icons.SHIFT_TO);

        public final ReplayBatchProcessor.Operation op;
        public final IKey title;
        public final IKey hint;
        public final Icon icon;

        NormalOperation(ReplayBatchProcessor.Operation op, IKey title, IKey hint, Icon icon)
        {
            this.op = op;
            this.title = title;
            this.hint = hint;
            this.icon = icon;
        }
    }

    private void offsetTimeReplays()
    {
        Replay first = this.getSelectedReplayFirst();

        if (first == null)
        {
            return;
        }

        UITextbox tick = new UITextbox((t) -> LAST_OFFSET = t);
        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME_TITLE, UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME_DESCRIPTION, (b) ->
        {
            if (b)
            {
                MathBuilder builder = new MathBuilder();
                int min = Integer.MAX_VALUE;

                builder.register("i");
                builder.register("o");

                IExpression parse = null;

                try
                {
                    parse = builder.parse(tick.getText());
                }
                catch (Exception e)
                {}

                Film film = this.panel.getData();
                List<Replay> selected = this.getSelectedReplaysInViewOrder();

                for (Replay replay : selected)
                {
                    int visibleI = this.getVisibleReplayIndex(replay);

                    if (visibleI < 0)
                    {
                        continue;
                    }

                    min = Math.min(min, visibleI);
                }

                if (min == Integer.MAX_VALUE)
                {
                    return;
                }

                for (Replay replay : selected)
                {
                    int visibleI = this.getVisibleReplayIndex(replay);

                    if (visibleI < 0)
                    {
                        continue;
                    }

                    builder.variables.get("i").set(visibleI);
                    builder.variables.get("o").set(visibleI - min);

                    float tickv = parse == null ? 0F : (float) parse.doubleValue();

                    BaseValue.edit(replay, (r) -> r.shift(tickv));
                }
            }
        });

        tick.setText(LAST_OFFSET);
        tick.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME_EXPRESSION_TOOLTIP);
        tick.relative(panel.confirm).y(-1F, -5).w(1F).h(20);

        panel.confirm.w(1F, -10);
        panel.content.add(tick);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    public void copyReplay()
    {
        MapType replays = new MapType();
        ListType replayList = new ListType();

        replays.put("replays", replayList);

        for (Replay replay : this.getSelectedReplays())
        {
            replayList.add(replay.toData());
        }

        Window.setClipboard(replays, "_CopyReplay");
    }

    public void copyReplayCategory(String rawCategory)
    {
        Film film = this.panel.getData();
        String category = Replay.normalizeCategory(rawCategory);

        if (film == null || category.isEmpty())
        {
            return;
        }

        MapType data = new MapType();
        ListType categories = new ListType();
        ListType replayList = new ListType();
        MapType groups = new MapType();

        data.putString("root", category);
        data.put("categories", categories);
        data.put("replays", replayList);
        data.put("groups", groups);

        for (String name : this.collectCategoryNames(film))
        {
            if (isSameOrChild(name, category))
            {
                categories.addString(name);
            }
        }

        for (Replay replay : film.replays.getList())
        {
            if (isSameOrChild(Replay.normalizeCategory(replay.category.get()), category))
            {
                replayList.add(replay.toData());
            }
        }

        for (mchorse.bbs_mod.film.replays.ReplayCategoryGroup group : film.categoryGroups.getAllGroups())
        {
            String id = group.getId();

            if (isSameOrChild(id, category) && group.hasAnyKeyframes())
            {
                groups.put(id, group.toData());
            }
        }

        Window.setClipboard(data, "_CopyReplayCategory");
    }

    public void pasteReplay(MapType data)
    {
        this.pasteReplay(data, this.resolveContextTargetCategory());
    }

    public void pasteReplayFromClipboard()
    {
        MapType data = Window.getClipboardMap("_CopyReplay");

        if (data != null)
        {
            this.pasteReplay(data);
        }
    }

    public void pasteReplayFromClipboard(String rawTargetCategory)
    {
        MapType data = Window.getClipboardMap("_CopyReplay");

        if (data != null)
        {
            this.pasteReplay(data, rawTargetCategory);
        }
    }

    /**
     * Paste replays from clipboard data into a specific target group. Used by
     * both the regular context menu (target inferred from the right-click
     * site via {@link #resolvePasteTargetCategory()}) and the grid header
     * paste action (target is the column's category, passed explicitly).
     *
     * <p>The clipboard payload stores each replay's original category, but
     * we deliberately reset it to {@code targetCategory} so the user's
     * "paste here" intent wins — same way drag-drop reassigns. Without this
     * step every paste would land back in the source group regardless of
     * where the user opened the menu, which was the entire bug report.
     */
    public void pasteReplay(MapType data, String rawTargetCategory)
    {
        Film film = this.panel.getData();

        if (film == null || data == null)
        {
            return;
        }

        ListType replays = data.getList("replays");
        String targetCategory = Replay.normalizeCategory(rawTargetCategory);
        Replay last = null;

        for (BaseType replayType : replays)
        {
            Replay replay = film.replays.addReplay();

            BaseValue.edit(replay, (r) -> r.fromData(replayType));
            replay.category.set(targetCategory);

            last = replay;
        }

        if (last != null)
        {
            if (!targetCategory.isEmpty())
            {
                this.collapsedCategories.remove(targetCategory);
            }

            this.refreshReplayList();
            this.update();
            this.panel.replayEditor.setReplay(last);
            this.scrollToReplay(last);
            this.updateFilmEditor();
        }
    }

    /**
     * Resolve the most specific group context for a replay create/paste
     * action, preferring folder-row context (right-clicking a folder directly)
     * over column scope ({@link #rootCategoryFilter}) over root. Returns the
     * normalized category — never null. Used both when pasting replays and
     * when adding a brand-new one so a right-click "Add replay" inside a grid
     * column / folder lands in that group instead of root.
     */
    private String resolveContextTargetCategory()
    {
        if (this.contextFolderCategoryName != null && !this.contextFolderCategoryName.isEmpty())
        {
            return Replay.normalizeCategory(this.contextFolderCategoryName);
        }

        if (this.rootCategoryFilter != null && !this.rootCategoryFilter.isEmpty())
        {
            return Replay.normalizeCategory(this.rootCategoryFilter);
        }

        return "";
    }

    public void pasteReplayCategory(MapType data, String rawParent)
    {
        Film film = this.panel.getData();

        if (film == null || data == null)
        {
            return;
        }

        String root = Replay.normalizeCategory(data.getString("root"));

        if (root.isEmpty())
        {
            return;
        }

        String parent = Replay.normalizeCategory(rawParent);
        String newRoot = this.uniqueCategoryPath(film, parent, categoryLeaf(root), "");
        Set<String> names = new HashSet<>(film.replayCategoryNames.get());
        ListType categories = data.getList("categories");
        ListType replays = data.getList("replays");
        MapType groups = data.getMap("groups");
        Replay last = null;

        for (int i = 0; i < categories.size(); i++)
        {
            String category = Replay.normalizeCategory(categories.getString(i));

            if (isSameOrChild(category, root))
            {
                names.add(rewriteCategoryPrefix(category, root, newRoot));
            }
        }

        names.add(newRoot);
        film.replayCategoryNames.set(names);

        for (String key : groups.keys())
        {
            String category = Replay.normalizeCategory(key);

            if (isSameOrChild(category, root))
            {
                String rewritten = rewriteCategoryPrefix(category, root, newRoot);
                mchorse.bbs_mod.film.replays.ReplayCategoryGroup group = film.categoryGroups.getOrCreate(rewritten);

                BaseValue.edit(group, (g) -> g.fromData(groups.getMap(key)));
            }
        }

        for (BaseType replayType : replays)
        {
            Replay replay = film.replays.addReplay();

            BaseValue.edit(replay, (r) -> r.fromData(replayType));
            replay.category.set(rewriteCategoryPrefix(Replay.normalizeCategory(replay.category.get()), root, newRoot));

            last = replay;
        }

        this.collapsedCategories.remove(newRoot);
        this.refreshReplayList();
        this.update();

        if (last != null)
        {
            this.panel.replayEditor.setReplay(last);
            this.scrollToReplay(last);
        }
        else
        {
            this.editCategoryGroup(newRoot);
        }

        this.updateFilmEditor();
    }

    public void pasteReplayCategoryFromClipboard(String rawParent)
    {
        MapType data = Window.getClipboardMap("_CopyReplayCategory");

        if (data != null)
        {
            this.pasteReplayCategory(data, rawParent);
        }
    }

    private void pasteKeyframesToReplaysFromClipboard()
    {
        MapType data = Window.getClipboardMap("_CopyKeyframes");

        if (data != null)
        {
            this.pasteToReplays(data);
        }
    }

    public void openFormEditor(ValueForm form, boolean editing, Consumer<Form> consumer)
    {
        UIElement target = this.panel;

        if (this.getRoot() != null)
        {
            UIElement container = this.getParentContainer();

            if (container != null)
            {
                target = container;
            }
        }

        if (target == null || target.getContext() == null || form == null)
        {
            return;
        }

        UIFormPalette palette = UIFormPalette.open(target, editing, form.get(), (f) ->
        {
            for (Replay replay : this.getSelectedReplays())
            {
                replay.form.set(FormUtils.copy(f));
            }

            this.updateFilmEditor();

            if (consumer != null)
            {
                consumer.accept(f);
            }
            else if (this.formConsumer != null)
            {
                this.formConsumer.accept(f);
            }
        });

        if (palette != null)
        {
            palette.updatable();
        }
    }

    public void addReplay()
    {
        if (this.panel == null || this.panel.getData() == null)
        {
            return;
        }

        Camera camera = this.panel.getCamera();

        if (camera == null)
        {
            return;
        }

        World world = MinecraftClient.getInstance().world;
        Vector3d position = new Vector3d(camera.getLookDirection()).mul(5F).add(camera.position);

        if (world != null)
        {
            BlockHitResult blockHitResult = RayTracing.rayTrace(world, camera, 64F);

            if (blockHitResult != null && blockHitResult.getType() != HitResult.Type.MISS)
            {
                Vec3d p = blockHitResult.getPos();

                position.set(p.x, p.y, p.z);
            }
        }

        this.addReplay(position, camera.rotation.x, camera.rotation.y + MathUtils.PI);
    }

    private void fromCamera(int duration)
    {
        Position position = new Position();
        Clips camera = this.panel.getData().camera;
        CameraClipContext context = new CameraClipContext();

        Film film = this.panel.getData();
        Replay replay = film.replays.addReplay();

        replay.category.set("");

        context.clips = camera;

        for (int i = 0; i < duration; i++)
        {
            context.clipData.clear();
            context.setup(i, 0F);

            for (Clip clip : context.clips.getClips(i))
            {
                context.apply(clip, position);
            }

            context.currentLayer = 0;

            float yaw = position.angle.yaw - 180;

            replay.keyframes.x.insert(i, position.point.x);
            replay.keyframes.y.insert(i, position.point.y);
            replay.keyframes.z.insert(i, position.point.z);
            replay.keyframes.yaw.insert(i, (double) yaw);
            replay.keyframes.headYaw.insert(i, (double) yaw);
            replay.keyframes.bodyYaw.insert(i, (double) yaw);
            replay.keyframes.pitch.insert(i, (double) position.angle.pitch);
        }

        this.refreshReplayList();
        this.update();
        this.panel.replayEditor.setReplay(replay);
        this.scrollToReplay(replay);
        this.updateFilmEditor();

        this.openFormEditor(replay.form, false, null);
    }

    private void fromModelBlock()
    {
        ArrayList<ModelBlockEntity> modelBlocks = new ArrayList<>(BBSRendering.capturedModelBlocks);
        UISearchList<String> search = new UISearchList<>(new UIStringList(null));
        UIList<String> list = search.list;
        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_FROM_MODEL_BLOCK_TITLE, UIKeys.SCENE_REPLAYS_CONTEXT_FROM_MODEL_BLOCK_DESCRIPTION, (b) ->
        {
            if (b)
            {
                int index = list.getIndex();
                ModelBlockEntity modelBlock = CollectionUtils.getSafe(modelBlocks, index);

                if (modelBlock != null)
                {
                    this.fromModelBlock(modelBlock);
                }
            }
        });

        modelBlocks.sort(Comparator.comparing(ModelBlockEntity::getName));

        for (ModelBlockEntity modelBlock : modelBlocks)
        {
            list.add(modelBlock.getName());
        }

        list.background();
        search.relative(panel.confirm).y(-5).w(1F).h(16 * 9 + 20).anchor(0F, 1F);

        panel.confirm.w(1F, -10);
        panel.content.add(search);

        UIOverlay.addOverlay(this.getContext(), panel, 240, 300);
    }

    private void fromModelBlock(ModelBlockEntity modelBlock)
    {
        Film film = this.panel.getData();
        Replay replay = film.replays.addReplay();

        replay.category.set("");

        BlockPos blockPos = modelBlock.getPos();
        ModelProperties properties = modelBlock.getProperties();
        Transform transform = properties.getTransform().copy();
        double x = blockPos.getX() + transform.translate.x + 0.5D;
        double y = blockPos.getY() + transform.translate.y;
        double z = blockPos.getZ() + transform.translate.z + 0.5D;

        transform.translate.set(0, 0, 0);

        replay.shadow.set(properties.isShadow());
        replay.form.set(FormUtils.copy(properties.getForm()));
        replay.keyframes.x.insert(0, x);
        replay.keyframes.y.insert(0, y);
        replay.keyframes.z.insert(0, z);

        if (!transform.isDefault())
        {
            if (
                transform.rotate.x == 0 && transform.rotate.z == 0 &&
                transform.scale.x == 1 && transform.scale.y == 1 && transform.scale.z == 1
            ) {
                double yaw = -Math.toDegrees(transform.rotate.y);

                replay.keyframes.yaw.insert(0, yaw);
                replay.keyframes.headYaw.insert(0, yaw);
                replay.keyframes.bodyYaw.insert(0, yaw);
            }
            else
            {
                AnchorForm form = new AnchorForm();
                BodyPart part = new BodyPart("");

                part.setForm(replay.form.get());
                form.transform.set(transform);
                form.parts.addBodyPart(part);

                replay.form.set(form);
            }
        }

        this.refreshReplayList();
        this.update();
        this.panel.replayEditor.setReplay(replay);
        this.scrollToReplay(replay);
        this.updateFilmEditor();
    }

    public void addReplay(Vector3d position, float pitch, float yaw)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        Replay replay = film.replays.addReplay();

        /* Honour the column / folder the user added from (grid view) so a
         * right-click "Add replay" inside a group lands in that group instead
         * of always dropping into "(root)". */
        replay.category.set(this.resolveContextTargetCategory());

        replay.keyframes.x.insert(0, position.x);
        replay.keyframes.y.insert(0, position.y);
        replay.keyframes.z.insert(0, position.z);

        replay.keyframes.pitch.insert(0, (double) pitch);
        replay.keyframes.yaw.insert(0, (double) yaw);
        replay.keyframes.headYaw.insert(0, (double) yaw);
        replay.keyframes.bodyYaw.insert(0, (double) yaw);

        this.refreshReplayList();
        this.update();
        this.panel.replayEditor.setReplay(replay);
        this.scrollToReplay(replay);
        this.updateFilmEditor();

        this.openFormEditor(replay.form, false, null);
    }

    private void updateFilmEditor()
    {
        this.panel.getController().createEntities();
        this.panel.replayEditor.updateChannelsList();
    }

    public void dupeReplay()
    {
        if (!this.hasReplaySelection())
        {
            return;
        }

        Replay last = null;

        for (Replay replay : this.getSelectedReplays())
        {
            Film film = this.panel.getData();
            Replay newReplay = film.replays.addReplay();

            newReplay.copy(replay);

            last = newReplay;
        }

        if (last != null)
        {
            this.refreshReplayList();
            this.update();
            this.panel.replayEditor.setReplay(last);
            this.scrollToReplay(last);
            this.updateFilmEditor();
        }
    }

    public void removeReplay()
    {
        if (!this.hasReplaySelection())
        {
            return;
        }

        Film film = this.panel.getData();
        List<Replay> removing = new ArrayList<>(this.getSelectedReplays());
        Replay focus = removing.get(0);
        int globalFocus = film.replays.getList().indexOf(focus);

        for (Replay replay : removing)
        {
            film.replays.remove(replay);
        }

        List<Replay> remaining = film.replays.getList();

        this.refreshReplayList();
        this.update();

        if (remaining.isEmpty())
        {
            this.panel.replayEditor.setReplay(null);
        }
        else
        {
            int idx = MathUtils.clamp(globalFocus, 0, remaining.size() - 1);
            Replay next = remaining.get(idx);

            this.panel.replayEditor.setReplay(next);
            this.scrollToReplay(next);
        }

        this.updateFilmEditor();
    }

    @Override
    protected String elementToString(UIContext context, int i, ReplayListEntry element)
    {
        if (element.isFolder())
        {
            return categoryLeaf(element.folderName);
        }

        int w = this.area.w - 20 - element.indent;

        return context.batcher.getFont().limitToWidth(element.replay.getName(), w);
    }

    @Override
    protected void renderElementPart(UIContext context, ReplayListEntry element, int i, int x, int y, boolean hover, boolean selected)
    {
        if (element.isFolder())
        {
            x += element.indent;

            /* Highlight folder row in the primary colour when its group is
             * the active edit target — matches a selected replay row so the
             * user can tell at a glance which group's keyframes are open. */
            if (this.isActiveCategoryGroup(element.folderName))
            {
                context.batcher.box(this.area.x, y, this.area.x + this.area.w, y + this.scroll.scrollItemSize, Colors.A50 | BBSSettings.primaryColor.get());
            }

            boolean collapsed = this.collapsedCategories.contains(Replay.normalizeCategory(element.folderName));

            /* Larger, vertically-centred, full-white expand caret so group rows read clearly
             * (the stock 16px glyph pinned to the row top was easy to miss). */
            Icon arrow = collapsed ? Icons.ARROW_RIGHT : Icons.ARROW_DOWN;
            float arrowSize = 16F * 1.4F;
            float arrowY = y + (this.scroll.scrollItemSize - arrowSize) / 2F;

            context.batcher.iconScaled(arrow, Colors.WHITE, x, arrowY, arrowSize, arrowSize);

            super.renderElementPart(context, element, i, x + 16, y, hover, selected);

            return;
        }

        x += element.indent;

        Replay replay = element.replay;

        if (replay.enabled.get())
        {
            super.renderElementPart(context, element, i, x, y, hover, selected);
        }
        else
        {
            context.batcher.textShadow(this.elementToString(context, i, element), x + 4, y + (this.scroll.scrollItemSize - context.batcher.getFont().getHeight()) / 2, hover ? Colors.mulRGB(Colors.HIGHLIGHT, 0.75F) : Colors.GRAY);
        }

        Form form = replay.form.get();

        /* When the user has disabled replay previews (eye icon in the bar)
         * skip the per-row live model render entirely — that's the heavy
         * part of the row: FormUtilsClient.renderUI pumps a 40×40 model
         * draw through the stencil pipeline for every visible row, every
         * frame, and on long replay lists this dominates the panel's
         * frame budget. The first-person arrow indicator is also dropped
         * here so the row stays purely text — the user said the name is
         * enough because they can already see the rig in the scene. */
        if (form != null && BBSSettings.replayListShowPreview.get())
        {
            int formX = this.area.x + this.area.w - 30;

            context.batcher.clip(formX, y, 40, 20, context);

            int formY = y - 10;

            FormUtilsClient.renderUI(form, context, formX, formY, formX + 40, formY + 40);

            context.batcher.unclip(context);

            if (replay.fp.get())
            {
                context.batcher.outlinedIcon(Icons.ARROW_UP, formX, formY + 20, 0.5F, 0.5F);
            }
        }
    }
}
