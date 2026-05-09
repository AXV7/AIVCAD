package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 球面，不可变。
 * 参数化：u = θ (方位角 [0, 2π))，v = φ (极角 [0, π])。
 * pointAt(θ,φ) = center + radius * (cosθ*sinφ, sinθ*sinφ, cosφ)
 * 法向始终指向外侧（径向）。
 */
public class SphereSurface extends Surface {

    public final Vec3 center;
    public final double radius;

    private static final double EPS = 1e-7;

    public SphereSurface(Vec3 center, double radius) {
        if (radius <= 0) throw new IllegalArgumentException("Radius must be positive");
        this.center = center;
        this.radius = radius;
    }

    @Override
    public Vec3 pointAt(double theta, double phi) {
        double sinPhi = Math.sin(phi);
        double x = center.x + radius * Math.cos(theta) * sinPhi;
        double y = center.y + radius * Math.sin(theta) * sinPhi;
        double z = center.z + radius * Math.cos(phi);
        return new Vec3(x, y, z);
    }

    @Override
    public double getUMin() { return 0.0; }

    @Override
    public double getUMax() { return 2.0 * Math.PI; }

    @Override
    public double getVMin() { return 0.0; }

    @Override
    public double getVMax() { return Math.PI; }

    @Override
    public SurfaceType getType() { return SurfaceType.SPHERE; }

    @Override
    public Vec3 normalAt(double theta, double phi) {
        double sinPhi = Math.sin(phi);
        double nx = Math.cos(theta) * sinPhi;
        double ny = Math.sin(theta) * sinPhi;
        double nz = Math.cos(phi);
        return new Vec3(nx, ny, nz);
    }

    @Override
    public boolean isParamInDomain(double u, double v) {
        double theta = u % (2.0 * Math.PI);
        if (theta < 0) theta += 2.0 * Math.PI;
        return theta >= getUMin() - 1e-12 && theta <= getUMax() + 1e-12 &&
                v >= getVMin() - 1e-12 && v <= getVMax() + 1e-12;
    }

    public double[] toParams(Vec3 point) {
        Vec3 rel = point.sub(center);
        double r = rel.length();
        if (r < EPS) return new double[]{0.0, 0.0};
        double phi = Math.acos(rel.z / r);
        double theta = Math.atan2(rel.y, rel.x);
        if (theta < 0) theta += 2.0 * Math.PI;
        return new double[]{theta, phi};
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SphereSurface)) return false;
        SphereSurface that = (SphereSurface) o;
        return Math.abs(this.radius - that.radius) < EPS &&
                this.center.epsilonEquals(that.center, EPS);
    }

    @Override
    public int hashCode() {
        double tol = 1e-7;
        long r = Math.round(radius / tol);
        long cx = Math.round(center.x / tol);
        long cy = Math.round(center.y / tol);
        long cz = Math.round(center.z / tol);
        return Objects.hash(r, cx, cy, cz);
    }

    @Override
    public String toString() {
        return String.format("Sphere[center=%s, radius=%.6f]", center, radius);
    }
}
