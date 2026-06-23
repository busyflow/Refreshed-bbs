package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;
import java.util.function.Consumer;

/**
 * Blender / Roblox scene-collection style outliner for replays.
 *
 * <p>Compact (14px) rows in a collapsible folder tree with per-replay eye
 * icons. Renders <b>only text</b> — no live model preview thumbnails — so the
 * per-frame cost is negligible compared to the regular list. The eye icon
 * toggles replay visibility (enabled flag), not just the thumbnail.
 *
 * <p>Reuses {@link UIReplayList} for all selection, drag-drop, context-menu
 * and category-management plumbing — only the rendering and row height differ.
 */
public class UIReplaySceneCollection extends UIReplayList
{
    private static final int SCENE_ROW_HEIGHT = 14;
    private static final int INDENT_PER_LEVEL = 12;
    private static final int FOLDER_ICON_X = 2;
    private static final int EYE_ICON_X_OFFSET = -10;
    private static final int ICON_SIZE = 8;
    private static final int DRAG_ACTIVATE_DISTANCE = 3;

    /** Deferred drag state — row only lifts when the mouse actually moves after a click. */
    private int pendingDragIndex = -1;
    private int pendingDragMouseX;
    private int pendingDragMouseY;

    public UIReplaySceneCollection(Consumer<List<Replay>> callback, Consumer<Form> formConsumer, UIFilmPanel panel)
    {
        super(callback, formConsumer, panel);

        this.scroll.scrollItemSize = SCENE_ROW_HEIGHT;
    }

    @Override
    protected void renderElementPart(UIContext context, ReplayListEntry element, int i, int x, int y, boolean hover, boolean selected)
    {
        int rowH = this.scroll.scrollItemSize;
        int textY = y + (rowH - context.batcher.getFont().getHeight()) / 2;

        if (element.isFolder())
        {
            x += element.indent;

            if (this.isActiveCategoryGroup(element.folderName))
            {
                context.batcher.box(this.area.x, y, this.area.x + this.area.w, y + rowH, Colors.A50 | BBSSettings.primaryColor.get());
            }

            boolean collapsed = this.collapsedCategories.contains(Replay.normalizeCategory(element.folderName));

            Icon folderIcon = collapsed ? Icons.ARROW_RIGHT : Icons.ARROW_DOWN;
            int iconY = y + (rowH - ICON_SIZE) / 2;
            context.batcher.iconScaled(folderIcon, Colors.WHITE, x + FOLDER_ICON_X, iconY, ICON_SIZE, ICON_SIZE);

            context.batcher.iconScaled(Icons.FOLDER, Colors.WHITE, x + FOLDER_ICON_X + 10, iconY, ICON_SIZE, ICON_SIZE);

            String name = element.folderName;
            int labelX = x + FOLDER_ICON_X + 22;

            context.batcher.textShadow(name, labelX, textY, hover ? Colors.HIGHLIGHT : Colors.WHITE);

            int count = this.countReplaysInCategory(element.folderName);
            if (count > 0)
            {
                String countStr = " (" + count + ")";
                int nameW = context.batcher.getFont().getWidth(name);
                context.batcher.textShadow(countStr, labelX + nameW, textY, Colors.GRAY);
            }

            int groupEyeX = this.area.x + this.area.w + EYE_ICON_X_OFFSET;
            boolean categoryEnabled = this.isCategoryEnabled(element.folderName);
            context.batcher.iconScaled(
                categoryEnabled ? Icons.VISIBLE : Icons.INVISIBLE,
                Colors.WHITE, groupEyeX, iconY, ICON_SIZE, ICON_SIZE
            );

            return;
        }

        x += element.indent;

        Replay replay = element.replay;

        /* Eye icon — toggles replay.enabled (visibility in scene) */
        int eyeX = this.area.x + this.area.w + EYE_ICON_X_OFFSET;
        boolean enabled = replay.enabled.get();

        context.batcher.iconScaled(
            enabled ? Icons.VISIBLE : Icons.INVISIBLE,
            Colors.WHITE, eyeX, y + (rowH - ICON_SIZE) / 2, ICON_SIZE, ICON_SIZE
        );

        /* Text-only rendering — no model preview thumbnail at all.
         * This is the key FPS optimization: the regular list pumps a 40×40
         * stencil-buffered model render per visible row per frame. Here we
         * just draw the name string, which is essentially free. */
        int textColor;

        if (!enabled)
        {
            textColor = hover ? Colors.mulRGB(Colors.HIGHLIGHT, 0.6F) : Colors.GRAY;
        }
        else if (selected)
        {
            textColor = Colors.WHITE;
        }
        else
        {
            textColor = hover ? Colors.HIGHLIGHT : Colors.WHITE;
        }

        /* Small colored dot indicating the replay's form type */
        Form form = replay.form.get();
        if (form != null)
        {
            int dotColor = this.getFormDotColor(form);
            context.batcher.box(x + 2, y + (rowH - 4) / 2, x + 6, y + (rowH - 4) / 2 + 4, dotColor);
        }

        String name = replay.getName();
        context.batcher.textShadow(name, x + 8, textY, textColor);

        /* FP indicator — small arrow if first-person replay */
        if (replay.fp.get())
        {
            int nameW = context.batcher.getFont().getWidth(name);
            context.batcher.iconScaled(Icons.ARROW_UP, Colors.WHITE, x + 8 + nameW + 4, y + (rowH - ICON_SIZE) / 2, ICON_SIZE, ICON_SIZE);
        }
    }

    /** Count replays that belong to a category (including sub-categories). */
    private int countReplaysInCategory(String category)
    {
        if (this.panel.getData() == null) return 0;

        String prefix = Replay.normalizeCategory(category);
        int count = 0;

        for (Replay r : this.panel.getData().replays.getList())
        {
            String rCat = Replay.normalizeCategory(r.category.get());

            if (rCat.equals(prefix) || rCat.startsWith(prefix + "/") || (prefix.isEmpty() && rCat.isEmpty()))
            {
                count++;
            }
        }

        return count;
    }

    /** Whether any replay in this category (including sub-categories) is enabled. */
    private boolean isCategoryEnabled(String category)
    {
        if (this.panel.getData() == null) return false;

        String prefix = Replay.normalizeCategory(category);

        for (Replay r : this.panel.getData().replays.getList())
        {
            String rCat = Replay.normalizeCategory(r.category.get());

            if (rCat.equals(prefix) || rCat.startsWith(prefix + "/") || (prefix.isEmpty() && rCat.isEmpty()))
            {
                if (r.enabled.get()) return true;
            }
        }

        return false;
    }

    /** Toggle all replays in this category and its sub-categories on or off. */
    private void toggleCategoryEnabled(String category)
    {
        boolean enable = !this.isCategoryEnabled(category);
        String prefix = Replay.normalizeCategory(category);

        for (Replay r : this.panel.getData().replays.getList())
        {
            String rCat = Replay.normalizeCategory(r.category.get());

            if (rCat.equals(prefix) || rCat.startsWith(prefix + "/") || (prefix.isEmpty() && rCat.isEmpty()))
            {
                r.enabled.set(enable);
            }
        }
    }

    /** Return a small color dot for the form type so users can visually
     *  distinguish player vs model vs label replays without a thumbnail. */
    private int getFormDotColor(Form form)
    {
        String id = form.getFormIdOrName();

        if (id == null) return Colors.WHITE;

        if (id.contains("model") || id.contains("block")) return Colors.setA(0x4488ff, 0.8F);
        if (id.contains("label") || id.contains("text")) return Colors.setA(0xffaa00, 0.8F);
        if (id.contains("particle")) return Colors.setA(0xff44ff, 0.8F);
        if (id.contains("anchor")) return Colors.setA(0x44ff44, 0.8F);

        return Colors.setA(Colors.WHITE, 0.6F);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.area.isInside(context))
        {
            int eyeX = this.area.x + this.area.w + EYE_ICON_X_OFFSET;
            int index = this.scroll.getIndex(context.mouseX, context.mouseY);

            if (index >= 0 && index < this.list.size())
            {
                int rowY = this.area.y + index * this.scroll.scrollItemSize - (int) this.scroll.getScroll();

                if (context.mouseX >= eyeX && context.mouseX <= eyeX + ICON_SIZE
                    && context.mouseY >= rowY && context.mouseY < rowY + this.scroll.scrollItemSize)
                {
                    ReplayListEntry entry = this.list.get(index);

                    if (entry.isReplay())
                    {
                        entry.replay.enabled.toggle();
                        return true;
                    }
                    else if (entry.isFolder())
                    {
                        this.toggleCategoryEnabled(entry.folderName);
                        return true;
                    }
                }
            }
        }

        int savedDragging = this.dragging;
        boolean result = super.subMouseClicked(context);

        if (this.dragging != -1 && this.dragging != savedDragging)
        {
            this.pendingDragIndex = this.dragging;
            this.pendingDragMouseX = context.mouseX;
            this.pendingDragMouseY = context.mouseY;
            this.dragging = -1;
        }

        return result;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        boolean result = super.subMouseReleased(context);
        this.pendingDragIndex = -1;
        return result;
    }

    @Override
    public void render(UIContext context)
    {
        if (this.pendingDragIndex != -1 && !this.exists(this.dragging))
        {
            int dx = context.mouseX - this.pendingDragMouseX;
            int dy = context.mouseY - this.pendingDragMouseY;

            if (Math.abs(dx) > DRAG_ACTIVATE_DISTANCE || Math.abs(dy) > DRAG_ACTIVATE_DISTANCE)
            {
                this.dragging = this.pendingDragIndex;
                this.dragTime = System.currentTimeMillis() - 200;
            }
        }

        super.render(context);
    }
}
