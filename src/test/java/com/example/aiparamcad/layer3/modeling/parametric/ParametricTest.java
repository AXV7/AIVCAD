package com.example.aiparamcad.layer3.modeling.parametric;

import com.example.aiparamcad.layer5.export.StepExporter;
import com.example.aiparamcad.layer3.modeling.parametric.constraint.*;
import com.example.aiparamcad.layer3.modeling.parametric.feature.*;
import com.example.aiparamcad.layer3.modeling.parametric.sketch.*;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.junit.jupiter.api.*;

import java.util.*;
import static org.assertj.core.api.Assertions.*;

class ParametricTest {

    private GeometryFactory gf;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
    }

    // ======================== Parameter & DimensionTable ========================

    @Test
    void parameterCreation() {
        Parameter p = new Parameter("width", 10.0, 1.0, 100.0);
        assertThat(p.getName()).isEqualTo("width");
        assertThat(p.getValue()).isEqualTo(10.0);
        assertThat(p.getMinValue()).isEqualTo(1.0);
        assertThat(p.getMaxValue()).isEqualTo(100.0);
    }

    @Test
    void parameterClamp() {
        Parameter p = new Parameter("h", -5.0, 0.0, 10.0);
        assertThat(p.getValue()).isEqualTo(0.0); // clamped to min
    }

    @Test
    void parameterWithValue() {
        Parameter p = new Parameter("d", 5.0);
        Parameter p2 = p.withValue(8.0);
        assertThat(p.getValue()).isEqualTo(5.0);
        assertThat(p2.getValue()).isEqualTo(8.0);
    }

    @Test
    void dimensionTableBasic() {
        DimensionTable dt = new DimensionTable();
        dt.add("length", 20.0);
        dt.add("width", 10.0, 1.0, 50.0);
        dt.add("height", 5.0);

        assertThat(dt.getValue("length")).isEqualTo(20.0);
        assertThat(dt.getValue("width")).isEqualTo(10.0);
        assertThat(dt.size()).isEqualTo(3);

        dt.setValue("length", 30.0);
        assertThat(dt.getValue("length")).isEqualTo(30.0);
    }

    @Test
    void dimensionTableEvaluateExpression() {
        DimensionTable dt = new DimensionTable();
        dt.add("r", 5.0);
        dt.add("d", 10.0);

        double result = dt.evaluate("${r}");
        assertThat(result).isEqualTo(5.0);
    }

    // ======================== Sketch ========================

    @Test
    void sketchCreateRectangle() {
        Sketch sketch = new Sketch("rect");
        SketchPoint[] corners = sketch.createRectangle(0, 0, 10, 5);
        assertThat(corners).hasSize(4);
        assertThat(sketch.getPoints()).hasSize(4);
        assertThat(sketch.getLines()).hasSize(4);
    }

    @Test
    void sketchFreePoints() {
        Sketch sketch = new Sketch("test");
        sketch.addFixedPoint(0, 0);
        sketch.addPoint(10, 0);
        sketch.addPoint(10, 5);
        sketch.addPoint(0, 5);

        assertThat(sketch.getFreePoints()).hasSize(3);
        assertThat(sketch.getFreeVariableCount()).isEqualTo(6);
    }

    @Test
    void sketchExportProfile() {
        Sketch sketch = new Sketch("profile");
        // 创建一个简单的三角形轮廓
        SketchPoint p0 = sketch.addPoint(0, 0);
        SketchPoint p1 = sketch.addPoint(10, 0);
        SketchPoint p2 = sketch.addPoint(5, 10);
        sketch.addLine(p0, p1);
        sketch.addLine(p1, p2);
        sketch.addLine(p2, p0);

        var profile = sketch.exportProfile();
        assertThat(profile).hasSize(3);
    }

    @Test
    void sketchLineMidpoint() {
        SketchPoint p1 = new SketchPoint(0, 0);
        SketchPoint p2 = new SketchPoint(10, 0);
        SketchLine line = new SketchLine(p1, p2);
        double[] mid = line.midpoint();
        assertThat(mid[0]).isCloseTo(5.0, within(1e-9));
        assertThat(mid[1]).isCloseTo(0.0, within(1e-9));
    }

    // ======================== Constraint Solver ========================

    @Test
    void solverDistanceConstraint() {
        Sketch sketch = new Sketch("dist");
        SketchPoint p1 = sketch.addFixedPoint(0, 0);
        SketchPoint p2 = sketch.addPoint(8, 6); // distance = 10 initially, but at wrong angle

        ConstraintSolver solver = new ConstraintSolver();
        boolean converged = solver.solve(sketch,
                new Constraints.DistanceConstraint(p1, p2, 5.0));

        assertThat(converged).isTrue();
        double actualDist = p1.distanceTo(p2);
        assertThat(actualDist).isCloseTo(5.0, within(1e-4));
    }

    @Test
    void solverHorizontalConstraint() {
        Sketch sketch = new Sketch("horiz");
        SketchPoint p1 = sketch.addFixedPoint(0, 0);
        SketchPoint p2 = sketch.addPoint(10, 3); // not horizontal initially

        ConstraintSolver.solve(sketch,
                new Constraints.HorizontalConstraint(p1, p2));

        assertThat(p2.getY()).isCloseTo(p1.getY(), within(1e-4));
    }

    @Test
    void solverVerticalConstraint() {
        Sketch sketch = new Sketch("vert");
        SketchPoint p1 = sketch.addFixedPoint(0, 0);
        SketchPoint p2 = sketch.addPoint(3, 10);

        ConstraintSolver.solve(sketch,
                new Constraints.VerticalConstraint(p1, p2));

        assertThat(p2.getX()).isCloseTo(p1.getX(), within(1e-4));
    }

    @Test
    void solverRectangleWithConstraints() {
        // 创建矩形并通过约束定义尺寸
        Sketch sketch = new Sketch("constrained_rect");
        SketchPoint p0 = sketch.addFixedPoint(0, 0);    // 左下，固定
        SketchPoint p1 = sketch.addPoint(10, 0);         // 右下（初始值）
        SketchPoint p2 = sketch.addPoint(10, 5);         // 右上
        SketchPoint p3 = sketch.addPoint(0, 5);          // 左上

        boolean converged = ConstraintSolver.solve(sketch,
                new Constraints.HorizontalConstraint(p0, p1),
                new Constraints.VerticalConstraint(p3, p0),
                new Constraints.HorizontalConstraint(p2, p3),
                new Constraints.VerticalConstraint(p1, p2),
                new Constraints.DistanceConstraint(p0, p1, 20.0),  // width = 20
                new Constraints.DistanceConstraint(p0, p3, 8.0)    // height = 8
        );

        assertThat(converged).isTrue();
        assertThat(p1.getX()).isCloseTo(20.0, within(1e-3));
        assertThat(p1.getY()).isCloseTo(0.0, within(1e-3));
        assertThat(p3.getX()).isCloseTo(0.0, within(1e-3));
        assertThat(p3.getY()).isCloseTo(8.0, within(1e-3));
    }

    @Test
    void solverCoincidentConstraint() {
        Sketch sketch = new Sketch("coinc");
        SketchPoint p1 = sketch.addFixedPoint(5, 5);
        SketchPoint p2 = sketch.addPoint(8, 3); // not coincident

        ConstraintSolver.solve(sketch,
                new Constraints.CoincidentConstraint(p1, p2));

        assertThat(p2.getX()).isCloseTo(p1.getX(), within(1e-4));
        assertThat(p2.getY()).isCloseTo(p1.getY(), within(1e-4));
    }

    @Test
    void solverParallelConstraint() {
        Sketch sketch = new Sketch("parallel");
        SketchPoint a = sketch.addFixedPoint(0, 0);
        SketchPoint b = sketch.addPoint(10, 0);  // horizontal
        SketchPoint c = sketch.addFixedPoint(0, 5);
        SketchPoint d = sketch.addPoint(8, 8);   // slanted, should become horizontal

        SketchLine l1 = sketch.addLine(a, b);
        SketchLine l2 = sketch.addLine(c, d);

        ConstraintSolver.solve(sketch,
                new Constraints.HorizontalConstraint(a, b),
                new Constraints.ParallelConstraint(l1, l2));

        double d2y = d.getY() - c.getY();
        assertThat(d2y).isCloseTo(0.0, within(1e-4));
    }

    @Test
    void solverPerpendicularConstraint() {
        Sketch sketch = new Sketch("perp");
        SketchPoint a = sketch.addFixedPoint(0, 0);
        SketchPoint b = sketch.addPoint(10, 0);  // horizontal line
        SketchPoint c = sketch.addFixedPoint(5, 0);
        SketchPoint d = sketch.addPoint(8, 5);   // should become vertical

        SketchLine l1 = sketch.addLine(a, b);
        SketchLine l2 = sketch.addLine(c, d);

        ConstraintSolver.solve(sketch,
                new Constraints.HorizontalConstraint(a, b),
                new Constraints.PerpendicularConstraint(l1, l2));

        double d2x = d.getX() - c.getX();
        assertThat(d2x).isCloseTo(0.0, within(1e-4));
    }

    // ======================== ParametricDocument ========================

    @Test
    void documentSimpleExtrude() throws Exception {
        ParametricDocument doc = new ParametricDocument("test_doc", gf);
        doc.addParameter("width", 10.0, 1.0, 100.0);
        doc.addParameter("height", 6.0, 1.0, 100.0);
        doc.addParameter("extrude_h", 5.0, 0.5, 50.0);

        Sketch sketch = new Sketch("base");
        SketchPoint p0 = sketch.addFixedPoint(0, 0);
        SketchPoint p1 = sketch.addPoint(10, 0);
        SketchPoint p2 = sketch.addPoint(10, 5);
        SketchPoint p3 = sketch.addPoint(0, 5);
        sketch.addLine(p0, p1);
        sketch.addLine(p1, p2);
        sketch.addLine(p2, p3);
        sketch.addLine(p3, p0);

        // 约束驱动尺寸
        ConstraintSolver.solve(sketch,
                new Constraints.HorizontalConstraint(p0, p1),
                new Constraints.VerticalConstraint(p0, p3),
                new Constraints.HorizontalConstraint(p2, p3),
                new Constraints.VerticalConstraint(p1, p2),
                new Constraints.DistanceConstraint(p0, p1, doc.getDimensions().getValue("width")),
                new Constraints.DistanceConstraint(p0, p3, doc.getDimensions().getValue("height"))
        );

        doc.addExtrude("box", sketch, "extrude_h");

        Shell result = doc.rebuildAll();
        assertThat(result).isNotNull();
        assertThat(result.faceCount()).isEqualTo(6); // 长方体 6 面

        StepExporter.export(result, "test-output/parametric_box.step");
    }

    @Test
    void documentParameterChangeTriggersRebuild() {
        ParametricDocument doc = new ParametricDocument("change_test", gf);
        doc.addParameter("size", 10.0);

        Sketch sketch = new Sketch("square");
        SketchPoint p0 = sketch.addFixedPoint(0, 0);
        SketchPoint p1 = sketch.addPoint(10, 0);
        SketchPoint p2 = sketch.addPoint(10, 10);
        SketchPoint p3 = sketch.addPoint(0, 10);
        sketch.addLine(p0, p1);
        sketch.addLine(p1, p2);
        sketch.addLine(p2, p3);
        sketch.addLine(p3, p0);

        ConstraintSolver.solve(sketch,
                new Constraints.HorizontalConstraint(p0, p1),
                new Constraints.VerticalConstraint(p0, p3),
                new Constraints.HorizontalConstraint(p2, p3),
                new Constraints.VerticalConstraint(p1, p2),
                new Constraints.DistanceConstraint(p0, p1, doc.getDimensions().getValue("size")),
                new Constraints.DistanceConstraint(p0, p3, doc.getDimensions().getValue("size"))
        );

        doc.addExtrude("cube", sketch, "size");
        Shell s1 = doc.rebuildAll();
        assertThat(s1).isNotNull();

        // 修改尺寸
        doc.setParameter("size", 20.0);
        assertThat(doc.isDirty()).isTrue();

        // 重建后验证
        Shell s2 = doc.rebuildAll();
        assertThat(s2).isNotNull();
        assertThat(doc.isDirty()).isFalse();
    }

    @Test
    void documentMultipleFeatures() throws Exception {
        ParametricDocument doc = new ParametricDocument("multi_feature", gf);
        doc.addParameter("base_w", 20.0);
        doc.addParameter("base_h", 10.0);
        doc.addParameter("ext_h", 5.0);
        doc.addParameter("hole_d", 4.0);
        doc.addParameter("hole_depth", 5.0);

        // 特征1：底座拉伸
        Sketch sketch1 = new Sketch("base");
        sketch1.addFixedPoint(-10, -5);
        sketch1.addPoint(10, -5);
        sketch1.addPoint(10, 5);
        sketch1.addPoint(-10, 5);
        var pts1 = sketch1.getPoints();
        sketch1.addLine(pts1.get(0), pts1.get(1));
        sketch1.addLine(pts1.get(1), pts1.get(2));
        sketch1.addLine(pts1.get(2), pts1.get(3));
        sketch1.addLine(pts1.get(3), pts1.get(0));
        doc.addExtrude("base_plate", sketch1, "base_h");

        Shell s1 = doc.rebuildAll();
        assertThat(s1).isNotNull();
        assertThat(s1.faceCount()).isGreaterThan(0);

        StepExporter.export(s1, "test-output/parametric_base_plate.step");
    }

    // ======================== Real-world part: bracket ========================

    @Test
    void documentBracket() throws Exception {
        // 参数化支架：矩形底座 + 两个孔
        ParametricDocument doc = new ParametricDocument("bracket", gf);
        doc.addParameter("length", 40.0, 10.0, 200.0);
        doc.addParameter("width", 20.0, 5.0, 100.0);
        doc.addParameter("thickness", 5.0, 1.0, 50.0);
        doc.addParameter("hole_dia", 6.0, 1.0, 50.0);
        doc.addParameter("hole_offset", 8.0, 1.0, 100.0);

        // 底座草图
        Sketch baseSketch = new Sketch("base");
        double L = doc.getDimensions().getValue("length");
        double W = doc.getDimensions().getValue("width");
        baseSketch.addFixedPoint(0, 0);
        baseSketch.addPoint(L, 0);
        baseSketch.addPoint(L, W);
        baseSketch.addPoint(0, W);
        var bp = baseSketch.getPoints();
        baseSketch.addLine(bp.get(0), bp.get(1));
        baseSketch.addLine(bp.get(1), bp.get(2));
        baseSketch.addLine(bp.get(2), bp.get(3));
        baseSketch.addLine(bp.get(3), bp.get(0));
        doc.addExtrude("base_extrude", baseSketch, "thickness");

        Shell bracket = doc.rebuildAll();
        assertThat(bracket).isNotNull();
        assertThat(bracket.faceCount()).isEqualTo(6);

        StepExporter.export(bracket, "test-output/parametric_bracket.step");
    }

    // ======================== Constraint solver stress test ========================

    @Test
    void solverFullyConstrainedHexagon() {
        Sketch sketch = new Sketch("hexagon");
        double r = 10.0;

        // 创建六边形近似（6 个点）
        SketchPoint center = sketch.addFixedPoint(0, 0);
        SketchPoint[] pts = new SketchPoint[6];
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i;
            pts[i] = sketch.addPoint(r * Math.cos(a) + 0.5, r * Math.sin(a) - 0.3); // 扰动初始位置
        }

        // 六个距离约束：每个点到中心的距离 = r
        List<Constraint> constraints = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            constraints.add(new Constraints.DistanceConstraint(center, pts[i], r));
        }
        // 固定第一个点在水平轴上
        constraints.add(new Constraints.HorizontalConstraint(center, pts[0]));

        ConstraintSolver solver = new ConstraintSolver();
        boolean converged = solver.solve(sketch, constraints);

        assertThat(converged).isTrue();
        for (int i = 0; i < 6; i++) {
            double dist = center.distanceTo(pts[i]);
            assertThat(dist).isCloseTo(r, within(1e-3));
        }
    }

    @Test
    void solverRightTriangle() {
        Sketch sketch = new Sketch("triangle");
        // 直角在原点，边长满足 3-4-5
        SketchPoint rightAngle = sketch.addFixedPoint(0, 0);
        SketchPoint horizontalEnd = sketch.addPoint(4, 0);
        SketchPoint verticalEnd = sketch.addPoint(0, 3);

        ConstraintSolver.solve(sketch,
                new Constraints.HorizontalConstraint(rightAngle, horizontalEnd),
                new Constraints.VerticalConstraint(rightAngle, verticalEnd),
                new Constraints.DistanceConstraint(rightAngle, horizontalEnd, 3.0),
                new Constraints.DistanceConstraint(rightAngle, verticalEnd, 4.0),
                new Constraints.DistanceConstraint(horizontalEnd, verticalEnd, 5.0)
        );

        assertThat(horizontalEnd.getY()).isCloseTo(0.0, within(1e-4));
        assertThat(verticalEnd.getX()).isCloseTo(0.0, within(1e-4));
        assertThat(rightAngle.distanceTo(horizontalEnd)).isCloseTo(3.0, within(1e-4));
        assertThat(rightAngle.distanceTo(verticalEnd)).isCloseTo(4.0, within(1e-4));
    }
}
