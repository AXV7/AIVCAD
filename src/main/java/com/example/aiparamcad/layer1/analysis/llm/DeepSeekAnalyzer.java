package com.example.aiparamcad.layer1.analysis.llm;

import com.example.aiparamcad.layer1.analysis.*;
import com.example.aiparamcad.layer2.optimization.VariableDefinition;
import com.example.aiparamcad.layer2.optimization.VariableRole;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer4.simulation.LoadCase;
import com.example.aiparamcad.layer4.simulation.Material;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * AI-powered design analyzer backed by DeepSeek LLM.
 *
 * When the DeepSeek API is unreachable or unconfigured,
 * automatically falls back to domain-specific rule-based proposals.
 */
public class DeepSeekAnalyzer implements DesignAnalyzer {

    private static final String SYSTEM_PROMPT = """
            You are a mechanical CAD design engine. Given a natural language requirement,
            generate 2-4 design proposals as JSON.

            Output format (JSON array of proposals):
            [
              {
                "title": "Short name",
                "description": "1-2 sentences",
                "domain": "BEAM|PRESSURE_VESSEL|SHAFT|GEAR_PAIR|COLUMN|BRACKET|GENERAL_3D",
                "material": "STEEL_AISI_1020|AL_6061_T6|TI_6AL4V",
                "geometryType": "box|cylinder|tube|iBeam|sphere",
                "variables": [
                  {"name": "length", "minValue": 100, "maxValue": 2000, "initialValue": 500, "stepSize": 10}
                ],
                "loads": [
                  {"name": "applied_force", "type": "FORCE", "magnitude": 1000, "direction": "0,0,-1", "targetFace": "top"}
                ],
                "objectives": ["minimize_weight"],
                "estimatedCost": 0
              }
            ]

            Rules:
            - Use SI: length in mm, force in N, pressure in MPa.
            - Beam: variables length/width/height. Domain BEAM.
            - Shaft: variables length/diameter. Domain SHAFT.
            - Pressure vessel: variables innerRadius/wallThickness/length. Domain PRESSURE_VESSEL.
            - Load direction is "x,y,z". targetFace: "top","end","inner","outer".
            - Respond ONLY with the JSON array, no markdown.
            """;

    private final DeepSeekClient client;
    private final ObjectMapper mapper;
    private final boolean enabled;

    public DeepSeekAnalyzer(String apiKey) {
        this(apiKey, "https://api.deepseek.com", "deepseek-chat");
    }

    public DeepSeekAnalyzer(String apiKey, String baseUrl, String model) {
        boolean valid = apiKey != null && !apiKey.isBlank()
                && !apiKey.startsWith("sk-xxx")
                && !apiKey.startsWith("your-");
        this.client = valid ? new DeepSeekClient(apiKey, baseUrl, model) : null;
        this.mapper = new ObjectMapper();
        this.enabled = valid;
    }

    /** 从 ai-config.xml 构建，环境变量自动覆盖 XML 中的 key */
    public static DeepSeekAnalyzer fromConfig(AIConfig config) {
        if (config == null || !config.hasActiveProvider()) {
            return disabled();
        }
        AIConfig.ProviderConfig p = config.getActiveProvider();
        return new DeepSeekAnalyzer(p.apiKey, p.baseUrl, p.model);
    }

    public static DeepSeekAnalyzer disabled() {
        return new DeepSeekAnalyzer(null);
    }

    @Override
    public List<DesignProposal> analyze(DesignRequirement req) {
        if (!enabled) {
            return fallbackAnalyze(req);
        }
        try {
            String raw = client.chat(SYSTEM_PROMPT, req.rawText, 0.3);
            List<DesignProposal> proposals = parseJsonResponse(raw);
            if (!proposals.isEmpty()) return proposals;
        } catch (Exception e) {
            System.err.println("[DeepSeekAnalyzer] DeepSeek call failed, falling back: " + e.getMessage());
        }
        return fallbackAnalyze(req);
    }

    @Override
    public boolean canHandle(DesignRequirement req) { return true; }

    private List<DesignProposal> parseJsonResponse(String raw) throws Exception {
        String json = raw.trim();
        if (json.startsWith("```")) {
            int start = json.indexOf('\n') + 1;
            int end = json.lastIndexOf("```");
            json = (end > start) ? json.substring(start, end).trim() : json.substring(start).trim();
        }

        JsonNode root = mapper.readTree(json);
        List<DesignProposal> proposals = new ArrayList<>();

        for (JsonNode n : root) {
            DesignProposal p = DesignProposal.of(
                    n.path("title").asText("AI Proposal"),
                    parseDomain(n.path("domain").asText()));

            p.withDescription(n.path("description").asText(""))
             .withMaterial(parseMaterial(n.path("material").asText()))
             .withGeometryTemplate("type", n.path("geometryType").asText("box"));

            for (JsonNode vn : n.path("variables")) {
                String name = vn.path("name").asText("x");
                double minV = vn.path("minValue").asDouble(1);
                double maxV = vn.path("maxValue").asDouble(1000);
                double initV = vn.path("initialValue").asDouble((minV + maxV) / 2);
                double step = vn.path("stepSize").asDouble((maxV - minV) / 20);
                p.withVariable(new VariableDefinition(name, minV, maxV, initV, step));
            }

            for (JsonNode ln : n.path("loads")) {
                String name = ln.path("name").asText("load");
                LoadCase.LoadType type = parseLoadType(ln.path("type").asText());
                double mag = ln.path("magnitude").asDouble(0);
                String[] dir = ln.path("direction").asText("0,0,-1").split(",");
                double dx = dir.length > 0 ? Double.parseDouble(dir[0].trim()) : 0;
                double dy = dir.length > 1 ? Double.parseDouble(dir[1].trim()) : 0;
                double dz = dir.length > 2 ? Double.parseDouble(dir[2].trim()) : -1;
                String face = ln.path("targetFace").asText("top");
                p.withLoadCase(new LoadCase(name, type,
                        new Vec3(0, 0, 0), new Vec3(dx, dy, dz).mul(mag), face));
            }

            for (JsonNode on : n.path("objectives")) {
                p.objectives.add(on.asText());
            }

            p.estimatedCost = n.path("estimatedCost").asDouble(0);
            p.withMeta("source", "deepseek");
            proposals.add(p);
        }

        return proposals;
    }

    private LoadCase.LoadType parseLoadType(String s) {
        return switch (s.toUpperCase().replace(" ", "_")) {
            case "PRESSURE" -> LoadCase.LoadType.PRESSURE;
            case "TORQUE" -> LoadCase.LoadType.TORQUE;
            case "DISPLACEMENT" -> LoadCase.LoadType.DISPLACEMENT;
            default -> LoadCase.LoadType.FORCE;
        };
    }

    /** Rule-based fallback: builds sensible defaults per domain. */
    private List<DesignProposal> fallbackAnalyze(DesignRequirement req) {
        DesignDomain domain = (req != null) ? req.domain : DesignDomain.GENERAL_3D;
        DesignProposal p = DesignProposal.of("规则引擎方案", domain);
        p.withDescription("由规则引擎自动生成（AI 不可用时的兜底方案）")
         .withMaterial(Material.STEEL_AISI_1020)
         .withMeta("source", "rule-fallback");

        switch (domain) {
            case BEAM -> {
                p.withGeometryTemplate("type", "box");
                p.withVariable(new VariableDefinition("length", 100, 2000, 500, 10));
                p.withVariable(new VariableDefinition("width",  10, 200, 50, 1));
                p.withVariable(new VariableDefinition("height", 10, 300, 100, 1));
            }
            case SHAFT -> {
                p.withGeometryTemplate("type", "cylinder");
                p.withVariable(new VariableDefinition("length",   50, 1000, 200, 5));
                p.withVariable(new VariableDefinition("diameter", 5, 100, 25, 1));
            }
            case PRESSURE_VESSEL -> {
                p.withGeometryTemplate("type", "tube");
                p.withVariable(new VariableDefinition("innerRadius",   10, 500, 100, 1));
                p.withVariable(new VariableDefinition("wallThickness", 1, 50, 5, 0.5));
                p.withVariable(new VariableDefinition("length",        50, 2000, 500, 10));
            }
            case GEAR_PAIR -> {
                p.withGeometryTemplate("type", "cylinder");
                p.withVariable(new VariableDefinition("module",     1, 10, 3, 0.5));
                p.withVariable(new VariableDefinition("teeth",     10, 100, 20, 1));
                p.withVariable(new VariableDefinition("faceWidth", 5, 50, 20, 1));
            }
            case COLUMN -> {
                p.withGeometryTemplate("type", "cylinder");
                p.withVariable(new VariableDefinition("length",   100, 3000, 1000, 10));
                p.withVariable(new VariableDefinition("diameter", 10, 200, 50, 1));
            }
            case BRACKET -> {
                p.withGeometryTemplate("type", "box");
                p.withVariable(new VariableDefinition("length", 20, 200, 80, 1));
                p.withVariable(new VariableDefinition("width",  20, 200, 60, 1));
                p.withVariable(new VariableDefinition("height", 2, 30, 8, 0.5));
            }
            default -> {
                p.withGeometryTemplate("type", "box");
                p.withVariable(new VariableDefinition("length", 10, 1000, 100, 1));
                p.withVariable(new VariableDefinition("width",  10, 500, 50, 1));
                p.withVariable(new VariableDefinition("height", 10, 500, 50, 1));
            }
        }

        return List.of(p);
    }

    private DesignDomain parseDomain(String s) {
        try { return DesignDomain.valueOf(s.toUpperCase()); }
        catch (IllegalArgumentException e) { return DesignDomain.GENERAL_3D; }
    }

    private Material parseMaterial(String s) {
        String u = s.toUpperCase();
        if (u.contains("AL") || u.contains("6061")) return Material.AL_6061_T6;
        if (u.contains("TI") || u.contains("TC4") || u.contains("6AL4V")) return Material.TI_6AL4V;
        return Material.STEEL_AISI_1020;
    }

    public boolean isEnabled() { return enabled; }
}
