package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.NaturalOrderComparator;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Alternative to {@link UIReplayList} that renders top-level groups as a
 * horizontal row of columns. Each column is its own filtered
 * {@link UIReplayList} scoped to one top-level category (plus a leading
 * "(root)" column for category-less replays). Columns shrink uniformly with
 * available width and start horizontal-scrolling once they would go below
 * {@link #MIN_COLUMN_WIDTH}. Toggled by {@link BBSSettings#replayListGridView}.
 *
 * <p>Column-level interactions live on the header strip:
 * <ul>
 *   <li>Left-click + drag → reorder columns horizontally. The order is kept
 *       in-memory only (resets when the editor reopens) so we don't have to
 *       extend the film data format for what is purely a view-time concern.</li>
 *   <li>Right-click → rename / edit-group-keyframes / remove the group, the
 *       same way the folder context menu works in the regular list view.</li>
 * </ul>
 *
 * <p>The grid also coordinates selection across columns: when one column's
 * selection becomes non-empty, the others are cleared so the user sees exactly
 * one "active" row at a time. Alt-picking from the 3D scene goes through
 * {@link #scrollToReplay(Replay)} so the visual selection follows the picked
 * replay into whichever column hosts it.</p>
 */
public class UIReplayGrid extends UIElement
{
    private static final int MIN_COLUMN_WIDTH = 80;
    private static final int PREFERRED_COLUMN_WIDTH = 140;
    private static final int HEADER_HEIGHT = 14;
    private static final int COLUMN_GAP = 2;

    /** Left-edge zone of the header strip dedicated to the collapse toggle.
     *  Click within this many pixels of the header's left edge triggers the
     *  collapse/expand, *not* a drag — keeps the icon click cheap to hit
     *  without ever conflicting with the column-reorder gesture. */
    private static final int TOGGLE_HIT_AREA = 14;

    /** Width a collapsed column shrinks to. Wide enough to show the chevron
     *  plus a short group name; long names truncate visually, which is fine
     *  because the user can hover or expand to read the rest. */
    private static final int COLLAPSED_COLUMN_WIDTH = 80;

    /** Cursor must move at least this many pixels horizontally before a header
     *  press is interpreted as a column drag (versus a simple click that opens
     *  the rename context menu or steals focus). Keeps accidental nudges from
     *  reordering the layout. */
    private static final int DRAG_THRESHOLD_PX = 4;

    public final UIFilmPanel panel;
    private final Consumer<List<Replay>> selectionCallback;
    private final Consumer<Form> formConsumer;

    public final UIScrollView scroll;
    private final List<Column> columns = new ArrayList<>();

    /** Column the user most recently interacted with — drives where new
     *  replays land when the user hits the "+" button while a non-empty
     *  selection isn't somewhere else. Null until the first interaction. */
    private Column focusedColumn;

    /** Re-entry guard. The columns' onAfterRefresh hooks pipe back into
     *  {@link #refreshReplayList()} so context-menu-driven category changes
     *  rebuild the column set, but we suppress re-entry while we are already
     *  refreshing (each column's setList call would otherwise fire the hook
     *  again). Keeps mutation paths from ping-ponging without losing the
     *  "refresh after external change" hook. */
    private boolean refreshing;

    /** Set of top-level categories last seen — used to skip the expensive
     *  full structural rebuild when only a column's contents changed. */
    private List<String> lastTopCategories = new ArrayList<>();

    /** User-defined column order. {@code null} = follow natural sort (default).
     *  Once the user drags any column, this list becomes authoritative.
     *  Categories not in the list fall back to natural order at the tail.
     *  The implicit "" (root) column is always pinned to index 0 regardless
     *  of this list — dragging it has no effect. */
    private List<String> userOrder;

    /** Categories whose column body is currently hidden. In-memory only, same
     *  as {@link #userOrder} — view-time state that we deliberately don't
     *  persist into the film data. Hidden lists skip render *and* input via
     *  {@code setVisible(false)}, so this is the main lever for taming lag
     *  when a group has hundreds of replays. */
    private final Set<String> collapsedCategories = new HashSet<>();

    /** Currently dragged column, or null when not dragging. */
    private Column draggingColumn;
    /** Cursor x at drag-press time — used to apply {@link #DRAG_THRESHOLD_PX}
     *  before we treat the press as a drag. */
    private int dragPressX;
    /** True once the press passed {@link #DRAG_THRESHOLD_PX}. */
    private boolean dragActive;

    /** Middle-mouse drag state for horizontal scrolling. */
    private boolean middleMouseDragging;
    private int middleMousePressX = Integer.MIN_VALUE;
    private double middleMouseScrollStart;

    private static final class Column
    {
        final String category;
        final UIElement container;
        final HeaderStrip headerStrip;
        final UILabel header;
        final UIReplayList list;

        Column(String category, UIElement container, HeaderStrip headerStrip, UILabel header, UIReplayList list)
        {
            this.category = category;
            this.container = container;
            this.headerStrip = headerStrip;
            this.header = header;
            this.list = list;
        }
    }

    public UIReplayGrid(UIFilmPanel panel, Consumer<List<Replay>> selectionCallback, Consumer<Form> formConsumer)
    {
        this.panel = panel;
        this.selectionCallback = selectionCallback;
        this.formConsumer = formConsumer;

        this.scroll = new UIScrollView(ScrollDirection.HORIZONTAL);
        this.scroll.scroll.scrollSpeed = 30;
        this.scroll.relative(this).x(0).y(0).w(1F).h(1F);

        this.add(this.scroll);
    }

    /**
     * Rebuild the column layout from the current film. Cheap enough to call
     * on every refresh — column lists internally diff their own entries.
     */
    public void refreshReplayList()
    {
        if (this.refreshing)
        {
            return;
        }

        this.refreshing = true;

        try
        {
            Film film = this.panel.getData();
            List<String> topCats = this.collectTopCategoriesOrdered(film);

            if (film == null)
            {
                this.scroll.removeAll();
                this.columns.clear();
                this.focusedColumn = null;
                this.lastTopCategories = topCats;
                return;
            }

            /* Skip the column rebuild when the category set hasn't shifted —
             * just refresh each column's contents. Avoids dropping focus /
             * selection state on every keyframe edit. */
            if (this.sameStructure(topCats))
            {
                for (Column col : this.columns)
                {
                    col.list.refreshReplayList();
                }

                return;
            }

            this.scroll.removeAll();
            this.columns.clear();
            this.focusedColumn = null;

            /* Drop collapse state for categories that no longer exist so a
             * deleted-then-recreated group doesn't come back collapsed. */
            this.collapsedCategories.retainAll(new HashSet<>(topCats));

            for (String cat : topCats)
            {
                Column col = this.buildColumn(cat);

                this.scroll.add(col.container);
                this.columns.add(col);

                col.list.refreshReplayList();
            }

            this.applyColumnLayout();
            this.lastTopCategories = topCats;
            this.resize();
        }
        finally
        {
            this.refreshing = false;
        }
    }

    private boolean sameStructure(List<String> topCats)
    {
        if (this.columns.size() != topCats.size())
        {
            return false;
        }

        for (int i = 0; i < topCats.size(); i++)
        {
            if (!this.columns.get(i).category.equals(topCats.get(i)))
            {
                return false;
            }
        }

        return true;
    }

    private Column buildColumn(String category)
    {
        UIElement container = new UIElement();

        HeaderStrip headerStrip = new HeaderStrip(category);
        headerStrip.relative(container).x(0).y(0).w(1F).h(HEADER_HEIGHT);

        /* Right-click on the header opens the same group context menu that's
         * available on the folder row in non-compact mode. Routing through
         * {@link UIElement#context} (rather than constructing a UIContextMenu
         * directly) lets the framework manage menu lifetime — close on click
         * outside, keyboard dismissal etc. */
        if (!category.isEmpty())
        {
            headerStrip.context(menu ->
            {
                /* Bind a fresh reference each time the menu opens so the
                 * actions hit the column that exists right now, even after
                 * structural rebuilds. */
                UIReplayList list = this.lookupListForCategory(category);

                if (list == null)
                {
                    return;
                }

                menu.action(Icons.POSE, UIKeys.SCENE_REPLAYS_CONTEXT_EDIT_GROUP, () -> list.editCategoryGroup(category));
                menu.action(Icons.EDIT, UIKeys.GENERAL_RENAME, () -> list.openRenameCategoryOverlay(category));
                menu.action(Icons.COPY, UIKeys.SCENE_REPLAYS_CONTEXT_COPY_GROUP, () -> list.copyReplayCategory(category));

                /* Surface clipboard-based paste right next to the copy so the
                 * user can stage a copy in one film, switch to another film,
                 * and paste the group with all its replays / sub-groups / group
                 * keyframes in a single click. Both clipboard payload kinds
                 * are honoured: a full group payload (_CopyReplayCategory)
                 * lands as a child of this column's category; a plain replay
                 * payload (_CopyReplay) drops the replays directly into this
                 * column. Same flow as the regular vertical-list folder menu,
                 * just plumbed through the column header. */
                MapType clipboardGroup = Window.getClipboardMap("_CopyReplayCategory");

                if (clipboardGroup != null)
                {
                    menu.action(Icons.PASTE, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_GROUP, () -> list.pasteReplayCategory(clipboardGroup, category));
                }

                MapType clipboardReplays = Window.getClipboardMap("_CopyReplay");

                if (clipboardReplays != null)
                {
                    menu.action(Icons.PASTE, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE, () -> list.pasteReplay(clipboardReplays, category));
                }

                menu.action(Icons.TRASH, UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE_CATEGORY, () -> list.removeReplayCategory(category));
            });
        }

        IKey title = category.isEmpty()
            ? IKey.constant("(root)")
            : IKey.constant(category);

        UILabel header = new UILabel(title);
        header.background(() -> BBSSettings.editorBackgroundColor());
        header.labelAnchor(0F, 0.5F);
        /* Leave the leftmost TOGGLE_HIT_AREA pixels for the collapse chevron
         * so the label never sits under the click zone. */
        header.relative(headerStrip).x(TOGGLE_HIT_AREA + 1).y(0).w(1F, -(TOGGLE_HIT_AREA + 4)).h(HEADER_HEIGHT);

        /* Invisible child that hosts the chevron's tooltip. We don't render
         * anything here (HeaderStrip already paints the icon) and we don't
         * claim clicks (no handlers, so the click bubbles up to HeaderStrip's
         * subMouseClicked which does the actual collapse/expand). The IKey is
         * a thunk so the tooltip text flips the instant the state does — no
         * need to rebuild this element on toggle. */
        UIElement chevronTooltip = new UIElement();
        chevronTooltip.relative(headerStrip).x(0).y(0).w(TOGGLE_HIT_AREA).h(HEADER_HEIGHT);
        chevronTooltip.tooltip((IKey) () ->
            (this.collapsedCategories.contains(category)
                ? UIKeys.SCENE_REPLAYS_GRID_EXPAND_GROUP
                : UIKeys.SCENE_REPLAYS_GRID_COLLAPSE_GROUP).get());

        headerStrip.add(chevronTooltip, header);

        Consumer<List<Replay>> wrappedCallback = (selected) ->
        {
            /* Mark this column as the active one for next add/dupe/remove
             * from the bar. */
            this.focusedColumn = findColumn(category);

            /* Clear every other column's selection on a plain click so the
             * user sees exactly one highlighted row across the grid.
             *
             * When Shift/Ctrl is held, preserve the other columns' selections
             * so the user can build a multi-select that spans columns —
             * keyframe edits and lock toggles then mirror to every selected
             * replay (see UIReplayGrid.getAllSelectedReplays and
             * UIReplaysEditor.collectMirrorTargets). */
            if (!selected.isEmpty() && !Window.isShiftPressed() && !Window.isCtrlPressed())
            {
                this.clearOtherColumnSelections(category);
            }

            if (this.selectionCallback != null)
            {
                this.selectionCallback.accept(selected);
            }
        };

        UIReplayList list = new UIReplayList(wrappedCallback, this.formConsumer, this.panel);
        list.rootCategoryFilter = category;
        list.background = Colors.A50;
        list.onAfterRefresh = this::refreshReplayList;
        list.relative(container).x(0).y(HEADER_HEIGHT + 1).w(1F).h(1F, -(HEADER_HEIGHT + 1));

        container.add(headerStrip, list);

        return new Column(category, container, headerStrip, header, list);
    }

    private Column findColumn(String category)
    {
        for (Column col : this.columns)
        {
            if (col.category.equals(category))
            {
                return col;
            }
        }

        return null;
    }

    /** Wipe selection on every column except the named one. */
    private void clearOtherColumnSelections(String keepCategory)
    {
        for (Column col : this.columns)
        {
            if (!col.category.equals(keepCategory))
            {
                col.list.current.clear();
            }
        }
    }

    /**
     * Visually focus the column hosting {@code replay} and clear selections
     * on the others. Called by {@link UIReplaysEditor#setReplay} so that
     * alt-picking a replay from the 3D scene also updates the grid columns
     * (which are independent UIReplayList instances and don't share selection
     * state with the hidden full-tree {@code replays} field on the panel).
     *
     * <p>No-op when the replay isn't visible in any column or when the grid
     * has no columns yet — keeps the call safe to make unconditionally from
     * the editor.
     */
    public void scrollToReplay(Replay replay)
    {
        if (replay == null || this.columns.isEmpty())
        {
            return;
        }

        String cat = Replay.normalizeCategory(replay.category.get());
        String top = topSegment(cat);

        Column target = this.findColumn(top);

        if (target == null)
        {
            /* Replay's category isn't represented as a column (yet). Refresh
             * once to give the grid a chance to rebuild for new categories,
             * then re-resolve. */
            this.refreshReplayList();
            target = this.findColumn(top);
        }

        if (target == null)
        {
            return;
        }

        this.clearOtherColumnSelections(target.category);
        target.list.scrollToReplay(replay);
        this.focusedColumn = target;
    }

    /**
     * Top-level group names (depth-1 prefix of any used category), plus an
     * implicit "" entry for the root column. Order: root first, then any
     * user-reordered categories in their chosen order, then any new
     * categories not yet placed in {@link #userOrder} sorted naturally.
     */
    private List<String> collectTopCategoriesOrdered(Film film)
    {
        List<String> result = new ArrayList<>();
        result.add("");

        if (film == null)
        {
            return result;
        }

        TreeSet<String> roots = new TreeSet<>((a, b) -> NaturalOrderComparator.compare(true, a, b));

        for (Replay r : film.replays.getList())
        {
            String c = Replay.normalizeCategory(r.category.get());

            if (!c.isEmpty())
            {
                roots.add(topSegment(c));
            }
        }

        for (String s : film.replayCategoryNames.get())
        {
            String c = Replay.normalizeCategory(s);

            if (!c.isEmpty())
            {
                roots.add(topSegment(c));
            }
        }

        if (this.userOrder == null || this.userOrder.isEmpty())
        {
            result.addAll(roots);
            return result;
        }

        /* Honor the user-defined order for known categories, drop dead
         * entries, and append newcomers in natural order at the tail. */
        for (String cat : this.userOrder)
        {
            if (roots.remove(cat))
            {
                result.add(cat);
            }
        }

        result.addAll(roots);
        return result;
    }

    private static String topSegment(String category)
    {
        int slash = category.indexOf('/');
        return slash < 0 ? category : category.substring(0, slash);
    }

    /** Width an expanded column should take, given how many columns of each
     *  kind currently exist. Collapsed columns are pinned to {@link
     *  #COLLAPSED_COLUMN_WIDTH}, so the available horizontal space is split
     *  only between the expanded ones. */
    private int computeExpandedColumnWidth(int expandedCount, int collapsedCount)
    {
        if (expandedCount <= 0)
        {
            return MIN_COLUMN_WIDTH;
        }

        int totalGaps = COLUMN_GAP * Math.max(0, expandedCount + collapsedCount - 1);
        int collapsedTotal = collapsedCount * COLLAPSED_COLUMN_WIDTH;
        int expandedAvail = this.area.w - collapsedTotal - totalGaps;
        int byCount = expandedAvail / expandedCount;

        if (byCount >= PREFERRED_COLUMN_WIDTH)
        {
            return PREFERRED_COLUMN_WIDTH;
        }

        return Math.max(MIN_COLUMN_WIDTH, byCount);
    }

    /**
     * Place columns horizontally and apply per-column visibility. Collapsed
     * columns get a fixed thin width and their list is hidden (no render, no
     * input) so the freed-up space goes to expanded columns. Called from
     * both {@link #refreshReplayList} (after structural rebuild) and
     * {@link #resize} (on container resize), as well as from
     * {@link #toggleCollapse} so the layout reflows immediately.
     */
    private void applyColumnLayout()
    {
        int expandedCount = 0;
        int collapsedCount = 0;

        for (Column col : this.columns)
        {
            if (this.collapsedCategories.contains(col.category))
            {
                collapsedCount++;
            }
            else
            {
                expandedCount++;
            }
        }

        int expandedW = this.computeExpandedColumnWidth(expandedCount, collapsedCount);
        int x = 0;

        for (Column col : this.columns)
        {
            boolean collapsed = this.collapsedCategories.contains(col.category);
            int w = collapsed ? COLLAPSED_COLUMN_WIDTH : expandedW;

            col.container.relative(this.scroll).x(x).y(0).w(w).h(1F);
            col.list.setVisible(!collapsed);

            x += w + COLUMN_GAP;
        }

        this.scroll.scroll.scrollSize = Math.max(0, x - COLUMN_GAP);
    }

    @Override
    public void resize()
    {
        super.resize();

        if (this.columns.isEmpty())
        {
            return;
        }

        this.applyColumnLayout();
        super.resize();
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        this.updateMiddleMouseDrag(context.mouseX);

        /* Vertical hair separators between horizontally-organized groups,
         * mirroring the keyframe dope-sheet thin lines (same colour, same
         * Timeline "thin lines" toggle), so the columns read as distinct
         * groups inside the rounded panel — like the HTML's green lines. */
        boolean linesOn = BBSSettings.keyframeThinLines == null || BBSSettings.keyframeThinLines.get();

        if (linesOn && !this.columns.isEmpty())
        {
            int hair = BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.06F));
            int top = this.area.y;
            int bottom = this.area.ey();
            int scrollOffset = (int) this.scroll.scroll.getScroll();

            /* Vertical separators between each group column. */
            for (int i = 0; i < this.columns.size() - 1; i++)
            {
                int lineX = this.scroll.area.x + this.columns.get(i).container.area.ex() + COLUMN_GAP / 2 - scrollOffset;

                /* Skip separators scrolled outside the visible grid bounds. */
                if (lineX >= this.area.x && lineX < this.area.ex())
                {
                    context.batcher.box(lineX, top, lineX + 1, bottom, hair);
                }
            }

            /* One horizontal divider running across all groups, just under
             * the group-name header strips — together with the verticals this
             * reads as a clean table grid. */
            int hy = this.area.y + HEADER_HEIGHT;
            int leftX = Math.max(this.area.x, this.scroll.area.x + this.columns.get(0).container.area.x - scrollOffset);
            int rightX = Math.min(this.area.ex(), this.scroll.area.x + this.columns.get(this.columns.size() - 1).container.area.ex() - scrollOffset);

            if (rightX > leftX && hy < this.area.ey())
            {
                context.batcher.box(leftX, hy, rightX, hy + 1, hair);
            }
        }
    }

    /** Flip the collapsed state for {@code category} and reflow columns. No-op
     *  for unknown categories so stale callers (e.g. menu actions outliving a
     *  refresh) silently do nothing. */
    void toggleCollapse(String category)
    {
        if (this.findColumn(category) == null)
        {
            return;
        }

        if (!this.collapsedCategories.add(category))
        {
            this.collapsedCategories.remove(category);
        }

        this.resize();
    }

    /* ------------------------------------------------------------------ *
     * Column drag-reorder
     * ------------------------------------------------------------------ */

    private void beginHeaderDrag(Column col, int mouseX)
    {
        this.draggingColumn = col;
        this.dragPressX = mouseX;
        this.dragActive = false;
    }

    private boolean maybeActivateDrag(int mouseX)
    {
        if (this.draggingColumn == null || this.dragActive)
        {
            return this.dragActive;
        }

        if (Math.abs(mouseX - this.dragPressX) >= DRAG_THRESHOLD_PX)
        {
            this.dragActive = true;
        }

        return this.dragActive;
    }

    /** Drop the dragged column over whichever column the cursor is currently
     *  over (in the header strip). Returns true if a swap happened. */
    private boolean finishHeaderDrag(int mouseX, int mouseY)
    {
        Column dragged = this.draggingColumn;
        this.draggingColumn = null;
        boolean wasActive = this.dragActive;
        this.dragActive = false;

        if (dragged == null || !wasActive)
        {
            return false;
        }

        Column target = this.columnUnderHeader(mouseX, mouseY);

        if (target == null || target == dragged || target.category.equals(dragged.category))
        {
            return false;
        }

        /* Root ("") is pinned at index 0 — neither moving it nor moving past
         * it is allowed. Silently no-op so the user doesn't lose their drag. */
        if (dragged.category.isEmpty() || target.category.isEmpty())
        {
            return false;
        }

        this.reorderColumn(dragged.category, target.category);
        return true;
    }

    private Column columnUnderHeader(int mouseX, int mouseY)
    {
        for (Column col : this.columns)
        {
            if (col.headerStrip.area.isInside(mouseX, mouseY))
            {
                return col;
            }
        }

        /* Fall back to whichever column the x-coordinate is over so a drop
         * onto the column body still reorders. */
        for (Column col : this.columns)
        {
            if (mouseX >= col.container.area.x && mouseX < col.container.area.ex())
            {
                return col;
            }
        }

        return null;
    }

    /** Move {@code source} so it lands at {@code target}'s position. The
     *  resulting order is the new authoritative {@link #userOrder}. */
    private void reorderColumn(String source, String target)
    {
        List<String> order = new ArrayList<>();

        for (Column col : this.columns)
        {
            order.add(col.category);
        }

        int srcIdx = order.indexOf(source);
        int dstIdx = order.indexOf(target);

        if (srcIdx < 0 || dstIdx < 0 || srcIdx == dstIdx)
        {
            return;
        }

        order.remove(srcIdx);
        /* Adjust for the removal when moving forward — keeps the dragged
         * column landing visually on top of the drop target. */
        if (srcIdx < dstIdx)
        {
            dstIdx -= 1;
        }
        order.add(dstIdx, source);

        /* userOrder excludes the implicit root because root is always at
         * position 0 and not reorderable. */
        List<String> newOrder = new ArrayList<>();
        for (String cat : order)
        {
            if (!cat.isEmpty())
            {
                newOrder.add(cat);
            }
        }

        this.userOrder = newOrder;

        /* Force a structural rebuild — sameStructure() will see a different
         * sequence and reflow the columns. */
        this.lastTopCategories = new ArrayList<>();
        this.refreshReplayList();
    }

    /** Resolve the current {@link UIReplayList} for a category — used by the
     *  header right-click menu so action callbacks fire on the column that
     *  exists at click time even after a structural rebuild. */
    private UIReplayList lookupListForCategory(String category)
    {
        Column col = this.findColumn(category);
        return col == null ? null : col.list;
    }

    /**
     * Category of whichever column's container contains the given screen
     * coordinates, or {@code null} when the point isn't over any column.
     *
     * <p>Used by {@link UIReplayList#subMouseReleased} to support cross-column
     * drag-drop in grid mode: a replay row dragged from column A and released
     * over column B reassigns its {@code Replay.category} to column B's
     * category instead of falling through to the existing "past the last row →
     * move to root" behaviour. The check is intentionally a {@code container}
     * hit-test (not just the header strip) so the user can drop anywhere in
     * the destination column's vertical extent.</p>
     */
    /**
     * Add every given replay to its hosting column's selection. Routes each
     * replay to the column whose category matches its top-segment so cross-
     * column multi-select (used by the lasso tool) lands the right rows in
     * the right columns without wiping the others.
     */
    public void selectReplays(java.util.List<Replay> replays)
    {
        if (replays == null || replays.isEmpty())
        {
            return;
        }

        /* Group replays by destination column so each list.selectReplays
         * call handles a homogeneous batch — cheaper than per-replay column
         * lookups for large lassos. */
        java.util.Map<String, java.util.List<Replay>> byColumn = new java.util.HashMap<>();

        for (Replay r : replays)
        {
            String cat = Replay.normalizeCategory(r.category.get());
            String top = topSegment(cat);

            byColumn.computeIfAbsent(top, k -> new java.util.ArrayList<>()).add(r);
        }

        for (java.util.Map.Entry<String, java.util.List<Replay>> e : byColumn.entrySet())
        {
            Column col = this.findColumn(e.getKey());

            if (col != null)
            {
                col.list.selectReplays(e.getValue());
            }
        }
    }

    public String categoryAt(int mouseX, int mouseY)
    {
        for (Column col : this.columns)
        {
            if (col.container.area.isInside(mouseX, mouseY))
            {
                return col.category;
            }
        }

        return null;
    }

    /* ------------------------------------------------------------------ *
     * Shim methods so {@link UIReplaysListPanel}'s bar buttons can route
     * to the grid in the same shape they use for {@link UIReplayList}.
     * ------------------------------------------------------------------ */

    /**
     * The "active" column's list: the one most recently clicked, falling back
     * to whichever column currently has a selection, then the first column.
     *
     * <p>Used by {@link UIReplaysListPanel} so callers that need the active
     * selection (property editing, the bar buttons) can resolve a single
     * source-of-truth list regardless of which view mode is showing.
     */
    public UIReplayList primaryList()
    {
        if (this.focusedColumn != null)
        {
            return this.focusedColumn.list;
        }

        for (Column col : this.columns)
        {
            if (col.list.hasReplaySelection())
            {
                return col.list;
            }
        }

        if (!this.columns.isEmpty())
        {
            return this.columns.get(0).list;
        }

        return null;
    }

    public void addReplay()
    {
        UIReplayList list = this.primaryList();
        if (list != null) list.addReplay();
    }

    public void dupeReplay()
    {
        UIReplayList list = this.primaryList();
        if (list != null) list.dupeReplay();
    }

    public void removeReplay()
    {
        UIReplayList list = this.primaryList();
        if (list != null) list.removeReplay();
    }

    public boolean hasReplaySelection()
    {
        for (Column col : this.columns)
        {
            if (col.list.hasReplaySelection())
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Union of every column's selection. In grid mode each column is its own
     * {@link UIReplayList} with independent selection state, so callers that
     * want "every selected replay across the visible view" (multi-replay
     * keyframe mirroring, multi-replay lock toggling) need this aggregate
     * instead of any single column's {@code getSelectedReplays()}.
     *
     * <p>Order: columns left-to-right, replays within a column in the
     * column's own selection order. Returns an empty list when nothing is
     * selected anywhere — safe to call unconditionally.
     */
    public List<Replay> getAllSelectedReplays()
    {
        List<Replay> out = new ArrayList<>();

        for (Column col : this.columns)
        {
            for (Replay r : col.list.getSelectedReplays())
            {
                if (!out.contains(r))
                {
                    out.add(r);
                }
            }
        }

        return out;
    }

    /* ------------------------------------------------------------------ *
     * HeaderStrip — clickable / draggable column header.
     * ------------------------------------------------------------------ */

    /* ------------------------------------------------------------------ *
     * Middle-mouse drag for horizontal scrolling.
     * ------------------------------------------------------------------ */

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 2 && this.area.isInside(context))
        {
            this.middleMouseDragging = false;
            this.middleMousePressX = context.mouseX;
            this.middleMouseScrollStart = this.scroll.scroll.getScroll();

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.middleMousePressX != Integer.MIN_VALUE)
        {
            this.middleMouseDragging = false;
            this.middleMousePressX = Integer.MIN_VALUE;

            return true;
        }

        return super.subMouseReleased(context);
    }

    /** Called every frame from {@link #render} to update the horizontal scroll
     *  position while the user holds middle mouse and drags. */
    private void updateMiddleMouseDrag(int mouseX)
    {
        if (this.middleMousePressX == Integer.MIN_VALUE)
        {
            return;
        }

        int dx = this.middleMousePressX - mouseX;

        if (!this.middleMouseDragging && Math.abs(dx) >= 3)
        {
            this.middleMouseDragging = true;
        }

        if (this.middleMouseDragging)
        {
            this.scroll.scroll.setScroll(this.middleMouseScrollStart + dx);
        }
    }

    /**
     * Header element for one column. Handles:
     * <ul>
     *   <li>Left-click → start a possible drag (resolved at release time).</li>
     *   <li>Drag past {@link #DRAG_THRESHOLD_PX} → reorder column on release.</li>
     *   <li>Right-click → open the group context menu (rename / edit / remove).</li>
     * </ul>
     *
     * <p>The label child still renders the text on top; this element just
     * intercepts the mouse events so the drag/menu can route through us
     * without forcing every caller to think about which child element is
     * actually under the cursor.
     */
    private final class HeaderStrip extends UIElement
    {
        private final String category;

        HeaderStrip(String category)
        {
            this.category = category;
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (!this.area.isInside(context))
            {
                return false;
            }

            /* Left-click → record the press so a subsequent drag can be
             * resolved at release time. Right-click → fall through to the
             * UIElement context-menu pipeline registered with .context(). */
            if (context.mouseButton == 0)
            {
                /* Chevron zone takes precedence over drag. By not calling
                 * beginHeaderDrag here we also avoid the release-time
                 * editCategoryGroup auto-open — clicking the chevron only
                 * collapses, nothing else. */
                if (context.mouseX - this.area.x < TOGGLE_HIT_AREA)
                {
                    UIReplayGrid.this.toggleCollapse(this.category);
                    return true;
                }

                Column col = UIReplayGrid.this.findColumn(this.category);

                if (col != null)
                {
                    UIReplayGrid.this.beginHeaderDrag(col, context.mouseX);
                }

                return true;
            }

            return false;
        }

        @Override
        protected boolean subMouseReleased(UIContext context)
        {
            if (UIReplayGrid.this.draggingColumn != null)
            {
                /* Mouse release events propagate to every HeaderStrip child
                 * (see UIElement.childrenMouseReleased iterating in reverse
                 * over all columns). Only the HeaderStrip that started the
                 * drag is responsible for resolving it — otherwise the first
                 * column visited (rightmost, due to reverse iteration) would
                 * call finishHeaderDrag and clear draggingColumn before the
                 * actually-clicked column's HeaderStrip gets a chance to
                 * fire editCategoryGroup. That was the "clicking a group
                 * header next to another group does nothing" bug. */
                if (!this.category.equals(UIReplayGrid.this.draggingColumn.category))
                {
                    return false;
                }

                UIReplayGrid.this.maybeActivateDrag(context.mouseX);

                /* Capture state BEFORE finishHeaderDrag clears it. If the
                 * press never crossed the drag threshold (i.e. it was a plain
                 * click on the header), treat it as "open this group's
                 * keyframes" — same effect as clicking the folder row in
                 * non-compact mode. */
                boolean wasDragActive = UIReplayGrid.this.dragActive;
                String releasedCategory = UIReplayGrid.this.draggingColumn.category;

                boolean reordered = UIReplayGrid.this.finishHeaderDrag(context.mouseX, context.mouseY);

                if (!wasDragActive && !releasedCategory.isEmpty() && this.category.equals(releasedCategory) && this.area.isInside(context))
                {
                    /* Root column ("") has no category group to edit — skip
                     * the auto-open for it. Otherwise we'd open a phantom
                     * group with no meaningful state. */
                    UIReplayList list = UIReplayGrid.this.lookupListForCategory(releasedCategory);

                    if (list != null)
                    {
                        list.editCategoryGroup(releasedCategory);
                    }
                }

                /* Always swallow the release while a drag was in flight so
                 * any chained release handlers don't reinterpret it. */
                return reordered || this.area.isInside(context);
            }

            return false;
        }

        @Override
        public void render(UIContext context)
        {
            /* Keep the drag-in-progress feedback subtle: tint the header of
             * the column being dragged, and outline the would-be drop target
             * so the user can tell where the column will land. */
            Column dragged = UIReplayGrid.this.draggingColumn;

            if (dragged != null && UIReplayGrid.this.dragActive)
            {
                if (dragged.category.equals(this.category))
                {
                    context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(),
                        Colors.A50 | BBSSettings.primaryColor.get());
                }
                else if (this.area.isInside(context) && !this.category.isEmpty() && !dragged.category.isEmpty())
                {
                    context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(),
                        Colors.A75 | BBSSettings.primaryColor.get());
                }
            }

            super.render(context);

            /* Collapse chevron. MINIMIZE while the body is showing, MAXIMIZE
             * once collapsed — same affordance as a window's titlebar control,
             * which is what users tend to expect from "minimize a group". */
            boolean collapsed = UIReplayGrid.this.collapsedCategories.contains(this.category);
            boolean toggleHover = this.area.isInside(context)
                && context.mouseX - this.area.x < TOGGLE_HIT_AREA;
            int toggleColor = toggleHover ? Colors.LIGHTEST_GRAY : Colors.WHITE;

            context.batcher.icon(
                collapsed ? Icons.MAXIMIZE : Icons.MINIMIZE,
                toggleColor,
                this.area.x + TOGGLE_HIT_AREA / 2,
                this.area.my(),
                0.5F, 0.5F);

            /* Track the drag threshold during render — UIElement doesn't fire
             * subMouseMoved, but we get a render tick every frame which is
             * the same cadence the rest of the editor uses. */
            if (UIReplayGrid.this.draggingColumn != null)
            {
                UIReplayGrid.this.maybeActivateDrag(context.mouseX);
            }
        }
    }
}
