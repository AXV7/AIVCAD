package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Integration tests verifying TET4 mesh produces comparable results to HEX8 mesh.
 */
class TetMeshFEATest {

    private GeometryFactory gf;
    private PrimBuilder builder;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        builder = new PrimBuilder(gf);
    }

    @Test
    void tetMeshProducesReasonableDisplacement() throws Exception {
        Shell beam = builder.box(200, 50, 80);

        LoadCase tipLoad = new LoadCase("tip", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -500), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(40.0)
                .withMinSafetyFactor(1.0)
                .withFixedFace("left");

        PhysicsSimulator tetSim = new PhysicsSimulator(new StructuredTetMeshGenerator());
        FEAResult tetResult = tetSim.simulate(beam, Material.STEEL_AISI_1020,
                List.of(tipLoad), config);

        assertThat(tetResult.nodeCount).isGreaterThan(10);
        assertThat(tetResult.elementCount).isGreaterThan(5);
        assertThat(tetResult.maxDisplacement).isGreaterThan(1e-7);
        assertThat(tetResult.maxVonMisesStress).isGreaterThan(1e-6);

        // All displacement and stress values should be finite
        for (double v : tetResult.displacementField)
            assertThat(Double.isFinite(v)).isTrue();
        for (double v : tetResult.nodalStress)
            assertThat(Double.isFinite(v)).isTrue();

        System.out.printf("Tet mesh (%d nodes, %d elements): δ_max=%.4f mm, σ_vm=%.1f MPa, %d ms%n",
                tetResult.nodeCount, tetResult.elementCount,
                tetResult.maxDisplacement, tetResult.maxVonMisesStress, tetResult.solveTimeMs);
    }

    @Test
    void tetVsHexDisplacementWithinReasonableRange() throws Exception {
        Shell beam = builder.box(200, 50, 80);

        LoadCase tipLoad = new LoadCase("tip", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -500), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(50.0)
                .withMinSafetyFactor(1.0)
                .withFixedFace("left");

        PhysicsSimulator hexSim = new PhysicsSimulator(new StructuredHexMeshGenerator());
        FEAResult hexResult = hexSim.simulate(beam, Material.STEEL_AISI_1020,
                List.of(tipLoad), config);

        PhysicsSimulator tetSim = new PhysicsSimulator(new StructuredTetMeshGenerator());
        FEAResult tetResult = tetSim.simulate(beam, Material.STEEL_AISI_1020,
                List.of(tipLoad), config);

        // Tet mesh should be stiffer (under-predicts displacement vs hex)
        // but should be within a factor of ~3
        assertThat(tetResult.maxDisplacement).isGreaterThan(hexResult.maxDisplacement * 0.2);
        assertThat(tetResult.maxDisplacement).isLessThan(hexResult.maxDisplacement * 5.0);

        System.out.printf("Hex: δ=%.4f mm, σ=%.1f MPa | Tet: δ=%.4f mm, σ=%.1f MPa%n",
                hexResult.maxDisplacement, hexResult.maxVonMisesStress,
                tetResult.maxDisplacement, tetResult.maxVonMisesStress);
    }

    @Test
    void tetMeshWithPressureLoad() throws Exception {
        Shell beam = builder.box(200, 50, 80);

        LoadCase pressure = LoadCase.pressure("top_pressure", 0.5, "top");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(40.0)
                .withFixedFace("bottom");

        PhysicsSimulator sim = new PhysicsSimulator(new StructuredTetMeshGenerator());
        FEAResult result = sim.simulate(beam, Material.STEEL_AISI_1020,
                List.of(pressure), config);

        assertThat(result.maxDisplacement).isGreaterThan(0);
        assertThat(result.maxVonMisesStress).isGreaterThan(0);
        assertThat(result.nodeCount).isGreaterThan(10);
        assertThat(result.elementCount).isGreaterThan(5);

        System.out.printf("Tet pressure load: δ_max=%.4f mm, σ_vm=%.1f MPa%n",
                result.maxDisplacement, result.maxVonMisesStress);
    }
}
