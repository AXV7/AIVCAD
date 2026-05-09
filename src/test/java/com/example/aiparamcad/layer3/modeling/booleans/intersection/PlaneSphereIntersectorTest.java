package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class PlaneSphereIntersectorTest {

    private static final double EPS = 1e-6;

    @Test
    void planeThroughCenterProducesGreatCircle() {
        PlaneSurface plane = new PlaneSurface(Vec3.ZERO, Vec3.UNIT_Z);
        SphereSurface sphere = new SphereSurface(Vec3.ZERO, 5.0);

        Face faceA = new Face(1, plane, true);
        Face faceB = new Face(2, sphere, true);

        PlaneSphereIntersector intersector = new PlaneSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).hasSize(1);
        IntersectionCurve ic = curves.get(0);
        List<Vec3> polyline = ic.getPolyline3D();
        assertThat(polyline).isNotEmpty();
        for (Vec3 p : polyline) {
            assertThat(plane.signedDistanceTo(p)).isLessThan(1e-5);
            assertThat(p.distanceTo(sphere.center)).isCloseTo(5.0, within(1e-4));
        }
    }

    @Test
    void planeAboveSphereNoIntersection() {
        PlaneSurface plane = new PlaneSurface(new Vec3(0, 0, 10), Vec3.UNIT_Z);
        SphereSurface sphere = new SphereSurface(Vec3.ZERO, 3.0);

        Face faceA = new Face(1, plane, true);
        Face faceB = new Face(2, sphere, true);

        PlaneSphereIntersector intersector = new PlaneSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }

    @Test
    void planeTangentToSphere() {
        PlaneSurface plane = new PlaneSurface(new Vec3(0, 0, 4), Vec3.UNIT_Z);
        SphereSurface sphere = new SphereSurface(Vec3.ZERO, 4.0);

        Face faceA = new Face(1, plane, true);
        Face faceB = new Face(2, sphere, true);

        PlaneSphereIntersector intersector = new PlaneSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty(); // tangent = point contact, no curve
    }

    @Test
    void planeCutsSmallCircle() {
        PlaneSurface plane = new PlaneSurface(new Vec3(0, 0, 2), Vec3.UNIT_Z);
        SphereSurface sphere = new SphereSurface(Vec3.ZERO, 5.0);

        Face faceA = new Face(1, plane, true);
        Face faceB = new Face(2, sphere, true);

        PlaneSphereIntersector intersector = new PlaneSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).hasSize(1);
        List<Vec3> polyline = curves.get(0).getPolyline3D();
        assertThat(polyline).isNotEmpty();
        double expectedRadius = Math.sqrt(5.0 * 5.0 - 2.0 * 2.0);
        for (Vec3 p : polyline) {
            assertThat(plane.signedDistanceTo(p)).isLessThan(1e-5);
            assertThat(p.distanceTo(sphere.center)).isCloseTo(5.0, within(1e-4));
            // 在平面上，交线圆的圆心是 (0,0,2)，半径应为 3
            assertThat(new Vec3(p.x, p.y, 0).length()).isCloseTo(expectedRadius, within(1e-4));
        }
    }

    @Test
    void planeIntersectsSphereHasPcurves() {
        PlaneSurface plane = new PlaneSurface(Vec3.ZERO, Vec3.UNIT_Z);
        SphereSurface sphere = new SphereSurface(Vec3.ZERO, 3.0);

        Face faceA = new Face(1, plane, true);
        Face faceB = new Face(2, sphere, true);

        PlaneSphereIntersector intersector = new PlaneSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).hasSize(1);
        IntersectionCurve ic = curves.get(0);
        assertThat(ic.getPcurveA()).isNotNull();
        assertThat(ic.getPcurveB()).isNotNull();
        assertThat(ic.getPcurveA().size()).isGreaterThan(1);
        assertThat(ic.getPcurveB().size()).isGreaterThan(1);
    }
}
