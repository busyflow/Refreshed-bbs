package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.background.UIBackdropBlur;
import mchorse.bbs_mod.ui.framework.background.UIOrbBackground;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.resources.Link;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Quick-add camera clip palette — a centered, searchable, no-scroll grid of
 * every camera clip type, dropping the chosen clip straight on the playhead.
 * Ported from the {@code bbs-camera-clip-palette.html} concept; opens with a
 * frosted focus backdrop and is fully theme-aware (midnight / abyss / daylight)
 * via {@link UIOrbBackground} + {@link BBSSettings#themedColor}.
 */
public class UIClipPalette extends UIOverlayPanel
{
    public static final int W = 544;
    public static final int H = 486;

    private static final int PAD = 12;
    private static final int COLS = 7;
    private static final int TILE_H = 44;
    private static final int GRID_TOP = 104;
    private static final int DETAIL_Y = H - 66;
    private static final int FOOTER_Y = H - 24;

    /** Recently used clip ids — static so the pinned row persists between opens. */
    private static final List<String> RECENTS = new ArrayList<>(List.of("keyframe", "speed", "zoom", "focus", "whip"));

    private final UIClips clips;
    private final UITextbox search;

    private String cat = "all";
    private int sel = 0;
    private boolean focusedOnce;

    public UIClipPalette(UIClips clips)
    {
        super(IKey.raw(""));

        this.clips = clips;

        /* Strip the default panel chrome (title bar + close sidebar); we draw
         * our own header with a search field and a close glyph. */
        this.title.setVisible(false);
        this.title.relative(this).xy(0, 0).wh(0, 0);
        this.icons.setVisible(false);
        this.icons.relative(this).xy(0, 0).wh(0, 0);
        this.content.relative(this).xy(0, 0).w(1F).h(1F);

        this.search = new UITextbox(120, (s) -> this.sel = 0);
        this.search.textbox.setPlaceholder(UIKeys.CAMERA_TIMELINE_PALETTE_SEARCH);
        this.search.relative(this.content).x(PAD).y(8).w(W - 210).h(20);

        this.content.add(this.search);
        this.noCulling();
    }

    /** Open the palette centered, with a frosted focus backdrop. */
    public static void open(UIContext context, UIClips clips)
    {
        UIClipPalette palette = new UIClipPalette(clips);
        UIOverlay overlay = UIOverlay.addOverlay(context, palette, W, H);

        /* Strong frosted dim so the editor reads as out-of-focus behind the
         * palette (the mod has no gaussian blur — this is its fake-glass dim).
         * ~80% keeps the editor faintly visible rather than going to black. */
        overlay.background(0xcc0a0713);
    }

    /* ------------------------------------------------------------------ *
     * Data
     * ------------------------------------------------------------------ */

    private static final class Def
    {
        final String id;
        final IKey name;
        final String cat;
        final int color;
        final IKey desc;
        final String key;
        final boolean isNew;
        final Icon icon;

        Def(String id, String name, String cat, int color, String desc, String key, boolean isNew, Icon icon)
        {
            this.id = id;
            this.name = IKey.raw(name);
            this.cat = cat;
            this.color = color;
            this.desc = IKey.raw(desc);
            this.key = key;
            this.isNew = isNew;
            this.icon = icon;
        }
    }

    private static final List<Def> CLIPS = new ArrayList<>();
    private static final String[][] CATS = {
        {"all", "All"}, {"motion", "Motion"}, {"aim", "Aim"}, {"fx", "Effects"},
        {"time", "Time"}, {"look", "Look"}, {"trans", "Transitions"}, {"util", "Utility"}
    };

    /**
     * Bespoke glyph atlas baked from the HTML concept's SVG icons (white on
     * transparent, tinted per-clip by the palette). 256x192, 8 cols x 6 rows of
     * 32px cells; the order matches the generator (gen-clip-icons.html).
     */
    private static final Link CLIP_ATLAS = Link.assets("textures/clip_icons.png");
    private static final Map<String, Icon> GLYPHS = new HashMap<>();

    static
    {
        String[] order = {
            "idle", "dolly", "path", "keyframe", "translate", "orbit", "crane", "push",
            "reveal", "boom", "truck", "drift", "drone", "look", "angle", "drag",
            "follow", "dutch", "autoframe", "shake", "dolly_zoom", "whip", "handheld", "impact",
            "zoom", "remapper", "speed", "focus", "grade", "vignette", "bloom", "bars",
            "mblur", "aberration", "grain", "flare", "fog", "tiltshift", "fade", "dissolve",
            "flashcut", "curve", "math", "audio", "subtitle", "tracker"
        };

        for (int i = 0; i < order.length; i++)
        {
            int col = i % 8;
            int row = i / 8;

            GLYPHS.put(order[i], new Icon(CLIP_ATLAS, "clip_" + order[i], col * 32, row * 32, 32, 32, 256, 192));
        }
    }

    static
    {
        d("idle", "Idle", "motion", 0x159e64, "Hold a fixed camera framing", "", false, Icons.FRUSTUM);
        d("dolly", "Dolly", "motion", 0xffa500, "Linear move between two points", "", false, Icons.PLANE);
        d("path", "Path", "motion", 0x6820ad, "Follow a smooth spline path", "", false, Icons.GALLERY);
        d("keyframe", "Keyframe", "motion", 0xde2e9f, "Full keyframe curves - pos, rot, fov", "", false, Icons.CURVES);
        d("translate", "Translate", "motion", 0x4ba03e, "Offset the camera by a vector", "", false, Icons.UPLOAD);
        d("orbit", "Orbit", "motion", 0xd82253, "Orbit around a center point", "", false, Icons.GLOBE);
        d("crane", "Crane", "motion", 0xff7a3c, "Jib arc - sweep up/down over the scene", "", true, Icons.MOVE_UP);
        d("push", "Push-in", "motion", 0xff4d6d, "Eased dolly toward the subject", "", true, Icons.IN);
        d("reveal", "Reveal", "motion", 0xffd24d, "Arc + rise that reveals the subject", "", true, Icons.VISIBLE);
        d("boom", "Boom", "motion", 0xff9a3c, "Pure vertical pedestal lift", "", true, Icons.ARROW_UP);
        d("truck", "Truck", "motion", 0xffb14d, "Lateral parallax slide", "", true, Icons.ARROW_RIGHT);
        d("drift", "Drift", "motion", 0x7bd96b, "Subtle living drift on a held shot", "", true, Icons.CURVES);
        d("drone", "Drone", "motion", 0x54c1ff, "Automated banking flythrough", "", true, Icons.HELICOPTER);
        d("look", "Look", "aim", 0x197fff, "Aim at a point or entity", "", false, Icons.VISIBLE);
        d("angle", "Angle", "aim", 0xd77a0a, "Rotate - yaw / pitch / roll / fov", "", false, Icons.ARC);
        d("drag", "Drag", "aim", 0x4baff7, "Smoothly drag toward a target", "", false, Icons.ALL_DIRECTIONS);
        d("follow", "Follow", "aim", 0x36c1ff, "Steadicam lag-follow a moving subject", "", true, Icons.LOOKING);
        d("dutch", "Dutch tilt", "aim", 0x9b8cff, "Dramatic canted roll", "", true, Icons.REVERSE);
        d("autoframe", "Auto-frame", "aim", 0x5ad0e0, "Keep the subject composed in frame", "", true, Icons.FRUSTUM);
        d("shake", "Shake", "fx", 0x19b873, "Continuous procedural camera shake", "", false, Icons.EXCHANGE);
        d("dolly_zoom", "Dolly zoom", "fx", 0x7d56c9, "Vertigo - FOV out as you push in", "", false, Icons.FILTER);
        d("whip", "Whip pan", "fx", 0xe8476b, "Fast blurred pan for snap cuts", "", true, Icons.FORWARD);
        d("handheld", "Handheld", "fx", 0x43b59a, "Organic low-freq sway + breathing", "", true, Icons.ALL_DIRECTIONS);
        d("impact", "Impact", "fx", 0xff5a36, "One-shot decaying shake on a hit", "", true, Icons.SHARD);
        d("zoom", "Zoom punch", "fx", 0xff3d8a, "Snap FOV punch on a beat", "", true, Icons.SEARCH);
        d("remapper", "Remapper", "time", 0x9590a6, "Remap / retime another clip", "", false, Icons.REFRESH);
        d("speed", "Speed ramp", "time", 0x5ad0e0, "Slow-mo to fast, eased time ramp", "", true, Icons.SHIFT_FORWARD);
        d("focus", "Focus", "look", 0x8fd6ff, "Rack focus + depth-of-field bokeh", "", true, Icons.SPHERE);
        d("grade", "Color grade", "look", 0xff9e57, "Exposure, contrast, temp, LUT", "", true, Icons.MATERIAL);
        d("vignette", "Vignette", "look", 0xb07ad8, "Darken edges for cinematic framing", "", true, Icons.GALLERY);
        d("bloom", "Bloom", "look", 0xffe27a, "Light bloom / glow on highlights", "", true, Icons.SPRAY);
        d("bars", "Letterbox", "look", 0xcfd6e6, "Animated 2.39:1 cinematic bars", "", true, Icons.LAYOUT);
        d("mblur", "Motion blur", "look", 0x9aa6c2, "Shutter motion blur on fast moves", "", true, Icons.LINE);
        d("aberration", "Lens", "look", 0x7ad8c0, "Chromatic aberration + flare", "", true, Icons.OUTLINE);
        d("grain", "Film grain", "look", 0xc9b58f, "Cinematic film grain texture", "", true, Icons.PARTICLE);
        d("flare", "Lens flare", "look", 0xffd76b, "Anamorphic light flare streaks", "", true, Icons.FAVORITE);
        d("fog", "Atmosphere", "look", 0x9fb8d8, "Fog / haze for depth", "", true, Icons.BLOCK);
        d("tiltshift", "Tilt-shift", "look", 0xb59ad8, "Miniature / fake-model blur", "", true, Icons.FILTER);
        d("fade", "Fade", "trans", 0xcfd6e6, "Fade to / from a colour", "", true, Icons.INVISIBLE);
        d("dissolve", "Dissolve", "trans", 0xa0d8c0, "Cross-dissolve between shots", "", true, Icons.EXCHANGE);
        d("flashcut", "Flash cut", "trans", 0xffe27a, "White flash transition", "", true, Icons.EXCLAMATION);
        d("curve", "Curve", "util", 0xff1493, "A single animated value curve", "", false, Icons.ARC);
        d("math", "Math", "util", 0x9a6ad8, "Drive values with an expression", "", false, Icons.GRAPH);
        d("audio", "Audio", "util", 0xffc825, "Attach an audio track", "", false, Icons.SOUND);
        d("subtitle", "Subtitle", "util", 0x9aa0b5, "Show a subtitle / caption", "", false, Icons.FONT);
        d("tracker", "Tracker", "util", 0xcfd6e6, "Track an entity's position", "", false, Icons.LOOKING);
    }

    private static void d(String id, String name, String cat, int color, String desc, String key, boolean isNew, Icon icon)
    {
        CLIPS.add(new Def(id, name, cat, color, desc, key, isNew, icon));
    }

    private List<Def> filtered()
    {
        String q = this.query();
        List<Def> out = new ArrayList<>();

        for (Def def : CLIPS)
        {
            if (!this.cat.equals("all") && !def.cat.equals(this.cat)) continue;
            if (!q.isEmpty() && !def.id.contains(q) && !def.name.get().toLowerCase().contains(q) && !def.desc.get().toLowerCase().contains(q)) continue;
            out.add(def);
        }

        return out;
    }

    private String query()
    {
        return this.search.textbox.getText().toLowerCase().trim();
    }

    private Def byId(String id)
    {
        for (Def def : CLIPS) if (def.id.equals(id)) return def;
        return null;
    }

    private boolean exists(Def def)
    {
        return this.clips.getFactory().getKeys().contains(Link.bbs(def.id));
    }

    private int colorOf(Def def)
    {
        if (this.exists(def))
        {
            ClipFactoryData data = this.clips.getFactory().getData(Link.bbs(def.id));
            if (data != null) return data.color;
        }

        return def.color;
    }

    private Icon iconOf(Def def)
    {
        /* Prefer the bespoke HTML glyph; fall back to the mapped mod icon. */
        Icon glyph = GLYPHS.get(def.id);

        return glyph != null ? glyph : def.icon;
    }

    private void add(Def def)
    {
        boolean ok = this.clips.addClipAtPlayhead(Link.bbs(def.id));

        if (ok)
        {
            RECENTS.remove(def.id);
            RECENTS.add(0, def.id);
            while (RECENTS.size() > 6) RECENTS.remove(RECENTS.size() - 1);
            this.close();
        }
        else
        {
            this.getContext().notifyError(UIKeys.CAMERA_TIMELINE_PALETTE_SOON.format(def.name.get()));
        }
    }

    /* ------------------------------------------------------------------ *
     * Layout helpers (shared by render + hit-testing)
     * ------------------------------------------------------------------ */

    private int tileW()
    {
        return (W - PAD * 2) / COLS;
    }

    private int[] tileRect(int i)
    {
        int tw = this.tileW();
        int col = i % COLS;
        int row = i / COLS;

        return new int[] {this.area.x + PAD + col * tw, this.area.y + GRID_TOP + row * TILE_H, tw, TILE_H};
    }

    private int closeX()
    {
        return this.area.ex() - 30;
    }

    /* ------------------------------------------------------------------ *
     * Input
     * ------------------------------------------------------------------ */

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        int mx = context.mouseX;
        int my = context.mouseY;

        /* close glyph */
        if (mx >= this.closeX() && mx <= this.closeX() + 22 && my >= this.area.y + 8 && my <= this.area.y + 30)
        {
            this.close();
            return true;
        }

        /* category chips */
        int cx = this.area.x + PAD;
        int cy = this.area.y + 74;
        FontRenderer font = context.batcher.getFont();

        for (String[] c : CATS)
        {
            int w = font.getWidth(c[1]) + 18;

            if (mx >= cx && mx <= cx + w && my >= cy && my <= cy + 20)
            {
                this.cat = c[0];
                this.sel = 0;
                return true;
            }

            cx += w + 6;
        }

        /* pinned pills */
        int px = this.area.x + 96;
        int py = this.area.y + 42;

        for (String id : RECENTS)
        {
            Def def = this.byId(id);
            if (def == null) continue;

            int w = font.getWidth(def.name.get()) + 34;

            if (mx >= px && mx <= px + w && my >= py && my <= py + 22)
            {
                this.add(def);
                return true;
            }

            px += w + 7;
        }

        /* tiles */
        List<Def> list = this.filtered();

        for (int i = 0; i < list.size(); i++)
        {
            int[] r = this.tileRect(i);

            if (mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3])
            {
                this.add(list.get(i));
                return true;
            }
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        List<Def> list = this.filtered();
        int n = list.size();

        if (context.isPressed(GLFW.GLFW_KEY_ENTER) || context.isPressed(GLFW.GLFW_KEY_KP_ENTER))
        {
            if (this.sel >= 0 && this.sel < n)
            {
                this.add(list.get(this.sel));
                return true;
            }
        }
        else if (context.isPressed(GLFW.GLFW_KEY_DOWN))
        {
            this.sel = Math.min(n - 1, this.sel + COLS);
            return true;
        }
        else if (context.isPressed(GLFW.GLFW_KEY_UP))
        {
            this.sel = Math.max(0, this.sel - COLS);
            return true;
        }

        return super.subKeyPressed(context);
    }

    /* ------------------------------------------------------------------ *
     * Render
     * ------------------------------------------------------------------ */

    @Override
    protected void renderBackground(UIContext context)
    {
        Batcher2D b = context.batcher;
        int radius = 14;

        UIBackdropBlur.renderPanel(context, this.area.x, this.area.y, this.area.w, this.area.h, radius);

        /* frosted theme-tinted panel + subtle outline */
        Batcher2D.pushBackdropBypass();
        try
        {
            b.roundBox(this.area.x, this.area.y, this.area.w, this.area.h, UIOrbBackground.getPanelTint(0xe6), radius);
            b.gradientRoundBox(this.area.x, this.area.y, this.area.w, this.area.h, 0x12ffffff, 0x00ffffff, radius);
        }
        finally
        {
            Batcher2D.popBackdropBypass();
        }

        b.roundOutline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.16F)), 1, radius);
    }

    @Override
    public void render(UIContext context)
    {
        if (!this.focusedOnce)
        {
            this.focusedOnce = true;
            context.focus(this.search);
        }

        super.render(context);

        Batcher2D b = context.batcher;
        FontRenderer font = b.getFont();
        int x0 = this.area.x;
        int y0 = this.area.y;
        int accent = Colors.A100 | UIOrbBackground.getAccent();
        int hair = BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.10F));
        int tx = BBSSettings.themedColor(Colors.WHITE);
        int tx2 = BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.55F));
        int tx3 = BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.36F));

        /* header: "adds at frame N" + close glyph + divider */
        String at = UIKeys.CAMERA_TIMELINE_PALETTE_ADDS_AT.format(this.clips.getPlayhead()).get();
        b.text(at, this.closeX() - 8 - font.getWidth(at), y0 + 13, tx3);

        boolean closeHover = context.mouseX >= this.closeX() && context.mouseX <= this.closeX() + 22 && context.mouseY >= y0 + 8 && context.mouseY <= y0 + 30;
        b.icon(Icons.CLOSE, closeHover ? tx : tx2, this.closeX() + 11, y0 + 19, 0.5F, 0.5F);
        b.box(x0 + PAD, y0 + 36, this.area.ex() - PAD, y0 + 37, hair);

        /* pinned row */
        b.text(UIKeys.CAMERA_TIMELINE_PALETTE_PINNED.get(), x0 + PAD, y0 + 47, accent);
        int px = x0 + 96;
        int py = y0 + 42;

        for (String id : RECENTS)
        {
            Def def = this.byId(id);
            if (def == null) continue;

            int w = font.getWidth(def.name.get()) + 34;
            boolean hov = context.mouseX >= px && context.mouseX <= px + w && context.mouseY >= py && context.mouseY <= py + 22;

            b.roundBox(px, py, w, 22, UIOrbBackground.getInputFill(), 11);
            b.roundOutline(px, py, px + w, py + 22, hov ? accent : hair, 1, 11);
            this.iconChip(b, px + 4, py + 4, 14, this.colorOf(def), this.iconOf(def));
            b.text(def.name.get(), px + 23, py + 7, hov ? tx : tx2);

            px += w + 7;
        }

        b.box(x0 + PAD, y0 + 70, this.area.ex() - PAD, y0 + 71, hair);

        /* category chips */
        int cx = x0 + PAD;
        int cy = y0 + 74;

        for (String[] c : CATS)
        {
            int w = font.getWidth(c[1]) + 18;
            boolean on = this.cat.equals(c[0]);
            boolean hov = context.mouseX >= cx && context.mouseX <= cx + w && context.mouseY >= cy && context.mouseY <= cy + 20;

            if (on) b.roundBox(cx, cy, w, 20, accent, 8);
            else b.roundOutline(cx, cy, cx + w, cy + 20, hair, 1, 8);

            int newCount = this.newCount(c[0]);
            b.text(c[1], cx + 9, cy + 6, on ? (Colors.A100 | 0xffffff) : (hov ? tx : tx2));

            if (newCount > 0 && !on)
            {
                /* tiny new-count dot to the right of the chip label */
                b.circle(cx + w - 4, cy + 5, 2.5F, accent);
            }

            cx += w + 6;
        }

        /* tile grid */
        List<Def> list = this.filtered();
        if (this.sel >= list.size()) this.sel = list.size() - 1;
        if (this.sel < 0) this.sel = 0;

        for (int i = 0; i < list.size(); i++)
        {
            Def def = list.get(i);
            int[] r = this.tileRect(i);
            boolean hov = context.mouseX >= r[0] && context.mouseX <= r[0] + r[2] && context.mouseY >= r[1] && context.mouseY <= r[1] + r[3];

            if (hov) this.sel = i;
            boolean on = i == this.sel;

            if (on)
            {
                b.roundBox(r[0] + 2, r[1] + 2, r[2] - 4, r[3] - 2, Colors.setA(UIOrbBackground.getAccent(), 0.16F), 9);
                b.roundOutline(r[0] + 2, r[1] + 2, r[0] + r[2] - 2, r[1] + r[3], accent, 1, 9);
            }

            int chip = (r[0] + r[2] / 2) - 14;
            this.iconChip(b, chip, r[1] + 6, 28, this.colorOf(def), this.iconOf(def));

            String nm = font.limitToWidth(def.name.get(), r[2] - 6);
            b.text(nm, r[0] + r[2] / 2 - font.getWidth(nm) / 2, r[1] + 36, on ? tx : tx2);

            if (def.isNew)
            {
                b.text("•", r[0] + r[2] - 9, r[1] + 5, accent);
            }
        }

        /* detail strip */
        Def cur = (this.sel >= 0 && this.sel < list.size()) ? list.get(this.sel) : null;

        if (cur != null)
        {
            int dy = y0 + DETAIL_Y;

            Batcher2D.pushBackdropBypass();
            try { b.roundBox(x0 + PAD, dy, this.area.w - PAD * 2, 34, UIOrbBackground.getInputFill(), 10); }
            finally { Batcher2D.popBackdropBypass(); }
            b.roundOutline(x0 + PAD, dy, this.area.ex() - PAD, dy + 34, hair, 1, 10);

            this.iconChip(b, x0 + PAD + 6, dy + 5, 24, this.colorOf(cur), this.iconOf(cur));
            b.text(cur.name.get(), x0 + PAD + 38, dy + 7, tx);
            String desc = font.limitToWidth(cur.desc.get(), this.area.w - 230);
            b.text(desc, x0 + PAD + 38, dy + 20, tx3);

            String go = UIKeys.CAMERA_TIMELINE_PALETTE_ADD.format(this.clips.getPlayhead()).get();
            b.text(go, this.area.ex() - PAD - 10 - font.getWidth(go), dy + 13, accent);
        }

        /* footer hints */
        int fy = y0 + FOOTER_Y;
        b.box(x0 + PAD, fy - 8, this.area.ex() - PAD, fy - 7, hair);
        b.text(UIKeys.CAMERA_TIMELINE_PALETTE_HINTS.get(), x0 + PAD, fy, tx3);
    }

    private int newCount(String cat)
    {
        int n = 0;
        for (Def def : CLIPS) if ((cat.equals("all") || def.cat.equals(cat)) && def.isNew) n++;
        return n;
    }

    /** A rounded colour chip with the clip icon centered inside it. */
    private void iconChip(Batcher2D b, int x, int y, int size, int color, Icon icon)
    {
        b.roundBox(x, y, size, size, Colors.A100 | color, Math.max(4, size / 3));
        b.roundOutline(x, y, x + size, y + size, 0x33ffffff, 1, Math.max(4, size / 3));

        if (icon != null)
        {
            /* Half the glyph's native size (the requested 50% shrink), but never
             * wider than the chip itself — and centered inside it. */
            float gw = Math.min(icon.w * 0.5F, size - 4);
            float gh = Math.min(icon.h * 0.5F, size - 4);

            b.iconScaled(icon, Colors.A100 | 0xffffff, x + (size - gw) / 2F, y + (size - gh) / 2F, gw, gh);
        }
    }
}
