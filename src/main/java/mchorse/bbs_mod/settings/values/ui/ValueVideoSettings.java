package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public class ValueVideoSettings extends ValueGroup
{
    public static final String LEGACY_FFMPEG_ARGUMENTS = "-f rawvideo -pix_fmt bgr24 -s %WIDTH%x%HEIGHT% -r %FPS% -i - -vf %FILTERS% -c:v libx264 -preset ultrafast -tune zerolatency -qp 18 -pix_fmt yuv420p %NAME%.mp4";
    public static final String LEGACY_AUDIO_FFMPEG_ARGUMENTS = "-f rawvideo -pix_fmt bgr24 -s %WIDTH%x%HEIGHT% -r %FPS% -i - -i %AUDIO_TRACK% -vf %FILTERS% -c:v libx264 -preset ultrafast -tune zerolatency -qp 18 -pix_fmt yuv420p -c:a aac -b:a 128k -shortest %NAME%.mp4";
    public static final String DEFAULT_FFMPEG_ARGUMENTS = "-f rawvideo -pix_fmt bgr24 -s %WIDTH%x%HEIGHT% -r %FPS% -i - -vf %FILTERS%,scale=in_range=pc:out_range=pc:out_color_matrix=bt709 -c:v libx264 -preset ultrafast -tune zerolatency -qp 18 -pix_fmt yuv420p -color_range pc -colorspace bt709 -color_primaries bt709 -color_trc bt709 %NAME%.mp4";
    public static final String DEFAULT_AUDIO_FFMPEG_ARGUMENTS = "-f rawvideo -pix_fmt bgr24 -s %WIDTH%x%HEIGHT% -r %FPS% -i - -i %AUDIO_TRACK% -vf %FILTERS%,scale=in_range=pc:out_range=pc:out_color_matrix=bt709 -c:v libx264 -preset ultrafast -tune zerolatency -qp 18 -pix_fmt yuv420p -color_range pc -colorspace bt709 -color_primaries bt709 -color_trc bt709 -c:a aac -b:a 128k -shortest %NAME%.mp4";

    public final ValueString arguments = new ValueString("arguments", DEFAULT_FFMPEG_ARGUMENTS);
    public final ValueString argumentsAudio = new ValueString("arguments_audio", DEFAULT_AUDIO_FFMPEG_ARGUMENTS);
    public final ValueBoolean audio = new ValueBoolean("audio", false);
    public final ValueInt width = new ValueInt("width", 1280, 2, 8096);
    public final ValueInt height = new ValueInt("height", 720, 2, 8096);
    public final ValueInt frameRate = new ValueInt("frameRate", 60, 10, 1000);
    public final ValueBoolean limitFrameRate = new ValueBoolean("limitFrameRate", false);
    public final ValueInt motionBlur = new ValueInt("motionBlur", 0, 0, 6);
    public final ValueInt heldFrames = new ValueInt("heldFrames", 1, 1, 1000);
    public final ValueFloat delay = new ValueFloat("delay", 0.5F, 0F, 30F);
    public final ValueString path = new ValueString("exportPath", "");
    public final ValueBoolean openFolderAfterExport = new ValueBoolean("openFolderAfterExport", false);
    public final ValueBoolean playSoundAfterExport = new ValueBoolean("playSoundAfterExport", true);
    /** When on, BBS will switch ModernUI's text engine to vanilla-fallback
     *  ({@code KEEP_ALL}) right before recording starts and restore the user's
     *  prior smooth-font state when recording stops. Lets users author with
     *  the smooth font on but export with the vanilla look without manually
     *  toggling F8 each time. Default on — matches the most common ask
     *  (export looks identical to vanilla MC even though dev-time UI is
     *  smooth). The save/restore is handled in {@code VideoRecorder}. */
    public final ValueBoolean disableSmoothFontDuringExport = new ValueBoolean("disableSmoothFontDuringExport", true);

    public ValueVideoSettings(String id)
    {
        super(id);

        this.add(this.arguments);
        this.add(this.argumentsAudio);
        this.add(this.audio);
        this.add(this.width);
        this.add(this.height);
        this.add(this.frameRate);
        this.add(this.limitFrameRate);
        this.add(this.motionBlur);
        this.add(this.heldFrames);
        this.add(this.delay);
        this.add(this.path);
        this.add(this.openFolderAfterExport);
        this.add(this.playSoundAfterExport);
        this.add(this.disableSmoothFontDuringExport);
    }

    public String getArguments(boolean withAudio)
    {
        String value = withAudio ? this.argumentsAudio.get() : this.arguments.get();
        String legacy = withAudio ? LEGACY_AUDIO_FFMPEG_ARGUMENTS : LEGACY_FFMPEG_ARGUMENTS;

        return legacy.equals(value) ? (withAudio ? DEFAULT_AUDIO_FFMPEG_ARGUMENTS : DEFAULT_FFMPEG_ARGUMENTS) : value;
    }
}
