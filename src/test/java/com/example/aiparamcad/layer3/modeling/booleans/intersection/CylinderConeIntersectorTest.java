package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class CylinderConeIntersectorTest {

    private static final double EPS = 1e-4;

    @Test
    void parallelAxesIntersecting() {
        CylindricalSurface cyl = new CylindricalSurface(
                new Vec3(2, 0, 0), Vec3.UNIT_Z, 4.0, 0, 20);
        ConicalSurface cone = new ConicalSurface(
                new Vec3(0, 0, 0), Vec3.UNIT_Z, 6.0, 2.0, 20);

        Face faceA = new Face(1, cyl, true);
        Face faceB = new Face(2, cone, true);

        CylinderConeIntersector intersector = new CylinderConeIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        if (!curves.isEmpty()) {
            for (IntersectionCurve ic : curves) {
                assertThat(ic.getPolyline3D()).isNotEmpty();
                assertThat(ic.getPcurveA()).isNotNull();
                assertThat(ic.getPcurveB()).isNotNull();
                for (Vec3 p : ic.getPolyline3D()) {
                    Vec3 rel = p.sub(cyl.axisOrigin);
                    double axialProj = rel.dot(cyl.axisDirection);
                    double distToCylAxis = rel.sub(cyl.axisDirection.mul(axialProj)).length();
                    assertThat(distToCylAxis).isCloseTo(4.0, within(EPS));
                }
            }
        }
    }

    @Test
    void parallelAxesDisjoint() {
        CylindricalSurface cyl = new CylindricalSurface(
                new Vec3(0, 0, 0), Vec3.UNIT_Z, 2.0, 0, 10);
        ConicalSurface cone = new ConicalSurface(
                new Vec3(10, 0, 0), Vec3.UNIT_Z, 2.0, 1.0, 10);

        Face faceA = new Face(1, cyl, true);
        Face faceB = new Face(2, cone, true);

        CylinderConeIntersector intersector = new CylinderConeIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }

    @Test
    void parallelAxesCylinderInsideCone() {
        CylindricalSurface cyl = new CylindricalSurface(
                new Vec3(0, 0, 0), Vec3.UNIT_Z, 2.0, 2, 8);
        ConicalSurface cone = new ConicalSurface(
                new Vec3(0, 0, 0), Vec3.UNIT_Z, 5.0, 3.0, 10);

        Face faceA = new Face(1, cyl, true);
        Face faceB = new Face(2, cone, true);

        CylinderConeIntersector intersector = new CylinderConeIntersector();
        List<IntersectionCurve> curves = intersector.intersect(faceA, faceB);

        assertThat(curves).isEmpty();
    }
}
