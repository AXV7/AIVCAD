package com.example.aiparamcad.pipeline;

import com.example.aiparamcad.layer1.analysis.DesignProposal;
import com.example.aiparamcad.layer2.optimization.OptimizationResult;
import com.example.aiparamcad.layer4.simulation.FEAResult;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

/** 流水线最终产出 */
public class PipelineResult {
    public Shell finalShell;
    public DesignProposal selectedProposal;
    public OptimizationResult optimization;
    public FEAResult validation;
    public String outputPath;
    public boolean success;
    public String message;

    public static PipelineResult success(Shell shell, DesignProposal proposal,
                                          OptimizationResult opt, FEAResult fea, String path) {
        PipelineResult r = new PipelineResult();
        r.finalShell = shell;
        r.selectedProposal = proposal;
        r.optimization = opt;
        r.validation = fea;
        r.outputPath = path;
        r.success = true;
        r.message = "Pipeline completed successfully → " + path;
        return r;
    }

    public static PipelineResult failure(String reason) {
        PipelineResult r = new PipelineResult();
        r.success = false;
        r.message = reason;
        return r;
    }

    @Override
    public String toString() {
        if (!success) return "FAILED: " + message;
        StringBuilder sb = new StringBuilder();
        sb.append("=== Pipeline Result ===\n");
        sb.append("Status: ").append(success ? "SUCCESS" : "FAILED").append("\n");
        sb.append("Output: ").append(outputPath).append("\n");
        if (optimization != null) {
            sb.append("Optimization: score=").append(String.format("%.1f", optimization.bestScore))
              .append(", iterations=").append(optimization.iterationsUsed).append("\n");
        }
        if (validation != null) {
            sb.append("FEA: SF=").append(String.format("%.2f", validation.safetyFactor))
              .append(", σ_max=").append(String.format("%.1f", validation.maxVonMisesStress))
              .append("MPa, ").append(validation.passed ? "PASS" : "FAIL").append("\n");
        }
        return sb.toString();
    }
}
