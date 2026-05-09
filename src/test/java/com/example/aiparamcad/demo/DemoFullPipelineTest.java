package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer1.analysis.DesignAnalyzer;
import com.example.aiparamcad.layer1.analysis.DesignDomain;
import com.example.aiparamcad.layer1.analysis.DesignProposal;
import com.example.aiparamcad.layer4.simulation.Material;
import com.example.aiparamcad.pipeline.PipelineResult;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DemoFullPipelineTest {

    @Test
    void executeOnceExportsStepWithInjectedAnalyzer() throws Exception {
        Path output = Path.of("test-output", "demo_full_pipeline_test.step");
        Files.deleteIfExists(output);

        DesignAnalyzer analyzer = req -> List.of(DesignProposal.of("Injected Box", DesignDomain.GENERAL_3D)
                .withDescription("Small deterministic box for full pipeline smoke test")
                .withMaterial(Material.STEEL_AISI_1020)
                .withGeometryTemplate("type", "box"));

        PipelineResult result = DemoFullPipeline.executeOnce(
                "design a small test block",
                output.toString(),
                analyzer,
                false);

        assertThat(result.success).isTrue();
        assertThat(result.outputPath).isEqualTo(output.toString());
        assertThat(Files.exists(output)).isTrue();
        assertThat(Files.readString(output)).contains("ISO-10303-21", "MANIFOLD_SOLID_BREP");
    }
}
