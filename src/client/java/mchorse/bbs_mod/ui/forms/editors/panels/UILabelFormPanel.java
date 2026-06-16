package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.colors.Color;

public class UILabelFormPanel extends UIFormPanel<LabelForm>
{
    public UITextbox text;
    public UIToggle billboard;
    public UIToggle nametag;
    public UIColor color;
    public UITrackpad max;
    public UITrackpad anchorX;
    public UITrackpad anchorY;
    public UIToggle anchorLines;

    public UITrackpad shadowX;
    public UITrackpad shadowY;
    public UIColor shadowColor;
    public UITrackpad shadowBlur;

    public UIColor background;
    public UITrackpad offset;

    /* Advanced text properties */
    public UITrackpad fontSize;
    public UITrackpad fontWeight;
    public UITrackpad fontStyle;
    public UITrackpad letterSpacing;
    public UITrackpad lineHeight;
    public UITrackpad textAlign;
    public UITrackpad opacity;

    /* Decorations */
    public UIToggle underline;
    public UIToggle strikethrough;

    /* Outline */
    public UIToggle outline;
    public UIColor outlineColor;
    public UITrackpad outlineWidth;

    public UILabelFormPanel(UIForm editor)
    {
        super(editor);

        this.text = new UITextbox(10000, (t) -> this.form.text.set(t));
        this.billboard = new UIToggle(UIKeys.FORMS_EDITORS_BILLBOARD_TITLE, (b) -> this.form.billboard.set(b.getValue()));
        this.nametag = new UIToggle(UIKeys.LABEL_NAMETAG, (b) -> this.form.nametag.set(b.getValue()));
        this.color = new UIColor((c) -> this.form.color.set(Color.rgba(c))).withAlpha();
        this.max = new UITrackpad((value) -> this.form.max.set(value.intValue()));
        this.max.limit(-1, Integer.MAX_VALUE, true).increment(10);
        this.anchorX = new UITrackpad((value) -> this.form.anchorX.set(value.floatValue()));
        this.anchorX.values(0.01F);
        this.anchorY = new UITrackpad((value) -> this.form.anchorY.set(value.floatValue()));
        this.anchorY.values(0.01F);
        this.anchorLines = new UIToggle(UIKeys.FORMS_EDITORS_LABEL_ANCHOR_LINES, (value) -> this.form.anchorLines.set(value.getValue()));

        this.shadowX = new UITrackpad((value) -> this.form.shadowX.set(value.floatValue()));
        this.shadowX.limit(-100, 100).values(0.1F, 0.01F, 0.5F).increment(0.1F);
        this.shadowY = new UITrackpad((value) -> this.form.shadowY.set(value.floatValue()));
        this.shadowY.limit(-100, 100).values(0.1F, 0.01F, 0.5F).increment(0.1F);
        this.shadowColor = new UIColor((value) -> this.form.shadowColor.set(Color.rgba(value))).withAlpha();
        this.shadowBlur = new UITrackpad((value) -> this.form.shadowBlur.set(value.floatValue()));
        this.shadowBlur.limit(0, 10).values(0.1F, 0.01F, 0.5F).increment(0.1F);
        this.shadowBlur.tooltip(UIKeys.LABEL_SHADOW_BLUR);

        this.background = new UIColor((value) -> this.form.background.set(Color.rgba(value))).withAlpha();
        this.offset = new UITrackpad((value) -> this.form.offset.set(value.floatValue()));

        this.fontSize = new UITrackpad((value) -> this.form.fontSize.set(value.floatValue()));
        this.fontSize.limit(0.1F, 100F).values(0.1F).increment(0.1F);
        this.fontSize.tooltip(UIKeys.LABEL_FONT_SIZE);
        this.fontWeight = new UITrackpad((value) -> this.form.fontWeight.set(value.intValue()));
        this.fontWeight.limit(100, 900, true).values(100F).increment(100F);
        this.fontWeight.tooltip(UIKeys.LABEL_FONT_WEIGHT);
        this.fontStyle = new UITrackpad((value) -> this.form.fontStyle.set(value.intValue()));
        this.fontStyle.limit(0, 2, true).increment(1F);
        this.fontStyle.tooltip(UIKeys.LABEL_FONT_STYLE);
        this.letterSpacing = new UITrackpad((value) -> this.form.letterSpacing.set(value.floatValue()));
        this.letterSpacing.limit(-10F, 30F).values(0.1F).increment(0.1F);
        this.letterSpacing.tooltip(UIKeys.LABEL_LETTER_SPACING);
        this.lineHeight = new UITrackpad((value) -> this.form.lineHeight.set(value.floatValue()));
        this.lineHeight.limit(-30F, 30F).values(0.1F).increment(0.5F);
        this.lineHeight.tooltip(UIKeys.LABEL_LINE_HEIGHT);
        this.textAlign = new UITrackpad((value) -> this.form.textAlign.set(value.intValue()));
        this.textAlign.limit(0, 2, true).increment(1F);
        this.textAlign.tooltip(UIKeys.LABEL_TEXT_ALIGN);
        this.opacity = new UITrackpad((value) -> this.form.opacity.set(value.floatValue()));
        this.opacity.limit(0F, 1F).values(0.01F, 0.005F, 0.1F).increment(0.05F);
        this.opacity.tooltip(UIKeys.LABEL_OPACITY);

        this.underline = new UIToggle(UIKeys.LABEL_UNDERLINE, (b) -> this.form.underline.set(b.getValue()));
        this.strikethrough = new UIToggle(UIKeys.LABEL_STRIKETHROUGH, (b) -> this.form.strikethrough.set(b.getValue()));

        this.outline = new UIToggle(UIKeys.LABEL_OUTLINE, (b) -> this.form.outline.set(b.getValue()));
        this.outlineColor = new UIColor((value) -> this.form.outlineColor.set(Color.rgba(value))).withAlpha();
        this.outlineWidth = new UITrackpad((value) -> this.form.outlineWidth.set(value.floatValue()));
        this.outlineWidth.limit(0F, 10F).values(0.1F).increment(0.1F);

        this.options.add(UI.label(UIKeys.FORMS_EDITORS_LABEL_LABEL), this.text, this.billboard, this.nametag, this.color, this.max);

        this.options.add(UI.label(UIKeys.FORMS_EDITORS_LABEL_ANCHOR).marginTop(UIConstants.SECTION_GAP), UI.row(this.anchorX, this.anchorY), this.anchorLines);

        this.options.add(UI.label(UIKeys.LABEL_TEXT_ADVANCED).marginTop(UIConstants.SECTION_GAP), this.opacity, this.fontSize, this.letterSpacing, this.lineHeight, this.textAlign, this.fontWeight, this.fontStyle);
        this.options.add(UI.row(this.underline, this.strikethrough));

        this.options.add(UI.label(UIKeys.LABEL_OUTLINE).marginTop(UIConstants.SECTION_GAP), this.outline, this.outlineColor, this.outlineWidth);

        this.options.add(UI.label(UIKeys.FORMS_EDITORS_LABEL_SHADOW_OFFSET).marginTop(UIConstants.SECTION_GAP), this.shadowX, this.shadowY, this.shadowBlur);
        this.options.add(UI.label(UIKeys.FORMS_EDITORS_LABEL_SHADOW_COLOR).marginTop(UIConstants.SECTION_GAP), this.shadowColor);
        this.options.add(UI.label(UIKeys.FORMS_EDITORS_LABEL_BACKGROUND).marginTop(UIConstants.SECTION_GAP), this.background, this.offset);
    }

    @Override
    public void startEdit(LabelForm form)
    {
        super.startEdit(form);

        this.text.setText(form.text.get());
        this.billboard.setValue(form.billboard.get());
        this.nametag.setValue(form.nametag.get());
        this.color.setColor(form.color.get().getARGBColor());
        this.max.setValue(form.max.get());
        this.anchorX.setValue(form.anchorX.get());
        this.anchorY.setValue(form.anchorY.get());
        this.anchorLines.setValue(form.anchorLines.get());

        this.shadowX.setValue(form.shadowX.get());
        this.shadowY.setValue(form.shadowY.get());
        this.shadowColor.setColor(form.shadowColor.get().getARGBColor());
        this.shadowBlur.setValue(form.shadowBlur.get());

        this.background.setColor(form.background.get().getARGBColor());
        this.offset.setValue(form.offset.get());

        this.fontSize.setValue(form.fontSize.get());
        this.fontWeight.setValue(form.fontWeight.get());
        this.fontStyle.setValue(form.fontStyle.get());
        this.letterSpacing.setValue(form.letterSpacing.get());
        this.lineHeight.setValue(form.lineHeight.get());
        this.textAlign.setValue(form.textAlign.get());
        this.opacity.setValue(form.opacity.get());

        this.underline.setValue(form.underline.get());
        this.strikethrough.setValue(form.strikethrough.get());

        this.outline.setValue(form.outline.get());
        this.outlineColor.setColor(form.outlineColor.get().getARGBColor());
        this.outlineWidth.setValue(form.outlineWidth.get());
    }

    @Override
    public void finishEdit()
    {
        super.finishEdit();

        this.color.picker.removeFromParent();
        this.shadowColor.picker.removeFromParent();
        this.background.picker.removeFromParent();
        this.outlineColor.picker.removeFromParent();
    }
}
