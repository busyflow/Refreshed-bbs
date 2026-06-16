package mchorse.bbs_mod.ui.utils.presets;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIListOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.presets.PresetManager;

import java.util.List;

public class UIPresetsOverlayPanel extends UIListOverlayPanel
{
    private String cwd = "";
    private final UICopyPasteController controller;
    private final int mouseX;
    private final int mouseY;
    private final UILabel path;
    private final UILabel count;

    public UIPresetsOverlayPanel(UICopyPasteController controller, int mouseX, int mouseY)
    {
        super(UIKeys.PRESETS_TITLE, null);

        this.controller = controller;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.path = UI.label(IKey.EMPTY).labelAnchor(0, 0.5F);
        this.count = UI.label(IKey.EMPTY).labelAnchor(1F, 0.5F);

        this.content.removeAll();
        this.list = new mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList<>(new UIPresetList(this::accept));
        this.list.label(UIKeys.GENERAL_SEARCH);
        this.list.relative(this.content).xy(6, 28).w(1F, -12).h(1F, -34);
        this.path.relative(this.content).xy(8, 4).w(0.7F, -12).h(20);
        this.count.relative(this.content).x(0.7F).y(4).w(0.3F, -10).h(20);
        this.content.add(this.path, this.count, this.list);

        this.refreshList();

        UIIcon save = new UIIcon(Icons.SAVED, (b) -> this.savePreset());
        UIIcon category = new UIIcon(Icons.ADD, (b) -> this.createCategory());
        UIIcon folder = new UIIcon(Icons.FOLDER, (b) -> UIUtils.openFolder(this.controller.manager.getFolder()));

        save.setEnabled(controller.canCopy());
        save.tooltip(UIKeys.PRESETS_SAVE, Direction.LEFT);
        category.tooltip(UIKeys.PRESETS_CATEGORY_NEW, Direction.LEFT);
        folder.tooltip(UIKeys.PRESETS_OPEN, Direction.LEFT);
        this.icons.add(save, category, folder);
    }

    private void accept(List<String> l)
    {
        if (l.isEmpty())
        {
            return;
        }

        String pick = l.get(0);

        if ("..".equals(pick))
        {
            this.goUp();
            this.refreshList();

            return;
        }

        if (pick.endsWith("/"))
        {
            this.cwd = PresetManager.joinRelative(this.cwd, pick.substring(0, pick.length() - 1));
            this.refreshList();

            return;
        }

        String id = PresetManager.joinRelative(this.cwd, pick);
        MapType load = this.controller.manager.load(id);

        if (load != null)
        {
            this.controller.getConsumer().paste(load, this.mouseX, this.mouseY);
            this.close();
        }
    }

    private void savePreset()
    {
        MapType type = this.controller.getSupplier().get();

        if (type == null)
        {
            return;
        }

        UIPromptOverlayPanel pane = new UIPromptOverlayPanel(
            UIKeys.PRESETS_SAVE_TITLE,
            UIKeys.PRESETS_SAVE_DESCRIPTION,
            (t) ->
            {
                String name = this.cleanName(t);

                if (!name.isEmpty())
                {
                    this.controller.manager.save(PresetManager.joinRelative(this.cwd, name), type);
                    this.refreshList();
                }
            }
        );

        pane.text.filename();
        UIOverlay.addOverlay(this.getContext(), pane);
    }

    private void createCategory()
    {
        UIPromptOverlayPanel pane = new UIPromptOverlayPanel(
            UIKeys.PRESETS_CATEGORY_NEW_TITLE,
            UIKeys.PRESETS_CATEGORY_NEW_DESCRIPTION,
            (t) ->
            {
                String name = this.cleanName(t);

                if (!name.isEmpty() && this.controller.manager.createDirectory(PresetManager.joinRelative(this.cwd, name)))
                {
                    this.cwd = PresetManager.joinRelative(this.cwd, name);
                    this.refreshList();
                }
            }
        );

        pane.text.filename();
        UIOverlay.addOverlay(this.getContext(), pane);
    }

    private String cleanName(String name)
    {
        return name == null ? "" : name.trim().replace('\\', '/');
    }

    private void goUp()
    {
        if (this.cwd.isEmpty())
        {
            return;
        }

        int i = this.cwd.lastIndexOf('/');
        this.cwd = i < 0 ? "" : this.cwd.substring(0, i);
    }

    private void refreshList()
    {
        this.list.search.setText("");
        this.list.list.clear();
        this.addValues(this.controller.manager.listDirectory(this.cwd));
        this.path.label = IKey.constant(this.cwd.isEmpty() ? UIKeys.PRESETS_ROOT.get() : UIKeys.PRESETS_ROOT.get() + " / " + this.cwd);

        int presets = this.controller.manager.countPresets(this.cwd);
        this.count.label = IKey.constant(presets == 1 ? "1 preset" : presets + " presets");
    }

    public static class UIPresetList extends UIStringList
    {
        public UIPresetList(java.util.function.Consumer<List<String>> callback)
        {
            super(callback);
            this.background(Colors.A25);
        }

        @Override
        protected String elementToString(UIContext context, int i, String element)
        {
            if ("..".equals(element))
            {
                return "../";
            }

            if (element.endsWith("/"))
            {
                return element.substring(0, element.length() - 1);
            }

            return element;
        }

        @Override
        protected void renderElementPart(UIContext context, String element, int i, int x, int y, boolean hover, boolean selected)
        {
            boolean up = "..".equals(element);
            boolean folder = element.endsWith("/");
            int color = hover ? Colors.HIGHLIGHT : (folder || up ? 0xffd7d0a2 : Colors.WHITE);
            int iconColor = folder || up ? 0xffffd36a : 0xff91c7ff;
            int iconY = y + this.scroll.scrollItemSize / 2;
            String label = this.elementToString(context, i, element);

            context.batcher.icon(up ? Icons.ARROW_LEFT : (folder ? Icons.FOLDER : Icons.CURVES), iconColor, x + 7, iconY, 0F, 0.5F);
            context.batcher.textShadow(label, x + 28, y + (this.scroll.scrollItemSize - context.batcher.getFont().getHeight()) / 2, color);

            if (folder)
            {
                context.batcher.icon(Icons.ARROW_RIGHT, Colors.GRAY, x + this.area.w - 10, iconY, 0.5F, 0.5F);
            }
        }

        @Override
        public void render(UIContext context)
        {
            super.render(context);

            if (this.getList().isEmpty())
            {
                String label = UIKeys.PRESETS_EMPTY.get();
                int x = this.area.mx(context.batcher.getFont().getWidth(label));
                int y = this.area.my(context.batcher.getFont().getHeight());

                context.batcher.textShadow(label, x, y, Colors.GRAY);
            }
        }
    }
}
