package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.background.UIBackdropBlur;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.HashMap;
import java.util.Map;

public abstract class UIFormPanel <T extends Form> extends UIElement
{
    private static final float DEFAULT_OPTIONS_WIDTH = 0.1F;

    /** Corner radius for the options side menu, matching the BBS settings
     *  overlay panel chrome. */
    private static final int MENU_CORNER_RADIUS = 7;

    private static Map<Class, Float> widths = new HashMap<>();

    protected UIForm editor;
    protected T form;

    public UIScrollView options;
    public UIDraggable draggable;

    public UIFormPanel(UIForm editor)
    {
        this.editor = editor;

        this.options = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.options.scroll.cancelScrolling();
        this.options.relative(this).x(1F).w(widths.getOrDefault(this.getClass(), DEFAULT_OPTIONS_WIDTH)).minW(140).h(1F).anchorX(1F);

        /* 70% black plate with the same rounded-card chrome as the BBS settings
         * menu (glass fill + 1px primary outline) behind the options controls,
         * so the right-hand menu reads as a distinct floating panel. Drawn
         * before the options so the controls sit on top of it. */
        UIRenderable background = new UIRenderable((context) ->
        {
            Area a = this.options.area;

            UIBackdropBlur.renderPanel(context, a.x, a.y, a.w, a.h, MENU_CORNER_RADIUS);
            context.batcher.glassPanel(a.x, a.y, a.w, a.h, MENU_CORNER_RADIUS, Colors.a(0.7F));
            context.batcher.roundOutline(a.x, a.y, a.ex(), a.ey(), BBSSettings.primaryColor.get() | Colors.A100, 1, MENU_CORNER_RADIUS);
        });

        this.add(background);

        this.draggable = new UIDraggable((context) ->
        {
            float f = (this.options.area.ex() - context.mouseX) / (float) this.getParent().area.w;
            float w = MathUtils.clamp(f, 0, 0.5F);

            this.options.w(w).resize();
            widths.put(this.getClass(), w);
            this.draggable.resize();
        });

        this.draggable.relative(this.options).x(0F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        this.add(this.options, this.draggable);
    }

    public void startEdit(T form)
    {
        this.form = form;
    }

    public void finishEdit()
    {}

    public void pickBone(String bone)
    {}

    public boolean pickBoneInList(String bone)
    {
        return false;
    }
}
