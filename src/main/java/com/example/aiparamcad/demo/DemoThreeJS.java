package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;

import java.io.File;
import java.util.List;

/**
 * 主轴 FEA → Three.js 交互式 3D 云图。
 * 浏览器直接打开 HTML 即可旋转/缩放/切换应力位移视图。
 *
 * 用法: java -cp "target\classes;target\deps\*" com.example.aiparamcad.demo.DemoThreeJS
 */
public class DemoThreeJS {

    public static void main(String[] args) throws Exception {
        GeometryFactory gf = new GeometryFactory();
        PrimBuilder builder = new PrimBuilder(gf);

        // ── 主轴: 直径30mm、长300mm 实心圆柱 ──
        Shell shaft = builder.solidCylinder(15, 300, 0);
        System.out.println("主轴 Shell: " + shaft.faceCount() + " 面, closed=" + shaft.isClosed());

        // ── 圆柱结构化网格 ──
        CylindricalHexMeshGenerator meshGen = new CylindricalHexMeshGenerator();
        Mesh mesh = meshGen.generate(shaft, 5.0);
        System.out.printf("网格: %d 节点, %d 单元%n", mesh.nodeCount(), mesh.elementCount());

        // ── FEA: 底端固定, 顶端受水平力 1000N (X方向=弯曲) ──
        PhysicsSimulator sim = new PhysicsSimulator(meshGen);
        LoadCase load = new LoadCase("tip_force", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(1000, 0, 0), "top");  // X方向 = 垂直于轴
        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(5.0)
                .withMinSafetyFactor(1.5)
                .withFixedFace("bottom");  // 底端固定

        FEAResult result = sim.simulate(shaft, Material.STEEL_AISI_1020,
                List.of(load), config);

        // 解析解验证: I=πr⁴/4=39761mm⁴, δ=FL³/(3EI)=1000×27e6/(3×200000×39761)=1.13mm
        System.out.println("=== FEA 结果 ===");
        System.out.printf("δ_max = %.4f mm  (解析解 ≈ 1.13 mm)%n", result.maxDisplacement);
        System.out.printf("σ_vm  = %.1f MPa (屈服 %.0f MPa)%n",
                result.maxVonMisesStress, Material.STEEL_AISI_1020.yieldStrength);
        System.out.printf("SF    = %.2f%n", result.safetyFactor);
        System.out.printf("耗时  = %d ms%n", result.solveTimeMs);

        // ── 导出 Three.js HTML ──
        new File("test-output").mkdirs();
        ThreeJsExporter.export(mesh, result, "test-output/shaft_fea.html");

        String absPath = new File("test-output/shaft_fea.html").getAbsolutePath();
        System.out.println("\n=== 已生成 ===");
        System.out.println("HTML: " + absPath);
        System.out.println("\n浏览器打开后:");
        System.out.println("  拖拽旋转 | 滚轮缩放 | 右键平移");
        System.out.println("  右上角按钮切换 应力云图 ↔ 位移云图");
    }
}
