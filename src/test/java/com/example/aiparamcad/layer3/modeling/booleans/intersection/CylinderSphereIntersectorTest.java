package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class CylinderSphereIntersectorTest {

    private static final double EPS = 1e-5;

    @Test
    void cylinderThroughSphereCenter() {
        CylindricalSurface cyl = CylindricalSurface.createAlongZ(Vec3.ZERO, 3.0, 20);
        SphereSurface sphere = new SphereSurface(new Vec3(0, 0, 10), 5.0);

        Face faceA = new Face(1, cyl, true);
        Face faceB = new Face(2, sphere, true);

        CylinderSphereIntersector intersector = new CylinderSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isNotEmpty();
        for (IntersectionCurve ic : curves) {
            List<Vec3> pts = ic.getPolyline3D();
            assertThat(pts).isNotEmpty();
            for (Vec3 p : pts) {
                double distToAxis = Math.sqrt(p.x * p.x + p.y * p.y);
                assertThat(distToAxis).isCloseTo(3.0, within(1e-4));
                assertThat(p.distanceTo(sphere.center)).isCloseTo(5.0, within(1e-4));
            }
            assertThat(ic.getPcurveA()).isNotNull();
            assertThat(ic.getPcurveB()).isNotNull();
        }
    }

    @Test
    void cylinderOutsideSphereNoIntersection() {
        CylindricalSurface cyl = CylindricalSurface.createAlongZ(new Vec3(20, 0, 0), 2.0, 10);
        SphereSurface sphere = new SphereSurface(Vec3.ZERO, 3.0);

        Face faceA = new Face(1, cyl, true);
        Face faceB = new Face(2, sphere, true);

        CylinderSphereIntersector intersector = new CylinderSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }

    @Test
    void cylinderTangentToSphere() {
        CylindricalSurface cyl = CylindricalSurface.createAlongZ(new Vec3(5, 0, 0), 2.0, 10);
        SphereSurface sphere = new SphereSurface(new Vec3(0, 0, 5), 3.0);

        Face faceA = new Face(1, cyl, true);
        Face faceB = new Face(2, sphere, true);

        CylinderSphereIntersector intersector = new CylinderSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }

    @Test
    void cylinderFullyInsideSphere() {
        CylindricalSurface cyl = CylindricalSurface.createAlongZ(Vec3.ZERO, 2.0, 6);
        SphereSurface sphere = new SphereSurface(Vec3.ZERO, 10.0);

        Face faceA = new Face(1, cyl, true);
        Face faceB = new Face(2, sphere, true);

        CylinderSphereIntersector intersector = new CylinderSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        // 圆柱完全在球内，无交线
        assertThat(curves).isEmpty();
    }

    @Test
    void cylindersIntersectionPointsAreOnBothSurfaces() {
        CylindricalSurface cyl = new CylindricalSurface(
                new Vec3(0, 0, 0), Vec3.UNIT_Z, 4.0, 0, 20);
        SphereSurface sphere = new SphereSurface(new Vec3(3, 0, 10), 6.0);

        Face faceA = new Face(1, cyl, true);
        Face faceB = new Face(2, sphere, true);

        CylinderSphereIntersector intersector = new CylinderSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        if (!curves.isEmpty()) {
            for (IntersectionCurve ic : curves) {
                for (Vec3 p : ic.getPolyline3D()) {
                    double distToAxis = Math.sqrt(p.x * p.x + p.y * p.y);
                    assertThat(distToAxis).isCloseTo(4.0, within(1e-4));
                    assertThat(p.distanceTo(sphere.center)).isCloseTo(6.0, within(1e-4));
                }
            }
        }
    }
}
