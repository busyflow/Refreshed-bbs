package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.events.UIEvent;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.List;

public class UIDashboardPanels extends UIElement
{
    public List<UIDashboardPanel> panels = new ArrayList<>();
    public UIDashboardPanel panel;

    public UIElement taskBar;
    public UIElement pinned;
    public UIScrollView panelButtons;

    public static void renderHighlight(Batcher2D batcher, Area area)
    {
        int color = BBSSettings.primaryColor.get();

        batcher.box(area.x, area.ey() - 2, area.ex(), area.ey(), Colors.A100 | color);
        batcher.gradientVBox(area.x, area.y, area.ex(), area.ey() - 2, color, Colors.A75 | color);
    }

    public static void renderHighlightHorizontal(Batcher2D batcher, Area area)
    {
        int color = BBSSettings.primaryColor.get();

        batcher.box(area.ex() - 2, area.y, area.ex(), area.ey(), Colors.A100 | color);
        batcher.gradientHBox(area.x, area.y, area.ex() - 2, area.ey(), color, Colors.A75 | color);
    }

    public UIDashboardPanels()
    {
        this.taskBar = new UIElement();
        this.taskBar.relative(this).y(1F, -20).w(1F).h(20);
        this.pinned = new UIElement();
        this.pinned.relative(this.taskBar).h(20).row(0).resize();
        this.panelButtons = new UIScrollView(ScrollDirection.HORIZONTAL);
        this.panelButtons.relative(this.pinned).x(1F, 5).h(20).wTo(this.taskBar.area, 1F).column(0).scroll();
        this.panelButtons.scroll.cancelScrolling().noScrollbar();
        this.panelButtons.scroll.scrollSpeed = 5;
        this.panelButtons.preRender((context) ->
        {
            for (int i = 0, c = this.panels.size(); i < c; i++)
            {
                if (this.panel == this.panels.get(i))
                {
                    Area iconArea = ((UIIcon) this.panelButtons.getChildren().get(i)).area;
                    int accent = BBSSettings.primaryColor.get() & Colors.RGB;

                    /* Soft accent glow pooling behind the active panel icon so
                     * the current tab reads as lit from within. Drawn in the
                     * scroll view's preRender, i.e. underneath the icon. */
                    context.batcher.radialGradient(iconArea.mx(), iconArea.my(), iconArea.w * 0.85F, withAlpha(accent, 0x44), withAlpha(accent, 0x00));

                    renderHighlight(context.batcher, iconArea);
                }
            }
        });

        this.taskBar.add(new UIRenderable(this::renderBackground), this.pinned, this.panelButtons);
        this.add(this.taskBar);
    }

    public <T> T getPanel(Class<T> clazz)
    {
        for (UIDashboardPanel panel : this.panels)
        {
            if (panel.getClass() == clazz)
            {
                return (T) panel;
            }
        }

        return null;
    }

    public boolean isFlightSupported()
    {
        return this.panel instanceof IFlightSupported;
    }

    public void open()
    {
        for (UIDashboardPanel panel : this.panels)
        {
            panel.open();
        }
    }

    public void close()
    {
        for (UIDashboardPanel panel : this.panels)
        {
            panel.close();
        }
    }

    public void setPanel(UIDashboardPanel panel)
    {
        UIDashboardPanel lastPanel = this.panel;

        if (this.panel != null)
        {
            this.panel.disappear();
            this.panel.removeFromParent();
        }

        this.panel = panel;

        this.getEvents().emit(new PanelEvent(this, lastPanel, panel));

        if (this.panel != null)
        {
            this.setPanelPlacement(panel);

            this.prepend(this.panel);
            this.panel.appear();
            this.panel.resize();
        }
    }

    private void setPanelPlacement(UIDashboardPanel panel)
    {
        panel.resetFlex().relative(this).w(1F).h(1F, -20);
    }

    public UIIcon registerPanel(UIDashboardPanel panel, IKey tooltip, Icon icon)
    {
        UIIcon button = new UIIcon(icon, (b) -> this.setPanel(panel));

        button.tooltip(tooltip, Direction.TOP);

        this.panels.add(panel);
        this.panelButtons.add(button);

        return button;
    }

    protected void renderBackground(UIContext context)
    {
        Area area = this.taskBar.area;
        Area a = this.pinned.area;

        /* Dashboard taskbar / chrome strip — kept square on purpose so it
         * reads as outer chrome separating the panel area from the rest
         * of the screen. Rounding here would create a "menu inside a
         * menu" look the rest of the BBS UI doesn't intend. */
        context.batcher.flatBox(area.x, area.y, area.ex(), area.ey(), BBSSettings.editorBackgroundColor());

        /* Faint top-down sheen over the flat base so the bar reads as a lit
         * surface rather than a dead rectangle. */
        context.batcher.gradientVBox(area.x, area.y, area.ex(), area.ey(), 0x14ffffff, 0x00ffffff);

        /* Accent hairline along the top edge: the seam between the panel area
         * above and the chrome below, tinted with the user's accent color. */
        int accent = BBSSettings.primaryColor.get() & Colors.RGB;

        context.batcher.box(area.x, area.y, area.ex(), area.y + 1, withAlpha(accent, 0x55));

        /* Soft separator between the pinned cluster and the scrolling panel
         * buttons, fading out toward the top and bottom so it doesn't read as
         * a hard slab. */
        int sx = a.ex() + 2;
        int sy1 = a.y + 3;
        int sy2 = a.ey() - 3;
        int sm = (sy1 + sy2) / 2;

        context.batcher.gradientVBox(sx, sy1, sx + 1, sm, 0x00ffffff, 0x33ffffff);
        context.batcher.gradientVBox(sx, sm, sx + 1, sy2, 0x33ffffff, 0x00ffffff);
    }

    private static int withAlpha(int rgb, int alpha)
    {
        return ((alpha & 0xff) << 24) | (rgb & Colors.RGB);
    }

    public static class PanelEvent extends UIEvent<UIDashboardPanels>
    {
        public final UIDashboardPanel lastPanel;
        public final UIDashboardPanel panel;

        public PanelEvent(UIDashboardPanels element, UIDashboardPanel lastPanel, UIDashboardPanel panel)
        {
            super(element);

            this.lastPanel = lastPanel;
            this.panel = panel;
        }
    }
}
