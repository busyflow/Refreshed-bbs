package mchorse.bbs_mod.ui.dashboard;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.OrbitCamera;
import mchorse.bbs_mod.camera.controller.OrbitCameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.cubic.ik.ModelIKDebug;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsDebug;
import mchorse.bbs_mod.events.register.RegisterDashboardPanelsEvent;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.IFlightSupported;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.dashboard.textures.UITextureManagerPanel;
import mchorse.bbs_mod.ui.dashboard.utils.UIGraphPanel;
import mchorse.bbs_mod.ui.dashboard.utils.UIOrbitCamera;
import mchorse.bbs_mod.ui.dashboard.utils.UIOrbitCameraKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.background.UIThemeOverlayPanel;
import mchorse.bbs_mod.ui.framework.UIRenderingContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.ui.selectors.UISelectorsOverlayPanel;
import mchorse.bbs_mod.ui.utility.UIUtilityOverlayPanel;
import mchorse.bbs_mod.ui.utility.audio.UIAudioEditorPanel;
import mchorse.bbs_mod.ui.utils.UIChalkboard;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public class UIDashboard extends UIBaseMenu
{
    private UIDashboardPanels panels;

    public UIIcon settings;
    public UIIcon selectors;
    public UIIcon theme;

    /* Camera data */
    public final UIOrbitCamera orbitUI = new UIOrbitCamera();
    public final UIOrbitCameraKeys orbitKeysUI = new UIOrbitCameraKeys(this);
    public final OrbitCamera orbit = this.orbitUI.orbit;
    public final OrbitCameraController camera = new OrbitCameraController(this.orbit, 5);

    private UISettingsOverlayPanel settingsPanel;
    private Perspective lastPerspective = Perspective.FIRST_PERSON;

    private UIChalkboard chalkboard;

    public UIDashboard()
    {
        super();

        this.orbitUI.setControl(true);

        /* Setup panels */
        this.panels = new UIDashboardPanels();
        this.panels.getEvents().register(UIDashboardPanels.PanelEvent.class, (e) ->
        {
            this.orbitUI.setControl(this.panels.isFlightSupported());

            if (this.panels.panel instanceof IFlightSupported panel)
            {
                this.orbit.setFovRoll(panel.supportsRollFOVControl());
            }

            this.copyCurrentEntityCamera();
        });
        this.panels.full(this.viewport);
        this.registerPanels();

        BBSMod.events.post(new RegisterDashboardPanelsEvent(this));

        this.main.add(this.panels);

        this.settingsPanel = new UISettingsOverlayPanel();

        this.settings = new UIIcon(Icons.SETTINGS, (b) ->
        {
            /* Wider than the old single-column panel so the new sidebar
             * (search + category list) and the detail pane both fit. */
            UIOverlay.addOverlay(this.context, this.settingsPanel, 480, 460);
        });
        this.settings.tooltip(UIKeys.CONFIG_TITLE, Direction.TOP);
        this.selectors = new UIIcon(Icons.PROPERTIES, (b) ->
        {
            UIOverlay.addOverlayRight(this.context, new UISelectorsOverlayPanel(), 240);
        });
        this.selectors.tooltip(UIKeys.SELECTORS_TITLE, Direction.TOP);
        this.theme = new UIIcon(Icons.COLOR, (b) ->
        {
            UIOverlay.addOverlay(this.context, new UIThemeOverlayPanel(), 280, 370);
        });
        this.theme.tooltip(IKey.raw("Theme"), Direction.TOP);
        this.chalkboard = new UIChalkboard();
        this.chalkboard.full(this.getRoot());

        this.panels.pinned.add(this.settings, this.selectors, this.theme);
        this.getRoot().prepend(this.orbitUI);
        this.getRoot().add(this.orbitKeysUI);
        this.getRoot().add(this.chalkboard);

        /* Register keys */
        IKey category = UIKeys.DASHBOARD_CATEGORY;

        this.main.keys().register(Keys.CYCLE_PANELS, this::cyclePanels).category(category);
        this.overlay.keys().register(Keys.TOGGLE_VISIBILITY, () ->
        {
            if (this.panels.panel.canToggleVisibility())
            {
                this.main.toggleVisible();
                this.resize(this.width, this.height);

                if (!this.main.isVisible() && this.panels.panel instanceof UIFilmPanel)
                {
                    UIFilmPanel.applyExportSizeToBBS();
                }
            }
        }).category(category);
        this.overlay.keys().register(Keys.TOGGLE_DEBUG, () ->
        {
            boolean enabled = !(ModelIKDebug.enabled || ModelPhysicsDebug.enabled);

            ModelIKDebug.enabled = enabled;
            ModelPhysicsDebug.enabled = enabled;
        }).category(category);
        this.overlay.keys().register(Keys.OPEN_UTILITY_PANEL, () ->
        {
            if (UIOverlay.has(this.context))
            {
                return;
            }

            UIOverlay.addOverlay(this.context, new UIUtilityOverlayPanel(UIKeys.UTILITY_TITLE, null), 240, 160);
        });

        /* Ctrl+= / Ctrl+- — global BBS UI scale hotkeys. Registered on
         * overlay so they fire whether the main panel is visible or hidden;
         * repeatable so holding ramps the scale. */
        this.overlay.keys().register(Keys.UI_SCALE_INCREASE, () -> this.adjustUIScale(+1)).category(category);
        this.overlay.keys().register(Keys.UI_SCALE_DECREASE, () -> this.adjustUIScale(-1)).category(category);

        this.showAnnoyingPopups();
    }

    /**
     * Bump the BBS UI scale by {@code delta} steps, clamped to {@code 0..15}.
     * Each step is a true ±10% change in rendered size centered at step 10
     * (= effective scale 2.0, the visual size of the previous MC-gui-scale-2
     * default); step 0 still means "auto / use Minecraft's GUI scale".
     *
     * <p>Unlike the previous integer-only implementation, the new fractional
     * scaling pushes a {@code double} straight into {@link
     * net.minecraft.client.util.Window#setScaleFactor(double)} via {@link
     * BBSModClient#applyBBSGUIScale()}, so every press visibly changes the
     * UI by 10% — there are no integer rounding ties any more.
     *
     * <p>Re-applies the scale immediately so the UI resizes on the next
     * frame without needing to reopen the dashboard.
     */
    private void adjustUIScale(int delta)
    {
        if (BBSSettings.userIntefaceScale == null)
        {
            return;
        }

        /* Per-panel resize override: when the user has unlocked the film
         * layout and parked their cursor over one of the docked panels,
         * Ctrl+= / Ctrl+- should grow/shrink that panel instead of the
         * whole UI. The film panel returns true only when it actually
         * consumed the press (layout unlocked AND a panel is under the
         * mouse AND at least one splitter moved); in every other case it
         * returns false and the normal global-scale path runs. This keeps
         * the global hotkey behaviour intact for: locked layouts, mouse
         * outside any docked panel, splitter ratios already pinned at
         * 0.05/0.95, and any non-film panel (utility, audio editor, etc). */
        if (this.panels != null && this.panels.panel instanceof UIFilmPanel filmPanel
            && filmPanel.adjustHoveredPanelSize(delta))
        {
            return;
        }

        int min = 0;
        int max = 15;
        int current = BBSSettings.userIntefaceScale.get();
        int next = Math.max(min, Math.min(max, current + delta));

        if (next == current)
        {
            return;
        }

        BBSSettings.userIntefaceScale.set(next);

        /* Push the new fractional factor through the same path
         * UIScreen.onDisplayed uses, so the change takes effect this
         * frame instead of waiting for the next dashboard open. */
        try
        {
            BBSModClient.applyBBSGUIScale();
        }
        catch (Exception ignored)
        {
            /* Resize can throw in odd window states (minimised, fullscreen
             * transition) — don't let it propagate and break the dashboard. */
        }
    }

    private void showAnnoyingPopups()
    {
        if (BBSRendering.isOptifinePresent())
        {
            UIOverlay.addOverlay(this.context, new UIMessageOverlayPanel(
                UIKeys.DASHBOARD_OPTIFINE_EW_TITLE,
                UIKeys.DASHBOARD_OPTIFINE_EW_DESCRIPTION
            ));
        }
    }

    public void copyCurrentEntityCamera()
    {
        Entity cameraEntity = MinecraftClient.getInstance().getCameraEntity();
        Vec3d eyePos = cameraEntity.getEyePos();
        Camera camera = new Camera();

        camera.position.set(eyePos.getX(), eyePos.getY(), eyePos.getZ());
        camera.rotation.set(MathUtils.toRad(cameraEntity.getPitch()), MathUtils.toRad(cameraEntity.getHeadYaw() - 180), 0);
        camera.fov = MathUtils.toRad(MinecraftClient.getInstance().options.getFov().getValue().floatValue());

        this.orbit.setup(camera);
        this.camera.setup(BBSModClient.getCameraController().camera, 0F);
    }

    private void cyclePanels()
    {
        List<UIDashboardPanel> panels = this.panels.panels;

        int direction = Window.isShiftPressed() ? -1 : 1;
        int index = panels.indexOf(this.panels.panel);
        int newIndex = MathUtils.cycler(index + direction, panels);

        this.setPanel(panels.get(newIndex));
        UIUtils.playClick();
    }

    public UIDashboardPanels getPanels()
    {
        return this.panels;
    }

    @Override
    public boolean canPause()
    {
        return this.panels.panel != null && this.panels.panel.canPause();
    }

    @Override
    public boolean canRefresh()
    {
        return this.panels.panel != null && this.panels.panel.canRefresh();
    }

    @Override
    protected boolean shouldRenderEditorBackground()
    {
        return this.panels == null || this.panels.panel == null || !this.panels.panel.usesWorldBackground();
    }

    @Override
    public void onOpen(UIBaseMenu oldMenu)
    {
        super.onOpen(oldMenu);

        this.lastPerspective = MinecraftClient.getInstance().options.getPerspective();

        MinecraftClient.getInstance().options.setPerspective(Perspective.FIRST_PERSON);

        if (oldMenu != this)
        {
            this.panels.open();
            this.setPanel(this.panels.panel);
        }

        BBSModClient.getCameraController().add(this.camera);
    }

    @Override
    public void onClose(UIBaseMenu nextMenu)
    {
        super.onClose(nextMenu);

        if (nextMenu != this)
        {
            this.panels.close();
        }

        this.orbit.reset();
        BBSModClient.getCameraController().remove(this.camera);

        MinecraftClient.getInstance().options.setPerspective(this.lastPerspective);
    }

    @Override
    protected void closeMenu()
    {
        super.closeMenu();

        if (!this.main.isVisible())
        {
            this.main.setVisible(true);
        }
    }

    protected void registerPanels()
    {
        this.panels.registerPanel(new UIMorphingPanel(this), UIKeys.MORPHING_TITLE, Icons.MORPH);
        this.panels.registerPanel(new UIFilmPanel(this), UIKeys.FILM_TITLE, Icons.FILM);
        this.panels.registerPanel(new UIModelBlockPanel(this), UIKeys.MODEL_BLOCKS_TITLE, Icons.BLOCK);
        this.panels.registerPanel(new UIParticleSchemePanel(this), UIKeys.PANELS_PARTICLES, Icons.PARTICLE).marginLeft(10);
        this.panels.registerPanel(new UITextureManagerPanel(this), UIKeys.TEXTURES_TOOLTIP, Icons.MATERIAL);
        this.panels.registerPanel(new UIAudioEditorPanel(this), UIKeys.AUDIO_TITLE, Icons.SOUND);
        this.panels.registerPanel(new UIGraphPanel(this), UIKeys.GRAPH_TOOLTIP, Icons.GRAPH);

        if (FabricLoader.getInstance().isDevelopmentEnvironment())
        {
            this.panels.registerPanel(new UIDebugPanel(this), IKey.raw("Sandbox"), Icons.CODE);
        }

        this.setPanel(this.getPanel(UIFilmPanel.class));
    }

    public <T> T getPanel(Class<T> clazz)
    {
        return this.panels.getPanel(clazz);
    }

    public void setPanel(UIDashboardPanel panel)
    {
        this.panels.setPanel(panel);
    }

    @Override
    public void update()
    {
        super.update();

        if (this.panels.panel != null)
        {
            this.panels.panel.update();
        }
    }

    @Override
    protected void preRenderMenu(UIRenderingContext context)
    {
        if (!this.main.isVisible())
        {
            if (this.panels.panel != null)
            {
                this.panels.panel.renderPanelBackground(this.context);
            }

            return;
        }

        if (this.panels.panel != null && this.panels.panel.usesWorldBackground())
        {
            return;
        }

        if (this.panels.panel != null && this.panels.panel.needsBackground())
        {
            return;
        }
        else
        {
            context.batcher.gradientVBox(0, 0, this.width, this.height / 8, Colors.A25, 0);
            context.batcher.gradientVBox(0, this.height - this.height / 8, this.width, this.height, 0, Colors.A25);
        }
    }

    /**
     * Ambient backdrop layer painted on top of the flat colour / wallpaper
     * but behind every panel — so it only shows in the gaps, exactly the
     * "desktop wallpaper" region. Gives the dashboard the depth of a
     * standalone app: a soft overhead spotlight, two slow-drifting accent
     * auroras tinted by the user's {@link BBSSettings#primaryColor}, and a
     * vignette that frames the work area so panels and buttons read as raised
     * surfaces floating above it.
     */
    private void renderAmbience(UIRenderingContext context)
    {
        int w = this.width;
        int h = this.height;

        if (w <= 0 || h <= 0)
        {
            return;
        }

        int accent = BBSSettings.primaryColor.get() & Colors.RGB;
        /* Seconds since load, wrapped — drives a lazy drift so the auroras
         * breathe instead of sitting static. Time-based (not tick-based) so
         * it stays smooth regardless of game tick rate or pause state. */
        float t = (System.currentTimeMillis() % 100000L) / 1000F;

        float min = Math.min(w, h);
        float drift = min * 0.06F;

        float r1 = min * 0.85F;
        float x1 = w * 0.26F + (float) Math.cos(t * 0.18F) * drift;
        float y1 = h * 0.30F + (float) Math.sin(t * 0.22F) * drift;

        float r2 = min * 0.95F;
        float x2 = w * 0.80F + (float) Math.cos(t * 0.15F + 1.7F) * drift;
        float y2 = h * 0.74F + (float) Math.sin(t * 0.19F + 0.9F) * drift;

        /* Two large accent auroras drifting on offset sine paths. */
        context.batcher.radialGradient(x1, y1, r1, withAlpha(accent, 0x20), withAlpha(accent, 0));
        context.batcher.radialGradient(x2, y2, r2, withAlpha(accent, 0x1A), withAlpha(accent, 0));

        /* Soft overhead spotlight — a cool wash bleeding down from the top
         * edge, like a window catching ambient room light. */
        context.batcher.radialGradient(w * 0.5F, -h * 0.18F, min * 1.15F, withAlpha(0xffffff, 0x12), withAlpha(0xffffff, 0));

        /* Vignette: ease all four edges into shadow so the lit centre — and
         * the panels floating on it — gain separation and depth. */
        int edge = 0x66000000;
        int v = Math.max(24, (int) (h * 0.16F));
        int hStrip = Math.max(24, (int) (w * 0.12F));

        context.batcher.gradientVBox(0, 0, w, v, edge, 0);
        context.batcher.gradientVBox(0, h - v, w, h, 0, edge);
        context.batcher.gradientHBox(0, 0, hStrip, h, edge, 0);
        context.batcher.gradientHBox(w - hStrip, 0, w, h, 0, edge);
    }

    private static int withAlpha(int rgb, int alpha)
    {
        return (alpha << 24) | (rgb & Colors.RGB);
    }

    @Override
    public void startRenderFrame(float tickDelta)
    {
        super.startRenderFrame(tickDelta);

        if (this.panels.panel != null)
        {
            this.panels.panel.startRenderFrame(tickDelta);
        }
    }

    public void renderInWorld(WorldRenderContext context)
    {
        super.renderInWorld(context);

        if (this.panels.panel != null)
        {
            this.panels.panel.renderInWorld(context);
        }
    }
}
