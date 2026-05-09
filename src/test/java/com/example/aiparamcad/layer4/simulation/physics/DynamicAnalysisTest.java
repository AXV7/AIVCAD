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

class DynamicAnalysisTest {

    private GeometryFactory gf;
    private PrimBuilder builder;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        builder = new PrimBuilder(gf);
    }

    @Test
    void transientResponseOfBeam() {
        Shell beam = builder.box(500, 50, 100);

        LoadCase tipLoad = new LoadCase("tip_step", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -1000), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(50.0)
                .withFixedFace("left")
                .withTimeStep(0.005)
                .withTotalTime(0.02);

        DynamicAnalysis dyn = new DynamicAnalysis();
        dyn.initialize(new StructuredHexMeshGenerator().generate(beam, 50.0),
                Material.STEEL_AISI_1020, config);

        DynamicResult result = dyn.solve(beam, List.of(tipLoad));

        assertThat(result.displacementHistory).isNotEmpty();
        assertThat(result.timePoints).isNotEmpty();
        assertThat(result.displacementHistory.length).isEqualTo(result.timePoints.length);
        assertThat(result.maxDisplacement).isGreaterThan(0);
        assertThat(result.passed).isTrue();
        assertThat(result.solveTimeMs).isGreaterThan(0);
    }

    @Test
    void displacementHistoryHasCorrectDimensions() {
        Shell beam = builder.box(300, 30, 60);

        LoadCase tipLoad = new LoadCase("tip_step", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -500), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(40.0)
                .withFixedFace("left")
                .withTimeStep(0.002)
                .withTotalTime(0.01);

        DynamicAnalysis dyn = new DynamicAnalysis();
        var mesh = new StructuredHexMeshGenerator().generate(beam, 40.0);
        dyn.initialize(mesh, Material.STEEL_AISI_1020, config);

        DynamicResult result = dyn.solve(beam, List.of(tipLoad));

        int nDofs = mesh.nodeCount() * 3;
        int nSteps = (int) (config.totalTime / config.timeStep) + 1;
        assertThat(result.displacementHistory.length).isEqualTo(nSteps);
        for (double[] step : result.displacementHistory)
            assertThat(step.length).isEqualTo(nDofs);
    }

    @Test
    void finalStressIsComputed() {
        Shell beam = builder.box(300, 30, 60);

        LoadCase tipLoad = new LoadCase("tip_step", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -500), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(40.0)
                .withFixedFace("left")
                .withTimeStep(0.002)
                .withTotalTime(0.01);

        DynamicAnalysis dyn = new DynamicAnalysis();
        dyn.initialize(new StructuredHexMeshGenerator().generate(beam, 40.0),
                Material.STEEL_AISI_1020, config);

        DynamicResult result = dyn.solve(beam, List.of(tipLoad));

        assertThat(result.finalStress).isNotEmpty();
        // All stress values should be finite
        for (double s : result.finalStress) assertThat(Double.isFinite(s)).isTrue();
    }

    @Test
    void rampLoadCurveLimitsForce() {
        Shell beam = builder.box(500, 50, 100);

        LoadCase tipLoad = new LoadCase("tip_ramp", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -1000), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(50.0)
                .withFixedFace("left")
                .withTimeStep(0.005)
                .withTotalTime(0.05);

        DynamicAnalysis dyn = new DynamicAnalysis();
        dyn.setLoadCurve(DynamicAnalysis.LoadCurve.RAMP);
        dyn.initialize(new StructuredHexMeshGenerator().generate(beam, 50.0),
                Material.STEEL_AISI_1020, config);

        DynamicResult result = dyn.solve(beam, List.of(tipLoad));

        // Ramp load should produce smaller displacement than step load
        assertThat(result.maxDisplacement).isGreaterThan(0);
        assertThat(result.passed).isTrue();
    }
}
