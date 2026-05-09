package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class SphereSphereIntersectorTest {

    private static final double EPS = 1e-6;

    @Test
    void intersectingSpheresProduceCircle() {
        SphereSurface s1 = new SphereSurface(Vec3.ZERO, 5.0);
        SphereSurface s2 = new SphereSurface(new Vec3(3, 0, 0), 5.0);

        Face faceA = new Face(1, s1, true);
        Face faceB = new Face(2, s2, true);

        SphereSphereIntersector intersector = new SphereSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).hasSize(1);
        IntersectionCurve ic = curves.get(0);
        List<Vec3> polyline = ic.getPolyline3D();
        assertThat(polyline).isNotEmpty();
        for (Vec3 p : polyline) {
            assertThat(p.distanceTo(s1.center)).isCloseTo(5.0, within(1e-4));
            assertThat(p.distanceTo(s2.center)).isCloseTo(5.0, within(1e-4));
        }
    }

    @Test
    void disjointSpheresNoIntersection() {
        SphereSurface s1 = new SphereSurface(Vec3.ZERO, 2.0);
        SphereSurface s2 = new SphereSurface(new Vec3(10, 0, 0), 2.0);

        Face faceA = new Face(1, s1, true);
        Face faceB = new Face(2, s2, true);

        SphereSphereIntersector intersector = new SphereSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }

    @Test
    void oneSphereInsideAnotherNoIntersection() {
        SphereSurface s1 = new SphereSurface(Vec3.ZERO, 10.0);
        SphereSurface s2 = new SphereSurface(Vec3.ZERO, 3.0);

        Face faceA = new Face(1, s1, true);
        Face faceB = new Face(2, s2, true);

        SphereSphereIntersector intersector = new SphereSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }

    @Test
    void tangentSpheresNoIntersection() {
        SphereSurface s1 = new SphereSurface(Vec3.ZERO, 3.0);
        SphereSurface s2 = new SphereSurface(new Vec3(6, 0, 0), 3.0);

        Face faceA = new Face(1, s1, true);
        Face faceB = new Face(2, s2, true);

        SphereSphereIntersector intersector = new SphereSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty(); // tangent = point contact
    }

    @Test
    void concentricSpheresNoIntersection() {
        SphereSurface s1 = new SphereSurface(Vec3.ZERO, 5.0);
        SphereSurface s2 = new SphereSurface(Vec3.ZERO, 3.0);

        Face faceA = new Face(1, s1, true);
        Face faceB = new Face(2, s2, true);

        SphereSphereIntersector intersector = new SphereSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }

    @Test
    void intersectingSpheresHavePcurves() {
        SphereSurface s1 = new SphereSurface(Vec3.ZERO, 5.0);
        SphereSurface s2 = new SphereSurface(new Vec3(4, 0, 0), 5.0);

        Face faceA = new Face(1, s1, true);
        Face faceB = new Face(2, s2, true);

        SphereSphereIntersector intersector = new SphereSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).hasSize(1);
        IntersectionCurve ic = curves.get(0);
        assertThat(ic.getPcurveA()).isNotNull();
        assertThat(ic.getPcurveB()).isNotNull();
        assertThat(ic.getPcurveA().size()).isGreaterThan(1);
        assertThat(ic.getPcurveB().size()).isGreaterThan(1);
    }

    @Test
    void intersectingSpheresHasExactCurve() {
        SphereSurface s1 = new SphereSurface(Vec3.ZERO, 4.0);
        SphereSurface s2 = new SphereSurface(new Vec3(2, 0, 0), 4.0);

        Face faceA = new Face(1, s1, true);
        Face faceB = new Face(2, s2, true);

        SphereSphereIntersector intersector = new SphereSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).hasSize(1);
        assertThat(curves.get(0).getExactCurve3D()).isNotNull();
    }
}
