package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer5.export.StepExporter;

import java.io.File;

/**
 * 带凹槽与凸槽的阶梯主轴 — STEP AP214 导出演示
 * 供第三方 CAD 软件 (SolidWorks / CATIA / FreeCAD) 打开验证建模层完整性
 */
public class DemoStepExport {

    public static void main(String[] args) throws Exception {
        System.out.println("=== 凹槽/凸槽阶梯主轴 STEP AP214 导出 ===\n");

        GeometryFactory gf = new GeometryFactory();
        PrimBuilder builder = new PrimBuilder(gf);

        double[][] segments = {
                // 基段 (r=20mm, z=0..60) + 凹槽
                {20, 0, 15},
                {17, 15, 25},
                {20, 25, 40},
                {16, 40, 50},
                {20, 50, 60},

                // 粗段 (r=30mm, z=60..130) + 凸槽
                {30, 60, 80},
                {33, 80, 90},
                {30, 90, 110},
                {34, 110, 120},
                {30, 120, 130},

                // 细段 (r=15mm, z=130..190) + 凹槽
                {15, 130, 150},
                {12, 150, 160},
                {15, 160, 190},
        };

        Shell shaft = builder.steppedShaft(segments);
        System.out.printf("主轴构建完成: %d 个面 (%d 段圆柱面 + 顶底 + 台阶面)%n",
                shaft.faceCount(), segments.length);

        // 统计面类型
        int cylFaces = 0, planeFaces = 0;
        for (var face : shaft.getFaces()) {
            if (face.surface instanceof com.example.aiparamcad.layer3.modeling.geometry.surface.CylindricalSurface)
                cylFaces++;
            else if (face.surface instanceof com.example.aiparamcad.layer3.modeling.geometry.surface.PlaneSurface)
                planeFaces++;
        }
        System.out.printf("  圆柱面: %d, 平面: %d%n", cylFaces, planeFaces);

        // 统计边/顶点
        int edgeCount = 0, vertexCount = 0;
        var edges = new java.util.HashSet<String>();
        var verts = new java.util.HashSet<String>();
        for (var face : shaft.getFaces()) {
            for (var loop : face.getLoops()) {
                for (var ce : loop.getCoEdges()) {
                    edges.add(ce.edge.key());
                    verts.add(ce.edge.start.key());
                    verts.add(ce.edge.end.key());
                }
            }
        }
        System.out.printf("  唯一边: %d, 唯一顶点: %d%n", edges.size(), verts.size());

        // 导出 STEP
        new File("test-output").mkdirs();
        String stepPath = "test-output/grooved_shaft.step";
        StepExporter.export(shaft, stepPath);

        String absPath = new File(stepPath).getAbsolutePath();
        long fileSize = new File(stepPath).length();
        System.out.printf("%nSTEP 文件已导出:%n");
        System.out.printf("  路径: %s%n", absPath);
        System.out.printf("  大小: %.1f KB%n", fileSize / 1024.0);
        System.out.printf("  格式: ISO 10303-21 (AP214 AUTOMOTIVE_DESIGN)%n");
        System.out.printf("%n可用 SolidWorks / CATIA / FreeCAD / NX 打开验证建模层完整性。%n");
    }
}
