package com.example.aiparamcad.phase5;

import com.example.aiparamcad.layer3.modeling.api.CadKernel;
import com.example.aiparamcad.layer5.export.StepExporter;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

/**
 * 导出 5 个测试零件到 test-output/demo/，覆盖全部曲面类型，用于 Autodesk 导入验证。
 */
public class ExportDemoParts {

    public static void main(String[] args) throws Exception {
        CadKernel cad = new CadKernel();

        // 1. 长方体 — 纯平面
        Shell box = cad.box(20, 15, 10);
        StepExporter.export(box, "test-output/demo/01_box.step");
        System.out.println("01_box.step — 长方体 20x15x10 (PLANE)");

        // 2. 圆柱 — 圆柱面
        Shell cylinder = cad.cylinder(10, 30);
        StepExporter.export(cylinder, "test-output/demo/02_cylinder.step");
        System.out.println("02_cylinder.step — 圆柱 R10 H30 (CYLINDRICAL_SURFACE)");

        // 3. 球体 — 球面
        Shell sphere = cad.sphere(12);
        StepExporter.export(sphere, "test-output/demo/03_sphere.step");
        System.out.println("03_sphere.step — 球体 R12 (SPHERICAL_SURFACE)");

        // 4. 圆台 — 圆锥面
        Shell cone = cad.cone(8, 3, 20);
        StepExporter.export(cone, "test-output/demo/04_cone.step");
        System.out.println("04_cone.step — 圆台 baseR=8 topR=3 H=20 (CONICAL_SURFACE)");

        // 5. 圆环体 — 圆环面
        Shell torus = cad.torus(15, 4);
        StepExporter.export(torus, "test-output/demo/05_torus.step");
        System.out.println("05_torus.step — 圆环体 majorR=15 minorR=4 (TOROIDAL_SURFACE)");

        System.out.println("\n全部 5 个零件已导出到 test-output/demo/");
    }
}
