package mchorse.bbs_mod.ui.film.controller;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UISliderTrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

public class UIOrbitCameraContextMenu extends UIContextMenu
{
    public UISliderTrackpad fov;

    private UIFilmPanel panel;
    private UIElement column;
    private UIOrbitAction teleport;
    private UIOrbitAction attach;

    public UIOrbitCameraContextMenu(UIFilmPanel panel)
    {
        this.panel = panel;

        UIFilmController controller = panel.getController();

        this.teleport = new UIOrbitAction(Icons.MOVE_TO, UIKeys.FILM_REPLAY_ORBIT_TELEPORT_TO_RECORDING, () ->
        {
            controller.teleportOrbitPivotToReplay();
            this.removeFromParent();
        });
        this.attach = new UIOrbitAction(Icons.LINK, UIKeys.FILM_CONTROLLER_KEYS_ATTACH_ORBIT, () ->
        {
            controller.toggleOrbitAttachment();
            this.removeFromParent();
        }, controller.orbit::isAttached);
        this.fov = new UISliderTrackpad((v) ->
        {
            BBSSettings.editorOrbitFov.set(v.floatValue());
            controller.orbit.applyOrbitFov(panel.getCamera());
        });

        this.fov.limit(BBSSettings.editorOrbitFov).integer().increment(1D).values(1D, 0.25D, 5D);
        this.fov.setValue(BBSSettings.editorOrbitFov.get());
        this.fov.tooltip(UIKeys.FILM_REPLAY_ORBIT_FOV);

        UIElement fovRow = UI.row(5, UI.label(UIKeys.FILM_REPLAY_ORBIT_FOV, 20).labelAnchor(0F, 0.5F).w(44), this.fov);

        this.column = UI.column(3, 8, this.teleport, this.attach, fovRow);
        this.column.relative(this).w(180);

        this.add(this.column);
        this.column.resize();
    }

    @Override
    public boolean isEmpty()
    {
        return false;
    }

    @Override
    public void setMouse(UIContext context)
    {
        this.xy(context.mouseX(), context.mouseY())
            .wh(this.column.area.w, this.column.area.h)
            .bounds(context.menu.overlay, 5);
    }

    @Override
    protected void renderBackground(UIContext context)
    {
        super.renderBackground(context);

        if (this.attach.active.getAsBoolean())
        {
            UIDashboardPanels.renderHighlight(context.batcher, this.attach.area);
        }
    }

    private static class UIOrbitAction extends UIElement
    {
        public Icon icon;
        public IKey label;
        public Runnable runnable;
        public java.util.function.BooleanSupplier active;

        public UIOrbitAction(Icon icon, IKey label, Runnable runnable)
        {
            this(icon, label, runnable, () -> false);
        }

        public UIOrbitAction(Icon icon, IKey label, Runnable runnable, java.util.function.BooleanSupplier active)
        {
            this.icon = icon;
            this.label = label;
            this.runnable = runnable;
            this.active = active;

            this.h(20);
        }

        @Override
        public boolean subMouseClicked(UIContext context)
        {
            if (context.mouseButton == 0 && this.area.isInside(context))
            {
                this.runnable.run();

                return true;
            }

            return super.subMouseClicked(context);
        }

        @Override
        public void render(UIContext context)
        {
            FontRenderer font = context.batcher.getFont();
            boolean hover = this.area.isInside(context);

            if (hover)
            {
                context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A50 | BBSSettings.primaryColor.get());
            }

            context.batcher.icon(this.icon, this.area.x + 2, this.area.my(), 0F, 0.5F);
            context.batcher.text(this.label.get(), this.area.x + 22, this.area.y + (this.area.h - font.getHeight()) / 2 + 1, Colors.WHITE, false);

            super.render(context);
        }
    }
}
