package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer1.analysis.DesignAnalyzer;
import com.example.aiparamcad.layer2.optimization.VariableDefinition;
import com.example.aiparamcad.pipeline.PipelineResult;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

public class GuiPipelineService {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final DesignAnalyzer analyzer;
    private final Path outputDir;
    private final boolean defaultRunFea;

    public GuiPipelineService(DesignAnalyzer analyzer, Path outputDir, boolean defaultRunFea) {
        this.analyzer = analyzer;
        this.outputDir = outputDir;
        this.defaultRunFea = defaultRunFea;
    }

    public GuiRunResponse runDesign(String requirement, boolean runFea) {
        String safeName = "gui_pipeline_" + LocalDateTime.now().format(FILE_TS) + ".step";
        Path outputPath = outputDir.resolve(safeName);
        PipelineResult result = DemoFullPipeline.executeOnce(
                requirement,
                outputPath.toString(),
                analyzer,
                runFea || defaultRunFea);
        return GuiRunResponse.from(result, safeName);
    }

    public static class GuiRunResponse {
        public boolean success;
        public String message;
        public String title;
        public String domain;
        public String material;
        public String geometryType;
        public double score;
        public int iterations;
        public double safetyFactor;
        public double maxStress;
        public boolean feaPassed;
        public String stepFile;
        public String stepDownloadUrl;
        public Map<String, Double> parameters = new LinkedHashMap<>();

        static GuiRunResponse from(PipelineResult result, String stepFile) {
            GuiRunResponse response = new GuiRunResponse();
            response.success = result.success;
            response.message = result.message;
            response.stepFile = stepFile;
            response.stepDownloadUrl = "/outputs/" + stepFile;

            if (result.selectedProposal != null) {
                response.title = result.selectedProposal.title;
                response.domain = result.selectedProposal.domain.name();
                response.material = result.selectedProposal.recommendedMaterial.name;
                response.geometryType = result.selectedProposal.geometryTemplate.getOrDefault("type", "box");
            }

            if (result.optimization != null) {
                response.score = result.optimization.bestScore;
                response.iterations = result.optimization.iterationsUsed;
                if (result.selectedProposal != null && result.optimization.optimalParams != null) {
                    for (int i = 0; i < result.selectedProposal.variables.size()
                            && i < result.optimization.optimalParams.length; i++) {
                        VariableDefinition variable = result.selectedProposal.variables.get(i);
                        response.parameters.put(variable.name, result.optimization.optimalParams[i]);
                    }
                }
            }

            if (result.validation != null) {
                response.safetyFactor = result.validation.safetyFactor;
                response.maxStress = result.validation.maxVonMisesStress;
                response.feaPassed = result.validation.passed;
            }

            return response;
        }
    }
}
