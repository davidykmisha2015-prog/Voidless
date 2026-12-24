package com.voidless.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.voidless.VoidlessClient;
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
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight persistent client configuration stored at config/voidless.json.
 */
public final class VoidlessConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("voidless.json");

    private static Data data = new Data();

    private static final class Data {
        boolean helloCompleted = false;
        boolean showHelloOnLaunch = true;
        String activeProfile = "Default";

        // Modern UI (Visuals)
        boolean modernUiEnabled = true;
        boolean modernHotbar = true;
        boolean modernHealth = true;
        boolean modernHunger = true;
        boolean modernShowValues = true;

        // FPS HUD
        boolean fpsEnabled = true;
        boolean fpsShowBackground = true;
        boolean fpsShowLabel = true;
        boolean fpsShowIndicator = true;
        boolean fpsModernFont = false;
        float fpsBackgroundOpacity = FpsHudFeature.DEFAULT_OPACITY;
        float fpsScale = 1.0f;
        float fpsPosX = FpsHudFeature.DEFAULT_X;
        float fpsPosY = FpsHudFeature.DEFAULT_Y;

        // Armor HUD
        boolean armorEnabled = true;
        boolean armorShowBackground = true;
        boolean armorShowDurability = true;
        boolean armorShowPercent = false;
        boolean armorShowMainHand = false;
        boolean armorVerticalLayout = true;
        boolean armorModernFont = false;
        float armorBackgroundOpacity = ArmorHudFeature.DEFAULT_OPACITY;
        float armorScale = 1.0f;
        float armorPosX = ArmorHudFeature.DEFAULT_X;
        float armorPosY = ArmorHudFeature.DEFAULT_Y;

        // ViewModel (Visuals)
        boolean viewModelEnabled = false;
        float viewMainX = 0.0f;
        float viewMainY = -0.06f;
        float viewMainZ = 0.0f;
        float viewMainScale = 0.90f;
        float viewMainRotX = 0.0f;
        float viewMainRotY = 0.0f;
        float viewMainRotZ = 0.0f;
        boolean viewMirrorOffhand = true;
        float viewOffX = 0.0f;
        float viewOffY = -0.06f;
        float viewOffZ = 0.0f;
        float viewOffScale = 0.90f;

        // BindTemplate (Settings)
        String activeBindTemplate = "Default";
        List<BindTemplateFeature.Template> bindTemplates = new ArrayList<>();

        // Render / Clean HUD (Visuals)
        boolean renderEnabled = true;
        boolean renderHideScoreboard = false;
        boolean renderHideBossBar = false;
        boolean renderHideFire = false;
        boolean renderHidePumpkin = false;
        boolean renderHidePortal = false;
        boolean renderHideStatusEffects = false;
        boolean renderHideVignette = false;
        boolean renderNoHurtShake = false;
        boolean renderHideCrosshair = false;

        // CPS HUD
        boolean cpsEnabled = true;
        boolean cpsShowBackground = true;
        boolean cpsShowLabel = true;
        boolean cpsShowRightClick = true;
        boolean cpsModernFont = false;
        float cpsBackgroundOpacity = CpsHudFeature.DEFAULT_OPACITY;
        float cpsScale = 1.0f;
        float cpsPosX = CpsHudFeature.DEFAULT_X;
        float cpsPosY = CpsHudFeature.DEFAULT_Y;

        // Ping HUD
        boolean pingEnabled = true;
        boolean pingShowBackground = true;
        boolean pingShowLabel = true;
        boolean pingShowIndicator = false;
        boolean pingModernFont = false;
        float pingBackgroundOpacity = PingHudFeature.DEFAULT_OPACITY;
        float pingScale = 1.0f;
        float pingPosX = PingHudFeature.DEFAULT_X;
        float pingPosY = PingHudFeature.DEFAULT_Y;

        // Mark (PvE)
        boolean markEnabled = true;
        boolean markShowDistance = true;
        boolean markShowBeam = true;
        boolean markShowOffscreenArrow = true;
        float markMaxRange = 128.0f;
        float markDurationSeconds = 30.0f;

        // Global UI Accent Theme (Settings)
        int themeAccentColor = ThemeFeature.DEFAULT_ACCENT;

        // BindMark (Hotbar key labels)
        boolean bindMarkEnabled = true;
        boolean bindMarkShowOffhand = true;
        boolean bindMarkOnlyCustom = false;
        boolean bindMarkHighlightSelected = true;
        boolean bindMarkModernFont = false;

        // Keystrokes (HUD)
        boolean keystrokesEnabled = true;
        boolean keystrokesShowMouse = true;
        boolean keystrokesShowCps = true;
        boolean keystrokesShowSpace = true;
        boolean keystrokesModernFont = false;
        float keystrokesBackgroundOpacity = KeystrokesFeature.DEFAULT_OPACITY;
        float keystrokesScale = 1.0f;
        float keystrokesPosX = KeystrokesFeature.DEFAULT_X;
        float keystrokesPosY = KeystrokesFeature.DEFAULT_Y;

        // PotionHUD (HUD)
        boolean potionEnabled = true;
        boolean potionShowBackground = true;
        boolean potionShowName = true;
        boolean potionHideVanilla = true;
        boolean potionModernFont = false;
        float potionBackgroundOpacity = PotionHudFeature.DEFAULT_OPACITY;
        float potionScale = 1.0f;
        float potionPosX = PotionHudFeature.DEFAULT_X;
        float potionPosY = PotionHudFeature.DEFAULT_Y;
    }

    private VoidlessConfig() {}

    public static void load() {
        if (!Files.exists(CONFIG_PATH)) {
            data = new Data();
            applyToFeatures();
            return;
        }
        try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
            Data loaded = GSON.fromJson(reader, Data.class);
            if (loaded != null) {
                data = loaded;
                if (data.activeProfile == null || data.activeProfile.isBlank()) {
                    data.activeProfile = "Default";
                }
                if (data.fpsScale <= 0.0f) {
                    data.fpsScale = 1.0f;
                }
                if (data.armorScale <= 0.0f) {
                    data.armorScale = 1.0f;
                }
                if (data.viewMainScale <= 0.0f) {
                    data.viewMainScale = 0.90f;
                }
                if (data.viewOffScale <= 0.0f) {
                    data.viewOffScale = 0.90f;
                }
                if (data.fpsBackgroundOpacity < 0.0f || data.fpsBackgroundOpacity > 1.0f) {
                    data.fpsBackgroundOpacity = FpsHudFeature.DEFAULT_OPACITY;
                }
                if (data.armorBackgroundOpacity < 0.0f || data.armorBackgroundOpacity > 1.0f) {
                    data.armorBackgroundOpacity = ArmorHudFeature.DEFAULT_OPACITY;
                }
                if (data.cpsScale <= 0.0f) {
                    data.cpsScale = 1.0f;
                }
                if (data.pingScale <= 0.0f) {
                    data.pingScale = 1.0f;
                }
                if (data.cpsBackgroundOpacity < 0.0f || data.cpsBackgroundOpacity > 1.0f) {
                    data.cpsBackgroundOpacity = CpsHudFeature.DEFAULT_OPACITY;
                }
                if (data.pingBackgroundOpacity < 0.0f || data.pingBackgroundOpacity > 1.0f) {
                    data.pingBackgroundOpacity = PingHudFeature.DEFAULT_OPACITY;
                }
                if (data.markMaxRange < MarkFeature.MIN_RANGE) {
                    data.markMaxRange = 128.0f;
                }
                if ((data.themeAccentColor & 0x00FFFFFF) == 0) {
                    data.themeAccentColor = ThemeFeature.DEFAULT_ACCENT;
                }
                if (data.keystrokesScale <= 0.0f) {
                    data.keystrokesScale = 1.0f;
                }
                if (data.keystrokesBackgroundOpacity < 0.0f || data.keystrokesBackgroundOpacity > 1.0f) {
                    data.keystrokesBackgroundOpacity = KeystrokesFeature.DEFAULT_OPACITY;
                }
                if (data.potionScale <= 0.0f) {
                    data.potionScale = 1.0f;
                }
                if (data.potionBackgroundOpacity < 0.0f || data.potionBackgroundOpacity > 1.0f) {
                    data.potionBackgroundOpacity = PotionHudFeature.DEFAULT_OPACITY;
                }
            }
        } catch (Exception e) {
            VoidlessClient.LOGGER.warn("Failed to read voidless config, using defaults", e);
            data = new Data();
        }
        applyToFeatures();
    }

    private static void applyToFeatures() {
        ModernUiFeature.setEnabled(data.modernUiEnabled);
        ModernUiFeature.setModernHotbar(data.modernHotbar);
        ModernUiFeature.setModernHealth(data.modernHealth);
        ModernUiFeature.setModernHunger(data.modernHunger);
        ModernUiFeature.setShowValues(data.modernShowValues);

        FpsHudFeature.setEnabled(data.fpsEnabled);
        FpsHudFeature.setShowBackground(data.fpsShowBackground);
        FpsHudFeature.setShowLabel(data.fpsShowLabel);
        FpsHudFeature.setShowIndicator(data.fpsShowIndicator);
        FpsHudFeature.setModernFont(data.fpsModernFont);
        FpsHudFeature.setBackgroundOpacity(data.fpsBackgroundOpacity);
        FpsHudFeature.setScale(data.fpsScale);
        FpsHudFeature.setPosX(data.fpsPosX);
        FpsHudFeature.setPosY(data.fpsPosY);

        ArmorHudFeature.setEnabled(data.armorEnabled);
        ArmorHudFeature.setShowBackground(data.armorShowBackground);
        ArmorHudFeature.setShowDurability(data.armorShowDurability);
        ArmorHudFeature.setShowPercent(data.armorShowPercent);
        ArmorHudFeature.setShowMainHand(data.armorShowMainHand);
        ArmorHudFeature.setVerticalLayout(data.armorVerticalLayout);
        ArmorHudFeature.setModernFont(data.armorModernFont);
        ArmorHudFeature.setBackgroundOpacity(data.armorBackgroundOpacity);
        ArmorHudFeature.setScale(data.armorScale);
        ArmorHudFeature.setPosX(data.armorPosX);
        ArmorHudFeature.setPosY(data.armorPosY);

        ViewModelFeature.setEnabled(data.viewModelEnabled);
        ViewModelFeature.setMainX(data.viewMainX);
        ViewModelFeature.setMainY(data.viewMainY);
        ViewModelFeature.setMainZ(data.viewMainZ);
        ViewModelFeature.setMainScale(data.viewMainScale);
        ViewModelFeature.setMainRotX(data.viewMainRotX);
        ViewModelFeature.setMainRotY(data.viewMainRotY);
        ViewModelFeature.setMainRotZ(data.viewMainRotZ);
        ViewModelFeature.setMirrorOffhand(data.viewMirrorOffhand);
        ViewModelFeature.setOffX(data.viewOffX);
        ViewModelFeature.setOffY(data.viewOffY);
        ViewModelFeature.setOffZ(data.viewOffZ);
        ViewModelFeature.setOffScale(data.viewOffScale);

        BindTemplateFeature.loadFromConfig(data.bindTemplates, data.activeBindTemplate);

        RenderFeature.setEnabled(data.renderEnabled);
        RenderFeature.setHideScoreboard(data.renderHideScoreboard);
        RenderFeature.setHideBossBar(data.renderHideBossBar);
        RenderFeature.setHideFire(data.renderHideFire);
        RenderFeature.setHidePumpkin(data.renderHidePumpkin);
        RenderFeature.setHidePortal(data.renderHidePortal);
        RenderFeature.setHideStatusEffects(data.renderHideStatusEffects);
        RenderFeature.setHideVignette(data.renderHideVignette);
        RenderFeature.setNoHurtShake(data.renderNoHurtShake);
        RenderFeature.setHideCrosshair(data.renderHideCrosshair);

        CpsHudFeature.setEnabled(data.cpsEnabled);
        CpsHudFeature.setShowBackground(data.cpsShowBackground);
        CpsHudFeature.setShowLabel(data.cpsShowLabel);
        CpsHudFeature.setShowRightClick(data.cpsShowRightClick);
        CpsHudFeature.setModernFont(data.cpsModernFont);
        CpsHudFeature.setBackgroundOpacity(data.cpsBackgroundOpacity);
        CpsHudFeature.setScale(data.cpsScale);
        CpsHudFeature.setPosX(data.cpsPosX);
        CpsHudFeature.setPosY(data.cpsPosY);

        PingHudFeature.setEnabled(data.pingEnabled);
        PingHudFeature.setShowBackground(data.pingShowBackground);
        PingHudFeature.setShowLabel(data.pingShowLabel);
        PingHudFeature.setShowIndicator(data.pingShowIndicator);
        PingHudFeature.setModernFont(data.pingModernFont);
        PingHudFeature.setBackgroundOpacity(data.pingBackgroundOpacity);
        PingHudFeature.setScale(data.pingScale);
        PingHudFeature.setPosX(data.pingPosX);
        PingHudFeature.setPosY(data.pingPosY);

        MarkFeature.setEnabled(data.markEnabled);
        MarkFeature.setShowDistance(data.markShowDistance);
        MarkFeature.setShowBeam(data.markShowBeam);
        MarkFeature.setShowOffscreenArrow(data.markShowOffscreenArrow);
        MarkFeature.setMaxRange(data.markMaxRange);
        MarkFeature.setDurationSeconds(data.markDurationSeconds);

        ThemeFeature.setAccentColor(data.themeAccentColor);

        BindMarkFeature.setEnabled(data.bindMarkEnabled);
        BindMarkFeature.setShowOffhand(data.bindMarkShowOffhand);
        BindMarkFeature.setOnlyCustomBinds(data.bindMarkOnlyCustom);
        BindMarkFeature.setHighlightSelected(data.bindMarkHighlightSelected);
        BindMarkFeature.setModernFont(data.bindMarkModernFont);

        KeystrokesFeature.setEnabled(data.keystrokesEnabled);
        KeystrokesFeature.setShowMouse(data.keystrokesShowMouse);
        KeystrokesFeature.setShowCps(data.keystrokesShowCps);
        KeystrokesFeature.setShowSpace(data.keystrokesShowSpace);
        KeystrokesFeature.setModernFont(data.keystrokesModernFont);
        KeystrokesFeature.setBackgroundOpacity(data.keystrokesBackgroundOpacity);
        KeystrokesFeature.setScale(data.keystrokesScale);
        KeystrokesFeature.setPosX(data.keystrokesPosX);
        KeystrokesFeature.setPosY(data.keystrokesPosY);

        PotionHudFeature.setEnabled(data.potionEnabled);
        PotionHudFeature.setShowBackground(data.potionShowBackground);
        PotionHudFeature.setShowName(data.potionShowName);
        PotionHudFeature.setHideVanillaIcons(data.potionHideVanilla);
        PotionHudFeature.setModernFont(data.potionModernFont);
        PotionHudFeature.setBackgroundOpacity(data.potionBackgroundOpacity);
        PotionHudFeature.setScale(data.potionScale);
        PotionHudFeature.setPosX(data.potionPosX);
        PotionHudFeature.setPosY(data.potionPosY);
    }

    public static void save() {
        data.modernUiEnabled = ModernUiFeature.isEnabled();
        data.modernHotbar = ModernUiFeature.isModernHotbar();
        data.modernHealth = ModernUiFeature.isModernHealth();
        data.modernHunger = ModernUiFeature.isModernHunger();
        data.modernShowValues = ModernUiFeature.isShowValues();

        data.fpsEnabled = FpsHudFeature.isEnabled();
        data.fpsShowBackground = FpsHudFeature.isShowBackground();
        data.fpsShowLabel = FpsHudFeature.isShowLabel();
        data.fpsShowIndicator = FpsHudFeature.isShowIndicator();
        data.fpsModernFont = FpsHudFeature.isModernFont();
        data.fpsBackgroundOpacity = FpsHudFeature.getBackgroundOpacity();
        data.fpsScale = FpsHudFeature.getScale();
        data.fpsPosX = FpsHudFeature.getPosX();
        data.fpsPosY = FpsHudFeature.getPosY();

        data.armorEnabled = ArmorHudFeature.isEnabled();
        data.armorShowBackground = ArmorHudFeature.isShowBackground();
        data.armorShowDurability = ArmorHudFeature.isShowDurability();
        data.armorShowPercent = ArmorHudFeature.isShowPercent();
        data.armorShowMainHand = ArmorHudFeature.isShowMainHand();
        data.armorVerticalLayout = ArmorHudFeature.isVerticalLayout();
        data.armorModernFont = ArmorHudFeature.isModernFont();
        data.armorBackgroundOpacity = ArmorHudFeature.getBackgroundOpacity();
        data.armorScale = ArmorHudFeature.getScale();
        data.armorPosX = ArmorHudFeature.getPosX();
        data.armorPosY = ArmorHudFeature.getPosY();

        data.viewModelEnabled = ViewModelFeature.isEnabled();
        data.viewMainX = ViewModelFeature.getMainX();
        data.viewMainY = ViewModelFeature.getMainY();
        data.viewMainZ = ViewModelFeature.getMainZ();
        data.viewMainScale = ViewModelFeature.getMainScale();
        data.viewMainRotX = ViewModelFeature.getMainRotX();
        data.viewMainRotY = ViewModelFeature.getMainRotY();
        data.viewMainRotZ = ViewModelFeature.getMainRotZ();
        data.viewMirrorOffhand = ViewModelFeature.isMirrorOffhand();
        data.viewOffX = ViewModelFeature.getOffX();
        data.viewOffY = ViewModelFeature.getOffY();
        data.viewOffZ = ViewModelFeature.getOffZ();
        data.viewOffScale = ViewModelFeature.getOffScale();

        data.activeBindTemplate = BindTemplateFeature.getActiveTemplateName();
        data.bindTemplates = BindTemplateFeature.exportForConfig();

        data.renderEnabled = RenderFeature.isEnabled();
        data.renderHideScoreboard = RenderFeature.isHideScoreboard();
        data.renderHideBossBar = RenderFeature.isHideBossBar();
        data.renderHideFire = RenderFeature.isHideFire();
        data.renderHidePumpkin = RenderFeature.isHidePumpkin();
        data.renderHidePortal = RenderFeature.isHidePortal();
        data.renderHideStatusEffects = RenderFeature.isHideStatusEffects();
        data.renderHideVignette = RenderFeature.isHideVignette();
        data.renderNoHurtShake = RenderFeature.isNoHurtShake();
        data.renderHideCrosshair = RenderFeature.isHideCrosshair();

        data.cpsEnabled = CpsHudFeature.isEnabled();
        data.cpsShowBackground = CpsHudFeature.isShowBackground();
        data.cpsShowLabel = CpsHudFeature.isShowLabel();
        data.cpsShowRightClick = CpsHudFeature.isShowRightClick();
        data.cpsModernFont = CpsHudFeature.isModernFont();
        data.cpsBackgroundOpacity = CpsHudFeature.getBackgroundOpacity();
        data.cpsScale = CpsHudFeature.getScale();
        data.cpsPosX = CpsHudFeature.getPosX();
        data.cpsPosY = CpsHudFeature.getPosY();

        data.pingEnabled = PingHudFeature.isEnabled();
        data.pingShowBackground = PingHudFeature.isShowBackground();
        data.pingShowLabel = PingHudFeature.isShowLabel();
        data.pingShowIndicator = PingHudFeature.isShowIndicator();
        data.pingModernFont = PingHudFeature.isModernFont();
        data.pingBackgroundOpacity = PingHudFeature.getBackgroundOpacity();
        data.pingScale = PingHudFeature.getScale();
        data.pingPosX = PingHudFeature.getPosX();
        data.pingPosY = PingHudFeature.getPosY();

        data.markEnabled = MarkFeature.isEnabled();
        data.markShowDistance = MarkFeature.isShowDistance();
        data.markShowBeam = MarkFeature.isShowBeam();
        data.markShowOffscreenArrow = MarkFeature.isShowOffscreenArrow();
        data.markMaxRange = MarkFeature.getMaxRange();
        data.markDurationSeconds = MarkFeature.getDurationSeconds();

        data.themeAccentColor = ThemeFeature.getAccentColor();

        data.bindMarkEnabled = BindMarkFeature.isEnabled();
        data.bindMarkShowOffhand = BindMarkFeature.isShowOffhand();
        data.bindMarkOnlyCustom = BindMarkFeature.isOnlyCustomBinds();
        data.bindMarkHighlightSelected = BindMarkFeature.isHighlightSelected();
        data.bindMarkModernFont = BindMarkFeature.isModernFont();

        data.keystrokesEnabled = KeystrokesFeature.isEnabled();
        data.keystrokesShowMouse = KeystrokesFeature.isShowMouse();
        data.keystrokesShowCps = KeystrokesFeature.isShowCps();
        data.keystrokesShowSpace = KeystrokesFeature.isShowSpace();
        data.keystrokesModernFont = KeystrokesFeature.isModernFont();
        data.keystrokesBackgroundOpacity = KeystrokesFeature.getBackgroundOpacity();
        data.keystrokesScale = KeystrokesFeature.getScale();
        data.keystrokesPosX = KeystrokesFeature.getPosX();
        data.keystrokesPosY = KeystrokesFeature.getPosY();

        data.potionEnabled = PotionHudFeature.isEnabled();
        data.potionShowBackground = PotionHudFeature.isShowBackground();
        data.potionShowName = PotionHudFeature.isShowName();
        data.potionHideVanilla = PotionHudFeature.isHideVanillaIcons();
        data.potionModernFont = PotionHudFeature.isModernFont();
        data.potionBackgroundOpacity = PotionHudFeature.getBackgroundOpacity();
        data.potionScale = PotionHudFeature.getScale();
        data.potionPosX = PotionHudFeature.getPosX();
        data.potionPosY = PotionHudFeature.getPosY();

        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(data, writer);
            }
        } catch (IOException e) {
            VoidlessClient.LOGGER.warn("Failed to save voidless config", e);
        }
    }

    public static boolean isHelloCompleted() {
        return data.helloCompleted;
    }

    public static boolean isShowHelloOnLaunch() {
        return data.showHelloOnLaunch;
    }

    public static void setShowHelloOnLaunch(boolean value) {
        data.showHelloOnLaunch = value;
    }

    public static void markHelloCompleted() {
        if (!data.helloCompleted) {
            data.helloCompleted = true;
            save();
        }
    }

    public static String getActiveProfile() {
        return data.activeProfile;
    }

    public static void setActiveProfile(String profile) {
        if (profile != null && !profile.isBlank() && !profile.equals(data.activeProfile)) {
            data.activeProfile = profile;
            save();
        }
    }
}
