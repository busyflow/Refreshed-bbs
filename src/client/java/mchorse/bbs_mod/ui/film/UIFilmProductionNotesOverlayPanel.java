package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class UIFilmProductionNotesOverlayPanel extends UIOverlayPanel
{
    private static final String NOTES_MARKER = "[BBS Production Import";
    private static final Pattern SECTION_PATTERN = Pattern.compile("^==\\s*(.+?)\\s*==$");

    public UITextarea<TextLine> notes;
    public UIElement tabs;
    public UIButton summary;
    public UIButton script;
    public UIButton extra;
    public UIButton players;
    public UIButton images;

    private final Map<String, String> sections;
    private String activeSection = "SUMMARY";

    public UIFilmProductionNotesOverlayPanel(Film film)
    {
        super(IKey.constant("BBS Production Notes"));

        this.sections = this.parseSections(this.extractNotes(film));
        this.summary = this.tab("Summary", "SUMMARY", 62);
        this.script = this.tab("Script", "SCRIPT", 56);
        this.extra = this.tab("Extra", "EXTRA NOTES", 58);
        this.players = this.tab("Players", "PLAYERS", 62);
        this.images = this.tab("Images", "IMAGES", 58);
        this.tabs = UI.row(4, this.summary, this.script, this.extra, this.players, this.images);
        this.tabs.relative(this.content).xy(6, 6).w(1F, -12).h(20);

        this.notes = new UITextarea<>(null);
        this.notes.background().wrap(true).padding(8);
        this.notes.relative(this.content).xy(6, 32).w(1F, -12).h(1F, -38);

        this.content.add(this.tabs, this.notes);
        this.selectSection(this.sections.containsKey("SCRIPT") ? "SCRIPT" : "SUMMARY");
    }

    private UIButton tab(String label, String section, int width)
    {
        UIButton button = new UIButton(IKey.constant(label), (b) -> this.selectSection(section));

        button.w(width);

        return button;
    }

    private void selectSection(String section)
    {
        this.activeSection = this.sections.containsKey(section) ? section : "SUMMARY";
        this.notes.setText(this.sections.getOrDefault(this.activeSection, this.emptyText(this.activeSection)));
        this.updateTabColors();
    }

    private void updateTabColors()
    {
        this.colorTab(this.summary, "SUMMARY");
        this.colorTab(this.script, "SCRIPT");
        this.colorTab(this.extra, "EXTRA NOTES");
        this.colorTab(this.players, "PLAYERS");
        this.colorTab(this.images, "IMAGES");
    }

    private void colorTab(UIButton button, String section)
    {
        button.textColor(section.equals(this.activeSection) ? Colors.HIGHLIGHT : Colors.LIGHTEST_GRAY, true);
    }

    private String extractNotes(Film film)
    {
        String description = film == null ? "" : film.description.get();

        if (description == null || description.isBlank())
        {
            return "";
        }

        int marker = description.lastIndexOf(NOTES_MARKER);

        if (marker >= 0)
        {
            return description.substring(marker).trim();
        }

        return description.trim();
    }

    private Map<String, String> parseSections(String raw)
    {
        if (raw == null || raw.isBlank())
        {
            return this.defaultSections();
        }

        Map<String, StringBuilder> builders = this.defaultBuilders();
        String current = "SUMMARY";
        boolean foundSections = false;

        for (String line : raw.split("\\R"))
        {
            Matcher matcher = SECTION_PATTERN.matcher(line.trim());

            if (matcher.matches())
            {
                current = this.canonicalSection(matcher.group(1));
                builders.computeIfAbsent(current, (key) -> new StringBuilder());
                foundSections = true;

                continue;
            }

            builders.computeIfAbsent(current, (key) -> new StringBuilder()).append(line).append('\n');
        }

        return foundSections ? this.finishSections(builders) : this.parseLegacySections(raw);
    }

    private Map<String, String> parseLegacySections(String raw)
    {
        Map<String, StringBuilder> builders = this.defaultBuilders();
        String current = "SUMMARY";

        for (String line : raw.split("\\R"))
        {
            String trimmed = line.trim();

            if (trimmed.equalsIgnoreCase("Script:"))
            {
                current = "SCRIPT";
                continue;
            }

            if (current.equals("SCRIPT") && !line.startsWith("  "))
            {
                current = "SUMMARY";
            }

            if (this.isPlayerLine(trimmed))
            {
                builders.get("PLAYERS").append(trimmed).append('\n');
            }
            else if (this.isExtraLine(trimmed))
            {
                builders.get("EXTRA NOTES").append(trimmed).append('\n');
            }
            else
            {
                builders.get(current).append(current.equals("SCRIPT") ? trimmed : line).append('\n');
            }
        }

        return this.finishSections(builders);
    }

    private Map<String, StringBuilder> defaultBuilders()
    {
        Map<String, StringBuilder> builders = new LinkedHashMap<>();

        builders.put("SUMMARY", new StringBuilder());
        builders.put("SCRIPT", new StringBuilder());
        builders.put("EXTRA NOTES", new StringBuilder());
        builders.put("PLAYERS", new StringBuilder());
        builders.put("IMAGES", new StringBuilder());

        return builders;
    }

    private Map<String, String> defaultSections()
    {
        Map<String, String> sections = new LinkedHashMap<>();

        sections.put("SUMMARY", "No BBS Production notes are saved on this film yet.");
        sections.put("SCRIPT", this.emptyText("SCRIPT"));
        sections.put("EXTRA NOTES", this.emptyText("EXTRA NOTES"));
        sections.put("PLAYERS", this.emptyText("PLAYERS"));
        sections.put("IMAGES", this.emptyText("IMAGES"));

        return sections;
    }

    private Map<String, String> finishSections(Map<String, StringBuilder> builders)
    {
        Map<String, String> output = new LinkedHashMap<>();

        for (Map.Entry<String, StringBuilder> entry : builders.entrySet())
        {
            String key = entry.getKey();
            String text = entry.getValue().toString().trim();

            output.put(key, text.isBlank() ? this.emptyText(key) : text);
        }

        return output;
    }

    private String canonicalSection(String value)
    {
        String section = value == null ? "" : value.trim().toUpperCase();

        if (section.startsWith("SCRIPT")) return "SCRIPT";
        if (section.startsWith("EXTRA")) return "EXTRA NOTES";
        if (section.startsWith("PLAYER")) return "PLAYERS";
        if (section.startsWith("IMAGE")) return "IMAGES";

        return "SUMMARY";
    }

    private boolean isPlayerLine(String line)
    {
        return line.startsWith("Characters:")
            || line.startsWith("Replay group:")
            || line.startsWith("Generated replays:")
            || line.startsWith("Scene characters:")
            || line.startsWith("Manual/background");
    }

    private boolean isExtraLine(String line)
    {
        return line.startsWith("Animator:")
            || line.startsWith("Editor:")
            || line.startsWith("Inventory:")
            || line.startsWith("Armor:")
            || line.startsWith("Skin:")
            || line.startsWith("HP:")
            || line.startsWith("EXP:")
            || line.startsWith("Camera:")
            || line.startsWith("World note:")
            || line.startsWith("Reminder:")
            || line.startsWith("Other:")
            || line.startsWith("Camera clip:")
            || line.startsWith("Coordinates:");
    }

    private String emptyText(String section)
    {
        if (section.equals("SCRIPT")) return "No dialogue lines were saved for this scene.";
        if (section.equals("EXTRA NOTES")) return "No extra setup notes were saved for this scene.";
        if (section.equals("PLAYERS")) return "No player or replay notes were saved for this scene.";
        if (section.equals("IMAGES")) return "No script/reference images were matched for this scene.";

        return "No BBS Production notes are saved on this film yet.";
    }
}
