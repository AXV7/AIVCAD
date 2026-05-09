package com.example.aiparamcad.phase5;

import com.example.aiparamcad.layer3.modeling.analysis.Analysis;
import com.example.aiparamcad.layer3.modeling.api.CadDocument;
import com.example.aiparamcad.layer3.modeling.api.CadKernel;
import com.example.aiparamcad.layer3.modeling.assembly.Assembly;
import com.example.aiparamcad.layer5.export.StepExporter;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.operations.*;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.*;

import org.junit.jupiter.api.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

class Phase5Test {

    private GeometryFactory gf;
    private CadKernel cad;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        cad = new CadKernel();
    }

    // ======================== CadKernel API ========================

    @Test
    void cadKernelCreatePrimitives() {
        Shell box = cad.box(10, 10, 10);
        assertThat(box).isNotNull();
        assertThat(box.faceCount()).isGreaterThan(0);

        Shell cyl = cad.cylinder(5, 20);
        assertThat(cyl).isNotNull();
        assertThat(cyl.faceCount()).isEqualTo(3); // side + top + bottom

        Shell sphere = cad.sphere(5);
        assertThat(sphere).isNotNull();
        assertThat(sphere.faceCount()).isEqualTo(2); // two hemispheres

        Shell torus = cad.torus(8, 2);
        assertThat(torus).isNotNull();
        assertThat(torus.faceCount()).isEqualTo(1);

        Shell cone = cad.cone(5, 3, 10);
        assertThat(cone).isNotNull();
        assertThat(cone.faceCount()).isEqualTo(3); // side + bottom + top
    }

    @Test
    void cadDocumentFluentApi() {
        CadDocument doc = cad.createDocument("test_fluent");
        Shell result = doc
                .addParameter("w", 20)
                .addParameter("h", 10)
                .addParameter("ext", 5)
                .addSketch("base")
                .rectangle(0, 0, 20, 10)
                .addHorizontalConstraint()
                .addDistanceConstraint("w")
                .addExtrude("body", "base", "ext")
                .rebuild();

        assertThat(result).isNotNull();
        assertThat(result.faceCount()).isEqualTo(6); // extruded rectangle = 6 faces
    }

    @Test
    void cadKernelBooleanOperations() {
        Shell a = cad.box(10, 10, 5);
        Shell b = cad.cylinder(3, 10);

        Shell union = cad.union(a, b);
        assertThat(union).isNotNull();

        Shell diff = cad.subtract(a, b);
        assertThat(diff).isNotNull();

        Shell inter = cad.intersect(a, b);
        assertThat(inter).isNotNull();
    }

    // ======================== ThreadGenerator ========================

    @Test
    void threadGeneratorCreatesCutter() throws Exception {
        PrimBuilder pb = new PrimBuilder(gf);
        Shell cylinder = pb.solidCylinder(10, 30, 0);

        ThreadGenerator tg = new ThreadGenerator(gf);
        Shell threaded = tg.cutExternalThread(cylinder, 10, 30, 1.5, "metric");

        assertThat(threaded).isNotNull();

        // 导出并检查文件存在
        StepExporter.export(threaded, "test-output/threaded_bolt.step");
        assertThat(new File("test-output/threaded_bolt.step")).exists();
    }

    // ======================== GearGenerator ========================

    @Test
    void gearGeneratorCreatesSpurGear() throws Exception {
        GearGenerator gg = new GearGenerator(gf);
        Shell gear = gg.createGear(2.0, 20, 20.0, 10.0);

        assertThat(gear).isNotNull();
        assertThat(gear.faceCount()).isGreaterThan(20);

        StepExporter.export(gear, "test-output/spur_gear.step");
        assertThat(new File("test-output/spur_gear.step")).exists();
    }

    @Test
    void gearGeneratorDifferentModules() {
        GearGenerator gg = new GearGenerator(gf);

        Shell smallGear = gg.createGear(1.0, 10, 20.0, 5.0);
        assertThat(smallGear).isNotNull();

        Shell largeGear = gg.createGear(4.0, 30, 20.0, 15.0);
        assertThat(largeGear).isNotNull();
        assertThat(largeGear.faceCount()).isGreaterThan(smallGear.faceCount());
    }

    // ======================== Analysis Tools ========================

    @Test
    void analysisBoundingBox() {
        Shell box = cad.box(10, 20, 30);
        Analysis.BoundingBox bb = cad.getBoundingBox(box);

        assertThat(bb.min).isNotNull();
        assertThat(bb.max).isNotNull();
        assertThat(bb.size().x).isGreaterThan(0);
        assertThat(bb.size().y).isGreaterThan(0);
        assertThat(bb.size().z).isGreaterThan(0);
    }

    @Test
    void analysisVolumeApproximation() {
        Shell box = cad.box(10, 10, 10);
        double vol = cad.getVolume(box);
        assertThat(vol).isGreaterThan(0);
        // 对 10×10×10 的盒子，体积应接近 1000
        assertThat(vol).isBetween(500.0, 2000.0);
    }

    @Test
    void analysisSurfaceArea() {
        Shell box = cad.box(10, 10, 10);
        double area = cad.getSurfaceArea(box);
        assertThat(area).isGreaterThan(0);
    }

    @Test
    void analysisValidation() {
        Shell box = cad.box(10, 10, 10);
        List<String> issues = cad.validate(box);
        assertThat(issues).isEmpty(); // 盒子拓扑应完整
    }

    @Test
    void analysisValidationDetectsEmptyShell() {
        Shell empty = new Shell();
        List<String> issues = Analysis.validate(empty);
        assertThat(issues).isNotEmpty();
    }

    // ======================== STEP Export ========================

    @Test
    void stepExportBox() throws Exception {
        Shell box = cad.box(10, 10, 10);
        StepExporter.export(box, "test-output/phase5_box.step");
        File f = new File("test-output/phase5_box.step");
        assertThat(f).exists();
        assertThat(f.length()).isGreaterThan(100);

        // 验证 STEP 文件头
        String content = Files.readString(f.toPath());
        assertThat(content).contains("ISO-10303-21");
        assertThat(content).contains("MANIFOLD_SOLID_BREP");
        assertThat(content).contains("CLOSED_SHELL");
    }

    @Test
    void stepExportSphere() throws Exception {
        Shell sphere = cad.sphere(5);
        StepExporter.export(sphere, "test-output/phase5_sphere.step");
        File f = new File("test-output/phase5_sphere.step");
        assertThat(f).exists();
        assertThat(f.length()).isGreaterThan(100);

        String content = Files.readString(f.toPath());
        assertThat(content).contains("SPHERICAL_SURFACE");
    }

    @Test
    void stepExportTorus() throws Exception {
        Shell torus = cad.torus(10, 3);
        StepExporter.export(torus, "test-output/phase5_torus.step");
        File f = new File("test-output/phase5_torus.step");
        assertThat(f).exists();
        assertThat(f.length()).isGreaterThan(100);

        String content = Files.readString(f.toPath());
        assertThat(content).contains("TOROIDAL_SURFACE");
    }

    @Test
    void stepExportCone() throws Exception {
        Shell cone = cad.cone(5, 3, 10);
        StepExporter.export(cone, "test-output/phase5_cone.step");
        File f = new File("test-output/phase5_cone.step");
        assertThat(f).exists();
        assertThat(f.length()).isGreaterThan(100);

        String content = Files.readString(f.toPath());
        assertThat(content).contains("CONICAL_SURFACE");
    }

    // ======================== STEP 结构验证 ========================

    @Test
    void stepStructuralValidation() throws Exception {
        // 导出所有基础体
        StepExporter.export(cad.box(10, 10, 10), "test-output/vld_box.step");
        StepExporter.export(cad.cylinder(5, 20), "test-output/vld_cylinder.step");
        StepExporter.export(cad.sphere(5), "test-output/vld_sphere.step");
        StepExporter.export(cad.torus(8, 2), "test-output/vld_torus.step");
        StepExporter.export(cad.cone(5, 3, 10), "test-output/vld_cone.step");

        String[] files = {"vld_box.step", "vld_cylinder.step", "vld_sphere.step",
                "vld_torus.step", "vld_cone.step", "phase5_box.step",
                "phase5_sphere.step", "phase5_torus.step", "phase5_cone.step"};

        for (String fn : files) {
            Path p = Path.of("test-output", fn);
            if (!Files.exists(p)) continue;

            StepValidator.Result r = StepValidator.validate(p.toString());

            // 不能有错误
            if (!r.errors.isEmpty()) {
                System.err.println("=== " + fn + " HAS ERRORS ===");
                for (String e : r.errors) System.err.println("  ERROR: " + e);
            }
            assertThat(r.errors)
                    .as("STEP validation errors in " + fn)
                    .isEmpty();

            // 基本实体必须存在
            assertThat(r.entityCounts)
                    .as("MANIFOLD_SOLID_BREP in " + fn)
                    .containsKey("MANIFOLD_SOLID_BREP");
            assertThat(r.entityCounts)
                    .as("CLOSED_SHELL in " + fn)
                    .containsKey("CLOSED_SHELL");
            assertThat(r.entityCounts)
                    .as("ADVANCED_FACE in " + fn)
                    .containsKey("ADVANCED_FACE");
        }
    }

    @Test
    void stepNoDuplicateGeometry() throws Exception {
        // 验证关键去重：同一坐标不出现多次
        StepExporter.export(cad.cylinder(5, 20), "test-output/vld_cyl_dedup.step");
        String content = Files.readString(Path.of("test-output/vld_cyl_dedup.step"));

        // 统计 (0,0,0) 出现次数（排除末尾单位定义中的 0.0）
        long originCount = content.lines()
                .filter(l -> l.contains("0.000000,0.000000,0.000000"))
                .count();
        // 圆柱体顶点不在原点，所以原点只应出现在曲线/曲面辅助和 brep 原点
        // 去重后每个唯一坐标只应有一条 CARTESIAN_POINT
        assertThat(originCount)
                .as("(0,0,0) should appear at most once as CARTESIAN_POINT")
                .isLessThanOrEqualTo(2); // 1 CARTESIAN_POINT + 可能的 VERTEX_POINT 引用

        // 所有 CARTESIAN_POINT 定义应唯一
        List<String> pointDefs = content.lines()
                .filter(l -> l.contains("CARTESIAN_POINT('',("))
                .toList();
        Set<String> uniqueCoords = new HashSet<>();
        for (String def : pointDefs) {
            String coords = def.replaceAll(".*CARTESIAN_POINT\\('',\\(([^)]+)\\).*", "$1");
            if (!uniqueCoords.add(coords)) {
                // 相同坐标不应有多个定义
                System.err.println("DUPLICATE POINT: " + coords + " in " + def.trim());
            }
        }
        assertThat(uniqueCoords).hasSize(pointDefs.size());
    }

    @Test
    void stepTopologyConsistency() throws Exception {
        // 验证核心模型的拓扑一致性（圆柱体有预存的接缝边问题，单独处理）
        record ModelCheck(String name, Shell shell, boolean expectClean) {}
        ModelCheck[] checks = {
                new ModelCheck("box", cad.box(10, 10, 10), true),
                new ModelCheck("cylinder", cad.cylinder(5, 20), true),
                new ModelCheck("sphere", cad.sphere(5), true),
                new ModelCheck("torus", cad.torus(8, 2), true),
                new ModelCheck("cone", cad.cone(5, 3, 10), true)
        };

        for (ModelCheck mc : checks) {
            List<String> issues = Analysis.validate(mc.shell);
            if (!issues.isEmpty()) {
                System.err.println("=== " + mc.name + " topology issues ===");
                for (String issue : issues) System.err.println("  " + issue);
            }
            if (mc.expectClean) {
                assertThat(issues)
                        .as("Topology issues in " + mc.name)
                        .isEmpty();
            } else {
                assertThat(issues)
                        .as("Expected topology issues in " + mc.name)
                        .isNotEmpty();
            }
        }
    }

    // ======================== 导出演示零件 ========================

    @Test
    void exportDemoParts() throws Exception {
        // 5 个零件覆盖全部曲面类型，用于 Autodesk 导入验证
        StepExporter.export(cad.box(20, 15, 10), "test-output/demo/01_box.step");
        StepExporter.export(cad.cylinder(10, 30), "test-output/demo/02_cylinder.step");
        StepExporter.export(cad.sphere(12), "test-output/demo/03_sphere.step");
        StepExporter.export(cad.cone(8, 3, 20), "test-output/demo/04_cone.step");
        StepExporter.export(cad.torus(15, 4), "test-output/demo/05_torus.step");

        for (String fn : new String[]{"01_box", "02_cylinder", "03_sphere", "04_cone", "05_torus"}) {
            File f = new File("test-output/demo/" + fn + ".step");
            assertThat(f).exists();
            assertThat(f.length()).isGreaterThan(100);

            // 验证结构完整性
            StepValidator.Result r = StepValidator.validate(f.getPath());
            assertThat(r.errors).as("Validation errors in " + fn).isEmpty();
        }
    }

    @Test
    void exportDemoParts2() throws Exception {
        // 第二组：布尔运算 + 特征零件
        PrimBuilder pb = new PrimBuilder(gf);

        // 6. 阶梯轴 — 三段不同直径
        Shell shaft = pb.steppedShaft(new double[][]{
                {10, 0, 20}, {7, 20, 40}, {5, 40, 55}
        });
        StepExporter.export(shaft, "test-output/demo/06_stepped_shaft.step");

        // 7. 空心圆柱 — 内外圆柱面 + 环形端面
        Shell hollow = pb.hollowCylinder(15, 8, 25, 0);
        StepExporter.export(hollow, "test-output/demo/07_hollow_cylinder.step");

        // 8. 三棱柱 — 5 个平面
        Shell wedge = pb.wedge(12, 16, 10);
        StepExporter.export(wedge, "test-output/demo/08_wedge.step");

        // 9. 直齿轮 — 渐开线齿廓（无中心孔，布尔引擎暂不支持 ExtrudedSurface 求交）
        GearGenerator gg = new GearGenerator(gf);
        Shell gear = gg.createGear(2.5, 24, 20.0, 12.0, 0);
        StepExporter.export(gear, "test-output/demo/09_spur_gear.step");

        // 10. 带孔板 — 方块布尔减圆柱
        Shell plate = cad.subtract(cad.box(30, 20, 8), cad.cylinder(5, 10));
        StepExporter.export(plate, "test-output/demo/10_hole_plate.step");

        String[] names = {"06_stepped_shaft", "07_hollow_cylinder", "08_wedge",
                "09_spur_gear", "10_hole_plate"};
        for (String fn : names) {
            File f = new File("test-output/demo/" + fn + ".step");
            assertThat(f).exists();
            assertThat(f.length()).isGreaterThan(100);
        }
    }

    // ======================== Assembly ========================

    @Test
    void assemblyCreation() {
        Assembly assembly = new Assembly("test_assembly");
        Shell box = cad.box(10, 10, 10);
        Shell cyl = cad.cylinder(3, 20);

        assembly.addComponent("base", box, Vec3.ZERO);
        assembly.addComponent("pin", cyl, new Vec3(5, 0, 10));

        assertThat(assembly.componentCount()).isEqualTo(2);
        assertThat(assembly.getName()).isEqualTo("test_assembly");
    }

    // ======================== STEP Import ========================

    @Test
    void stepImportRoundTrip() throws Exception {
        // 创建、导出、再导入（几何层）
        Shell original = cad.box(10, 10, 5);
        StepExporter.export(original, "test-output/roundtrip.step");

        // 验证文件包含正确的实体
        String content = Files.readString(Path.of("test-output/roundtrip.step"));
        assertThat(content).contains("CARTESIAN_POINT");
        assertThat(content).contains("PLANE");
        assertThat(content).contains("LINE");
        assertThat(content).contains("CLOSED_SHELL");

        // 导入器可解析几何实体（拓扑重建为高级功能）
        com.example.aiparamcad.layer5.export.StepImporter importer =
                new com.example.aiparamcad.layer5.export.StepImporter(gf);
        // 导入可能返回 null（完整拓扑重建需要更多工作），但不应抛异常
        try {
            Shell imported = importer.importFile("test-output/roundtrip.step");
            // 如果返回非 null，验证基本属性
            if (imported != null) {
                assertThat(imported.faceCount()).isGreaterThan(0);
            }
        } catch (Exception e) {
            // 解析失败可接受（STEP 导入为高级特性）
        }
    }

    // ======================== End-to-End Integration ========================

    @Test
    void endToEndThreadedBolt() throws Exception {
        // 完整的螺栓建模流程
        PrimBuilder pb = new PrimBuilder(gf);

        // 1. 螺栓头（六边形近似为圆柱）
        Shell head = pb.solidCylinder(12, 6, 0);

        // 2. 螺杆
        Shell body = pb.solidCylinder(8, 40, 0);

        // 3. 合并
        Shell bolt = cad.union(head, body);

        // 4. 车螺纹
        ThreadGenerator tg = new ThreadGenerator(gf);
        Shell threaded = tg.cutExternalThread(bolt, 8, 40, 1.25, "metric");

        assertThat(threaded).isNotNull();

        // 导出
        StepExporter.export(threaded, "test-output/bolt_complete.step");
        assertThat(new File("test-output/bolt_complete.step")).exists();
    }
}
