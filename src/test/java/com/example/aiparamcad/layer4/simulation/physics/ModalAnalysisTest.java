package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.StructuredHexMeshGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class ModalAnalysisTest {

    private GeometryFactory gf;
    private PrimBuilder builder;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        builder = new PrimBuilder(gf);
    }

    @Test
    void beamNaturalFrequencies() {
        Shell beam = builder.box(500, 50, 100);

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(50.0)
                .withFixedFace("left")
                .withNumModes(3);

        ModalAnalysis modal = new ModalAnalysis();
        modal.initialize(new StructuredHexMeshGenerator().generate(beam, 50.0),
                Material.STEEL_AISI_1020, config);

        ModalResult result = modal.solve(beam, List.of());

        assertThat(result.frequencies.length).isEqualTo(config.numModes);
        assertThat(result.modeShapes.length).isEqualTo(config.numModes);
        assertThat(result.solveTimeMs).isGreaterThan(0);
        assertThat(result.passed).isTrue();
    }

    @Test
    void frequenciesArePositiveAndSorted() {
        Shell beam = builder.box(300, 30, 60);

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(30.0)
                .withFixedFace("left")
                .withNumModes(5);

        ModalAnalysis modal = new ModalAnalysis();
        modal.initialize(new StructuredHexMeshGenerator().generate(beam, 30.0),
                Material.STEEL_AISI_1020, config);

        ModalResult result = modal.solve(beam, List.of());

        for (double f : result.frequencies) assertThat(f).isGreaterThan(0);
        for (int i = 1; i < result.frequencies.length; i++)
            assertThat(result.frequencies[i]).isGreaterThanOrEqualTo(result.frequencies[i - 1]);
    }

    @Test
    void modeShapesMatchDofCount() {
        Shell beam = builder.box(200, 40, 80);

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(40.0)
                .withFixedFace("left")
                .withNumModes(2);

        ModalAnalysis modal = new ModalAnalysis();
        var mesh = new StructuredHexMeshGenerator().generate(beam, 40.0);
        modal.initialize(mesh, Material.STEEL_AISI_1020, config);

        ModalResult result = modal.solve(beam, List.of());

        int expectedDofs = mesh.nodeCount() * 3;
        for (double[] shape : result.modeShapes)
            assertThat(shape.length).isEqualTo(expectedDofs);

        assertThat(result.maxDisplacement).isGreaterThan(0);
    }

    @Test
    void aluminumLowerFrequencyThanSteel() {
        Shell beam = builder.box(500, 50, 100);

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(60.0)
                .withFixedFace("left")
                .withNumModes(2);

        ModalAnalysis modal = new ModalAnalysis();

        var mesh = new StructuredHexMeshGenerator().generate(beam, 60.0);
        modal.initialize(mesh, Material.STEEL_AISI_1020, config);
        ModalResult steelResult = modal.solve(beam, List.of());

        modal.initialize(mesh, Material.AL_6061_T6, config);
        ModalResult alResult = modal.solve(beam, List.of());

        // Aluminum has lower stiffness-to-density ratio → lower natural frequencies
        assertThat(alResult.frequencies[0])
                .isLessThan(steelResult.frequencies[0]);
    }
}
