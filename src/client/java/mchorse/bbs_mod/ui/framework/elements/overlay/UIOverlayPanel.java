package mchorse.bbs_mod.ui.framework.elements.overlay;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.background.UIOrbBackground;
import mchorse.bbs_mod.ui.framework.background.UIBackdropBlur;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.events.UIOverlayCloseEvent;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

public class UIOverlayPanel extends UIElement
{
    public UILabel title;
    public UIElement icons;
    public UIIcon close;
    public UIElement content;

    private boolean moving;
    private int lastX;
    private int lastY;

    private int initialOffsetX;
    private int initialOffsetY;

    public UIOverlayPanel(IKey title)
    {
        super();

        this.title = UI.label(title);
        this.close = new UIIcon(Icons.CLOSE, (b) -> this.close());
        this.content = new UIElement();
        this.icons = new UIElement();

        this.title.labelAnchor(0, 0.5F).relative(this).xy(6, 0).w(0.6F).h(20);
        this.icons.relative(this).x(1F, -20).y(0).w(20).h(1F).column(0).stretch();
        this.content.relative(this).xy(0, 20).w(1F, -20).h(1F, -20);

        this.icons.add(this.close);

        this.add(this.title, this.icons, this.content);

        this.mouseEventPropagataion(EventPropagation.BLOCK_INSIDE);
    }

    public void setInitialOffset(int x, int y)
    {
        this.initialOffsetX = x;
        this.initialOffsetY = y;
    }

    public void onClose(Consumer<UIOverlayCloseEvent> callback)
    {
        this.events.register(UIOverlayCloseEvent.class, callback);
    }

    public void close()
    {
        UIElement parent = this.getParent();

        if (parent instanceof UIOverlay)
        {
            ((UIOverlay) parent).closeItself();
        }
    }

    public void confirm()
    {}

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.title.area.isInside(context))
        {
            if (Window.isCtrlPressed())
            {
                this.flex.x.offset = this.initialOffsetX;
                this.flex.y.offset = this.initialOffsetY;

                this.getParent().resize();

                return true;
            }

            this.moving = true;
            this.lastX = context.mouseX;
            this.lastY = context.mouseY;

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.moving = super.subMouseReleased(context);

        return false;
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (!context.isFocused())
        {
            if (context.isPressed(Keys.CLOSE))
            {
                this.close();

                return true;
            }
            else if (context.isPressed(Keys.CONFIRM))
            {
                this.confirm();

                return true;
            }
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.moving && (context.mouseX != this.lastX || context.mouseY != this.lastY))
        {
            int dx = context.mouseX - this.lastX;
            int dy = context.mouseY - this.lastY;
            int lastX = this.area.x;
            int lastY = this.area.y;

            this.flex.x.offset += dx;
            this.flex.y.offset += dy;

            this.getParent().resize();

            if (lastX == this.area.x) this.flex.x.offset -= dx;
            if (lastY == this.area.y) this.flex.y.offset -= dy;

            this.lastX = context.mouseX;
            this.lastY = context.mouseY;
        }

        this.renderBackground(context);

        super.render(context);
    }

    /** Radius used for the overlay panel's outer chrome. Picked to roughly
     *  match the pill toggle's curve so the two read as part of the same
     *  rounding system. {@link mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D#getInterfaceRoundness()}
     *  is intentionally ignored here — the panel always rounds the same
     *  amount, even if the global codex-rounding knob is off, so the
     *  outline still has a curve to follow.
     */
    protected static final int PANEL_CORNER_RADIUS = 7;

    protected void renderBackground(UIContext context)
    {
        int color = BBSSettings.primaryColor.get();
        int borderColor = color | Colors.A100;

        if (UIOrbBackground.isFS())
        {
            this.renderFSBackground(context);

            return;
        }

        if (UIOrbBackground.isFlat())
        {
            this.renderFlatBackground(context, color, borderColor);

            return;
        }

        int bg = BBSSettings.editorBackgroundColor();

        /* Direct SDF fill + stroke — same single-quad path the pill toggle
         * uses, no codex backdrop halo. The fill and the outline share
         * the same radius and the same SDF, so the 1-px primary border
         * follows the curve pixel-perfectly. */
        UIBackdropBlur.renderPanel(context, this.area.x, this.area.y, this.area.w, this.area.h, PANEL_CORNER_RADIUS);
        context.batcher.glassPanel(this.area.x, this.area.y, this.area.w, this.area.h, PANEL_CORNER_RADIUS, bg);
        context.batcher.roundOutline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), borderColor, 1, PANEL_CORNER_RADIUS);

        /* Icons sidebar sits flush against the panel's right edge. We
         * round the two corners that touch the panel's outer chrome
         * (TR + BR) at the panel radius, and leave the inside two
         * corners (TL + BL) square so the sidebar reads as a panel-
         * embedded strip rather than a free-floating pill. */
        context.batcher.roundBoxPerCorner(
            this.icons.area.x, this.icons.area.y, this.icons.area.w, this.icons.area.h,
            BBSSettings.editorBackgroundColor(),
            0, PANEL_CORNER_RADIUS, PANEL_CORNER_RADIUS, 0);

        if (this.close.area.isInside(context))
        {
            /* The close button lives in the sidebar's top-right corner.
             * Match its top-right rounding to the sidebar's so the hover
             * highlight tucks neatly into the panel curve. */
            int closeTopRight = this.close.area.y <= this.icons.area.y + 1 ? PANEL_CORNER_RADIUS : 0;

            context.batcher.roundBoxPerCorner(
                this.close.area.x, this.close.area.y, this.close.area.w, this.close.area.h,
                Colors.RED | Colors.A100,
                0, closeTopRight, 0, 0);
        }

        if (this.title.area.isInside(context))
        {
            context.batcher.icon(Icons.ALL_DIRECTIONS, Colors.GRAY, this.area.mx(), this.title.area.my(), 0.5F, 0.5F);
        }
    }

    /**
     * Flat theme panel: classic BBS look — a subtle primary-tinted drop shadow,
     * an opaque neutral background (from the flat colour picker, not tinted by
     * the primary), and a 1px primary outline, all with only a tiny corner
     * rounding (boxy). No blur, transparency or gradient.
     */
    private void renderFSBackground(UIContext context)
    {
        context.batcher.dropShadow(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 10, BBSSettings.panelShadowOpaqueColor(), BBSSettings.panelShadowTransparentColor());
        this.area.renderSquare(context.batcher, BBSSettings.raisedSurface());
        this.icons.area.renderSquare(context.batcher, BBSSettings.chromeSurface());

        if (this.close.area.isInside(context))
        {
            this.close.area.renderSquare(context.batcher, Colors.RED | Colors.A100);
        }

        if (this.title.area.isInside(context))
        {
            context.batcher.icon(Icons.ALL_DIRECTIONS, Colors.GRAY, this.area.mx(), this.title.area.my(), 0.5F, 0.5F);
        }
    }

    private void renderFlatBackground(UIContext context, int color, int borderColor)
    {
        int radius = UIOrbBackground.flatRadius();
        int bg = UIOrbBackground.getFlatMenuColor();

        context.batcher.dropShadow(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 8, Colors.A25 | color, color);
        context.batcher.roundBox(this.area.x, this.area.y, this.area.w, this.area.h, bg, radius);
        context.batcher.roundOutline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), borderColor, 1, radius);

        /* Module-icon strip: a touch lighter than the panel so it reads as a
         * separate embedded strip. */
        this.icons.area.renderSquare(context.batcher, UIOrbBackground.getFlatColor(0xff));

        if (this.close.area.isInside(context))
        {
            this.close.area.renderSquare(context.batcher, Colors.RED | Colors.A100);
        }

        if (this.title.area.isInside(context))
        {
            context.batcher.icon(Icons.ALL_DIRECTIONS, Colors.GRAY, this.area.mx(), this.title.area.my(), 0.5F, 0.5F);
        }
    }

    public void onClose()
    {
        this.events.emit(new UIOverlayCloseEvent(this));
    }
}
