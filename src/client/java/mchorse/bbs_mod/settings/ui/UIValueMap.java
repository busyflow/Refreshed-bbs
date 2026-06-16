package mchorse.bbs_mod.settings.ui;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.font.BBSFonts;
import mchorse.bbs_mod.l10n.keys.IKey;
import net.minecraft.util.Identifier;
import mchorse.bbs_mod.settings.value.ValueKeyCombo;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.ui.ValueLanguage;
import mchorse.bbs_mod.settings.values.ui.ValueVideoSettings;
import mchorse.bbs_mod.settings.values.ui.ValueOrder;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UIKeybind;
import mchorse.bbs_mod.ui.framework.elements.input.UIOrder;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.IKeyframeShapeRenderer;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.KeyframeShapeRenderers;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.background.UIThemeOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UILabelOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.utils.OS;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class UIValueMap
{
    private static Map<Class<? extends BaseValue>, IUIValueFactory<? extends BaseValue>> factories = new HashMap<>();

    static
    {
        register(ValueBoolean.class, (value, ui) ->
        {
            UIToggle toggle = UIValueFactory.booleanUI(value, null);
            toggle.resetFlex();
            return Arrays.asList(toggle);
        });

        register(ValueDouble.class, (value, ui) ->
        {
            UITrackpad trackpad = UIValueFactory.doubleUI(value, null);

            trackpad.w(90);

            return Arrays.asList(UIValueFactory.column(trackpad, value));
        });

        register(ValueFloat.class, (value, ui) ->
        {
            UITrackpad trackpad = UIValueFactory.floatUI(value, null);

            trackpad.w(90);

            return Arrays.asList(UIValueFactory.column(trackpad, value));
        });

        register(ValueInt.class, (value, ui) ->
        {
            if (value == BBSSettings.editorPreviewSizeMode)
            {
                UICirculate button = new UICirculate(null);
                button.addLabel(UIKeys.CONFIG_EDITOR_PREVIEW_MODE_EXPORT);
                button.addLabel(UIKeys.CONFIG_EDITOR_PREVIEW_MODE_CUSTOM);
                button.addLabel(UIKeys.CONFIG_EDITOR_PREVIEW_MODE_AUTO);
                button.callback = (b) ->
                {
                    value.set(button.getValue());

                    if (ui instanceof UISettingsOverlayPanel panel)
                    {
                        panel.refresh();
                    }
                };
                button.setValue(value.get());
                button.w(90);

                return Arrays.asList(UIValueFactory.column(button, value));
            }

            if (value == BBSSettings.ambienceTheme)
            {
                /* "Theme" row → button that opens the full theme editor
                 * (hue / ambience / orb style / light-dark presets) rather
                 * than a bare number, per the user's existing theme system. */
                String[] names = {"Midnight", "Abyss", "Daylight", "Onyx"};
                int ti = value.get();

                if (ti < 0 || ti >= names.length)
                {
                    ti = 0;
                }

                UIButton themeButton = new UIButton(IKey.constant(names[ti]), (b) ->
                    UIOverlay.addOverlay(ui.getContext(), new UIThemeOverlayPanel(), 280, 370));

                themeButton.w(90);

                return Arrays.asList(UIValueFactory.column(themeButton, value));
            }

            if (value.getSubtype() == ValueInt.Subtype.COLOR || value.getSubtype() == ValueInt.Subtype.COLOR_ALPHA)
            {
                UIColor color = UIValueFactory.colorUI(value, null);

                color.w(90);

                return Arrays.asList(UIValueFactory.column(color, value));
            }
            else if (value == BBSSettings.keyframeDefaultShape)
            {
                UIIcon button = new UIIcon(() ->
                {
                    IKeyframeShapeRenderer r = KeyframeShapeRenderers.SHAPES.get(shapeAt(value.get()));

                    return r != null ? r.getIcon() : Icons.SHAPES;
                }, (b) -> b.getContext().replaceContextMenu((menu) ->
                {
                    KeyframeShape current = shapeAt(value.get());

                    for (KeyframeShape shape : KeyframeShape.values())
                    {
                        IKeyframeShapeRenderer renderer = KeyframeShapeRenderers.SHAPES.get(shape);

                        if (renderer == null)
                        {
                            continue;
                        }

                        menu.action(renderer.getIcon(), renderer.getLabel(), shape == current, () -> value.set(shape.ordinal()));
                    }
                }));
                button.tooltip(shapeButtonLabel(value.get()));

                return Arrays.asList(UIValueFactory.column(button, value));
            }
            else if (value.getSubtype() == ValueInt.Subtype.MODES)
            {
                UICirculate button = new UICirculate(null);

                for (IKey key : value.getLabels())
                {
                    button.addLabel(key);
                }

                button.callback = (b) -> value.set(button.getValue());
                button.setValue(value.get());
                button.w(90);

                return Arrays.asList(UIValueFactory.column(button, value));
            }

            UITrackpad trackpad = UIValueFactory.intUI(value, null);

            trackpad.w(90);

            return Arrays.asList(UIValueFactory.column(trackpad, value));
        });

        register(ValueLanguage.class, (value, ui) ->
        {
            UIButton button = new UIButton(UIKeys.LANGUAGE_PICK, (b) ->
            {
                List<Label<String>> labels = BBSModClient.getL10n().getSupportedLanguageLabels();
                UILabelOverlayPanel<String> panel = new UILabelOverlayPanel<>(UIKeys.LANGUAGE_PICK_TITLE, labels, (str) -> value.set(str.value));

                panel.set(value.get());
                UIOverlay.addOverlay(ui.getContext(), panel);
            });

            button.w(90);

            UIText credits = new UIText().text(UIKeys.LANGUAGE_CREDITS).updates();

            return Arrays.asList(UIValueFactory.column(button, value), credits.marginBottom(8));
        });

        register(ValueLink.class, (value, ui) ->
        {
            UIButton pick = new UIButton(UIKeys.TEXTURE_PICK_TEXTURE, (button) ->
            {
                UITexturePicker.open(ui.getContext(), value.get(), value::set);
            });

            pick.w(90);

            return Arrays.asList(UIValueFactory.column(pick, value));
        });

        register(ValueString.class, (value, ui) ->
        {
            if (value == BBSSettings.uiFont)
            {
                /* Font picker scoped to BBS UI text only. The button label
                 * mirrors the currently active font Identifier so the user
                 * can see at a glance what's selected without opening the
                 * overlay. Selection is persisted to the {@code ui_font}
                 * setting and picked up live by {@link BBSFonts} on the
                 * next text draw. */
                UIButton fontPick = new UIButton(IKey.constant(value.get()), null);

                fontPick.callback = (b) ->
                {
                    List<Label<String>> labels = new ArrayList<>();

                    for (Identifier id : BBSFonts.availableFonts())
                    {
                        labels.add(new Label<>(IKey.constant(id.toString()), id.toString()));
                    }

                    UILabelOverlayPanel<String> panel = new UILabelOverlayPanel<>(
                        UIKeys.CONFIG_APPEARANCE_UI_FONT_TITLE,
                        labels,
                        (selected) ->
                        {
                            value.set(selected.value);
                            b.label = IKey.constant(selected.value);
                        }
                    );

                    panel.set(value.get());
                    UIOverlay.addOverlay(ui.getContext(), panel);
                };

                fontPick.w(140);

                return Arrays.asList(UIValueFactory.column(fontPick, value));
            }

            UITextbox textbox = UIValueFactory.stringUI(value, null);

            textbox.w(90);

            if (value == BBSSettings.videoEncoderPath && OS.CURRENT == OS.WINDOWS)
            {
                textbox.context((menu) ->
                {
                    menu.action(Icons.SEARCH, UIKeys.GENERAL_FFMPEG_FIND, () ->
                    {
                        textbox.getContext().replaceContextMenu((submenu) ->
                        {
                            File[] files = File.listRoots();
                            File file = files.length == 0 ? new File("C:\\") : files[0];
                            Optional<Path> ffmpeg = FFMpegUtils.findFFMpeg(file.toPath());

                            if (ffmpeg.isPresent())
                            {
                                Path path = ffmpeg.get();
                                String pathString = path.toAbsolutePath().toString();

                                submenu.action(Icons.VIDEO_CAMERA, IKey.constant(pathString), () ->
                                {
                                    textbox.setText(pathString);
                                    value.set(pathString);
                                });
                            }
                        });
                    });
                });
            }

            return Arrays.asList(UIValueFactory.column(textbox, value));
        });

        register(ValueOrder.class, (value, ui) ->
        {
            return Arrays.asList(UIValueFactory.column(new UIOrder(value), value));
        });

        register(ValueKeyCombo.class, (value, ui) ->
        {
            UILabel label = UI.label(value.get().label, 0).labelAnchor(0, 0.5F);
            UIKeybind keybind = new UIKeybind(value::set).mouse().escape();

            keybind.setKeyCombo(value.get());
            keybind.w(100);

            return Arrays.asList(UI.row(label, keybind).tooltip(value.get().label));
        });

        register(ValueVideoSettings.class, (value, ui) ->
        {
            UIButton button = new UIButton(UIKeys.VIDEO_SETTINGS_EDIT, (b) ->
            {
                UIOverlay.addOverlay(ui.getContext(), new UIVideoSettingsOverlayPanel(value));
            });

            return Arrays.asList(button);
        });
    }

    private static KeyframeShape shapeAt(int ordinal)
    {
        KeyframeShape[] values = KeyframeShape.values();

        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : KeyframeShape.SQUIRCLE;
    }

    private static IKey shapeButtonLabel(int ordinal)
    {
        IKeyframeShapeRenderer renderer = KeyframeShapeRenderers.SHAPES.get(shapeAt(ordinal));

        return renderer != null ? renderer.getLabel() : UIKeys.KEYFRAMES_SHAPES_SQUIRCLE;
    }

    public static <T extends BaseValue> void register(Class<T> clazz, IUIValueFactory<T> factory)
    {
        factories.put(clazz, factory);
    }

    public static <T extends BaseValue> List<UIElement> create(T value, UIElement element)
    {
        IUIValueFactory<T> factory = (IUIValueFactory<T>) factories.get(value.getClass());

        return factory == null ? Collections.emptyList() : factory.create(value, element);
    }

    public static interface IUIValueFactory <T extends BaseValue>
    {
        public List<UIElement> create(T value, UIElement element);
    }
}