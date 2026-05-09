package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class SphereSurfaceTest {

    private static final double EPS = 1e-7;

    @Test
    void pointAtEquator() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 5.0);
        Vec3 p = s.pointAt(0, Math.PI / 2);
        assertThat(p.x).isCloseTo(5.0, within(EPS));
        assertThat(p.y).isCloseTo(0.0, within(EPS));
        assertThat(p.z).isCloseTo(0.0, within(EPS));
    }

    @Test
    void pointAtNorthPole() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 3.0);
        Vec3 p = s.pointAt(0, 0);
        assertThat(p.x).isCloseTo(0.0, within(EPS));
        assertThat(p.y).isCloseTo(0.0, within(EPS));
        assertThat(p.z).isCloseTo(3.0, within(EPS));
    }

    @Test
    void pointAtSouthPole() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 3.0);
        Vec3 p = s.pointAt(0, Math.PI);
        assertThat(p.x).isCloseTo(0.0, within(EPS));
        assertThat(p.y).isCloseTo(0.0, within(EPS));
        assertThat(p.z).isCloseTo(-3.0, within(EPS));
    }

    @Test
    void pointAtWithOffsetCenter() {
        SphereSurface s = new SphereSurface(new Vec3(10, 0, 0), 2.0);
        Vec3 p = s.pointAt(Math.PI / 2, Math.PI / 2);
        assertThat(p.x).isCloseTo(10.0, within(EPS));
        assertThat(p.y).isCloseTo(2.0, within(EPS));
        assertThat(p.z).isCloseTo(0.0, within(EPS));
    }

    @Test
    void paramDomain() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 1.0);
        assertThat(s.getUMin()).isCloseTo(0.0, within(EPS));
        assertThat(s.getUMax()).isCloseTo(2.0 * Math.PI, within(EPS));
        assertThat(s.getVMin()).isCloseTo(0.0, within(EPS));
        assertThat(s.getVMax()).isCloseTo(Math.PI, within(EPS));
    }

    @Test
    void normalAtEquatorPointsOutward() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 1.0);
        Vec3 n = s.normalAt(0, Math.PI / 2);
        assertThat(n.x).isCloseTo(1.0, within(EPS));
        assertThat(n.y).isCloseTo(0.0, within(EPS));
        assertThat(n.z).isCloseTo(0.0, within(EPS));
    }

    @Test
    void normalAtPole() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 1.0);
        Vec3 n = s.normalAt(0, 0);
        assertThat(n.x).isCloseTo(0.0, within(EPS));
        assertThat(n.y).isCloseTo(0.0, within(EPS));
        assertThat(n.z).isCloseTo(1.0, within(EPS));
    }

    @Test
    void toParamsEquator() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 5.0);
        double[] uv = s.toParams(new Vec3(5, 0, 0));
        assertThat(uv[0]).isCloseTo(0.0, within(EPS));
        assertThat(uv[1]).isCloseTo(Math.PI / 2, within(EPS));
    }

    @Test
    void toParamsNorthPole() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 2.0);
        double[] uv = s.toParams(new Vec3(0, 0, 2));
        assertThat(uv[1]).isCloseTo(0.0, within(EPS));
    }

    @Test
    void toParamsAtOrigin() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 2.0);
        double[] uv = s.toParams(Vec3.ZERO);
        assertThat(uv[0]).isCloseTo(0.0, within(EPS));
        assertThat(uv[1]).isCloseTo(0.0, within(EPS));
    }

    @Test
    void isParamInDomain() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 1.0);
        assertThat(s.isParamInDomain(0, 0)).isTrue();
        assertThat(s.isParamInDomain(Math.PI, Math.PI / 2)).isTrue();
        assertThat(s.isParamInDomain(2 * Math.PI - 1e-8, Math.PI)).isTrue();
        assertThat(s.isParamInDomain(-0.1, 0.5)).isTrue(); // wraps around
    }

    @Test
    void isParamInDomainOutOfRange() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 1.0);
        assertThat(s.isParamInDomain(0, -0.1)).isFalse();
        assertThat(s.isParamInDomain(0, Math.PI + 0.1)).isFalse();
    }

    @Test
    void equalsSameSphere() {
        SphereSurface a = new SphereSurface(new Vec3(1, 2, 3), 5.0);
        SphereSurface b = new SphereSurface(new Vec3(1, 2, 3), 5.0);
        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    void equalsDifferentRadius() {
        SphereSurface a = new SphereSurface(Vec3.ZERO, 5.0);
        SphereSurface b = new SphereSurface(Vec3.ZERO, 3.0);
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void equalsDifferentCenter() {
        SphereSurface a = new SphereSurface(new Vec3(0, 0, 0), 5.0);
        SphereSurface b = new SphereSurface(new Vec3(1, 0, 0), 5.0);
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void getType() {
        SphereSurface s = new SphereSurface(Vec3.ZERO, 1.0);
        assertThat(s.getType()).isEqualTo(Surface.SurfaceType.SPHERE);
    }

    @Test
    void pointAtThenToParamsRoundTrip() {
        SphereSurface s = new SphereSurface(new Vec3(1, -2, 3), 4.0);
        for (int i = 0; i < 20; i++) {
            double theta = i * Math.PI / 10;
            double phi = Math.PI / 4;
            Vec3 p = s.pointAt(theta, phi);
            double[] uv = s.toParams(p);
            Vec3 q = s.pointAt(uv[0], uv[1]);
            assertThat(q.distanceTo(p)).isLessThan(1e-6);
        }
    }

    @Test
    void constructorRejectsNegativeRadius() {
        assertThatThrownBy(() -> new SphereSurface(Vec3.ZERO, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructorRejectsZeroRadius() {
        assertThatThrownBy(() -> new SphereSurface(Vec3.ZERO, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
