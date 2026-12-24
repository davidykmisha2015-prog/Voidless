package com.voidless.ui.menu;

import com.voidless.VoidlessClient;
import com.voidless.config.VoidlessConfig;
import com.voidless.feature.ArmorHudFeature;
import com.voidless.feature.BindMarkFeature;
import com.voidless.feature.BindTemplateFeature;
import com.voidless.feature.CpsHudFeature;
import com.voidless.feature.FpsHudFeature;
import com.voidless.feature.KeystrokesFeature;
import com.voidless.feature.MarkFeature;
import com.voidless.feature.ModernUiFeature;
import com.voidless.feature.PingHudFeature;
import com.voidless.feature.PotionHudFeature;
import com.voidless.feature.RenderFeature;
import com.voidless.feature.ThemeFeature;
import com.voidless.feature.ViewModelFeature;
import com.voidless.ui.animation.Easing;
import com.voidless.ui.font.SmoothFontRenderer;
import com.voidless.ui.hud.HudEditorScreen;
import com.voidless.ui.ios.IosVectorIcons;
import com.voidless.ui.matte.MatteUiRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Pure dark matte Voidless client menu rendered in 1:1 native physical framebuffer
 * pixel space (scale = 1 / window.getScaleFactor()) for razor-sharp desktop-grade
 * 1px borders, smooth typography, 3-column module cards, and a scrollable 160ms Slide-Over Inspector.
 */
public final class VoidlessClientScreen extends Screen {
    private static final float OPEN_DURATION = 0.14f;      // 140ms ease-out
    private static final float INSPECTOR_DURATION = 0.16f; // 160ms ease-out
    private static final float TOGGLE_SPEED = 7.8f;        // ~130ms ease-out
    private static final List<String> PROFILES = List.of("Default", "PvE", "Minimal");

    private enum SidebarCategory {
        HUD("voidless.cat.hud", IosVectorIcons.IconType.CAT_HUD),
        PVE("voidless.cat.pve", IosVectorIcons.IconType.CAT_PVE),
        VISUALS("voidless.cat.visuals", IosVectorIcons.IconType.CAT_VISUALS),
        WORLD("voidless.cat.world", IosVectorIcons.IconType.CAT_WORLD),
        SETTINGS("voidless.cat.settings", IosVectorIcons.IconType.OPTIONS);

        final String key;
        final IosVectorIcons.IconType icon;

        SidebarCategory(String key, IosVectorIcons.IconType icon) {
            this.key = key;
            this.icon = icon;
        }
    }

    private sealed interface SettingItem permits ToggleSetting, SliderSetting, ActionSetting, TemplateListSetting, KeybindSetting, ColorPaletteSetting {
        String id();
    }

    private record ToggleSetting(
        String id,
        String labelKey,
        BooleanSupplier getter,
        Consumer<Boolean> setter
    ) implements SettingItem {}

    private record SliderSetting(
        String id,
        String labelKey,
        float min,
        float max,
        float step,
        Supplier<Float> getter,
        Consumer<Float> setter,
        Function<Float, String> valueFormatter
    ) implements SettingItem {}

    private record ActionSetting(
        String id,
        String labelKey,
        boolean accent,
        Runnable action
    ) implements SettingItem {}

    private record TemplateListSetting(String id) implements SettingItem {}

    private record KeybindSetting(
        String id,
        String labelKey,
        Supplier<KeyBinding> keyBindingSupplier
    ) implements SettingItem {}

    private record ColorPaletteSetting(String id) implements SettingItem {}

    private record ModuleCard(
        String id,
        SidebarCategory category,
        IosVectorIcons.IconType icon,
        String nameKey,
        String descKey,
        String searchTags,
        boolean toggleable,
        BooleanSupplier enabledGetter,
        Consumer<Boolean> enabledSetter,
        Supplier<String> customStatusSupplier,
        List<SettingItem> settings
    ) {}

    private final List<ModuleCard> modules = buildModules();
    private SidebarCategory activeCategory = SidebarCategory.HUD;
    private String searchQuery = "";
    private boolean searchFocused = false;
    private boolean profileMenuOpen = false;

    // Slide-Over Inspector state
    private ModuleCard inspectedModule = null;
    private boolean inspectorOpen = false;
    private float inspectorSlide = 0.0f;
    private float inspectorScroll = 0.0f;
    private float maxInspectorScroll = 0.0f;
    private float gridScroll = 0.0f;
    private float maxGridScroll = 0.0f;
    private SliderSetting activeSlider = null;
    private int activeSliderTrackX;
    private int activeSliderTrackW;
    private KeybindSetting listeningKeybind = null;

    private final Map<String, Float> toggleAnim = new HashMap<>();

    private long openNanos;
    private long lastFrameNanos;

    // Native physical pixel coordinates
    private double guiScale = 1.0;
    private float dp = 1.0f;
    private int fbW, fbH;
    private int winX, winY, winW, winH;
    private int sideW, topBarH;
    private int mainX, mainY, mainW, mainH;
    private int searchX, searchY, searchW, searchH;
    private int profX, profY, profW, profH;
    private int closeX, closeY, closeSize;
    private int editHudX, editHudY, editHudW, editHudH;
    private int inspectorW;
    private int gridPad, gridGap, cardW, cardH, gearSize;

    public VoidlessClientScreen() {
        super(VoidlessClient.semiboldTranslatable("voidless.menu.title"));
        syncToggleStates();
    }

    private List<ModuleCard> buildModules() {
        List<ModuleCard> list = new ArrayList<>();
        Function<Float, String> scaleFmt = v -> String.format(Locale.ROOT, "%.2fx", v);
        Function<Float, String> pctFmt = v -> Math.round(v * 100.0f) + "%";
        Function<Float, String> offsetFmt = v -> String.format(Locale.ROOT, "%+.2f", v);
        Function<Float, String> degFmt = v -> Math.round(v) + "°";

        // HUD: FPS Counter
        list.add(new ModuleCard(
            "fps",
            SidebarCategory.HUD,
            IosVectorIcons.IconType.MOD_FPS,
            "voidless.module.fps.name",
            "voidless.module.fps.desc",
            "fps frames counter hud performance фпс кадри",
            true,
            FpsHudFeature::isEnabled,
            FpsHudFeature::setEnabled,
            null,
            List.of(
                new ToggleSetting("fps_bg", "voidless.setting.background", FpsHudFeature::isShowBackground, FpsHudFeature::setShowBackground),
                new ToggleSetting("fps_ind", "voidless.fps.indicator", FpsHudFeature::isShowIndicator, FpsHudFeature::setShowIndicator),
                new ToggleSetting("fps_label", "voidless.fps.show_label", FpsHudFeature::isShowLabel, FpsHudFeature::setShowLabel),
                new ToggleSetting("fps_font", "voidless.setting.modern_font", FpsHudFeature::isModernFont, FpsHudFeature::setModernFont),
                new SliderSetting("fps_opacity", "voidless.setting.bg_opacity", 0.0f, 1.0f, 0.05f, FpsHudFeature::getBackgroundOpacity, FpsHudFeature::setBackgroundOpacity, pctFmt),
                new SliderSetting("fps_scale", "voidless.setting.scale", FpsHudFeature.MIN_SCALE, FpsHudFeature.MAX_SCALE, 0.05f, FpsHudFeature::getScale, FpsHudFeature::setScale, scaleFmt)
            )
        ));

        // HUD: Armor HUD
        list.add(new ModuleCard(
            "armor_hud",
            SidebarCategory.HUD,
            IosVectorIcons.IconType.MOD_ARMOR,
            "voidless.module.armor_hud.name",
            "voidless.module.armor_hud.desc",
            "armor hud durability helmet chestplate leggings boots броня міцність",
            true,
            ArmorHudFeature::isEnabled,
            ArmorHudFeature::setEnabled,
            null,
            List.of(
                new ToggleSetting("armor_bg", "voidless.setting.background", ArmorHudFeature::isShowBackground, ArmorHudFeature::setShowBackground),
                new ToggleSetting("armor_dur", "voidless.armor.durability", ArmorHudFeature::isShowDurability, ArmorHudFeature::setShowDurability),
                new ToggleSetting("armor_pct", "voidless.armor.percent", ArmorHudFeature::isShowPercent, ArmorHudFeature::setShowPercent),
                new ToggleSetting("armor_hand", "voidless.armor.main_hand", ArmorHudFeature::isShowMainHand, ArmorHudFeature::setShowMainHand),
                new ToggleSetting("armor_vert", "voidless.armor.vertical", ArmorHudFeature::isVerticalLayout, ArmorHudFeature::setVerticalLayout),
                new ToggleSetting("armor_font", "voidless.setting.modern_font", ArmorHudFeature::isModernFont, ArmorHudFeature::setModernFont),
                new SliderSetting("armor_opacity", "voidless.setting.bg_opacity", 0.0f, 1.0f, 0.05f, ArmorHudFeature::getBackgroundOpacity, ArmorHudFeature::setBackgroundOpacity, pctFmt),
                new SliderSetting("armor_scale", "voidless.setting.scale", ArmorHudFeature.MIN_SCALE, ArmorHudFeature.MAX_SCALE, 0.05f, ArmorHudFeature::getScale, ArmorHudFeature::setScale, scaleFmt)
            )
        ));

        // HUD: CPS Counter
        list.add(new ModuleCard(
            "cps",
            SidebarCategory.HUD,
            IosVectorIcons.IconType.MOD_CPS,
            "voidless.module.cps.name",
            "voidless.module.cps.desc",
            "cps clicks per second lmb rmb hud кліки",
            true,
            CpsHudFeature::isEnabled,
            CpsHudFeature::setEnabled,
            null,
            List.of(
                new ToggleSetting("cps_bg", "voidless.setting.background", CpsHudFeature::isShowBackground, CpsHudFeature::setShowBackground),
                new ToggleSetting("cps_label", "voidless.cps.show_label", CpsHudFeature::isShowLabel, CpsHudFeature::setShowLabel),
                new ToggleSetting("cps_rmb", "voidless.cps.show_rmb", CpsHudFeature::isShowRightClick, CpsHudFeature::setShowRightClick),
                new ToggleSetting("cps_font", "voidless.setting.modern_font", CpsHudFeature::isModernFont, CpsHudFeature::setModernFont),
                new SliderSetting("cps_opacity", "voidless.setting.bg_opacity", 0.0f, 1.0f, 0.05f, CpsHudFeature::getBackgroundOpacity, CpsHudFeature::setBackgroundOpacity, pctFmt),
                new SliderSetting("cps_scale", "voidless.setting.scale", CpsHudFeature.MIN_SCALE, CpsHudFeature.MAX_SCALE, 0.05f, CpsHudFeature::getScale, CpsHudFeature::setScale, scaleFmt)
            )
        ));

        // HUD: Ping Counter
        list.add(new ModuleCard(
            "ping",
            SidebarCategory.HUD,
            IosVectorIcons.IconType.MOD_PING,
            "voidless.module.ping.name",
            "voidless.module.ping.desc",
            "ping ms latency network server hud пінг затримка",
            true,
            PingHudFeature::isEnabled,
            PingHudFeature::setEnabled,
            null,
            List.of(
                new ToggleSetting("ping_bg", "voidless.setting.background", PingHudFeature::isShowBackground, PingHudFeature::setShowBackground),
                new ToggleSetting("ping_ind", "voidless.ping.indicator", PingHudFeature::isShowIndicator, PingHudFeature::setShowIndicator),
                new ToggleSetting("ping_label", "voidless.ping.show_label", PingHudFeature::isShowLabel, PingHudFeature::setShowLabel),
                new ToggleSetting("ping_font", "voidless.setting.modern_font", PingHudFeature::isModernFont, PingHudFeature::setModernFont),
                new SliderSetting("ping_opacity", "voidless.setting.bg_opacity", 0.0f, 1.0f, 0.05f, PingHudFeature::getBackgroundOpacity, PingHudFeature::setBackgroundOpacity, pctFmt),
                new SliderSetting("ping_scale", "voidless.setting.scale", PingHudFeature.MIN_SCALE, PingHudFeature.MAX_SCALE, 0.05f, PingHudFeature::getScale, PingHudFeature::setScale, scaleFmt)
            )
        ));

        // HUD: BindMark (Hotbar key labels)
        list.add(new ModuleCard(
            "bind_mark",
            SidebarCategory.HUD,
            IosVectorIcons.IconType.MOD_BINDMARK,
            "voidless.module.bind_mark.name",
            "voidless.module.bind_mark.desc",
            "bindmark hotbar keys slots labels hud біндмарк хотбар клавіші слоти",
            true,
            BindMarkFeature::isEnabled,
            BindMarkFeature::setEnabled,
            null,
            List.of(
                new ToggleSetting("bm_offhand", "voidless.bindmark.offhand", BindMarkFeature::isShowOffhand, BindMarkFeature::setShowOffhand),
                new ToggleSetting("bm_custom", "voidless.bindmark.only_custom", BindMarkFeature::isOnlyCustomBinds, BindMarkFeature::setOnlyCustomBinds),
                new ToggleSetting("bm_highlight", "voidless.bindmark.highlight", BindMarkFeature::isHighlightSelected, BindMarkFeature::setHighlightSelected),
                new ToggleSetting("bm_font", "voidless.setting.modern_font", BindMarkFeature::isModernFont, BindMarkFeature::setModernFont)
            )
        ));

        // HUD: Keystrokes (WASD + Mouse + Space)
        list.add(new ModuleCard(
            "keystrokes",
            SidebarCategory.HUD,
            IosVectorIcons.IconType.MOD_KEYSTROKES,
            "voidless.module.keystrokes.name",
            "voidless.module.keystrokes.desc",
            "keystrokes wasd space mouse lmb rmb cps hud клавіші",
            true,
            KeystrokesFeature::isEnabled,
            KeystrokesFeature::setEnabled,
            null,
            List.of(
                new ToggleSetting("ks_mouse", "voidless.keystrokes.mouse", KeystrokesFeature::isShowMouse, KeystrokesFeature::setShowMouse),
                new ToggleSetting("ks_cps", "voidless.keystrokes.cps", KeystrokesFeature::isShowCps, KeystrokesFeature::setShowCps),
                new ToggleSetting("ks_space", "voidless.keystrokes.space", KeystrokesFeature::isShowSpace, KeystrokesFeature::setShowSpace),
                new ToggleSetting("ks_font", "voidless.setting.modern_font", KeystrokesFeature::isModernFont, KeystrokesFeature::setModernFont),
                new SliderSetting("ks_opacity", "voidless.setting.bg_opacity", 0.0f, 1.0f, 0.05f, KeystrokesFeature::getBackgroundOpacity, KeystrokesFeature::setBackgroundOpacity, pctFmt),
                new SliderSetting("ks_scale", "voidless.setting.scale", KeystrokesFeature.MIN_SCALE, KeystrokesFeature.MAX_SCALE, 0.05f, KeystrokesFeature::getScale, KeystrokesFeature::setScale, scaleFmt)
            )
        ));

        // HUD: PotionHUD (Active status effects & timers)
        list.add(new ModuleCard(
            "potion_hud",
            SidebarCategory.HUD,
            IosVectorIcons.IconType.MOD_POTION,
            "voidless.module.potion_hud.name",
            "voidless.module.potion_hud.desc",
            "potion hud status effects timer duration buffs зілля ефекти бафи таймер",
            true,
            PotionHudFeature::isEnabled,
            PotionHudFeature::setEnabled,
            null,
            List.of(
                new ToggleSetting("pot_bg", "voidless.setting.background", PotionHudFeature::isShowBackground, PotionHudFeature::setShowBackground),
                new ToggleSetting("pot_name", "voidless.potion.show_name", PotionHudFeature::isShowName, PotionHudFeature::setShowName),
                new ToggleSetting("pot_hide_van", "voidless.potion.hide_vanilla", PotionHudFeature::isHideVanillaIcons, PotionHudFeature::setHideVanillaIcons),
                new ToggleSetting("pot_font", "voidless.setting.modern_font", PotionHudFeature::isModernFont, PotionHudFeature::setModernFont),
                new SliderSetting("pot_opacity", "voidless.setting.bg_opacity", 0.0f, 1.0f, 0.05f, PotionHudFeature::getBackgroundOpacity, PotionHudFeature::setBackgroundOpacity, pctFmt),
                new SliderSetting("pot_scale", "voidless.setting.scale", PotionHudFeature.MIN_SCALE, PotionHudFeature.MAX_SCALE, 0.05f, PotionHudFeature::getScale, PotionHudFeature::setScale, scaleFmt)
            )
        ));

        // PvE: Mark (One-bind world waypoint highlight)
        Function<Float, String> metersFmt = v -> Math.round(v) + "m";
        Function<Float, String> durFmt = v -> v <= 0.5f ? "∞" : Math.round(v) + "s";
        list.add(new ModuleCard(
            "mark",
            SidebarCategory.PVE,
            IosVectorIcons.IconType.MOD_MARK,
            "voidless.module.mark.name",
            "voidless.module.mark.desc",
            "mark ping waypoint spot highlight beacon pve мітка позначити місце",
            true,
            MarkFeature::isEnabled,
            MarkFeature::setEnabled,
            null,
            List.of(
                new KeybindSetting("mark_key", "voidless.mark.keybind", VoidlessClient::getMarkKey),
                new ToggleSetting("mark_dist", "voidless.mark.distance", MarkFeature::isShowDistance, MarkFeature::setShowDistance),
                new ToggleSetting("mark_beam", "voidless.mark.beam", MarkFeature::isShowBeam, MarkFeature::setShowBeam),
                new ToggleSetting("mark_arrow", "voidless.mark.offscreen", MarkFeature::isShowOffscreenArrow, MarkFeature::setShowOffscreenArrow),
                new SliderSetting("mark_range", "voidless.mark.range", MarkFeature.MIN_RANGE, MarkFeature.MAX_RANGE, 8.0f, MarkFeature::getMaxRange, MarkFeature::setMaxRange, metersFmt),
                new SliderSetting("mark_dur", "voidless.mark.duration", MarkFeature.MIN_DURATION, MarkFeature.MAX_DURATION, 5.0f, MarkFeature::getDurationSeconds, MarkFeature::setDurationSeconds, durFmt),
                new ActionSetting("mark_clear", "voidless.mark.clear", false, MarkFeature::clearMark)
            )
        ));

        // Visuals: Modern UI
        list.add(new ModuleCard(
            "modern_ui",
            SidebarCategory.VISUALS,
            IosVectorIcons.IconType.CAT_VISUALS,
            "voidless.module.modern_ui.name",
            "voidless.module.modern_ui.desc",
            "modern ui hud hotbar hp health hunger xp menu visuals хотбар здоровя їжа",
            true,
            ModernUiFeature::isEnabled,
            ModernUiFeature::setEnabled,
            null,
            List.of(
                new ToggleSetting("modern_hotbar", "voidless.modern.hotbar", ModernUiFeature::isModernHotbar, ModernUiFeature::setModernHotbar),
                new ToggleSetting("modern_health", "voidless.modern.health", ModernUiFeature::isModernHealth, ModernUiFeature::setModernHealth),
                new ToggleSetting("modern_hunger", "voidless.modern.hunger", ModernUiFeature::isModernHunger, ModernUiFeature::setModernHunger),
                new ToggleSetting("modern_values", "voidless.modern.values", ModernUiFeature::isShowValues, ModernUiFeature::setShowValues)
            )
        ));

        // Visuals: ViewModel
        list.add(new ModuleCard(
            "viewmodel",
            SidebarCategory.VISUALS,
            IosVectorIcons.IconType.MOD_VIEWMODEL,
            "voidless.module.viewmodel.name",
            "voidless.module.viewmodel.desc",
            "viewmodel hand item position scale rotation sword shield рука предмет",
            true,
            ViewModelFeature::isEnabled,
            ViewModelFeature::setEnabled,
            null,
            List.of(
                new SliderSetting("vm_x", "voidless.vm.pos_x", ViewModelFeature.MIN_OFFSET, ViewModelFeature.MAX_OFFSET, 0.02f, ViewModelFeature::getMainX, ViewModelFeature::setMainX, offsetFmt),
                new SliderSetting("vm_y", "voidless.vm.pos_y", ViewModelFeature.MIN_OFFSET, ViewModelFeature.MAX_OFFSET, 0.02f, ViewModelFeature::getMainY, ViewModelFeature::setMainY, offsetFmt),
                new SliderSetting("vm_z", "voidless.vm.pos_z", ViewModelFeature.MIN_OFFSET, ViewModelFeature.MAX_OFFSET, 0.02f, ViewModelFeature::getMainZ, ViewModelFeature::setMainZ, offsetFmt),
                new SliderSetting("vm_scale", "voidless.setting.scale", ViewModelFeature.MIN_SCALE, ViewModelFeature.MAX_SCALE, 0.05f, ViewModelFeature::getMainScale, ViewModelFeature::setMainScale, scaleFmt),
                new SliderSetting("vm_rx", "voidless.vm.rot_x", ViewModelFeature.MIN_ROT, ViewModelFeature.MAX_ROT, 1.0f, ViewModelFeature::getMainRotX, ViewModelFeature::setMainRotX, degFmt),
                new SliderSetting("vm_ry", "voidless.vm.rot_y", ViewModelFeature.MIN_ROT, ViewModelFeature.MAX_ROT, 1.0f, ViewModelFeature::getMainRotY, ViewModelFeature::setMainRotY, degFmt),
                new SliderSetting("vm_rz", "voidless.vm.rot_z", ViewModelFeature.MIN_ROT, ViewModelFeature.MAX_ROT, 1.0f, ViewModelFeature::getMainRotZ, ViewModelFeature::setMainRotZ, degFmt),
                new ToggleSetting("vm_mirror", "voidless.vm.mirror_offhand", ViewModelFeature::isMirrorOffhand, ViewModelFeature::setMirrorOffhand),
                new SliderSetting("vm_ox", "voidless.vm.off_x", ViewModelFeature.MIN_OFFSET, ViewModelFeature.MAX_OFFSET, 0.02f, ViewModelFeature::getOffX, ViewModelFeature::setOffX, offsetFmt),
                new SliderSetting("vm_oy", "voidless.vm.off_y", ViewModelFeature.MIN_OFFSET, ViewModelFeature.MAX_OFFSET, 0.02f, ViewModelFeature::getOffY, ViewModelFeature::setOffY, offsetFmt),
                new SliderSetting("vm_oz", "voidless.vm.off_z", ViewModelFeature.MIN_OFFSET, ViewModelFeature.MAX_OFFSET, 0.02f, ViewModelFeature::getOffZ, ViewModelFeature::setOffZ, offsetFmt),
                new SliderSetting("vm_oscale", "voidless.vm.off_scale", ViewModelFeature.MIN_SCALE, ViewModelFeature.MAX_SCALE, 0.05f, ViewModelFeature::getOffScale, ViewModelFeature::setOffScale, scaleFmt),
                new ActionSetting("vm_reset", "voidless.vm.reset", false, ViewModelFeature::resetDefaults)
            )
        ));

        // Visuals: Render (Hide HUD clutter & overlays)
        list.add(new ModuleCard(
            "render",
            SidebarCategory.VISUALS,
            IosVectorIcons.IconType.MOD_RENDER,
            "voidless.module.render.name",
            "voidless.module.render.desc",
            "render norender hide scoreboard bossbar dragon bar fire pumpkin portal vignette hurt shake crosshair приховати скорборд босбар дракон вогонь гарбуз",
            true,
            RenderFeature::isEnabled,
            RenderFeature::setEnabled,
            null,
            List.of(
                new ToggleSetting("rnd_scoreboard", "voidless.render.scoreboard", RenderFeature::isHideScoreboard, RenderFeature::setHideScoreboard),
                new ToggleSetting("rnd_bossbar", "voidless.render.bossbar", RenderFeature::isHideBossBar, RenderFeature::setHideBossBar),
                new ToggleSetting("rnd_fire", "voidless.render.fire", RenderFeature::isHideFire, RenderFeature::setHideFire),
                new ToggleSetting("rnd_pumpkin", "voidless.render.pumpkin", RenderFeature::isHidePumpkin, RenderFeature::setHidePumpkin),
                new ToggleSetting("rnd_portal", "voidless.render.portal", RenderFeature::isHidePortal, RenderFeature::setHidePortal),
                new ToggleSetting("rnd_effects", "voidless.render.status_effects", RenderFeature::isHideStatusEffects, RenderFeature::setHideStatusEffects),
                new ToggleSetting("rnd_vignette", "voidless.render.vignette", RenderFeature::isHideVignette, RenderFeature::setHideVignette),
                new ToggleSetting("rnd_hurt", "voidless.render.hurt_shake", RenderFeature::isNoHurtShake, RenderFeature::setNoHurtShake),
                new ToggleSetting("rnd_crosshair", "voidless.render.crosshair", RenderFeature::isHideCrosshair, RenderFeature::setHideCrosshair)
            )
        ));

        // Settings: Global UI Accent Theme
        Function<Float, String> hueFmt = v -> Math.round(v) + "°";
        list.add(new ModuleCard(
            "theme",
            SidebarCategory.SETTINGS,
            IosVectorIcons.IconType.MOD_THEME,
            "voidless.module.theme.name",
            "voidless.module.theme.desc",
            "theme color accent ui palette interface settings тема колір акцент інтерфейс",
            false,
            () -> true,
            v -> {},
            () -> String.format(Locale.ROOT, "#%06X", ThemeFeature.getAccentRgb()),
            List.of(
                new ColorPaletteSetting("theme_swatches"),
                new SliderSetting("theme_hue", "voidless.theme.hue", 0.0f, 360.0f, 1.0f, ThemeFeature::getHueDegrees, ThemeFeature::setFromHue, hueFmt),
                new ActionSetting("theme_reset", "voidless.theme.reset", false, ThemeFeature::resetDefault)
            )
        ));

        // Settings: BindTemplate
        list.add(new ModuleCard(
            "bind_template",
            SidebarCategory.SETTINGS,
            IosVectorIcons.IconType.MOD_BINDS,
            "voidless.module.bind_template.name",
            "voidless.module.bind_template.desc",
            "bind template keybinds controls preset group бінди клавіші групи шаблони",
            false,
            () -> true,
            v -> {},
            BindTemplateFeature::getActiveTemplateName,
            List.of(
                new TemplateListSetting("bind_templates"),
                new ActionSetting("bind_open_editor", "voidless.binds.manage", true, () -> {
                    if (this.client != null) {
                        this.client.setScreen(new BindTemplateScreen(this));
                    }
                })
            )
        ));

        // Settings: Startup "hello" screen toggle
        list.add(new ModuleCard(
            "hello_screen",
            SidebarCategory.SETTINGS,
            IosVectorIcons.IconType.VOIDLESS_V,
            "voidless.module.hello.name",
            "voidless.module.hello.desc",
            "hello startup intro welcome screen launch привітання запуск екран",
            true,
            VoidlessConfig::isShowHelloOnLaunch,
            VoidlessConfig::setShowHelloOnLaunch,
            null,
            List.of()
        ));

        return list;
    }

    private void syncToggleStates() {
        for (ModuleCard mod : modules) {
            toggleAnim.put("mod_" + mod.id(), mod.enabledGetter().getAsBoolean() ? 1.0f : 0.0f);
            for (SettingItem item : mod.settings()) {
                if (item instanceof ToggleSetting ts) {
                    toggleAnim.put(ts.id(), ts.getter().getAsBoolean() ? 1.0f : 0.0f);
                }
            }
        }
    }

    @Override
    protected void init() {
        super.init();
        if (openNanos == 0L) {
            openNanos = System.nanoTime();
            lastFrameNanos = openNanos;
        }
        computeNativeLayout();
    }

    private void computeNativeLayout() {
        if (this.client != null && this.client.getWindow() != null) {
            guiScale = Math.max(1.0, this.client.getWindow().getScaleFactor());
            fbW = this.client.getWindow().getFramebufferWidth();
            fbH = this.client.getWindow().getFramebufferHeight();
        } else {
            guiScale = 1.0;
            fbW = Math.max(800, this.width);
            fbH = Math.max(500, this.height);
        }

        dp = Math.max(0.85f, Math.min(1.65f, fbH / 1080.0f));
        winW = Math.min(fbW - 64, Math.max(660, Math.round(960 * dp)));
        winH = Math.min(fbH - 64, Math.max(420, Math.round(600 * dp)));
        winX = (fbW - winW) / 2;
        winY = (fbH - winH) / 2;

        sideW = Math.round(220 * dp);
        topBarH = Math.round(68 * dp);

        mainX = winX + sideW;
        mainY = winY + topBarH;
        mainW = winW - sideW;
        mainH = winH - topBarH;

        int pad = Math.round(16 * dp);
        int ctrlH = Math.round(40 * dp);
        int ctrlY = winY + (topBarH - ctrlH) / 2;

        closeSize = ctrlH;
        closeX = winX + winW - pad - closeSize;
        closeY = ctrlY;

        profW = Math.round(154 * dp);
        profH = ctrlH;
        profX = closeX - Math.round(10 * dp) - profW;
        profY = ctrlY;

        searchX = mainX + pad;
        searchY = ctrlY;
        searchH = ctrlH;
        searchW = Math.max(150, profX - searchX - Math.round(12 * dp));

        editHudX = winX + Math.round(14 * dp);
        editHudW = sideW - Math.round(28 * dp);
        editHudH = Math.round(42 * dp);
        editHudY = winY + winH - Math.round(16 * dp) - editHudH;

        inspectorW = Math.round(Math.max(300 * dp, Math.min(355 * dp, mainW * 0.47f)));

        gridPad = Math.round(18 * dp);
        gridGap = Math.round(14 * dp);
        cardW = (mainW - gridPad * 2 - gridGap * 2) / 3;
        cardH = Math.round(144 * dp);
        gearSize = Math.round(28 * dp);
    }

    private List<ModuleCard> getVisibleModules() {
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<ModuleCard> visible = new ArrayList<>();
        for (ModuleCard mod : modules) {
            if (q.isEmpty()) {
                if (mod.category() == activeCategory) {
                    visible.add(mod);
                }
            } else {
                String searchable = (
                    Text.translatable(mod.nameKey()).getString()
                        + " " + Text.translatable(mod.descKey()).getString()
                        + " " + mod.searchTags()
                ).toLowerCase(Locale.ROOT);
                if (searchable.contains(q)) {
                    visible.add(mod);
                }
            }
        }
        return visible;
    }

    private boolean isSettingVisible(ModuleCard mod, SettingItem item) {
        if ("viewmodel".equals(mod.id()) && ViewModelFeature.isMirrorOffhand()) {
            String id = item.id();
            if ("vm_ox".equals(id) || "vm_oy".equals(id) || "vm_oz".equals(id) || "vm_oscale".equals(id)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        // Pure flat dark scrim drawn inside render()
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        computeNativeLayout();

        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.0005f, (now - lastFrameNanos) / 1_000_000_000.0f));
        lastFrameNanos = now;
        float elapsed = (now - openNanos) / 1_000_000_000.0f;

        float openProg = Easing.easeOutCubic(Easing.segment(elapsed, 0.0f, OPEN_DURATION));
        float openScale = Easing.lerp(0.98f, 1.0f, openProg);

        // 160ms ease-out slide-over inspector
        float targetSlide = inspectorOpen ? 1.0f : 0.0f;
        if (inspectorSlide != targetSlide) {
            float step = dt / INSPECTOR_DURATION;
            inspectorSlide = inspectorSlide < targetSlide
                ? Math.min(targetSlide, inspectorSlide + step)
                : Math.max(targetSlide, inspectorSlide - step);
        }
        float slideEase = Easing.easeOutCubic(inspectorSlide);
        if (!inspectorOpen && slideEase <= 0.005f) {
            inspectedModule = null;
        }

        // Step smooth toggle transitions for all modules & settings
        for (ModuleCard mod : modules) {
            stepToggle("mod_" + mod.id(), mod.enabledGetter().getAsBoolean(), dt);
            for (SettingItem item : mod.settings()) {
                if (item instanceof ToggleSetting ts) {
                    stepToggle(ts.id(), ts.getter().getAsBoolean(), dt);
                }
            }
        }

        int mx = (int) Math.round(mouseX * guiScale);
        int my = (int) Math.round(mouseY * guiScale);
        float invScale = 1.0f / (float) guiScale;

        // Live slider drag update at full monitor FPS
        if (activeSlider != null && activeSliderTrackW > 0) {
            applySliderFromMouse(activeSlider, mx, activeSliderTrackX, activeSliderTrackW);
        }

        context.fill(0, 0, this.width, this.height, Easing.withAlpha(0x090B0F, 0.58f * openProg));

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(invScale, invScale);

        float cx = fbW * 0.5f;
        float cy = fbH * 0.5f;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(cx, cy);
        context.getMatrices().scale(openScale, openScale);
        context.getMatrices().translate(-cx, -cy);

        // Main flat dark matte window (#111318 + crisp 1px #262B36)
        MatteUiRenderer.drawPanel(
            context, winX, winY, winW, winH, 12,
            MatteUiRenderer.SURFACE_BASE, MatteUiRenderer.BORDER_SUBTLE, openProg
        );

        renderSidebar(context, mx, my, openProg);
        MatteUiRenderer.drawVLine(context, mainX, winY + 1, winY + winH - 1, openProg);

        renderTopBar(context, mx, my, openProg);
        MatteUiRenderer.drawHLine(context, mainX + 1, winX + winW - 1, mainY, openProg);

        List<ModuleCard> visible = getVisibleModules();
        if (!visible.isEmpty()) {
            int rows = (visible.size() + 2) / 3;
            int totalGridH = gridPad * 2 + rows * cardH + Math.max(0, rows - 1) * gridGap;
            maxGridScroll = Math.max(0.0f, totalGridH - (mainH - 2));
            gridScroll = Math.max(0.0f, Math.min(maxGridScroll, gridScroll));

            context.enableScissor(mainX + 1, mainY + 1, mainX + mainW - 1, mainY + mainH - 1);
            boolean interactive = !profileMenuOpen && !inspectorOpen && isInside(mx, my, mainX + 1, mainY + 1, mainW - 2, mainH - 2);
            for (int i = 0; i < visible.size(); i++) {
                int col = i % 3;
                int row = i / 3;
                int cxCard = mainX + gridPad + col * (cardW + gridGap);
                int cyCard = Math.round(mainY + gridPad + row * (cardH + gridGap) - gridScroll);
                if (cyCard + cardH < mainY || cyCard > mainY + mainH) continue;
                renderModuleCard(context, visible.get(i), cxCard, cyCard, mx, my, openProg, interactive);
            }
            if (maxGridScroll > 1.0f) {
                int sbW = Math.max(3, Math.round(4 * dp));
                int sbX = mainX + mainW - Math.round(7 * dp) - sbW;
                int trackH = mainH - Math.round(24 * dp);
                int thumbH = Math.max(Math.round(32 * dp), Math.round(trackH * (mainH / (float) totalGridH)));
                int thumbY = mainY + Math.round(12 * dp) + Math.round((trackH - thumbH) * (gridScroll / maxGridScroll));
                MatteUiRenderer.drawPanel(context, sbX, thumbY, sbW, thumbH, sbW / 2, MatteUiRenderer.BORDER_STRONG, 0x00000000, openProg);
            }
            context.disableScissor();
        } else {
            maxGridScroll = 0.0f;
            gridScroll = 0.0f;
            renderEmptyContent(context, openProg);
        }

        if (slideEase > 0.005f && inspectedModule != null) {
            renderSlideOverInspector(context, inspectedModule, mx, my, openProg, slideEase);
        }

        if (profileMenuOpen) {
            renderProfileDropdown(context, mx, my, openProg);
        }

        context.getMatrices().popMatrix();
        context.getMatrices().popMatrix();
    }

    private void renderSidebar(DrawContext context, int mx, int my, float alpha) {
        int logoSize = Math.round(26 * dp);
        int logoX = winX + Math.round(20 * dp);
        int logoY = winY + (topBarH - logoSize) / 2;
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.VOIDLESS_V,
            logoX, logoY, logoSize,
            Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
        );
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.SEMIBOLD, "voidless",
            logoX + logoSize + Math.round(12 * dp), winY + topBarH * 0.5f,
            25.0f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
        );

        MatteUiRenderer.drawHLine(context, winX + 16, winX + sideW - 16, mainY, alpha);

        SidebarCategory[] cats = SidebarCategory.values();
        int itemH = Math.round(44 * dp);
        int itemGap = Math.round(6 * dp);
        int startY = mainY + Math.round(18 * dp);
        int ix = winX + Math.round(14 * dp);
        int iw = sideW - Math.round(28 * dp);

        for (int i = 0; i < cats.length; i++) {
            SidebarCategory cat = cats[i];
            int iy = startY + i * (itemH + itemGap);
            boolean selected = (cat == activeCategory);
            boolean hovered = !profileMenuOpen && isInside(mx, my, ix, iy, iw, itemH);

            if (selected) {
                MatteUiRenderer.drawPanel(
                    context, ix, iy, iw, itemH, 8,
                    MatteUiRenderer.SURFACE_ELEVATED, MatteUiRenderer.BORDER_SUBTLE, alpha
                );
                context.fill(ix + 1, iy + 9, ix + 3, iy + itemH - 9, Easing.withAlpha(MatteUiRenderer.accent(), alpha));
            } else if (hovered) {
                MatteUiRenderer.drawPanel(
                    context, ix, iy, iw, itemH, 8,
                    MatteUiRenderer.SURFACE_HOVER, MatteUiRenderer.SURFACE_HOVER, alpha
                );
            }

            int iconColor = selected
                ? Easing.withAlpha(MatteUiRenderer.accent(), alpha)
                : Easing.withAlpha(hovered ? MatteUiRenderer.TEXT_PRIMARY : MatteUiRenderer.TEXT_SECONDARY, alpha);
            int textColor = selected
                ? Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
                : Easing.withAlpha(hovered ? MatteUiRenderer.TEXT_PRIMARY : MatteUiRenderer.TEXT_SECONDARY, alpha);

            int iconSize = Math.round(19 * dp);
            IosVectorIcons.drawVectorIconNative(context, cat.icon, ix + Math.round(14 * dp), iy + (itemH - iconSize) / 2, iconSize, iconColor);

            SmoothFontRenderer.drawNative(
                context,
                selected ? SmoothFontRenderer.Weight.SEMIBOLD : SmoothFontRenderer.Weight.REGULAR,
                SmoothFontRenderer.tr(cat.key),
                ix + Math.round(44 * dp), iy + itemH * 0.5f,
                20.0f * dp, textColor
            );
        }

        // Bottom pinned "Edit HUD" button
        boolean editHover = !profileMenuOpen && isInside(mx, my, editHudX, editHudY, editHudW, editHudH);
        MatteUiRenderer.drawPanel(
            context, editHudX, editHudY, editHudW, editHudH, 8,
            editHover ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
            editHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE,
            alpha
        );
        String editLabel = SmoothFontRenderer.tr("voidless.ui.edit_hud");
        float editPx = 19.0f * dp;
        int iconSize = Math.round(18 * dp);
        int tw = Math.round(SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.SEMIBOLD, editLabel, editPx));
        int sx = editHudX + (editHudW - (iconSize + 10 + tw)) / 2;
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.EDIT_HUD,
            sx, editHudY + (editHudH - iconSize) / 2, iconSize,
            Easing.withAlpha(MatteUiRenderer.accent(), alpha)
        );
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.SEMIBOLD, editLabel,
            sx + iconSize + 10, editHudY + editHudH * 0.5f,
            editPx, Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
        );
    }

    private void renderTopBar(DrawContext context, int mx, int my, float alpha) {
        boolean searchHover = isInside(mx, my, searchX, searchY, searchW, searchH);
        int searchBorder = searchFocused ? MatteUiRenderer.accent()
            : (searchHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE);
        MatteUiRenderer.drawPanel(
            context, searchX, searchY, searchW, searchH, 8,
            MatteUiRenderer.SURFACE_ELEVATED, searchBorder, alpha
        );

        int sIcon = Math.round(16 * dp);
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.SEARCH,
            searchX + 12, searchY + (searchH - sIcon) / 2, sIcon,
            Easing.withAlpha(searchFocused ? MatteUiRenderer.TEXT_PRIMARY : MatteUiRenderer.TEXT_MUTED, alpha)
        );

        String displayQuery = searchQuery.isEmpty()
            ? Text.translatable("voidless.ui.search").getString()
            : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        int queryColor = searchQuery.isEmpty()
            ? Easing.withAlpha(MatteUiRenderer.TEXT_MUTED, alpha)
            : Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha);

        int clearReserve = searchQuery.isEmpty() ? 12 : 34;
        context.enableScissor(searchX + 34, searchY, searchX + searchW - clearReserve, searchY + searchH);
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.REGULAR, displayQuery,
            searchX + 36, searchY + searchH * 0.5f, 19.0f * dp, queryColor
        );
        context.disableScissor();

        if (!searchQuery.isEmpty()) {
            IosVectorIcons.drawVectorIconNative(
                context, IosVectorIcons.IconType.CLOSE,
                searchX + searchW - 24, searchY + (searchH - 12) / 2, 12,
                Easing.withAlpha(MatteUiRenderer.TEXT_SECONDARY, alpha)
            );
        }

        // Profile Switcher
        boolean profHover = isInside(mx, my, profX, profY, profW, profH);
        MatteUiRenderer.drawPanel(
            context, profX, profY, profW, profH, 8,
            (profHover || profileMenuOpen) ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
            profileMenuOpen ? MatteUiRenderer.accent() : (profHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE),
            alpha
        );
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.REGULAR, VoidlessConfig.getActiveProfile(),
            profX + 14, profY + profH * 0.5f, 19.0f * dp,
            Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
        );
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.CHEVRON_DOWN,
            profX + profW - 24, profY + (profH - 12) / 2, 12,
            Easing.withAlpha(MatteUiRenderer.TEXT_SECONDARY, alpha)
        );

        // Close button
        boolean closeHover = isInside(mx, my, closeX, closeY, closeSize, closeSize);
        MatteUiRenderer.drawPanel(
            context, closeX, closeY, closeSize, closeSize, 8,
            closeHover ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
            closeHover ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE,
            alpha
        );
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.CLOSE,
            closeX + (closeSize - 14) / 2, closeY + (closeSize - 14) / 2, 14,
            Easing.withAlpha(closeHover ? MatteUiRenderer.TEXT_PRIMARY : MatteUiRenderer.TEXT_SECONDARY, alpha)
        );
    }

    private void renderModuleCard(
        DrawContext context,
        ModuleCard mod,
        int x, int y,
        int mx, int my,
        float alpha,
        boolean interactive
    ) {
        boolean enabled = mod.enabledGetter().getAsBoolean();
        boolean hovered = interactive && isInside(mx, my, x, y, cardW, cardH);

        int accent = MatteUiRenderer.accent();
        int fill = hovered ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED;
        int border = (mod.toggleable() && enabled)
            ? accent
            : (hovered ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE);

        MatteUiRenderer.drawPanel(context, x, y, cardW, cardH, 10, fill, border, alpha);

        int pad = Math.round(14 * dp);

        // Top-left module icon
        int iconSize = Math.round(22 * dp);
        IosVectorIcons.drawVectorIconNative(
            context, mod.icon(),
            x + pad, y + pad, iconSize,
            Easing.withAlpha(enabled ? accent : MatteUiRenderer.TEXT_SECONDARY, alpha)
        );

        // Top-right Gear button (opens Slide-Over Inspector)
        int gx = x + cardW - Math.round(12 * dp) - gearSize;
        int gy = y + Math.round(12 * dp);
        boolean gearHover = interactive && isInside(mx, my, gx, gy, gearSize, gearSize);
        if (gearHover || hovered) {
            MatteUiRenderer.drawPanel(
                context, gx, gy, gearSize, gearSize, 6,
                gearHover ? MatteUiRenderer.SURFACE_ACTIVE : MatteUiRenderer.SURFACE_BASE,
                MatteUiRenderer.BORDER_SUBTLE, alpha
            );
        }
        int gIcon = Math.round(14 * dp);
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.OPTIONS,
            gx + (gearSize - gIcon) / 2, gy + (gearSize - gIcon) / 2, gIcon,
            Easing.withAlpha(gearHover ? MatteUiRenderer.TEXT_PRIMARY : MatteUiRenderer.TEXT_SECONDARY, alpha)
        );

        // Bold title + short 2-3 word description
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.SEMIBOLD, SmoothFontRenderer.tr(mod.nameKey()),
            x + pad, y + Math.round(60 * dp),
            23.0f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, alpha)
        );
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.REGULAR, SmoothFontRenderer.tr(mod.descKey()),
            x + pad, y + Math.round(86 * dp),
            18.0f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_SECONDARY, alpha)
        );

        // Bottom status + toggle (or active template badge for non-toggleable managers like BindTemplate)
        if (mod.toggleable()) {
            String status = SmoothFontRenderer.tr(enabled ? "voidless.ui.on" : "voidless.ui.off");
            SmoothFontRenderer.drawNative(
                context, SmoothFontRenderer.Weight.SEMIBOLD, status,
                x + pad, y + cardH - Math.round(23 * dp),
                17.5f * dp, Easing.withAlpha(enabled ? accent : MatteUiRenderer.TEXT_MUTED, alpha)
            );

            int togW = Math.round(44 * dp);
            int togH = Math.round(24 * dp);
            MatteUiRenderer.drawToggleNative(
                context,
                x + cardW - pad - togW,
                y + cardH - Math.round(11 * dp) - togH,
                togW, togH,
                toggleAnim.getOrDefault("mod_" + mod.id(), enabled ? 1.0f : 0.0f),
                alpha
            );
        } else if (mod.customStatusSupplier() != null) {
            String badge = mod.customStatusSupplier().get();
            SmoothFontRenderer.drawNative(
                context, SmoothFontRenderer.Weight.SEMIBOLD, badge,
                x + pad, y + cardH - Math.round(23 * dp),
                17.5f * dp, Easing.withAlpha(accent, alpha)
            );
        }
    }

    private int computeInspectorContentHeight(ModuleCard mod) {
        int rowH = Math.round(38 * dp);
        int sliderRowH = Math.round(50 * dp);
        int actionRowH = Math.round(44 * dp);
        int tplRowH = Math.round(36 * dp);
        int h = Math.round(8 * dp);
        if (mod.toggleable()) {
            h += rowH + Math.round(6 * dp);
        }
        for (SettingItem item : mod.settings()) {
            if (!isSettingVisible(mod, item)) continue;
            if (item instanceof ToggleSetting || item instanceof KeybindSetting) {
                h += rowH;
            } else if (item instanceof SliderSetting) {
                h += sliderRowH;
            } else if (item instanceof ActionSetting) {
                h += actionRowH;
            } else if (item instanceof TemplateListSetting) {
                int count = BindTemplateFeature.getTemplates().size();
                h += Math.round(24 * dp) + count * (tplRowH + Math.round(5 * dp)) + Math.round(6 * dp);
            } else if (item instanceof ColorPaletteSetting) {
                h += Math.round(24 * dp) + Math.round(92 * dp) + Math.round(8 * dp);
            }
        }
        return h + Math.round(12 * dp);
    }

    private void renderSlideOverInspector(
        DrawContext context,
        ModuleCard mod,
        int mx, int my,
        float baseAlpha,
        float slideEase
    ) {
        context.enableScissor(mainX + 1, mainY + 1, mainX + mainW - 1, mainY + mainH - 1);

        // Gently dim left content while inspector slides over
        context.fill(mainX + 1, mainY + 1, mainX + mainW - 1, mainY + mainH - 1, Easing.withAlpha(0x090B0F, 0.50f * slideEase * baseAlpha));

        int panelX = Math.round((mainX + mainW) - inspectorW * slideEase);
        int panelY = mainY + 1;
        int panelH = mainH - 2;

        // Solid dark matte inspector surface (#14171E + 1px left border)
        context.fill(panelX, panelY, mainX + mainW - 1, panelY + panelH, Easing.withAlpha(0x14171E, baseAlpha));
        MatteUiRenderer.drawVLine(context, panelX, panelY, panelY + panelH, baseAlpha);

        int pad = Math.round(18 * dp);
        int headerH = Math.round(50 * dp);

        // Header: Module Icon + Name + Close 'x'
        int accent = MatteUiRenderer.accent();
        IosVectorIcons.drawVectorIconNative(
            context, mod.icon(),
            panelX + pad, panelY + (headerH - Math.round(20 * dp)) / 2, Math.round(20 * dp),
            Easing.withAlpha(accent, baseAlpha)
        );
        SmoothFontRenderer.drawNative(
            context, SmoothFontRenderer.Weight.SEMIBOLD, SmoothFontRenderer.tr(mod.nameKey()),
            panelX + pad + Math.round(28 * dp), panelY + headerH * 0.5f,
            23.0f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, baseAlpha)
        );

        int icSize = Math.round(28 * dp);
        int icX = panelX + inspectorW - pad - icSize;
        int icY = panelY + (headerH - icSize) / 2;
        boolean closeHover = isInside(mx, my, icX, icY, icSize, icSize);
        MatteUiRenderer.drawPanel(
            context, icX, icY, icSize, icSize, 6,
            closeHover ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
            MatteUiRenderer.BORDER_SUBTLE, baseAlpha
        );
        IosVectorIcons.drawVectorIconNative(
            context, IosVectorIcons.IconType.CLOSE,
            icX + (icSize - 12) / 2, icY + (icSize - 12) / 2, 12,
            Easing.withAlpha(MatteUiRenderer.TEXT_SECONDARY, baseAlpha)
        );

        MatteUiRenderer.drawHLine(context, panelX + pad, panelX + inspectorW - pad, panelY + headerH, baseAlpha);

        // Scrollable inspector body region
        int bodyTop = panelY + headerH + 1;
        int bodyH = panelH - headerH - 2;
        int contentH = computeInspectorContentHeight(mod);
        maxInspectorScroll = Math.max(0.0f, contentH - bodyH);
        inspectorScroll = Math.max(0.0f, Math.min(maxInspectorScroll, inspectorScroll));

        context.disableScissor();
        context.enableScissor(panelX + 1, bodyTop, mainX + mainW - 1, panelY + panelH);

        int rowH = Math.round(38 * dp);
        int sliderRowH = Math.round(50 * dp);
        int actionRowH = Math.round(44 * dp);
        int tplRowH = Math.round(36 * dp);
        int togW = Math.round(42 * dp);
        int togH = Math.round(22 * dp);
        int ry = Math.round(bodyTop + Math.round(8 * dp) - inspectorScroll);

        // Row 0: Master Enabled Toggle (for toggleable modules)
        if (mod.toggleable()) {
            boolean masterHover = my >= bodyTop && isInside(mx, my, panelX + pad - 6, ry, inspectorW - pad * 2 + 12, rowH);
            if (masterHover) {
                MatteUiRenderer.drawPanel(
                    context, panelX + pad - 6, ry + 2, inspectorW - pad * 2 + 12, rowH - 4, 6,
                    MatteUiRenderer.SURFACE_ELEVATED, 0x00000000, baseAlpha
                );
            }
            SmoothFontRenderer.drawNative(
                context, SmoothFontRenderer.Weight.SEMIBOLD, SmoothFontRenderer.tr("voidless.modern.enabled"),
                panelX + pad, ry + rowH * 0.5f,
                19.5f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, baseAlpha)
            );
            MatteUiRenderer.drawToggleNative(
                context,
                panelX + inspectorW - pad - togW,
                ry + (rowH - togH) / 2,
                togW, togH,
                toggleAnim.getOrDefault("mod_" + mod.id(), mod.enabledGetter().getAsBoolean() ? 1.0f : 0.0f),
                baseAlpha
            );
            MatteUiRenderer.drawHLine(context, panelX + pad, panelX + inspectorW - pad, ry + rowH, baseAlpha);
            ry += rowH + Math.round(6 * dp);
        }

        // Module-specific setting rows
        for (SettingItem item : mod.settings()) {
            if (!isSettingVisible(mod, item)) {
                continue;
            }
            if (item instanceof ToggleSetting ts) {
                boolean rowHover = my >= bodyTop && isInside(mx, my, panelX + pad - 6, ry, inspectorW - pad * 2 + 12, rowH);
                if (rowHover) {
                    MatteUiRenderer.drawPanel(
                        context, panelX + pad - 6, ry + 2, inspectorW - pad * 2 + 12, rowH - 4, 6,
                        MatteUiRenderer.SURFACE_ELEVATED, 0x00000000, baseAlpha
                    );
                }
                SmoothFontRenderer.drawNative(
                    context, SmoothFontRenderer.Weight.REGULAR, SmoothFontRenderer.tr(ts.labelKey()),
                    panelX + pad, ry + rowH * 0.5f,
                    18.5f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_SECONDARY, baseAlpha)
                );
                MatteUiRenderer.drawToggleNative(
                    context,
                    panelX + inspectorW - pad - togW,
                    ry + (rowH - togH) / 2,
                    togW, togH,
                    toggleAnim.getOrDefault(ts.id(), ts.getter().getAsBoolean() ? 1.0f : 0.0f),
                    baseAlpha
                );
                ry += rowH;
            } else if (item instanceof SliderSetting ss) {
                float val = ss.getter().get();
                float ratio = Easing.clamp01((val - ss.min()) / Math.max(0.0001f, ss.max() - ss.min()));
                String valStr = ss.valueFormatter().apply(val);

                SmoothFontRenderer.drawNative(
                    context, SmoothFontRenderer.Weight.REGULAR, SmoothFontRenderer.tr(ss.labelKey()),
                    panelX + pad, ry + Math.round(14 * dp),
                    18.5f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_SECONDARY, baseAlpha)
                );
                float valW = SmoothFontRenderer.measureWidthNative(SmoothFontRenderer.Weight.MONO, valStr, 17.0f * dp);
                SmoothFontRenderer.drawNative(
                    context, SmoothFontRenderer.Weight.MONO, valStr,
                    panelX + inspectorW - pad - valW, ry + Math.round(14 * dp),
                    17.0f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_PRIMARY, baseAlpha)
                );

                int trackX = panelX + pad;
                int trackW = inspectorW - pad * 2;
                int trackH = Math.max(4, Math.round(5 * dp));
                int trackY = ry + Math.round(33 * dp);
                int fillW = Math.round(trackW * ratio);
                int knobD = Math.max(12, Math.round(14 * dp));
                int knobX = trackX + fillW - knobD / 2;
                int knobY = trackY + (trackH - knobD) / 2;

                MatteUiRenderer.drawPanel(context, trackX, trackY, trackW, trackH, trackH / 2, MatteUiRenderer.SURFACE_ELEVATED, MatteUiRenderer.BORDER_SUBTLE, baseAlpha);
                if (fillW > 2) {
                    MatteUiRenderer.drawPanel(context, trackX, trackY, fillW, trackH, trackH / 2, accent, 0x00000000, baseAlpha);
                }
                MatteUiRenderer.drawPanel(context, knobX, knobY, knobD, knobD, knobD / 2, MatteUiRenderer.TEXT_PRIMARY, accent, baseAlpha);

                ry += sliderRowH;
            } else if (item instanceof ColorPaletteSetting) {
                SmoothFontRenderer.drawNative(
                    context, SmoothFontRenderer.Weight.SEMIBOLD, SmoothFontRenderer.tr("voidless.theme.presets"),
                    panelX + pad, ry + Math.round(10 * dp),
                    16.5f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_MUTED, baseAlpha)
                );
                ry += Math.round(24 * dp);

                int cols = 4;
                int swGap = Math.round(10 * dp);
                int availW = inspectorW - pad * 2;
                int swW = (availW - swGap * (cols - 1)) / cols;
                int swH = Math.round(38 * dp);
                int curRgb = ThemeFeature.getAccentRgb();
                for (int i = 0; i < ThemeFeature.PRESETS.length; i++) {
                    int col = i % cols;
                    int row = i / cols;
                    int sx = panelX + pad + col * (swW + swGap);
                    int sy = ry + row * (swH + swGap);
                    int preset = ThemeFeature.PRESETS[i];
                    boolean isSel = (preset & 0x00FFFFFF) == curRgb;
                    boolean swHov = my >= bodyTop && isInside(mx, my, sx, sy, swW, swH);
                    int swBorder = isSel ? MatteUiRenderer.TEXT_PRIMARY : (swHov ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE);
                    MatteUiRenderer.drawPanel(context, sx, sy, swW, swH, 8, preset, swBorder, baseAlpha);
                    if (isSel) {
                        int dot = Math.max(6, Math.round(7 * dp));
                        MatteUiRenderer.drawPanel(
                            context, sx + (swW - dot) / 2, sy + (swH - dot) / 2, dot, dot, dot / 2,
                            MatteUiRenderer.accentContrastText(), 0x00000000, baseAlpha
                        );
                    }
                }
                ry += Math.round(92 * dp) + Math.round(8 * dp);
            } else if (item instanceof TemplateListSetting) {
                SmoothFontRenderer.drawNative(
                    context, SmoothFontRenderer.Weight.SEMIBOLD, SmoothFontRenderer.tr("voidless.binds.groups"),
                    panelX + pad, ry + Math.round(10 * dp),
                    16.5f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_MUTED, baseAlpha)
                );
                ry += Math.round(24 * dp);

                List<BindTemplateFeature.Template> list = BindTemplateFeature.getTemplates();
                String activeName = BindTemplateFeature.getActiveTemplateName();
                int bw = inspectorW - pad * 2;
                for (BindTemplateFeature.Template t : list) {
                    boolean sel = t.name.equals(activeName);
                    boolean hov = my >= bodyTop && isInside(mx, my, panelX + pad, ry, bw, tplRowH);
                    MatteUiRenderer.drawPanel(
                        context, panelX + pad, ry, bw, tplRowH, 7,
                        hov ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
                        sel ? accent : MatteUiRenderer.BORDER_SUBTLE,
                        baseAlpha
                    );
                    SmoothFontRenderer.drawNative(
                        context,
                        sel ? SmoothFontRenderer.Weight.SEMIBOLD : SmoothFontRenderer.Weight.REGULAR,
                        t.name,
                        panelX + pad + Math.round(12 * dp), ry + tplRowH * 0.5f,
                        18.0f * dp,
                        Easing.withAlpha(sel ? accent : MatteUiRenderer.TEXT_PRIMARY, baseAlpha)
                    );
                    ry += tplRowH + Math.round(5 * dp);
                }
                ry += Math.round(6 * dp);
            } else if (item instanceof KeybindSetting ks) {
                boolean listening = (listeningKeybind == ks);
                KeyBinding kb = ks.keyBindingSupplier().get();
                String keyText = listening
                    ? SmoothFontRenderer.tr("voidless.binds.press_key")
                    : (kb != null ? BindTemplateFeature.formatKeyLabel(kb.getBoundKeyTranslationKey()) : "—");

                SmoothFontRenderer.drawNative(
                    context, SmoothFontRenderer.Weight.REGULAR, SmoothFontRenderer.tr(ks.labelKey()),
                    panelX + pad, ry + rowH * 0.5f,
                    18.5f * dp, Easing.withAlpha(MatteUiRenderer.TEXT_SECONDARY, baseAlpha)
                );

                int kbW = Math.round(108 * dp);
                int kbH = Math.round(28 * dp);
                int kbX = panelX + inspectorW - pad - kbW;
                int kbY = ry + (rowH - kbH) / 2;
                boolean kbHov = my >= bodyTop && isInside(mx, my, kbX, kbY, kbW, kbH);
                MatteUiRenderer.drawPanel(
                    context, kbX, kbY, kbW, kbH, 6,
                    listening ? Easing.withAlpha(accent, 0.16f) : (kbHov ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED),
                    listening ? accent : (kbHov ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE),
                    baseAlpha
                );
                SmoothFontRenderer.drawNativeCentered(
                    context, SmoothFontRenderer.Weight.MONO, keyText,
                    kbX + kbW * 0.5f, kbY + kbH * 0.5f,
                    15.5f * dp, Easing.withAlpha(listening ? accent : MatteUiRenderer.TEXT_PRIMARY, baseAlpha)
                );
                ry += rowH;
            } else if (item instanceof ActionSetting as) {
                int bx = panelX + pad;
                int bw = inspectorW - pad * 2;
                int bh = Math.round(36 * dp);
                int by = ry + (actionRowH - bh) / 2;
                boolean hov = my >= bodyTop && isInside(mx, my, bx, by, bw, bh);
                int fill = as.accent()
                    ? (hov ? MatteUiRenderer.accentHover() : accent)
                    : (hov ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED);
                int border = as.accent() ? 0x00000000 : (hov ? MatteUiRenderer.BORDER_STRONG : MatteUiRenderer.BORDER_SUBTLE);
                int txtCol = as.accent() ? MatteUiRenderer.accentContrastText() : MatteUiRenderer.TEXT_PRIMARY;
                MatteUiRenderer.drawPanel(context, bx, by, bw, bh, 7, fill, border, baseAlpha);
                SmoothFontRenderer.drawNativeCentered(
                    context, SmoothFontRenderer.Weight.SEMIBOLD, SmoothFontRenderer.tr(as.labelKey()),
                    bx + bw * 0.5f, by + bh * 0.5f,
                    18.0f * dp, Easing.withAlpha(txtCol, baseAlpha)
                );
                ry += actionRowH;
            }
        }

        // Minimal scrollbar inside inspector when scrollable
        if (maxInspectorScroll > 1.0f) {
            int sbW = Math.max(3, Math.round(4 * dp));
            int sbX = panelX + inspectorW - Math.round(6 * dp) - sbW;
            int trackH = bodyH - Math.round(16 * dp);
            int thumbH = Math.max(Math.round(28 * dp), Math.round(trackH * (bodyH / (float) contentH)));
            int thumbY = bodyTop + Math.round(8 * dp) + Math.round((trackH - thumbH) * (inspectorScroll / maxInspectorScroll));
            MatteUiRenderer.drawPanel(context, sbX, thumbY, sbW, thumbH, sbW / 2, MatteUiRenderer.BORDER_STRONG, 0x00000000, baseAlpha);
        }

        context.disableScissor();
    }

    private void renderEmptyContent(DrawContext context, float alpha) {
        String empty = SmoothFontRenderer.tr(
            searchQuery.isEmpty() ? "voidless.ui.empty_modules" : "voidless.ui.no_results"
        );
        SmoothFontRenderer.drawNativeCentered(
            context, SmoothFontRenderer.Weight.REGULAR, empty,
            mainX + mainW * 0.5f,
            mainY + mainH * 0.5f,
            21.0f * dp,
            Easing.withAlpha(MatteUiRenderer.TEXT_MUTED, alpha)
        );
    }

    private void renderProfileDropdown(DrawContext context, int mx, int my, float alpha) {
        int optH = Math.round(38 * dp);
        int menuY = profY + profH + 6;
        int menuH = PROFILES.size() * optH + 8;
        MatteUiRenderer.drawPanel(
            context, profX, menuY, profW, menuH, 8,
            MatteUiRenderer.SURFACE_BASE, MatteUiRenderer.BORDER_STRONG, alpha
        );
        for (int i = 0; i < PROFILES.size(); i++) {
            String prof = PROFILES.get(i);
            int oy = menuY + 4 + i * optH;
            boolean sel = prof.equals(VoidlessConfig.getActiveProfile());
            boolean hov = isInside(mx, my, profX + 4, oy, profW - 8, optH);
            if (hov || sel) {
                MatteUiRenderer.drawPanel(
                    context, profX + 4, oy, profW - 8, optH, 6,
                    hov ? MatteUiRenderer.SURFACE_HOVER : MatteUiRenderer.SURFACE_ELEVATED,
                    0x00000000, alpha
                );
            }
            SmoothFontRenderer.drawNative(
                context,
                sel ? SmoothFontRenderer.Weight.SEMIBOLD : SmoothFontRenderer.Weight.REGULAR,
                prof,
                profX + 14, oy + optH * 0.5f, 19.0f * dp,
                Easing.withAlpha(sel ? MatteUiRenderer.accent() : MatteUiRenderer.TEXT_PRIMARY, alpha)
            );
        }
    }

    private void stepToggle(String key, boolean enabled, float dt) {
        float target = enabled ? 1.0f : 0.0f;
        float cur = toggleAnim.getOrDefault(key, target);
        if (cur != target) {
            float delta = dt * TOGGLE_SPEED;
            cur = cur < target ? Math.min(target, cur + delta) : Math.max(target, cur - delta);
            toggleAnim.put(key, cur);
        }
    }

    private void applySliderFromMouse(SliderSetting ss, double mx, int trackX, int trackW) {
        float t = Easing.clamp01((float) ((mx - trackX) / Math.max(1.0, trackW)));
        float raw = ss.min() + t * (ss.max() - ss.min());
        float snapped = Math.round(raw / ss.step()) * ss.step();
        ss.setter().accept(Math.max(ss.min(), Math.min(ss.max(), snapped)));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        computeNativeLayout();
        double mx = click.x() * guiScale;
        double my = click.y() * guiScale;
        int btn = click.button();

        if (listeningKeybind != null) {
            applyInspectorKeybind(listeningKeybind, InputUtil.Type.MOUSE.createFromCode(btn));
            listeningKeybind = null;
            playClick();
            return true;
        }

        if (profileMenuOpen) {
            int optH = Math.round(38 * dp);
            int menuY = profY + profH + 6;
            if (btn == 0 && isInside(mx, my, profX, menuY, profW, PROFILES.size() * optH + 8)) {
                int idx = Math.max(0, Math.min(PROFILES.size() - 1, (int) ((my - (menuY + 4)) / optH)));
                VoidlessConfig.setActiveProfile(PROFILES.get(idx));
                playClick();
            }
            profileMenuOpen = false;
            return true;
        }

        if (btn == 0 && isInside(mx, my, closeX, closeY, closeSize, closeSize)) {
            playClick();
            close();
            return true;
        }
        if (btn == 0 && isInside(mx, my, profX, profY, profW, profH)) {
            profileMenuOpen = true;
            searchFocused = false;
            playClick();
            return true;
        }
        if (btn == 0 && isInside(mx, my, searchX, searchY, searchW, searchH)) {
            if (!searchQuery.isEmpty() && mx >= searchX + searchW - 32) {
                searchQuery = "";
                playClick();
            }
            searchFocused = true;
            return true;
        }
        searchFocused = false;

        // Bottom "Edit HUD" button -> opens interactive drag-and-drop HUD Editor
        if (btn == 0 && isInside(mx, my, editHudX, editHudY, editHudW, editHudH)) {
            playClick();
            if (this.client != null) {
                this.client.setScreen(new HudEditorScreen(this));
            }
            return true;
        }

        // Sidebar categories
        SidebarCategory[] cats = SidebarCategory.values();
        int itemH = Math.round(44 * dp);
        int itemGap = Math.round(6 * dp);
        int startY = mainY + Math.round(18 * dp);
        int ix = winX + Math.round(14 * dp);
        int iw = sideW - Math.round(28 * dp);
        for (int i = 0; i < cats.length; i++) {
            int iy = startY + i * (itemH + itemGap);
            if (btn == 0 && isInside(mx, my, ix, iy, iw, itemH)) {
                if (activeCategory != cats[i]) {
                    activeCategory = cats[i];
                    searchQuery = "";
                    inspectorOpen = false;
                    activeSlider = null;
                    inspectorScroll = 0.0f;
                    gridScroll = 0.0f;
                    playClick();
                }
                return true;
            }
        }

        // Slide-Over Inspector click handling
        if (inspectorOpen && inspectedModule != null) {
            int panelX = mainX + mainW - inspectorW;
            if (btn == 0 && isInside(mx, my, panelX, mainY, inspectorW, mainH)) {
                return handleInspectorClick(inspectedModule, mx, my, panelX);
            } else if (isInside(mx, my, mainX, mainY, mainW - inspectorW, mainH)) {
                inspectorOpen = false;
                activeSlider = null;
                VoidlessConfig.save();
                return true;
            }
        }

        // 3-Column Module Cards click handling
        if (isInside(mx, my, mainX + 1, mainY + 1, mainW - 2, mainH - 2)) {
            List<ModuleCard> visible = getVisibleModules();
            for (int i = 0; i < visible.size(); i++) {
                ModuleCard mod = visible.get(i);
                int col = i % 3;
                int row = i / 3;
                int x = mainX + gridPad + col * (cardW + gridGap);
                int y = Math.round(mainY + gridPad + row * (cardH + gridGap) - gridScroll);
                if (isInside(mx, my, x, y, cardW, cardH)) {
                    int gx = x + cardW - Math.round(12 * dp) - gearSize;
                    int gy = y + Math.round(12 * dp);
                    if (!mod.toggleable() || btn == 1 || isInside(mx, my, gx, gy, gearSize, gearSize)) {
                        inspectedModule = mod;
                        inspectorOpen = true;
                        inspectorScroll = 0.0f;
                        playClick();
                        return true;
                    }
                    if (btn == 0) {
                        mod.enabledSetter().accept(!mod.enabledGetter().getAsBoolean());
                        VoidlessConfig.save();
                        playClick();
                        return true;
                    }
                }
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (activeSlider != null) {
            activeSlider = null;
            VoidlessConfig.save();
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (inspectorOpen && inspectedModule != null && maxInspectorScroll > 0.0f) {
            inspectorScroll = Math.max(0.0f, Math.min(maxInspectorScroll, inspectorScroll - (float) verticalAmount * Math.round(34 * dp)));
            return true;
        }
        if (!inspectorOpen && maxGridScroll > 0.0f) {
            gridScroll = Math.max(0.0f, Math.min(maxGridScroll, gridScroll - (float) verticalAmount * Math.round(38 * dp)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private boolean handleInspectorClick(ModuleCard mod, double mx, double my, int panelX) {
        int pad = Math.round(18 * dp);
        int headerH = Math.round(50 * dp);
        int icSize = Math.round(28 * dp);
        int icX = panelX + inspectorW - pad - icSize;
        int icY = mainY + 1 + (headerH - icSize) / 2;

        if (isInside(mx, my, icX, icY, icSize, icSize)) {
            inspectorOpen = false;
            activeSlider = null;
            listeningKeybind = null;
            VoidlessConfig.save();
            playClick();
            return true;
        }

        int bodyTop = mainY + 1 + headerH + 1;
        if (my < bodyTop) {
            return true;
        }

        int rowH = Math.round(38 * dp);
        int sliderRowH = Math.round(50 * dp);
        int actionRowH = Math.round(44 * dp);
        int tplRowH = Math.round(36 * dp);
        int ry = Math.round(bodyTop + Math.round(8 * dp) - inspectorScroll);

        // Master enable row
        if (mod.toggleable()) {
            if (isInside(mx, my, panelX + pad - 6, ry, inspectorW - pad * 2 + 12, rowH)) {
                mod.enabledSetter().accept(!mod.enabledGetter().getAsBoolean());
                VoidlessConfig.save();
                playClick();
                return true;
            }
            ry += rowH + Math.round(6 * dp);
        }

        // Module setting rows
        for (SettingItem item : mod.settings()) {
            if (!isSettingVisible(mod, item)) {
                continue;
            }
            if (item instanceof ToggleSetting ts) {
                if (isInside(mx, my, panelX + pad - 6, ry, inspectorW - pad * 2 + 12, rowH)) {
                    ts.setter().accept(!ts.getter().getAsBoolean());
                    VoidlessConfig.save();
                    playClick();
                    return true;
                }
                ry += rowH;
            } else if (item instanceof SliderSetting ss) {
                if (isInside(mx, my, panelX + pad - 6, ry, inspectorW - pad * 2 + 12, sliderRowH)) {
                    activeSlider = ss;
                    activeSliderTrackX = panelX + pad;
                    activeSliderTrackW = inspectorW - pad * 2;
                    applySliderFromMouse(ss, mx, activeSliderTrackX, activeSliderTrackW);
                    return true;
                }
                ry += sliderRowH;
            } else if (item instanceof ColorPaletteSetting) {
                ry += Math.round(24 * dp);
                int cols = 4;
                int swGap = Math.round(10 * dp);
                int availW = inspectorW - pad * 2;
                int swW = (availW - swGap * (cols - 1)) / cols;
                int swH = Math.round(38 * dp);
                for (int i = 0; i < ThemeFeature.PRESETS.length; i++) {
                    int col = i % cols;
                    int row = i / cols;
                    int sx = panelX + pad + col * (swW + swGap);
                    int sy = ry + row * (swH + swGap);
                    if (isInside(mx, my, sx, sy, swW, swH)) {
                        ThemeFeature.selectPreset(ThemeFeature.PRESETS[i]);
                        playClick();
                        return true;
                    }
                }
                ry += Math.round(92 * dp) + Math.round(8 * dp);
            } else if (item instanceof TemplateListSetting) {
                ry += Math.round(24 * dp);
                int bw = inspectorW - pad * 2;
                for (BindTemplateFeature.Template t : BindTemplateFeature.getTemplates()) {
                    if (isInside(mx, my, panelX + pad, ry, bw, tplRowH)) {
                        BindTemplateFeature.selectAndApplyTemplate(t.name);
                        playClick();
                        return true;
                    }
                    ry += tplRowH + Math.round(5 * dp);
                }
                ry += Math.round(6 * dp);
            } else if (item instanceof KeybindSetting ks) {
                if (isInside(mx, my, panelX + pad - 6, ry, inspectorW - pad * 2 + 12, rowH)) {
                    listeningKeybind = ks;
                    playClick();
                    return true;
                }
                ry += rowH;
            } else if (item instanceof ActionSetting as) {
                int bx = panelX + pad;
                int bw = inspectorW - pad * 2;
                int bh = Math.round(36 * dp);
                int by = ry + (actionRowH - bh) / 2;
                if (isInside(mx, my, bx, by, bw, bh)) {
                    as.action().run();
                    playClick();
                    return true;
                }
                ry += actionRowH;
            }
        }
        return true;
    }

    private void applyInspectorKeybind(KeybindSetting ks, InputUtil.Key key) {
        KeyBinding kb = ks.keyBindingSupplier().get();
        if (kb != null) {
            kb.setBoundKey(key);
            KeyBinding.updateKeysByCode();
            if (this.client != null && this.client.options != null) {
                this.client.options.write();
            }
            BindTemplateFeature.setBindInTemplate(
                BindTemplateFeature.getActiveTemplateName(),
                kb.getId(),
                key.getTranslationKey()
            );
        }
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (listeningKeybind != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                listeningKeybind = null;
                return true;
            }
            InputUtil.Key bound = (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE)
                ? InputUtil.UNKNOWN_KEY
                : InputUtil.Type.KEYSYM.createFromCode(key);
            applyInspectorKeybind(listeningKeybind, bound);
            listeningKeybind = null;
            playClick();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (profileMenuOpen) {
                profileMenuOpen = false;
                return true;
            }
            if (inspectorOpen) {
                inspectorOpen = false;
                activeSlider = null;
                VoidlessConfig.save();
                return true;
            }
            close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT && !searchFocused) {
            close();
            return true;
        }
        if (!inspectorOpen && key == GLFW.GLFW_KEY_BACKSPACE && !searchQuery.isEmpty()) {
            searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!profileMenuOpen && !inspectorOpen) {
            int cp = input.codepoint();
            if (!Character.isISOControl(cp) && searchQuery.length() < 28) {
                searchFocused = true;
                searchQuery += input.asString();
                return true;
            }
        }
        return super.charTyped(input);
    }

    @Override
    public void close() {
        VoidlessConfig.save();
        super.close();
    }

    private void playClick() {
        if (this.client != null) {
            this.client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1.15f));
        }
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
