package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceFactory;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.util.Optional;

public class BBSShaders
{
    private static ShaderProgram model;
    private static ShaderProgram multiLink;
    private static ShaderProgram subtitles;
    private static ShaderProgram roundedRect;
    private static ShaderProgram backdropBlur;
    private static ShaderProgram backdropPanel;

    private static ShaderProgram pickerPreview;
    private static ShaderProgram pickerBillboard;
    private static ShaderProgram pickerBillboardNoShading;
    private static ShaderProgram pickerParticles;
    private static ShaderProgram pickerModels;

    static
    {
        setup();
    }

    public static void setup()
    {
        if (model != null) model.close();
        if (subtitles != null) subtitles.close();
        if (subtitles != null) subtitles.close();
        if (roundedRect != null) roundedRect.close();
        if (backdropBlur != null) backdropBlur.close();
        if (backdropPanel != null) backdropPanel.close();

        if (pickerPreview != null) pickerPreview.close();
        if (pickerBillboard != null) pickerBillboard.close();
        if (pickerBillboardNoShading != null) pickerBillboardNoShading.close();
        if (pickerParticles != null) pickerParticles.close();
        if (pickerModels != null) pickerModels.close();

        try
        {
            ResourceFactory factory = new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager());

            model = new ShaderProgram(factory, "model", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            multiLink = new ShaderProgram(factory, "multilink", VertexFormats.POSITION_TEXTURE_COLOR);
            subtitles = new ShaderProgram(factory, "subtitles", VertexFormats.POSITION_TEXTURE_COLOR);
            /* SDF-anti-aliased rounded rect — see rounded_rect.{vsh,fsh}. Used
             * by Batcher2D.roundBox / roundOutline so panels, settings chrome
             * and the new pill toggle pick up smooth ModernUI-style corners
             * without a 100-segment geometry fan. */
            roundedRect = new ShaderProgram(factory, "rounded_rect", VertexFormats.POSITION_TEXTURE_COLOR);
            backdropBlur = new ShaderProgram(factory, "backdrop_blur", VertexFormats.POSITION_TEXTURE_COLOR);
            backdropPanel = new ShaderProgram(factory, "backdrop_panel", VertexFormats.POSITION_TEXTURE_COLOR);

            pickerPreview = new ShaderProgram(factory, "picker_preview", VertexFormats.POSITION_TEXTURE_COLOR);
            pickerBillboard = new ShaderProgram(factory, "picker_billboard", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            pickerBillboardNoShading = new ShaderProgram(factory, "picker_billboard_no_shading", VertexFormats.POSITION_TEXTURE_LIGHT_COLOR);
            pickerParticles = new ShaderProgram(factory, "picker_particles", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT);
            pickerModels = new ShaderProgram(factory, "picker_models", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }
    }

    public static ShaderProgram getModel()
    {
        return model;
    }

    public static ShaderProgram getMultilinkProgram()
    {
        return multiLink;
    }

    public static ShaderProgram getSubtitlesProgram()
    {
        return subtitles;
    }

    public static ShaderProgram getRoundedRectProgram()
    {
        return roundedRect;
    }

    public static ShaderProgram getBackdropBlurProgram()
    {
        return backdropBlur;
    }

    public static ShaderProgram getBackdropPanelProgram()
    {
        return backdropPanel;
    }

    public static ShaderProgram getPickerPreviewProgram()
    {
        return pickerPreview;
    }

    /**
     * Upload the user-configured "Selection highlight color" into the picker
     * preview program's {@code HighlightColor} uniform. The fragment shader
     * tints model-part/bone highlights (stencil index &ge; 7) with this colour
     * while gizmo-handle highlights stay white. Call right before drawing the
     * picker preview quad (the uniform is uploaded when the program is next
     * used). No-op if the uniform or setting is missing.
     */
    public static void applyPickerHighlightColor(ShaderProgram program)
    {
        if (program == null || BBSSettings.selectionHighlightColor == null)
        {
            return;
        }

        GlUniform highlight = program.getUniform("HighlightColor");

        if (highlight != null)
        {
            int c = BBSSettings.selectionHighlightColor.get();

            highlight.set(
                ((c >> 16) & 0xFF) / 255F,
                ((c >> 8) & 0xFF) / 255F,
                (c & 0xFF) / 255F,
                ((c >> 24) & 0xFF) / 255F
            );
        }
    }

    public static ShaderProgram getPickerBillboardProgram()
    {
        return pickerBillboard;
    }

    public static ShaderProgram getPickerBillboardNoShadingProgram()
    {
        return pickerBillboardNoShading;
    }

    public static ShaderProgram getPickerParticlesProgram()
    {
        return pickerParticles;
    }

    public static ShaderProgram getPickerModelsProgram()
    {
        return pickerModels;
    }

    private static class ProxyResourceFactory implements ResourceFactory
    {
        private ResourceManager manager;

        public ProxyResourceFactory(ResourceManager manager)
        {
            this.manager = manager;
        }

        @Override
        public Optional<Resource> getResource(Identifier id)
        {
            if (id.getPath().contains("/core/"))
            {
                return this.manager.getResource(new Identifier(BBSMod.MOD_ID, id.getPath()));
            }

            return this.manager.getResource(id);
        }
    }
}
