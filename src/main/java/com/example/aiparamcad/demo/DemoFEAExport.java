package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.StructuredHexMeshGenerator;
import com.example.aiparamcad.layer4.simulation.fea.VtkExporter;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;

import java.io.File;
import java.util.List;

/**
 * 运行 FEA 仿真并导出 VTK 文件，用 Paraview 打开查看应力云图。
 *
 * Paraview 下载: https://www.paraview.org/download/
 */
public class DemoFEAExport {

    public static void main(String[] args) throws Exception {
        GeometryFactory gf = new GeometryFactory();
        PrimBuilder builder = new PrimBuilder(gf);

        // 悬臂梁: 500×50×100mm
        Shell beam = builder.box(500, 50, 100);

        // 网格
        StructuredHexMeshGenerator meshGen = new StructuredHexMeshGenerator();
        Mesh mesh = meshGen.generate(beam, 20.0);

        // FEA 仿真
        PhysicsSimulator sim = new PhysicsSimulator(meshGen);
        LoadCase load = new LoadCase("tip_force", LoadCase.LoadType.FORCE,
                Vec3.ZERO, new Vec3(0, 0, -1000), "right");
        SimulationConfig config = SimulationConfig.defaults()
                .withElementSize(20.0)
                .withFixedFace("left");  // horizontal beam: fix one end

        FEAResult result = sim.simulate(beam, Material.STEEL_AISI_1020,
                List.of(load), config);

        System.out.printf("=== FEA 结果 ===%n");
        System.out.printf("节点数: %d  单元数: %d%n", result.nodeCount, result.elementCount);
        System.out.printf("最大位移: %.4f mm%n", result.maxDisplacement);
        System.out.printf("最大应力: %.1f MPa (屈服 %.0f MPa)%n",
                result.maxVonMisesStress, Material.STEEL_AISI_1020.yieldStrength);
        System.out.printf("安全系数: %.2f%n", result.safetyFactor);
        System.out.printf("求解耗时: %d ms%n", result.solveTimeMs);

        // 导出 VTK
        new File("test-output").mkdirs();
        String vtkPath = "test-output/cantilever_beam.vtk";
        VtkExporter.exportResult(mesh, result, result.displacementField,
                result.nodalStress, vtkPath);

        System.out.printf("%nVTK 已导出: %s%n", new File(vtkPath).getAbsolutePath());
        System.out.println("用 Paraview 打开后:");
        System.out.println("  - 左侧选择 'von_mises_stress' 查看应力云图");
        System.out.println("  - 左侧选择 'displacement' 查看位移分布");
        System.out.println("  - 工具栏 Warp By Vector 可看变形");
    }
}
