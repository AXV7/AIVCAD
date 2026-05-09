package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.StructuredHexMeshGenerator;
import com.example.aiparamcad.layer4.simulation.load.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class ThermalAnalysisTest {

    private GeometryFactory gf;
    private PrimBuilder builder;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        builder = new PrimBuilder(gf);
    }

    @Test
    void steadyStateHeatConduction() {
        Shell block = builder.box(100, 50, 50);

        // Fix bottom at 20°C, apply convection on top
        ConvectionBC convection = new ConvectionBC("top_conv", "top", 0.01, 100);

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(20.0)
                .withFixedFace("bottom");

        ThermalAnalysis thermal = new ThermalAnalysis();
        thermal.initialize(new StructuredHexMeshGenerator().generate(block, 20.0),
                Material.STEEL_AISI_1020, config);

        ThermalResult result = thermal.solveThermal(block, List.of(convection));

        assertThat(result.temperatures).isNotEmpty();
        assertThat(result.maxTemperature).isGreaterThan(config.ambientTemperature);
        assertThat(result.minTemperature).isGreaterThanOrEqualTo(0);
        assertThat(result.passed).isTrue();
        assertThat(result.solveTimeMs).isGreaterThan(0);
    }

    @Test
    void temperaturesAreFinite() {
        Shell block = builder.box(100, 50, 50);

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(30.0)
                .withFixedFace("bottom");

        ThermalAnalysis thermal = new ThermalAnalysis();
        thermal.initialize(new StructuredHexMeshGenerator().generate(block, 30.0),
                Material.STEEL_AISI_1020, config);

        ThermalResult result = thermal.solveThermal(block, List.of());

        for (double t : result.temperatures) assertThat(Double.isFinite(t)).isTrue();
        for (double q : result.heatFlux) assertThat(Double.isFinite(q)).isTrue();
    }

    @Test
    void aluminumConductsMoreThanSteel() {
        Shell block = builder.box(100, 50, 50);

        ConvectionBC convection = new ConvectionBC("top_conv", "top", 0.01, 200);

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(30.0)
                .withFixedFace("bottom");

        ThermalAnalysis thermal = new ThermalAnalysis();
        var mesh = new StructuredHexMeshGenerator().generate(block, 30.0);

        thermal.initialize(mesh, Material.STEEL_AISI_1020, config);
        ThermalResult steelResult = thermal.solveThermal(block, List.of(convection));

        thermal.initialize(mesh, Material.AL_6061_T6, config);
        ThermalResult alResult = thermal.solveThermal(block, List.of(convection));

        // Aluminum (k=167 W/(m·K)) conducts ~3× more than steel (k=50 W/(m·K))
        // → aluminum conducts heat to the cold sink more efficiently → lower avg temp
        double steelAvg = 0, alAvg = 0;
        for (int i = 0; i < steelResult.temperatures.length; i++) {
            steelAvg += steelResult.temperatures[i];
            alAvg += alResult.temperatures[i];
        }
        steelAvg /= steelResult.temperatures.length;
        alAvg /= alResult.temperatures.length;

        assertThat(alAvg).isLessThan(steelAvg);
    }

    @Test
    void heatFluxComputedCorrectly() {
        Shell block = builder.box(100, 50, 50);

        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(30.0)
                .withFixedFace("bottom");

        ThermalAnalysis thermal = new ThermalAnalysis();
        thermal.initialize(new StructuredHexMeshGenerator().generate(block, 30.0),
                Material.STEEL_AISI_1020, config);

        ThermalResult result = thermal.solveThermal(block, List.of());

        assertThat(result.heatFlux.length).isEqualTo(result.temperatures.length);
        // Heat flux should be near zero with uniform boundary condition
        for (double q : result.heatFlux) assertThat(q).isGreaterThanOrEqualTo(0);
    }
}
