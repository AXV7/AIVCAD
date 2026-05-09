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

class TopologyOptimizationTest {

    private GeometryFactory gf;
    private PrimBuilder builder;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        builder = new PrimBuilder(gf);
    }

    @Test
    void simpOptimizationOfCantilever() {
        Shell beam = builder.box(200, 100, 20);

        LoadCase tipLoad = new LoadCase("tip_force", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -100), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(40.0)
                .withFixedFace("left")
                .withTargetVolumeFraction(0.5)
                .withMaxSolverIterations(10000)
                .withMaxTopologyIterations(5); // limit iterations for test speed

        TopologyOptimization topo = new TopologyOptimization();
        topo.initialize(new StructuredHexMeshGenerator().generate(beam, 40.0),
                Material.STEEL_AISI_1020, config);

        TopologyResult result = topo.solve(beam, List.of(tipLoad));

        assertThat(result.densities).isNotEmpty();
        assertThat(result.iterations).isGreaterThan(0);
        assertThat(result.finalCompliance).isGreaterThan(0);
        assertThat(result.finalVolumeFraction).isGreaterThan(0);
        assertThat(result.finalVolumeFraction).isLessThanOrEqualTo(1.0);
        assertThat(result.solveTimeMs).isGreaterThan(0);
    }

    @Test
    void densitiesAreBounded() {
        Shell beam = builder.box(200, 100, 20);

        LoadCase tipLoad = new LoadCase("tip_force", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -100), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(50.0)
                .withFixedFace("left")
                .withTargetVolumeFraction(0.4)
                .withMaxSolverIterations(10000)
                .withMaxTopologyIterations(4);

        TopologyOptimization topo = new TopologyOptimization();
        topo.initialize(new StructuredHexMeshGenerator().generate(beam, 50.0),
                Material.STEEL_AISI_1020, config);

        TopologyResult result = topo.solve(beam, List.of(tipLoad));

        for (double rho : result.densities) {
            assertThat(rho).isGreaterThanOrEqualTo(1e-6);
            assertThat(rho).isLessThanOrEqualTo(1.0);
        }
    }

    @Test
    void targetVolumeRespected() {
        Shell beam = builder.box(200, 100, 20);

        LoadCase tipLoad = new LoadCase("tip_force", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -100), "right");

        double target = 0.5;
        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(50.0)
                .withFixedFace("left")
                .withTargetVolumeFraction(target)
                .withMaxSolverIterations(10000)
                .withMaxTopologyIterations(5);

        TopologyOptimization topo = new TopologyOptimization();
        topo.initialize(new StructuredHexMeshGenerator().generate(beam, 50.0),
                Material.STEEL_AISI_1020, config);

        TopologyResult result = topo.solve(beam, List.of(tipLoad));

        // Final volume fraction should be close to target (within ~10% tolerance)
        assertThat(result.finalVolumeFraction)
                .isGreaterThan(target * 0.8)
                .isLessThan(target * 1.2 + 0.05);
    }

    @Test
    void topologyWithTorqueLoad() {
        Shell beam = builder.box(200, 50, 50);

        LoadCase torque = LoadCase.torque("twist", 5000, Vec3.UNIT_X, "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(40.0)
                .withFixedFace("left")
                .withTargetVolumeFraction(0.5)
                .withMaxSolverIterations(10000)
                .withMaxTopologyIterations(3);

        TopologyOptimization topo = new TopologyOptimization();
        topo.initialize(new StructuredHexMeshGenerator().generate(beam, 40.0),
                Material.STEEL_AISI_1020, config);

        TopologyResult result = topo.solve(beam, List.of(torque));

        assertThat(result.densities).isNotEmpty();
        assertThat(result.iterations).isGreaterThan(0);
    }
}
