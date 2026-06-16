package mchorse.bbs_mod.ui.framework;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.importers.IImportPathProvider;
import mchorse.bbs_mod.importers.ImporterContext;
import mchorse.bbs_mod.importers.Importers;
import mchorse.bbs_mod.importers.types.IImporter;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.IFileDropListener;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.FFMpegUtils;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class UIScreen extends Screen implements IFileDropListener
{
    private UIBaseMenu menu;
    private UIRenderingContext context;

    /** Vanilla window scale at the moment the BBS screen opened. Captured
     *  as a {@code double} (not by reading {@code options.getGuiScale()})
     *  so we can losslessly roll back to whatever fractional value vanilla
     *  was on — including the auto-derived value when guiScale is "Auto" /
     *  0 — without ever mutating MC's option and triggering its
     *  onResolutionChanged callback. */
    private double lastScaleFactor;

    /** Set true while {@link #removed()} is executing. Lets
     *  {@link #resize(MinecraftClient, int, int)} skip its BBS-scale
     *  reapply during teardown — without this, the close flow re-pushes
     *  the BBS fractional scale right back onto the window, leaving the
     *  HUD rendered at the BBS scale (which is what makes the HUD look
     *  super tiny after closing). */
    private boolean removing;

    public static void open(UIBaseMenu menu)
    {
        MinecraftClient.getInstance().setScreen(new UIScreen(Text.empty(), menu));
    }

    public static UIBaseMenu getCurrentMenu()
    {
        Screen currentScreen = MinecraftClient.getInstance().currentScreen;

        if (currentScreen instanceof UIScreen uiScreen)
        {
            return uiScreen.menu;
        }

        return null;
    }

    public UIScreen(Text title, UIBaseMenu menu)
    {
        super(title);

        MinecraftClient mc = MinecraftClient.getInstance();

        this.menu = menu;
        this.context = new UIRenderingContext(new DrawContext(mc, mc.getBufferBuilders().getEntityVertexConsumers()));

        this.menu.context.setup(this.context);
    }

    public UIBaseMenu getMenu()
    {
        return this.menu;
    }

    public void update()
    {
        this.menu.update();
    }

    public void renderInWorld(WorldRenderContext context)
    {
        this.menu.renderInWorld(context);
    }

    @Override
    public void filesDragged(List<Path> paths)
    {
        super.filesDragged(paths);

        String[] filePaths = new String[paths.size()];
        int i = 0;

        for (Path path : paths)
        {
            filePaths[i] = path.toAbsolutePath().toString();

            i += 1;
        }

        this.acceptFilePaths(filePaths);
    }

    @Override
    public void removed()
    {
        /* Restore the exact pre-open scale factor and propagate the change
         * to the world / HUD / next screen. We never touched
         * options.getGuiScale() on open, so there's no integer-baseline
         * round-trip to undo — just put the window back where it was.
         *
         * Why this matters: the old code did
         *   options.setValue(baseline) → MC callback → window scale = int
         *   window.setScaleFactor(factor) → window scale = fractional
         * on open, and the inverse on close. Each leg fired
         * onResolutionChanged with a different scale, which triggered
         * back-to-back Screen.resize() calls at two different
         * scaledWidth/Height values (one ceil'd from the integer, one
         * ceil'd from the fraction). That subtly drifted the laid-out
         * panel sizes by a pixel or two on every cycle. The pixel-precise
         * restore here closes that loop. */
        MinecraftClient mc = MinecraftClient.getInstance();
        net.minecraft.client.util.Window window = mc.getWindow();

        /* Mark teardown so a re-entrant resize (e.g. from any framework
         * code that still pokes the screen between here and currentScreen
         * actually being null) doesn't put the BBS scale back. */
        this.removing = true;

        if (window != null)
        {
            window.setScaleFactor(this.lastScaleFactor);
        }

        /* Deliberately NOT calling {@code mc.onResolutionChanged()} here:
         * onResolutionChanged eagerly does {@code currentScreen.resize(...)}
         * and at this point in MC's setScreen flow {@code currentScreen}
         * is still this BBS screen (MC clears it only after removed()
         * returns). That resize would re-enter {@link #resize} and the
         * F11-stickiness fix there would helpfully re-apply the BBS
         * scale — clobbering the vanilla restore we just did, and
         * leaving the HUD rendered at the BBS scale (tiny). The HUD
         * picks up scale changes from {@code window.scaledWidth/Height}
         * each frame, so the {@code setScaleFactor} above is enough. */

        super.removed();

        this.menu.onClose(null);

        if (this.menu.canHideHUD())
        {
            mc.options.hudHidden = false;
        }
    }

    @Override
    public void onDisplayed()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        net.minecraft.client.util.Window window = mc.getWindow();

        /* Snapshot the live window scale (double, not the int option) so
         * removed() can restore it exactly. */
        this.lastScaleFactor = window != null ? window.getScaleFactor() : 1.0D;

        /* Push the BBS fractional scale directly into the window.
         * applyBBSGUIScale only touches window.setScaleFactor + the
         * current-screen resize — it does NOT mutate
         * options.getGuiScale(), so MC's SimpleOption callback never
         * fires and we don't get a hidden onResolutionChanged sneaking
         * an integer scale in between our setScaleFactor calls. */
        BBSModClient.applyBBSGUIScale();

        super.onDisplayed();

        this.menu.onOpen(null);

        if (this.menu.canHideHUD())
        {
            mc.options.hudHidden = true;
        }
    }

    @Override
    public boolean shouldPause()
    {
        return this.menu.canPause();
    }

    @Override
    protected void init()
    {
        super.init();

        this.menu.resize(this.width, this.height);
    }

    @Override
    public void resize(MinecraftClient client, int width, int height)
    {
        /* MC's resolution-changed flow (F11 fullscreen toggle, window
         * resize, monitor swap, etc.) recomputes the window scale from
         * the integer {@code options.getGuiScale()} value and calls us
         * here with the resulting scaled dimensions — completely
         * ignoring our BBS fractional factor. On F11 in particular the
         * fullscreen framebuffer is much larger than the windowed one,
         * so MC's auto-derived integer scale jumps several steps up,
         * making the BBS UI balloon.
         *
         * Detect the mismatch and put our scale back. We re-read
         * scaledWidth/Height after {@code setScaleFactor} so the
         * subsequent {@code super.resize} call lays the screen out at
         * the BBS dimensions, not the integer ones MC handed us. */
        net.minecraft.client.util.Window window = client.getWindow();
        double desired = BBSModClient.getGUIScaleFactor();

        /* Skip the BBS-scale reapply when the screen is being torn down.
         * Otherwise the close path (onResolutionChanged-driven resize, or
         * any other late resize tick) would helpfully restore the BBS
         * scale to a screen that's about to be discarded — which then
         * leaks into the HUD rendered behind it, making the HUD render
         * at the BBS scale instead of the vanilla one. */
        if (!this.removing && window != null && Math.abs(window.getScaleFactor() - desired) > 0.001D)
        {
            window.setScaleFactor(desired);
            width = window.getScaledWidth();
            height = window.getScaledHeight();
        }

        super.resize(client, width, height);

        this.menu.resize(width, height);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        return this.menu.mouseClicked((int) mouseX, (int) mouseY, button);
    }

    public void setHorizontal(double horizontal)
    {
        this.menu.context.mouseWheelHorizontal = horizontal;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double verticalAmount)
    {
        return this.menu.mouseScrolled((int) mouseX, (int) mouseY, verticalAmount);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button)
    {
        return this.menu.mouseReleased((int) mouseX, (int) mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers)
    {
        return this.menu.handleKey(keyCode, scanCode, BBSRendering.lastAction, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers)
    {
        return this.menu.handleKey(keyCode, scanCode, GLFW.GLFW_RELEASE, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers)
    {
        this.menu.handleTextInput(chr);

        return true;
    }

    @Override
    public void renderBackground(DrawContext context)
    {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta)
    {
        super.render(context, mouseX, mouseY, delta);

        this.menu.context.setTransition(this.client.getTickDelta());
        this.menu.renderMenu(this.context, mouseX, mouseY);
        this.menu.context.render.executeRunnables();
    }

    @Override
    public void acceptFilePaths(String[] paths)
    {
        if (this.menu != null)
        {
            if (!FFMpegUtils.checkFFMPEG())
            {
                this.menu.context.notifyError(UIKeys.IMPORTER_FFMPEG_NOTIFICATION);

                return;
            }

            File directory = null;
            boolean open = true;

            for (IImportPathProvider provider : this.menu.getRoot().getChildren(IImportPathProvider.class))
            {
                directory = provider.getImporterPath();

                if (directory != null)
                {
                    open = false;

                    break;
                }
            }

            List<File> files = new ArrayList<>();

            for (String path : paths)
            {
                File file = new File(path);

                if (file.exists())
                {
                    files.add(file);
                }
            }

            ImporterContext context = new ImporterContext(files, directory);

            for (IImporter importer : Importers.getImporters())
            {
                if (importer.canImport(context))
                {
                    importer.importFiles(context);

                    if (open)
                    {
                        UIUtils.openFolder(context.getDestination(importer));
                    }

                    this.menu.context.notifySuccess(UIKeys.IMPORTER_SUCCESS_NOTIFICATION.format(importer.getName()));

                    return;
                }
            }
        }
    }
}