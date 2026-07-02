package mchorse.bbs_mod;

import java.io.File;
import java.util.HashSet;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.SettingsBuilder;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.ui.ValueColors;
import mchorse.bbs_mod.settings.values.ui.ValueEditorLayout;
import mchorse.bbs_mod.settings.values.ui.ValueLanguage;
import mchorse.bbs_mod.settings.values.ui.ValueOnionSkin;
import mchorse.bbs_mod.settings.values.ui.ValueMotionPath;
import mchorse.bbs_mod.settings.values.ui.ValueOrder;
import mchorse.bbs_mod.settings.values.ui.ValueStringKeys;
import mchorse.bbs_mod.settings.values.ui.ValueStringList;
import mchorse.bbs_mod.settings.values.ui.ValueVideoSettings;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;

public class BBSSettings {

	private static final int LIGHT_THEME = 0;
	private static final int DARK_THEME = 1;
	private static final int DEFAULT_THEME = DARK_THEME;
	private static final float DEFAULT_BACKGROUND_BRIGHTNESS = 1F;
	private static final float MIN_BACKGROUND_BRIGHTNESS = 0.5F;
	private static final float MAX_BACKGROUND_BRIGHTNESS = 1.5F;
	private static final float IDENTITY_BRIGHTNESS = 1F;
	private static final float BRIGHTNESS_EPSILON = 0.001F;
	private static final int DEFAULT_PRIMARY_COLOR = 0xff3242;
	private static final int LIGHT_CHROME_SURFACE = 0xffe6e9ef;
	private static final int DARK_CHROME_SURFACE = 0xff111316;
	private static final int LIGHT_BASE_SURFACE = 0xfff1f4f8;
	private static final int DARK_BASE_SURFACE = 0xff171a1f;
	private static final int LIGHT_RAISED_SURFACE = 0xfff8fafd;
	private static final int DARK_RAISED_SURFACE = 0xff1d2127;
	private static final int LIGHT_DEEP_SURFACE = 0xffdee4ed;
	private static final int DARK_DEEP_SURFACE = 0xff0f1217;
	private static final int LIGHT_DIVIDER_COLOR = 0xffc2cbd8;
	private static final int DARK_DIVIDER_COLOR = 0xff30353d;

	/* Compatibility aliases for Stolen-Art-only code. They resolve to BBS FS' dark theme values. */
	public static final int FS_PRIMARY_COLOR = DEFAULT_PRIMARY_COLOR;
	public static final int FS_BACKDROP_SURFACE = DARK_CHROME_SURFACE & Colors.RGB;
	public static final int FS_CHROME_SURFACE = DARK_CHROME_SURFACE & Colors.RGB;
	public static final int FS_BASE_SURFACE = DARK_BASE_SURFACE & Colors.RGB;
	public static final int FS_RAISED_SURFACE = DARK_RAISED_SURFACE & Colors.RGB;
	public static final int FS_DEEP_SURFACE = DARK_DEEP_SURFACE & Colors.RGB;
	public static final int FS_DIVIDER_COLOR = DARK_DIVIDER_COLOR & Colors.RGB;

	/** Legacy setting id kept so old configs load; theme slot 4 is now FS. */
	public static final int FLAT_BACKDROP_COLOR = FS_BACKDROP_SURFACE;
	public static final int FLAT_MENU_COLOR = FS_RAISED_SURFACE;

	public static ValueColors favoriteColors;
	public static ValueColors recentColors;
	public static ValueStringKeys disabledSheets;
	/** Quick-access folders pinned in the texture picker (Link strings). */
	public static ValueStringList pinnedTextureFolders;
	/** Row/cell size of the texture picker file list — Ctrl+scroll grows it into a thumbnail grid. */
	public static ValueInt texturePickerThumbnailSize;
	public static ValueLanguage language;
	public static ValueInt primaryColor;
	public static ValueInt stencilHighlightColor;
	public static ValueInt editorBackgroundColor;
	public static ValueInt flatBackgroundColor;
	public static ValueInt ambienceTheme;
	public static ValueBoolean ambienceOrbsEnabled;
	public static ValueInt ambienceOrbStyle;
	public static ValueInt ambienceOrbBlur;
	public static ValueInt ambienceOrbBrightness;
	public static ValueInt ambienceOrbSpread;
	public static ValueInt ambienceHue;
	public static ValueInt ambienceSaturation;
	public static ValueInt ambienceLightness;
	public static ValueInt ambienceStrength;
	public static ValueBoolean enableTrackpadIncrements;
	public static ValueBoolean enableTrackpadScrolling;
	public static ValueInt userIntefaceScale;
	public static ValueInt interfaceRoundness;
	public static ValueInt sliderRoundness;
	public static ValueBoolean codexRounding;
	public static ValueInt tooltipStyle;
	public static ValueInt theme;
	public static ValueFloat fov;
	public static ValueBoolean hsvColorPicker;
	public static ValueBoolean forceQwerty;
	public static ValueBoolean freezeModels;
	public static ValueFloat axesScale;
	public static ValueFloat axesThickness;
	public static ValueBoolean uniformScale;
	public static ValueBoolean clickSound;
	public static ValueBoolean replayListGridView;
	/** 0 = regular list, 1 = horizontal grid, 2 = Blender/Roblox scene collection.
	 *  Kept separate from {@link #replayListGridView} (legacy boolean) for config
	 *  compatibility — old configs that have grid_view=true map to mode 1. */
	public static ValueInt replayListViewMode;
	/** When false, the replay list rows render as name-only (no live model
	 *  preview). Toggled by the eye icon in the replay-list bar; the eye
	 *  doubles as the visual "preview enabled" indicator. */
	public static ValueBoolean replayListShowPreview;
	public static ValueBoolean gizmos;
	public static ValueBoolean transformLocalDefault;
	public static ValueBoolean poseMirrorEdit;
	public static ValueBoolean poseAlternateInvert;

	/* Personalization */
	public static ValueInt selectionHighlightColor;
	public static ValueBoolean focusSearchOnOpenMorphing;

	/* 3D rotate sphere / trackball gizmo */
	public static ValueBoolean rotateSphere;
	public static ValueInt rotateSphereColor;
	public static ValueBoolean hideRotationRings;
	public static ValueBoolean ray3DForRGS;
	public static ValueFloat trackballSensitivity;
	public static ValueBoolean rotate3dSphere;
	public static ValueInt rotate3dSphereMode;
	public static ValueInt rotate3dSphereColor;
	public static ValueBoolean rotateHideRings;
	public static ValueBoolean axesKeepScreenSize;
	public static ValueBoolean hideInactiveHandles;
	public static ValueFloat snapTranslate;
	public static ValueFloat snapRotate;
	public static ValueFloat snapScale;
	public static ValueInt transformSpace;
	public static ValueBoolean transformHotkeys3dRay;
	public static ValueOrder translateHotkeyOrder;
	public static ValueOrder scaleHotkeyOrder;
	public static ValueOrder rotateHotkeyOrder;

	public static ValueBoolean enableCursorRendering;
	public static ValueBoolean enableMouseButtonRendering;
	public static ValueBoolean enableKeystrokeRendering;
	public static ValueInt keystrokeOffset;
	public static ValueInt keystrokeMode;

	public static ValueLink backgroundImage;
	public static ValueInt backgroundColor;

	public static ValueBoolean chromaSkyEnabled;
	public static ValueInt chromaSkyColor;
	public static ValueBoolean chromaSkyTerrain;
	public static ValueFloat chromaSkyBillboard;

	public static ValueInt scrollbarShadow;
	public static ValueInt scrollbarWidth;
	public static ValueFloat scrollingSensitivity;
	public static ValueFloat scrollingSensitivityHorizontal;
	public static ValueBoolean scrollingSmoothness;
	public static ValueBoolean scrollingDisableSmoothnessInEditors;

	public static ValueBoolean multiskinMultiThreaded;

	public static ValueString videoEncoderPath;
	public static ValueBoolean videoEncoderLog;
	public static ValueBoolean worldExportResizeWindow;
	public static ValueVideoSettings videoSettings;
	public static ValueBoolean videoLimitFrameRate;

	public static ValueFloat editorCameraSpeed;
	public static ValueFloat editorCameraAngleSpeed;
	public static ValueInt duration;
	public static ValueBoolean editorLoop;
	public static ValueInt editorJump;
	public static ValueInt editorGuidesColor;
	public static ValueBoolean editorRuleOfThirds;
	public static ValueBoolean editorCenterLines;
	public static ValueFloat editorCenterLinesX;
	public static ValueFloat editorCenterLinesY;
	public static ValueBoolean editorCrosshair;
	public static ValueBoolean editorSeconds;
	public static ValueBoolean editorTimelineGrid;
	public static ValueInt editorPeriodicSave;
	public static ValueBoolean editorHorizontalFlight;
	public static ValueBoolean editorOrbitMovementRequiresFlight;
	public static ValueBoolean editorOrbitCenterMarker;
	public static ValueBoolean editorOrbitTeleportOnSwitch;
	public static ValueFloat editorOrbitFov;
	public static ValueFloat editorCameraSmoothness;
	public static ValueInt editorCameraMode;
	public static ValueBoolean editorPlayerFollowsCamera;
	public static ValueEditorLayout editorLayoutSettings;
	public static ValueOnionSkin editorOnionSkin;
	public static ValueMotionPath editorMotionPath;
	public static ValueBoolean editorSnapToMarkers;
	public static ValueBoolean editorClipPreview;
	public static ValueBoolean editorRewind;
	public static ValueBoolean editorHorizontalClipEditor;
	public static ValueBoolean editorMinutesBackup;
	public static ValueInt editorTrackWidth;
	public static ValueBoolean keyframeVerticalGrid;
	public static ValueBoolean keyframeHorizontalGrid;
	public static ValueBoolean keyframeThinLines;
	public static ValueBoolean cameraVerticalGrid;
	public static ValueBoolean expandPoseTabsByDefault;
	public static ValueBoolean poseRightClickInsert;
	public static ValueBoolean altRightClickLimbKeyframe;
	public static ValueBoolean altRightClickPoseFallbackInsert;
	public static ValueBoolean alwaysShowPoseLimbTracks;
	public static ValueInt keyframeDefaultShape;
	public static ValueInt keyframePointSize;
	public static ValueInt keyframeTrackLineSize;

	/* Better gizmo */
	public static ValueFloat gizmoScale;
	public static ValueFloat gizmoThickness;
	public static ValueFloat gizmoPaneSize;
	public static ValueBoolean gizmoFixedScreenSize;
	public static ValueFloat gizmoFixedSizeFactor;

	public static ValueInt editorPreviewSizeMode;
	public static ValueInt editorPreviewCustomWidth;
	public static ValueInt editorPreviewCustomHeight;
	public static ValueFloat editorPreviewResolutionScale;
	public static ValueBoolean editorClipAutoName;

	public static ValueFloat recordingCountdown;
	public static ValueBoolean recordingSwipeDamage;
	public static ValueBoolean editorReplayTabs;
	public static ValueBoolean recordingOverlays;
	public static ValueInt recordingPoseTransformOverlays;
	public static ValueBoolean recordingCameraPreview;
	public static ValueBoolean recordingFreePlayheadAfterLiveRecording;
	public static ValueBoolean recordingReturnPlayheadAfterLiveUndo;

	public static ValueBoolean renderAllModelBlocks;
	public static ValueBoolean clickModelBlocks;
	public static ValueBoolean renderAllEntities;

	public static ValueString entitySelectorsPropertyWhitelist;

	public static ValueBoolean damageControl;

	public static ValueFloat backgroundBrightness;
	public static ValueBoolean interfaceShadows;
	public static ValueBoolean darkMode;
	/** When on, the Batcher2D box/text chokepoints invert grayscale colours
	 *  (white ↔ black, dark gray ↔ light gray) and leave coloured accents
	 *  (red / green / blue / primary tint / etc.) untouched — flips the
	 *  whole UI to a light theme in one toggle without touching every
	 *  individual call site. */
	public static ValueBoolean lightTheme;
	/** Font Identifier used to render BBS UI text only. Scoped exclusively
	 *  to {@code Batcher2D} so vanilla world text (nametags, item names,
	 *  {@code bbs:label} 3D rendering, inventory tooltips) stays on
	 *  {@code MinecraftClient.textRenderer} and is never affected. Stored
	 *  as a string ("namespace:path") so unknown fonts from
	 *  resourcepacks/mods still round-trip without breaking config. */
	public static ValueString uiFont;
	/** Percentage font size for BBS UI text only. Applied in the Batcher2D
	 *  font wrapper so in-world nametags and bbs:label rendering stay on
	 *  Minecraft's vanilla text path. */
	public static ValueInt uiFontSize;
	/** When off, the Batcher2D text chokepoint suppresses the drop shadow for
	 *  every BBS UI text draw. Scoped to {@code Batcher2D} only — vanilla
	 *  in-world text (nametags, item names, {@code bbs:label}, tooltips)
	 *  keeps its own shadow behaviour. Default on to preserve existing look. */
	public static ValueBoolean uiTextShadow;
	/** When on, ModernUI's text engine renders MC text in its smooth /
	 *  anti-aliased mode (the engine ModernUI installs globally as a
	 *  Fabric mod — see ModernUI-MC). When off, ModernUI's font-behaviour
	 *  is switched to {@code KEEP_ALL}, which routes glyph data through
	 *  vanilla MC's bitmap fonts — the closest in-session approximation
	 *  of pure vanilla rendering ModernUI exposes without a restart. The
	 *  flip is wired to the in-game F8 keybind via
	 *  {@code mchorse.bbs_mod.client.font.ModernUIFontToggle}; setting
	 *  this through any other route (config-edit, scripted) also takes
	 *  effect on next BBS startup because we re-apply it from
	 *  {@code ClientLifecycleEvents.CLIENT_STARTED}. Default on so new
	 *  installs see the smooth font without configuration. */
	public static ValueBoolean uiUseSmoothFont;

	public static ValueBoolean shaderCurvesEnabled;

	public static ValueBoolean audioWaveformVisibleInPreview;
	public static ValueBoolean audioWaveformVisibleInKeyframes;
	public static ValueInt audioWaveformDensity;
	public static ValueFloat audioWaveformWidth;
	public static ValueInt audioWaveformHeight;
	public static ValueBoolean audioWaveformFilename;
	public static ValueBoolean audioWaveformTime;
	public static ValueBoolean audioWaveformPreviewCombined;

	public static ValueString cdnUrl;
	public static ValueString cdnToken;

	public static int primaryColor() {
		return primaryColor(Colors.A50);
	}

	public static int primaryColor(int alpha) {
		return withAlpha(primaryColor == null ? DEFAULT_PRIMARY_COLOR : primaryColor.get(), alpha);
	}

	public static boolean isLightTheme() {
		return theme != null && theme.get() == LIGHT_THEME;
	}

	private static int withAlpha(int color, int alpha) {
		return (color & Colors.RGB) | alpha;
	}

	private static int getThemeColor(int lightColor, int darkColor) {
		return isLightTheme() ? lightColor : darkColor;
	}

	/**
	 * Background colour used for editor surfaces (timeline body, keyframe panel
	 * body) — anything that should be tinted by the user-chosen "Background colour"
	 * picker rather than the primary colour.
	 */
	public static int editorBackgroundColor() {
		return editorBackgroundColor(Colors.A50);
	}

	public static int editorBackgroundColor(int alpha) {
		return color(raisedSurface(), alpha);
	}

	public static int flatBackgroundColor(int alpha) {
		return fsBackdropSurface(alpha);
	}

	public static boolean isFSTheme() {
		return true;
	}

	public static boolean isFlatTheme() {
		return true;
	}

	public static int fsPrimaryColor() {
		return DEFAULT_PRIMARY_COLOR;
	}

	public static int fsBackdropSurface() {
		return fsBackdropSurface(Colors.A100);
	}

	public static int fsBackdropSurface(int alpha) {
		return color(chromeSurface(), alpha);
	}

	public static int fsChromeSurface() {
		return chromeSurface();
	}

	public static int fsBaseSurface() {
		return baseSurface();
	}

	public static int fsRaisedSurface() {
		return raisedSurface();
	}

	public static int fsDeepSurface() {
		return deepSurface();
	}

	public static int fsDividerColor() {
		return dividerColor();
	}

	public static int chromeSurface() {
		return getThemeSurface(LIGHT_CHROME_SURFACE, DARK_CHROME_SURFACE);
	}

	public static int baseSurface() {
		return getThemeSurface(LIGHT_BASE_SURFACE, DARK_BASE_SURFACE);
	}

	public static int raisedSurface() {
		return getThemeSurface(LIGHT_RAISED_SURFACE, DARK_RAISED_SURFACE);
	}

	public static int deepSurface() {
		return getThemeSurface(LIGHT_DEEP_SURFACE, DARK_DEEP_SURFACE);
	}

	public static boolean lightInputs = false;

	public static int inputSurface() {
		return lightInputs ? raisedSurface() : deepSurface();
	}

	public static int dividerColor() {
		return getThemeColor(LIGHT_DIVIDER_COLOR, DARK_DIVIDER_COLOR);
	}

	public static int color(int color, int alpha) {
		return withAlpha(color, alpha);
	}

	public static int accentOverlay(int alpha) {
		return primaryColor(alpha);
	}

	private static float getBackgroundBrightnessFactor() {
		return backgroundBrightness == null ? DEFAULT_BACKGROUND_BRIGHTNESS : backgroundBrightness.get();
	}

	private static int applyBackgroundBrightness(int color) {
		float brightness = MathUtils.clamp(getBackgroundBrightnessFactor(), MIN_BACKGROUND_BRIGHTNESS, MAX_BACKGROUND_BRIGHTNESS);

		if (Math.abs(brightness - IDENTITY_BRIGHTNESS) < BRIGHTNESS_EPSILON) {
			return color;
		}

		int a = color & 0xff000000;
		int r = (color >> 16) & 0xff;
		int g = (color >> 8) & 0xff;
		int b = color & 0xff;

		if (brightness < 1F) {
			r = Math.round(r * brightness);
			g = Math.round(g * brightness);
			b = Math.round(b * brightness);
		}
		else {
			float factor = brightness - 1F;

			r += Math.round((255 - r) * factor);
			g += Math.round((255 - g) * factor);
			b += Math.round((255 - b) * factor);
		}

		r = MathUtils.clamp(r, 0, 255);
		g = MathUtils.clamp(g, 0, 255);
		b = MathUtils.clamp(b, 0, 255);

		return a | (r << 16) | (g << 8) | b;
	}

	private static int getThemeSurface(int lightColor, int darkColor) {
		return applyBackgroundBrightness(getThemeColor(lightColor, darkColor));
	}

	public static int fsPanelShadowOpaqueColor() {
		return Colors.A25 | FS_PRIMARY_COLOR;
	}

	public static int fsPanelShadowTransparentColor() {
		return Colors.setA(FS_PRIMARY_COLOR, 0F);
	}

	public static int panelShadowOpaqueColor() {
		return Colors.A25 | (primaryColor == null ? DEFAULT_PRIMARY_COLOR : primaryColor.get());
	}

	public static int panelShadowTransparentColor() {
		return Colors.setA(primaryColor == null ? DEFAULT_PRIMARY_COLOR : primaryColor.get(), 0F);
	}

	/** The user-chosen Flat base colour — the lighter of the two flat surfaces
	 *  (full-screen backdrop + recessed inputs). RGB only. */
	public static int flatBase() {
		return FS_BASE_SURFACE;
	}

	/** The darker companion surface (menu panels / editor bodies), derived from
	 *  {@link #flatBase()} by scaling it toward black. The 0.72 factor preserves
	 *  the same darker/lighter relationship the default flat colours shipped
	 *  with ({@code 0x0c0d10} backdrop vs {@code 0x08090c} menus) and generalises
	 *  it to any hue: a brown base gives a darker brown, white gives a soft grey,
	 *  jade gives a deeper jade — hue + saturation are kept, only lightness drops. */
	public static int flatMenu() {
		return FS_RAISED_SURFACE;
	}

	/** Whether the chosen Flat base reads as a light colour, so UI text must flip
	 *  dark to stay readable (see {@link #themedColor}). Perceptual luminance with
	 *  a mid-high threshold so only genuinely light backgrounds trigger the flip. */
	public static boolean isFlatBaseLight() {
		return false;
	}

	private static int scaleRgbToward(int rgb, float factor) {
		int r = MathUtils.clamp(Math.round(((rgb >> 16) & 0xff) * factor), 0, 255);
		int g = MathUtils.clamp(Math.round(((rgb >> 8) & 0xff) * factor), 0, 255);
		int b = MathUtils.clamp(Math.round((rgb & 0xff) * factor), 0, 255);

		return (r << 16) | (g << 8) | b;
	}

	public static boolean isCodexRoundingEnabled() {
		return codexRounding != null && codexRounding.get();
	}

	public static int codexRoundingBackdropColor() {
		return 0x99000000;
	}

	/** Suppress-depth counter for {@link #themedColor}: when > 0, theming
	 *  is bypassed and colours pass through unchanged. Used by widgets
	 *  that want to opt out of the light-theme text inversion (notably
	 *  {@code UIButton}, so a button's white label stays white on its
	 *  dark background rather than flipping to black-on-dark). Push /
	 *  pop must always balance — use a try/finally around the render
	 *  block. Single-threaded UI, no atomics needed. */
	private static int themingSuppressDepth = 0;

	public static void pushSuppressTheming()
	{
		themingSuppressDepth++;
	}

	public static void popSuppressTheming()
	{
		if (themingSuppressDepth > 0)
		{
			themingSuppressDepth--;
		}
	}

	public static int themedColor(int color) {
		if (!isLightTheme() || themingSuppressDepth > 0) {
			return color;
		}

		return (color & 0xFFFFFF) == 0xFFFFFF ? (color & 0xFF000000) : color;
	}

	/**
	 * Icon tint for the light theme: a neutral white-ish icon is mapped to a
	 * medium grey so it stays visible on the bright surface without being as
	 * harsh as the near-black {@link #themedColor} flip. Coloured icons are
	 * left alone; dark neutral icons flip normally.
	 */
	/**
	 * Icons keep their natural colour in every theme — on the light theme
	 * Icons keep their source color and are drawn without extra effects.
	 */
	public static int themedIcon(int color) {
		return themedColor(color);
	}

	public static int getDefaultDuration() {
		return duration == null ? 30 : duration.get();
	}

	public static float getFov() {
		return BBSSettings.fov == null ? MathUtils.toRad(70) : MathUtils.toRad(BBSSettings.fov.get());
	}

	public static float getAxesDistanceScale(float distance) {
		return getAxesDistanceScale(distance, getFov());
	}

	public static float getAxesDistanceScale(float distance, float fov) {
		if (axesKeepScreenSize != null && axesKeepScreenSize.get()) {
			float tanFov = (float) Math.tan(fov / 2.0);
			float scale = (distance / 5F) * (tanFov / 0.4663F);

			return Math.max(scale, 0.0001F);
		}

		return 1F;
	}

	public static boolean isHorizontalClipEditorEffective() {
		return editorHorizontalClipEditor.get();
	}

	/**
	 * Returns the user-configured default shape for newly created keyframes. Falls back to
	 * {@link KeyframeShape#SQUARE} before settings are registered or if the stored ordinal
	 * is out of range (e.g. after the enum shrinks in a future version).
	 */
	public static KeyframeShape getDefaultKeyframeShape() {
		if (keyframeDefaultShape == null) {
			return KeyframeShape.SQUARE;
		}

		int index = keyframeDefaultShape.get();
		KeyframeShape[] values = KeyframeShape.values();

		return index >= 0 && index < values.length ? values[index] : KeyframeShape.SQUARE;
	}

	public static void register(SettingsBuilder builder) {
		HashSet<String> defaultFilters = new HashSet<>();

		defaultFilters.add("item_off_hand");
		defaultFilters.add("item_head");
		defaultFilters.add("item_chest");
		defaultFilters.add("item_legs");
		defaultFilters.add("item_feet");
		defaultFilters.add("vX");
		defaultFilters.add("vY");
		defaultFilters.add("vZ");
		defaultFilters.add("grounded");
		defaultFilters.add("stick_rx");
		defaultFilters.add("stick_ry");
		defaultFilters.add("trigger_l");
		defaultFilters.add("trigger_r");
		defaultFilters.add("extra1_x");
		defaultFilters.add("extra1_y");
		defaultFilters.add("extra2_x");
		defaultFilters.add("extra2_y");

		/* NOTE: category reorganization (appearance was split into
		 * appearance/personalization/transformation). A setting's storage key
		 * is "category/id", so settings moved to a new category would otherwise
		 * reset to default on first load — {@link #migrateLegacyCategoryKeys}
		 * (called at the end of this method) copies the old saved values over. */
		builder.category("appearance");
		builder.register(language = new ValueLanguage("language"));
		enableTrackpadIncrements = builder.getBoolean("trackpad_increments", true);
		enableTrackpadScrolling = builder.getBoolean("trackpad_scrolling", true);
		/* BBS UI scale — fully decoupled from Minecraft's integer gui scale.
		 * 0 → auto (fall back to Minecraft's own GUI scale).
		 * 1..15 → fractional 10%-per-step around a baseline of effective scale
		 * 2.0 at step 10 (the visual size of the old MC GUI scale 2 default).
		 * {@link mchorse.bbs_mod.BBSModClient#getGUIScaleFactor()} maps the
		 * step to {@code 2.0 * 1.10^(n - 10)} and the BBS UI applies that
		 * value directly to {@code Window.setScaleFactor(double)} when a BBS
		 * screen is open — bypassing MC's integer-only gui-scale option so
		 * every Ctrl+= / Ctrl+- press changes the rendered size by 10%.
		 * Ctrl+= / Ctrl+- shift the step by 1. The persisted key is
		 * {@code ui_scale_bbs}; it was renamed from {@code ui_scale_step}
		 * when the semantics changed (default and range moved), so any old
		 * value is ignored and the user starts at the new default 10 — which
		 * still renders the same as the old default. */
		userIntefaceScale = builder.getInt("ui_scale_bbs", 10, 0, 15);
		fov = builder.getFloat("fov", 70, 0, 180);
		hsvColorPicker = builder.getBoolean("hsv_color_picker", true);
		forceQwerty = builder.getBoolean("force_qwerty", false);
		freezeModels = builder.getBoolean("freeze_models", false);
		focusSearchOnOpenMorphing = builder.getBoolean("focus_search_morphing", false);
		uniformScale = builder.getBoolean("uniform_scale", false);
		clickSound = builder.getBoolean("click_sound", false);
		editorClipAutoName = builder.getBoolean("clip_auto_name", true);
		replayListGridView = builder.getBoolean("replay_list_grid_view", false);
		replayListViewMode = builder.getInt("replay_list_view_mode", 2, 0, 2);
		replayListShowPreview = builder.getBoolean("replay_list_show_preview", true);
		keyframeVerticalGrid = builder.getBoolean("keyframe_vertical_grid", true);
		keyframeHorizontalGrid = builder.getBoolean("keyframe_horizontal_grid", true);
		cameraVerticalGrid = builder.getBoolean("camera_vertical_grid", true);
		expandPoseTabsByDefault = builder.getBoolean("expand_pose_tabs_by_default", false);
		poseRightClickInsert = builder.getBoolean("pose_right_click_insert", true);
		altRightClickLimbKeyframe = builder.getBoolean("alt_right_click_limb_keyframe", true);
		altRightClickPoseFallbackInsert = builder.getBoolean("alt_right_click_pose_fallback_insert", false);
		alwaysShowPoseLimbTracks = builder.getBoolean("always_show_pose_limb_tracks", true);
		favoriteColors = new ValueColors("favorite_colors");
		recentColors = new ValueColors("recent_colors");
		disabledSheets = new ValueStringKeys("disabled_sheets");
		disabledSheets.set(defaultFilters);
		builder.register(favoriteColors);
		builder.register(recentColors);
		builder.register(disabledSheets);
		pinnedTextureFolders = new ValueStringList("pinned_texture_folders");
		builder.register(pinnedTextureFolders);
		texturePickerThumbnailSize = builder.getInt("texture_picker_thumbnail_size", 16, 16, 128);

		builder.category("personalization");
		backgroundBrightness = builder.getFloat("background_brightness", DEFAULT_BACKGROUND_BRIGHTNESS, MIN_BACKGROUND_BRIGHTNESS, MAX_BACKGROUND_BRIGHTNESS);
		interfaceShadows = builder.getBoolean("interface_shadows", true);
		primaryColor = builder.getInt("primary_color", DEFAULT_PRIMARY_COLOR).color();
		stencilHighlightColor = builder.getInt("stencil_highlight_color", 0x2EFFFFFF).colorAlpha();
		selectionHighlightColor = builder.getInt("selection_highlight_color", 0x2effffff).colorAlpha();
		theme = builder.getInt("theme", DEFAULT_THEME);
		tooltipStyle = theme;
		uiFontSize = builder.getInt("ui_font_size", 100, 50, 200);
		editorTrackWidth = builder.getInt("track_width", 2, 1, 10);
		keyframeDefaultShape = builder.getInt("keyframe_default_shape", 0, 0, KeyframeShape.values().length - 1);
		keyframePointSize = builder.getInt("keyframe_point_size", 50, 50, 100);
		keyframeTrackLineSize = builder.getInt("keyframe_track_line_size", 50, 50, 100);

		/* Compatibility-only values for Stolen-Art features that still reference
		 * old customization fields. They are hidden and no longer drive the menu theme. */
		darkMode = builder.getBoolean("dark_mode", false);
		darkMode.invisible();
		lightTheme = builder.getBoolean("light_theme", false);
		lightTheme.invisible();
		uiFont = builder.getString("ui_font", "minecraft:default");
		uiFont.invisible();
		uiTextShadow = builder.getBoolean("ui_text_shadow", true);
		uiTextShadow.invisible();
		uiUseSmoothFont = builder.getBoolean("ui_use_smooth_font", true);
		uiUseSmoothFont.invisible();
		editorBackgroundColor = builder.getInt("editor_background_color", 0x202024).color();
		editorBackgroundColor.invisible();
		flatBackgroundColor = builder.getInt("flat_background_color", FLAT_BACKDROP_COLOR).color();
		flatBackgroundColor.invisible();
		ambienceTheme = builder.getInt("ambience_theme", 4, 4, 4);
		ambienceTheme.invisible();
		ambienceOrbsEnabled = builder.getBoolean("ambience_orbs_enabled", false);
		ambienceOrbsEnabled.invisible();
		ambienceOrbStyle = builder.getInt("ambience_orb_style", 0, 0, 0);
		ambienceOrbStyle.invisible();
		ambienceOrbBlur = builder.getInt("ambience_orb_blur", 55, 55, 55);
		ambienceOrbBlur.invisible();
		ambienceOrbBrightness = builder.getInt("ambience_orb_brightness", 75, 75, 75);
		ambienceOrbBrightness.invisible();
		ambienceOrbSpread = builder.getInt("ambience_orb_spread", 100, 100, 100);
		ambienceOrbSpread.invisible();
		ambienceHue = builder.getInt("ambience_hue", 262, 262, 262);
		ambienceHue.invisible();
		ambienceSaturation = builder.getInt("ambience_saturation", 88, 88, 88);
		ambienceSaturation.invisible();
		ambienceLightness = builder.getInt("ambience_lightness", 63, 63, 63);
		ambienceLightness.invisible();
		ambienceStrength = builder.getInt("ambience_strength", 0, 0, 0);
		ambienceStrength.invisible();
		interfaceRoundness = builder.getInt("interface_roundness", 0, 0, 0);
		interfaceRoundness.invisible();
		/* Adjustable corner radius for sliders only (ported slider rounding).
		 * Default 7 matches the rest of the UI's pinned roundness; 0 = square. */
		sliderRoundness = builder.getInt("slider_roundness", 7, 0, 16);
		codexRounding = builder.getBoolean("codex_rounding", false);
		codexRounding.invisible();

		builder.category("transformation");
		gizmos = builder.getBoolean("gizmos", true);
		axesScale = builder.getFloat("axes_scale", 1F, 0F, 10F);
		axesThickness = builder.getFloat("axes_thickness", 1F, 0.25F, 3F);
		gizmoFixedScreenSize = builder.getBoolean("fixed_screen_size", false);
		rotateSphere = builder.getBoolean("rotate_sphere", true);
		rotateSphereColor = builder.getInt("rotate_sphere_color", 0x33ffffff).colorAlpha();
		hideRotationRings = builder.getBoolean("hide_rotation_rings", false);
		transformLocalDefault = builder.getBoolean("transform_local_default", false);
		ray3DForRGS = builder.getBoolean("ray_3d_rgs", true);
		trackballSensitivity = builder.getFloat("trackball_sensitivity", 1F, 0.1F, 5F);
		rotate3dSphere = rotateSphere;
		rotate3dSphereMode = builder.getInt("rotate_3d_sphere_mode", 0);
		rotate3dSphereColor = rotateSphereColor;
		rotateHideRings = hideRotationRings;
		axesKeepScreenSize = gizmoFixedScreenSize;
		hideInactiveHandles = builder.getBoolean("hide_inactive_handles", true);
		snapTranslate = builder.getFloat("snap_translate", 1F, 0.001F, 100F);
		snapRotate = builder.getFloat("snap_rotate", 5F, 0.001F, 90F);
		snapScale = builder.getFloat("snap_scale", 0.1F, 0.001F, 10F);
		transformSpace = builder.getInt("space", transformLocalDefault.get() ? 1 : 0, 0, 2);
		transformSpace.invisible();
		poseMirrorEdit = builder.getBoolean("pose_mirror_edit", false);
		poseMirrorEdit.invisible();
		poseAlternateInvert = builder.getBoolean("pose_alternate_invert", false);
		poseAlternateInvert.invisible();
		transformHotkeys3dRay = ray3DForRGS;
		translateHotkeyOrder = new ValueOrder("translate_hotkey_order", "screen", "x", "y", "z");
		builder.register(translateHotkeyOrder);
		scaleHotkeyOrder = new ValueOrder("scale_hotkey_order", "x", "y", "z");
		builder.register(scaleHotkeyOrder);
		rotateHotkeyOrder = new ValueOrder("rotate_hotkey_order", "view", "sphere", "x", "y", "z");
		builder.register(rotateHotkeyOrder);
		gizmoScale = builder.getFloat("scale", 1F, 0.1F, 10F);
		gizmoThickness = builder.getFloat("thickness", 0.65F, 0.01F, 20F);
		gizmoPaneSize = builder.getFloat("pane_size", 1F, 0.05F, 5F);
		gizmoFixedSizeFactor = builder.getFloat("fixed_size_factor", 1F, 0.1F, 5F);

		builder.category("timeline");
		keyframeThinLines = builder.getBoolean("keyframe_thin_lines", true);

		builder.category("tutorials");
		enableCursorRendering = builder.getBoolean("cursor", false);
		enableMouseButtonRendering = builder.getBoolean("mouse_buttons", false);
		enableKeystrokeRendering = builder.getBoolean("keystrokes", false);
		keystrokeOffset = builder.getInt("keystrokes_offset", 10, 0, 20);
		keystrokeMode = builder.getInt("keystrokes_position", 1);

		builder.category("background");
		backgroundImage = builder.getRL("image", Link.assets("textures/banners/bg.png"));
		backgroundColor = builder.getInt("color", Colors.WHITE).colorAlpha();

		builder.category("chroma_sky");
		chromaSkyEnabled = builder.getBoolean("enabled", false);
		chromaSkyColor = builder.getInt("color", Colors.A75).color();
		chromaSkyTerrain = builder.getBoolean("terrain", true);
		chromaSkyBillboard = builder.getFloat("billboard", 0F, 0F, 256F);

		builder.category("scrollbars");
		scrollbarShadow = builder.getInt("shadow", Colors.A50).colorAlpha();
		scrollbarWidth = builder.getInt("width", 4, 2, 10);
		scrollingSensitivity = builder.getFloat("sensitivity", 1F, 0F, 10F);
		scrollingSensitivityHorizontal = builder.getFloat("sensitivity_horizontal", 1F, 0F, 10F);
		scrollingSmoothness = builder.getBoolean("smoothness", true);
		scrollingDisableSmoothnessInEditors = builder.getBoolean("disable_smoothness_in_editors", false);

		builder.category("multiskin");
		multiskinMultiThreaded = builder.getBoolean("multithreaded", true);

		builder.category("video");
		videoEncoderPath = builder.getString("encoder_path", "ffmpeg");
		videoEncoderLog = builder.getBoolean("log", true);
		worldExportResizeWindow = builder.getBoolean("world_export_resize_window", false);
		builder.register(videoSettings = new ValueVideoSettings("settings"));
		videoLimitFrameRate = videoSettings.limitFrameRate;

		/* Camera editor */
		builder.category("editor");
		editorCameraSpeed = builder.getFloat("speed", 1F, 0.1F, 100F);
		editorCameraAngleSpeed = builder.getFloat("angle_speed", 1F, 0.1F, 100F);
		duration = builder.getInt("duration", 30, 1, 1000);
		editorJump = builder.getInt("jump", 5, 1, 1000);
		editorLoop = builder.getBoolean("loop", false);
		editorGuidesColor = builder.getInt("guides_color", 0xcccc0000).colorAlpha();
		editorRuleOfThirds = builder.getBoolean("rule_of_thirds", false);
		editorCenterLines = builder.getBoolean("center_lines", false);
		editorCenterLinesX = builder.getFloat("center_lines_x", 0.5F, 0F, 1F);
		editorCenterLinesY = builder.getFloat("center_lines_y", 0.5F, 0F, 1F);
		editorCrosshair = builder.getBoolean("crosshair", false);
		editorSeconds = builder.getBoolean("seconds", false);
		editorTimelineGrid = builder.getBoolean("timeline_grid", false);
		editorPeriodicSave = builder.getInt("periodic_save", 60, 0, 3600);
		editorHorizontalFlight = builder.getBoolean("horizontal_flight", false);
		editorOrbitMovementRequiresFlight = builder.getBoolean("orbit_movement_requires_flight", true);
		editorOrbitCenterMarker = builder.getBoolean("orbit_center_marker", false);
		editorOrbitTeleportOnSwitch = builder.getBoolean("orbit_teleport_on_switch", true);
		editorOrbitFov = builder.getFloat("orbit_fov", 70F, 1F, 179F);
		editorCameraSmoothness = builder.getFloat("camera_smoothness", 0.1F, 0F, 0.95F);
		editorCameraMode = builder.getInt("camera_mode", 0, 0, 6);
		editorCameraMode.invisible();
		editorPlayerFollowsCamera = builder.getBoolean("player_follows_camera", false);
		builder.register(editorLayoutSettings = new ValueEditorLayout("layout"));
		builder.register(editorOnionSkin = new ValueOnionSkin("onion_skin"));
		builder.register(editorMotionPath = new ValueMotionPath("motion_path"));
		editorSnapToMarkers = builder.getBoolean("snap_to_markers", false);
		editorClipPreview = builder.getBoolean("clip_preview", true);
		editorRewind = builder.getBoolean("rewind", true);
		editorHorizontalClipEditor = builder.getBoolean("horizontal_clip_editor", true);
		editorMinutesBackup = builder.getBoolean("minutes_backup", true);
		editorPreviewSizeMode = builder.getInt("preview_size_mode", 0, 0, 2);
		editorPreviewCustomWidth = builder.getInt("preview_custom_width", 1280, 2, 16384);
		editorPreviewCustomHeight = builder.getInt("preview_custom_height", 720, 2, 16384);
		editorPreviewResolutionScale = builder.getFloat("preview_resolution_scale", 2F, 1F, 3F);

		builder.category("recording");
		recordingCountdown = builder.getFloat("countdown", 1.5F, 0F, 30F);
		recordingSwipeDamage = builder.getBoolean("swipe_damage", false);
		recordingOverlays = builder.getBoolean("overlays", true);
		editorReplayTabs = builder.getBoolean("replay_tabs", true);
		recordingPoseTransformOverlays = builder.getInt("pose_transform_overlays", 0, 0, 42);
		recordingCameraPreview = builder.getBoolean("camera_preview", true);
		recordingFreePlayheadAfterLiveRecording = builder.getBoolean("free_playhead_after_live_recording", true);
		recordingReturnPlayheadAfterLiveUndo = builder.getBoolean("return_playhead_after_live_undo", true);

		builder.category("model_blocks");
		renderAllModelBlocks = builder.getBoolean("render_all", true);
		clickModelBlocks = builder.getBoolean("click", true);

		builder.category("entity_rendering");
		renderAllEntities = builder.getBoolean("render_all", false);

		builder.category("entity_selectors");
		entitySelectorsPropertyWhitelist = builder.getString("whitelist", "CustomName,Name");

		builder.category("dc");
		damageControl = builder.getBoolean("enabled", true);

		builder.category("shader_curves");
		shaderCurvesEnabled = builder.getBoolean("enabled", true);

		builder.category("audio");
		audioWaveformVisibleInPreview = builder.getBoolean("waveform_visible_preview", true);
		audioWaveformVisibleInKeyframes = builder.getBoolean("waveform_visible_keyframes", true);
		audioWaveformDensity = builder.getInt("waveform_density", 20, 10, 100);
		audioWaveformWidth = builder.getFloat("waveform_width", 0.8F, 0F, 1F);
		audioWaveformHeight = builder.getInt("waveform_height", 24, 10, 40);
		audioWaveformFilename = builder.getBoolean("waveform_filename", false);
		audioWaveformTime = builder.getBoolean("waveform_time", false);
		audioWaveformPreviewCombined = builder.getBoolean("waveform_preview_combined", false);

		builder.category("cdn");
		cdnUrl = builder.getString("url", "");
		cdnToken = builder.getString("token", "");

		migrateLegacyCategoryKeys(builder);
	}

	/**
	 * One-time, self-cleaning migration for settings that moved category in the
	 * appearance → appearance/personalization/transformation reorganization.
	 *
	 * <p>Storage keys are "{@code category/id}", so a moved setting would load
	 * its default (the saved value is stranded under the old category). This
	 * runs during {@code register()} — before {@link SettingsManager#load} — and
	 * copies each stranded value into the relocated value object. {@code load}
	 * then leaves it untouched (the new category isn't present in the old file),
	 * and the next save rewrites the file in the new layout, after which the old
	 * keys are gone and this becomes a no-op. Idempotent and safe on fresh
	 * installs (guards on the file existing).</p>
	 */
	private static void migrateLegacyCategoryKeys(SettingsBuilder builder) {
		File file = builder.getConfig().file;

		if (file == null || !file.exists()) {
			return;
		}

		try {
			BaseType data = DataToString.read(file);

			if (data == null || !data.isMap()) {
				return;
			}

			MapType map = data.asMap();

			/* appearance -> personalization */
			migrateKey(map, "appearance", "primary_color", primaryColor);
			migrateKey(map, "appearance", "ambience_theme", ambienceTheme);
			migrateKey(map, "appearance", "track_width", editorTrackWidth);
			migrateKey(map, "appearance", "keyframe_default_shape", keyframeDefaultShape);
			migrateKey(map, "appearance", "keyframe_point_size", keyframePointSize);
			migrateKey(map, "appearance", "keyframe_track_line_size", keyframeTrackLineSize);

			/* appearance -> transformation */
			migrateKey(map, "appearance", "axes_scale", axesScale);
			migrateKey(map, "appearance", "axes_thickness", axesThickness);
			migrateKey(map, "appearance", "gizmos", gizmos);
			migrateKey(map, "appearance", "transform_local_default", transformLocalDefault);

			/* better_gizmo -> transformation */
			migrateKey(map, "better_gizmo", "scale", gizmoScale);
			migrateKey(map, "better_gizmo", "fixed_screen_size", gizmoFixedScreenSize);
			migrateKey(map, "better_gizmo", "fixed_size_factor", gizmoFixedSizeFactor);
		}
		catch (Exception e) {
			e.printStackTrace();
		}
	}

	private static void migrateKey(MapType map, String category, String id, BaseValue value) {
		if (value == null) {
			return;
		}

		MapType cat = map.getMap(category);

		if (cat != null && cat.has(id)) {
			try {
				value.fromData(cat.get(id));
			}
			catch (Exception e) {
				e.printStackTrace();
			}
		}
	}
}
