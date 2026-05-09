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
 * 带凹槽与凸槽的阶梯主轴 — 多物理场仿真演示
 *
 * 轴结构:
 *   z=0..60:   基段 r=20mm, 含两道凹槽 (r=17mm 和 r=16mm)
 *   z=60..130: 粗段 r=30mm, 含两道凸槽 (r=33mm 和 r=34mm)
 *   z=130..190: 细段 r=15mm, 含一道凹槽 (r=12mm)
 *
 * 荷载: 弯曲 2000N + 扭矩 50000N·mm + 压力 5MPa
 */
public class DemoGroovedShaft {

    public static void main(String[] args) throws Exception {
        System.out.println("=== 带凹槽/凸槽阶梯主轴 — 多物理场仿真 ===\n");

        // ── 构建带凹槽凸槽的主轴 ──
        GeometryFactory gf = new GeometryFactory();
        PrimBuilder builder = new PrimBuilder(gf);

        double[][] segments = {
                // 基段 (r≈20mm, z=0..60) + 凹槽
                {20, 0, 15},      // 底段
                {17, 15, 25},     // 凹槽1: 3mm深, 10mm宽
                {20, 25, 40},     // 恢复
                {16, 40, 50},     // 凹槽2: 4mm深, 10mm宽
                {20, 50, 60},     // 恢复

                // 粗段 (r≈30mm, z=60..130) + 凸槽
                {30, 60, 80},     // 粗段基体
                {33, 80, 90},     // 凸槽1: 3mm高, 10mm宽
                {30, 90, 110},    // 恢复
                {34, 110, 120},   // 凸槽2: 4mm高, 10mm宽
                {30, 120, 130},   // 恢复

                // 细段 (r≈15mm, z=130..190) + 凹槽
                {15, 130, 150},   // 细段基体
                {12, 150, 160},   // 凹槽3: 3mm深, 10mm宽
                {15, 160, 190},   // 至端面
        };

        Shell shaft = builder.steppedShaft(segments);
        System.out.printf("主轴: %d 个面 (含 %d 段圆柱面)%n", shaft.faceCount(), segments.length);

        // ── 网格 ──
        SteppedShaftHexMeshGenerator meshGen = new SteppedShaftHexMeshGenerator();
        Mesh mesh = meshGen.generate(shaft, 4.0);
        System.out.printf("网格: %d 节点, %d 单元%n", mesh.nodeCount(), mesh.elementCount());
        System.out.println("边界集: " + mesh.boundaryNodeSets.keySet());

        // ── 配置 ──
        Material mat = Material.STEEL_AISI_1020;
        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(4.0)
                .withMinSafetyFactor(1.5)
                .withFixedFace("bottom")
                .withNumModes(4);

        // ── 荷载 ──
        List<LoadCase> loads = new ArrayList<>();

        // 弯曲力: 作用于粗段中部 (outer_seg7 ≈ z=90-110, r=30)
        loads.add(new LoadCase("bending", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, -2000, 0), "outer_seg7"));

        // 扭矩: 作用于底段 (outer_seg0 ≈ z=0-15, r=20)
        loads.add(LoadCase.torque("torque", 50000, Vec3.UNIT_Z, "outer_seg0"));

        // 压力: 作用于凹槽2处 (outer_seg3 ≈ z=40-50, r=16)
        loads.add(LoadCase.pressure("pressure_on_groove", 5.0, "outer_seg3"));

        // 压力: 作用于凸槽1处 (outer_seg6 ≈ z=80-90, r=33)
        loads.add(LoadCase.pressure("pressure_on_rib", 3.0, "outer_seg6"));

        System.out.println("\n荷载:");
        for (LoadCase lc : loads) System.out.println("  " + lc);

        // ═══════════════════════════════════════════
        // 1. 结构静力学
        // ═══════════════════════════════════════════
        System.out.println("\n--- 1. 结构静力学 ---");
        PhysicsSimulator sim = new PhysicsSimulator(meshGen);
        FEAResult fea = sim.simulate(shaft, mat, loads, config);

        System.out.printf("  δ_max = %.4f mm%n", fea.maxDisplacement);
        System.out.printf("  σ_vm  = %.1f MPa (σ_y=%.0f MPa)%n", fea.maxVonMisesStress, mat.yieldStrength);
        System.out.printf("  SF    = %.2f%n", fea.safetyFactor);
        System.out.printf("  σ_max 位置: (%.1f, %.1f, %.1f)%n",
                fea.maxStressLocation.x, fea.maxStressLocation.y, fea.maxStressLocation.z);
        System.out.printf("  耗时  = %d ms%n", fea.solveTimeMs);

        // ── 报告凹槽/凸槽附近的应力 ──
        reportFeatureStress(mesh, fea, "凹槽1", 15, 25, 17);
        reportFeatureStress(mesh, fea, "凹槽2", 40, 50, 16);
        reportFeatureStress(mesh, fea, "凸槽1", 80, 90, 33);
        reportFeatureStress(mesh, fea, "凸槽2", 110, 120, 34);
        reportFeatureStress(mesh, fea, "凹槽3", 150, 160, 12);

        // ═══════════════════════════════════════════
        // 2. 热传导
        // ═══════════════════════════════════════════
        System.out.println("\n--- 2. 热传导 ---");
        ThermalAnalysis thermal = new ThermalAnalysis();
        thermal.initialize(mesh, mat, config);

        List<LoadCase> thermalLoads = new ArrayList<>();
        thermalLoads.add(LoadCase.displacement("T_bottom=120", new Vec3(120, 0, 0), "bottom"));
        thermalLoads.add(LoadCase.convection("conv_outer", 5e-5, 25, "outer"));

        ThermalResult therm = thermal.solve(shaft, thermalLoads);
        System.out.printf("  T_max = %.1f °C, T_min = %.1f °C%n", therm.maxTemperature, therm.minTemperature);
        System.out.printf("  耗时  = %d ms%n", therm.solveTimeMs);

        // ═══════════════════════════════════════════
        // 3. 模态分析 (前4阶, 较粗略网格用于速度)
        // ═══════════════════════════════════════════
        System.out.println("\n--- 3. 模态分析 ---");
        ModalAnalysis modal = new ModalAnalysis();
        modal.initialize(mesh, mat, config);

        ModalResult modalR = modal.solve(shaft, loads);
        System.out.println("  固有频率:");
        for (int i = 0; i < modalR.frequencies.length; i++) {
            System.out.printf("    f%d = %.1f Hz%n", i + 1, modalR.frequencies[i]);
        }
        System.out.printf("  耗时  = %d ms%n", modalR.solveTimeMs);

        // ═══════════════════════════════════════════
        // 4. 疲劳分析
        // ═══════════════════════════════════════════
        System.out.println("\n--- 4. 疲劳分析 ---");
        FatigueAnalysis fatigue = new FatigueAnalysis();
        fatigue.initialize(mesh, mat, config);

        FatigueResult fat = fatigue.analyze(fea, 500_000);
        System.out.printf("  最短寿命 = %.0f cycles @ node %d%n", fat.minCyclesToFailure, fat.minLifeNode);
        System.out.printf("  通过? %s%n", fat.passed ? "YES" : "NO");

        // ── 找出凹槽处的最短寿命 ──
        reportFeatureFatigue(mesh, fat, "凹槽1", 15, 25, 17);
        reportFeatureFatigue(mesh, fat, "凹槽2", 40, 50, 16);
        reportFeatureFatigue(mesh, fat, "凸槽1", 80, 90, 33);
        reportFeatureFatigue(mesh, fat, "凸槽2", 110, 120, 34);
        reportFeatureFatigue(mesh, fat, "凹槽3", 150, 160, 12);

        // ═══════════════════════════════════════════
        // 导出多物理场可视化
        // ═══════════════════════════════════════════
        System.out.println("\n--- 导出可视化 ---");
        new File("test-output").mkdirs();

        List<ThreeJsExporter.PhysicsData> channels = new ArrayList<>();

        // 应力
        channels.add(new ThreeJsExporter.PhysicsData("Von Mises 应力", "MPa", fea.nodalStress));

        // 位移
        double[] dispMag = new double[mesh.nodeCount()];
        for (int i = 0; i < mesh.nodeCount(); i++) {
            double ux = fea.displacementField[i * 3];
            double uy = fea.displacementField[i * 3 + 1];
            double uz = fea.displacementField[i * 3 + 2];
            dispMag[i] = Math.sqrt(ux * ux + uy * uy + uz * uz);
        }
        channels.add(new ThreeJsExporter.PhysicsData("位移", "mm", dispMag));

        // 温度
        channels.add(new ThreeJsExporter.PhysicsData("温度", "°C", therm.temperatures));

        // 疲劳寿命
        double[] logLife = new double[mesh.nodeCount()];
        for (int i = 0; i < mesh.nodeCount(); i++)
            logLife[i] = Math.log10(Math.max(1, fat.cyclesToFailure[i]));
        channels.add(new ThreeJsExporter.PhysicsData("疲劳寿命 (log10)", "cycles", logLife));

        // 1阶模态
        if (modalR.modeShapes.length > 0) {
            double[] m1 = new double[mesh.nodeCount()];
            for (int i = 0; i < mesh.nodeCount(); i++) {
                double ux = modalR.modeShapes[0][i * 3];
                double uy = modalR.modeShapes[0][i * 3 + 1];
                double uz = modalR.modeShapes[0][i * 3 + 2];
                m1[i] = Math.sqrt(ux * ux + uy * uy + uz * uz) * 30;
            }
            channels.add(new ThreeJsExporter.PhysicsData(
                    "模态1 (" + (int) modalR.frequencies[0] + "Hz)", "mm", m1));
        }

        ThreeJsExporter.exportMultiPhysics(mesh,
                "凹槽/凸槽阶梯主轴 · 多物理场仿真",
                channels,
                "test-output/grooved_shaft_multiphysics.html");

        String absPath = new File("test-output/grooved_shaft_multiphysics.html").getAbsolutePath();
        System.out.println("HTML: " + absPath);

        // ═══════════════════════════════════════════
        // 汇总
        // ═══════════════════════════════════════════
        System.out.println("\n╔═══════════════════════════════════════════════╗");
        System.out.println("║      凹槽/凸槽主轴 · 多物理场结果汇总          ║");
        System.out.println("╠═══════════════════════════════════════════════╣");
        System.out.printf("║ 结构: δ=%.3fmm  σ=%.0fMPa  SF=%.1f       ║%n",
                fea.maxDisplacement, fea.maxVonMisesStress, fea.safetyFactor);
        System.out.printf("║ 热:   T_min=%.0f°C  T_max=%.0f°C              ║%n",
                therm.minTemperature, therm.maxTemperature);
        System.out.printf("║ 模态: f1=%.0f Hz                              ║%n",
                modalR.frequencies.length > 0 ? modalR.frequencies[0] : 0);
        System.out.printf("║ 疲劳: 最短寿命 %.0f cycles                    ║%n", fat.minCyclesToFailure);
        System.out.println("╚═══════════════════════════════════════════════╝");
        System.out.println("\n浏览器打开 HTML 后右上角按钮切换: 应力 | 位移 | 温度 | 疲劳 | 模态");
        System.out.println("Done.");
    }

    // ── 辅助: 报告特征区域应力 ──
    private static void reportFeatureStress(Mesh mesh, FEAResult fea,
                                             String name, double zMin, double zMax, double nominalR) {
        double maxS = 0, sumS = 0;
        int count = 0;
        // Find the actual outer radius of nodes in this z-range
        for (int i = 0; i < mesh.nodeCount(); i++) {
            var n = mesh.nodes.get(i);
            if (n.z >= zMin - 1 && n.z <= zMax + 1) {
                double r = Math.sqrt(n.x * n.x + n.y * n.y);
                double s = fea.nodalStress[i];
                if (s > maxS) maxS = s;
                sumS += s;
                count++;
            }
        }
        if (count > 0) {
            System.out.printf("  [%s] 区域 z=%.0f..%.0fmm: σ_max=%.1f MPa, σ_avg=%.1f MPa (%d 节点)%n",
                    name, zMin, zMax, maxS, sumS / count, count);
        } else {
            System.out.printf("  [%s] 区域 z=%.0f..%.0fmm: 无节点%n", name, zMin, zMax);
        }
    }

    private static void reportFeatureFatigue(Mesh mesh, FatigueResult fat,
                                              String name, double zMin, double zMax, double nominalR) {
        double minCycles = 1e15;
        int count = 0;
        for (int i = 0; i < mesh.nodeCount(); i++) {
            var n = mesh.nodes.get(i);
            if (n.z >= zMin - 1 && n.z <= zMax + 1) {
                if (fat.cyclesToFailure[i] < minCycles) minCycles = fat.cyclesToFailure[i];
                count++;
            }
        }
        if (count > 0) {
            System.out.printf("  [%s] 最短寿命 = %.0f cycles (%d 节点)%n", name, minCycles, count);
        }
    }
}
