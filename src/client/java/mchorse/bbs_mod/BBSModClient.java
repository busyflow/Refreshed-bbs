package mchorse.bbs_mod;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.audio.SoundManager;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.misc.CurveClientClip;
import mchorse.bbs_mod.camera.clips.misc.TrackerClientClip;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.renderer.GlobalModelBlockRegistry;
import mchorse.bbs_mod.client.renderer.ModelBlockEntityRenderer;
import mchorse.bbs_mod.client.renderer.entity.ActorEntityRenderer;
import mchorse.bbs_mod.client.renderer.entity.GunProjectileEntityRenderer;
import mchorse.bbs_mod.client.renderer.item.GunItemRenderer;
import mchorse.bbs_mod.client.renderer.item.ModelBlockItemRenderer;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.events.register.RegisterClientSettingsEvent;
import mchorse.bbs_mod.events.register.RegisterL10nEvent;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.WorldFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.LabelFormRenderer;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.FramebufferManager;
import mchorse.bbs_mod.graphics.texture.TextureManager;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.items.GunZoom;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.particles.ParticleManager;
import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.resources.packs.URLError;
import mchorse.bbs_mod.resources.packs.URLRepository;
import mchorse.bbs_mod.resources.packs.URLSourcePack;
import mchorse.bbs_mod.resources.packs.URLTextureErrorCallback;
import mchorse.bbs_mod.selectors.EntitySelectors;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEditorMenu;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.ui.utils.keys.KeybindSettings;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.ScreenshotRecorder;
import mchorse.bbs_mod.utils.VideoRecorder;
import mchorse.bbs_mod.utils.WorldExportWindowSession;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.MinecraftSourcePack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.impl.client.rendering.BlockEntityRendererRegistryImpl;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.Collections;
import java.util.List;

public class BBSModClient implements ClientModInitializer
{
    private static TextureManager textures;
    private static FramebufferManager framebuffers;
    private static SoundManager sounds;
    private static L10n l10n;

    private static ModelManager models;
    private static FormCategories formCategories;
    private static ScreenshotRecorder screenshotRecorder;
    private static VideoRecorder videoRecorder;
    private static EntitySelectors selectors;

    private static ParticleManager particles;

    private static KeyBinding keyDashboard;
    private static KeyBinding keyItemEditor;
    private static KeyBinding keyPlayFilm;
    private static KeyBinding keyPauseFilm;
    private static KeyBinding keyRecordReplay;
    private static KeyBinding keyRecordVideo;
    private static KeyBinding keyPlayFilmAndRecord;
    private static KeyBinding keyOpenReplays;
    private static KeyBinding keyOpenMorphing;
    private static KeyBinding keyDemorph;
    private static KeyBinding keyTeleport;
    private static KeyBinding keyZoom;
    /** Press to flip ModernUI's text engine between smooth (IGNORE_ALL) and
     *  vanilla-fallback (KEEP_ALL). Default binding F8 â€” chosen because
     *  F8 has no vanilla MC binding so users won't collide on first install. */
    private static KeyBinding keyToggleSmoothFont;

    private static UIDashboard dashboard;

    private static CameraController cameraController = new CameraController();
    private static ModelBlockItemRenderer modelBlockItemRenderer = new ModelBlockItemRenderer();
    private static GunItemRenderer gunItemRenderer = new GunItemRenderer();
    private static Films films;
    private static GunZoom gunZoom;
    private static String playFilmAndRecordFilmId;
    private static boolean playFilmAndRecordPlaybackSeen;
    private static boolean playFilmAndRecordSeekFirstPersonStart;
    private boolean updatedFilmsEndWorldThisTick;

    private static PendingVideoExportState pendingVideoExportState = PendingVideoExportState.NONE;
    private static long pendingVideoExportStartAtMs;
    private static int pendingVideoExportWidth;
    private static int pendingVideoExportHeight;
    private static final WorldExportWindowSession worldExportWindowSession = new WorldExportWindowSession();

    private static float originalFramebufferScale;

    private enum PendingVideoExportState
    {
        NONE,
        VIDEO_DELAY,
        FILM_WAIT_FIRST_TICK,
        FILM_DELAY_PAUSED
    }

    private static class VideoSize
    {
        private final int width;
        private final int height;

        private VideoSize(int width, int height)
        {
            this.width = width;
            this.height = height;
        }
    }

    public static TextureManager getTextures()
    {
        return textures;
    }

    public static FramebufferManager getFramebuffers()
    {
        return framebuffers;
    }

    public static SoundManager getSounds()
    {
        return sounds;
    }

    public static L10n getL10n()
    {
        return l10n;
    }

    public static ModelManager getModels()
    {
        return models;
    }

    public static FormCategories getFormCategories()
    {
        return formCategories;
    }

    public static ScreenshotRecorder getScreenshotRecorder()
    {
        return screenshotRecorder;
    }

    public static VideoRecorder getVideoRecorder()
    {
        return videoRecorder;
    }

    public static void updateScopedSmoothFont()
    {
        updateScopedSmoothFont(MinecraftClient.getInstance());
    }

    public static void updateScopedSmoothFont(MinecraftClient mc)
    {
        boolean enabled = shouldUseSmoothFont(mc);

        mchorse.bbs_mod.client.font.ModernUIFontToggle.setEnabled(enabled);
    }

    private static boolean shouldUseSmoothFont(MinecraftClient mc)
    {
        if (mc == null)
        {
            return false;
        }

        if (videoRecorder != null && videoRecorder.isRecording())
        {
            return false;
        }

        if (pendingVideoExportState != PendingVideoExportState.NONE)
        {
            return false;
        }

        return mc.currentScreen instanceof UIScreen;
    }

    public static EntitySelectors getSelectors()
    {
        return selectors;
    }

    public static ParticleManager getParticles()
    {
        return particles;
    }

    public static CameraController getCameraController()
    {
        return cameraController;
    }

    public static Films getFilms()
    {
        return films;
    }

    public static GunZoom getGunZoom()
    {
        return gunZoom;
    }

    public static KeyBinding getKeyZoom()
    {
        return keyZoom;
    }

    public static KeyBinding getKeyRecordVideo()
    {
        return keyRecordVideo;
    }

    public static boolean isVideoExportDelayPending()
    {
        return pendingVideoExportState != PendingVideoExportState.NONE;
    }

    public static long getVideoExportDelayRemainingMs()
    {
        if (!isVideoExportDelayPending())
        {
            return 0L;
        }

        return Math.max(0L, pendingVideoExportStartAtMs - System.currentTimeMillis());
    }

    /** Returns the dashboard without creating it. Used to avoid creating UI when handling keys (e.g. F6) before user has opened BBS. */
    public static UIDashboard getDashboardIfCreated()
    {
        return dashboard;
    }

    public static UIDashboard getDashboard()
    {
        if (dashboard == null)
        {
            dashboard = new UIDashboard();
        }

        return dashboard;
    }

    /**
     * Fractional BBS UI scale factor â€” what we actually feed to
     * {@link Window#setScaleFactor(double)} when a BBS screen is open.
     *
     * <p>Step 0 â‡’ fall back to Minecraft's own integer gui scale (as a
     * double) so users who don't want BBS to manage scaling get vanilla
     * behaviour. Steps 1..15 map to {@code 2.0 * 1.10^(step - 10)}, so
     * step 10 â‡’ 2.0 (the visual size of the previous MC-gui-scale-2
     * default) and each Â±1 press is a Â±10% change in apparent size.
     *
     * <p>The result is clamped to keep the logical GUI at least 320x240
     * (Minecraft's hard floor) and at least 0.5 on the low end so text
     * rendering doesn't fall apart. The 320x240 cap is computed against
     * the live framebuffer size, so the high end can't make the UI
     * smaller than MC can render â€” meaning the {@code 1..15} range
     * always behaves sensibly regardless of window size.
     */
    public static double getGUIScaleFactor()
    {
        int step = BBSSettings.userIntefaceScale.get();
        MinecraftClient mc = MinecraftClient.getInstance();

        if (step == 0)
        {
            return mc.options.getGuiScale().getValue();
        }

        double factor = 2.0D * Math.pow(1.10D, step - 10);

        /* Honour MC's 320x240 logical-minimum floor so very large scales
         * on small windows don't blow up rendering. The window may not
         * exist yet during very early init â€” fall back to the raw value. */
        Window window = mc.getWindow();

        if (window != null)
        {
            double maxByWidth = window.getFramebufferWidth() / 320.0D;
            double maxByHeight = window.getFramebufferHeight() / 240.0D;
            double maxScale = Math.max(1.0D, Math.min(maxByWidth, maxByHeight));

            factor = Math.min(factor, maxScale);
        }

        return Math.max(0.5D, factor);
    }

    /**
     * Integer rounding of {@link #getGUIScaleFactor()} suitable for
     * sizing pixel/framebuffer buffers. Ceils so the buffer always has
     * enough pixels to cover the rendered area â€” minor overshoot is
     * fine, undershoot would crop content.
     */
    public static int getGUIScale()
    {
        return Math.max(1, (int) Math.ceil(getGUIScaleFactor()));
    }

    /**
     * Apply the BBS fractional scale to the active window so the UI
     * actually renders at {@link #getGUIScaleFactor()}.
     *
     * <p>We <em>only</em> touch {@link Window#setScaleFactor(double)} and
     * then re-resize the current screen at the resulting scaled
     * dimensions. We deliberately do <strong>not</strong> mutate
     * {@code mc.options.getGuiScale()}: that SimpleOption has a vanilla
     * callback that fires {@code onResolutionChanged()}, which itself
     * calls {@code window.setScaleFactor(integerScale)} and resizes the
     * screen at the integer scale â€” a hidden second resize that would
     * race our explicit fractional one and drift layout by a pixel or
     * two each open/close cycle. By leaving the option alone we keep
     * vanilla's idea of "the scale" pinned to its original value, so
     * {@link #UIScreen#removed} can hand control back by just calling
     * {@code onResolutionChanged} and getting a clean restore.</p>
     *
     * <p>Safe to call when no screen is open; the screen-resize step
     * is skipped.</p>
     */
    public static void applyBBSGUIScale()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        Window window = mc.getWindow();

        if (window == null)
        {
            return;
        }

        double factor = getGUIScaleFactor();

        window.setScaleFactor(factor);

        /* Only re-flow a screen that has already been laid out once. MC's
         * {@code setScreen} fires {@code onDisplayed()} BEFORE
         * {@code init(client, w, h)} â€” so when this method is called from
         * {@link UIScreen#onDisplayed} the new screen's {@code width} is
         * still 0 and MC will call init at the new scale on the very next
         * line of setScreen. Triggering our own resize in that window
         * causes a double init: one here (clearing+rebuilding the entire
         * UI tree) and one from MC right after. The user sees this as the
         * "UI resets / resizes every time I open BBS" flicker â€” even
         * though the final scale is exactly what they picked with
         * Ctrl+= / Ctrl+-.
         *
         * The {@code width > 0} guard skips that wasted init while still
         * allowing the Ctrl+= / Ctrl+- hotkey path to refresh a live
         * screen, since at that point init has long since run. */
        if (mc.currentScreen != null && mc.currentScreen.width > 0)
        {
            mc.currentScreen.resize(mc, window.getScaledWidth(), window.getScaledHeight());
        }
    }

    public static float getOriginalFramebufferScale()
    {
        return Math.max(originalFramebufferScale, 1);
    }

    public static ModelProperties getItemStackProperties(ItemStack stack)
    {
        ModelBlockItemRenderer.Item item = modelBlockItemRenderer.get(stack);

        if (item != null)
        {
            return item.entity.getProperties();
        }

        GunItemRenderer.Item gunItem = gunItemRenderer.get(stack);

        if (gunItem != null)
        {
            return gunItem.properties;
        }

        return null;
    }

    public static void onEndKey(long window, int key, int scancode, int action, int modifiers, CallbackInfo info)
    {
        if (action != GLFW.GLFW_PRESS)
        {
            return;
        }

        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        if (player == null || MinecraftClient.getInstance().currentScreen != null)
        {
            return;
        }

        Morph morph = Morph.getMorph(player);

        /* Animation state trigger */
        if (morph != null && morph.getForm() != null && morph.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_MORPH);
            form.playState(state);
        }))
            return;

        /* Animation state trigger for items*/
        ModelProperties main = getItemStackProperties(player.getStackInHand(Hand.MAIN_HAND));
        ModelProperties offhand = getItemStackProperties(player.getStackInHand(Hand.OFF_HAND));

        if (main != null && main.getForm() != null && main.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_MAIN_HAND_ITEM);
            form.playState(state);
        }))
            return;

        if (offhand != null && offhand.getForm() != null && offhand.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_OFF_HAND_ITEM);
            form.playState(state);
        }))
            return;

        /* Change form based on the hotkey */
        for (Form form : BBSModClient.getFormCategories().getRecentForms().getCategories().get(0).getForms())
        {
            if (form.hotkey.get() == key)
            {
                ClientNetwork.sendPlayerForm(form);

                return;
            }
        }

        for (UserFormCategory category : BBSModClient.getFormCategories().getUserForms().categories)
        {
            for (Form form : category.getForms())
            {
                if (form.hotkey.get() == key)
                {
                    ClientNetwork.sendPlayerForm(form);

                    return;
                }
            }
        }
    }

    @Override
    public void onInitializeClient()
    {
        AssetProvider provider = BBSMod.getProvider();

        textures = new TextureManager(provider);
        framebuffers = new FramebufferManager();
        sounds = new SoundManager(provider);
        l10n = new L10n();
        l10n.register((lang) -> Collections.singletonList(Link.assets("strings/" + lang + ".json")));
        l10n.reload();

        BBSMod.events.post(new RegisterL10nEvent(l10n));

        File parentFile = BBSMod.getSettingsFolder().getParentFile();

        particles = new ParticleManager(() -> new File(BBSMod.getAssetsFolder(), "particles"));

        models = new ModelManager(provider);
        formCategories = new FormCategories();
        screenshotRecorder = new ScreenshotRecorder(new File(parentFile, "screenshots"));
        videoRecorder = new VideoRecorder();
        selectors = new EntitySelectors();
        selectors.read();
        films = new Films();

        BBSResources.init();

        /* The smooth-font path is provided by ModernUI-MC (declared in
         * build.gradle, lives in libs/). ModernUI installs its text engine
         * globally during its own client init; BBS doesn't need to bootstrap
         * anything here. The F8 keybind below flips ModernUI's
         * mDefaultFontBehavior between IGNORE_ALL (smooth) and KEEP_ALL
         * (vanilla-fallback) and calls Config.TEXT.reload() to apply
         * without a restart â€” see ModernUIFontToggle. */

        URLRepository repository = new URLRepository(new File(parentFile, "url_cache"));

        provider.register(new URLSourcePack("http", repository));
        provider.register(new URLSourcePack("https", repository));

        KeybindSettings.registerClasses();

        BBSMod.setupConfig(Icons.KEY_CAP, "keybinds", new File(BBSMod.getSettingsFolder(), "keybinds.json"), KeybindSettings::register);

        BBSMod.events.post(new RegisterClientSettingsEvent());

        BBSSettings.language.postCallback((v, f) -> reloadLanguage(getLanguageKey()));
        BBSSettings.editorSeconds.postCallback((v, f) ->
        {
            if (dashboard != null && dashboard.getPanels().panel instanceof UIFilmPanel panel)
            {
                panel.fillData();
            }
        });

        BBSSettings.tooltipStyle.modes(
            UIKeys.ENGINE_TOOLTIP_STYLE_LIGHT,
            UIKeys.ENGINE_TOOLTIP_STYLE_DARK
        );

        BBSSettings.keystrokeMode.modes(
            UIKeys.ENGINE_KEYSTROKES_POSITION_AUTO,
            UIKeys.ENGINE_KEYSTROKES_POSITION_BOTTOM_LEFT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_BOTTOM_RIGHT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_TOP_RIGHT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_TOP_LEFT
        );

        BBSSettings.rotate3dSphereMode.modes(
            UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_TRACKBALL,
            UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_ARCBALL
        );

        BBSSettings.translateHotkeyOrder
            .labels(
                UIKeys.TRANSFORMS_TARGET_SCREEN,
                IKey.constant("X"),
                IKey.constant("Y"),
                IKey.constant("Z")
            )
            .colors(0, Colors.A100 | Colors.RED, Colors.A100 | Colors.GREEN, Colors.A100 | Colors.BLUE);

        BBSSettings.scaleHotkeyOrder
            .labels(
                IKey.constant("X"),
                IKey.constant("Y"),
                IKey.constant("Z")
            )
            .colors(Colors.A100 | Colors.RED, Colors.A100 | Colors.GREEN, Colors.A100 | Colors.BLUE);

        BBSSettings.rotateHotkeyOrder
            .labels(
                UIKeys.TRANSFORMS_TARGET_VIEW,
                UIKeys.TRANSFORMS_TARGET_SPHERE,
                IKey.constant("X"),
                IKey.constant("Y"),
                IKey.constant("Z")
            )
            .colors(0, 0, Colors.A100 | Colors.RED, Colors.A100 | Colors.GREEN, Colors.A100 | Colors.BLUE);

        UIKeys.C_KEYBIND_CATGORIES.load(KeyCombo.getCategoryKeys());
        UIKeys.C_KEYBIND_CATGORIES_TOOLTIP.load(KeyCombo.getCategoryKeys());

        /* Replace audio clip with client version that plays audio */
        BBSMod.getFactoryCameraClips()
            .register(Link.bbs("audio"), AudioClientClip.class, new ClipFactoryData(Icons.SOUND, 0xffc825))
            .register(Link.bbs("tracker"), TrackerClientClip.class, new ClipFactoryData(Icons.USER, 0x4cedfc))
            .register(Link.bbs("curve"), CurveClientClip.class, new ClipFactoryData(Icons.ARC, 0xff1493));

        /* Keybinds */
        keyDashboard = this.createKey("dashboard", GLFW.GLFW_KEY_0);
        keyItemEditor = this.createKey("item_editor", GLFW.GLFW_KEY_HOME);
        keyPlayFilm = this.createKey("play_film", GLFW.GLFW_KEY_RIGHT_CONTROL);
        keyPauseFilm = this.createKey("pause_film", GLFW.GLFW_KEY_BACKSLASH);
        keyRecordReplay = this.createKey("record_replay", GLFW.GLFW_KEY_RIGHT_ALT);
        keyRecordVideo = this.createKey("record_video", GLFW.GLFW_KEY_F4);
        keyPlayFilmAndRecord = this.createKey("play_film_and_record", GLFW.GLFW_KEY_F6);
        keyOpenReplays = this.createKey("open_replays", GLFW.GLFW_KEY_RIGHT_SHIFT);
        keyOpenMorphing = this.createKey("open_morphing", GLFW.GLFW_KEY_B);
        keyDemorph = this.createKey("demorph", GLFW.GLFW_KEY_PERIOD);
        keyTeleport = this.createKey("teleport", GLFW.GLFW_KEY_Y);
        keyZoom = this.createKeyMouse("zoom", 2);
        keyToggleSmoothFont = this.createKey("toggle_smooth_font", GLFW.GLFW_KEY_F8);

        WorldRenderEvents.AFTER_ENTITIES.register((context) ->
        {
            ModelBlockEntityRenderer.renderGlobalBlocks(context);

            if (!BBSRendering.isIrisShadersEnabled())
            {
                BBSRendering.renderCoolStuff(context);
            }

            if (BBSSettings.chromaSkyEnabled.get())
            {
                float d = BBSSettings.chromaSkyBillboard.get();

                if (d > 0)
                {
                    MatrixStack stack = context.matrixStack();
                    Integer fromCurve = BBSRendering.getChromaSkyColorArgb();
                    Color color = Colors.COLOR.set(fromCurve != null ? fromCurve : BBSSettings.chromaSkyColor.get());

                    stack.push();

                    MatrixStack.Entry peek = stack.peek();

                    peek.getPositionMatrix().identity();
                    peek.getNormalMatrix().identity();
                    stack.translate(0F, 0F, -d);

                    RenderSystem.enableDepthTest();
                    BufferBuilder builder = Tessellator.getInstance().getBuffer();

                    builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

                    float fov = MinecraftClient.getInstance().options.getFov().getValue();
                    float dd = d * (float) Math.pow(fov / 40F, 2F);

                    Draw.fillQuad(builder, stack,
                        -dd, -dd, 0,
                        dd, -dd, 0,
                        dd, dd, 0,
                        -dd, dd, 0,
                        color.r, color.g, color.b, 1F
                    );

                    RenderSystem.setShader(GameRenderer::getPositionColorProgram);

                    BufferRenderer.drawWithGlobalProgram(builder.end());
                    RenderSystem.disableDepthTest();

                    stack.pop();
                }
            }

            /* Flush label backgrounds captured during entity rendering so they
             * blend on top of every actor/replay/model block drawn this frame
             * (tinted-glass effect). */
            LabelFormRenderer.flushDeferredBackgrounds();
        });

        WorldRenderEvents.LAST.register((context) ->
        {
            if (videoRecorder.isRecording() && BBSRendering.canRender)
            {
                videoRecorder.recordFrame();
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
        {
            GlobalModelBlockRegistry.clear();

            dashboard = null;
            films = new Films();
            this.stopVideoRecording();
            playFilmAndRecordFilmId = null;
            playFilmAndRecordPlaybackSeen = false;
            playFilmAndRecordSeekFirstPersonStart = false;

            ClientNetwork.resetHandshake();
            films.reset();
            cameraController.reset();
        });

        /* ModernUI's text engine is global, so scope its smooth font to
         * BBS screens only: dashboard, film picker, overlays, model block
         * editor, and gun editor get the smooth font; Minecraft/world HUD
         * and video exports keep the vanilla-style font. */
        ClientLifecycleEvents.CLIENT_STARTED.register(BBSModClient::updateScopedSmoothFont);

        ClientTickEvents.START_CLIENT_TICK.register((client) ->
        {
            BBSRendering.startTick();
            this.updatedFilmsEndWorldThisTick = false;
        });

        ClientTickEvents.END_WORLD_TICK.register((client) ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (this.shouldAdvanceBBSPlayback(mc))
            {
                films.updateEndWorld();
                this.updatedFilmsEndWorldThisTick = true;
            }

            BBSResources.tick();
        });

        ClientTickEvents.END_CLIENT_TICK.register((client) ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (mc.currentScreen instanceof UIScreen screen)
            {
                screen.update();
            }

            cameraController.update();

            boolean advanceBBSPlayback = this.shouldAdvanceBBSPlayback(mc);

            if (advanceBBSPlayback && !this.updatedFilmsEndWorldThisTick && mc.world != null)
            {
                films.updateEndWorld();
                this.updatedFilmsEndWorldThisTick = true;
            }

            if (advanceBBSPlayback)
            {
                this.updatePlayFilmAndRecordPlaybackState();
                films.update();
                this.updatePlayFilmAndRecordPlaybackState();
                modelBlockItemRenderer.update();
                gunItemRenderer.update();
                textures.update();
            }

            if (playFilmAndRecordFilmId != null && this.hasPendingPlayFilmAndRecord() && playFilmAndRecordPlaybackSeen && !films.has(playFilmAndRecordFilmId))
            {
                this.stopVideoRecording();
                this.clearPlayFilmAndRecordSessionState();
            }

            this.updatePendingVideoRecording();

            if (playFilmAndRecordFilmId != null && !videoRecorder.isRecording() && !this.hasPendingPlayFilmAndRecord())
            {
                this.restoreWorldExportWindowSize();
                this.clearPlayFilmAndRecordSessionState();
            }

            while (keyDashboard.wasPressed()) UIScreen.open(getDashboard());
            while (keyItemEditor.wasPressed()) this.keyOpenModelBlockEditor(mc);
            while (keyPlayFilm.wasPressed()) this.keyPlayFilm();
            while (keyPauseFilm.wasPressed()) this.keyPauseFilm();
            while (keyRecordReplay.wasPressed()) this.keyRecordReplay();
            while (keyRecordVideo.wasPressed()) this.keyRecordVideo(mc);
            while (keyPlayFilmAndRecord.wasPressed()) this.keyPlayFilmAndRecord();
            while (keyOpenReplays.wasPressed()) this.keyOpenReplays();
            while (keyOpenMorphing.wasPressed())
            {
                UIDashboard dashboard = getDashboard();

                UIScreen.open(dashboard);
                dashboard.setPanel(dashboard.getPanel(UIMorphingPanel.class));
            }
            while (keyDemorph.wasPressed()) ClientNetwork.sendPlayerForm(null);
            while (keyTeleport.wasPressed()) this.keyTeleport();
            while (keyToggleSmoothFont.wasPressed()) this.keyToggleSmoothFont(mc);

            if (mc.player != null)
            {
                boolean zoom = keyZoom.isPressed();
                ItemStack stack = mc.player.getMainHandStack();

                if (gunZoom == null && zoom && stack.getItem() == BBSMod.GUN_ITEM)
                {
                    GunProperties properties = GunProperties.get(stack);

                    ClientNetwork.sendZoom(true);
                    gunZoom = new GunZoom(properties.fovTarget, properties.fovInterp, properties.fovDuration);
                }
            }

            updateScopedSmoothFont(mc);
        });

        HudRenderCallback.EVENT.register((drawContext, tickDelta) ->
        {
            BBSRendering.renderHud(drawContext, tickDelta);

            if (gunZoom != null)
            {
                gunZoom.update(keyZoom.isPressed(), MinecraftClient.getInstance().getLastFrameDuration());

                if (gunZoom.canBeRemoved())
                {
                    ClientNetwork.sendZoom(false);
                    gunZoom = null;
                }
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register((e) -> BBSResources.stopWatchdog());
        ClientLifecycleEvents.CLIENT_STARTED.register((e) ->
        {
            BBSRendering.setupFramebuffer();
            provider.register(new MinecraftSourcePack());

            Window window = MinecraftClient.getInstance().getWindow();

            originalFramebufferScale = window.getFramebufferWidth() / window.getWidth();
        });

        URLTextureErrorCallback.EVENT.register((url, error) ->
        {
            UIBaseMenu menu = UIScreen.getCurrentMenu();

            if (menu != null)
            {
                url = url.substring(0, MathUtils.clamp(url.length(), 0, 40));

                if (error == URLError.FFMPEG)
                {
                    menu.context.notifyError(UIKeys.TEXTURE_URL_ERROR_FFMPEG.format(url));
                }
                else if (error == URLError.HTTP_ERROR)
                {
                    menu.context.notifyError(UIKeys.TEXTURE_URL_ERROR_HTTP.format(url));
                }
            }
        });

        BBSRendering.setup();

        /* Network */
        ClientNetwork.setup();

        /* Entity renderers */
        EntityRendererRegistry.register(BBSMod.ACTOR_ENTITY, ActorEntityRenderer::new);
        EntityRendererRegistry.register(BBSMod.GUN_PROJECTILE_ENTITY, GunProjectileEntityRenderer::new);

        BlockEntityRendererRegistryImpl.register(BBSMod.MODEL_BLOCK_ENTITY, ModelBlockEntityRenderer::new);

        BuiltinItemRendererRegistry.INSTANCE.register(BBSMod.MODEL_BLOCK_ITEM, modelBlockItemRenderer);
        BuiltinItemRendererRegistry.INSTANCE.register(BBSMod.GUN_ITEM, gunItemRenderer);

        /* Create folders */
        BBSMod.getAudioFolder().mkdirs();
        BBSMod.getAssetsPath("textures").mkdirs();

        for (String path : List.of("alex", "alex_simple", "steve", "steve_simple"))
        {
            BBSMod.getAssetsPath("models/emoticons/" + path + "/").mkdirs();
        }

        for (String path : List.of("alex", "alex_bends", "eyes", "eyes_1px", "steve", "steve_bends"))
        {
            BBSMod.getAssetsPath("models/player/" + path + "/").mkdirs();
        }
    }

    private boolean shouldAdvanceBBSPlayback(MinecraftClient mc)
    {
        return !mc.isPaused() || this.isInventoryScreen(mc.currentScreen);
    }

    private boolean isInventoryScreen(Screen screen)
    {
        return screen instanceof InventoryScreen || screen instanceof CreativeInventoryScreen;
    }

    private void keyRecordVideo(MinecraftClient mc)
    {
        if (this.hasPendingVideoRecording())
        {
            if (this.hasPendingPlayFilmAndRecord() || playFilmAndRecordFilmId != null)
            {
                this.stopPlayFilmAndRecordSession(true);
            }
            else
            {
                this.stopVideoRecording();
            }

            return;
        }

        if (videoRecorder.isRecording())
        {
            this.stopVideoRecording();

            return;
        }

        Window window = mc.getWindow();
        VideoSize videoSize = this.getWorldExportVideoSize(window);

        this.applyWorldExportWindowSize(videoSize);

        /* First-person playback path. When a film with an fp-marked
         * replay is loaded (either already playing or sitting paused in
         * the dashboard), F4 now starts the film playing AND records
         * the video together â€” same combo as the F6 "play film and
         * record" keybind, but specialised for first-person scenes:
         *
         *  - Pre-roll uses {@code recordingCountdown} (default 1.5s)
         *    instead of the generic {@code videoSettings.delay} so users
         *    see the same countdown number as the replay-record keybind.
         *  - After {@code Films.playFilm} creates the controller, we
         *    seek the cursor to the FP actor's first keyframe tick so
         *    the exported clip opens at the start of the action rather
         *    than whatever the user's cursor was sitting on.
         *  - Recording stops automatically when the film finishes, via
         *    {@code setStopVideoRecordingWhenFilmFinished}.
         *
         * If no FP-marked film is loaded anywhere, F4 falls through to
         * the existing "record current viewport" path with the
         * videoSettings.delay pre-roll. */
        mchorse.bbs_mod.film.Film fpFilm = findFirstPersonFilm();

        if (fpFilm != null)
        {
            this.beginPlayFilmAndRecordSession(fpFilm);

            this.startVideoRecording(videoSize.width, videoSize.height, true, BBSSettings.recordingCountdown.get());

            this.restartFilmPlaybackForRecording(fpFilm);

            films.setStopVideoRecordingWhenFilmFinished(fpFilm.getId());

            return;
        }

        this.startVideoRecording(videoSize.width, videoSize.height, false);
    }

    /**
     * Find the film F4 should auto-play in first-person mode, looking
     * at (in order) an active FP controller's film, then the
     * currently-loaded dashboard panel's film if it has an fp-marked
     * replay. Returns {@code null} when neither applies â€” in which case
     * F4 keeps its old "just record the current viewport" behavior.
     */
    private static mchorse.bbs_mod.film.Film findFirstPersonFilm()
    {
        mchorse.bbs_mod.film.BaseFilmController active = BBSModClient.getFilms().getFirstPersonController();

        if (active != null && active.film != null)
        {
            return active.film;
        }

        UIDashboard dash = getDashboardIfCreated();

        if (dash == null)
        {
            return null;
        }

        UIFilmPanel panel = dash.getPanel(UIFilmPanel.class);

        if (panel == null || panel.getData() == null)
        {
            return null;
        }

        return panel.getData().hasFirstPerson() ? panel.getData() : null;
    }

    /**
     * Smallest tick across the first-person actor's position channels.
     * BBS records x/y/z together so any of them defines the start, but
     * we take the min across all three to be defensive against
     * hand-authored replays where one axis might be empty / shifted.
     * Returns 0 when the replay has no keyframes yet, so F4 doesn't
     * suddenly seek negative.
     */
    private static int findFirstPersonFirstTick(mchorse.bbs_mod.film.BaseFilmController controller)
    {
        if (controller == null || controller.film == null)
        {
            return 0;
        }

        mchorse.bbs_mod.film.replays.Replay fp = controller.film.getFirstPersonReplay();

        if (fp == null)
        {
            return 0;
        }

        int min = Integer.MAX_VALUE;

        min = minTick(min, fp.keyframes.x);
        min = minTick(min, fp.keyframes.y);
        min = minTick(min, fp.keyframes.z);

        return min == Integer.MAX_VALUE ? 0 : min;
    }

    /** Returns the smaller of {@code current} and the first keyframe's
     *  tick on {@code channel}, or {@code current} unchanged if the
     *  channel is empty. */
    private static int minTick(int current, mchorse.bbs_mod.utils.keyframes.KeyframeChannel<?> channel)
    {
        if (channel == null || channel.getKeyframes().isEmpty())
        {
            return current;
        }

        int t = (int) channel.getKeyframes().get(0).getTick();

        return Math.min(current, t);
    }

    private KeyBinding createKey(String id, int key)
    {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key." + BBSMod.MOD_ID + "." + id,
            InputUtil.Type.KEYSYM,
            key,
            "category." + BBSMod.MOD_ID + ".main"
        ));
    }

    private KeyBinding createKeyMouse(String id, int button)
    {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key." + BBSMod.MOD_ID + "." + id,
            InputUtil.Type.MOUSE,
            button,
            "category." + BBSMod.MOD_ID + ".main"
        ));
    }

    private void keyOpenModelBlockEditor(MinecraftClient mc)
    {
        ItemStack stack = mc.player.getEquippedStack(EquipmentSlot.MAINHAND);
        ModelBlockItemRenderer.Item item = modelBlockItemRenderer.get(stack);
        GunItemRenderer.Item gunItem = gunItemRenderer.get(stack);

        if (item != null)
        {
            UIScreen.open(new UIModelBlockEditorMenu(item.entity.getProperties()));
        }
        else if (gunItem != null)
        {
            UIScreen.open(new UIModelBlockEditorMenu(gunItem.properties));
        }
    }

    private void keyPlayFilm()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel.getData() != null)
        {
            Films.playFilm(panel.getData().getId(), false);
        }
    }

    /**
     * Start video recording and film playback together (Ctrl+F4).
     * Recording stops automatically when the film finishes.
     */
    private void keyPlayFilmAndRecord()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel.getData() == null)
        {
            return;
        }

        Film film = panel.getData();
        boolean sameComboSession = film.getId().equals(playFilmAndRecordFilmId);

        if (sameComboSession && (videoRecorder.isRecording() || this.hasPendingPlayFilmAndRecord()))
        {
            this.stopPlayFilmAndRecordSession(true);

            return;
        }

        if (videoRecorder.isRecording() || this.hasPendingVideoRecording() || playFilmAndRecordFilmId != null)
        {
            return;
        }

        Window window = MinecraftClient.getInstance().getWindow();
        VideoSize videoSize = this.getWorldExportVideoSize(window);

        this.beginPlayFilmAndRecordSession(film);

        this.applyWorldExportWindowSize(videoSize);
        this.startVideoRecording(videoSize.width, videoSize.height, true);

        this.restartFilmPlaybackForRecording(film);
        getFilms().setStopVideoRecordingWhenFilmFinished(film.getId());
    }

    private void beginPlayFilmAndRecordSession(Film film)
    {
        playFilmAndRecordFilmId = film.getId();
        /* Always start a session as "playback not yet seen", even if the film
         * is already playing in the world. restartFilmPlaybackForRecording()
         * stops + replays the film, and on a BBS server Films.playFilm() is
         * async — the new controller only re-appears a few ticks later. If we
         * seeded this from the pre-existing playback (films.has == true), the
         * pre-roll auto-abort guard (playbackSeen && !films.has) would fire
         * during that restart gap and kill the recording after a split second
         * — the intermittent "records briefly then stops" bug. We only flip
         * this to true once updatePlayFilmAndRecordPlaybackState() has actually
         * observed the freshly (re)started controller, so the auto-abort can
         * only mean "the film really ended", never "the restart hasn't landed
         * yet". */
        playFilmAndRecordPlaybackSeen = false;
        playFilmAndRecordSeekFirstPersonStart = film.hasFirstPerson();
    }

    private void restartFilmPlaybackForRecording(Film film)
    {
        if (ClientNetwork.isIsBBSModOnServer())
        {
            Films.playFilm(film.getId(), false);
        }
        else
        {
            if (films.has(film.getId()))
            {
                Films.stopFilm(film.getId());
            }

            Films.playFilm(film, false);
        }

        this.updatePlayFilmAndRecordPlaybackState();
    }

    private void updatePlayFilmAndRecordPlaybackState()
    {
        if (playFilmAndRecordFilmId == null)
        {
            return;
        }

        BaseFilmController controller = films.getController(playFilmAndRecordFilmId);

        if (controller == null)
        {
            return;
        }

        playFilmAndRecordPlaybackSeen = true;

        if (playFilmAndRecordSeekFirstPersonStart)
        {
            this.seekFirstPersonPlaybackStart(controller);
            playFilmAndRecordSeekFirstPersonStart = false;
        }
    }

    private void seekFirstPersonPlaybackStart(BaseFilmController controller)
    {
        if (controller instanceof WorldFilmController world)
        {
            int firstTick = findFirstPersonFirstTick(controller);

            if (firstTick > 0 && world.tick < firstTick)
            {
                world.tick = firstTick;
            }
        }
    }

    private boolean startVideoRecording(int width, int height, boolean playFilmAndRecord)
    {
        return this.startVideoRecording(width, height, playFilmAndRecord, BBSSettings.videoSettings.delay.get());
    }

    /**
     * Variant of {@link #startVideoRecording(int, int, boolean)} that takes
     * an explicit pre-roll delay in seconds. Used by the F4 keybind's
     * first-person-playback path so it can substitute {@code recordingCountdown}
     * (the same number users see on the replay record countdown) for the
     * generic {@code videoSettings.delay}. Pass any value &le; 0 to skip the
     * pre-roll entirely.
     */
    private boolean startVideoRecording(int width, int height, boolean playFilmAndRecord, float delaySeconds)
    {
        long delayMs = (long) (Math.max(0F, delaySeconds) * 1000F);

        if (delayMs <= 0L)
        {
            videoRecorder.startRecording(null, BBSRendering.getTexture().id, width, height);
            BBSRendering.setCustomSize(videoRecorder.isRecording(), width, height);

            return false;
        }

        this.clearPendingVideoRecording();

        pendingVideoExportState = playFilmAndRecord ? PendingVideoExportState.FILM_WAIT_FIRST_TICK : PendingVideoExportState.VIDEO_DELAY;
        pendingVideoExportStartAtMs = System.currentTimeMillis() + delayMs;
        pendingVideoExportWidth = width;
        pendingVideoExportHeight = height;

        /* Keep export resolution during warmup so first captured frame is already settled. */
        BBSRendering.setCustomSize(true, width, height);

        return true;
    }

    private void updatePendingVideoRecording()
    {
        if (!this.hasPendingVideoRecording())
        {
            return;
        }

        if (pendingVideoExportState == PendingVideoExportState.FILM_WAIT_FIRST_TICK)
        {
            if (!this.pausePlayFilmAndRecordAfterFirstTick())
            {
                return;
            }

            pendingVideoExportState = PendingVideoExportState.FILM_DELAY_PAUSED;
        }

        if (System.currentTimeMillis() < pendingVideoExportStartAtMs)
        {
            return;
        }

        int width = pendingVideoExportWidth;
        int height = pendingVideoExportHeight;
        PendingVideoExportState previousState = pendingVideoExportState;

        this.clearPendingVideoRecording();

        if (previousState == PendingVideoExportState.FILM_DELAY_PAUSED)
        {
            this.resumePlayFilmAndRecordAfterDelay();
        }

        videoRecorder.startRecording(null, BBSRendering.getTexture().id, width, height);
        BBSRendering.setCustomSize(videoRecorder.isRecording(), width, height);
    }

    private boolean pausePlayFilmAndRecordAfterFirstTick()
    {
        if (playFilmAndRecordFilmId == null)
        {
            return true;
        }

        BaseFilmController controller = films.getController(playFilmAndRecordFilmId);

        if (controller == null || controller.getTick() < 1)
        {
            return false;
        }

        if (!controller.paused)
        {
            controller.togglePause();
        }

        if (ClientNetwork.isIsBBSModOnServer())
        {
            ClientNetwork.sendActionState(playFilmAndRecordFilmId, ActionState.PAUSE, controller.getTick());
        }

        return true;
    }

    private void resumePlayFilmAndRecordAfterDelay()
    {
        if (playFilmAndRecordFilmId == null)
        {
            return;
        }

        BaseFilmController controller = this.getFilms().getController(playFilmAndRecordFilmId);
        int tick = 0;

        if (controller != null)
        {
            tick = Math.max(controller.getTick(), 0);

            if (controller.paused)
            {
                controller.togglePause();
            }
        }

        if (ClientNetwork.isIsBBSModOnServer())
        {
            ClientNetwork.sendActionState(playFilmAndRecordFilmId, ActionState.PLAY, tick);
        }
    }

    private int getEvenVideoDimension(int value)
    {
        value = Math.max(value, 2);

        return value % 2 == 0 ? value : value - 1;
    }

    private VideoSize getWorldExportVideoSize(Window window)
    {
        if (BBSSettings.worldExportResizeWindow.get())
        {
            int width = this.getEvenVideoDimension(BBSSettings.videoSettings.width.get());
            int height = this.getEvenVideoDimension(BBSSettings.videoSettings.height.get());

            return new VideoSize(width, height);
        }

        int width = this.getEvenVideoDimension(window.getWidth());
        int height = this.getEvenVideoDimension(window.getHeight());

        return new VideoSize(width, height);
    }

    private void applyWorldExportWindowSize(VideoSize videoSize)
    {
        if (BBSSettings.worldExportResizeWindow.get())
        {
            worldExportWindowSession.begin(videoSize.width, videoSize.height);

            return;
        }

        worldExportWindowSession.clear();
    }

    private void restoreWorldExportWindowSize()
    {
        worldExportWindowSession.restore();
    }

    private boolean hasPendingVideoRecording()
    {
        return pendingVideoExportState != PendingVideoExportState.NONE;
    }

    private boolean hasPendingPlayFilmAndRecord()
    {
        return pendingVideoExportState == PendingVideoExportState.FILM_WAIT_FIRST_TICK || pendingVideoExportState == PendingVideoExportState.FILM_DELAY_PAUSED;
    }

    private void clearPendingVideoRecording()
    {
        pendingVideoExportState = PendingVideoExportState.NONE;
        pendingVideoExportStartAtMs = 0L;
        pendingVideoExportWidth = 0;
        pendingVideoExportHeight = 0;
    }

    private void stopPlayFilmAndRecordSession(boolean stopFilm)
    {
        this.stopVideoRecording();

        if (stopFilm && playFilmAndRecordFilmId != null && films.has(playFilmAndRecordFilmId))
        {
            Films.playFilm(playFilmAndRecordFilmId, false);
        }

        this.clearPlayFilmAndRecordSessionState();
    }

    private void clearPlayFilmAndRecordSessionState()
    {
        this.getFilms().clearStopVideoRecordingWhenFilmFinished();
        playFilmAndRecordFilmId = null;
        playFilmAndRecordPlaybackSeen = false;
        playFilmAndRecordSeekFirstPersonStart = false;
    }

    private void stopVideoRecording()
    {
        this.clearPendingVideoRecording();

        if (videoRecorder.isRecording())
        {
            videoRecorder.stopRecording();
        }

        BBSRendering.setCustomSize(false, 0, 0);
        this.restoreWorldExportWindowSize();
    }

    private void keyPauseFilm()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel.getData() != null)
        {
            Films.pauseFilm(panel.getData().getId());
        }
    }

    private void keyRecordReplay()
    {
        UIDashboard dashboard = getDashboard();
        UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

        if (panel != null && panel.getData() != null)
        {
            Recorder recorder = getFilms().getRecorder();

            if (recorder != null)
            {
                recorder = BBSModClient.getFilms().stopRecording();

                if (recorder == null || recorder.hasNotStarted() || panel.getData() == null)
                {
                    return;
                }

                panel.applyRecordedKeyframes(recorder, panel.getData());
            }
            else
            {
                Replay replay = panel.replayEditor.getReplay();
                int index = panel.getData().replays.getList().indexOf(replay);

                if (index >= 0)
                {
                    getFilms().startRecording(panel.getData(), index, 0);
                }
            }
        }
    }

    private void keyOpenReplays()
    {
        UIDashboard dashboard = getDashboard();

        UIScreen.open(dashboard);

        if (dashboard.getPanels().panel instanceof UIFilmPanel panel && panel.getData() != null)
        {
            panel.showPanel(panel.replayEditor);
        }
        else
        {
            dashboard.setPanel(dashboard.getPanel(UIFilmPanel.class));
        }
    }

    private void keyTeleport()
    {
        UIDashboard dashboard = getDashboard();
        UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

        if (panel != null)
        {
            panel.replayEditor.teleport();
        }
    }

    /**
     * F8 used to manually toggle smooth font. Smooth font is now scoped
     * automatically to BBS screens, so the old keybind just re-syncs the
     * current scope.
     */
    private void keyToggleSmoothFont(MinecraftClient mc)
    {
        updateScopedSmoothFont(mc);
    }

    public static String getLanguageKey()
    {
        return getLanguageKey(BBSSettings.language.get());
    }

    public static String getLanguageKey(String key)
    {
        if (key.isEmpty())
        {
            key = MinecraftClient.getInstance().options.language;
        }

        return key;
    }

    public static void reloadLanguage(String language)
    {
        l10n.reload(language, BBSMod.getProvider());
    }
}
