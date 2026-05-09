package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer1.analysis.*;
import com.example.aiparamcad.layer1.analysis.llm.AIConfig;
import com.example.aiparamcad.layer1.analysis.llm.DeepSeekAnalyzer;

import java.util.*;

/**
 * Layer 1 AI 分析层独立演示。
 *
 * AI 配置通过 src/main/resources/ai-config.xml 管理，
 * 环境变量自动覆盖 XML 中的密钥。
 */
public class DemoAIInteraction {

    private static final String DIVIDER = "──────────────────────────────────────────────";

    private static final String[] WELCOME = {
            "╔══════════════════════════════════════════════════════╗",
            "║      Layer 1  交互式 AI 分析演示                        ║",
            "║    自然语言 → 需求解析 → 多方案生成 (AI + 规则引擎)         ║",
            "╚══════════════════════════════════════════════════════╝"
    };

    private static final String[] EXAMPLES = {
            "设计一个长 500mm、承受 1000N 力、安全系数大于 2.5 的悬臂梁",
            "我需要一个内径 200mm、壁厚 5mm、长 800mm 的压力容器",
            "设计一个直径 30mm、长 300mm、材料 40Cr 的传动轴",
            "帮我做一个模数 3、20 齿的压力角 20 度的传动齿轮"
    };

    private final AIConfig aiConfig;
    private final RequirementParser parser;
    private final DesignAnalyzer analyzer;
    private final boolean aiEnabled;
    private final Scanner scanner;
    private int queryCount;

    public DemoAIInteraction() {
        this.aiConfig = AIConfig.load();
        this.parser = new RequirementParser();
        this.scanner = new Scanner(System.in);

        // 优先从 ai-config.xml 加载，环境变量自动覆盖
        this.analyzer = DeepSeekAnalyzer.fromConfig(aiConfig);
        this.aiEnabled = aiConfig.hasActiveProvider();
        this.queryCount = 0;
    }

    public void run() {
        printWelcome();

        while (true) {
            System.out.println();
            System.out.print("请输入机械设计需求 (输入 quit 退出):\n> ");
            String input = scanner.nextLine().trim();
            if (input.isBlank()) continue;
            if ("quit".equalsIgnoreCase(input) || "exit".equalsIgnoreCase(input)) break;
            queryCount++;

            try {
                doAnalysis(input);
            } catch (Exception e) {
                System.err.println("[ERROR] " + e.getMessage());
            }
        }

        System.out.printf("%n共处理 %d 条设计需求。再见！%n", queryCount);
    }

    /** 完整的分析流程：解析 → AI/规则分析 → 展示方案 */
    private void doAnalysis(String userInput) {
        long start = System.currentTimeMillis();

        // ── Stage 1: 需求解析 ──
        System.out.println("\n┌─ [1/2] 需求解析 " + DIVIDER.substring(0, 20));
        DesignRequirement req = parser.parse(userInput);

        System.out.printf("│ 原始输入:  %s%n", req.rawText);
        System.out.printf("│ 识别领域:  %s%n", req.domain);
        System.out.printf("│ 材料倾向:  %s%n", req.materialHint != null ? req.materialHint : "(未指定，默认 40Cr)");

        if (!req.loads.isEmpty()) {
            System.out.print("│ 载荷参数:  ");
            req.loads.forEach((k, v) -> System.out.printf("%s=%.1f  ", k, v));
            System.out.println();
        }
        if (!req.constraints.isEmpty()) {
            System.out.print("│ 约束/限制: ");
            req.constraints.forEach((k, v) -> System.out.printf("%s=%.1f  ", k, v));
            System.out.println();
        }
        if (!req.objectives.isEmpty()) {
            System.out.print("│ 优化目标:  ");
            req.objectives.forEach(o -> System.out.print(o + "  "));
            System.out.println();
        }
        System.out.println("└─ 解析完成  (" + (System.currentTimeMillis() - start) + " ms)");

        // ── Stage 2: AI/规则分析 → 多方案生成 ──
        long analyzeStart = System.currentTimeMillis();
        System.out.println("\n┌─ [2/2] 方案生成 " + DIVIDER.substring(0, 20));
        System.out.printf("│ 分析引擎:  %s%n",
                aiEnabled ? aiConfig.getActiveProvider().name + " AI (大模型推理)" : "规则引擎 (离线模式)");

        List<DesignProposal> proposals = analyzer.analyze(req);
        long analyzeTime = System.currentTimeMillis() - analyzeStart;

        System.out.printf("│ 方案数量:  %d 个%n", proposals.size());
        System.out.printf("│ 生成耗时:  %d ms%n", analyzeTime);
        System.out.println("└─ 分析完成");

        // ── 展示方案详情 ──
        System.out.println("\n" + DIVIDER);
        System.out.println("  设计方案详情");
        System.out.println(DIVIDER);

        for (int i = 0; i < proposals.size(); i++) {
            DesignProposal p = proposals.get(i);
            System.out.printf("%n  ═══ 方案 %d: %s ═══%n", i + 1, p.title);
            System.out.printf("  描述:     %s%n", p.description);
            System.out.printf("  ID:       %s%n", p.id);
            System.out.printf("  领域:     %s%n", p.domain);
            System.out.printf("  材料:     %s (屈服 %.0f MPa, 弹性模量 %.0f GPa)%n",
                    p.recommendedMaterial.name,
                    p.recommendedMaterial.yieldStrength,
                    p.recommendedMaterial.elasticModulus / 1000.0);
            System.out.printf("  几何类型: %s%n", p.geometryTemplate.getOrDefault("type", "box"));
            System.out.printf("  估算成本: ¥%.0f%n", p.estimatedCost);

            // 设计变量
            System.out.printf("  设计变量 (%d 个):%n", p.variables.size());
            for (var v : p.variables) {
                System.out.printf("    · %-12s  [%.0f ~ %.0f]  初始=%.0f  步长=%.1f%n",
                        v.name, v.minValue, v.maxValue, v.initialValue, v.stepSize);
            }

            // 载荷方案
            if (!p.loadCases.isEmpty()) {
                System.out.printf("  载荷工况 (%d 个):%n", p.loadCases.size());
                for (var lc : p.loadCases) {
                    System.out.printf("    · %-16s  %s  %.0f N  作用面: %s%n",
                            lc.name, lc.type, lc.magnitude(), lc.targetFace);
                }
            }

            // 优化目标
            if (!p.objectives.isEmpty()) {
                System.out.print("  优化目标: ");
                p.objectives.forEach(o -> System.out.print(o + "  "));
                System.out.println();
            }

            // 来源标记
            if (p.metadata.containsKey("source")) {
                System.out.printf("  生成来源: %s%n", p.metadata.get("source"));
            }
        }

        long totalTime = System.currentTimeMillis() - start;
        System.out.printf("%n%s%n", DIVIDER);
        System.out.printf("端到端耗时: %d ms  (解析 %d ms + 分析 %d ms)%n",
                totalTime, totalTime - analyzeTime, analyzeTime);
        System.out.printf("引擎模式: %s%n",
                aiEnabled ? aiConfig.getActiveProvider().name + " AI" : "规则引擎离线模式");
        System.out.println(DIVIDER);
    }

    private void printWelcome() {
        for (String line : WELCOME) System.out.println(line);
        System.out.println();

        if (aiEnabled) {
            AIConfig.ProviderConfig p = aiConfig.getActiveProvider();
            System.out.println("  [AI] " + p.name + " 已连接 (" + p.model + ")");
        } else {
            System.out.println("  [离线] 规则引擎模式");
            System.out.println("         启用 AI：编辑 src/main/resources/ai-config.xml");
            System.out.println("         将对应 provider 的 enabled 改为 true，填入 api-key");
        }
        System.out.println();

        System.out.println("  试一试这些输入:");
        for (String ex : EXAMPLES) {
            System.out.println("    > " + ex);
        }
        System.out.println();
    }

    public static void main(String[] args) {
        // 也支持命令行直接传参
        if (args.length > 0) {
            AIConfig config = AIConfig.load();
            DesignAnalyzer analyzer = DeepSeekAnalyzer.fromConfig(config);
            RequirementParser parser = new RequirementParser();
            String input = String.join(" ", args);

            DesignRequirement req = parser.parse(input);
            System.out.println("领域: " + req.domain + "  材料: " + req.materialHint);
            req.loads.forEach((k, v) -> System.out.println("载荷: " + k + "=" + v));
            req.constraints.forEach((k, v) -> System.out.println("约束: " + k + "=" + v));

            List<DesignProposal> proposals = analyzer.analyze(req);
            for (int i = 0; i < proposals.size(); i++) {
                DesignProposal p = proposals.get(i);
                System.out.printf("[%d] %s (%s, %s, %d vars)%n",
                        i + 1, p.title, p.recommendedMaterial.name,
                        p.geometryTemplate.getOrDefault("type", "box"),
                        p.variables.size());
            }
        } else {
            new DemoAIInteraction().run();
        }
    }
}
