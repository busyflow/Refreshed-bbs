package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.background.UIOrbBackground;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.IKeyframeShapeRenderer;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.KeyframeShapeRenderers;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;

public class UIKeyframeDopeSheet implements IUIKeyframeGraph
{
    private static final int POSE_TAB_BASE_INDENT = 4;
    private static final int POSE_TAB_DEPTH_STEP = 4;

    /** Pixel offset (from the row's left edge) of the lock icon's left
     *  edge — sits just past the 2-px colour bar with a 2-px gap so the
     *  bar still reads as the track's colour key. */
    private static final int LOCK_ICON_X_OFFSET = 4;
    /** Width / hit-target of the lock icon. Matches the 16-px icon atlas
     *  default; the title text shifts right by this amount plus a 3-px
     *  gap (see {@link #renderSheetLabel}). */
    private static final int LOCK_ICON_WIDTH = 16;

    private UIKeyframes keyframes;

    private List<UIKeyframeElement> elements = new ArrayList<>();
    private List<UIKeyframeSheet> sheets = new ArrayList<>();
    private Map<UIKeyframeSheet, Integer> sheetYCache = new HashMap<>();
    private UIKeyframeSheet lastSheet;
    private Map<UIKeyframeSheet, UIKeyframeSheet> poseTabRoots = new HashMap<>();
    private Map<UIKeyframeSheet, Integer> poseTabDepths = new HashMap<>();
    private Set<UIKeyframeSheet> poseTabParents = new HashSet<>();
    private Set<UIKeyframeSheet> expandedPoseTabs = new HashSet<>();

    private Scroll dopeSheet;
    private double trackHeight;

    /* Keyframe glyph render states (ported from bbs-keyframe-shapes.html):
     * idle = channel colour (solid, or outline for hollow shapes), hover =
     * white, selected = white ring + channel core, remove = solid red. */
    public static final int STATE_IDLE = 0;
    public static final int STATE_HOVER = 1;
    public static final int STATE_SELECTED = 2;
    public static final int STATE_REMOVE = 3;

    /**
     * Draw a complete keyframe glyph at ({@code x},{@code y}) for the given
     * state. {@code size} is the legacy half-size hint (3 normal, 4 remove);
     * {@code channel} is the keyframe's own colour. The idle/hover/selected
     * composition matches the HTML concept exactly, so every shape behaves the
     * same way regardless of which graph view called us.
     */
    public static IKeyframeShapeRenderer renderShape(Keyframe frame, UIContext context, BufferBuilder builder, Matrix4f matrix, int x, int y, int size, int state, int channel)
    {
        return renderShape(frame, context, builder, matrix, x, y, size, state, channel, false);
    }

    public static IKeyframeShapeRenderer renderShape(Keyframe frame, UIContext context, BufferBuilder builder, Matrix4f matrix, int x, int y, int size, int state, int channel, boolean deferIdleHollowHole)
    {
        IKeyframeShapeRenderer shape = KeyframeShapeRenderers.SHAPES.get(frame.getShape());

        if (shape == null)
        {
            shape = KeyframeShapeRenderers.SHAPES.get(KeyframeShape.SQUIRCLE);
        }

        float r = size * 1.4F;
        float coreR = r * 0.58F;
        int white = BBSSettings.themedColor(Colors.WHITE) | Colors.A100;
        int ch = channel | Colors.A100;

        if (state == STATE_REMOVE)
        {
            int red = Colors.RED | Colors.A100;

            shape.fill(builder, matrix, x, y, r, red);
            shape.overlay(builder, matrix, x, y, r, red);
        }
        else if (state == STATE_SELECTED)
        {
            shape.fill(builder, matrix, x, y, r, white);
            shape.fill(builder, matrix, x, y, coreR, ch);
            shape.overlay(builder, matrix, x, y, r, ch);
        }
        else if (state == STATE_HOVER)
        {
            shape.fill(builder, matrix, x, y, r, white);
            shape.overlay(builder, matrix, x, y, r, white);
        }
        else
        {
            if (shape.hollowWhenIdle())
            {
                int hole = UIOrbBackground.getBaseColor();

                shape.fill(builder, matrix, x, y, r, ch);

                if (!deferIdleHollowHole)
                {
                    shape.fill(builder, matrix, x, y, coreR, hole);
                }
            }
            else
            {
                shape.fill(builder, matrix, x, y, r, ch);
            }

            shape.overlay(builder, matrix, x, y, r, ch);
        }

        return shape;
    }

    public static void renderDeferredIdleHollowHole(Keyframe frame, BufferBuilder builder, Matrix4f matrix, int x, int y, int size, int state)
    {
        if (state != STATE_IDLE)
        {
            return;
        }

        IKeyframeShapeRenderer shape = KeyframeShapeRenderers.SHAPES.get(frame.getShape());

        if (shape == null || !shape.hollowWhenIdle())
        {
            return;
        }

        float r = size * 1.4F;
        int hole = UIOrbBackground.getBaseColor();

        shape.fill(builder, matrix, x, y, r * 0.58F, hole);
    }

    public UIKeyframeDopeSheet(UIKeyframes keyframes)
    {
        this.keyframes = keyframes;
        this.dopeSheet = new Scroll(this.keyframes.area);

        this.setTrackHeight(16);
    }

    public double getTrackHeight()
    {
        return this.trackHeight;
    }

    public void setTrackHeight(double height)
    {
        this.trackHeight = MathUtils.clamp(height, 8D, 100D);
        this.dopeSheet.scrollSpeed = (int) this.trackHeight * 2;
        this.updateScrollSize();

        this.dopeSheet.clamp();
    }

    private void updateScrollSize()
    {
        this.sheetYCache.clear();
        this.dopeSheet.scrollSize = this.calculateLayout(this.elements, 0) + TOP_MARGIN;
    }

    private int calculateLayout(List<UIKeyframeElement> elements, int y)
    {
        for (UIKeyframeElement element : elements)
        {
            if (element instanceof UIKeyframeSheet sheet)
            {
                if (!this.isVisible(sheet))
                {
                    continue;
                }

                this.sheetYCache.put(sheet, y);
            }

            y += (int) this.trackHeight;

            if (element instanceof UIKeyframeGroup group && !group.collapsed)
            {
                y = this.calculateLayout(group.children, y);
            }
        }

        return y;
    }

    private int getElementHeight(UIKeyframeElement element)
    {
        if (element instanceof UIKeyframeSheet sheet && !this.isVisible(sheet))
        {
            return 0;
        }

        if (element instanceof UIKeyframeGroup group)
        {
            int h = (int) this.trackHeight;

            if (!group.collapsed)
            {
                for (UIKeyframeElement child : group.children)
                {
                    h += this.getElementHeight(child);
                }
            }

            return h;
        }

        return (int) this.trackHeight;
    }

    private boolean isVisible(UIKeyframeSheet sheet)
    {
        UIKeyframeSheet root = this.poseTabRoots.get(sheet);

        return root == null || this.expandedPoseTabs.contains(root);
    }

    private int getSheetIndent(UIKeyframeSheet sheet)
    {
        if (!this.poseTabRoots.containsKey(sheet))
        {
            return 0;
        }

        int depth = Math.max(0, this.poseTabDepths.getOrDefault(sheet, 0));
        int labelWidth = Math.max(1, this.keyframes.getLabelWidth());
        float scale = MathUtils.clamp(labelWidth / 120F, 0.75F, 1.5F);
        int baseIndent = Math.max(1, Math.round(POSE_TAB_BASE_INDENT * scale));
        int depthStep = Math.max(1, Math.round(POSE_TAB_DEPTH_STEP * scale));

        return baseIndent + depth * depthStep;
    }

    private boolean isPoseTabParent(UIKeyframeSheet sheet)
    {
        return this.poseTabParents.contains(sheet);
    }

    private List<UIKeyframeSheet> getInteractiveSheets()
    {
        List<UIKeyframeSheet> sheets = new ArrayList<>();

        for (UIKeyframeSheet sheet : this.sheets)
        {
            if (this.isVisible(sheet))
            {
                sheets.add(sheet);
            }
        }

        return sheets;
    }

    /* Graphing */

    public Scroll getYAxis()
    {
        return this.dopeSheet;
    }

    public int getDopeSheetY()
    {
        return this.keyframes.area.y + TOP_MARGIN - (int) this.dopeSheet.getScroll();
    }

    public int getDopeSheetY(int sheet)
    {
        return this.getDopeSheetY(this.sheets.get(sheet));
    }

    public int getDopeSheetY(UIKeyframeSheet sheet)
    {
        Integer y = this.sheetYCache.get(sheet);

        return this.getDopeSheetY() + (y == null ? 0 : y);
    }

    /**
     * Whether given mouse coordinates are near the given point?
     */
    public static boolean isNear(double x, double y, int mouseX, int mouseY, boolean checkOnlyX)
    {
        if (checkOnlyX)
        {
            return Math.pow(mouseX - x, 2) < 25D;
        }

        return Math.pow(mouseX - x, 2) + Math.pow(mouseY - y, 2) < 25D;
    }

    /* Sheet management */

    @Override
    public void resetView()
    {
        this.keyframes.resetViewX();
    }

    @Override
    public UIKeyframeSheet getLastSheet()
    {
        List<UIKeyframeSheet> sheets = this.getInteractiveSheets();

        if (this.lastSheet != null && sheets.contains(this.lastSheet))
        {
            return this.lastSheet;
        }

        return CollectionUtils.getSafe(sheets, 0);
    }

    @Override
    public List<UIKeyframeSheet> getSheets()
    {
        return this.sheets;
    }

    public void configurePoseTabs(Map<UIKeyframeSheet, List<UIKeyframeSheet>> tabs, Map<UIKeyframeSheet, Integer> depths, Set<String> expandedPoseIds)
    {
        this.poseTabRoots.clear();
        this.poseTabDepths.clear();
        this.poseTabParents.clear();
        this.expandedPoseTabs.clear();

        for (Map.Entry<UIKeyframeSheet, List<UIKeyframeSheet>> entry : tabs.entrySet())
        {
            UIKeyframeSheet parent = entry.getKey();

            this.poseTabParents.add(parent);

            if (expandedPoseIds.contains(parent.id))
            {
                this.expandedPoseTabs.add(parent);
            }

            for (UIKeyframeSheet child : entry.getValue())
            {
                this.poseTabRoots.put(child, parent);
                this.poseTabDepths.put(child, Math.max(0, depths.getOrDefault(child, 0)));
            }
        }

        this.updateScrollSize();
    }

    public Set<String> getExpandedPoseTabIds()
    {
        Set<String> expandedIds = new HashSet<>();

        for (UIKeyframeSheet sheet : this.expandedPoseTabs)
        {
            expandedIds.add(sheet.id);
        }

        return expandedIds;
    }

    /**
     * Read-only view of every pose tab parent (i.e. every sheet that has child
     * bone sheets nested under it). Used by callers that want to bulk-expand
     * or bulk-collapse pose tabs without depending on internal state.
     */
    public Set<UIKeyframeSheet> getPoseTabParents()
    {
        return Collections.unmodifiableSet(this.poseTabParents);
    }

    public void removeAllSheets()
    {
        this.elements.clear();
        this.sheets.clear();
        this.poseTabRoots.clear();
        this.poseTabDepths.clear();
        this.poseTabParents.clear();
        this.expandedPoseTabs.clear();
        this.updateScrollSize();
    }

    public void addSheet(UIKeyframeSheet sheet)
    {
        this.elements.add(sheet);
        this.sheets.add(sheet);
        this.updateScrollSize();
    }

    public void addElement(UIKeyframeElement element)
    {
        this.elements.add(element);
        this.flatten(element);
        this.updateScrollSize();
    }

    @Override
    public void clearSelection()
    {
        for (UIKeyframeSheet sheet : this.getInteractiveSheets())
        {
            sheet.selection.clear();
        }

        this.pickKeyframe(null);
    }

    @Override
    public void selectAll()
    {
        for (UIKeyframeSheet sheet : this.getInteractiveSheets())
        {
            sheet.selection.all();
        }

        this.pickSelected();
    }

    @Override
    public void selectAfter(float tick, int direction)
    {
        for (UIKeyframeSheet sheet : this.getInteractiveSheets())
        {
            sheet.selection.after(tick, direction);
        }

        this.pickSelected();
    }

    @Override
    public Keyframe getSelected()
    {
        for (UIKeyframeSheet sheet : this.getInteractiveSheets())
        {
            Keyframe first = sheet.selection.getFirst();

            if (first != null)
            {
                return first;
            }
        }

        return null;
    }

    @Override
    public UIKeyframeSheet getSheet(String id)
    {
        for (UIKeyframeSheet sheet : this.getInteractiveSheets())
        {
            if (sheet.id.equals(id))
            {
                return sheet;
            }
        }

        return null;
    }

    @Override
    public void removeSelected()
    {
        for (UIKeyframeSheet sheet : this.getInteractiveSheets())
        {
            if (sheet.locked)
            {
                continue;
            }

            /* Capture ticks before the primary removal so sibling channels
             * (other multi-selected replays) can delete their keyframes at
             * the same ticks — no-op when this sheet has no siblings. */
            java.util.List<Float> ticks = sheet.snapshotSelectedTicks();

            sheet.selection.removeSelected();
            sheet.mirrorRemoveFromSiblings(ticks);
        }

        this.pickKeyframe(null);
    }

    private void flatten(UIKeyframeElement element)
    {
        if (element instanceof UIKeyframeSheet sheet)
        {
            this.sheets.add(sheet);
        }
        else if (element instanceof UIKeyframeGroup group)
        {
            for (UIKeyframeElement child : group.children)
            {
                this.flatten(child);
            }
        }
    }

    /* Selection */

    @Override
    public void selectByX(int mouseX)
    {
        for (int i = 0; i < sheets.size(); i++)
        {
            UIKeyframeSheet sheet = sheets.get(i);
            List keyframes = sheet.channel.getKeyframes();

            for (int j = 0; j < keyframes.size(); j++)
            {
                Keyframe keyframe = (Keyframe) keyframes.get(j);
                int x = this.keyframes.toGraphX(keyframe.getTick());
                int y = this.getDopeSheetY(sheet) + (int) this.trackHeight / 2;

                if (this.isNear(x, y, mouseX, 0, true))
                {
                    sheet.selection.add(j);
                }
            }
        }

        this.pickSelected();
    }

    @Override
    public void selectInArea(Area area)
    {
        List<UIKeyframeSheet> sheets = this.getInteractiveSheets();

        for (int i = 0; i < sheets.size(); i++)
        {
            UIKeyframeSheet sheet = sheets.get(i);
            List keyframes = sheet.channel.getKeyframes();

            for (int j = 0; j < keyframes.size(); j++)
            {
                Keyframe keyframe = (Keyframe) keyframes.get(j);
                int x = this.keyframes.toGraphX(keyframe.getTick());
                int y = this.getDopeSheetY(sheet) + (int) this.trackHeight / 2;

                if (area.isInside(x, y))
                {
                    sheet.selection.add(j);
                }
            }
        }

        this.pickSelected();
    }

    @Override
    public UIKeyframeSheet getSheet(int mouseY)
    {
        int relY = mouseY - this.getDopeSheetY();

        for (Map.Entry<UIKeyframeSheet, Integer> entry : this.sheetYCache.entrySet())
        {
            int y = entry.getValue();

            if (relY >= y && relY < y + this.trackHeight)
            {
                return entry.getKey();
            }
        }

        return null;
    }

    @Override
    public boolean addKeyframe(int mouseX, int mouseY)
    {
        float tick = (float) this.keyframes.fromGraphX(mouseX);
        UIKeyframeSheet sheet = this.getSheet(mouseY);

        if (!Window.isShiftPressed())
        {
            tick = Math.round(tick);
        }

        if (sheet != null)
        {
            this.addKeyframe(sheet, tick, null);
        }

        return sheet != null;
    }

    @Override
    public Pair<Keyframe, KeyframeType> findKeyframe(int mouseX, int mouseY)
    {
        UIKeyframeSheet sheet = this.getSheet(mouseY);

        if (sheet == null)
        {
            return null;
        }

        List keyframes = sheet.channel.getKeyframes();
        for (int j = 0; j < keyframes.size(); j++)
        {
            Keyframe keyframe = (Keyframe) keyframes.get(j);
            int x = this.keyframes.toGraphX(keyframe.getTick());
            int y = this.getDopeSheetY(sheet) + (int) this.trackHeight / 2;

            if (this.isNear(x, y, mouseX, mouseY, false))
            {
                return new Pair<>(keyframe, KeyframeType.REGULAR);
            }
        }

        return null;
    }

    @Override
    public void onCallback(Keyframe keyframe)
    {
        UIKeyframeSheet sheet = this.getSheet(keyframe);

        if (sheet != null)
        {
            this.lastSheet = sheet;
        }
    }

    @Override
    public void pickKeyframe(Keyframe keyframe)
    {
        this.keyframes.pickKeyframe(keyframe);
    }

    @Override
    public void selectKeyframe(Keyframe keyframe)
    {
        this.clearSelection();

        UIKeyframeSheet sheet = this.getSheet(keyframe);

        if (sheet != null)
        {
            sheet.selection.add(keyframe);
            this.pickKeyframe(keyframe);

            double x = keyframe.getTick();
            Integer sheetY = this.sheetYCache.get(sheet);
            int y = (sheetY == null ? 0 : sheetY) + TOP_MARGIN;

            this.keyframes.getXAxis().shiftIntoMiddle(x);
            this.dopeSheet.scrollTo((int) (y - (this.dopeSheet.area.h - this.trackHeight) / 2));
        }
    }

    @Override
    public void resize()
    {
        this.dopeSheet.clamp();
    }

    /* Input handling */

    @Override
    public boolean mouseClicked(UIContext context)
    {
        if (this.dopeSheet.mouseClicked(context))
        {
            return true;
        }

        if (context.mouseButton == 0 && this.keyframes.area.isInside(context))
        {
            if (context.mouseX > this.keyframes.area.x + this.keyframes.getLabelWidth())
            {
                return false;
            }

            int y = this.getDopeSheetY();

            return this.clickElements(context, this.elements, 0, y);
        }

        return false;
    }

    private boolean clickElements(UIContext context, List<UIKeyframeElement> elements, int offset, int y)
    {
        int labelWidth = this.keyframes.getLabelWidth();

        for (UIKeyframeElement element : elements)
        {
            if (element instanceof UIKeyframeGroup group)
            {
                if (context.mouseY >= y && context.mouseY < y + this.trackHeight)
                {
                    group.collapsed = !group.collapsed;
                    this.updateScrollSize();

                    return true;
                }

                if (!group.collapsed)
                {
                    if (this.clickElements(context, group.children, offset + 10, y + (int) this.trackHeight))
                    {
                        return true;
                    }
                }
            }
            else if (element instanceof UIKeyframeSheet sheet)
            {
                if (!this.isVisible(sheet))
                {
                    continue;
                }

                if (context.mouseY >= y && context.mouseY < y + this.trackHeight)
                {
                    /* Lock icon: toggle and consume the click before any
                     * pose-tab arrow or add-keyframe fallback fires. The
                     * hit zone is the icon's exact pixel rect (left edge
                     * of the row, vertically over the full track height
                     * for a generous click target). */
                    if (this.isLockIconHit(context, y))
                    {
                        sheet.locked = !sheet.locked;
                        /* Mirror the toggle onto the underlying data
                         * channel so the recorder (which doesn't see the
                         * UI sheet) skips writes to this channel during
                         * a re-record, and so an editor rebuild can
                         * restore the lock from the channel side. */
                        sheet.channel.locked = sheet.locked;
                        /* Propagate the lock to the same channel on every
                         * other selected replay so multi-select lock
                         * toggling matches the existing multi-select edit
                         * mirroring behavior. Resolver returns an empty
                         * list in single-select mode, so the single-replay
                         * path is untouched. Siblings whose factory
                         * doesn't match are already filtered by the
                         * resolver, so this can't lock a wrong-type
                         * channel. */
                        for (mchorse.bbs_mod.utils.keyframes.KeyframeChannel sibling : sheet.getSiblings())
                        {
                            sibling.locked = sheet.locked;
                        }

                        return true;
                    }

                    if (this.isPoseTabParent(sheet) && this.isPoseTabArrowHit(context, y, labelWidth))
                    {
                        this.togglePoseTab(sheet);
                        this.updateScrollSize();

                        return true;
                    }

                    this.addKeyframe(sheet, this.keyframes.getTick(), null);

                    return true;
                }
            }

            y += this.getElementHeight(element);
        }

        return false;
    }

    @Override
    public void mouseReleased(UIContext context)
    {
        this.dopeSheet.mouseReleased(context);
    }

    @Override
    public void mouseScrolled(UIContext context)
    {
        if (context.mouseWheelHorizontal != 0)
        {
            double offsetX = (25F * BBSSettings.scrollingSensitivityHorizontal.get() * context.mouseWheelHorizontal) / this.keyframes.getXAxis().getZoom();

            this.keyframes.getXAxis().setShift(this.keyframes.getXAxis().getShift() - offsetX);
        }
        else if (Window.isShiftPressed())
        {
            this.dopeSheet.mouseScroll(context);
        }
        else if (Window.isAltPressed() && context.mouseWheel != 0D)
        {
            if (this.getSelected() != null)
            {
                float delta = (float) (context.mouseWheel * 1F);
                this.moveSelectedBy(delta, true);
            }
            else
            {
                this.setTrackHeight(this.trackHeight - context.mouseWheel);
            }
        }
        else if (context.mouseWheel != 0D)
        {
            this.keyframes.getXAxis().zoomAnchor(Scale.getAnchorX(context, this.keyframes.graphArea), Math.copySign(this.keyframes.getXAxis().getZoomFactor(), context.mouseWheel));
        }
    }

    @Override
    public void handleMouse(UIContext context, int lastX, int lastY)
    {
        this.dopeSheet.drag(context);

        if (this.keyframes.isNavigating())
        {
            int mouseX = context.mouseX;
            int mouseY = context.mouseY;
            double offset = (mouseX - lastX) / this.keyframes.getXAxis().getZoom();

            this.keyframes.getXAxis().setShift(this.keyframes.getXAxis().getShift() - offset);
            this.dopeSheet.scrollBy(-(mouseY - lastY));
        }
    }

    @Override
    public void dragKeyframes(UIContext context, Pair<Keyframe, KeyframeType> type, int originalX, int originalY, float originalT, Object originalV)
    {
        float offset = (float) (this.keyframes.fromGraphX(originalX) - originalT);
        float tick = (float) this.keyframes.fromGraphX(context.mouseX) - offset;

        if (!Window.isShiftPressed())
        {
            tick = Math.round(this.keyframes.fromGraphX(context.mouseX) - offset);
        }

        this.setTick(tick, false);
        this.keyframes.triggerChange();
    }

    /* Rendering */

    @Override
    public void render(UIContext context)
    {
        /* Layered render order:
         *   1. Horizontal track bars (bottom-most)
         *   2. Vertical grid lines + ruler labels
         *   3. Playback cursor / current-tick line (above lines, below keyframes)
         *   4. Ctrl/Alt/stacking preview overlay (the flashing ghost-keyframe)
         *   5. Keyframe handles (top-most)
         * This guarantees the cursor and the preview overlay both stay
         * visible when horizontal lines are enabled, while keyframes remain
         * above everything. */
        this.renderThinLines(context);
        this.renderGraph(context, false);
        this.renderGrid(context);
        this.renderTimelineGrid(context);
        this.keyframes.renderTickCursor(context);
        this.renderPreviewOverlay(context);
        this.renderGraph(context, true);
    }

    /**
     * Thin, subtle hairlines (html dope-sheet style): a horizontal line under
     * every track row spanning the whole width (track names + keyframe area),
     * and a single vertical line separating the names from the keyframes.
     * Gated behind the {@code keyframe_thin_lines} setting (Timeline section).
     */
    private void renderThinLines(UIContext context)
    {
        if (BBSSettings.keyframeThinLines != null && !BBSSettings.keyframeThinLines.get())
        {
            return;
        }

        Area area = this.keyframes.area;
        int labelW = this.keyframes.getLabelWidth();
        int hair = UIOrbBackground.isFlat() ? UIOrbBackground.getFlatColor(0xff) : BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.06F));
        int th = Math.max(1, (int) this.trackHeight);
        int top = this.getDopeSheetY();
        int first = top + Math.max(0, (area.y - top + th - 1) / th) * th;

        for (int y = first; y <= area.ey(); y += th)
        {
            context.batcher.box(area.x, y, area.ex(), y + 1, hair);
        }

        context.batcher.box(area.x + labelW, area.y, area.x + labelW + 1, area.ey(), hair);
    }

    /**
     * Render the ruler's vertical lines over the tracks at full height (opt-in setting).
     */
    private void renderTimelineGrid(UIContext context)
    {
        if (!BBSSettings.editorTimelineGrid.get())
        {
            return;
        }

        Area area = this.keyframes.graphArea;
        int ht = (int) this.keyframes.fromGraphX(area.x);

        TimelineRulerRenderer.renderGrid(
            context,
            area,
            TimelineRulerRenderer.getRulerBottom(area),
            Math.max(ht, 0),
            this.keyframes.getDuration(),
            this.keyframes::toGraphX,
            TimeUtils::formatTime
        );
    }

    /**
     * Render grid that allows easier to see where are specific ticks
     */
    protected void renderGrid(UIContext context)
    {
        boolean showVertical = BBSSettings.keyframeVerticalGrid == null || BBSSettings.keyframeVerticalGrid.get();

        /* Draw horizontal grid */
        Area area = this.keyframes.graphArea;
        int mult = this.keyframes.getXAxis().getMult();
        int hx = this.keyframes.getDuration() / mult;
        int ht = (int) this.keyframes.fromGraphX(area.x);

        context.batcher.clip(area, context);

        if (showVertical)
        {
            for (int j = Math.max(ht / mult, 0); j <= hx; j++)
            {
                int x = this.keyframes.toGraphX(j * mult);

                if (x >= area.ex())
                {
                    break;
                }

                context.batcher.box(x, area.y, x + 1, area.ey(), BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.25F)));
            }
        }

        /* Always mark the beginning (tick 0) with a vertical line, even when
         * both the vertical and horizontal grids are disabled, so the start of
         * the animation stays obvious. Slightly brighter than the grid lines. */
        int zeroX = this.keyframes.toGraphX(0);

        if (zeroX >= area.x && zeroX < area.ex())
        {
            context.batcher.box(zeroX, area.y, zeroX + 1, area.ey(), BBSSettings.themedColor(Colors.setA(Colors.WHITE, 0.35F)));
        }

        /* Minor tick marks inside the pitch-black ruler band */
        this.keyframes.renderRulerTicks(context);

        context.batcher.unclip(context);
    }

    /**
     * Time labels for the ruler, drawn after the ruler band repaint (see
     * {@link IUIKeyframeGraph#renderRulerLabels}) so every label — including
     * the {@code 0} at the start — renders cleanly on top of the band in the
     * same themed colour, instead of being partially covered / darkened.
     */
    @Override
    public void renderRulerLabels(UIContext context)
    {
        Area area = this.keyframes.graphArea;

        if (area.w <= 0)
        {
            return;
        }

        int mult = this.keyframes.getXAxis().getMult();
        int hx = this.keyframes.getDuration() / mult;
        int ht = (int) this.keyframes.fromGraphX(area.x);

        context.batcher.clip(area, context);

        for (int j = Math.max(ht / mult, 0); j <= hx; j++)
        {
            int x = this.keyframes.toGraphX(j * mult);

            if (x >= area.ex())
            {
                break;
            }

            context.batcher.text(TimeUtils.formatTime(j * mult), x + 4, area.y + 4);
        }

        context.batcher.unclip(context);
    }

    /**
     * Render the flashing "ghost" keyframe overlay that previews where a new
     * keyframe will be inserted (Ctrl held) or where selected keyframes will
     * be duplicated/stacked (Alt held, or while stacking). Drawn as its own
     * pass so it can sit above the horizontal/vertical grid lines but below
     * the actual keyframe handles.
     */
    protected void renderPreviewOverlay(UIContext context)
    {
        Area area = this.keyframes.graphArea;

        if (!area.isInside(context))
        {
            return;
        }

        if (this.keyframes.isStacking())
        {
            List<UIKeyframeSheet> sheets = new ArrayList<>();
            float currentTick = (float) this.keyframes.fromGraphX(context.mouseX);

            for (UIKeyframeSheet sheet : this.getInteractiveSheets())
            {
                if (sheet.selection.hasAny())
                {
                    sheets.add(sheet);
                }
            }

            for (UIKeyframeSheet current : sheets)
            {
                List<Keyframe> selected = current.selection.getSelected();
                float mmin = Integer.MAX_VALUE;
                float mmax = Integer.MIN_VALUE;

                for (Keyframe keyframe : selected)
                {
                    mmin = Math.min(keyframe.getTick(), mmin);
                    mmax = Math.max(keyframe.getTick(), mmax);
                }

                float length = mmax - mmin + this.keyframes.getStackOffset();
                int times = (int) Math.max(1, Math.ceil((currentTick - mmax) / length));
                float x = 0;

                for (int i = 0; i < times; i++)
                {
                    for (Keyframe keyframe : selected)
                    {
                        float tick = mmax + this.keyframes.getStackOffset() + (keyframe.getTick() - mmin) + x;

                        this.renderPreviewKeyframe(context, current, tick, Colors.YELLOW);
                    }

                    x += length;
                }
            }
        }
        else if (Window.isCtrlPressed())
        {
            UIKeyframeSheet sheet = this.getSheet(context.mouseY);

            if (sheet != null)
            {
                float tick = (float) this.keyframes.fromGraphX(context.mouseX);

                if (!Window.isShiftPressed())
                {
                    tick = Math.round(tick);
                }

                this.renderPreviewKeyframe(context, sheet, tick, BBSSettings.themedColor(Colors.WHITE));
            }
        }
        else if (Window.isAltPressed() && !Window.isShiftPressed())
        {
            List<UIKeyframeSheet> sheets = new ArrayList<>();

            for (UIKeyframeSheet sheet : this.getInteractiveSheets())
            {
                if (sheet.selection.hasAny())
                {
                    sheets.add(sheet);
                }
            }

            if (sheets.size() == 1)
            {
                UIKeyframeSheet current = sheets.get(0);
                UIKeyframeSheet hovered = this.getSheet(context.mouseY);

                if (hovered == null || current.channel.getFactory() != hovered.channel.getFactory())
                {
                    return;
                }

                List<Keyframe> selected = current.selection.getSelected();

                for (int i = 0; i < selected.size(); i++)
                {
                    Keyframe first = selected.get(0);
                    Keyframe keyframe = selected.get(i);

                    this.renderPreviewKeyframe(context, hovered, Math.round(this.keyframes.fromGraphX(context.mouseX)) + (keyframe.getTick() - first.getTick()), Colors.YELLOW);
                }
            }
            else
            {
                float min = Float.MAX_VALUE;

                for (UIKeyframeSheet sheet : sheets)
                {
                    List<Keyframe> selected = sheet.selection.getSelected();

                    for (Keyframe keyframe : selected)
                    {
                        min = Math.min(min, keyframe.getTick());
                    }
                }

                for (UIKeyframeSheet sheet : sheets)
                {
                    List<Keyframe> selected = sheet.selection.getSelected();

                    for (int i = 0; i < selected.size(); i++)
                    {
                        Keyframe keyframe = selected.get(i);

                        this.renderPreviewKeyframe(context, sheet, Math.round(this.keyframes.fromGraphX(context.mouseX)) + (keyframe.getTick() - min), Colors.YELLOW);
                    }
                }
            }
        }
    }

    private void renderPreviewKeyframe(UIContext context, UIKeyframeSheet sheet, double tick, int color)
    {
        int x = this.keyframes.toGraphX(tick);
        int y = this.getDopeSheetY(sheet) + (int) this.trackHeight / 2;
        float a = (float) Math.sin(context.getTickTransition() / 2D) * 0.1F + 0.5F;
        int c = Colors.setA(color, a);

        /* Draw the flashing ghost as the default keyframe glyph (squircle) so
         * the insertion preview reads as a real keyframe instead of a plain
         * square. Matches the sizing used by renderShape for an idle keyframe
         * (size 3 -> r = 3 * 1.4). */
        IKeyframeShapeRenderer shape = KeyframeShapeRenderers.SHAPES.get(KeyframeShape.SQUIRCLE);
        float r = 3 * 1.4F;

        BufferBuilder builder = Tessellator.getInstance().getBuffer();
        Matrix4f matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();

        builder.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        shape.fill(builder, matrix, x, y, r, c);
        shape.overlay(builder, matrix, x, y, r, c);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    /**
     * Render the graph.
     *
     * @param handlesPhase when {@code false}, only the bottom-layer track decorations
     *                     (horizontal bars, same-value bars, proximity warnings) are
     *                     drawn. When {@code true}, only the foreground keyframe
     *                     handles and their duration markers are drawn. Splitting the
     *                     render lets the Ctrl/Alt/stacking preview overlay sit
     *                     between the two layers — above the horizontal lines but
     *                     below the keyframes themselves.
     */
    @SuppressWarnings({"rawtypes", "IntegerDivisionInFloatingPointContext"})
    protected void renderGraph(UIContext context, boolean handlesPhase)
    {
        if (this.elements.isEmpty())
        {
            return;
        }

        /* Only the bars pass needs to refresh the scroll/layout cache; the
         * handles pass reuses what was computed moments earlier. */
        if (!handlesPhase)
        {
            this.updateScrollSize();
        }

        Area area = this.keyframes.graphArea;
        BufferBuilder builder = Tessellator.getInstance().getBuffer();
        Matrix4f matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();

        context.batcher.clip(area, context);
        this.renderElements(context, builder, matrix, area, this.elements, 0, this.getDopeSheetY(), handlesPhase);
        context.batcher.unclip(context);
    }

    private void renderLabels(UIContext context, BufferBuilder builder, Matrix4f matrix, List<UIKeyframeElement> elements, int offset, int y)
    {
        Area area = this.keyframes.area;
        int w = this.keyframes.getLabelWidth();

        /* Render background */
        if (UIOrbBackground.isFlat())
        {
            context.batcher.flatBox(area.x, area.y, area.x + w, area.ey(), UIOrbBackground.getFlatColor(0xff));
        }

        context.batcher.box(area.x + w - 1, area.y, area.x + w, area.ey(), Colors.A12);

        context.batcher.clip(area.x, area.y, area.x + w, area.ey(), context);

        for (UIKeyframeElement element : elements)
        {
            if (element instanceof UIKeyframeSheet sheet)
            {
                if (this.isVisible(sheet))
                {
                    this.renderSheetLabel(context, builder, matrix, area, sheet, offset, y, w);
                }
            }
            else if (element instanceof UIKeyframeGroup group)
            {
                this.renderGroupLabel(context, builder, matrix, area, group, offset, y, w);
            }

            y += this.getElementHeight(element);

            if (element instanceof UIKeyframeGroup group && !group.collapsed)
            {
                this.renderLabels(context, builder, matrix, group.children, offset + 10, y);

                y = this.getElementHeight(group) - (int) this.trackHeight + y;
            }
        }

        context.batcher.unclip(context);
    }

    private void renderGroupLabel(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeGroup group, int offset, int y, int w)
    {
        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        /* Hover: whole row (label + track area) */
        boolean hover = area.isInside(context) && context.mouseY >= y && context.mouseY < y + this.trackHeight;
        int my = y + (int) this.trackHeight / 2;
        int lx = area.x;

        if (hover)
        {
            context.batcher.box(lx, y, lx + w, y + (int) this.trackHeight, Colors.setA(group.color, 0.18F));
        }

        context.batcher.box(lx, y, lx + 2, y + (int) this.trackHeight, group.color | Colors.A100);

        FontRenderer font = context.batcher.getFont();
        String label = group.title.get();
        int textColor = hover ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.75F);
        context.batcher.textShadow(label, lx + 5 + offset, my - font.getHeight() / 2, textColor);

        /* Render toggle */
        int ty = my - 8;

        context.batcher.icon(group.collapsed ? Icons.ARROW_RIGHT : Icons.ARROW_DOWN, lx + w - 16, ty);
    }

    private void renderSheetLabel(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeSheet sheet, int offset, int y, int w)
    {
        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        /* Hover: whole row (label + track area) */
        boolean hover = area.isInside(context) && context.mouseY >= y && context.mouseY < y + this.trackHeight;
        int my = y + (int) this.trackHeight / 2;
        int lx = area.x;

        if (hover)
        {
            context.batcher.box(lx, y, lx + w, y + (int) this.trackHeight, Colors.setA(sheet.color, 0.18F));
        }

        context.batcher.box(lx, y, lx + 2, y + (int) this.trackHeight, sheet.color | Colors.A100);

        /* Lock toggle on the left edge — Premiere-style. The icon hitbox
         * sits between the colour bar and the title text. Always shown so
         * the user can lock any row at a glance; LOCKED glyph stays full
         * brightness, UNLOCKED glyph is faded so the icon doesn't fight
         * the title for attention while a row is editable. Procedurally
         * drawn instead of sampled from the 16×16 icon atlas so it stays
         * crisp at any zoom / DPI and avoids the blurry / aliased look of
         * the pre-baked sprite. */
        if (this.trackHeight >= 12D)
        {
            int lockX = lx + LOCK_ICON_X_OFFSET;
            int lockY = my - 7;
            int lockColor = sheet.locked ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.35F);

            renderLockGlyph(context, lockX, lockY, sheet.locked, lockColor);
        }

        FontRenderer font = context.batcher.getFont();
        int textColor = hover ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.75F);
        int textOffset = offset + this.getSheetIndent(sheet);
        context.batcher.textShadow(sheet.title.get(), lx + LOCK_ICON_X_OFFSET + LOCK_ICON_WIDTH + 3 + textOffset, my - font.getHeight() / 2, textColor);

        if (this.isPoseTabParent(sheet) && this.trackHeight >= 12D)
        {
            context.batcher.icon(this.expandedPoseTabs.contains(sheet) ? Icons.ARROW_DOWN : Icons.ARROW_RIGHT, lx + w - 16, my - 8);
        }

        Icon icon = sheet.getIcon();

        if (icon != null && this.trackHeight >= 12D && !this.isPoseTabParent(sheet))
        {
            context.batcher.icon(icon, lx + w - 16, my - icon.h / 2);
        }
    }

    private int renderElements(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, List<UIKeyframeElement> elements, int offset, int y, boolean handlesPhase)
    {
        for (UIKeyframeElement element : elements)
        {
            if (element instanceof UIKeyframeSheet sheet)
            {
                if (this.isVisible(sheet))
                {
                    this.renderSheet(context, builder, matrix, area, sheet, offset, y, handlesPhase);
                }
            }
            else if (element instanceof UIKeyframeGroup group)
            {
                this.renderGroup(context, builder, matrix, area, group, offset, y, handlesPhase);
            }

            y += this.getElementHeight(element);

            if (element instanceof UIKeyframeGroup group && !group.collapsed)
            {
                y = this.renderElements(context, builder, matrix, area, group.children, offset + 10, y, handlesPhase);
            }
        }

        return y;
    }

    private void renderGroup(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeGroup group, int offset, int y, boolean handlesPhase)
    {
        /* Group rows only contribute a horizontal track bar — nothing to draw
         * during the handles pass. */
        if (handlesPhase)
        {
            return;
        }

        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        if (!showHorizontalLines())
        {
            return;
        }

        boolean hover = area.isInside(context) && context.mouseY >= y && context.mouseY < y + this.trackHeight;
        int my = y + (int) this.trackHeight / 2;
        int cc = Colors.setA(group.color, hover ? 1F : 0.45F);

        /* Render track bars (horizontal lines) */
        builder.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        context.batcher.fillRect(builder, matrix, area.x, my - 1, area.w, 2, cc, cc, cc, cc);

        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    /**
     * Whether the per-track horizontal lines should be drawn in the dope sheet.
     * Honours the "Toggle horizontal grid" context menu action and the
     * {@code keyframeHorizontalGrid} setting it controls.
     */
    private static boolean showHorizontalLines()
    {
        return BBSSettings.keyframeHorizontalGrid == null || BBSSettings.keyframeHorizontalGrid.get();
    }

    private void renderSheet(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeSheet sheet, int offset, int y, boolean handlesPhase)
    {
        if (!this.isVisible(sheet))
        {
            return;
        }

        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        List keyframes = sheet.channel.getKeyframes();

        boolean hover = area.isInside(context) && context.mouseY >= y && context.mouseY < y + this.trackHeight;
        int my = y + (int) this.trackHeight / 2;
        int trackColor = BBSSettings.darkMode.get() ? Colors.DARKER_GRAY : sheet.color;
        int cc = Colors.setA(trackColor, hover ? 1F : 0.45F);

        int trackWidth = BBSSettings.editorTrackWidth.get();
        /* Togglable horizontal track bars are drawn 6x thicker than the
         * configured base width so they read as proper rows. The "same value"
         * indicator below stays at the original thickness. */
        int horizontalBarWidth = Math.max(1, Math.round(trackWidth * 6F));
        boolean showHorizontal = showHorizontalLines();

        /* Each phase opens its own builder pass so the previous phase has
         * already been flushed to the GPU — this is what lets the Ctrl
         * preview overlay (drawn between the two passes) appear above the
         * horizontal bars while keyframe handles still draw above the
         * preview. */
        builder.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        if (!handlesPhase)
        {
            /* ---- BARS PASS ---- */

            /* Render track bars (horizontal lines) */
            if (showHorizontal)
            {
                context.batcher.fillRect(builder, matrix, area.x, my - horizontalBarWidth / 2, area.w, horizontalBarWidth, cc, cc, cc, cc);
            }

            /* The "form-changed" gradient separator was removed by user request —
             * those white bands under the ruler are gone. Keyframe handles, the
             * coloured per-channel track bar above and any text/label colour
             * accents are untouched. */

            /* Render bars indicating same values + proximity warnings */
            for (int j = 1; j < keyframes.size(); j++)
            {
                Keyframe previous = (Keyframe) keyframes.get(j - 1);
                Keyframe frame = (Keyframe) keyframes.get(j);
                int xx = this.keyframes.toGraphX(previous.getTick());
                int xxx = this.keyframes.toGraphX(frame.getTick());

                if (previous.getFactory().compare(previous.getValue(), frame.getValue()))
                {
                    /* Connecting bar between two equal-valued keyframes, drawn
                     * in the keyframe's own colour (falling back to the track
                     * colour). This is a value cue, not a grid line, so it
                     * shows regardless of the horizontal-grid toggle. */
                    int barColor = previous.getColor() != null ? previous.getColor().getRGBColor() : sheet.color;
                    int sameValueColor = (barColor & 0x00ffffff) | Colors.A25;
                    int w = trackWidth + 2;

                    context.batcher.fillRect(builder, matrix, xx, my - w / 2, this.keyframes.toGraphX(frame.getTick()) - xx, w, sameValueColor, sameValueColor, sameValueColor, sameValueColor);
                }

                if (Math.abs(xxx - xx) < 5)
                {
                    int proximityColor = Colors.YELLOW | Colors.A50;

                    context.batcher.fillRect(builder, matrix, xx - 2, my + trackWidth / 2 + 4, xxx - xx + 4, 2, proximityColor, proximityColor, proximityColor, proximityColor);
                }
            }
        }
        else
        {
            /* ---- HANDLES PASS ---- */

            /* Draw keyframe handles (outer) + custom duration markers */
            int forcedIndex = 0;

            for (int j = 0; j < keyframes.size(); j++)
            {
                Keyframe frame = (Keyframe) keyframes.get(j);
                float tick = frame.getTick();
                int x1 = this.keyframes.toGraphX(tick);
                int x2 = this.keyframes.toGraphX(tick + frame.getDuration());

                /* Render custom duration markers */
                if (x1 != x2)
                {
                    int y1 = my - 8 + (forcedIndex % 2 == 1 ? -4 : 0);
                    int color = sheet.selection.has(j) ? BBSSettings.themedColor(Colors.WHITE) :  Colors.setA(Colors.mulRGB(sheet.color, 0.9F), 0.75F);

                    context.batcher.fillRect(builder, matrix, x1, y1 - 2, 1, 5, color, color, color, color);
                    context.batcher.fillRect(builder, matrix, x2, y1 - 2, 1, 5, color, color, color, color);
                    context.batcher.fillRect(builder, matrix, x1 + 1, y1, x2 - x1, 1, color, color, color, color);

                    forcedIndex += 1;
                }

                boolean isPointHover = this.isNear(this.keyframes.toGraphX(frame.getTick()), my, context.mouseX, context.mouseY, Window.isAltPressed() && Window.isShiftPressed());
                boolean toRemove = Window.isCtrlPressed() && isPointHover;

                if (this.keyframes.isSelecting())
                {
                    isPointHover = isPointHover || this.keyframes.getGrabbingArea(context).isInside(x1, my);
                }

                int kc = frame.getColor() != null ? frame.getColor().getRGBColor() | Colors.A100 : sheet.color;
                int state = toRemove ? STATE_REMOVE
                    : (sheet.selection.has(j) ? STATE_SELECTED : (isPointHover ? STATE_HOVER : STATE_IDLE));
                int pointOffset = toRemove ? 4 : 3;

                renderShape(frame, context, builder, matrix, x1, my, pointOffset, state, kc, true);
            }

            for (int j = 0; j < keyframes.size(); j++)
            {
                Keyframe frame = (Keyframe) keyframes.get(j);
                int x1 = this.keyframes.toGraphX(frame.getTick());

                boolean isPointHover = this.isNear(this.keyframes.toGraphX(frame.getTick()), my, context.mouseX, context.mouseY, Window.isAltPressed() && Window.isShiftPressed());
                boolean toRemove = Window.isCtrlPressed() && isPointHover;

                if (this.keyframes.isSelecting())
                {
                    isPointHover = isPointHover || this.keyframes.getGrabbingArea(context).isInside(x1, my);
                }

                int state = toRemove ? STATE_REMOVE
                    : (sheet.selection.has(j) ? STATE_SELECTED : (isPointHover ? STATE_HOVER : STATE_IDLE));
                int pointOffset = toRemove ? 4 : 3;

                renderDeferredIdleHollowHole(frame, builder, matrix, x1, my, pointOffset, state);
            }
        }

        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    /**
     * Procedural padlock glyph drawn into a 16×16 cell at ({@code x},
     * {@code y}). Built from box primitives (no sprite atlas) so it
     * renders crisp at any UI scale and avoids the resampling fuzz of
     * the {@code icons.png} pre-baked sprite.
     *
     * <p>Layout (pixels relative to the cell origin):
     * <pre>
     *  . . . . s s s s s s . . . . . .    row 1   shackle top
     *  . . . s . . . . . . s . . . . .    row 2   shackle sides
     *  . . . s . . . . . . s . . . . .    row 3
     *  . . . s . . . . . . s . . . . .    row 4
     *  . . . s . . . . . . s . . . . .    row 5
     *  . . b b b b b b b b b b . . . .    row 6   body top
     *  . . b b b b b b b b b b . . . .    row 7
     *  . . b b b b k k b b b b . . . .    row 8   keyhole row
     *  . . b b b b k k b b b b . . . .    row 9
     *  . . b b b b b b b b b b . . . .    row 10
     *  . . b b b b b b b b b b . . . .    row 11
     *  . . . . . . . . . . . . . . . .    row 12
     * </pre>
     *
     * <p>The unlocked variant breaks the right side of the shackle so
     * it reads as a tilted-open U, matching the iOS / Material lock-open
     * affordance. The keyhole is a 1-px square inside the body, painted
     * by inverting alpha so it reads as a hollow on any tint.
     */
    private static void renderLockGlyph(UIContext context, int x, int y, boolean locked, int color)
    {
        /* Shackle (stroke-style ring above the body). 1-px lines stacked
         * for a clean axis-aligned rectangle outline — open at the
         * bottom so it visually merges with the body. */

        int sxL = x + 3;        /* shackle left column */
        int sxR = x + 9;        /* shackle right column */
        int syT = y + 1;        /* shackle top row */
        int syB = y + 6;        /* shackle bottom (= where body begins) */

        /* Top horizontal: full width for locked, half width for unlocked
         * so the open lock's shackle dangles from the left hinge. */
        int topRightX = locked ? sxR + 1 : sxL + 3;
        context.batcher.box(sxL, syT, topRightX, syT + 1, color);

        /* Left vertical — always full height. */
        context.batcher.box(sxL, syT, sxL + 1, syB, color);

        /* Right vertical — full height when locked, shortened when
         * unlocked (just a stub showing the broken hinge). */
        if (locked)
        {
            context.batcher.box(sxR, syT, sxR + 1, syB, color);
        }
        else
        {
            context.batcher.box(sxR, syT, sxR + 1, syT + 2, color);
        }

        /* Body — a filled 10×6 block centered under the shackle. Drawn
         * as a single box for crisp edges; rounding would soften it
         * past readability at this size. */
        int bxL = x + 2;
        int bxR = x + 11;
        int byT = y + 6;
        int byB = y + 11;

        context.batcher.box(bxL, byT, bxR, byB, color);

        /* Keyhole — a 2×2 hollow centered in the body so the glyph
         * reads unambiguously as a padlock rather than a tag. Painted
         * by stamping the underlying panel background colour back over
         * the body. Use the alpha-stripped panel tone to avoid leaving
         * a translucent slot. */
        int holeColor = (color & 0xff000000) == 0 ? 0xff202024 : (0xff000000 ^ (color & 0xff000000)) | 0x202024;
        /* Simpler: a fixed dark tone — the body is the user's lock
         * tint and we just want a dark cutout regardless. */
        holeColor = 0xff202024;
        context.batcher.box(x + 5, y + 8, x + 7, y + 10, holeColor);
    }

    /**
     * Hit-test for the per-row lock icon. Generous in Y (full track
     * height) so it's easy to click without precise aim; tight in X to
     * the icon's own pixel rectangle so clicks just to the right still
     * fall through to the add-keyframe handler. Mirrors the layout used
     * by {@link #renderSheetLabel}.
     */
    private boolean isLockIconHit(UIContext context, int y)
    {
        int x = this.keyframes.area.x + LOCK_ICON_X_OFFSET;

        return context.mouseX >= x
            && context.mouseX < x + LOCK_ICON_WIDTH
            && context.mouseY >= y
            && context.mouseY < y + this.trackHeight;
    }

    private boolean isPoseTabArrowHit(UIContext context, int y, int labelWidth)
    {
        int x = this.keyframes.area.x + labelWidth - 16;
        int minY = y + (int) this.trackHeight / 2 - 8;

        return context.mouseX >= x && context.mouseX < x + 16 && context.mouseY >= minY && context.mouseY < minY + 16;
    }

    private void togglePoseTab(UIKeyframeSheet parent)
    {
        if (this.expandedPoseTabs.contains(parent))
        {
            this.expandedPoseTabs.remove(parent);

            for (Map.Entry<UIKeyframeSheet, UIKeyframeSheet> entry : this.poseTabRoots.entrySet())
            {
                if (entry.getValue() == parent)
                {
                    entry.getKey().selection.clear();
                }
            }
        }
        else
        {
            this.expandedPoseTabs.add(parent);
        }
    }

    @Override
    public void postRender(UIContext context)
    {
        if (!this.elements.isEmpty())
        {
            BufferBuilder builder = Tessellator.getInstance().getBuffer();
            Matrix4f matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();

            this.renderLabels(context, builder, matrix, this.elements, 0, this.getDopeSheetY());
        }

        this.dopeSheet.renderScrollbar(context.batcher);
    }

    /* State recovery */

    @Override
    public void saveState(MapType extra)
    {
        extra.putDouble("track_height", this.trackHeight);
        extra.putDouble("scroll", this.dopeSheet.getScroll());
    }

    @Override
    public void restoreState(MapType extra)
    {
        this.setTrackHeight(extra.getDouble("track_height"));
        this.dopeSheet.setScroll(extra.getDouble("scroll"));
    }
}
