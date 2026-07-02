package mchorse.bbs_mod.ui.forms.categories;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.data.DataStringifier;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.sections.UserFormSection;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.UIFormList;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public class UIFormCategory extends UIElement
{
    public static final int HEADER_HEIGHT = 20;
    public static final int CELL_WIDTH = 60;
    public static final int CELL_HEIGHT = 80;

    public UIFormList list;
    public FormCategory category;
    public Form selected;

    private int last;
    private String search = "";
    private List<Form> searched = new ArrayList<>();

    public UIFormCategory(FormCategory category, UIFormList list)
    {
        this.category = category;
        this.list = list;

        this.context((menu) ->
        {
            FormCategories formCategories = BBSModClient.getFormCategories();
            UserFormSection userForms = formCategories.getUserForms();

            menu.action(Icons.EDIT, UIKeys.GENERAL_EDIT, () ->
            {
                this.list.palette.toggleEditor();
            });

            if (this.selected instanceof ModelForm)
            {
                menu.action(Icons.FOLDER, UIKeys.FORMS_CATEGORIES_CONTEXT_OPEN_MODEL_FOLDER, () ->
                {
                    ModelForm form = (ModelForm) this.selected;

                    UIUtils.openFolder(BBSMod.getAssetsPath(ModelManager.MODELS_PREFIX + form.model.get() + "/"));
                });
            }

            menu.action(Icons.ADD, UIKeys.FORMS_CATEGORIES_CONTEXT_ADD_CATEGORY, () ->
            {
                UIOverlay.addOverlay(this.getContext(), new UIPromptOverlayPanel(
                    UIKeys.FORMS_CATEGORIES_ADD_CATEGORY_TITLE,
                    UIKeys.FORMS_CATEGORIES_ADD_CATEGORY_DESCRIPTION,
                    (str) ->
                    {
                        userForms.addUserCategory(new UserFormCategory(IKey.constant(str), formCategories.visibility.get(UUID.randomUUID().toString()), userForms));
                        list.setupForms(formCategories);
                    }
                ));
            });

            if (this.selected != null)
            {
                menu.action(Icons.COPY, UIKeys.FORMS_CATEGORIES_CONTEXT_COPY_FORM, this::copySelectedForm);
                menu.action(Icons.COPY, UIKeys.FORMS_CATEGORIES_CONTEXT_COPY_TO_CATEGORY, () ->
                {
                    this.getContext().replaceContextMenu((m) ->
                    {
                        for (UserFormCategory formCategory : userForms.categories)
                        {
                            if (formCategory == this.category)
                            {
                                continue;
                            }

                            m.action(Icons.ADD, UIKeys.FORMS_CATEGORIES_CONTEXT_COPY_TO.format(formCategory.getProcessedTitle()), () ->
                            {
                                formCategory.addForm(FormUtils.copy(this.selected));
                            });
                        }
                    });
                });
                menu.action(Icons.COPY, UIKeys.FORMS_CATEGORIES_CONTEXT_COPY_COMMAND, () ->
                {
                    MapType data = FormUtils.toData(this.selected);
                    DataStringifier stringifier = new DataStringifier();
                    String name = MinecraftClient.getInstance().player.getGameProfile().getName();

                    stringifier.jsonLike();
                    stringifier.indent = "";

                    Window.setClipboard("/bbs morph " + name + " " + stringifier.toString(data));
                });

                Collection<PlayerListEntry> playerList = MinecraftClient.getInstance().getNetworkHandler().getPlayerList();

                if (playerList.size() > 1)
                {
                    menu.action(Icons.ARROW_RIGHT, UIKeys.FORMS_CATEGORIES_CONTEXT_SHARE_FORM, () ->
                    {
                        this.getContext().replaceContextMenu((newMenu) ->
                        {
                            for (PlayerListEntry entry : playerList)
                            {
                                if (entry.getProfile().getId().equals(MinecraftClient.getInstance().player.getGameProfile().getId()))
                                {
                                    continue;
                                }

                                newMenu.action(Icons.ARROW_RIGHT, IKey.constant(entry.getProfile().getName()), () ->
                                {
                                    ClientNetwork.sendSharedForm(this.selected, entry.getProfile().getId());
                                });
                            }
                        });
                    });
                }
            }
        });

        this.h(UIConstants.CONTROL_HEIGHT);
    }

    protected void addPasteAction(ContextMenuManager menu)
    {
        if (this.readClipboardForm() != null)
        {
            menu.action(Icons.PASTE, UIKeys.FORMS_CATEGORIES_CONTEXT_PASTE_FORM, () ->
            {
                Form form = this.readClipboardForm();

                if (form != null && this.category.canModify(form))
                {
                    this.category.addForm(form);
                    this.select(form, false);
                }
            });
        }
    }

    protected Form readClipboardForm()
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

    protected void copySelectedForm()
    {
        if (this.selected != null)
        {
            Window.setClipboard(FormUtils.toData(this.selected));
        }
    }

    public void search(String search)
    {
        this.search = search.toLowerCase();

        this.searched.clear();

        if (search.isEmpty())
        {
            return;
        }

        for (Form form : this.category.getForms())
        {
            if (form.getFormId().toLowerCase().contains(search) || form.getDisplayName().toLowerCase().contains(search))
            {
                this.searched.add(form);
            }
        }
    }

    public List<Form> getForms()
    {
        if (this.search.isEmpty())
        {
            return this.category.getForms();
        }

        return this.searched;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context))
        {
            int x = context.mouseX - this.area.x;
            int y = context.mouseY - this.area.y - HEADER_HEIGHT;
            int perRow = Math.max(1, this.area.w / CELL_WIDTH);

            if (y < 0)
            {
                if (x < 30 + context.batcher.getFont().getWidth(this.category.title.get()))
                {
                    this.category.visible.set(!this.category.visible.get());

                    return true;
                }
                else
                {
                    return super.subMouseClicked(context);
                }
            }

            x /= CELL_WIDTH;
            y /= CELL_HEIGHT;

            List<Form> forms = this.getForms();
            int i = x + y * perRow;

            if (i >= 0 && i < forms.size())
            {
                Form form = forms.get(i);
                int sourceIndex = this.category.getForms().indexOf(form);

                /* Left click may become either a click-select or a drag-drop.
                 * The list decides on release after the cursor movement is known. */
                if (this.list != null && context.mouseButton == 0 && sourceIndex >= 0 && this.list.startFormDrag(this, form, sourceIndex, context.mouseX, context.mouseY))
                {
                    return true;
                }

                this.select(form, true);
            }
            else
            {
                this.select(null, true);
            }
        }

        return super.subMouseClicked(context);
    }

    /**
     * Resolve a mouse position to a cell insertion index inside this category.
     *
     * Forgiving on purpose: the user only needs the cursor to be roughly
     * over the category. Off-screen horizontally clamps to the nearest
     * column. Above the header starts at the beginning.
     *
     * @return Index in {@code [0, forms.size()]} where a dropped form should
     *         be inserted, or {@code -1} if the category is collapsed (can't
     *         drop into a hidden body).
     */
    public int dropIndexAt(int mouseX, int mouseY)
    {
        if (!this.category.visible.get())
        {
            /* Collapsed category: dropping on the header still works.
             * Just append to the end of the real list. */
            return this.category.getForms().size();
        }

        /* Clamp horizontally so the user doesn't have to thread the needle. */
        int rx = mouseX - this.area.x;
        int ry = mouseY - this.area.y - HEADER_HEIGHT;

        if (rx < 0) rx = 0;
        if (rx >= this.area.w) rx = this.area.w - 1;

        /* Dropping on the header starts at the beginning. */
        if (ry < 0)
        {
            return 0;
        }

        int perRow = Math.max(1, this.area.w / CELL_WIDTH);
        int col = Math.min(rx / CELL_WIDTH, perRow - 1);
        int row = ry / CELL_HEIGHT;
        int withinCellX = rx - col * CELL_WIDTH;

        List<Form> visibleForms = this.getForms();
        int forms = visibleForms.size();
        int idx = col + row * perRow;

        /* Snap to "insert before" or "insert after" based on which half of
         * the cell the cursor is in. This makes precise positioning much
         * easier because you can clearly aim at the gap between two cells. */
        if (withinCellX > CELL_WIDTH / 2)
        {
            idx += 1;
        }

        int displayIndex = Math.max(0, Math.min(idx, forms));

        if (this.search.isEmpty())
        {
            return displayIndex;
        }

        if (displayIndex >= visibleForms.size())
        {
            return this.category.getForms().size();
        }

        int realIndex = this.category.getForms().indexOf(visibleForms.get(displayIndex));

        return realIndex < 0 ? this.category.getForms().size() : realIndex;
    }

    /**
     * Compute the on-screen rectangle (drop indicator) for the insertion
     * gap at {@code dropIndex}. Returns a 4-int array {@code [x1, y1, x2, y2]}:
     * a thin vertical line between cells where the dropped form will
     * land. {@code null} if the category is collapsed or {@code dropIndex} is
     * out of range.
     */
    public int[] dropIndicatorBounds(int dropIndex)
    {
        if (!this.category.visible.get() || dropIndex < 0)
        {
            return null;
        }

        int perRow = Math.max(1, this.area.w / CELL_WIDTH);
        int forms = this.getForms().size();
        int displayIndex = this.toDisplayDropIndex(dropIndex);
        int clamped = Math.max(0, Math.min(displayIndex, forms));

        /* For an empty drop slot (clamped == size), put the indicator after
         * the last cell, wrapping to the next row if needed. */
        int row = clamped / perRow;
        int col = clamped % perRow;

        int x = this.area.x + col * CELL_WIDTH;
        int y = this.area.y + HEADER_HEIGHT + row * CELL_HEIGHT;

        return new int[]{x - 1, y, x + 1, y + CELL_HEIGHT};
    }

    private int toDisplayDropIndex(int realDropIndex)
    {
        if (this.search.isEmpty())
        {
            return realDropIndex;
        }

        List<Form> allForms = this.category.getForms();
        List<Form> visibleForms = this.getForms();

        if (realDropIndex >= allForms.size())
        {
            return visibleForms.size();
        }

        for (int i = 0; i < visibleForms.size(); i++)
        {
            int realIndex = allForms.indexOf(visibleForms.get(i));

            if (realIndex >= realDropIndex)
            {
                return i;
            }
        }

        return visibleForms.size();
    }

    public void select(Form form, boolean notify)
    {
        if (this.list != null)
        {
            this.list.selectCategory(this, form, notify);
        }

        this.selected = form;
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        context.batcher.textCard(this.category.getProcessedTitle(), this.area.x + 26, this.area.y + 6);

        if (this.category.visible.get())
        {
            context.batcher.icon(Icons.MOVE_DOWN, this.area.x + 16, this.area.y + 5, 0.5F, 0F);
        }
        else
        {
            context.batcher.icon(Icons.MOVE_UP, this.area.x + 16, this.area.y + 4, 0.5F, 0F);
        }

        List<Form> forms = this.getForms();
        int h = HEADER_HEIGHT;
        int x = 0;
        int i = 0;
        int perRow = Math.max(1, this.area.w / CELL_WIDTH);

        if (!forms.isEmpty() && this.category.visible.get())
        {
            for (Form form : forms)
            {
                if (i == perRow)
                {
                    h += CELL_HEIGHT;
                    x = 0;
                    i = 0;
                }

                int cx = this.area.x + x;
                int cy = this.area.y + h;
                boolean isSelected = this.selected == form;

                context.batcher.clip(cx, cy, CELL_WIDTH, CELL_HEIGHT, context);

                if (isSelected)
                {
                    context.batcher.box(cx, cy, cx + CELL_WIDTH, cy + CELL_HEIGHT, Colors.A50 | BBSSettings.primaryColor.get());
                    context.batcher.outline(cx, cy, cx + CELL_WIDTH, cy + CELL_HEIGHT, Colors.A50 | BBSSettings.primaryColor.get(), 2);
                }

                FormUtilsClient.renderUI(form, context, cx, cy, cx + CELL_WIDTH, cy + CELL_HEIGHT);

                context.batcher.unclip(context);

                x += CELL_WIDTH;
                i += 1;
            }

            h += CELL_HEIGHT;
        }

        if (this.last != h)
        {
            this.last = h;

            UIElement container = this.getParentContainer();

            if (container != null)
            {
                this.h(h);
                container.resize();
            }
        }
    }
}
