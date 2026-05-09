package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.physics.*;

import java.io.File;
import java.util.*;

/**
 * 3-stage stepped shaft multi-physics demo.
 *
 * Shaft: r=20mm (z=0..50), r=30mm (z=50..120), r=15mm (z=120..180)
 * Material: Steel AISI 1020
 *
 * Loads:
 *   1. FORCE: 2000N -Y on outer_seg1 (bending)
 *   2. TORQUE: 50000 N·mm on outer_seg1 about Z
 *   3. PRESSURE: 5 MPa on outer_seg0
 *
 * Physics:
 *   - Structural: displacement, von Mises stress, safety factor
 *   - Thermal: T=100°C fixed at bottom, convection on outer surface
 *   - Modal: first 5 natural frequencies
 *   - Fatigue: cycles to failure from structural stress
 */
public class DemoMultiPhysics {

    public static void main(String[] args) throws Exception {
        System.out.println("=== AI-ParamCAD 多物理场仿真 — 3级阶梯主轴 ===");
        System.out.println();

        // ── Build stepped shaft ──
        GeometryFactory gf = new GeometryFactory();
        PrimBuilder builder = new PrimBuilder(gf);

        // r=20mm (z=0..50), r=30mm (z=50..120), r=15mm (z=120..180)
        double[][] segments = {
                {20, 0, 50},
                {30, 50, 120},
                {15, 120, 180}
        };
        Shell shaft = builder.steppedShaft(segments);
        System.out.printf("Stepped shaft: %d faces, closed=%s%n", shaft.faceCount(), shaft.isClosed());

        // ── Mesh ──
        SteppedShaftHexMeshGenerator meshGen = new SteppedShaftHexMeshGenerator();
        Mesh mesh = meshGen.generate(shaft, 5.0);
        System.out.printf("Mesh: %d nodes, %d elements%n", mesh.nodeCount(), mesh.elementCount());
        System.out.println("Boundary sets: " + mesh.boundaryNodeSets.keySet());

        // ── Configuration ──
        Material mat = Material.STEEL_AISI_1020;
        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(5.0)
                .withMinSafetyFactor(1.5)
                .withFixedFace("bottom")
                .withNumModes(5);

        // ── Load cases ──
        List<LoadCase> loads = new ArrayList<>();
        // Bending force on outer of segment 1 (middle thick section) in -Y
        loads.add(new LoadCase("bending", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, -2000, 0), "outer_seg1"));
        // Torque about Z on outer of segment 0
        loads.add(LoadCase.torque("torque", 50000, Vec3.UNIT_Z, "outer_seg0"));
        // Pressure on outer of segment 0
        loads.add(LoadCase.pressure("pressure", 5.0, "outer_seg0"));

        System.out.println("\n荷载:");
        for (LoadCase lc : loads) System.out.println("  " + lc);

        // ═══════════════════════════════════════════
        // 1. STRUCTURAL FEA
        // ═══════════════════════════════════════════
        System.out.println("\n--- 1. 结构静力学 ---");
        PhysicsSimulator sim = new PhysicsSimulator(meshGen);
        FEAResult feaResult = sim.simulate(shaft, mat, loads, config);

        System.out.printf("  δ_max = %.4f mm%n", feaResult.maxDisplacement);
        System.out.printf("  σ_vm  = %.1f MPa (屈服 %.0f MPa)%n",
                feaResult.maxVonMisesStress, mat.yieldStrength);
        System.out.printf("  安全系数 = %.2f%n", feaResult.safetyFactor);
        System.out.printf("  求解耗时 = %d ms%n", feaResult.solveTimeMs);

        // ═══════════════════════════════════════════
        // 2. THERMAL
        // ═══════════════════════════════════════════
        System.out.println("\n--- 2. 热传导 ---");
        ThermalAnalysis thermal = new ThermalAnalysis();
        thermal.initialize(mesh, mat, config);

        List<LoadCase> thermalLoads = new ArrayList<>();
        thermalLoads.add(LoadCase.displacement("T_bottom=100", new Vec3(100, 0, 0), "bottom"));
        thermalLoads.add(LoadCase.convection("conv_outer", 5e-5, 20, "outer"));

        ThermalResult thermalResult = thermal.solve(shaft, thermalLoads);
        System.out.printf("  T_max = %.1f °C, T_min = %.1f °C%n",
                thermalResult.maxTemperature, thermalResult.minTemperature);
        System.out.printf("  求解耗时 = %d ms%n", thermalResult.solveTimeMs);

        // ═══════════════════════════════════════════
        // 3. MODAL
        // ═══════════════════════════════════════════
        System.out.println("\n--- 3. 模态分析 ---");
        ModalAnalysis modal = new ModalAnalysis();
        modal.initialize(mesh, mat, config);

        ModalResult modalResult = modal.solve(shaft, loads);
        System.out.println("  固有频率:");
        for (int i = 0; i < modalResult.frequencies.length; i++) {
            System.out.printf("    f%d = %.1f Hz%n", i + 1, modalResult.frequencies[i]);
        }
        System.out.printf("  求解耗时 = %d ms%n", modalResult.solveTimeMs);

        // ═══════════════════════════════════════════
        // 4. FATIGUE
        // ═══════════════════════════════════════════
        System.out.println("\n--- 4. 疲劳分析 ---");
        FatigueAnalysis fatigue = new FatigueAnalysis();
        fatigue.initialize(mesh, mat, config);

        // Run fatigue from structural stress result, 1e6 load cycles
        FatigueResult fatigueResult = fatigue.analyze(feaResult, 1_000_000);
        System.out.printf("  最短寿命 = %.0f cycles @ node %d%n",
                fatigueResult.minCyclesToFailure, fatigueResult.minLifeNode);
        System.out.printf("  通过? %s%n", fatigueResult.passed ? "YES" : "NO");
        System.out.printf("  求解耗时 = %d ms%n", fatigueResult.solveTimeMs);

        // ═══════════════════════════════════════════
        // Export multi-physics HTML
        // ═══════════════════════════════════════════
        System.out.println("\n--- 导出多物理场可视化 ---");
        new File("test-output").mkdirs();

        // Build physics data channels
        List<ThreeJsExporter.PhysicsData> channels = new ArrayList<>();

        // Stress channel
        channels.add(new ThreeJsExporter.PhysicsData(
                "Von Mises 应力", "MPa", feaResult.nodalStress));

        // Displacement channel: per-node displacement magnitude
        double[] dispMag = new double[mesh.nodeCount()];
        for (int i = 0; i < mesh.nodeCount(); i++) {
            double ux = feaResult.displacementField[i * 3];
            double uy = feaResult.displacementField[i * 3 + 1];
            double uz = feaResult.displacementField[i * 3 + 2];
            dispMag[i] = Math.sqrt(ux * ux + uy * uy + uz * uz);
        }
        channels.add(new ThreeJsExporter.PhysicsData("位移", "mm", dispMag));

        // Temperature channel
        channels.add(new ThreeJsExporter.PhysicsData("温度", "°C", thermalResult.temperatures));

        // Mode shape channel (1st mode)
        if (modalResult.modeShapes.length > 0) {
            double[] mode1disp = new double[mesh.nodeCount()];
            for (int i = 0; i < mesh.nodeCount(); i++) {
                double ux = modalResult.modeShapes[0][i * 3];
                double uy = modalResult.modeShapes[0][i * 3 + 1];
                double uz = modalResult.modeShapes[0][i * 3 + 2];
                // Scale for visibility
                mode1disp[i] = Math.sqrt(ux * ux + uy * uy + uz * uz) * 50;
            }
            channels.add(new ThreeJsExporter.PhysicsData(
                    "模态1 (" + String.format("%.0f", modalResult.frequencies[0]) + "Hz)", "mm", mode1disp));
        }

        // Fatigue life channel
        double[] logLife = new double[mesh.nodeCount()];
        for (int i = 0; i < mesh.nodeCount(); i++) {
            logLife[i] = Math.log10(Math.max(1, fatigueResult.cyclesToFailure[i]));
        }
        channels.add(new ThreeJsExporter.PhysicsData("疲劳寿命 (log10)", "cycles", logLife));

        // Damage fraction channel
        channels.add(new ThreeJsExporter.PhysicsData(
                "损伤分数", "-", fatigueResult.damageFraction));

        ThreeJsExporter.exportMultiPhysics(mesh,
                "3级阶梯主轴 · 多物理场仿真",
                channels,
                "test-output/stepped_shaft_multiphysics.html");

        String absPath = new File("test-output/stepped_shaft_multiphysics.html").getAbsolutePath();
        System.out.println("HTML: " + absPath);
        System.out.println("\n浏览器打开后:");
        System.out.println("  右上角按钮切换: 应力 | 位移 | 温度 | 模态 | 疲劳寿命 | 损伤");
        System.out.println("  拖拽旋转 | 滚轮缩放 | 右键平移 | 线框按钮切换线框");

        // ═══════════════════════════════════════════
        // Summary
        // ═══════════════════════════════════════════
        System.out.println("\n╔══════════════════════════════════════════╗");
        System.out.println("║        多物理场仿真结果汇总              ║");
        System.out.println("╠══════════════════════════════════════════╣");
        System.out.printf("║ 结构: δ=%.3fmm σ=%.0fMPa SF=%.1f    ║%n",
                feaResult.maxDisplacement, feaResult.maxVonMisesStress, feaResult.safetyFactor);
        System.out.printf("║ 热:   T_min=%.0f°C T_max=%.0f°C          ║%n",
                thermalResult.minTemperature, thermalResult.maxTemperature);
        System.out.printf("║ 模态: f1=%.0f Hz                          ║%n",
                modalResult.frequencies.length > 0 ? modalResult.frequencies[0] : 0);
        System.out.printf("║ 疲劳: 最短寿命 %.0f cycles               ║%n",
                fatigueResult.minCyclesToFailure);
        System.out.println("╚══════════════════════════════════════════╝");
        System.out.println("\nDone.");
    }
}
