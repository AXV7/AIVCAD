package com.example.aiparamcad.layer3.modeling.geometry.curve;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 三维空间中的双曲线分支（不可变）。
 * 参数化：pointAt(t) = center + uDir * a*cosh(t) + vDir * b*sinh(t)
 * 参数域 [tMin, tMax]。
 */
public class HyperbolaCurve extends Curve {

    public final Vec3 center;
    public final double a, b;        // 半实轴、半虚轴
    public final Vec3 normal;
    public final Vec3 uDir, vDir;
    private final double tMin, tMax;

    private static final double EPS = 1e-7;

    public HyperbolaCurve(Vec3 center, double a, double b, Vec3 normal, double tMin, double tMax) {
        if (a <= 0 || b <= 0) throw new IllegalArgumentException("Semi-axes must be positive");
        this.center = center;
        this.a = a;
        this.b = b;
        this.normal = normal.normalize();
        this.tMin = tMin;
        this.tMax = tMax;
        if (Math.abs(this.normal.z) < 0.9) {
            this.uDir = this.normal.cross(Vec3.UNIT_Z).normalize();
        } else {
            this.uDir = this.normal.cross(Vec3.UNIT_X).normalize();
        }
        this.vDir = this.normal.cross(this.uDir).normalize();
    }

    @Override
    public Vec3 pointAt(double t) {
        return center.add(uDir.mul(a * Math.cosh(t))).add(vDir.mul(b * Math.sinh(t)));
    }

    @Override
    public double getStartParam() { return tMin; }

    @Override
    public double getEndParam() { return tMax; }

    @Override
    public CurveType getType() { return CurveType.HYPERBOLA; }

    @Override
    public Vec3 tangentAt(double t) {
        Vec3 d = uDir.mul(a * Math.sinh(t)).add(vDir.mul(b * Math.cosh(t)));
        double len = d.length();
        return len < 1e-12 ? uDir : d.normalize();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HyperbolaCurve)) return false;
        HyperbolaCurve that = (HyperbolaCurve) o;
        return Math.abs(a - that.a) < EPS && Math.abs(b - that.b) < EPS
                && Math.abs(tMin - that.tMin) < EPS && Math.abs(tMax - that.tMax) < EPS
                && center.epsilonEquals(that.center, EPS)
                && (normal.epsilonEquals(that.normal, EPS) || normal.negate().epsilonEquals(that.normal, EPS));
    }

    @Override
    public int hashCode() {
        double tol = 1e-7;
        return Objects.hash(
                Math.round(center.x / tol), Math.round(center.y / tol), Math.round(center.z / tol),
                Math.round(a / tol), Math.round(b / tol),
                Math.round(tMin / tol), Math.round(tMax / tol),
                Math.round(Math.abs(normal.x) / tol), Math.round(Math.abs(normal.y) / tol), Math.round(Math.abs(normal.z) / tol));
    }

    @Override
    public String toString() {
        return String.format("Hyperbola[center=%s, a=%.6f, b=%.6f, t=[%.3f,%.3f]]", center, a, b, tMin, tMax);
    }
}
