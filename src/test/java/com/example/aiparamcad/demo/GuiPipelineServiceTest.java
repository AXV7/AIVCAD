package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer1.analysis.DesignAnalyzer;
import com.example.aiparamcad.layer1.analysis.DesignDomain;
import com.example.aiparamcad.layer1.analysis.DesignProposal;
import com.example.aiparamcad.layer2.optimization.VariableDefinition;
import com.example.aiparamcad.layer4.simulation.Material;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GuiPipelineServiceTest {

    @Test
    void runDesignReturnsGuiFriendlyResponseAndStepDownload() throws Exception {
        Path outputDir = Path.of("test-output", "gui-service");
        Files.createDirectories(outputDir);

        DesignAnalyzer analyzer = req -> List.of(DesignProposal.of("GUI Box Beam", DesignDomain.GENERAL_3D)
                .withDescription("Deterministic geometry for GUI service test")
                .withMaterial(Material.STEEL_AISI_1020)
                .withGeometryTemplate("type", "box")
                .withVariable(new VariableDefinition("length", 80, 80, 80, 1))
                .withVariable(new VariableDefinition("width", 30, 30, 30, 1))
                .withVariable(new VariableDefinition("height", 20, 20, 20, 1)));

        GuiPipelineService service = new GuiPipelineService(analyzer, outputDir, false);

        GuiPipelineService.GuiRunResponse response = service.runDesign("design a compact beam", false);

        assertThat(response.success).isTrue();
        assertThat(response.title).isEqualTo("GUI Box Beam");
        assertThat(response.geometryType).isEqualTo("box");
        assertThat(response.stepFile).endsWith(".step");
        assertThat(response.stepDownloadUrl).startsWith("/outputs/");
        assertThat(Files.exists(outputDir.resolve(response.stepFile))).isTrue();
        assertThat(response.parameters).containsKeys("length", "width", "height");
    }
}
