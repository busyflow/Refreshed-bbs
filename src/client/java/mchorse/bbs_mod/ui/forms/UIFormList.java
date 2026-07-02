package mchorse.bbs_mod.ui.forms;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.categories.UIFormCategory;
import mchorse.bbs_mod.ui.forms.categories.UIRecentFormCategory;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.render.DiffuseLighting;

import java.util.ArrayList;
import java.util.List;

public class UIFormList extends UIElement
{
    private static final int DRAG_START_DISTANCE_SQ = 144;
    private static final int DRAG_PREVIEW_SIZE = 48;
    private static final int AUTO_SCROLL_EDGE = 42;
    private static final int AUTO_SCROLL_MAX_STEP = 18;
    private static final long COLLAPSED_HOVER_EXPAND_MS = 550L;

    public IUIFormList palette;

    public UIScrollView forms;

    public UIElement bar;
    public UITextbox search;
    public UIIcon edit;
    public UIIcon close;

    private UIFormCategory recent;
    private List<UIFormCategory> categories = new ArrayList<>();

    private long lastUpdate;
    private int lastScroll;

    /* === Drag-and-drop state ===
     * Forms can be dragged inside a category (reorder) or between user
     * categories (move/copy). State lives here on the list because the drop
     * target may live in a different category than the source. */
    private Form dragForm;
    private UIFormCategory dragSource;
    private int dragSourceIndex = -1;
    private int dragStartMouseX;
    private int dragStartMouseY;
    private long dragStartTime;
    private boolean dragActive;
    private float dragPreviewX;
    private float dragPreviewY;
    private UIFormCategory dragHoverTarget;
    private long dragHoverStarted;

    public UIFormList(IUIFormList palette)
    {
        this.palette = palette;

        this.forms = UI.scrollView(0, 0);
        this.forms.scroll.cancelScrolling();
        this.bar = new UIElement();
        this.search = new UITextbox(100, this::search).placeholder(UIKeys.FORMS_LIST_SEARCH);
        this.edit = new UIIcon(Icons.EDIT, this::edit);
        this.edit.tooltip(UIKeys.FORMS_LIST_EDIT, Direction.TOP);
        this.close = new UIIcon(Icons.CLOSE, this::close);

        this.forms.full(this);
        this.bar.relative(this).x(10).y(1F, -30).w(1F, -20).h(20).row().height(20);
        this.close.w(20);

        this.bar.add(this.search, this.edit, this.close);
        this.add(this.forms, this.bar);

        this.search.keys().register(Keys.FORMS_FOCUS, this::focusSearch);
        this.keys().register(Keys.COPY, this::copySelectedForm)
            .inside()
            .label(UIKeys.FORMS_CATEGORIES_CONTEXT_COPY_FORM)
            .active(() -> this.getSelected() != null);
        this.keys().register(Keys.PASTE, this::pasteClipboardForm)
            .inside()
            .label(UIKeys.FORMS_CATEGORIES_CONTEXT_PASTE_FORM)
            .active(this::canPasteClipboardForm);

        this.markContainer();
        this.setupForms(BBSModClient.getFormCategories());
    }

    private void focusSearch()
    {
        this.search.clickItself();
    }

    public void setupForms(FormCategories forms)
    {
        this.categories.clear();
        this.forms.removeAll();

        for (FormCategory category : forms.getAllCategories())
        {
            UIFormCategory uiCategory = category.createUI(this);

            this.forms.add(uiCategory);
            this.categories.add(uiCategory);

            if (uiCategory instanceof UIRecentFormCategory)
            {
                this.recent = uiCategory;
            }
        }

        this.categories.get(this.categories.size() - 1).marginBottom(40);
        this.resize();

        this.lastUpdate = forms.getLastUpdate();
    }

    private void search(String search)
    {
        search = search.trim();

        for (UIFormCategory category : this.categories)
        {
            category.search(search);
        }
    }

    private void edit(UIIcon b)
    {
        this.palette.toggleEditor();
    }

    private void close(UIIcon b)
    {
        this.palette.exit();
    }

    public void selectCategory(UIFormCategory category, Form form, boolean notify)
    {
        this.deselect();

        category.selected = form;

        if (notify)
        {
            this.palette.accept(form);
        }
    }

    public void deselect()
    {
        for (UIFormCategory category : this.categories)
        {
            category.selected = null;
        }
    }

    public UIFormCategory getSelectedCategory()
    {
        for (UIFormCategory category : this.categories)
        {
            if (category.selected != null)
            {
                return category;
            }
        }

        return null;
    }

    public Form getSelected()
    {
        UIFormCategory category = this.getSelectedCategory();

        return category == null ? null : category.selected;
    }

    public void setSelected(Form form)
    {
        boolean found = false;

        this.deselect();

        for (UIFormCategory category : this.categories)
        {
            int index = category.category.getForms().indexOf(form);

            if (index == -1)
            {
                category.selected = null;
            }
            else
            {
                found = true;

                category.select(category.category.getForms().get(index), false);
            }
        }

        if (!found && form != null)
        {
            Form copy = FormUtils.copy(form);

            this.recent.category.addForm(copy);
            this.recent.select(copy, false);
        }
    }

    private void copySelectedForm()
    {
        Form selected = this.getSelected();

        if (selected != null)
        {
            Window.setClipboard(FormUtils.toData(selected));
        }
    }

    private Form readClipboardForm()
    {
        try
        {
            Form form = FormUtils.fromData(Window.getClipboardMap());

            return form == null ? null : FormUtils.copy(form);
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private boolean canPasteClipboardForm()
    {
        Form form = this.readClipboardForm();

        return form != null && this.getPasteTarget(form) != null;
    }

    private void pasteClipboardForm()
    {
        Form form = this.readClipboardForm();
        UIFormCategory target = this.getPasteTarget(form);

        if (form != null && target != null)
        {
            target.category.addForm(form);
            target.select(form, false);
        }
    }

    private UIFormCategory getPasteTarget(Form form)
    {
        if (form == null)
        {
            return null;
        }

        UIFormCategory selected = this.getSelectedCategory();

        if (selected != null && selected.category.canModify(form))
        {
            return selected;
        }

        return this.recent != null && this.recent.category.canModify(form) ? this.recent : null;
    }

    /* ============= Drag-and-drop ============= */

    /**
     * Called by {@link UIFormCategory#subMouseClicked} when the user mouses
     * down on a form cell. We don't yet know whether this is a click or a
     * drag — we wait for movement / time before activating drag mode.
     */
    public boolean startFormDrag(UIFormCategory source, Form form, int sourceIndex, int mouseX, int mouseY)
    {
        if (source == null || form == null)
        {
            this.cancelFormDrag();

            return false;
        }

        this.dragForm = form;
        this.dragSource = source;
        this.dragSourceIndex = sourceIndex;
        this.dragStartMouseX = mouseX;
        this.dragStartMouseY = mouseY;
        this.dragStartTime = System.currentTimeMillis();
        this.dragActive = false;
        this.dragPreviewX = mouseX;
        this.dragPreviewY = mouseY;
        this.dragHoverTarget = null;
        this.dragHoverStarted = 0L;

        return true;
    }

    /** Whether a drag has progressed past the click-vs-drag threshold. */
    public boolean isDraggingForm()
    {
        return this.dragForm != null && this.dragActive;
    }

    private void updateDragActivity(int mouseX, int mouseY)
    {
        if (this.dragForm == null || this.dragActive)
        {
            return;
        }

        int dx = mouseX - this.dragStartMouseX;
        int dy = mouseY - this.dragStartMouseY;

        /* Treat only real movement as dragging. Holding on a form is still a
         * click, which keeps entity-form selection from turning into a drop. */
        if (dx * dx + dy * dy > DRAG_START_DISTANCE_SQ)
        {
            this.dragActive = true;
            this.dragPreviewX = mouseX;
            this.dragPreviewY = mouseY;
        }
    }

    private void cancelFormDrag()
    {
        this.dragForm = null;
        this.dragSource = null;
        this.dragSourceIndex = -1;
        this.dragActive = false;
        this.dragHoverTarget = null;
        this.dragHoverStarted = 0L;
    }

    /**
     * Hit-test every visible category at (mouseX, mouseY) and return the one
     * the cursor is directly inside, OR the closest category by vertical
     * distance if the cursor is in a gap between categories. Only returns
     * {@code null} if there are no categories at all or the cursor is
     * outside the scroll viewport.
     *
     * This forgiving behaviour is what fixes the "dropping struggles" UX —
     * the user only needs the cursor to be roughly in the form list, not
     * precisely on a category's body.
     */
    private UIFormCategory categoryAt(int mouseX, int mouseY)
    {
        if (this.categories.isEmpty())
        {
            return null;
        }

        /* Don't snap when cursor is outside the entire form list area. The
         * scroll viewport (forms.area) is in screen space, so this gate uses
         * the raw screen mouse. */
        if (!this.forms.area.isInside(mouseX, mouseY))
        {
            return null;
        }

        /* Category areas live in the scroll content's coordinate space, so the
         * screen mouse has to be pushed into that space (screen + scroll) before
         * comparing — otherwise hit-testing drifts by the scroll amount once the
         * list is scrolled down. */
        int contentY = mouseY + this.formsScrollY();

        UIFormCategory directHit = null;
        UIFormCategory closest = null;
        int closestDist = Integer.MAX_VALUE;

        for (UIFormCategory cat : this.categories)
        {
            if (cat.area.isInside(mouseX, contentY))
            {
                directHit = cat;
                break;
            }

            /* Vertical distance to the category's center line — used to pick
             * the closest match when the cursor is in a gap. */
            int catCenterY = cat.area.y + cat.area.h / 2;
            int dist = Math.abs(contentY - catCenterY);

            if (dist < closestDist)
            {
                closestDist = dist;
                closest = cat;
            }
        }

        return directHit != null ? directHit : closest;
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.dragForm != null)
        {
            try
            {
                if (this.dragActive)
                {
                    if (!this.applyFormDrop(context.mouseX, context.mouseY) && this.dragSource != null)
                    {
                        this.dragSource.select(this.dragForm, true);
                    }
                }
                else if (this.dragSource != null)
                {
                    this.dragSource.select(this.dragForm, true);

                    return true;
                }
            }
            finally
            {
                this.cancelFormDrag();
            }
        }

        return super.subMouseReleased(context);
    }

    /**
     * Resolve the drop position and either reorder, move, or copy the dragged
     * form depending on source/target capabilities.
     *
     * <ul>
     *   <li>Source &amp; target both {@link FormCategory#canModify} → MOVE.
     *   <li>Source not modifiable (e.g. Recent), target modifiable → COPY.
     *   <li>Target not modifiable → no-op.
     *   <li>Same category drop → REORDER in place.
     * </ul>
     */
    /** Vertical scroll offset of the form grid. Screen Y + this == content Y
     *  (the coordinate space the category areas / cells are laid out in). */
    private int formsScrollY()
    {
        return (int) this.forms.scroll.getScroll();
    }

    private boolean applyFormDrop(int mouseX, int mouseY)
    {
        UIFormCategory target = this.categoryAt(mouseX, mouseY);

        if (target == null || this.dragForm == null || this.dragSource == null)
        {
            return false;
        }

        /* dropIndexAt works in the category's content space, so convert the
         * screen mouse before asking where the form lands. */
        int dropIndex = target.dropIndexAt(mouseX, mouseY + this.formsScrollY());

        if (dropIndex < 0)
        {
            return false;
        }

        FormCategory sourceCat = this.dragSource.category;
        FormCategory targetCat = target.category;

        if (!targetCat.canModify(this.dragForm))
        {
            return false;
        }

        if (sourceCat == targetCat)
        {
            /* Same-category reorder. No-op if the drop lands on the same
             * cell or the one immediately after it. */
            if (dropIndex == this.dragSourceIndex || dropIndex == this.dragSourceIndex + 1)
            {
                return false;
            }

            if (targetCat.canModify(this.dragForm))
            {
                targetCat.insertForm(dropIndex, this.dragForm);
                target.select(this.dragForm, false);
            }

            return true;
        }

        if (this.shouldMoveDrop(sourceCat, targetCat))
        {
            /* MOVE: remove from source, insert at target. */
            sourceCat.removeForm(this.dragForm);
            targetCat.insertForm(dropIndex, this.dragForm);
        }
        else
        {
            /* COPY: source is read-only (e.g. Recent), drop a fresh copy
             * into the target. */
            Form copy = FormUtils.copy(this.dragForm);

            targetCat.insertForm(dropIndex, copy);
            target.select(copy, false);

            return true;
        }

        target.select(this.dragForm, false);

        return true;
    }

    private boolean isValidDropTarget(UIFormCategory target)
    {
        return target != null
            && this.dragForm != null
            && target.category.canModify(this.dragForm);
    }

    private boolean shouldMoveDrop(FormCategory sourceCat, FormCategory targetCat)
    {
        if (sourceCat == targetCat)
        {
            return true;
        }

        return sourceCat instanceof UserFormCategory && targetCat instanceof UserFormCategory;
    }

    private boolean isCopyDrop(UIFormCategory target)
    {
        return this.isValidDropTarget(target)
            && this.dragSource != null
            && !this.shouldMoveDrop(this.dragSource.category, target.category);
    }

    private void updateDragDynamics(UIContext context)
    {
        if (!this.isDraggingForm())
        {
            return;
        }

        this.autoScroll(context.mouseY);
        this.updateCollapsedHover(context.mouseX, context.mouseY);

        this.dragPreviewX += (context.mouseX - this.dragPreviewX) * 0.35F;
        this.dragPreviewY += (context.mouseY - this.dragPreviewY) * 0.35F;
    }

    private void autoScroll(int mouseY)
    {
        if (!this.forms.area.isInside(this.forms.area.x + 1, mouseY))
        {
            return;
        }

        int top = this.forms.area.y + AUTO_SCROLL_EDGE;
        int bottom = this.forms.area.y + this.forms.area.h - AUTO_SCROLL_EDGE;
        double step = 0D;

        if (mouseY < top)
        {
            double factor = (top - mouseY) / (double) AUTO_SCROLL_EDGE;

            step = -AUTO_SCROLL_MAX_STEP * factor * factor;
        }
        else if (mouseY > bottom)
        {
            double factor = (mouseY - bottom) / (double) AUTO_SCROLL_EDGE;

            step = AUTO_SCROLL_MAX_STEP * factor * factor;
        }

        if (step != 0D)
        {
            this.forms.scroll.scrollBy(step);
        }
    }

    private void updateCollapsedHover(int mouseX, int mouseY)
    {
        UIFormCategory target = this.categoryAt(mouseX, mouseY);

        if (!this.isValidDropTarget(target) || target.category.visible.get())
        {
            this.dragHoverTarget = target;
            this.dragHoverStarted = System.currentTimeMillis();

            return;
        }

        if (target != this.dragHoverTarget)
        {
            this.dragHoverTarget = target;
            this.dragHoverStarted = System.currentTimeMillis();

            return;
        }

        if (System.currentTimeMillis() - this.dragHoverStarted > COLLAPSED_HOVER_EXPAND_MS)
        {
            target.category.visible.set(true);
            this.dragHoverStarted = Long.MAX_VALUE;
        }
    }

    @Override
    public void render(UIContext context)
    {
        FormCategories categories = BBSModClient.getFormCategories();

        if (this.lastScroll >= 0)
        {
            this.forms.scroll.scrollTo(this.lastScroll);

            this.lastScroll = -1;
        }

        if (this.lastUpdate != categories.getLastUpdate())
        {
            this.lastScroll = (int) this.forms.scroll.getScroll();

            Form selected = this.getSelected();

            this.setupForms(categories);
            this.setSelected(selected);
        }

        /* Promote the drag from "candidate" to "active" once threshold elapsed. */
        this.updateDragActivity(context.mouseX, context.mouseY);
        this.updateDragDynamics(context);

        DiffuseLighting.enableGuiDepthLighting();

        super.render(context);

        DiffuseLighting.disableGuiDepthLighting();

        /* Render form's display name and ID */
        Form selected = this.getSelected();

        if (selected != null)
        {
            String displayName = selected.getDisplayName();
            String id = selected.getFormId();
            FontRenderer font = context.batcher.getFont();

            int w = Math.max(font.getWidth(displayName), font.getWidth(id));
            int x = this.search.area.x;
            int y = this.search.area.y - 24;

            context.batcher.box(x, y, x + w + 8, this.search.area.y, Colors.A50);
            context.batcher.textShadow(displayName, x + 4, y + 4);
            context.batcher.textShadow(id, x + 4, y + 14, Colors.LIGHTEST_GRAY);
        }

        /* Drag preview on top of everything. */
        if (this.isDraggingForm())
        {
            this.renderDragOverlay(context);
        }
    }

    /**
     * Render the dragged-form preview at the cursor, plus a highlight on the
     * target category and a drop-indicator line between cells showing
     * exactly where the form will land.
     */
    private void renderDragOverlay(UIContext context)
    {
        UIFormCategory target = this.categoryAt(context.mouseX, context.mouseY);
        int accent = BBSSettings.primaryColor == null ? Colors.WHITE : BBSSettings.primaryColor.get();

        /* This overlay renders after the scroll view already unapplied its
         * shift, so category coordinates (content space) must be pulled back to
         * screen space (content Y - scroll) and the mouse pushed into content
         * space (screen Y + scroll) — otherwise the highlight / drop indicator
         * drift away from the cells once the list is scrolled. */
        int scrollY = this.formsScrollY();

        /* Highlight the target category's body so the user knows where the
         * drop will land. Skip when target is read-only (no-op drop). */
        boolean valid = this.isValidDropTarget(target);

        if (target != null)
        {
            int hy = target.area.y + UIFormCategory.HEADER_HEIGHT - scrollY;
            int color = Colors.A50 | (valid ? accent : Colors.RED);

            context.batcher.outline(
                target.area.x,
                hy,
                target.area.x + target.area.w,
                target.area.y + target.area.h - scrollY,
                color,
                2
            );

            /* Drop indicator: a bright vertical line at the exact insertion
             * gap. Makes precise positioning much easier than just "where
             * the cursor is". */
            int dropIndex = target.dropIndexAt(context.mouseX, context.mouseY + scrollY);

            /* Suppress indicator for same-cell drops (no-op reorder). */
            boolean isSameCellNoOp = target.category == this.dragSource.category
                && (dropIndex == this.dragSourceIndex || dropIndex == this.dragSourceIndex + 1);

            if (valid && !isSameCellNoOp)
            {
                int[] bounds = target.dropIndicatorBounds(dropIndex);

                if (bounds != null)
                {
                    int x1 = bounds[0] - 2;
                    int y1 = bounds[1] - scrollY;
                    int x2 = bounds[2] + 2;
                    int y2 = bounds[3] - scrollY;

                    context.batcher.box(x1, y1, x2, y2, Colors.A100 | accent);
                    context.batcher.box(x1 - 4, y1, x2 + 4, y1 + 2, Colors.A100 | accent);
                    context.batcher.box(x1 - 4, y2 - 2, x2 + 4, y2, Colors.A100 | accent);
                }
            }
        }

        /* The dragged form preview, drawn small and centred on the cursor. */
        int previewSize = DRAG_PREVIEW_SIZE;
        int px = (int) this.dragPreviewX - previewSize / 2;
        int py = (int) this.dragPreviewY - previewSize / 2;
        int frame = valid ? (Colors.A75 | accent) : (Colors.A75 | Colors.RED);

        context.batcher.box(px - 3, py - 3, px + previewSize + 3, py + previewSize + 3, Colors.A50);
        context.batcher.outline(px - 3, py - 3, px + previewSize + 3, py + previewSize + 3, frame, 2);

        try
        {
            FormUtilsClient.renderUI(this.dragForm, context, px, py, px + previewSize, py + previewSize);
        }
        catch (Exception ignored)
        {
            /* Form preview rendering can throw if a model fails to bind —
             * never let that break the drag itself. */
        }

        FontRenderer font = context.batcher.getFont();
        String label = valid ? (this.isCopyDrop(target) ? "Copy" : "Move") : "Can't drop here";
        int labelW = font.getWidth(label);

        context.batcher.box(px + previewSize + 6, py + 4, px + previewSize + labelW + 14, py + 18, Colors.A75);
        context.batcher.textShadow(label, px + previewSize + 10, py + 7, valid ? Colors.WHITE : Colors.RED);
    }
}
