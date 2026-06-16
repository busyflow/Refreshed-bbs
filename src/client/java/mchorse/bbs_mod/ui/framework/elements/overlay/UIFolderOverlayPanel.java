package mchorse.bbs_mod.ui.framework.elements.overlay;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.background.UIOrbBackground;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIFileLinkList;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.LinkUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UIFolderOverlayPanel extends UIMessageBarOverlayPanel
{
    private static final int PINNED_BAR_H = 26;

    public UIFileLinkList list;
    public UIIcon pin;

    private Consumer<Link> callback;
    private final Area pinnedBarArea = new Area();

    public UIFolderOverlayPanel(IKey title, IKey message, Consumer<Link> callback)
    {
        super(title, message);

        this.callback = callback;

        this.pin = new UIIcon(Icons.BOOKMARK, (b) -> this.togglePinCurrentFolder());
        this.pin.tooltip(UIKeys.TEXTURE_PIN, Direction.LEFT);
        this.pin.activeColor(Colors.A100 | BBSSettings.primaryColor.get());

        this.icons.add(this.pin);

        this.list = new UIFileLinkList((l) -> {}) {
            @Override
            public void setPath(Link folder, boolean fastForward)
            {
                super.setPath(folder, fastForward);
                UIFolderOverlayPanel.this.updatePinButton();
            }
        };
        this.list.filter((l) -> l.path.endsWith("/"));
        this.list.background();
        this.list.relative(this.content).xy(6, 36 + PINNED_BAR_H).w(1F, -12).h(1F, -70 - PINNED_BAR_H);
        this.list.setPath(null);

        this.confirm.label = UIKeys.GENERAL_PICK;
        this.confirm.w(100);

        this.content.add(this.list);

        this.updatePinButton();
    }

    public UIFolderOverlayPanel confirmLabel(IKey key)
    {
        this.confirm.label = key;

        return this;
    }

    public UIFolderOverlayPanel folder(Link folder)
    {
        if (folder != null)
        {
            this.list.setPath(folder, false);
        }

        return this;
    }

    private void togglePinCurrentFolder()
    {
        Link path = this.list.path;

        if (path == null || path.source.isEmpty() || BBSSettings.pinnedTextureFolders == null)
        {
            return;
        }

        BBSSettings.pinnedTextureFolders.toggle(path.toString());
        this.updatePinButton();
    }

    private void updatePinButton()
    {
        boolean pinned = false;

        if (this.list != null && this.list.path != null && !this.list.path.source.isEmpty() && BBSSettings.pinnedTextureFolders != null)
        {
            pinned = BBSSettings.pinnedTextureFolders.getList().contains(this.list.path.toString());
        }

        if (this.pin != null)
        {
            this.pin.active(pinned);
        }
    }

    private void updatePinnedBarArea()
    {
        this.pinnedBarArea.set(this.content.area.x + 6, this.content.area.y + 34, this.content.area.w - 12, PINNED_BAR_H);
    }

    private String pinnedLabel(Link link)
    {
        String name = StringUtils.fileName(link.path).replaceAll("/", "");

        return name.isEmpty() ? link.source : name;
    }

    private List<PinnedChip> pinnedChips(UIContext context)
    {
        List<PinnedChip> chips = new ArrayList<>();

        if (BBSSettings.pinnedTextureFolders == null)
        {
            return chips;
        }

        this.updatePinnedBarArea();

        FontRenderer font = context.batcher.getFont();
        int x = this.pinnedBarArea.x;
        int y = this.pinnedBarArea.y + (this.pinnedBarArea.h - 20) / 2;

        for (String folder : BBSSettings.pinnedTextureFolders.getList())
        {
            Link link = LinkUtils.create(folder);

            if (link == null)
            {
                continue;
            }

            String label = this.pinnedLabel(link);
            int w = font.getWidth(label) + 24;

            if (x + w > this.pinnedBarArea.ex() && !chips.isEmpty())
            {
                break;
            }

            chips.add(new PinnedChip(link, label, x, y, w, 20));
            x += w + 6;
        }

        return chips;
    }

    private void renderPinnedBar(UIContext context)
    {
        if (BBSSettings.pinnedTextureFolders == null)
        {
            return;
        }

        this.updatePinnedBarArea();

        Batcher2D batcher = context.batcher;
        List<PinnedChip> chips = this.pinnedChips(context);

        if (chips.isEmpty())
        {
            batcher.text(UIKeys.TEXTURE_PINNED_HINT.get(), this.pinnedBarArea.x, this.pinnedBarArea.my() - 4, BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.45F)));

            return;
        }

        int accent = Colors.A100 | BBSSettings.primaryColor.get();

        for (PinnedChip chip : chips)
        {
            boolean active = chip.link.equals(this.list.path);
            boolean hover = context.mouseX >= chip.x && context.mouseX <= chip.x + chip.w
                && context.mouseY >= chip.y && context.mouseY <= chip.y + chip.h;

            Batcher2D.pushBackdropBypass();

            try
            {
                batcher.roundBox(chip.x, chip.y, chip.w, chip.h, UIOrbBackground.getInputFill(), 9);
            }
            finally
            {
                Batcher2D.popBackdropBypass();
            }

            batcher.roundOutline(chip.x, chip.y, chip.x + chip.w, chip.y + chip.h, (active || hover) ? accent : BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.18F)), 1, 9);
            batcher.icon(Icons.BOOKMARK, active ? accent : BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.7F)), chip.x + 4, chip.y + chip.h / 2, 0F, 0.5F);
            batcher.textShadow(chip.label, chip.x + 17, chip.y + (chip.h - batcher.getFont().getHeight()) / 2 + 1, BBSSettings.themedColor((active || hover) ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.8F)));
        }
    }

    private boolean handlePinnedClick(UIContext context)
    {
        if (BBSSettings.pinnedTextureFolders == null)
        {
            return false;
        }

        this.updatePinnedBarArea();

        if (!this.pinnedBarArea.isInside(context))
        {
            return false;
        }

        for (PinnedChip chip : this.pinnedChips(context))
        {
            if (context.mouseX >= chip.x && context.mouseX <= chip.x + chip.w
                && context.mouseY >= chip.y && context.mouseY <= chip.y + chip.h)
            {
                if (context.mouseButton == 1)
                {
                    BBSSettings.pinnedTextureFolders.remove(chip.link.toString());
                }
                else if (context.mouseButton == 0)
                {
                    this.list.setPath(chip.link, false);
                }

                this.updatePinButton();

                return true;
            }
        }

        return context.mouseButton == 0 || context.mouseButton == 1;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.handlePinnedClick(context))
        {
            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);
        this.renderPinnedBar(context);
    }

    @Override
    public void confirm()
    {
        if (this.callback != null)
        {
            this.callback.accept(this.list.path);
        }

        super.confirm();
    }

    private static class PinnedChip
    {
        public final Link link;
        public final String label;
        public final int x;
        public final int y;
        public final int w;
        public final int h;

        public PinnedChip(Link link, String label, int x, int y, int w, int h)
        {
            this.link = link;
            this.label = label;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }
}
