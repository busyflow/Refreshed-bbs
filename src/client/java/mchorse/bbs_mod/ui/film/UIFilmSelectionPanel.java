package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UISelectionScreen;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.Direction;

import java.util.List;

public class UIFilmSelectionPanel extends UISelectionScreen<Film>
{
    private static final Link BANNER = Link.assets("textures/banners/bg.png");

    private UIIcon duplicateCurrentFilm;
    /**
     * "Type writer" duplicate — copies the currently-loaded film and
     * shifts every keyframe / clip / action backward by the current cursor
     * tick, so the cursor lands at tick 0 in the new film. Lets the user
     * animate in batches: animate up to tick N, advanced-copy at N, keep
     * going from a fresh tick 0 while the original stays as a checkpoint.
     * Disabled when no film is loaded (no cursor → nothing to anchor on).
     */
    private UIIcon advancedCopyCurrentFilm;

    public UIFilmSelectionPanel(UIFilmPanel panel)
    {
        super(panel);
    }

    @Override
    protected IKey getHeaderTitle()
    {
        return UIKeys.FILM_TITLE;
    }

    @Override
    protected Icon getFileIcon()
    {
        return Icons.FILM;
    }

    @Override
    protected void appendHeaderIcons(List<UIIcon> icons)
    {
        /* SHIFT_BACKWARD reads as "shift everything backward in time",
         * which is exactly what this does. Tooltip anchored on the bottom
         * so it doesn't fight with the row of icons above. */
        this.advancedCopyCurrentFilm = new UIIcon(Icons.SHIFT_BACKWARD, (b) -> this.openAdvancedCopyPrompt());
        this.advancedCopyCurrentFilm.wh(20, 20);
        this.advancedCopyCurrentFilm.tooltip(UIKeys.FILM_ADVANCED_COPY, Direction.BOTTOM);

        int renameIndex = icons.indexOf(this.rename);

        if (renameIndex >= 0)
        {
            icons.add(renameIndex, this.advancedCopyCurrentFilm);
        }
        else
        {
            icons.add(this.advancedCopyCurrentFilm);
        }

        this.duplicateCurrentFilm = new UIIcon(Icons.SCENE, (b) -> this.openDuplicateCurrentFilmPrompt());
        this.duplicateCurrentFilm.wh(20, 20);

        icons.add(this.duplicateCurrentFilm);
    }

    @Override
    protected void updateCustomActionButtons(List<DataPath> selected)
    {
        UIFilmPanel filmPanel = (UIFilmPanel) this.panel;

        if (this.duplicateCurrentFilm != null)
        {
            boolean hasSelectedFilm = false;

            for (DataPath dataPath : selected)
            {
                if (this.isFilmFile(dataPath))
                {
                    hasSelectedFilm = true;

                    break;
                }
            }

            this.duplicateCurrentFilm.setEnabled(filmPanel.getData() != null || hasSelectedFilm);
        }

        /* Advanced copy only works on the currently-loaded film — the
         * cursor tick (the anchor we shift everything to) belongs to that
         * editor, not to any film selected in the list. Keep the button
         * disabled when nothing's loaded so the affordance matches. */
        if (this.advancedCopyCurrentFilm != null)
        {
            this.advancedCopyCurrentFilm.setEnabled(filmPanel.getData() != null);
        }
    }

    @Override
    protected Link getBannerTexture()
    {
        return BANNER;
    }

    /**
     * Open a name-entry prompt for the advanced copy. The current film's
     * name is pre-filled so the user usually just appends a suffix like
     * "_part2". Confirming sends the chosen name down to
     * {@link UIFilmPanel#advancedCopyTo}, which performs the actual deep
     * copy + shift.
     */
    private void openAdvancedCopyPrompt()
    {
        UIFilmPanel filmPanel = (UIFilmPanel) this.panel;
        Film current = filmPanel.getData();

        if (current == null)
        {
            return;
        }

        String sourceId = current.getId();

        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(
            UIKeys.FILM_ADVANCED_COPY_TITLE,
            UIKeys.FILM_ADVANCED_COPY_DESCRIPTION,
            (str) -> filmPanel.advancedCopyTo(sourceId, this.namesList.getPath(str).toString())
        );

        if (sourceId != null && !sourceId.isEmpty())
        {
            panel.text.setText(new DataPath(sourceId).getLast());
        }

        panel.text.filename();

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void openDuplicateCurrentFilmPrompt()
    {
        UIFilmPanel filmPanel = (UIFilmPanel) this.panel;
        DataPath current = this.namesList.getCurrentFirst();
        String sourceId = this.getSourceFilmId(filmPanel, current);

        if (sourceId == null)
        {
            return;
        }

        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(
            UIKeys.GENERAL_DUPE,
            UIKeys.PANELS_MODALS_DUPE,
            (str) -> filmPanel.dupeFilmTo(sourceId, this.namesList.getPath(str).toString())
        );

        if (this.isFilmFile(current))
        {
            panel.text.setText(current.getLast());
        }
        else if (filmPanel.getData().getId() != null)
        {
            panel.text.setText(new DataPath(filmPanel.getData().getId()).getLast());
        }

        panel.text.filename();

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private boolean isFilmFile(DataPath path)
    {
        return path != null && !path.folder && !"..".equals(path.getLast());
    }

    private String getSourceFilmId(UIFilmPanel filmPanel, DataPath selected)
    {
        if (this.isFilmFile(selected))
        {
            return selected.toString();
        }

        Film data = filmPanel.getData();

        return data == null ? null : data.getId();
    }

    @Override
    protected void onDuplicateData(Film data)
    {
        if (data != null)
        {
            data.stampCreationTimeNow();
        }
    }
}
