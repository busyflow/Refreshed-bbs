package org.qualet.refreshedui.client;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.api.client.events.L10nReloadEvent;
import mchorse.bbs_mod.api.Subscribe;
import mchorse.bbs_mod.l10n.L10n;

public class RefreshedUiStrings
{
    public static void apply(L10n l10n)
    {
        if (l10n == null)
        {
            return;
        }

        boolean ru = "ru_ru".equals(BBSSettings.language.get());

        // Category & sub-groups
        setKey(l10n, "bbs.config.refreshed.title", "Refreshed", "Refreshed", ru);
        setKey(l10n, "bbs.config.refreshed.tooltip", "Refreshed UI theme and animation options", "Настройки темы и анимаций Refreshed UI", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_appearance.title", "Appearance and text", "Внешний вид и текст", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_animations.title", "Animations", "Анимации", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_timeline.title", "Timeline", "Таймлайн", ru);

        // Nested keys
        setKey(l10n, "bbs.config.refreshed.refreshed_appearance.show_tooltips", "Show tooltips", "Показывать подсказки", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_appearance.separate_text_scale", "Separate text scale", "Отдельный масштаб текста", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_appearance.text_scale", "Text scale", "Масштаб текста", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_appearance.alternative_trackpads", "Alternative trackpad layout", "Альтернативный вид трекпадов", ru);

        setKey(l10n, "bbs.config.refreshed.refreshed_animations.animations", "Interface animations", "Анимации интерфейса", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_animations.animation_duration", "Animation duration", "Длительность анимаций", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_animations.editor_transitions", "Editor transitions", "Переходы в редакторах", ru);

        setKey(l10n, "bbs.config.refreshed.refreshed_timeline.colour_audio_clips", "Color audio clips by file", "Цветные аудио-клипы по файлам", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_timeline.tall_audio_layers", "Tall audio layers", "Высокие аудио-слои", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_timeline.hide_bones_tab", "Hide Bones tab", "Скрыть вкладку костей", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_timeline.default_hollow_diamonds", "Default hollow diamonds", "Полые ромбы по умолчанию", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_timeline.grey_clips", "Dark clips", "Темные клипы", ru);
        setKey(l10n, "bbs.config.refreshed.refreshed_timeline.audio_only_grey_clips", "Dark audio clips only", "Темные только аудио-клипы", ru);

        // Flat fallback keys
        setKey(l10n, "bbs.config.refreshed.show_tooltips", "Show tooltips", "Показывать подсказки", ru);
        setKey(l10n, "bbs.config.refreshed.separate_text_scale", "Separate text scale", "Отдельный масштаб текста", ru);
        setKey(l10n, "bbs.config.refreshed.text_scale", "Text scale", "Масштаб текста", ru);
        setKey(l10n, "bbs.config.refreshed.alternative_trackpads", "Alternative trackpad layout", "Альтернативный вид трекпадов", ru);
        setKey(l10n, "bbs.config.refreshed.animations", "Interface animations", "Анимации интерфейса", ru);
        setKey(l10n, "bbs.config.refreshed.animation_duration", "Animation duration", "Длительность анимаций", ru);
        setKey(l10n, "bbs.config.refreshed.editor_transitions", "Editor transitions", "Переходы в редакторах", ru);
        setKey(l10n, "bbs.config.refreshed.colour_audio_clips", "Color audio clips by file", "Цветные аудио-клипы по файлам", ru);
        setKey(l10n, "bbs.config.refreshed.tall_audio_layers", "Tall audio layers", "Высокие аудио-слои", ru);
        setKey(l10n, "bbs.config.refreshed.hide_bones_tab", "Hide Bones tab", "Скрыть вкладку костей", ru);
        setKey(l10n, "bbs.config.refreshed.default_hollow_diamonds", "Default hollow diamonds", "Полые ромбы по умолчанию", ru);
        setKey(l10n, "bbs.config.refreshed.grey_clips", "Dark clips", "Темные клипы", ru);
        setKey(l10n, "bbs.config.refreshed.audio_only_grey_clips", "Dark audio clips only", "Темные только аудио-клипы", ru);

        setKey(l10n, "refreshedui.caxton_notice.title", "Heads up!", "Внимание!", ru);
        setKey(l10n, "refreshedui.caxton_notice.body",
            "BBS Refreshed looks much better with the Caxton mod: the design was built around a smooth font, not the pixel one. I recommend installing it.",
            "BBS Refreshed выглядит намного лучше с модом Caxton: дизайн изначально проектировался под гладкий шрифт, а не под пиксельный. Рекомендую его установить.", ru);
        setKey(l10n, "refreshedui.caxton_notice.link", "Download Caxton", "Скачать Caxton", ru);
        setKey(l10n, "refreshedui.caxton_notice.dismiss", "Don't show again", "Больше не показывать", ru);
    }

    private static void setKey(L10n l10n, String key, String en, String ru, boolean useRu)
    {
        l10n.getKey(key).content = useRu ? ru : en;
    }

    @Subscribe
    public void onL10nReload(L10nReloadEvent event)
    {
        apply(event.l10n);
    }
}
