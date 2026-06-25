package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.UIDataUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;
import java.util.function.Consumer;

public class UIReplaysListPanel extends UIElement
{
    private static final int BAR_HEIGHT = 20;
    private static final int BAR_ICON_SIZE = 20;
    private static final int BAR_ICON_MARGIN = 2;

    private final UIFilmPanel filmPanel;

    public final UIElement content = new UIElement();
    public final UIElement bar = new UIElement();
    public final UIElement leftBar = new UIElement();
    public final UIElement rightBar = new UIElement();
    public final UIIcon addReplay;
    public final UIIcon dupeReplay;
    public final UIIcon removeReplay;
    public final UIIcon toggleGridView;
    /** Sits to the immediate left of {@link #toggleGridView}. Flips the live
     *  per-row model preview off — when off, rows render as plain text. The
     *  preview is the dominant per-frame cost on long replay lists (each row
     *  fires a 40x40 stencil-buffered model render), so this is a hard win
     *  for users running heavy scenes. The icon doubles as the indicator —
     *  {@link Icons#VISIBLE} when previews are on, {@link Icons#INVISIBLE}
     *  when off, refreshed on every toggle. */
    public final UIIcon togglePreview;

    public final UIReplayList replays;
    /** Alternative view of the same data; visible when
     *  {@link BBSSettings#replayListGridView} is true. {@link #replays}
     *  remains the source of truth for external selection-state callers. */
    public final UIReplayGrid grid;
    /** Third view: Blender/Roblox scene-collection style outliner. Compact
     *  14px text-only rows in a collapsible folder tree with per-replay eye
     *  icons. No model preview thumbnails — negligible per-frame cost. */
    public final UIReplaySceneCollection scene;

    private final Area rightClickAnchorArea = new Area();

    public UIReplaysListPanel(UIFilmPanel panel, Consumer<List<Replay>> callback, Consumer<Form> formConsumer)
    {
        this.filmPanel = panel;
        this.replays = new UIReplayList(callback, formConsumer, panel);
        this.grid = new UIReplayGrid(panel, callback, formConsumer);
        this.scene = new UIReplaySceneCollection(callback, formConsumer, panel);

        /* The scene-collection outliner is now the ONLY replay view. Force it
         * on regardless of any persisted or legacy view-mode value so neither
         * the grid nor the old flat list can ever be shown again. */
        BBSSettings.replayListViewMode.set(2);
        BBSSettings.replayListGridView.set(false);

        /* Mirror external refreshes into the grid and scene so they stay
         * in sync when they are the visible view. */
        this.replays.onAfterRefresh = () ->
        {
            int mode = BBSSettings.replayListViewMode.get();

            if (mode == 1)
            {
                this.grid.refreshReplayList();
            }
            else if (mode == 2)
            {
                this.scene.refreshReplayList();
            }
        };

        this.addReplay = new UIIcon(Icons.ADD, (b) -> this.activeAdd());
        this.dupeReplay = new UIIcon(Icons.DUPE, (b) -> this.activeDupe());
        this.removeReplay = new UIIcon(Icons.REMOVE, (b) -> this.activeRemove());
        this.toggleGridView = new UIIcon(() -> this.viewModeIcon(), (b) -> this.toggleGridView());
        /* Supplier form: the icon flips automatically with the toggle without
         * needing an explicit refresh in {@link #togglePreview()}. */
        this.togglePreview = new UIIcon(() -> this.previewIcon(), (b) -> this.togglePreview());
        this.togglePreview.tooltip(UIKeys.FILM_REPLAY_TOGGLE_PREVIEW, Direction.LEFT);

        int leftW = BAR_ICON_SIZE * 3 + BAR_ICON_MARGIN * 2;
        /* Two icons in the right bar now (preview + layout). They sit side-by-side
         * flush to the right edge so the layout-toggle stays at the very right
         * (matches what people are used to) and the new preview-toggle slots in
         * just to its left. */
        int rightW = BAR_ICON_SIZE * 2 + BAR_ICON_MARGIN;

        this.bar.relative(this.content).x(0).y(0).w(1F).h(BAR_HEIGHT);
        this.leftBar.relative(this.bar).x(0).y(0).w(leftW).h(BAR_HEIGHT).row(BAR_ICON_MARGIN).height(BAR_HEIGHT);
        this.rightBar.relative(this.bar).x(1F, -rightW).y(0).w(rightW).h(BAR_HEIGHT).row(BAR_ICON_MARGIN).height(BAR_HEIGHT);

        this.addReplay.w(BAR_ICON_SIZE);
        this.dupeReplay.w(BAR_ICON_SIZE);
        this.removeReplay.w(BAR_ICON_SIZE);
        this.toggleGridView.w(BAR_ICON_SIZE);
        this.togglePreview.w(BAR_ICON_SIZE);

        this.leftBar.add(this.addReplay, this.dupeReplay, this.removeReplay);
        /* The view-mode (layout) and preview toggles were removed: the scene
         * outliner is the only view now, and it never renders model previews,
         * so both toggles became dead controls. */
        this.bar.add(this.leftBar);

        this.replays.relative(this.content).x(0).y(0, BAR_HEIGHT).w(1F).h(1F, -BAR_HEIGHT);
        this.grid.relative(this.content).x(0).y(0, BAR_HEIGHT).w(1F).h(1F, -BAR_HEIGHT);
        this.scene.relative(this.content).x(0).y(0, BAR_HEIGHT).w(1F).h(1F, -BAR_HEIGHT);

        this.content.add(this.bar);
        this.applyViewMode();

        this.refreshEditPanelOffset();
        this.add(this.content);
    }

    /**
     * Add/remove the appropriate child for the current view mode so only one
     * of the two renders. Keeping both attached at once would double-render
     * scrollbars and double-handle clicks.
     */
    private void applyViewMode()
    {
        int mode = BBSSettings.replayListViewMode.get();

        if (this.replays.hasParent())
        {
            this.replays.removeFromParent();
        }

        if (this.grid.hasParent())
        {
            this.grid.removeFromParent();
        }

        if (this.scene.hasParent())
        {
            this.scene.removeFromParent();
        }

        if (mode == 1)
        {
            this.content.add(this.grid);
            this.grid.refreshReplayList();
        }
        else if (mode == 2)
        {
            this.content.add(this.scene);
            this.scene.refreshReplayList();
        }
        else
        {
            this.content.add(this.replays);
        }
    }

    private void toggleGridView()
    {
        int mode = BBSSettings.replayListViewMode.get();

        BBSSettings.replayListViewMode.set((mode + 1) % 3);
        /* Keep legacy boolean in sync for external callers that still check it */
        BBSSettings.replayListGridView.set(BBSSettings.replayListViewMode.get() == 1);
        this.applyViewMode();
        this.resize();
    }

    /**
     * Flip the live replay-row preview on/off. The actual render branch is
     * gated inside {@link UIReplayList#renderElementPart} — this method just
     * persists the toggle and refreshes the icon so the user can see the
     * current state at a glance. No need to rebuild the list: rows already
     * lay out the same with or without the preview thumbnail (the preview
     * draws over the trailing 30px slot, which stays empty when off).
     */
    private void togglePreview()
    {
        BBSSettings.replayListShowPreview.toggle();
    }

    private mchorse.bbs_mod.ui.utils.icons.Icon previewIcon()
    {
        return BBSSettings.replayListShowPreview.get() ? Icons.VISIBLE : Icons.INVISIBLE;
    }

    private mchorse.bbs_mod.ui.utils.icons.Icon viewModeIcon()
    {
        int mode = BBSSettings.replayListViewMode.get();

        if (mode == 1) return Icons.LAYOUT;
        if (mode == 2) return Icons.LIST;
        return Icons.NONE;
    }

    private void activeAdd()
    {
        int mode = BBSSettings.replayListViewMode.get();

        if (mode == 1)
        {
            this.grid.addReplay();
        }
        else if (mode == 2)
        {
            this.scene.addReplay();
        }
        else
        {
            this.replays.addReplay();
        }
    }

    private void activeDupe()
    {
        int mode = BBSSettings.replayListViewMode.get();

        if (mode == 1)
        {
            this.grid.dupeReplay();
        }
        else if (mode == 2)
        {
            this.scene.dupeReplay();
        }
        else
        {
            this.replays.dupeReplay();
        }
    }

    private void activeRemove()
    {
        int mode = BBSSettings.replayListViewMode.get();

        if (mode == 1)
        {
            this.grid.removeReplay();
        }
        else if (mode == 2)
        {
            this.scene.removeReplay();
        }
        else
        {
            this.replays.removeReplay();
        }
    }

    /**
     * The {@link UIReplayList} that holds the currently meaningful selection
     * for the visible view mode. In list mode that's the main {@link #replays}
     * field; in grid mode it's the focused column's per-category list.
     *
     * <p>The properties panel (label/name-tag/etc) uses this to commit edits
     * to the replay the user actually clicked on. Previously the panel
     * pointed straight at {@link #replays}, which in grid mode never receives
     * the click selections — so editing the label in compact mode would write
     * to whatever stale replay the hidden full-tree list had remembered,
     * producing the "rename hit the wrong replay" bug.
     */
    public UIReplayList getActiveList()
    {
        int mode = BBSSettings.replayListViewMode.get();

        if (mode == 1)
        {
            UIReplayList list = this.grid.primaryList();

            if (list != null)
            {
                return list;
            }
        }
        else if (mode == 2)
        {
            return this.scene;
        }

        return this.replays;
    }

    public void refreshEditPanelOffset()
    {
        int top = this.filmPanel.getEditPanelTopOffsetPx();
        this.content.relative(this).x(0).y(0, top).w(1F).h(1F, -top);
        this.resize();
    }

    private void updateButtonsState()
    {
        boolean hasFilm = this.filmPanel.getData() != null;
        int mode = BBSSettings.replayListViewMode.get();
        boolean hasSelection = mode == 1
            ? this.grid.hasReplaySelection()
            : (mode == 2 ? this.scene.hasReplaySelection() : this.replays.hasReplaySelection());

        this.addReplay.setEnabled(hasFilm);
        this.dupeReplay.setEnabled(hasSelection);
        this.removeReplay.setEnabled(hasSelection);
    }

    @Override
    public void render(UIContext context)
    {
        this.area.render(context.batcher, BBSSettings.baseSurface());
        this.updateButtonsState();
        context.batcher.box(this.bar.area.x, this.bar.area.y, this.bar.area.ex(), this.bar.area.ey(), BBSSettings.baseSurface());
        super.render(context);
    }
}
