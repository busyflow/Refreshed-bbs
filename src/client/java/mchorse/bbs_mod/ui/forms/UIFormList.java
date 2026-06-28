package mchorse.bbs_mod.ui.forms;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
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

    /* ============= Drag-and-drop ============= */

    /**
     * Called by {@link UIFormCategory#subMouseClicked} when the user mouses
     * down on a form cell. We don't yet know whether this is a click or a
     * drag — we wait for movement / time before activating drag mode.
     */
    public void startFormDrag(UIFormCategory source, Form form, int sourceIndex, int mouseX, int mouseY)
    {
        if (source == null || !(source.category instanceof UserFormCategory))
        {
            this.cancelFormDrag();

            return;
        }

        this.dragForm = form;
        this.dragSource = source;
        this.dragSourceIndex = sourceIndex;
        this.dragStartMouseX = mouseX;
        this.dragStartMouseY = mouseY;
        this.dragStartTime = System.currentTimeMillis();
        this.dragActive = false;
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
        if (dx * dx + dy * dy > 16)
        {
            this.dragActive = true;
        }
    }

    private void cancelFormDrag()
    {
        this.dragForm = null;
        this.dragSource = null;
        this.dragSourceIndex = -1;
        this.dragActive = false;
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
                    this.applyFormDrop(context.mouseX, context.mouseY);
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

    private void applyFormDrop(int mouseX, int mouseY)
    {
        UIFormCategory target = this.categoryAt(mouseX, mouseY);

        if (target == null || this.dragForm == null || this.dragSource == null)
        {
            return;
        }

        /* dropIndexAt works in the category's content space, so convert the
         * screen mouse before asking where the form lands. */
        int dropIndex = target.dropIndexAt(mouseX, mouseY + this.formsScrollY());

        if (dropIndex < 0)
        {
            return;
        }

        FormCategory sourceCat = this.dragSource.category;
        FormCategory targetCat = target.category;

        if (!(sourceCat instanceof UserFormCategory))
        {
            return;
        }

        if (sourceCat == targetCat)
        {
            /* Same-category reorder. No-op if the drop lands on the same
             * cell or the one immediately after it. */
            if (dropIndex == this.dragSourceIndex || dropIndex == this.dragSourceIndex + 1)
            {
                return;
            }

            if (targetCat.canModify(this.dragForm))
            {
                targetCat.insertForm(dropIndex, this.dragForm);
                target.select(this.dragForm, false);
            }

            return;
        }

        /* Cross-category drop. */
        if (!targetCat.canModify(this.dragForm))
        {
            return;
        }

        if (sourceCat.canModify(this.dragForm))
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
            return;
        }

        target.select(this.dragForm, false);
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
        if (target != null && target.category.canModify(this.dragForm))
        {
            int hy = target.area.y + UIFormCategory.HEADER_HEIGHT - scrollY;

            context.batcher.outline(
                target.area.x,
                hy,
                target.area.x + target.area.w,
                target.area.y + target.area.h - scrollY,
                Colors.A50 | accent,
                2
            );

            /* Drop indicator: a bright vertical line at the exact insertion
             * gap. Makes precise positioning much easier than just "where
             * the cursor is". */
            int dropIndex = target.dropIndexAt(context.mouseX, context.mouseY + scrollY);

            /* Suppress indicator for same-cell drops (no-op reorder). */
            boolean isSameCellNoOp = target.category == this.dragSource.category
                && (dropIndex == this.dragSourceIndex || dropIndex == this.dragSourceIndex + 1);

            if (!isSameCellNoOp)
            {
                int[] bounds = target.dropIndicatorBounds(dropIndex);

                if (bounds != null)
                {
                    context.batcher.box(bounds[0], bounds[1] - scrollY, bounds[2], bounds[3] - scrollY, Colors.A100 | accent);
                }
            }
        }

        /* The dragged form preview, drawn small and centred on the cursor. */
        int previewSize = 40;
        int px = context.mouseX - previewSize / 2;
        int py = context.mouseY - previewSize / 2;

        context.batcher.box(px - 1, py - 1, px + previewSize + 1, py + previewSize + 1, Colors.A50);

        try
        {
            FormUtilsClient.renderUI(this.dragForm, context, px, py, px + previewSize, py + previewSize);
        }
        catch (Exception ignored)
        {
            /* Form preview rendering can throw if a model fails to bind —
             * never let that break the drag itself. */
        }
    }
}
