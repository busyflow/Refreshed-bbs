package mchorse.bbs_mod.ui.film;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.AudioRenderer;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.ui.UIVideoSettingsOverlayPanel;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.film.controller.UIOrbitCameraContextMenu;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.film.controller.UIOnionSkinContextMenu;
import mchorse.bbs_mod.ui.film.controller.UIMotionPathContextMenu;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIFileLinkList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageBarOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageFolderOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCodes;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.ScreenshotRecorder;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector2i;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UIFilmPreview extends UIElement
{
    private static final int CONTROL_BAR_HEIGHT = 20;
    private static final String REFERENCE_FOLDER = "reference_images";

    private List<AudioClip> clips = new ArrayList<>();
    private UIFilmPanel panel;

    /* Cached viewport area — getViewport() is called 3-5× per frame; caching
     * avoids allocating a Camera (with 2× Matrix4f) + Area each call. The
     * Camera copy/projection was unused — only the Area matters. */
    private final Area cachedViewport = new Area();
    private int cachedVpAreaW = -1;
    private int cachedVpAreaH = -1;
    private int cachedVpVideoW = -1;
    private int cachedVpVideoH = -1;

    public UIElement icons;
    private UIElement iconRow;

    public UIIcon onionSkin;
    public UIIcon motionPath;
    public UIIcon compactTools;
    public UIIcon referenceImage;
    public UIIcon plause;
    public UIIcon teleport;
    public UIIcon duplicatorTool;
    public UIIcon lassoTool;
    public UIIcon flight;
    public UIIcon gizmoFixedSize;
    public UIIcon control;
    public UIIcon perspective;
    public UIIcon recordReplay;
    public UIIcon recordVideo;
    public UIIcon centerLinesMove;

    /* ------------------------------------------------------------------ *
     * Replay duplicator / lasso tool state.
     *
     * Both tools live as exclusive "modes" on the preview bar (see
     * {@link #setDuplicatorActive} / {@link #setLassoActive}). The state is
     * read by {@link mchorse.bbs_mod.ui.film.replays.UIReplaysEditor#clickViewport}
     * (duplicator) and by {@link #subMouseClicked} / {@link #subMouseReleased}
     * (lasso). Defaults to off so the existing click semantics are unchanged
     * when neither tool is selected.
     * ------------------------------------------------------------------ */

    /** When true, left-clicks in the viewport duplicate the selected replay
     *  to the clicked-on block surface (handled inside {@code UIReplaysEditor.clickViewport}). */
    public boolean duplicatorActive;
    /** When true, left-drag in the viewport draws a lasso polyline; on
     *  release every replay whose current-frame world position projects
     *  inside the polygon is selected. */
    public boolean lassoActive;

    /** Live lasso polyline. Cleared on release. Each entry is {@code {x, y}}
     *  in absolute screen coords (same space as {@code UIContext.mouseX}). */
    private final java.util.List<int[]> lassoPoints = new java.util.ArrayList<>();
    /** True between lasso mouse-down and mouse-release. */
    private boolean lassoDragging;

    /* ------------------------------------------------------------------ *
     * Center-line move tool state.
     *
     * When {@link #centerLinesMoveActive} is on, left-drag in the viewport
     * repositions the two composition center lines (their intersection
     * follows the cursor). The position is stored normalized [0,1] in
     * {@link BBSSettings#editorCenterLinesX} / {@code editorCenterLinesY} so
     * it survives viewport resizes and restarts. Right-clicking the toolbar
     * button offers "Reset axis" which snaps both lines back to the center.
     * When the tool is off the lines render at their stored position but
     * can't be moved. Mutually exclusive with the duplicator / lasso tools.
     * ------------------------------------------------------------------ */

    /** When true, left-drag in the viewport moves the center lines. */
    public boolean centerLinesMoveActive;
    /** True between center-line move mouse-down and mouse-release. */
    private boolean centerLinesDragging;
    private boolean referenceImageEnabled;
    private boolean referenceImageBehind;
    private float referenceImageOpacity = 0.45F;
    private Link referenceImageLink;

    public UIFilmPreview(UIFilmPanel filmPanel)
    {
        this.panel = filmPanel;
        this.ensureReferenceFolder();

        this.icons = UI.row(0, 0, CONTROL_BAR_HEIGHT);
        this.icons.row(0).resize().height(CONTROL_BAR_HEIGHT);
        this.icons.relative(this).x(0.5F).y(1F).anchor(0.5F, 1F);
        this.icons.mouseEventPropagataion(EventPropagation.BLOCK_INSIDE);
        this.iconRow = this.icons;

        /* Preview buttons */
        this.onionSkin = new UIIcon(Icons.ONION_SKIN, (b) -> this.openOnionSkin());
        this.onionSkin.tooltip(UIKeys.FILM_CONTROLLER_ONION_SKIN_TITLE);
        this.motionPath = new UIIcon(Icons.CURVES, (b) -> this.openMotionPath());
        this.motionPath.tooltip(UIKeys.FILM_CONTROLLER_MOTION_PATH_TITLE);
        this.compactTools = new UIIcon(Icons.FOLDER, (b) -> this.openCompactTools());
        this.compactTools.tooltip(IKey.constant("Preview tools"));
        this.referenceImage = new UIIcon(Icons.IMAGE, (b) ->
        {
            if (this.referenceImageLink == null)
            {
                this.openReferenceSettings();
            }
            else
            {
                this.referenceImageEnabled = !this.referenceImageEnabled;
            }
        });
        this.referenceImage.tooltip(IKey.constant("Reference image"));
        this.referenceImage.context((menu) ->
        {
            menu.action(Icons.IMAGE, IKey.constant("Reference settings..."), () -> this.openReferenceSettings());
            menu.action(Icons.FOLDER, IKey.constant("Open reference folder"), () -> UIUtils.openFolder(this.getReferenceFolder()));
            menu.action(Icons.REFRESH, IKey.constant("Clear reference"), () ->
            {
                this.referenceImageLink = null;
                this.referenceImageEnabled = false;
            });
        });
        this.plause = new UIIcon(() -> this.panel.isRunning() ? Icons.PAUSE : Icons.PLAY, (b) -> this.panel.togglePlayback());
        this.plause.tooltip(UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAUSE);
        this.plause.context((menu) ->
        {
            menu.action(Icons.PLAY, UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAY_FILM, () ->
            {
                if (!this.panel.checkShowNoCamera())
                {
                    this.panel.dashboard.closeThisMenu();

                    Films.playFilm(this.panel.getData().getId(), true);
                }
            });

            menu.action(Icons.PAUSE, UIKeys.CAMERA_EDITOR_KEYS_EDITOR_FREEZE_PAUSED, !this.panel.getController().isPaused(), () ->
            {
                this.panel.getController().setPaused(!this.panel.getController().isPaused());
            });
        });
        this.teleport = new UIIcon(Icons.MOVE_TO, (b) -> this.panel.teleportToCamera());
        this.teleport.tooltip(UIKeys.FILM_TELEPORT_TITLE);
        this.teleport.context((menu) ->
        {
            menu.action(Icons.MOVE_TO, UIKeys.FILM_TELEPORT_CONTEXT_PLAYER, this.panel.playerToCamera, () -> this.panel.setPlayerToCamera(!this.panel.playerToCamera));
            menu.action(Icons.COPY, UIKeys.CAMERA_PANELS_CONTEXT_COPY_POSITION, () ->
            {
                Position current = new Position(this.panel.getCamera());

                Map<String, Double> map = new LinkedHashMap<>();

                UICameraUtils.copyPoint(map, current.point);
                UICameraUtils.copyAngle(map, current.angle);

                Window.setClipboard(UICameraUtils.mapToString(map));
            });

            Map<String, Double> map = UICameraUtils.stringToMap(Window.getClipboard());

            if (!map.isEmpty())
            {
                menu.action(Icons.PASTE, UIKeys.CAMERA_PANELS_CONTEXT_PASTE_POSITION, () ->
                {
                    Position position = new Position();
                    Point point = UICameraUtils.createPoint(map);
                    Angle angle = UICameraUtils.createAngle(map);

                    if (point != null && angle != null)
                    {
                        position.point.set(point);
                        position.angle.set(angle);
                    }

                    this.panel.cameraEditor.editClip(position);
                });
            }
        });
        this.flight = new UIIcon(Icons.PLANE, (b) -> this.panel.toggleFlight());
        this.flight.tooltip(UIKeys.CAMERA_EDITOR_KEYS_MODES_FLIGHT);
        /* "Better gizmo": toggle whether the transform gizmo keeps a fixed
         * screen size regardless of zoom. Sits between flight and control so
         * it is always reachable from the preview button row. */
        this.gizmoFixedSize = new UIIcon(Icons.MAXIMIZE, (b) ->
        {
            if (BBSSettings.gizmoFixedScreenSize != null)
            {
                BBSSettings.gizmoFixedScreenSize.toggle();
            }
        });
        this.gizmoFixedSize.tooltip(UIKeys.BETTER_GIZMO_FIXED_SCREEN_SIZE);
        this.control = new UIIcon(Icons.POSE, (b) -> this.panel.getController().toggleControl());
        this.control.tooltip(UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_CONTROL);
        this.perspective = new UIIcon(this.panel.getController()::getOrbitModeIcon, (b) -> this.panel.getController().toggleOrbitMode());
        this.perspective.tooltip(UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE);
        this.perspective.context(() ->
        {
            UIFilmController controller = this.panel.getController();

            if (controller.getPovMode() == UIFilmController.CAMERA_MODE_ORBIT)
            {
                return new UIOrbitCameraContextMenu(this.panel);
            }

            return null;
        });
        this.recordReplay = new UIIcon(Icons.SPHERE, (b) -> this.panel.getController().pickRecording());
        this.recordReplay.tooltip(UIKeys.FILM_REPLAY_RECORD);
        this.recordReplay.context((menu) ->
        {
            menu.action(Icons.DOWNLOAD, UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_INSTANT_KEYFRAMES, this.panel.getController().isInstantKeyframes(), () ->
            {
                this.panel.getController().toggleInstantKeyframes();
            });
        });
        this.recordVideo = new UIIcon(Icons.VIDEO_CAMERA, (b) ->
        {
            if (this.panel.checkShowNoCamera())
            {
                return;
            }

            if (!FFMpegUtils.checkFFMPEG())
            {
                UIMessageOverlayPanel panel = new UIMessageOverlayPanel(UIKeys.GENERAL_WARNING, UIKeys.GENERAL_FFMPEG_ERROR_DESCRIPTION);
                UIIcon guide = new UIIcon(Icons.HELP, (bb) -> UIUtils.openWebLink(UIKeys.GENERAL_FFMPEG_ERROR_GUIDE_LINK.get()));

                guide.tooltip(UIKeys.GENERAL_FFMPEG_ERROR_GUIDE, Direction.LEFT);
                panel.icons.add(guide);

                UIOverlay.addOverlay(this.getContext(), panel);

                return;
            }

            int duration = this.panel.getData().camera.calculateDuration();
            UIFilmPanel.applyExportSizeToBBS();
            BBSRendering.scheduleAfterNextExportFrame(() ->
            {
                this.panel.recorder.startRecording(duration, BBSRendering.getTexture().id, BBSRendering.getVideoWidth(), BBSRendering.getVideoHeight());
            });
        });
        this.recordVideo.tooltip(UIKeys.CAMERA_TOOLTIPS_RECORD);
        this.recordVideo.context((menu) ->
        {
            menu.action(Icons.CAMERA, UIKeys.FILM_SCREENSHOT, () ->
            {
                ScreenshotRecorder recorder = BBSModClient.getScreenshotRecorder();
                File output = Window.isAltPressed() ? null : recorder.getScreenshotFile();

                UIFilmPanel.applyExportSizeToBBS();
                BBSRendering.scheduleAfterNextExportFrame(() ->
                {
                    Texture texture = BBSRendering.getTexture();
                    int w = BBSRendering.getVideoWidth();
                    int h = BBSRendering.getVideoHeight();
                    recorder.takeScreenshot(output, texture.id, w, h);
                    this.panel.restorePreviewSize();

                    UIBaseMenu currentMenu = UIScreen.getCurrentMenu();
                    if (currentMenu != null)
                    {
                        UIMessageFolderOverlayPanel overlayPanel = new UIMessageFolderOverlayPanel(
                            UIKeys.FILM_SCREENSHOT_TITLE,
                            UIKeys.FILM_SCREENSHOT_DESCRIPTION,
                            recorder.getScreenshots()
                        );
                        UIOverlay.addOverlay(currentMenu.context, overlayPanel);
                    }
                });
            });

            menu.action(Icons.FILM, UIKeys.CAMERA_TOOLTIPS_OPEN_VIDEOS, () -> this.panel.recorder.openMovies());
            menu.action(Icons.GEAR, UIKeys.CAMERA_TOOLTIPS_OPEN_VIDEO_SETTINGS, () -> UIOverlay.addOverlay(this.getContext(), new UIVideoSettingsOverlayPanel(BBSSettings.videoSettings)));

            menu.action(Icons.VIDEO_CAMERA, UIKeys.FILM_RENDER_QUEUE, this::exportQueueFromTabs);
            menu.action(Icons.SOUND, UIKeys.FILM_RENDER_AUDIO, this::renderAudio);
            menu.action(Icons.REFRESH, UIKeys.FILM_RESET_REPLAYS, this.panel.recorder.resetReplays, () ->
            {
                this.panel.recorder.resetReplays = !this.panel.recorder.resetReplays;
            });
        });

        /* Replay duplicator tool — toggle. While on, left-clicks in the
         * preview viewport drop a deep-clone of the currently-selected replay
         * at the clicked block surface (handled in UIReplaysEditor.clickViewport).
         * Reusing COPY icon per user choice (no new icon art this session). */
        this.duplicatorTool = new UIIcon(Icons.COPY, (b) -> this.setDuplicatorActive(!this.duplicatorActive));
        this.duplicatorTool.tooltip(mchorse.bbs_mod.l10n.keys.IKey.constant("Replay duplicator (click to drop selected replay)"));

        /* Lasso selection tool — toggle. While on, left-drag in the preview
         * viewport draws a polyline; on release every replay whose current-
         * frame world position projects inside the polygon is selected via
         * the replay grid. Reusing POINTER icon for the same reason. */
        this.lassoTool = new UIIcon(Icons.POINTER, (b) -> this.setLassoActive(!this.lassoActive));
        this.lassoTool.tooltip(mchorse.bbs_mod.l10n.keys.IKey.constant("Lasso select (drag in preview to enclose replays)"));

        /* Center-line move tool — toggle. While on, left-drag in the preview
         * viewport repositions the two composition center lines. Right-click
         * exposes "Reset axis" to recenter them. */
        this.centerLinesMove = new UIIcon(Icons.ALL_DIRECTIONS, (b) -> this.setCenterLinesMoveActive(!this.centerLinesMoveActive));
        this.centerLinesMove.tooltip(mchorse.bbs_mod.l10n.keys.IKey.constant("Move center lines (drag in preview)"));
        this.centerLinesMove.context((menu) -> menu.action(Icons.REFRESH, mchorse.bbs_mod.l10n.keys.IKey.constant("Reset axis"), this::resetCenterLines));

        this.iconRow.add(this.compactTools, this.referenceImage, this.plause, this.teleport, this.flight, this.gizmoFixedSize, this.control, this.perspective, this.recordReplay, this.recordVideo);
        this.add(this.icons);
    }

    private File getReferenceFolder()
    {
        return new File(BBSMod.getAssetsFolder(), REFERENCE_FOLDER);
    }

    private Link getReferenceFolderLink()
    {
        return Link.assets(REFERENCE_FOLDER + "/");
    }

    private void ensureReferenceFolder()
    {
        this.getReferenceFolder().mkdirs();
    }

    private void openCompactTools()
    {
        this.getContext().replaceContextMenu((menu) ->
        {
            menu.action(Icons.ONION_SKIN, UIKeys.FILM_CONTROLLER_ONION_SKIN_TITLE, this::openOnionSkin);
            menu.action(Icons.CURVES, UIKeys.FILM_CONTROLLER_MOTION_PATH_TITLE, this::openMotionPath);
            menu.action(Icons.COPY, IKey.constant("Replay duplicator"), this.duplicatorActive, () -> this.setDuplicatorActive(!this.duplicatorActive));
            menu.action(Icons.POINTER, IKey.constant("Lasso select"), this.lassoActive, () -> this.setLassoActive(!this.lassoActive));
            menu.action(Icons.ALL_DIRECTIONS, IKey.constant("Move center lines"), this.centerLinesMoveActive, () -> this.setCenterLinesMoveActive(!this.centerLinesMoveActive));
            menu.action(Icons.REFRESH, IKey.constant("Reset center lines"), this::resetCenterLines);
        });
    }

    private void openReferenceSettings()
    {
        this.ensureReferenceFolder();
        UIOverlay.addOverlay(this.getContext(), new UIReferenceImageOverlayPanel(this), 360, 0.8F);
    }

    private void exportQueueFromTabs()
    {
        if (this.panel.checkShowNoCamera())
        {
            return;
        }

        if (!FFMpegUtils.checkFFMPEG())
        {
            UIMessageOverlayPanel panel = new UIMessageOverlayPanel(UIKeys.GENERAL_WARNING, UIKeys.GENERAL_FFMPEG_ERROR_DESCRIPTION);
            UIIcon guide = new UIIcon(Icons.HELP, (bb) -> UIUtils.openWebLink(UIKeys.GENERAL_FFMPEG_ERROR_GUIDE_LINK.get()));

            guide.tooltip(UIKeys.GENERAL_FFMPEG_ERROR_GUIDE, Direction.LEFT);
            panel.icons.add(guide);

            UIOverlay.addOverlay(this.getContext(), panel);

            return;
        }

        this.panel.startQueueExportFromOpenTabs();
    }

    /** Turn the duplicator tool on; turning it on turns the lasso off so the
     *  two never share viewport mouse handling at the same time. */
    public void setDuplicatorActive(boolean active)
    {
        this.duplicatorActive = active;

        if (active)
        {
            this.setLassoActive(false);
            this.centerLinesMoveActive = false;
        }
    }

    /** Turn the lasso tool on; mutually exclusive with duplicator. Cancelling
     *  also clears any in-flight polyline state. */
    public void setLassoActive(boolean active)
    {
        this.lassoActive = active;

        if (active)
        {
            this.duplicatorActive = false;
            this.centerLinesMoveActive = false;
        }
        else
        {
            this.lassoDragging = false;
            this.lassoPoints.clear();
        }
    }

    /** Turn the center-line move tool on; mutually exclusive with the
     *  duplicator / lasso tools. Enabling it also makes the center lines
     *  visible so the user can see what they're repositioning (and so the
     *  lines stay shown after the tool is switched off again). */
    public void setCenterLinesMoveActive(boolean active)
    {
        this.centerLinesMoveActive = active;

        if (active)
        {
            this.duplicatorActive = false;
            this.setLassoActive(false);
            BBSSettings.editorCenterLines.set(true);
        }
        else
        {
            this.centerLinesDragging = false;
        }
    }

    /** Snap both center lines back to the middle of the viewport. */
    public void resetCenterLines()
    {
        BBSSettings.editorCenterLinesX.set(0.5F);
        BBSSettings.editorCenterLinesY.set(0.5F);
    }

    /** Store the center-line intersection from an absolute screen position,
     *  clamped to the viewport and saved as a normalized [0,1] fraction. */
    private void moveCenterLinesTo(Area area, int mouseX, int mouseY)
    {
        if (area.w <= 0 || area.h <= 0)
        {
            return;
        }

        float nx = MathUtils.clamp((mouseX - area.x) / (float) area.w, 0F, 1F);
        float ny = MathUtils.clamp((mouseY - area.y) / (float) area.h, 0F, 1F);

        BBSSettings.editorCenterLinesX.set(nx);
        BBSSettings.editorCenterLinesY.set(ny);
    }

    public void openOnionSkin()
    {
        this.getContext().replaceContextMenu(new UIOnionSkinContextMenu(this.panel, this.panel.getController().getOnionSkin()));
    }

    public void openMotionPath()
    {
        this.getContext().replaceContextMenu(new UIMotionPathContextMenu(this.panel, this.panel.getController().getMotionPath()));
    }

    private void renderAudio()
    {
        Clips camera = this.panel.getData().camera;
        List<AudioClip> audioClips = camera.getClips(AudioClip.class);

        String name = StringUtils.createTimestampFilename() + ".wav";
        File videos = BBSRendering.getVideoFolder();
        UIContext context = this.getContext();
        Vector2i range = BBSSettings.editorLoop.get() ? this.panel.getLoopingRange() : new Vector2i();

        if (AudioRenderer.renderAudio(new File(videos, name), audioClips, camera.calculateDuration(), 48000, TimeUtils.toSeconds(range.x), TimeUtils.toSeconds(range.y)))
        {
            UIOverlay.addOverlay(context, new UIMessageFolderOverlayPanel(UIKeys.GENERAL_SUCCESS, UIKeys.FILM_RENDER_AUDIO_SUCCESS, videos));
        }
        else
        {
            UIOverlay.addOverlay(context, new UIMessageOverlayPanel(UIKeys.GENERAL_ERROR, UIKeys.FILM_RENDER_AUDIO_ERROR));
        }
    }

    public Area getViewport()
    {
        int width = BBSRendering.getVideoWidth();
        int height = BBSRendering.getVideoHeight();
        int w = this.area.w;
        int h = Math.max(2, this.area.h);

        /* Return cached result when inputs haven't changed — avoids allocating
         * a Camera + Area on every call (this runs 3-5× per frame). */
        if (w == this.cachedVpAreaW && h == this.cachedVpAreaH
            && width == this.cachedVpVideoW && height == this.cachedVpVideoH)
        {
            return this.cachedViewport;
        }

        this.cachedVpAreaW = w;
        this.cachedVpAreaH = h;
        this.cachedVpVideoW = width;
        this.cachedVpVideoH = height;

        Vector2i size = Vectors.resize(width / (float) height, w, h);

        this.cachedViewport.setSize(size.x, size.y);
        this.cachedViewport.setPos(this.area.mx() - this.cachedViewport.w / 2, this.area.y + h / 2 - this.cachedViewport.h / 2);

        return this.cachedViewport;
    }

    public Area getToolbarArea()
    {
        return this.iconRow == null ? this.icons.area : this.iconRow.area;
    }

    private boolean isToolbarAreaInside(UIContext context)
    {
        Area area = this.getToolbarArea();

        return area != null
            && context.mouseX >= area.x - 6
            && context.mouseX <= area.ex() + 6
            && context.mouseY >= area.y
            && context.mouseY <= area.ey();
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.isToolbarAreaInside(context))
        {
            return true;
        }

        Area area = this.getViewport();

        if (area.isInside(context))
        {
            /* Center-line move tool owns left-button drag while active —
             * reposition the lines to the cursor. Mutually exclusive with the
             * lasso/duplicator, so it's safe to check first. */
            if (this.centerLinesMoveActive && context.mouseButton == 0)
            {
                this.centerLinesDragging = true;
                this.moveCenterLinesTo(area, context.mouseX, context.mouseY);
                return true;
            }

            /* Lasso owns left-button drag in the viewport while active —
             * begin a polyline. Other buttons (right-click context menu,
             * middle-click orbit) fall through to the existing routing so the
             * user can still pan / open menus with the tool on. */
            if (this.lassoActive && context.mouseButton == 0)
            {
                this.lassoDragging = true;
                this.lassoPoints.clear();
                this.lassoPoints.add(new int[]{context.mouseX, context.mouseY});
                return true;
            }

            return this.panel.replayEditor.clickViewport(context, area);
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (this.isToolbarAreaInside(context))
        {
            return true;
        }

        Area area = this.getViewport();

        if (area.isInside(context) && !this.panel.isFlying() && this.panel.getController().getPovMode() == UIFilmController.CAMERA_MODE_ORBIT)
        {
            return this.panel.getController().zoomOrbit(context.mouseWheel);
        }

        return super.subMouseScrolled(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.centerLinesDragging)
        {
            this.centerLinesDragging = false;

            return true;
        }

        if (this.lassoDragging)
        {
            this.lassoDragging = false;

            /* Finalise the polygon only when the user actually traced
             * something — a single click with no drag is meaningless as a
             * region selection. */
            if (this.lassoPoints.size() >= 3)
            {
                this.finishLassoSelection();
            }

            this.lassoPoints.clear();
            return true;
        }

        if (this.isToolbarAreaInside(context))
        {
            return true;
        }

        return super.subMouseReleased(context);
    }

    /**
     * Project every replay's current-frame world position to screen and
     * select the ones whose projected point falls inside the lasso polygon.
     * Selection is applied through the grid view when it exists (so per-
     * column highlights update correctly), otherwise through the legacy flat
     * list. Off-screen / behind-camera replays are silently skipped.
     */
    private void finishLassoSelection()
    {
        if (this.panel == null || this.panel.getData() == null)
        {
            return;
        }

        Camera camera = this.panel.getCamera();
        Area viewport = this.getViewport();

        if (camera == null || viewport.w <= 0 || viewport.h <= 0)
        {
            return;
        }

        /* Snapshot the polygon as int arrays so the hit-test loop doesn't
         * allocate on every replay. */
        int n = this.lassoPoints.size();
        float[] px = new float[n];
        float[] py = new float[n];

        for (int i = 0; i < n; i++)
        {
            int[] p = this.lassoPoints.get(i);
            px[i] = p[0];
            py[i] = p[1];
        }

        int tick = this.panel.getCursor();
        java.util.List<mchorse.bbs_mod.film.replays.Replay> hits = new java.util.ArrayList<>();

        org.joml.Matrix4f vp = new org.joml.Matrix4f(camera.projection).mul(camera.view);
        org.joml.Vector4f clip = new org.joml.Vector4f();

        for (mchorse.bbs_mod.film.replays.Replay r : this.panel.getData().replays.getList())
        {
            double wx = r.keyframes.x.interpolate(tick);
            double wy = r.keyframes.y.interpolate(tick);
            double wz = r.keyframes.z.interpolate(tick);

            /* Translate world position into camera-relative space (matches
             * the convention used by getMouseRay in UIReplaysEditor — the
             * view matrix here is camera-relative, so we subtract the camera
             * position before multiplying). */
            float rx = (float) (wx - camera.position.x);
            float ry = (float) (wy - camera.position.y);
            float rz = (float) (wz - camera.position.z);

            clip.set(rx, ry, rz, 1F);
            vp.transform(clip);

            /* Cull anything behind / on the near plane; perspective divide
             * would otherwise wrap it onto the wrong screen half. */
            if (clip.w <= 1.0E-4F)
            {
                continue;
            }

            float ndcX = clip.x / clip.w;
            float ndcY = clip.y / clip.w;

            /* NDC → viewport pixel space. Y is flipped because OpenGL's +Y
             * is up while screen-space +Y is down. */
            float sx = viewport.x + (ndcX * 0.5F + 0.5F) * viewport.w;
            float sy = viewport.y + (1F - (ndcY * 0.5F + 0.5F)) * viewport.h;

            if (pointInPolygon(sx, sy, px, py, n))
            {
                hits.add(r);
            }
        }

        if (hits.isEmpty())
        {
            return;
        }

        /* setReplay focuses the keyframe editor on the first hit AND drives
         * the row-highlight in the active list/grid. Then add the remaining
         * hits to the selection via per-column selectReplays so we end up
         * with a true multi-replay selection — scrollToReplay-in-a-loop
         * wouldn't work because it clears other columns' picks on each
         * call. */
        mchorse.bbs_mod.ui.film.replays.UIReplaysListPanel listPanel = this.panel.replayEditor.replaysList;

        this.panel.replayEditor.setReplay(hits.get(0), true, false);

        if (hits.size() > 1)
        {
            java.util.List<mchorse.bbs_mod.film.replays.Replay> rest = hits.subList(1, hits.size());

            if (mchorse.bbs_mod.BBSSettings.replayListViewMode.get() == 1 && listPanel.grid != null)
            {
                listPanel.grid.selectReplays(rest);
            }
            else if (mchorse.bbs_mod.BBSSettings.replayListViewMode.get() == 2)
            {
                listPanel.scene.selectReplays(rest);
            }
            else
            {
                listPanel.replays.selectReplays(rest);
            }
        }
    }

    /** Standard ray-cast / even-odd point-in-polygon test. */
    private static boolean pointInPolygon(float x, float y, float[] px, float[] py, int n)
    {
        boolean inside = false;

        for (int i = 0, j = n - 1; i < n; j = i++)
        {
            float yi = py[i];
            float yj = py[j];

            if ((yi > y) != (yj > y))
            {
                float xi = px[i];
                float xj = px[j];
                float t = (y - yi) / (yj - yi);

                if (x < xi + t * (xj - xi))
                {
                    inside = !inside;
                }
            }
        }

        return inside;
    }

    @Override
    public void render(UIContext context)
    {
        Texture texture = BBSRendering.getTexture();
        Area area = this.getViewport();

        Camera camera = this.panel.getCamera();

        camera.copy(this.panel.getWorldCamera());
        camera.view.set(this.panel.lastView);
        camera.projection.set(this.panel.lastProjection);
        context.batcher.flush();

        if (this.referenceImageEnabled && this.referenceImageBehind)
        {
            this.renderReferenceImage(context, area);
        }

        if (texture != null)
        {
            context.batcher.texturedBox(texture.id, Colors.WHITE, area.x, area.y, area.w, area.h, 0, texture.height, texture.width, 0, texture.width, texture.height);
        }

        if (this.referenceImageEnabled && !this.referenceImageBehind)
        {
            this.renderReferenceImage(context, area);
        }

        this.renderCursor(context);

        /* Keep the lines glued to the cursor while dragging — UIElement has
         * no mouseMoved event, so sample here (same trick as the lasso). */
        if (this.centerLinesDragging)
        {
            this.moveCenterLinesTo(area, context.mouseX, context.mouseY);
        }

        boolean needGuides = BBSSettings.editorRuleOfThirds.get()
            || BBSSettings.editorCenterLines.get()
            || BBSSettings.editorCrosshair.get()
            || this.centerLinesMoveActive;
        if (needGuides)
        {
            if (BBSSettings.editorRuleOfThirds.get())
            {
                int guidesColor = BBSSettings.editorGuidesColor.get();

                context.batcher.box(area.x + area.w / 3 - 1, area.y, area.x + area.w / 3, area.y + area.h, guidesColor);
                context.batcher.box(area.x + area.w - area.w / 3, area.y, area.x + area.w - area.w / 3 + 1, area.y + area.h, guidesColor);

                context.batcher.box(area.x, area.y + area.h / 3 - 1, area.x + area.w, area.y + area.h / 3, guidesColor);
                context.batcher.box(area.x, area.y + area.h - area.h / 3, area.x + area.w, area.y + area.h - area.h / 3 + 1, guidesColor);
            }

            if (BBSSettings.editorCenterLines.get() || this.centerLinesMoveActive)
            {
                int guidesColor = BBSSettings.editorGuidesColor.get();
                int x = area.x + Math.round(BBSSettings.editorCenterLinesX.get() * area.w);
                int y = area.y + Math.round(BBSSettings.editorCenterLinesY.get() * area.h);

                context.batcher.box(area.x, y, area.ex(), y + 1, guidesColor);
                context.batcher.box(x, area.y, x + 1, area.ey(), guidesColor);

                /* While the move tool is on, mark the draggable intersection
                 * with a small handle so it reads as grabbable. */
                if (this.centerLinesMoveActive)
                {
                    context.batcher.box(x - 3, y - 3, x + 4, y + 4, Colors.A100 | BBSSettings.primaryColor.get());
                }
            }

            if (BBSSettings.editorCrosshair.get())
            {
                int x = area.mx() + 1;
                int y = area.my() + 1;

                context.batcher.box(x - 4, y - 1, x + 3, y, Colors.setA(Colors.WHITE, 0.5F));
                context.batcher.box(x - 1, y - 4, x, y + 3, Colors.setA(Colors.WHITE, 0.5F));
            }
        }

        /* Current window resolution label (bottom-right, same style as replay name) */
        int resW = BBSRendering.getVideoWidth();
        int resH = BBSRendering.getVideoHeight();
        String resLabel = resW + " × " + resH;
        int resLabelW = context.batcher.getFont().getWidth(resLabel);
        int resLabelH = context.batcher.getFont().getHeight();
        int resX = area.ex() - 4;
        int resY = area.ey() - resLabelH - 5;
        context.batcher.textCard(resLabel, resX - resLabelW, resY, Colors.WHITE, Colors.A50);

        this.panel.getController().renderHUD(context, area);

        if (this.panel.replayEditor.isVisible() && BBSSettings.audioWaveformVisibleInPreview.get())
        {
            RunnerCameraController runner = this.panel.getRunner();
            int w = (int) (area.w * BBSSettings.audioWaveformWidth.get());
            int x = area.x(0.5F, w);
            float tick = this.panel.getCursor() + (runner.isRunning() ? context.getTransition() : 0);

            this.clips.clear();

            for (Clip clip : this.panel.getData().camera.get())
            {
                if (clip instanceof AudioClip)
                {
                    this.clips.add((AudioClip) clip);
                }
            }

            int h = BBSSettings.audioWaveformHeight.get();

            if (BBSSettings.audioWaveformPreviewCombined.get())
            {
                AudioRenderer.renderPreviewCombined(context.batcher, this.clips, tick, x, area.y + 10, w, h, context.menu.width, context.menu.height);
            }
            else
            {
                AudioRenderer.renderAll(context.batcher, this.clips, tick, x, area.y + 10, w, h, context.menu.width, context.menu.height);
            }
        }

        Area a = this.iconRow.area;

        /* Render icon bar */
        context.batcher.gradientVBox(a.x - 6, a.y, a.ex() + 6, a.ey(), 0, Colors.A50);

        if (this.panel.isFlying()) UIDashboardPanels.renderHighlight(context.batcher, this.flight.area);
        if (this.panel.getController().isControlling()) UIDashboardPanels.renderHighlight(context.batcher, this.control.area);
        if (this.panel.getController().isRecording()) UIDashboardPanels.renderHighlight(context.batcher, this.recordReplay.area);
        if (this.panel.recorder.isRecording()) UIDashboardPanels.renderHighlight(context.batcher, this.recordVideo.area);
        if (this.referenceImageEnabled) UIDashboardPanels.renderHighlight(context.batcher, this.referenceImage.area);
        if (
            this.panel.getController().getOnionSkin().enabled.get()
                || this.panel.getController().getMotionPath().enabled.get()
                || this.duplicatorActive
                || this.lassoActive
                || this.centerLinesMoveActive
        )
        {
            UIDashboardPanels.renderHighlight(context.batcher, this.compactTools.area);
        }

        /* While the user is dragging out the lasso, sample the cursor every
         * frame so the polyline keeps up with the mouse. UIElement doesn't
         * fire a mouseMoved event, but render runs at the same cadence used
         * elsewhere in the editor (e.g. UIReplayGrid.HeaderStrip uses the
         * same trick for drag threshold tracking). */
        if (this.lassoDragging)
        {
            int[] last = this.lassoPoints.isEmpty() ? null : this.lassoPoints.get(this.lassoPoints.size() - 1);

            if (last == null || last[0] != context.mouseX || last[1] != context.mouseY)
            {
                this.lassoPoints.add(new int[]{context.mouseX, context.mouseY});
            }
        }

        /* Draw the in-flight lasso polyline. Batcher2D has no line primitive,
         * so we render each captured sample as a 2x2 dot — the cursor is
         * sampled every frame so the dots are dense enough to read as a
         * continuous trace. A separate closing dot from end back to start
         * isn't strictly needed since the polygon hit-test already closes
         * implicitly. */
        if (!this.lassoPoints.isEmpty())
        {
            int color = Colors.A100 | BBSSettings.primaryColor.get();

            for (int[] p : this.lassoPoints)
            {
                context.batcher.box(p[0] - 1, p[1] - 1, p[0] + 1, p[1] + 1, color);
            }
        }
        if (this.panel.getController().isControlling())
        {
            String s = UIKeys.FILM_CONTROLLER_CONTROL_MODE_TOOLTIP.format(KeyCodes.getName(Keys.FILM_CONTROLLER_TOGGLE_CONTROL.getMainKey())).get();
            int w = context.batcher.getFont().getWidth(s);
            int height = context.batcher.getFont().getHeight();

            context.batcher.textCard(s, a.mx(w), a.y - height - 5);
        }

        context.batcher.clip(this.area, context);
        super.render(context);
        context.batcher.unclip(context);
    }

    private void renderReferenceImage(UIContext context, Area area)
    {
        if (this.referenceImageLink == null || this.referenceImageOpacity <= 0F)
        {
            return;
        }

        Texture texture = BBSModClient.getTextures().getTexture(this.referenceImageLink);

        if (texture == null || !texture.isValid() || texture == BBSModClient.getTextures().getError())
        {
            return;
        }

        float scale = Math.min(area.w / (float) Math.max(1, texture.width), area.h / (float) Math.max(1, texture.height));
        float w = texture.width * scale;
        float h = texture.height * scale;
        float x = area.x + (area.w - w) / 2F;
        float y = area.y + (area.h - h) / 2F;
        int color = Colors.setA(Colors.WHITE, MathUtils.clamp(this.referenceImageOpacity, 0F, 1F));

        context.batcher.texturedBox(texture, color, x, y, w, h, 0, 0, texture.width, texture.height, texture.width, texture.height);
    }

    private static class UIReferenceImageOverlayPanel extends UIMessageBarOverlayPanel
    {
        private final UIFilmPreview preview;
        private final UIFileLinkList list;
        private final UITrackpad opacity;
        private final UIIcon mode;
        private final UIIcon folder;

        public UIReferenceImageOverlayPanel(UIFilmPreview preview)
        {
            super(IKey.constant("Reference image"), IKey.constant("Pick a PNG from the reference_images folder."));

            this.preview = preview;
            this.confirm.label = IKey.constant("Use image");
            this.confirm.w(100);

            this.folder = new UIIcon(Icons.FOLDER, (b) -> UIUtils.openFolder(preview.getReferenceFolder()));
            this.folder.tooltip(IKey.constant("Open reference folder"), Direction.LEFT);
            this.icons.add(this.folder);

            this.mode = new UIIcon(() -> preview.referenceImageBehind ? Icons.POSE : Icons.IMAGE, (b) ->
            {
                preview.referenceImageBehind = !preview.referenceImageBehind;
                this.refreshModeTooltip();
            });
            this.icons.add(this.mode);
            this.refreshModeTooltip();

            this.opacity = new UITrackpad((value) -> preview.referenceImageOpacity = MathUtils.clamp(value.floatValue(), 0F, 1F));
            this.opacity.limit(0D, 1D);
            this.opacity.setValue(preview.referenceImageOpacity);
            this.opacity.tooltip(IKey.constant("Transparency / opacity"));
            this.opacity.relative(this.content).x(6).y(36).w(1F, -12);

            this.list = new UIFileLinkList((link) ->
            {
                preview.referenceImageLink = link;
                preview.referenceImageEnabled = true;
            });
            this.list.filter((link) -> link.path.endsWith("/") || link.path.toLowerCase(java.util.Locale.ROOT).endsWith(".png"));
            this.list.background();
            this.list.relative(this.content).xy(6, 62).w(1F, -12).h(1F, -96);
            this.list.setPath(preview.getReferenceFolderLink(), false);

            if (preview.referenceImageLink != null)
            {
                this.list.setCurrent(preview.referenceImageLink, true);
            }

            this.content.add(this.opacity, this.list);
        }

        private void refreshModeTooltip()
        {
            this.mode.tooltip(IKey.constant(this.preview.referenceImageBehind ? "Mode: behind preview" : "Mode: transparent overlay"), Direction.LEFT);
        }

        @Override
        public void confirm()
        {
            UIFileLinkList.FileLink file = this.list.getCurrentFirst();

            if (file != null && !file.folder && file.link.path.toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
            {
                this.preview.referenceImageLink = file.link;
                this.preview.referenceImageEnabled = true;
            }

            super.confirm();
        }
    }

    private void renderCursor(UIContext context)
    {
        net.minecraft.client.render.Camera /* NECESSARY */ mcCamera = MinecraftClient.getInstance().gameRenderer.getCamera();
        MatrixStack stack = RenderSystem.getModelViewStack();

        stack.push();

        stack.multiplyPositionMatrix(context.batcher.getContext().getMatrices().peek().getPositionMatrix());
        stack.translate(area.x + 16, area.ey() - 12, 0F);
        stack.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(mcCamera.getPitch()));
        stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(mcCamera.getYaw()));
        stack.scale(-1F, -1F, -1F);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.renderCrosshair(10);

        stack.pop();
        RenderSystem.applyModelViewMatrix();
    }
}
