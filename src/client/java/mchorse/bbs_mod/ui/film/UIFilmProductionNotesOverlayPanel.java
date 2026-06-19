package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.resources.Pixels;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.opengl.GL11;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class UIFilmProductionNotesOverlayPanel extends UIOverlayPanel
{
    private static final String NOTES_MARKER = "[BBS Production Import";
    private static final Pattern SECTION_PATTERN = Pattern.compile("^==\\s*(.+?)\\s*==$");
    private static final Pattern IMPORT_IMAGE_PATTERN = Pattern.compile("^\\s*import pack:\\s*(.+?)\\s*$");

    public UITextarea<TextLine> notes;
    public ProductionImagePreview imagePreview;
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

        this.imagePreview = new ProductionImagePreview();
        this.imagePreview.relative(this.content).xy(6, 32).w(1F, -12).h(1F, -38);
        this.imagePreview.setVisible(false);

        this.content.add(this.tabs, this.notes, this.imagePreview);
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
        String text = this.sections.getOrDefault(this.activeSection, this.emptyText(this.activeSection));
        boolean previewImages = this.activeSection.equals("IMAGES") && this.imagePreview.setNotes(text);

        this.notes.setVisible(!previewImages);
        this.imagePreview.setVisible(previewImages);

        if (!previewImages)
        {
            this.notes.setText(text);
        }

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

    private static class ProductionImagePreview extends UIElement
    {
        private final Map<Path, Texture> textures = new LinkedHashMap<>();
        private List<ImageReference> references = List.of();
        private String rawText = "";

        public boolean setNotes(String text)
        {
            this.rawText = text == null ? "" : text.trim();
            this.references = this.parseReferences(this.rawText);

            return !this.references.isEmpty();
        }

        @Override
        public void render(mchorse.bbs_mod.ui.framework.UIContext context)
        {
            this.area.render(context.batcher, Colors.A50);

            int x = this.area.x + 8;
            int y = this.area.y + 8;
            int w = Math.max(80, this.area.w - 16);
            int bottom = this.area.y + this.area.h - 8;

            context.batcher.text("Script/reference images", x, y, Colors.HIGHLIGHT);
            y += 16;

            for (ImageReference reference : this.references)
            {
                Texture texture = this.texture(reference.path);

                context.batcher.text(reference.name, x, y, Colors.WHITE);
                y += 12;

                if (texture == null || !texture.isValid())
                {
                    y += context.batcher.wallText("Missing image file: " + reference.path, x, y, Colors.LIGHTEST_GRAY, w, 12) + 8;
                }
                else
                {
                    float maxImageW = Math.min(w, 310);
                    float maxImageH = Math.min(Math.max(120, this.area.h - 88), 260);
                    float scale = Math.min(maxImageW / Math.max(1, texture.width), maxImageH / Math.max(1, texture.height));

                    scale = Math.max(1F, Math.min(scale, 3F));

                    int imageW = Math.round(texture.width * scale);
                    int imageH = Math.round(texture.height * scale);

                    context.batcher.box(x - 2, y - 2, x + imageW + 2, y + imageH + 2, Colors.A100);
                    context.batcher.fullTexturedBox(texture, x, y, imageW, imageH);

                    y += imageH + 8;
                }

                y += context.batcher.wallText(reference.displayPath, x, y, Colors.LIGHTEST_GRAY, w, 12) + 12;

                if (y > bottom)
                {
                    break;
                }
            }

            if (this.references.isEmpty())
            {
                context.batcher.wallText(this.rawText, x, y, Colors.LIGHTEST_GRAY, w, 12);
            }

            super.render(context);
        }

        @Override
        protected void onRemove(UIElement parent)
        {
            super.onRemove(parent);

            for (Texture texture : this.textures.values())
            {
                if (texture != null && texture.isValid())
                {
                    texture.delete();
                }
            }

            this.textures.clear();
        }

        private List<ImageReference> parseReferences(String text)
        {
            List<ImageReference> references = new ArrayList<>();
            String currentName = "Reference image";

            for (String line : text.split("\\R"))
            {
                String trimmed = line.trim();

                if (trimmed.startsWith("- "))
                {
                    currentName = trimmed.substring(2).trim();
                }

                Matcher matcher = IMPORT_IMAGE_PATTERN.matcher(trimmed);

                if (matcher.matches())
                {
                    String relativePath = matcher.group(1).trim();
                    Path path = MinecraftClient.getInstance().runDirectory.toPath()
                        .resolve("config")
                        .resolve("bbs-production-studio")
                        .resolve("imports")
                        .resolve(relativePath.replace("/", java.io.File.separator))
                        .normalize();

                    references.add(new ImageReference(currentName, relativePath, path));
                }
            }

            return references;
        }

        private Texture texture(Path path)
        {
            if (path == null || !Files.exists(path))
            {
                return null;
            }

            Texture cached = this.textures.get(path);

            if (cached != null)
            {
                return cached;
            }

            try (InputStream stream = Files.newInputStream(path))
            {
                Texture texture = Texture.textureFromPixels(Pixels.fromPNGStream(stream), GL11.GL_NEAREST);

                this.textures.put(path, texture);

                return texture;
            }
            catch (Exception e)
            {
                return null;
            }
        }
    }

    private record ImageReference(String name, String displayPath, Path path)
    {}
}
