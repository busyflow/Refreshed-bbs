package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;

public class UIFilmProductionNotesOverlayPanel extends UIOverlayPanel
{
    private static final String NOTES_MARKER = "[BBS Production Import";

    public UITextarea<TextLine> notes;

    public UIFilmProductionNotesOverlayPanel(Film film)
    {
        super(IKey.constant("BBS Production Notes"));

        this.notes = new UITextarea<>(null);
        this.notes.setText(this.extractNotes(film));
        this.notes.background().wrap(true).padding(8);
        this.notes.relative(this.content).xy(6, 6).w(1F, -12).h(1F, -12);

        this.content.add(this.notes);
    }

    private String extractNotes(Film film)
    {
        String description = film == null ? "" : film.description.get();

        if (description == null || description.isBlank())
        {
            return "No BBS Production notes are saved on this film yet.";
        }

        int marker = description.lastIndexOf(NOTES_MARKER);

        if (marker >= 0)
        {
            return description.substring(marker).trim();
        }

        return description.trim();
    }
}
