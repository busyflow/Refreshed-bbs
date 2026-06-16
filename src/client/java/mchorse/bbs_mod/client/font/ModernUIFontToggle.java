package mchorse.bbs_mod.client.font;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Bridge to ModernUI-MC's text engine, exposing a one-bit on/off control
 * over its font behaviour.
 *
 * <p><b>What this flips.</b> ModernUI installs its own text engine at MC
 * startup; once running, every text draw in the game goes through it. There
 * is no public switch to <i>unload</i> the engine mid-session, but the
 * engine reads a per-config knob called {@code mDefaultFontBehavior} that
 * decides how it composes glyphs:
 * <ul>
 *   <li>{@code IGNORE_ALL} — use ModernUI's bundled TTF/system fonts for
 *       every glyph (the "smooth font" the user wants by default).</li>
 *   <li>{@code KEEP_ALL} — fall back to vanilla MC bitmap-font glyph data
 *       for every character. The pipeline is still ModernUI's, so it isn't
 *       byte-for-byte vanilla, but it's the closest in-session approximation
 *       the engine exposes without a restart.</li>
 * </ul>
 * After flipping, {@code Config.TEXT.reload()} pushes the new value into
 * the live engine; the next frame redraws with the new behaviour.
 *
 * <p><b>Why reflection.</b> The {@code modImplementation} declaration in
 * build.gradle puts the ModernUI jar on the classpath at compile and dev
 * runtime, but end users <i>may</i> ship without it (BBS doesn't declare a
 * hard dependency in fabric.mod.json on purpose, so removing the ModernUI
 * mod leaves BBS launchable). Reflection means a missing ModernUI is a
 * boolean check (returns {@code false} from {@link #isAvailable()}) rather
 * than a {@code NoClassDefFoundError} during class verification.
 *
 * <p>All the resolved {@link Method}/enum handles are cached in the static
 * init block — every {@link #setEnabled(boolean)} call is just two reflective
 * invokes plus a flag check.
 */
public final class ModernUIFontToggle
{
    private static final Logger LOGGER = LoggerFactory.getLogger("BBS/MuiFontToggle");

    private static final String CONFIG_FQCN = "icyllis.modernui.mc.Config";
    private static final String DEFAULT_FONT_BEHAVIOR_FQCN = "icyllis.modernui.mc.Config$Text$DefaultFontBehavior";

    /* Resolved once during init. Null if ModernUI isn't on the classpath. */
    private static final Object TEXT_CONFIG_INSTANCE;
    private static final Method RELOAD_METHOD;
    private static final Object DEFAULT_FONT_BEHAVIOR_ITEM;
    private static final Method CONFIG_ITEM_SET_METHOD;
    private static final Object IGNORE_ALL_VALUE;
    private static final Object KEEP_ALL_VALUE;
    private static Boolean lastAppliedEnabled;

    /** True iff every reflective handle above resolved without throwing.
     *  Read by {@link #isAvailable()} and the toggle short-circuits to a
     *  no-op when false. */
    private static final boolean AVAILABLE;

    static
    {
        Object textConfig = null;
        Method reload = null;
        Object behaviorItem = null;
        Method itemSet = null;
        Object ignoreAll = null;
        Object keepAll = null;
        boolean ok = false;

        try
        {
            Class<?> configClass = Class.forName(CONFIG_FQCN);
            /* Config.TEXT is a public static field — instance of Config.Text. */
            Field textField = configClass.getField("TEXT");
            textConfig = textField.get(null);

            /* Config.Text.reload() — applies pending config values to the
             * live text engine. Called on the render/main thread. */
            reload = textConfig.getClass().getMethod("reload");

            /* Config.Text.mDefaultFontBehavior is a public field whose
             * declared type is ConfigItem<DefaultFontBehavior>. We need its
             * runtime instance so we can call set(...) on it. */
            Field behaviorField = textConfig.getClass().getField("mDefaultFontBehavior");
            behaviorItem = behaviorField.get(textConfig);

            /* ConfigItem.set(T) is declared on the abstract base class
             * icyllis.modernui.mc.ConfigItem — walk up if the runtime type
             * is the Fabric ForgeConfigSpec impl wrapper. We look up on
             * the runtime class first (covers Fabric impl) and on the
             * declared abstract one if that misses. */
            itemSet = findSetMethod(behaviorItem.getClass());

            Class<?> behaviorEnumClass = Class.forName(DEFAULT_FONT_BEHAVIOR_FQCN);
            ignoreAll = enumValue(behaviorEnumClass, "IGNORE_ALL");
            keepAll = enumValue(behaviorEnumClass, "KEEP_ALL");

            ok = (textConfig != null) && (reload != null) && (behaviorItem != null)
                && (itemSet != null) && (ignoreAll != null) && (keepAll != null);
        }
        catch (ClassNotFoundException notInstalled)
        {
            /* No ModernUI in the runtime — totally OK, just leave AVAILABLE
             * false and never touch text config. The keybind logs a hint
             * and the user gets vanilla MC text everywhere. */
            LOGGER.info("ModernUI-MC not detected on the classpath; F8 smooth-font keybind will be a no-op.");
        }
        catch (Throwable t)
        {
            /* ModernUI present but its API moved or our reflection is wrong.
             * Don't crash BBS — just disable the toggle and log enough to
             * diagnose. The user gets whatever ModernUI's default is. */
            LOGGER.warn("ModernUI-MC API binding failed; smooth-font keybind will be a no-op.", t);
        }

        TEXT_CONFIG_INSTANCE = textConfig;
        RELOAD_METHOD = reload;
        DEFAULT_FONT_BEHAVIOR_ITEM = behaviorItem;
        CONFIG_ITEM_SET_METHOD = itemSet;
        IGNORE_ALL_VALUE = ignoreAll;
        KEEP_ALL_VALUE = keepAll;
        AVAILABLE = ok;
    }

    private ModernUIFontToggle() {}

    /** True if all the ModernUI handles resolved at class init.
     *  When false, {@link #setEnabled(boolean)} is a no-op returning false. */
    public static boolean isAvailable()
    {
        return AVAILABLE;
    }

    /**
     * Flip ModernUI's font behaviour to smooth ({@code true}) or
     * vanilla-fallback ({@code false}) and reload the text engine.
     *
     * <p>Safe to call repeatedly with the same value (ModernUI's reload is
     * idempotent for unchanged config items). Returns {@code true} when the
     * change was applied; {@code false} when ModernUI isn't loaded or the
     * reflective call failed — caller's responsibility to surface that to
     * the user (e.g. via a "restart MC to apply" toast).
     */
    public static boolean setEnabled(boolean enabled)
    {
        if (!AVAILABLE)
        {
            return false;
        }

        if (lastAppliedEnabled != null && lastAppliedEnabled == enabled)
        {
            return true;
        }

        try
        {
            CONFIG_ITEM_SET_METHOD.invoke(DEFAULT_FONT_BEHAVIOR_ITEM,
                enabled ? IGNORE_ALL_VALUE : KEEP_ALL_VALUE);
            RELOAD_METHOD.invoke(TEXT_CONFIG_INSTANCE);
            lastAppliedEnabled = enabled;
            return true;
        }
        catch (Throwable t)
        {
            /* Hot-reload failed at the API level — the in-memory config bit
             * is now set but the engine didn't pick it up. Telling the user
             * to restart MC lets them see the new value applied from disk
             * (we already persist via BBSSettings). */
            LOGGER.warn("ModernUI font behaviour reload failed; user may need to restart MC.", t);
            return false;
        }
    }

    /**
     * Applies the current value of {@link mchorse.bbs_mod.BBSSettings#uiUseSmoothFont}
     * to ModernUI's text engine. Called once during BBS client init so the
     * user's persisted choice from a prior session is honoured even if
     * ModernUI loaded its TOML config with a different default in the meantime.
     */
    public static boolean applyCurrentSetting()
    {
        /* Late lookup so we don't break if BBSSettings hasn't initialised yet
         * (it shouldn't, but the cost is one null-check). Default to ON to
         * match the new-install behaviour documented on the setting. */
        try
        {
            return setEnabled(
                mchorse.bbs_mod.BBSSettings.uiUseSmoothFont == null
                    || mchorse.bbs_mod.BBSSettings.uiUseSmoothFont.get()
            );
        }
        catch (Throwable t)
        {
            LOGGER.warn("Failed to apply BBS smooth-font setting to ModernUI; will retry on next keybind press.", t);
            return false;
        }
    }

    /* ---- helpers ---- */

    /** Walks the class hierarchy of {@code cls} looking for the public
     *  {@code set(Object)} declared on ConfigItem<T>. Needed because the
     *  runtime instance is a Fabric-impl subclass whose own declared
     *  methods don't include the base setter signature. */
    private static Method findSetMethod(Class<?> cls)
    {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass())
        {
            try
            {
                Method m = c.getDeclaredMethod("set", Object.class);

                m.setAccessible(true);

                return m;
            }
            catch (NoSuchMethodException ignored)
            {
                /* try parent */
            }
        }

        /* Try interfaces too — ConfigItem implements Consumer<T>; accept()
         * is the fallback path documented as "accept(T) delegates to set". */
        try
        {
            Method m = cls.getMethod("accept", Object.class);

            m.setAccessible(true);

            return m;
        }
        catch (NoSuchMethodException ignored)
        {
            return null;
        }
    }

    /** Safely fetches an enum constant by name. Returns null when the
     *  constant is missing (would indicate a ModernUI ABI change we
     *  haven't accounted for). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumValue(Class<?> enumClass, String name)
    {
        try
        {
            return Enum.valueOf((Class<Enum>) enumClass, name);
        }
        catch (IllegalArgumentException missing)
        {
            return null;
        }
    }
}
