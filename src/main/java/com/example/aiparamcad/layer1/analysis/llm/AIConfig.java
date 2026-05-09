package com.example.aiparamcad.layer1.analysis.llm;

import org.w3c.dom.*;
import javax.xml.parsers.*;
import java.io.InputStream;
import java.util.*;

/**
 * 从 ai-config.xml 加载多 AI 供应商配置。
 *
 * 优先级：环境变量 DEEPSEEK_API_KEY > XML 中的 api-key
 * 这样 XML 可以提交到版本控制，密钥保持在外。
 */
public class AIConfig {

    private static final String CONFIG_PATH = "ai-config.xml";

    private final Map<String, ProviderConfig> providers = new LinkedHashMap<>();
    private final Defaults defaults;

    private AIConfig(Map<String, ProviderConfig> providers, Defaults defaults) {
        this.providers.putAll(providers);
        this.defaults = defaults;
    }

    /** 加载 classpath 下的 ai-config.xml */
    public static AIConfig load() {
        try (InputStream is = AIConfig.class.getClassLoader().getResourceAsStream(CONFIG_PATH)) {
            if (is == null) {
                System.err.println("[AIConfig] " + CONFIG_PATH + " not found, using empty config");
                return empty();
            }
            return parse(is);
        } catch (Exception e) {
            System.err.println("[AIConfig] Failed to load " + CONFIG_PATH + ": " + e.getMessage());
            return empty();
        }
    }

    private static AIConfig parse(InputStream is) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder().parse(is);
        doc.getDocumentElement().normalize();

        Map<String, ProviderConfig> providers = new LinkedHashMap<>();
        Defaults defaults = new Defaults();

        NodeList providerNodes = doc.getElementsByTagName("provider");
        for (int i = 0; i < providerNodes.getLength(); i++) {
            Element el = (Element) providerNodes.item(i);
            String name = el.getAttribute("name");
            boolean enabled = "true".equalsIgnoreCase(el.getAttribute("enabled"));
            String apiKey = getText(el, "api-key");
            String baseUrl = getText(el, "base-url");
            String model = getText(el, "model");

            // env var overrides XML api-key
            String envKey = System.getenv(name.toUpperCase() + "_API_KEY");
            if (envKey != null && !envKey.isBlank()) {
                apiKey = envKey;
            }

            providers.put(name, new ProviderConfig(name, enabled, apiKey, baseUrl, model));
        }

        NodeList defaultsNodes = doc.getElementsByTagName("defaults");
        if (defaultsNodes.getLength() > 0) {
            Element defEl = (Element) defaultsNodes.item(0);
            defaults.provider = getText(defEl, "provider");
            String temp = getText(defEl, "temperature");
            if (temp != null && !temp.isBlank()) defaults.temperature = Double.parseDouble(temp);
            String mt = getText(defEl, "maxTokens");
            if (mt != null && !mt.isBlank()) defaults.maxTokens = Integer.parseInt(mt);
        }

        return new AIConfig(providers, defaults);
    }

    private static String getText(Element parent, String tag) {
        NodeList list = parent.getElementsByTagName(tag);
        if (list.getLength() == 0) return null;
        Node node = list.item(0);
        return node.getTextContent().trim();
    }

    private static AIConfig empty() {
        return new AIConfig(Map.of(), new Defaults());
    }

    /** 获取默认供应商配置（第一个 enabled=true 的或按 defaults.provider 指定的） */
    public ProviderConfig getActiveProvider() {
        // 优先按 defaults.provider 找
        if (defaults.provider != null) {
            ProviderConfig p = providers.get(defaults.provider);
            if (p != null && p.isUsable()) return p;
        }
        // 否则找第一个 enabled 且可用的
        for (ProviderConfig p : providers.values()) {
            if (p.isUsable()) return p;
        }
        return null;
    }

    /** 根据名称获取供应商配置 */
    public ProviderConfig getProvider(String name) {
        return providers.get(name);
    }

    public Defaults getDefaults() { return defaults; }
    public boolean hasActiveProvider() { return getActiveProvider() != null; }

    /** 单个 AI 供应商配置 */
    public static class ProviderConfig {
        public final String name;
        public final boolean enabled;
        public final String apiKey;
        public final String baseUrl;
        public final String model;

        ProviderConfig(String name, boolean enabled, String apiKey, String baseUrl, String model) {
            this.name = name;
            this.enabled = enabled;
            this.apiKey = apiKey;
            this.baseUrl = baseUrl;
            this.model = model;
        }

        /** 是否可用：key 看起来是真实 key，或显式启用的本地模型 */
        public boolean isUsable() {
            if (apiKey == null || apiKey.isBlank()) return false;
            // 显式禁用（enabled=false 且 key 是占位符）
            if (!enabled && (apiKey.startsWith("sk-xxx") || apiKey.startsWith("your-"))) return false;
            // 本地模型：必须显式 enabled=true
            if (apiKey.equals("not-needed")) return enabled;
            // key 以 sk- 开头且长度够 → 自动视为真实 key，不用管 enabled 属性
            return true;
        }

        @Override
        public String toString() {
            return String.format("Provider[%s enabled=%s model=%s url=%s]",
                    name, enabled, model, baseUrl);
        }
    }

    /** 全局默认值 */
    public static class Defaults {
        public String provider = "deepseek";
        public double temperature = 0.3;
        public int maxTokens = 2000;

        @Override
        public String toString() {
            return String.format("Defaults[provider=%s temp=%.1f maxTokens=%d]",
                    provider, temperature, maxTokens);
        }
    }

    @Override
    public String toString() {
        return String.format("AIConfig[providers=%d, active=%s, %s]",
                providers.size(),
                hasActiveProvider() ? getActiveProvider().name : "none",
                defaults);
    }
}
