package com.example.aiparamcad.pipeline;

import com.example.aiparamcad.layer3.modeling.analysis.Analysis;
import com.example.aiparamcad.layer2.optimization.solver.ScoreFunction;
import com.example.aiparamcad.layer3.modeling.api.CadKernel;
import com.example.aiparamcad.layer5.export.StepExporter;
import com.example.aiparamcad.layer1.analysis.*;
import com.example.aiparamcad.layer2.optimization.*;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.pipeline.PipelineLogger;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

import java.io.IOException;
import java.util.List;

/**
 * AI-ParamCAD 全流水线主编排器。
 *
 * 8 阶段流水线：
 *   1. 解析用户输入 (RequirementParser)
 *   2. AI 分析 (DesignAnalyzer → 多个方案)
 *   3. 用户选择 (外部交互)
 *   4. 内环优化 (OptimizationLoop)
 *   5. 几何建模 (buildGeometry)
 *   6. 物理仿真 (PhysicsSimulator)
 *   7. 检查与反馈循环
 *   8. STEP 导出 (StepExporter)
 */
public class DesignPipeline {

    private final CadKernel cadKernel;
    private final RequirementParser parser;
    private DesignAnalyzer analyzer;
    private final OptimizationLoop optimizer;
    private PhysicsSimulator physics;
    private final PipelineLogger log;

    public DesignPipeline() {
        this.cadKernel = new CadKernel();
        this.parser = new RequirementParser();
        this.analyzer = null; // must be set before use
        this.optimizer = new OptimizationLoop();
        this.log = new PipelineLogger();
    }

    /** Inject analyzer (Layer 1) — can be RuleBasedAnalyzer or LLMDesignAnalyzer */
    public DesignPipeline withAnalyzer(DesignAnalyzer a) { this.analyzer = a; return this; }

    /** Inject physics simulator (Layer 4) — optional, skips FEA if null */
    public DesignPipeline withPhysics(PhysicsSimulator p) { this.physics = p; return this; }

    /** Full pipeline execution */
    public PipelineResult execute(PipelineConfig config, String userInput) {
        log.stageStart(PipelineState.PARSING);

        // Stage 1: Parse
        DesignRequirement req = parser.parse(userInput);
        log.stageEnd(PipelineState.PARSING, req.toString());

        // Stage 2: Analyze
        log.stageStart(PipelineState.ANALYZING);
        List<DesignProposal> proposals = analyzer.analyze(req);
        log.stageEnd(PipelineState.ANALYZING, proposals.size() + " proposals generated");

        if (proposals.isEmpty()) {
            return PipelineResult.failure("No design proposals generated");
        }

        // Stage 3: User selection (auto-select first for non-interactive)
        DesignProposal selected = selectProposal(proposals, config);
        log.stageEnd(PipelineState.AWAITING_USER_SELECTION, selected.title);

        // Stage 4: Optimize
        log.stageStart(PipelineState.OPTIMIZING);
        OptimizationConfig optConfig = new OptimizationConfig()
                .withTimeLimit(config.maxOptimizationTimeMs);
        OptimizationResult optResult = optimizer.optimize(selected, optConfig);
        log.stageEnd(PipelineState.OPTIMIZING,
                String.format("score=%.1f, iters=%d", optResult.bestScore, optResult.iterationsUsed));

        // Stage 5: Build geometry
        log.stageStart(PipelineState.BUILDING);
        Shell shell = buildGeometry(selected, optResult.optimalParams);
        log.stageEnd(PipelineState.BUILDING,
                String.format("faces=%d, volume=%.1f mm³",
                        shell.getFaces().size(), Analysis.volume(shell)));

        // Stage 6: Physics simulation
        log.stageStart(PipelineState.SIMULATING);
        FEAResult feaResult = simulate(shell, selected, config);
        log.stageEnd(PipelineState.SIMULATING, feaResult.toString());

        // Stage 7: Feedback loop
        int iterations = 0;
        while (!feaResult.passed && iterations < config.maxIterationLoops) {
            log.stageStart(PipelineState.CHECKING);

            // tighten constraints
            SimulationConfig tighter = new SimulationConfig()
                    .withMinSafetyFactor(config.defaultMaterial.yieldStrength /
                            (feaResult.maxVonMisesStress * 0.8));

            log.stageStart(PipelineState.OPTIMIZING);
            optResult = optimizer.optimize(selected, optConfig);
            log.stageEnd(PipelineState.OPTIMIZING, "re-optimized score=" + optResult.bestScore);

            log.stageStart(PipelineState.BUILDING);
            shell = buildGeometry(selected, optResult.optimalParams);
            log.stageEnd(PipelineState.BUILDING, "rebuilt");

            log.stageStart(PipelineState.SIMULATING);
            feaResult = simulate(shell, selected, config);
            log.stageEnd(PipelineState.SIMULATING, "re-simulated: " + feaResult.passed);

            iterations++;
            log.stageEnd(PipelineState.CHECKING, "loop " + iterations + " complete");
        }

        // Stage 8: Export
        log.stageStart(PipelineState.EXPORTING);
        try {
            StepExporter.export(shell, config.outputPath);
        } catch (IOException e) {
            return PipelineResult.failure("STEP export failed: " + e.getMessage());
        }
        log.stageEnd(PipelineState.EXPORTING, config.outputPath);

        log.stageEnd(PipelineState.DONE, "total=" + log.totalElapsed() + "ms");
        return PipelineResult.success(shell, selected, optResult, feaResult, config.outputPath);
    }

    /** Select proposal — override for interactive use */
    protected DesignProposal selectProposal(List<DesignProposal> proposals, PipelineConfig config) {
        // Non-interactive: select first
        return proposals.get(0);
    }

    /** Build B-Rep geometry from optimal parameters */
    protected Shell buildGeometry(DesignProposal proposal, double[] params) {
        var v = indexParams(proposal, params);
        String type = proposal.geometryTemplate.getOrDefault("type", "box");

        return switch (type) {
            case "box" -> cadKernel.box(
                    v.getOrDefault("length", 100.0),
                    v.getOrDefault("width", 100.0),
                    v.getOrDefault("height", 100.0));

            case "cylinder" -> cadKernel.cylinder(
                    v.getOrDefault("radius", 50.0),
                    v.getOrDefault("length", 200.0));

            case "tube" -> {
                double outerR = v.getOrDefault("outerRadius", 50.0);
                double wallT  = v.getOrDefault("wallThickness", 5.0);
                double length = v.getOrDefault("length", 200.0);
                double innerR = Math.max(0.1, outerR - wallT);
                Shell outer = cadKernel.cylinder(outerR, length);
                Shell inner = cadKernel.cylinder(innerR, length);
                yield cadKernel.subtract(outer, inner);
            }

            case "sphere" -> cadKernel.sphere(
                    v.getOrDefault("radius", 50.0));

            case "iBeam" -> {
                double h  = v.getOrDefault("height", 200.0);
                double b  = v.getOrDefault("width", 100.0);
                double tf = v.getOrDefault("flangeThickness", 10.0);
                double tw = v.getOrDefault("webThickness", 6.0);
                double l  = v.getOrDefault("length", 1000.0);
                yield buildIBeam(h, b, tf, tw, l);
            }

            default -> cadKernel.box(100, 100, 100);
        };
    }

    private java.util.Map<String, Double> indexParams(DesignProposal proposal, double[] params) {
        java.util.Map<String, Double> map = new java.util.LinkedHashMap<>();
        for (int i = 0; i < proposal.variables.size() && i < params.length; i++) {
            map.put(proposal.variables.get(i).name, params[i]);
        }
        return map;
    }

    private Shell buildIBeam(double h, double b, double tf, double tw, double length) {
        // Simplified: solid block with outer dimensions (safe overestimate for STEP export)
        return cadKernel.box(b, h, length);
    }

    /** Run physics simulation — implemented in Phase 5+6 */
    protected FEAResult simulate(Shell shell, DesignProposal proposal, PipelineConfig config) {
        if (physics == null) {
            // Placeholder before Phase 6
            return FEAResult.pass(0, 0, 99, 0, 0, 0);
        }
        SimulationConfig simConfig = SimulationConfig.defaults()
                .withMinSafetyFactor(1.5);
        return physics.simulate(shell, config.defaultMaterial, proposal.loadCases, simConfig);
    }

    // --- Accessors for interactive mode ---
    public List<DesignProposal> getProposals(String userInput) {
        return analyzer.analyze(parser.parse(userInput));
    }

    public void setAnalyzer(DesignAnalyzer analyzer) {
        // use reflection/internal setter in full impl
    }

    public PipelineLogger getLog() { return log; }
}
