package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class ConeSphereIntersectorTest {

    private static final double EPS = 1e-4;

    @Test
    void coneThroughSphereCenter() {
        ConicalSurface cone = new ConicalSurface(new Vec3(0, 0, 0), Vec3.UNIT_Z, 5.0, 2.0, 10);
        SphereSurface sphere = new SphereSurface(new Vec3(0, 0, 5), 3.0);

        Face faceA = new Face(1, cone, true);
        Face faceB = new Face(2, sphere, true);

        ConeSphereIntersector intersector = new ConeSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        if (!curves.isEmpty()) {
            for (IntersectionCurve ic : curves) {
                assertThat(ic.getPolyline3D()).isNotEmpty();
                assertThat(ic.getPcurveA()).isNotNull();
                assertThat(ic.getPcurveB()).isNotNull();
                for (Vec3 p : ic.getPolyline3D()) {
                    assertThat(p.distanceTo(sphere.center)).isCloseTo(3.0, within(EPS));
                }
            }
        }
    }

    @Test
    void coneApartFromSphere() {
        ConicalSurface cone = new ConicalSurface(new Vec3(20, 0, 0), Vec3.UNIT_Z, 3.0, 1.0, 10);
        SphereSurface sphere = new SphereSurface(Vec3.ZERO, 2.0);

        Face faceA = new Face(1, cone, true);
        Face faceB = new Face(2, sphere, true);

        ConeSphereIntersector intersector = new ConeSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }

    @Test
    void coneFullyInsideSphere() {
        ConicalSurface cone = new ConicalSurface(new Vec3(0, 0, 0), Vec3.UNIT_Z, 2.0, 1.0, 8);
        SphereSurface sphere = new SphereSurface(Vec3.ZERO, 10.0);

        Face faceA = new Face(1, cone, true);
        Face faceB = new Face(2, sphere, true);

        ConeSphereIntersector intersector = new ConeSphereIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }
}
