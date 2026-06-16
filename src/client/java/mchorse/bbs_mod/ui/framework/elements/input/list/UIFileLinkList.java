package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.NaturalOrderComparator;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.Collection;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class UIFileLinkList extends UIList<UIFileLinkList.FileLink>
{
    /** Smallest cell/row size — the classic compact icon+name row. */
    public static final int MIN_CELL = 16;
    /** Largest cell size reachable with Ctrl+scroll. */
    public static final int MAX_CELL = 128;
    /** At/above this cell size the list flips from single-column rows to a
     *  multi-column thumbnail grid (so you can actually see the PNGs). */
    public static final int GRID_MIN = 40;
    /** How much one Ctrl+scroll notch grows/shrinks the cell size. */
    private static final int CELL_STEP = 8;

    public Consumer<Link> fileCallback;
    public Link path = new Link("", "");
    public Predicate<Link> filter;

    public UIFileLinkList(Consumer<Link> fileCallback)
    {
        super(null);

        this.callback = (list) ->
        {
            FileLink fileLink = list.get(0);

            if (!fileLink.folder)
            {
                if (this.fileCallback != null)
                {
                    this.fileCallback.accept(fileLink.link);
                }
            }
            else
            {
                this.setPath(fileLink.link, !fileLink.title.equals(".."));
            }
        };
        this.fileCallback = fileCallback;
        this.scroll.scrollItemSize = MIN_CELL;
        this.scroll.scrollSpeed = MIN_CELL;

        /* Restore the last thumbnail zoom the user dialed in. */
        if (BBSSettings.texturePickerThumbnailSize != null)
        {
            this.applyCellSize(BBSSettings.texturePickerThumbnailSize.get());
        }
    }

    public UIFileLinkList filter(Predicate<Link> filter)
    {
        this.filter = filter;

        return this;
    }

    /* ------------------------------------------------------------------ *
     * Thumbnail zoom (Ctrl+scroll) + grid layout
     * ------------------------------------------------------------------ */

    public boolean isGrid()
    {
        return this.scroll.scrollItemSize >= GRID_MIN;
    }

    private int columns()
    {
        int cell = Math.max(1, this.scroll.scrollItemSize);
        /* Reserve a little room on the right so thumbnails never tuck under the
         * scrollbar. */
        int usable = this.area.w - 6;

        return Math.max(1, usable / cell);
    }

    /** Apply a new cell size without persisting it (used on load). */
    public void applyCellSize(int size)
    {
        this.scroll.scrollItemSize = MathUtils.clamp(size, MIN_CELL, MAX_CELL);
        this.scroll.scrollSpeed = Math.max(MIN_CELL, this.scroll.scrollItemSize);
        this.update();
    }

    /** Apply + persist a new cell size (used by Ctrl+scroll). */
    public void setCellSize(int size)
    {
        size = MathUtils.clamp(size, MIN_CELL, MAX_CELL);

        if (size == this.scroll.scrollItemSize)
        {
            return;
        }

        this.applyCellSize(size);

        if (BBSSettings.texturePickerThumbnailSize != null)
        {
            BBSSettings.texturePickerThumbnailSize.set(size);
        }
    }

    @Override
    public void update()
    {
        if (this.isGrid())
        {
            int cols = this.columns();
            int rows = (int) Math.ceil(this.list.size() / (double) Math.max(1, cols));

            this.scroll.scrollSize = rows * this.scroll.scrollItemSize;
            this.scroll.clamp();
        }
        else
        {
            super.update();
        }
    }

    @Override
    public int getHoveredIndex(UIContext context)
    {
        if (!this.isGrid())
        {
            return super.getHoveredIndex(context);
        }

        if (!this.area.isInside(context))
        {
            return -1;
        }

        int cell = this.scroll.scrollItemSize;
        int cols = this.columns();
        int col = (context.mouseX - this.area.x) / cell;
        int row = (context.mouseY - this.area.y + (int) this.scroll.getScroll()) / cell;

        if (col < 0 || col >= cols)
        {
            return -1;
        }

        int index = row * cols + col;

        return (index >= 0 && index < this.list.size()) ? index : -1;
    }

    @Override
    public void setCurrentScroll(FileLink element)
    {
        this.setCurrent(element);

        if (!this.current.isEmpty())
        {
            int index = this.current.get(0);
            int row = this.isGrid() ? index / Math.max(1, this.columns()) : index;

            this.scroll.setScroll(row * this.scroll.scrollItemSize);
        }
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        /* Ctrl+scroll grows/shrinks the thumbnails instead of scrolling. */
        if (this.area.isInside(context) && Window.isCtrlPressed() && context.mouseWheel != 0D)
        {
            int step = (int) Math.copySign(CELL_STEP, context.mouseWheel);

            this.setCellSize(this.scroll.scrollItemSize + step);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (!this.isGrid())
        {
            return super.subMouseClicked(context);
        }

        if (this.scroll.mouseClicked(context))
        {
            return true;
        }

        if (this.area.isInside(context) && context.mouseButton == 0)
        {
            int index = this.getHoveredIndex(context);

            if (this.exists(index))
            {
                this.setIndex(index);

                if (this.callback != null)
                {
                    this.callback.accept(this.getCurrent());
                }
            }

            return true;
        }

        return super.subMouseClicked(context);
    }

    public void setPath(Link link)
    {
        this.setPath(link, true);
    }

    /**
     * Set current link
     */
    public void setPath(Link link, boolean fastForward)
    {
        if (link == null || link.source.isEmpty())
        {
            this.clear();

            for (String source : BBSMod.getProvider().getSourceKeys())
            {
                this.add(new FileLink(source, new Link(source, ""), true));
            }

            this.path = new Link("", "");

            this.sort();
        }
        else
        {
            Collection<Link> links = BBSMod.getProvider().getLinksFromPath(link, false);

            if (fastForward && links.size() == 1)
            {
                Link first = links.iterator().next();

                if (first.path.endsWith("/"))
                {
                    this.setPath(first);

                    return;
                }
            }

            this.path = link;

            FileLink parent = link.path.isEmpty()
                ? new FileLink("..", new Link("", ""), true)
                : new FileLink("..", new Link(link.source, StringUtils.parentPath(link.path)), true);

            this.clear();
            this.add(parent);

            for (Link l : links)
            {
                if (this.filter == null || this.filter.test(l))
                {
                    this.add(new FileLink(StringUtils.fileName(l.path).replaceAll("/", ""), l, l.path.endsWith("/")));
                }
            }

            this.sort();
        }
    }

    public void setCurrent(Link link)
    {
        this.setCurrent(link, false);
    }

    public void setCurrent(Link link, boolean scroll)
    {
        this.deselect();

        if (link == null)
        {
            return;
        }

        for (FileLink entry : this.list)
        {
            if (entry.link.equals(link))
            {
                if (scroll) this.setCurrentScroll(entry);
                else this.setCurrent(entry);

                return;
            }
        }
    }

    @Override
    protected boolean sortElements()
    {
        this.list.sort((a, b) ->
        {
            if (a.folder != b.folder)
            {
                return a.folder ? -1 : 1;
            }

            return NaturalOrderComparator.compare(true, a.title, b.title);
        });

        return true;
    }

    @Override
    public void renderList(UIContext context)
    {
        if (!this.isGrid())
        {
            super.renderList(context);

            return;
        }

        int cell = this.scroll.scrollItemSize;
        int cols = this.columns();
        int size = this.list.size();
        int scroll = (int) this.scroll.getScroll();
        int firstRow = Math.max(0, scroll / cell - 1);

        for (int index = firstRow * cols; index < size; index++)
        {
            int col = index % cols;
            int row = index / cols;
            int x = this.area.x + col * cell;
            int y = this.area.y + row * cell - scroll;

            if (y + cell <= this.area.y)
            {
                continue;
            }

            if (y >= this.area.ey())
            {
                break;
            }

            boolean hover = this.area.isInside(context)
                && context.mouseX >= x && context.mouseX < x + cell
                && context.mouseY >= y && context.mouseY < y + cell;
            boolean selected = this.current.contains(index);

            this.renderGridCell(context, this.list.get(index), x, y, cell, hover, selected);
        }
    }

    private void renderGridCell(UIContext context, FileLink element, int x, int y, int cell, boolean hover, boolean selected)
    {
        Batcher2D batcher = context.batcher;
        FontRenderer font = batcher.getFont();
        int pad = 3;
        int labelH = font.getHeight() + 2;

        if (selected)
        {
            batcher.box(x + 1, y + 1, x + cell - 1, y + cell - 1, Colors.A50 | BBSSettings.primaryColor.get());
        }
        else if (hover)
        {
            batcher.box(x + 1, y + 1, x + cell - 1, y + cell - 1, Colors.setA(Colors.WHITE, 0.08F));
        }

        int thumb = Math.max(8, cell - pad * 2 - labelH);
        int tx = x + (cell - thumb) / 2;
        int ty = y + pad;

        this.renderThumb(context, element, tx, ty, thumb, thumb);

        String name = font.limitToWidth(element.title, cell - 4);

        batcher.textShadow(name, x + (cell - font.getWidth(name)) / 2, y + cell - labelH + 1, hover ? Colors.HIGHLIGHT : Colors.WHITE);
    }

    @Override
    protected void renderElementPart(UIContext context, FileLink element, int i, int x, int y, boolean hover, boolean selected)
    {
        int rowH = this.scroll.scrollItemSize;

        if (rowH <= MIN_CELL + 2)
        {
            /* Classic compact row. */
            context.batcher.icon(element.folder ? Icons.FOLDER : Icons.IMAGE, Colors.setA(Colors.WHITE, hover ? 0.75F : 0.6F), x + 2, y);
            context.batcher.textShadow(element.title, x + 20, y + 4, hover ? Colors.HIGHLIGHT : Colors.WHITE);

            return;
        }

        /* Taller row: a real thumbnail on the left + name centered vertically. */
        int pad = 2;
        int thumb = rowH - pad * 2;
        FontRenderer font = context.batcher.getFont();

        this.renderThumb(context, element, x + pad, y + pad, thumb, thumb);
        context.batcher.textShadow(element.title, x + thumb + 8, y + (rowH - font.getHeight()) / 2 + 1, hover ? Colors.HIGHLIGHT : Colors.WHITE);
    }

    /**
     * Draw a thumbnail of the given entry: the real PNG (with a checkerboard
     * behind it for transparency), or the folder / placeholder icon scaled to
     * fill the cell when it isn't an image.
     */
    private void renderThumb(UIContext context, FileLink element, int x, int y, int w, int h)
    {
        Batcher2D batcher = context.batcher;

        if (element.folder)
        {
            batcher.iconArea(Icons.FOLDER, Colors.setA(Colors.WHITE, 0.7F), x, y, w, h);

            return;
        }

        Texture texture = null;

        try
        {
            texture = BBSModClient.getTextures().getTexture(element.link);
        }
        catch (Exception e)
        {}

        if (texture == null || texture.width <= 0 || texture.height <= 0)
        {
            batcher.iconArea(Icons.IMAGE, Colors.setA(Colors.WHITE, 0.5F), x, y, w, h);

            return;
        }

        batcher.iconArea(Icons.CHECKBOARD, x, y, w, h);

        /* Fit the texture inside the square, preserving its aspect ratio. */
        int fw = w;
        int fh = h;

        if (texture.width > texture.height)
        {
            fh = Math.max(1, (int) ((texture.height / (float) texture.width) * w));
        }
        else if (texture.height > texture.width)
        {
            fw = Math.max(1, (int) ((texture.width / (float) texture.height) * h));
        }

        batcher.fullTexturedBox(texture, x + (w - fw) / 2, y + (h - fh) / 2, fw, fh);
    }

    public static class FileLink
    {
        public String title;
        public Link link;
        public boolean folder;

        public FileLink(String title, Link link, boolean folder)
        {
            this.title = title;
            this.link = link;
            this.folder = folder;
        }
    }
}
