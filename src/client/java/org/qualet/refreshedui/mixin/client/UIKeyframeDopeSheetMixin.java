package org.qualet.refreshedui.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.items.FoldState;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeDopeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.IKeyframeShapeRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;
import net.minecraft.client.render.BufferBuilder;
import org.joml.Matrix4f;
import org.qualet.refreshedui.RefreshedUiAddon;
import org.qualet.refreshedui.client.batcher.IRoundedBatcher;
import org.qualet.refreshedui.client.ui.RoundedAreas;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Refreshed UI timeline hierarchy styling and default keyframe shapes:
 * - Full section background tint across both label column and dope sheet timeline
 *   spanning the entire dropdown (parent header + all child tracks)
 * - Exact shade colors: Pose (crimson red), Transform (olive green), Appearance (warm orange),
 *   Hotbar (golden yellow), States (blue), Equipment (cyan), Variables (purple)
 * - Thin division ONLY between different dropdowns/sections (no dividers inside the same dropdown)
 * - Single continuous left-edge vertical rounded bar on expanded dropdowns (no thick square header)
 * - Compact rounded pills on collapsed sections
 * - Generous spacing for colored circle dots (●) and text so they never sit behind the line
 * - Soft pastel color-tinted text on un-expanded main dropdown names
 * - Global default hollow diamonds (◇) for all keyframes across forms
 */
@Mixin(UIKeyframeDopeSheet.class)
public abstract class UIKeyframeDopeSheetMixin
{
    @Shadow
    public UIKeyframes keyframes;

    @Shadow
    private FoldState<String> folds;

    @Shadow
    @Final
    private Map<UIKeyframeSheet.Section, Integer> sectionYCache;

    @Shadow
    @Final
    private List<UIKeyframeSheet> sheets;

    @Shadow
    public abstract double getTrackHeight();

    @Shadow
    public abstract int getDopeSheetY();

    @Shadow
    public abstract int getDopeSheetY(UIKeyframeSheet sheet);

    @Shadow
    public abstract int getTrackHeight(UIKeyframeSheet sheet);

    @Shadow
    public abstract boolean isVisible(UIKeyframeSheet sheet);

    @Unique
    private final Map<Integer, UIKeyframeSheet.Section> refreshedui$rowSections = new HashMap<>();

    @Unique
    private final Set<Integer> refreshedui$headerRows = new HashSet<>();

    @Unique
    private final Set<Integer> refreshedui$lastOfSectionRows = new HashSet<>();

    @Unique
    private final List<Integer> refreshedui$sortedY = new ArrayList<>(64);

    @Unique
    private final Map<String, Integer> refreshedui$sectionBottomY = new HashMap<>();

    @Unique
    private static final Map<UIKeyframeSheet.Section, Integer> refreshedui$themeColorCache = new java.util.IdentityHashMap<>();

    @Unique
    private long refreshedui$lastCacheFrame = Long.MIN_VALUE;

    @Unique
    private int refreshedui$lastCacheDopeY = Integer.MIN_VALUE;

    @Unique
    private int refreshedui$lastCacheSectionCount = -1;

    @Unique
    private int refreshedui$lastCacheSheetCount = -1;

    @Unique
    private float[] refreshedui$dotX = new float[64];
    @Unique
    private float[] refreshedui$dotY = new float[64];
    @Unique
    private int[] refreshedui$dotColor = new int[64];
    @Unique
    private int refreshedui$dotCount;

    @Unique
    private void refreshedui$refreshRowCache()
    {
        long frame = mchorse.bbs_mod.forms.renderers.utils.RenderFrame.getFrame();
        int dopeY = this.getDopeSheetY();
        int secCount = this.sectionYCache.size();
        int sheetCount = this.sheets.size();

        if (frame == this.refreshedui$lastCacheFrame
            && dopeY == this.refreshedui$lastCacheDopeY
            && secCount == this.refreshedui$lastCacheSectionCount
            && sheetCount == this.refreshedui$lastCacheSheetCount)
        {
            return;
        }

        this.refreshedui$lastCacheFrame = frame;
        this.refreshedui$lastCacheDopeY = dopeY;
        this.refreshedui$lastCacheSectionCount = secCount;
        this.refreshedui$lastCacheSheetCount = sheetCount;

        this.refreshedui$rowSections.clear();
        this.refreshedui$headerRows.clear();
        this.refreshedui$lastOfSectionRows.clear();
        this.refreshedui$sectionBottomY.clear();
        this.refreshedui$sortedY.clear();

        int trackH = (int) this.getTrackHeight();

        for (Map.Entry<UIKeyframeSheet.Section, Integer> entry : this.sectionYCache.entrySet())
        {
            int y = dopeY + entry.getValue();
            UIKeyframeSheet.Section sec = entry.getKey();
            this.refreshedui$rowSections.put(y, sec);
            this.refreshedui$headerRows.add(y);

            UIKeyframeSheet.Section rootSec = refreshedui$getRootGroupSection(sec);
            if (rootSec != null)
            {
                int bottom = y + trackH;
                String rootId = rootSec.id();
                Integer curBottom = this.refreshedui$sectionBottomY.get(rootId);
                if (curBottom == null || bottom > curBottom)
                {
                    this.refreshedui$sectionBottomY.put(rootId, bottom);
                }
            }
        }

        for (int i = 0; i < sheetCount; i++)
        {
            UIKeyframeSheet sheet = this.sheets.get(i);

            if (this.isVisible(sheet) && sheet.section != null)
            {
                int y = this.getDopeSheetY(sheet);
                this.refreshedui$rowSections.put(y, sheet.section);

                UIKeyframeSheet.Section rootSec = refreshedui$getRootGroupSection(sheet.section);
                if (rootSec != null)
                {
                    int bottom = y + this.getTrackHeight(sheet);
                    String rootId = rootSec.id();
                    Integer curBottom = this.refreshedui$sectionBottomY.get(rootId);
                    if (curBottom == null || bottom > curBottom)
                    {
                        this.refreshedui$sectionBottomY.put(rootId, bottom);
                    }
                }
            }
        }

        // Determine boundaries between different dropdowns (reusing sortedY list)
        this.refreshedui$sortedY.addAll(this.refreshedui$rowSections.keySet());
        Collections.sort(this.refreshedui$sortedY);

        for (int i = 0, n = this.refreshedui$sortedY.size(); i < n; i++)
        {
            int y = this.refreshedui$sortedY.get(i);
            UIKeyframeSheet.Section cur = refreshedui$getRootGroupSection(this.refreshedui$rowSections.get(y));
            UIKeyframeSheet.Section next = (i + 1 < n)
                ? refreshedui$getRootGroupSection(this.refreshedui$rowSections.get(this.refreshedui$sortedY.get(i + 1)))
                : null;

            if (cur != null && (next == null || !cur.id().equals(next.id())))
            {
                this.refreshedui$lastOfSectionRows.add(y);
            }
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void refreshedui$onRenderHead(UIContext context, CallbackInfo ci)
    {
        this.refreshedui$refreshRowCache();
    }

    @Inject(method = "renderLabels", at = @At("HEAD"))
    private void refreshedui$onRenderLabelsHead(UIContext context, CallbackInfo ci)
    {
        this.refreshedui$refreshRowCache();
        this.refreshedui$dotCount = 0;
    }

    @Unique
    private static UIKeyframeSheet.Section refreshedui$getRootGroupSection(UIKeyframeSheet.Section section)
    {
        if (section == null || section.owner())
        {
            return null;
        }

        UIKeyframeSheet.Section cur = section;

        while (cur != null)
        {
            if (cur.owner())
            {
                return null;
            }

            if (cur.parent() == null || cur.parent().owner())
            {
                return cur;
            }

            cur = cur.parent();
        }

        return section;
    }

    @Unique
    private static int refreshedui$getSectionThemeColor(UIKeyframeSheet.Section section)
    {
        if (section == null)
        {
            return 0;
        }

        Integer cached = refreshedui$themeColorCache.get(section);
        if (cached != null)
        {
            return cached;
        }

        String id = section.id() != null ? section.id().toLowerCase() : "";
        String title = section.title() != null && section.title().get() != null ? section.title().get().toLowerCase() : "";
        int result;

        if (id.contains("pose") || title.contains("pose"))
        {
            result = 0xd92638; // Rich Crimson Red
        }
        else if (id.contains("transform") || title.contains("transform"))
        {
            result = 0x22a855; // Rich Emerald Green
        }
        else if (id.contains("look") || id.contains("appearance") || id.contains("material")
            || title.contains("appearance") || title.contains("look"))
        {
            result = 0xd97706; // Warm Orange / Amber
        }
        else if (id.contains("hotbar") || title.contains("hotbar"))
        {
            result = 0xeab308; // Rich Golden Yellow
        }
        else if (id.contains("states") || title.contains("states") || id.contains("velocity"))
        {
            result = 0x2563eb; // Rich Cobalt Blue
        }
        else if (id.contains("equipment") || title.contains("equipment"))
        {
            result = 0x06b6d4; // Rich Cyan / Teal
        }
        else if (id.contains("variables") || title.contains("variables"))
        {
            result = 0x8b5cf6; // Purple
        }
        else if (id.contains("controls") || title.contains("controls"))
        {
            result = 0xa855f7; // Purple
        }
        else if (id.contains("rig") || title.contains("rig"))
        {
            result = 0xfb7185; // Rose
        }
        else
        {
            result = section.color() != 0 ? section.color() : 0x888888;
        }

        if (refreshedui$themeColorCache.size() > 256)
        {
            refreshedui$themeColorCache.clear();
        }

        refreshedui$themeColorCache.put(section, result);
        return result;
    }

    @Unique
    private static int refreshedui$tintTextColor(int color, float strength)
    {
        int r = (color >> 16) & 0xff;
        int g = (color >> 8) & 0xff;
        int b = color & 0xff;

        int tr = (int) (255 * (1F - strength) + r * strength);
        int tg = (int) (255 * (1F - strength) + g * strength);
        int tb = (int) (255 * (1F - strength) + b * strength);

        return Colors.A100 | (tr << 16) | (tg << 8) | tb;
    }

    @Unique
    private static boolean refreshedui$isSectionOrDescendant(UIKeyframeSheet.Section target, UIKeyframeSheet.Section parent)
    {
        if (target == null || parent == null)
        {
            return false;
        }

        for (UIKeyframeSheet.Section s = target; s != null; s = s.parent())
        {
            if (s.equals(parent) || s.id().equals(parent.id()))
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Tint rows within a section across BOTH the label column and the dope sheet timeline.
     * Intercepts at HEAD and cancels the stock surface box when tinted (eliminating 50% overdraw
     * and keeping all rows inside the single unified mask+solid batch).
     */
    @Inject(method = "renderRowBackground", at = @At("HEAD"), cancellable = true)
    private void refreshedui$tintRowBackground(UIContext context, int x, int y, int width, int height, boolean label, CallbackInfo ci)
    {
        UIKeyframeSheet.Section section = this.refreshedui$rowSections.get(y);

        if (section != null)
        {
            UIKeyframeSheet.Section rootSec = refreshedui$getRootGroupSection(section);

            if (rootSec != null)
            {
                int secColor = refreshedui$getSectionThemeColor(rootSec);
                boolean isHeader = this.refreshedui$headerRows.contains(y);
                boolean isLast = this.refreshedui$lastOfSectionRows.contains(y);

                int topY = (isHeader && this.folds != null && !this.folds.isExpanded(section.id())) ? y + 1 : y;
                int botY = isLast ? y + height - 1 : y + height;

                if (label)
                {
                    IRoundedBatcher rb = (IRoundedBatcher) context.batcher;
                    int wash = Colors.setA(secColor, isHeader ? 0.22F : 0.13F);
                    int rowH = botY - topY;
                    int rad = Math.min(3, rowH / 2);

                    // Emit base, rounded wash, and boundary line in the SAME roundedRectMask batch (1 draw call for all 40+ rows!)
                    rb.roundedSolidBox(x, y, width, height, 0xff101115);
                    RoundedAreas.roundedBox(context.batcher, x + 1, topY, Math.max(0, width - 1), rowH, rad, wash);

                    if (isLast)
                    {
                        rb.roundedSolidBox(x, y + height - 1, width, 1, 0xff0a0a0d);
                    }
                }
                else
                {
                    // Dark neutral base + seamless color wash in unified batch
                    context.batcher.box(x, y, x + width, y + height, 0xff101115);
                    context.batcher.box(x, topY, x + width, botY, Colors.setA(secColor, isHeader ? 0.20F : 0.12F));

                    if (isLast)
                    {
                        context.batcher.box(x, y + height - 1, x + width, y + height, 0xff0a0a0d);
                    }
                }

                ci.cancel();
            }
        }
    }

    /**
     * Render continuous left-edge vertical lines on expanded sections and compact rounded pills on collapsed sections.
     * Connected as ONE single smooth rounded bar from top to bottom of the dropdown.
     */
    @Inject(method = "renderLabels", at = @At("TAIL"))
    private void refreshedui$renderSectionLines(UIContext context, CallbackInfo ci)
    {
        Area area = this.keyframes.area;
        int dopeY = this.getDopeSheetY();
        int height = (int) this.getTrackHeight();

        context.batcher.clipBox(area.x, area.y, area.x + this.keyframes.getLabelWidth(), area.ey(), context);

        // Draw all queued track color dots in ONE roundedRectMask batch alongside section bars (zero text/mask interleaving!)
        if (this.refreshedui$dotCount > 0)
        {
            IRoundedBatcher rb = (IRoundedBatcher) context.batcher;

            for (int i = 0; i < this.refreshedui$dotCount; i++)
            {
                float dcx = this.refreshedui$dotX[i];
                float dcy = this.refreshedui$dotY[i];

                rb.roundedBox(dcx - 2.5F, dcy - 2.5F, 5F, 5F, 2.5F, this.refreshedui$dotColor[i]);
            }

            this.refreshedui$dotCount = 0;
        }

        for (Map.Entry<UIKeyframeSheet.Section, Integer> entry : this.sectionYCache.entrySet())
        {
            UIKeyframeSheet.Section section = entry.getKey();
            UIKeyframeSheet.Section rootSec = refreshedui$getRootGroupSection(section);

            // Only the root group section (Pose, Transform, Appearance, etc.) draws the left rounded bar
            if (rootSec == null || !section.id().equals(rootSec.id()))
            {
                continue;
            }

            int sy = dopeY + entry.getValue();

            if (sy + height < area.y || sy > area.ey())
            {
                continue;
            }

            int secColor = refreshedui$getSectionThemeColor(rootSec);
            boolean expanded = this.folds != null && this.folds.isExpanded(section.id());

            if (expanded)
            {
                Integer cachedBottom = this.refreshedui$sectionBottomY.get(rootSec.id());
                int bottomY = cachedBottom != null ? Math.max(sy + height, cachedBottom) : sy + height;
                int blockH = bottomY - sy;

                if (blockH > height)
                {
                    // Continuous solid vertical rounded bar spanning the entire dropdown as ONE single connected piece
                    RoundedAreas.roundedBox(context.batcher, area.x + 1, sy + 2, 3, blockH - 4, 1.5F, Colors.A100 | secColor);
                }
                else
                {
                    RoundedAreas.roundedBox(context.batcher, area.x + 1, sy + 2, 3, height - 4, 1.5F, Colors.A100 | secColor);
                }
            }
            else
            {
                // Compact rounded vertical pill for collapsed section
                RoundedAreas.roundedBox(context.batcher, area.x + 1, sy + 2, 3, height - 4, 1.5F, Colors.A100 | secColor);
            }
        }

        context.batcher.unclip(context);
    }

    /**
     * Softly tint the main dropdown title text with its dropdown color,
     * ALWAYS (both when collapsed and when expanded, like the unreleased version).
     * Child tracks inside the dropdown stay white as usual.
     */
    @WrapOperation(
        method = "renderLabels",
        at = @At(value = "INVOKE", target = "Lmchorse/bbs_mod/ui/framework/elements/utils/Batcher2D;textShadow(Ljava/lang/String;FFI)V")
    )
    private void refreshedui$renderSectionHeaderTitle(Batcher2D batcher, String title, float x, float y, int color, Operation<Void> original)
    {
        float shiftedX = x + 3F; // Clean padding after the left vertical line/pill
        int textColor = color;

        int height = (int) this.getTrackHeight();
        UIKeyframeSheet.Section section = null;

        for (int sy : this.refreshedui$headerRows)
        {
            if ((int) y >= sy - 2 && (int) y < sy + height)
            {
                section = this.refreshedui$rowSections.get(sy);
                break;
            }
        }

        if (section != null && !section.owner())
        {
            boolean isMainDropdown = (section.parent() == null || section.parent().owner());

            if (isMainDropdown)
            {
                UIKeyframeSheet.Section rootSec = refreshedui$getRootGroupSection(section);
                int secColor = refreshedui$getSectionThemeColor(rootSec != null ? rootSec : section);

                // Always softly tint the main dropdown title text matching the color of the dropdown
                textColor = refreshedui$tintTextColor(secColor, 0.40F);
            }
        }

        original.call(batcher, title, shiftedX, y, textColor);
    }

    /**
     * Use each main dropdown section's own theme color on hover (flat, no yellow accent fallback).
     */
    @WrapOperation(
        method = "renderLabels",
        at = @At(value = "INVOKE", target = "Lmchorse/bbs_mod/ui/framework/elements/utils/RowStyle;row(Lmchorse/bbs_mod/ui/framework/elements/utils/Batcher2D;IIIIIZZZI)V")
    )
    private void refreshedui$tintSectionHoverRow(Batcher2D batcher, int x, int y, int w, int h, int color, boolean header, boolean hover, boolean picked, int barWidth, Operation<Void> original)
    {
        UIKeyframeSheet.Section section = this.refreshedui$rowSections.get(y);

        if (section != null && !section.owner())
        {
            UIKeyframeSheet.Section rootSec = refreshedui$getRootGroupSection(section);
            int secColor = refreshedui$getSectionThemeColor(rootSec != null ? rootSec : section);

            if (secColor != 0)
            {
                original.call(batcher, x, y, w, h, secColor, false, hover, picked, barWidth);
                return;
            }
        }

        original.call(batcher, x, y, w, h, color, header, hover, picked, barWidth);
    }

    /**
     * Render owner label rows (e.g. Joofy, player/steve) as a smooth rounded pill instead of a sharp box.
     */
    @WrapOperation(
        method = "renderLabels",
        at = @At(value = "INVOKE", target = "Lmchorse/bbs_mod/ui/framework/elements/utils/Batcher2D;box(FFFFI)V", ordinal = 0)
    )
    private void refreshedui$roundOwnerPill(Batcher2D batcher, float x1, float y1, float x2, float y2, int color, Operation<Void> original)
    {
        float w = x2 - x1;
        float h = y2 - y1;

        if (w > 8F && h > 4F)
        {
            RoundedAreas.roundedBox(batcher, x1 + 2F, y1 + 1F, w - 4F, h - 2F, (h - 2F) / 2F, 0xff282a30);
            return;
        }

        original.call(batcher, x1, y1, x2, y2, color);
    }

    /**
     * Draw colored circle dots (●) and track labels shifted to the right with identical spacing to the unreleased version,
     * ensuring dots are never behind the left vertical bar.
     */
    @WrapOperation(
        method = "renderSheetLabel",
        at = @At(value = "INVOKE", target = "Lmchorse/bbs_mod/ui/framework/elements/utils/Batcher2D;textShadow(Ljava/lang/String;FFI)V")
    )
    private void refreshedui$renderChildDot(Batcher2D batcher, String title, float x, float y, int color, Operation<Void> original,
        UIContext context, Area area, UIKeyframeSheet sheet, int rowY, int w)
    {
        float textShift = 10F;
        float shiftedX = x + textShift;

        if (sheet != null && sheet.color != 0)
        {
            float my = rowY + this.getTrackHeight(sheet) / 2F;
            float dotCenterX = shiftedX - 7F;
            int idx = this.refreshedui$dotCount;

            if (idx >= this.refreshedui$dotX.length)
            {
                int nextLen = this.refreshedui$dotX.length * 2;
                this.refreshedui$dotX = java.util.Arrays.copyOf(this.refreshedui$dotX, nextLen);
                this.refreshedui$dotY = java.util.Arrays.copyOf(this.refreshedui$dotY, nextLen);
                this.refreshedui$dotColor = java.util.Arrays.copyOf(this.refreshedui$dotColor, nextLen);
            }

            this.refreshedui$dotX[idx] = dotCenterX;
            this.refreshedui$dotY[idx] = my;
            this.refreshedui$dotColor[idx] = Colors.A100 | sheet.color;
            this.refreshedui$dotCount = idx + 1;
        }

        original.call(batcher, title, shiftedX, y, color);
    }

    /**
     * Global default keyframe shape: render hollow diamonds (◇) by default across all forms,
     * and synchronize with the configured default shape.
     */
    @WrapOperation(
        method = "renderShape",
        at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;")
    )
    private static Object refreshedui$resolveDefaultKeyframeShape(Map<KeyframeShape, IKeyframeShapeRenderer> map, Object key, Operation<Object> original,
        Keyframe frame, UIContext context, BufferBuilder builder, Matrix4f matrix, int x, int y, int offset, int c)
    {
        KeyframeShape shape = (KeyframeShape) key;

        if (shape == KeyframeShape.SQUARE)
        {
            KeyframeShape defaultShape = KeyframeShape.DIAMOND;

            if (BBSSettings.keyframeDefaultStyle != null && BBSSettings.keyframeDefaultStyle.get() != null)
            {
                KeyframeShape configured = BBSSettings.keyframeDefaultStyle.get().getShape();

                if (configured != KeyframeShape.SQUARE)
                {
                    defaultShape = configured;
                }
            }

            if (RefreshedUiAddon.defaultHollowDiamonds != null && !RefreshedUiAddon.defaultHollowDiamonds.get())
            {
                defaultShape = KeyframeShape.SQUARE;
            }

            shape = defaultShape;
        }

        return original.call(map, shape);
    }
}
