package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ToroidalSurfaceTest {

    private static final double EPS = 1e-7;

    // For axis=UNIT_Z: uDir=UNIT_Y, vDir=-UNIT_X.
    // pointAt(theta, phi) = center + (R+r*cos(phi))*radialDir + r*sin(phi)*axisDir
    // where radialDir = cos(theta)*UNIT_Y + sin(theta)*(-UNIT_X)

    @Test
    void pointAtOuterEquator() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        Vec3 p = t.pointAt(0, 0);
        double r = 10.0 + 2.0;
        assertThat(p.x).isCloseTo(0.0, within(EPS));
        assertThat(p.y).isCloseTo(r, within(EPS));
        assertThat(p.z).isCloseTo(0.0, within(EPS));
    }

    @Test
    void pointAtInnerEquator() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        Vec3 p = t.pointAt(0, Math.PI);
        double r = 10.0 - 2.0;
        assertThat(p.x).isCloseTo(0.0, within(EPS));
        assertThat(p.y).isCloseTo(r, within(EPS));
        assertThat(p.z).isCloseTo(0.0, within(EPS));
    }

    @Test
    void pointAtTop() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        Vec3 p = t.pointAt(0, Math.PI / 2);
        assertThat(p.x).isCloseTo(0.0, within(EPS));
        assertThat(p.y).isCloseTo(10.0, within(EPS));
        assertThat(p.z).isCloseTo(2.0, within(EPS));
    }

    @Test
    void pointAtBottom() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        Vec3 p = t.pointAt(0, -Math.PI / 2);
        assertThat(p.x).isCloseTo(0.0, within(EPS));
        assertThat(p.y).isCloseTo(10.0, within(EPS));
        assertThat(p.z).isCloseTo(-2.0, within(EPS));
    }

    @Test
    void pointAt90Degrees() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        Vec3 p = t.pointAt(Math.PI / 2, 0);
        double r = 10.0 + 2.0;
        assertThat(p.x).isCloseTo(-r, within(EPS));
        assertThat(p.y).isCloseTo(0.0, within(EPS));
        assertThat(p.z).isCloseTo(0.0, within(EPS));
    }

    @Test
    void paramDomain() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        assertThat(t.getUMin()).isCloseTo(0.0, within(EPS));
        assertThat(t.getUMax()).isCloseTo(2.0 * Math.PI, within(EPS));
        assertThat(t.getVMin()).isCloseTo(0.0, within(EPS));
        assertThat(t.getVMax()).isCloseTo(2.0 * Math.PI, within(EPS));
    }

    @Test
    void normalAtOuterEquator() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        Vec3 n = t.normalAt(0, 0);
        // radial=UNIT_Y, normal = radial*cos(0) + axisDir*sin(0) = UNIT_Y
        assertThat(n.x).isCloseTo(0.0, within(EPS));
        assertThat(n.y).isCloseTo(1.0, within(EPS));
        assertThat(n.z).isCloseTo(0.0, within(EPS));
    }

    @Test
    void normalAtTop() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        Vec3 n = t.normalAt(0, Math.PI / 2);
        // radial=UNIT_Y, normal = radial*0 + axisDir*1 = UNIT_Z
        assertThat(n.x).isCloseTo(0.0, within(EPS));
        assertThat(n.y).isCloseTo(0.0, within(EPS));
        assertThat(n.z).isCloseTo(1.0, within(EPS));
    }

    @Test
    void isParamInDomain() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        assertThat(t.isParamInDomain(0, 0)).isTrue();
        assertThat(t.isParamInDomain(Math.PI, Math.PI)).isTrue();
        assertThat(t.isParamInDomain(2 * Math.PI - 1e-8, 2 * Math.PI - 1e-8)).isTrue();
        assertThat(t.isParamInDomain(-0.1, -0.1)).isTrue(); // wraps
    }

    @Test
    void getType() {
        ToroidalSurface t = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        assertThat(t.getType()).isEqualTo(Surface.SurfaceType.TOROIDAL);
    }

    @Test
    void equalsSameTorus() {
        ToroidalSurface a = new ToroidalSurface(new Vec3(0, 0, 0), Vec3.UNIT_Z, 10.0, 2.0);
        ToroidalSurface b = new ToroidalSurface(new Vec3(0, 0, 0), Vec3.UNIT_Z, 10.0, 2.0);
        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    void equalsDifferentMajorRadius() {
        ToroidalSurface a = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        ToroidalSurface b = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 8.0, 2.0);
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void equalsDifferentMinorRadius() {
        ToroidalSurface a = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 2.0);
        ToroidalSurface b = new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10.0, 1.0);
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void equalsDifferentCenter() {
        ToroidalSurface a = new ToroidalSurface(new Vec3(0, 0, 0), Vec3.UNIT_Z, 10.0, 2.0);
        ToroidalSurface b = new ToroidalSurface(new Vec3(5, 0, 0), Vec3.UNIT_Z, 10.0, 2.0);
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void pointAtRoundTrip() {
        ToroidalSurface t = new ToroidalSurface(new Vec3(1, 2, 3), Vec3.UNIT_Z, 10.0, 2.0);
        for (int i = 0; i < 20; i++) {
            double theta = i * Math.PI / 10;
            double phi = i * Math.PI / 10;
            Vec3 p = t.pointAt(theta, phi);
            double dist = p.sub(t.center).length();
            assertThat(dist).isBetween(t.majorRadius - t.minorRadius - 1e-6,
                    t.majorRadius + t.minorRadius + 1e-6);
        }
    }

    @Test
    void constructorRejectsNegativeMajorRadius() {
        assertThatThrownBy(() -> new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, -1, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructorRejectsNegativeMinorRadius() {
        assertThatThrownBy(() -> new ToroidalSurface(Vec3.ZERO, Vec3.UNIT_Z, 10, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
