package com.example.aiparamcad.layer1.analysis;

import java.util.*;
import java.util.regex.*;

/**
 * Parse natural language text into structured DesignRequirement.
 *
 * Extracts: domain keywords, numeric values with units, material hints,
 * constraint keywords (max/min/less than/greater than), and objectives.
 */
public class RequirementParser {

    // ─── Domain keyword mapping ───
    private static final Map<String, DesignDomain> DOMAIN_MAP = new LinkedHashMap<>();
    static {
        DOMAIN_MAP.put("悬臂梁", DesignDomain.BEAM);
        DOMAIN_MAP.put("简支梁", DesignDomain.BEAM);
        DOMAIN_MAP.put("梁", DesignDomain.BEAM);
        DOMAIN_MAP.put("beam", DesignDomain.BEAM);
        DOMAIN_MAP.put("cantilever", DesignDomain.BEAM);
        DOMAIN_MAP.put("压力容器", DesignDomain.PRESSURE_VESSEL);
        DOMAIN_MAP.put("pressure vessel", DesignDomain.PRESSURE_VESSEL);
        DOMAIN_MAP.put("气瓶", DesignDomain.PRESSURE_VESSEL);
        DOMAIN_MAP.put("储罐", DesignDomain.PRESSURE_VESSEL);
        DOMAIN_MAP.put("轴", DesignDomain.SHAFT);
        DOMAIN_MAP.put("传动轴", DesignDomain.SHAFT);
        DOMAIN_MAP.put("转轴", DesignDomain.SHAFT);
        DOMAIN_MAP.put("shaft", DesignDomain.SHAFT);
        DOMAIN_MAP.put("齿轮", DesignDomain.GEAR_PAIR);
        DOMAIN_MAP.put("gear", DesignDomain.GEAR_PAIR);
        DOMAIN_MAP.put("柱子", DesignDomain.COLUMN);
        DOMAIN_MAP.put("支柱", DesignDomain.COLUMN);
        DOMAIN_MAP.put("压杆", DesignDomain.COLUMN);
        DOMAIN_MAP.put("column", DesignDomain.COLUMN);
        DOMAIN_MAP.put("支架", DesignDomain.BRACKET);
        DOMAIN_MAP.put("托架", DesignDomain.BRACKET);
        DOMAIN_MAP.put("bracket", DesignDomain.BRACKET);
        DOMAIN_MAP.put("管道", DesignDomain.PIPE);
        DOMAIN_MAP.put("pipe", DesignDomain.PIPE);
        DOMAIN_MAP.put("管", DesignDomain.PIPE);
    }

    // ─── Load keywords ───
    private static final Map<String, String> LOAD_KEY_MAP = new LinkedHashMap<>();
    static {
        LOAD_KEY_MAP.put("力", "force");
        LOAD_KEY_MAP.put("载荷", "force");
        LOAD_KEY_MAP.put("负载", "force");
        LOAD_KEY_MAP.put("重量", "force");
        LOAD_KEY_MAP.put("force", "force");
        LOAD_KEY_MAP.put("load", "force");
        LOAD_KEY_MAP.put("压力", "pressure");
        LOAD_KEY_MAP.put("pressure", "pressure");
        LOAD_KEY_MAP.put("扭矩", "torque");
        LOAD_KEY_MAP.put("转矩", "torque");
        LOAD_KEY_MAP.put("torque", "torque");
    }

    // ─── Constraint keywords ───
    private static final Map<String, String> CONSTRAINT_KEY_MAP = new LinkedHashMap<>();
    static {
        CONSTRAINT_KEY_MAP.put("挠度", "maxDeflection");
        CONSTRAINT_KEY_MAP.put("变形", "maxDeflection");
        CONSTRAINT_KEY_MAP.put("deflection", "maxDeflection");
        CONSTRAINT_KEY_MAP.put("应力", "maxStress");
        CONSTRAINT_KEY_MAP.put("stress", "maxStress");
        CONSTRAINT_KEY_MAP.put("重量", "maxWeight");
        CONSTRAINT_KEY_MAP.put("weight", "maxWeight");
        CONSTRAINT_KEY_MAP.put("成本", "maxCost");
        CONSTRAINT_KEY_MAP.put("cost", "maxCost");
        CONSTRAINT_KEY_MAP.put("安全系数", "minSafetyFactor");
        CONSTRAINT_KEY_MAP.put("safety factor", "minSafetyFactor");
    }

    // ─── Material dictionary ───
    private static final Map<String, String> MATERIAL_MAP = new LinkedHashMap<>();
    static {
        MATERIAL_MAP.put("钢", "steel");
        MATERIAL_MAP.put("steel", "steel");
        MATERIAL_MAP.put("不锈钢", "steel");
        MATERIAL_MAP.put("铝合金", "aluminum");
        MATERIAL_MAP.put("铝", "aluminum");
        MATERIAL_MAP.put("aluminum", "aluminum");
        MATERIAL_MAP.put("aluminium", "aluminum");
        MATERIAL_MAP.put("钛合金", "titanium");
        MATERIAL_MAP.put("钛", "titanium");
        MATERIAL_MAP.put("titanium", "titanium");
    }

    // ─── Numeric pattern: number + optional unit ───
    private static final Pattern NUM_UNIT = Pattern.compile(
            "(\\d+\\.?\\d*)\\s*(N|kN|MPa|mm|cm|m|kg|g|t|°|deg)?",
            Pattern.CASE_INSENSITIVE);

    /** Main parse entry */
    public DesignRequirement parse(String text) {
        DesignRequirement req = DesignRequirement.fromText(text);

        String lower = text.toLowerCase();

        // 1. Detect domain
        for (var entry : DOMAIN_MAP.entrySet()) {
            if (lower.contains(entry.getKey())) {
                req.domain = entry.getValue();
                break;
            }
        }

        // 2. Detect support type from context
        detectSupportType(req, lower);

        // 3. Extract numeric values with context
        extractNumericValues(req, text);

        // 4. Material hint
        for (var entry : MATERIAL_MAP.entrySet()) {
            if (lower.contains(entry.getKey())) {
                req.materialHint = entry.getValue();
                break;
            }
        }

        // 5. Detect objectives
        if (lower.contains("轻量") || lower.contains("最小重量") || lower.contains("minimize weight")) {
            req.objectives.add("minimizeWeight");
        }
        if (lower.contains("成本") || lower.contains("最低成本") || lower.contains("minimize cost")) {
            req.objectives.add("minimizeCost");
        }
        if (lower.contains("安全") || lower.contains("最大化安全") || lower.contains("maximize safety")) {
            req.objectives.add("maximizeSafety");
        }

        return req;
    }

    /** Detect support condition from keywords */
    private void detectSupportType(DesignRequirement req, String lower) {
        if (lower.contains("悬臂") || lower.contains("cantilever")) {
            req.metadata.put("support", "CANTILEVER");
        } else if (lower.contains("简支") || lower.contains("simply supported")) {
            req.metadata.put("support", "SIMPLY_SUPPORTED");
        } else if (lower.contains("固支") || lower.contains("固定") || lower.contains("fixed")) {
            req.metadata.put("support", "FIXED_FIXED");
        } else if (lower.contains("销支") || lower.contains("pinned")) {
            req.metadata.put("support", "PINNED_PINNED");
        } else {
            req.metadata.put("support", "CANTILEVER"); // default
        }
    }

    /** Extract numbers with surrounding context to classify them */
    private void extractNumericValues(DesignRequirement req, String text) {
        Matcher m = NUM_UNIT.matcher(text);
        while (m.find()) {
            double val = Double.parseDouble(m.group(1));
            String unit = m.group(2) != null ? m.group(2).toLowerCase() : "";
            val = convertToBase(val, unit);

            // Context window: 30 chars before the match
            int ctxStart = Math.max(0, m.start() - 30);
            String context = text.substring(ctxStart, m.end()).toLowerCase();

            classifyValue(req, val, context);
        }
    }

    /** Convert unit to base SI */
    private double convertToBase(double val, String unit) {
        return switch (unit) {
            case "kn" -> val * 1000.0;
            case "mm" -> val;
            case "cm" -> val * 10.0;
            case "m"  -> val * 1000.0;
            case "kg" -> val;
            case "g"  -> val * 0.001;
            case "t"  -> val * 1000.0;
            default   -> val; // assume base unit
        };
    }

    /** Classify a value based on surrounding context */
    private void classifyValue(DesignRequirement req, double val, String context) {
        // Check loads first
        for (var entry : LOAD_KEY_MAP.entrySet()) {
            if (context.contains(entry.getKey())) {
                String key = entry.getValue();
                req.loads.merge(key, val, Math::max); // largest wins
                return;
            }
        }

        // Check constraints
        boolean isMax = context.contains("小于") || context.contains("不超过")
                || context.contains("max") || context.contains("less than")
                || context.contains("<");
        boolean isMin = context.contains("大于") || context.contains("至少")
                || context.contains("min") || context.contains("greater than")
                || context.contains(">");
        boolean isApprox = context.contains("约") || context.contains("大约")
                || context.contains("about") || context.contains("~");

        for (var entry : CONSTRAINT_KEY_MAP.entrySet()) {
            if (context.contains(entry.getKey())) {
                String key = entry.getValue();
                if (isMin) {
                    req.constraints.merge(key, val, Math::max);
                } else {
                    req.constraints.merge(key, val, Math::min);
                }
                return;
            }
        }

        // Fallback: check dimensional context
        if (context.contains("长") || context.contains("长度") || context.contains("length")
                || context.contains("跨") || context.contains("span")) {
            req.constraints.merge("maxLength", val, Math::min);
        } else if (context.contains("直径") || context.contains("diameter")) {
            req.metadata.put("diameter", val);
        } else if (context.contains("内径") || context.contains("inner radius")) {
            req.metadata.put("innerRadius", val);
        } else if (context.contains("高") || context.contains("height")) {
            req.constraints.merge("maxHeight", val, Math::min);
        } else if (context.contains("宽") || context.contains("width")) {
            req.constraints.merge("maxWidth", val, Math::min);
        } else if (context.contains("厚") || context.contains("thickness")) {
            req.metadata.put("thickness", val);
        }
    }

}
