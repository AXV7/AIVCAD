package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.booleans.*;
import com.example.aiparamcad.layer5.export.StepExporter;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class OperationsTest {

    private GeometryFactory gf;
    private PrimBuilder pb;
    private ExtrudeOperation extrude;
    private RevolveOperation revolve;
    private HoleOperation hole;
    private PatternOperation pattern;
    private FilletOperation fillet;
    private ShellOperation shell;
    private ChamferOperation chamfer;
    private DraftOperation draft;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        pb = new PrimBuilder(gf);
        extrude = new ExtrudeOperation(gf);
        revolve = new RevolveOperation(gf);
        hole = new HoleOperation(gf);
        pattern = new PatternOperation(gf);
        fillet = new FilletOperation(gf);
        shell = new ShellOperation(gf);
        chamfer = new ChamferOperation(gf);
        draft = new DraftOperation(gf);
    }

    @Test
    void extrudeRectangle() {
        Profile2D rect = Profile2D.rectangle(10, 6);
        Shell result = extrude.extrude(rect, Vec3.UNIT_Z, 5);
        assertThat(result.faceCount()).isEqualTo(6); // bottom + top + 4 sides
        assertThat(result.getFaces()).isNotEmpty();
    }

    @Test
    void extrudeHexagon() {
        Profile2D hex = Profile2D.regularPolygon(6, 5);
        Shell result = extrude.extrude(hex, Vec3.UNIT_Z, 10);
        assertThat(result.faceCount()).isEqualTo(8); // bottom + top + 6 sides
        assertThat(result.getFaces()).isNotEmpty();
    }

    @Test
    void revolveQuarterCircle() throws Exception {
        Profile2D profile = new Profile2D(java.util.Arrays.asList(
                new double[]{0, 0},
                new double[]{5, 0},
                new double[]{5, 10},
                new double[]{0, 10}
        ));
        Shell result = revolve.revolve(profile, Math.PI / 2, 8);
        assertThat(result.faceCount()).isGreaterThan(0);
        StepExporter.export(result, "test-output/revolve_quarter.step");
    }

    @Test
    void holeThrough() throws Exception {
        Shell box = pb.box(10, 10, 10);
        Shell result = hole.createHole(box, Vec3.ZERO, Vec3.UNIT_Z.negate(),
                4.0, 20, HoleOperation.HoleType.THROUGH);
        assertThat(result.faceCount()).isGreaterThan(0);
        StepExporter.export(result, "test-output/box_with_hole.step");
    }

    @Test
    void holeBlind() throws Exception {
        Shell box = pb.box(10, 10, 10);
        Shell result = hole.createHole(box, Vec3.ZERO, Vec3.UNIT_Z.negate(),
                3.0, 5, HoleOperation.HoleType.BLIND);
        assertThat(result.faceCount()).isGreaterThan(0);
    }

    @Test
    void rectangularPattern() throws Exception {
        Shell box = pb.box(4, 4, 2);
        Shell result = pattern.rectangular(box, new Vec3(6, 0, 0), 2,
                new Vec3(0, 6, 0), 2);
        assertThat(result.faceCount()).isGreaterThan(0);
        StepExporter.export(result, "test-output/pattern_rect.step");
    }

    @Test
    void filletBox() throws Exception {
        Shell box = pb.box(10, 10, 10);
        Shell result = fillet.fillet(box, 1.0);
        assertThat(result.faceCount()).isGreaterThan(0);
    }

    @Test
    void shellBox() throws Exception {
        Shell box = pb.box(10, 10, 10);
        Shell result = shell.shell(box, 1.5);
        assertThat(result.faceCount()).isGreaterThan(0);
        StepExporter.export(result, "test-output/shell_box.step");
    }

    @Test
    void chamferBox() throws Exception {
        Shell box = pb.box(10, 10, 10);
        Shell result = chamfer.chamfer(box, 1.0);
        assertThat(result.faceCount()).isGreaterThan(0);
    }

    @Test
    void draftCylinder() throws Exception {
        Shell cyl = pb.solidCylinder(10, 20, 0);
        Shell result = draft.draft(cyl, Math.PI / 12); // 15 degrees
        assertThat(result.faceCount()).isGreaterThan(0);
    }

    @Test
    void solidSphere() throws Exception {
        Shell sphere = pb.solidSphere(5.0, Vec3.ZERO);
        assertThat(sphere.faceCount()).isEqualTo(2); // 两个半球面
        StepExporter.export(sphere, "test-output/sphere.step");
    }

    @Test
    void solidTorus() throws Exception {
        Shell torus = pb.solidTorus(8.0, 2.0, Vec3.ZERO);
        assertThat(torus.faceCount()).isGreaterThan(0);
        StepExporter.export(torus, "test-output/torus.step");
    }

    @Test
    void solidConePrimitive() throws Exception {
        Shell cone = pb.solidCone(5.0, 2.0, 10.0, 0);
        assertThat(cone.faceCount()).isEqualTo(3); // 侧面 + 底面 + 顶面
        StepExporter.export(cone, "test-output/cone.step");
    }

    @Test
    void wedgePrimitive() throws Exception {
        Shell wedge = pb.wedge(6, 8, 4);
        assertThat(wedge.faceCount()).isEqualTo(5); // 底面 + 顶面 + 前面 + 后面 + 斜面
        StepExporter.export(wedge, "test-output/wedge.step");
    }
}
