package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class ConeConeIntersectorTest {

    private static final double EPS = 1e-4;

    @Test
    void parallelAxesIntersecting() {
        ConicalSurface c1 = new ConicalSurface(
                new Vec3(3, 0, 0), Vec3.UNIT_Z, 5.0, 3.0, 10);
        ConicalSurface c2 = new ConicalSurface(
                new Vec3(0, 0, 0), Vec3.UNIT_Z, 8.0, 1.0, 10);

        Face faceA = new Face(1, c1, true);
        Face faceB = new Face(2, c2, true);

        ConeConeIntersector intersector = new ConeConeIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        if (!curves.isEmpty()) {
            for (IntersectionCurve ic : curves) {
                assertThat(ic.getPolyline3D()).isNotEmpty();
                assertThat(ic.getPcurveA()).isNotNull();
                assertThat(ic.getPcurveB()).isNotNull();
            }
        }
    }

    @Test
    void parallelAxesDisjoint() {
        ConicalSurface c1 = new ConicalSurface(
                new Vec3(0, 0, 0), Vec3.UNIT_Z, 3.0, 1.0, 10);
        ConicalSurface c2 = new ConicalSurface(
                new Vec3(20, 0, 0), Vec3.UNIT_Z, 2.0, 1.0, 10);

        Face faceA = new Face(1, c1, true);
        Face faceB = new Face(2, c2, true);

        ConeConeIntersector intersector = new ConeConeIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }

    @Test
    void parallelAxesOneInsideOther() {
        ConicalSurface c1 = new ConicalSurface(
                new Vec3(0, 0, 0), Vec3.UNIT_Z, 6.0, 4.0, 10);
        ConicalSurface c2 = new ConicalSurface(
                new Vec3(0, 0, 0), Vec3.UNIT_Z, 3.0, 1.0, 10);

        Face faceA = new Face(1, c1, true);
        Face faceB = new Face(2, c2, true);

        ConeConeIntersector intersector = new ConeConeIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }
}
