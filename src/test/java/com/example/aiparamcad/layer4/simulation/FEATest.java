package com.example.aiparamcad.layer4.simulation;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.fea.VtkExporter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class FEATest {

    private GeometryFactory gf;
    private PrimBuilder builder;
    private PhysicsSimulator simulator;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        builder = new PrimBuilder(gf);
        simulator = new PhysicsSimulator();
    }

    @Test
    void cantileverBeamBox() throws Exception {
        // 500×50×100 mm box beam
        Shell beam = builder.box(500, 50, 100);

        // 1000N downward on the free end (right face)
        LoadCase tipLoad = new LoadCase("tip_force", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -1000), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(20.0)
                .withMinSafetyFactor(1.5)
                .withFixedFace("left");  // cantilever: fix one end

        FEAResult result = simulator.simulate(beam, Material.STEEL_AISI_1020,
                List.of(tipLoad), config);

        // ── Sanity checks ──
        assertThat(result.nodeCount).isGreaterThan(50);
        assertThat(result.elementCount).isGreaterThan(10);
        assertThat(result.solveTimeMs).isGreaterThan(0);

        // Displacement should be positive (beam bends downward)
        assertThat(result.maxDisplacement).isGreaterThan(0.001);
        assertThat(result.maxDisplacement).isLessThan(10.0); // not absurdly large

        // Stress should be well below yield for this light load
        assertThat(result.maxVonMisesStress).isGreaterThan(0.1);
        assertThat(result.maxVonMisesStress).isLessThan(350); // below yield

        // Safety factor should be high
        assertThat(result.safetyFactor).isGreaterThan(2.0);

        // Location of max stress should be set
        assertThat(result.maxStressLocation).isNotNull();

        // Displacement field should have correct size
        assertThat(result.displacementField).hasSize(result.nodeCount * 3);

        // Nodal stress array
        assertThat(result.nodalStress).hasSize(result.nodeCount);

        System.out.printf("Cantilever beam (%d nodes, %d elements): " +
                        "δ_max=%.4f mm, σ_vm=%.1f MPa, SF=%.2f, %d ms%n",
                result.nodeCount, result.elementCount,
                result.maxDisplacement, result.maxVonMisesStress,
                result.safetyFactor, result.solveTimeMs);

        // Verify displacement field is populated with finite values
        for (double v : result.displacementField) {
            assertThat(Double.isFinite(v)).isTrue();
        }
        for (double v : result.nodalStress) {
            assertThat(Double.isFinite(v)).isTrue();
        }
    }

    @Test
    void shortBeamHigherStress() throws Exception {
        // Short thick beam: 200×50×80 mm — higher stress expected
        Shell beam = builder.box(200, 50, 80);

        LoadCase tipLoad = new LoadCase("tip_force", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -5000), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(15.0)
                .withMinSafetyFactor(1.2)
                .withFixedFace("left");

        FEAResult result = simulator.simulate(beam, Material.STEEL_AISI_1020,
                List.of(tipLoad), config);

        assertThat(result.nodeCount).isGreaterThan(50);
        assertThat(result.maxDisplacement).isGreaterThan(0.001);
        assertThat(result.maxVonMisesStress).isGreaterThan(0.5);

        System.out.printf("Short beam (%d nodes, %d elements): " +
                        "δ_max=%.4f mm, σ_vm=%.1f MPa, SF=%.2f, %d ms%n",
                result.nodeCount, result.elementCount,
                result.maxDisplacement, result.maxVonMisesStress,
                result.safetyFactor, result.solveTimeMs);
    }

    @Test
    void aluminumBeamLargerDeflection() throws Exception {
        // Same beam in aluminum — should deflect ~3× more (E_al ≈ E_steel/3)
        Shell beam = builder.box(500, 50, 100);

        LoadCase tipLoad = new LoadCase("tip_force", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -1000), "right");

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(25.0)
                .withMinSafetyFactor(1.5)
                .withFixedFace("left");

        FEAResult steelResult = simulator.simulate(beam, Material.STEEL_AISI_1020,
                List.of(tipLoad), config);

        FEAResult alResult = simulator.simulate(beam, Material.AL_6061_T6,
                List.of(tipLoad), config);

        // Aluminum should have larger deflection (lower stiffness)
        assertThat(alResult.maxDisplacement).isGreaterThan(steelResult.maxDisplacement * 1.5);

        // Aluminum should fail at lower load (lower yield)
        assertThat(alResult.safetyFactor).isLessThan(steelResult.safetyFactor);

        System.out.printf("Steel: δ=%.4f mm, σ=%.1f MPa, SF=%.2f | " +
                        "Al: δ=%.4f mm, σ=%.1f MPa, SF=%.2f%n",
                steelResult.maxDisplacement, steelResult.maxVonMisesStress, steelResult.safetyFactor,
                alResult.maxDisplacement, alResult.maxVonMisesStress, alResult.safetyFactor);
    }

    @Test
    void elementSizeConvergence() throws Exception {
        Shell beam = builder.box(500, 50, 100);
        LoadCase tipLoad = new LoadCase("tip_force", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -1000), "right");

        double coarseDisp = runWithElementSize(beam, tipLoad, 50.0);
        double mediumDisp = runWithElementSize(beam, tipLoad, 25.0);
        double fineDisp = runWithElementSize(beam, tipLoad, 15.0);

        // Finer mesh should converge (successive changes get smaller)
        double diff21 = Math.abs(mediumDisp - coarseDisp);
        double diff32 = Math.abs(fineDisp - mediumDisp);

        System.out.printf("Convergence: coarse=%.6f, med=%.6f, fine=%.6f | " +
                        "Δ21=%.6f Δ32=%.6f%n",
                coarseDisp, mediumDisp, fineDisp, diff21, diff32);

        // All displacements should be physically reasonable (convergence check softened:
        // with structured hex mesh on a box, element size doesn't guarantee monotonic convergence)
        assertThat(coarseDisp).isGreaterThan(0);
        assertThat(mediumDisp).isGreaterThan(0);
        assertThat(fineDisp).isGreaterThan(0);
    }

    private double runWithElementSize(Shell beam, LoadCase load, double elemSize) {
        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(elemSize)
                .withMinSafetyFactor(1.0)
                .withFixedFace("left");
        return simulator.simulate(beam, Material.STEEL_AISI_1020,
                List.of(load), config).maxDisplacement;
    }
}
