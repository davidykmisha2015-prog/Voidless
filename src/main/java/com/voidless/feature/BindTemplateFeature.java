package com.voidless.feature;

import com.voidless.config.VoidlessConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages named groups of Minecraft keybindings ("BindTemplate").
 * Players can create custom bind groups (e.g. Default, PvE, Building), edit individual
 * binds inside each group, capture current game binds, and switch groups in one click.
 */
public final class BindTemplateFeature {
    public static final class Template {
        public String name;
        public Map<String, String> binds = new LinkedHashMap<>();

        public Template() {}

        public Template(String name, Map<String, String> binds) {
            this.name = name;
            this.binds = new LinkedHashMap<>(binds);
        }
    }

    private static final List<Template> templates = new ArrayList<>();
    private static String activeTemplateName = "Default";

    private BindTemplateFeature() {}

    public static void loadFromConfig(List<Template> loaded, String activeName) {
        templates.clear();
        if (loaded != null) {
            for (Template t : loaded) {
                if (t != null && t.name != null && !t.name.isBlank()) {
                    if (t.binds == null) {
                        t.binds = new LinkedHashMap<>();
                    }
                    templates.add(t);
                }
            }
        }
        if (templates.isEmpty()) {
            templates.add(new Template("Default", new LinkedHashMap<>()));
        }
        if (activeName != null && findByName(activeName) != null) {
            activeTemplateName = activeName;
        } else {
            activeTemplateName = templates.get(0).name;
        }
    }

    public static List<Template> exportForConfig() {
        ensurePopulated();
        return new ArrayList<>(templates);
    }

    public static List<Template> getTemplates() {
        ensurePopulated();
        return templates;
    }

    public static String getActiveTemplateName() {
        ensurePopulated();
        return activeTemplateName;
    }

    public static Template getActiveTemplate() {
        ensurePopulated();
        Template found = findByName(activeTemplateName);
        if (found == null) {
            found = templates.get(0);
            activeTemplateName = found.name;
        }
        return found;
    }

    public static Template findByName(String name) {
        if (name == null) return null;
        for (Template t : templates) {
            if (name.equals(t.name)) {
                return t;
            }
        }
        return null;
    }

    /**
     * Ensures at least one template exists and has captured Minecraft's current keybindings
     * once MinecraftClient.options is initialized.
     */
    public static void ensurePopulated() {
        if (templates.isEmpty()) {
            templates.add(new Template("Default", snapshotCurrentBinds()));
            activeTemplateName = "Default";
            return;
        }
        Template active = findByName(activeTemplateName);
        if (active == null) {
            active = templates.get(0);
            activeTemplateName = active.name;
        }
        if (active.binds.isEmpty()) {
            Map<String, String> snap = snapshotCurrentBinds();
            if (!snap.isEmpty()) {
                active.binds.putAll(snap);
            }
        }
    }

    public static Template createTemplate(String requestedName) {
        ensurePopulated();
        String base = (requestedName == null || requestedName.trim().isEmpty())
            ? "Template"
            : requestedName.trim();
        if (base.length() > 22) {
            base = base.substring(0, 22).trim();
        }
        String unique = base;
        int suffix = 2;
        while (findByName(unique) != null) {
            unique = base + " " + suffix;
            suffix++;
        }
        Template created = new Template(unique, snapshotCurrentBinds());
        templates.add(created);
        activeTemplateName = created.name;
        VoidlessConfig.save();
        return created;
    }

    public static boolean deleteTemplate(String name) {
        ensurePopulated();
        if (templates.size() <= 1) {
            return false;
        }
        Template target = findByName(name);
        if (target == null) {
            return false;
        }
        templates.remove(target);
        if (activeTemplateName.equals(name)) {
            selectAndApplyTemplate(templates.get(0).name);
        } else {
            VoidlessConfig.save();
        }
        return true;
    }

    public static void captureCurrentIntoTemplate(String name) {
        ensurePopulated();
        Template target = findByName(name);
        if (target == null) {
            return;
        }
        Map<String, String> snap = snapshotCurrentBinds();
        if (!snap.isEmpty()) {
            target.binds.clear();
            target.binds.putAll(snap);
            VoidlessConfig.save();
        }
    }

    public static void selectAndApplyTemplate(String name) {
        ensurePopulated();
        Template target = findByName(name);
        if (target == null) {
            return;
        }
        activeTemplateName = target.name;
        if (target.binds.isEmpty()) {
            target.binds.putAll(snapshotCurrentBinds());
        } else {
            applyBindsToGame(target.binds);
        }
        VoidlessConfig.save();
    }

    public static void setBindInTemplate(String templateName, String keyId, String boundTranslationKey) {
        ensurePopulated();
        Template target = findByName(templateName);
        if (target == null || keyId == null || boundTranslationKey == null) {
            return;
        }
        target.binds.put(keyId, boundTranslationKey);
        if (templateName.equals(activeTemplateName)) {
            applySingleBindToGame(keyId, boundTranslationKey);
        }
        VoidlessConfig.save();
    }

    public static String getBindInTemplate(Template template, KeyBinding binding) {
        if (template != null && template.binds != null) {
            String saved = template.binds.get(binding.getId());
            if (saved != null) {
                return saved;
            }
        }
        return binding.getBoundKeyTranslationKey();
    }

    public static String formatKeyLabel(String boundTranslationKey) {
        if (boundTranslationKey == null || boundTranslationKey.isBlank()) {
            return "—";
        }
        InputUtil.Key key = InputUtil.fromTranslationKey(boundTranslationKey);
        if (key.equals(InputUtil.UNKNOWN_KEY)) {
            return "—";
        }
        String label = key.getLocalizedText().getString();
        return label.isEmpty() ? "—" : label;
    }

    private static Map<String, String> snapshotCurrentBinds() {
        Map<String, String> map = new LinkedHashMap<>();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null || client.options.allKeys == null) {
            return map;
        }
        for (KeyBinding kb : client.options.allKeys) {
            map.put(kb.getId(), kb.getBoundKeyTranslationKey());
        }
        return map;
    }

    private static void applyBindsToGame(Map<String, String> binds) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null || client.options.allKeys == null) {
            return;
        }
        for (KeyBinding kb : client.options.allKeys) {
            String keyStr = binds.get(kb.getId());
            if (keyStr != null) {
                kb.setBoundKey(InputUtil.fromTranslationKey(keyStr));
            }
        }
        KeyBinding.updateKeysByCode();
        client.options.write();
    }

    private static void applySingleBindToGame(String keyId, String boundTranslationKey) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null || client.options.allKeys == null) {
            return;
        }
        InputUtil.Key key = InputUtil.fromTranslationKey(boundTranslationKey);
        for (KeyBinding kb : client.options.allKeys) {
            if (keyId.equals(kb.getId())) {
                kb.setBoundKey(key);
                break;
            }
        }
        KeyBinding.updateKeysByCode();
        client.options.write();
    }
}
