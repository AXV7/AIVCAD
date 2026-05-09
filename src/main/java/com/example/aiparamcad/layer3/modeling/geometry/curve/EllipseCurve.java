package com.example.aiparamcad.layer3.modeling.geometry.curve;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 三维空间中的椭圆（不可变）。
 * 参数域 [0, 2π]，pointAt(t) = center + uDir * a*cos(t) + vDir * b*sin(t)
 */
public class EllipseCurve extends Curve {

    public final Vec3 center;
    public final double a, b;        // 半长轴、半短轴
    public final Vec3 normal;        // 平面法向
    public final Vec3 uDir, vDir;    // 局部坐标系

    private static final double EPS = 1e-7;

    public EllipseCurve(Vec3 center, double a, double b, Vec3 normal) {
        if (a <= 0 || b <= 0) throw new IllegalArgumentException("Semi-axes must be positive");
        this.center = center;
        this.a = a;
        this.b = b;
        this.normal = normal.normalize();
        if (Math.abs(this.normal.z) < 0.9) {
            this.uDir = this.normal.cross(Vec3.UNIT_Z).normalize();
        } else {
            this.uDir = this.normal.cross(Vec3.UNIT_X).normalize();
        }
        this.vDir = this.normal.cross(this.uDir).normalize();
    }

    @Override
    public Vec3 pointAt(double t) {
        return center.add(uDir.mul(a * Math.cos(t))).add(vDir.mul(b * Math.sin(t)));
    }

    @Override
    public double getStartParam() { return 0.0; }

    @Override
    public double getEndParam() { return 2.0 * Math.PI; }

    @Override
    public CurveType getType() { return CurveType.ELLIPSE; }

    @Override
    public Vec3 tangentAt(double t) {
        Vec3 d = uDir.mul(-a * Math.sin(t)).add(vDir.mul(b * Math.cos(t)));
        double len = d.length();
        return len < 1e-12 ? uDir : d.normalize();
    }

    public double circumference() {
        // Ramanujan 近似
        double diff = a - b;
        double sum = a + b;
        return Math.PI * sum * (1 + 3 * diff * diff / (sum * sum) / (10 + Math.sqrt(4 - 3 * diff * diff / (sum * sum))));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EllipseCurve)) return false;
        EllipseCurve that = (EllipseCurve) o;
        return Math.abs(a - that.a) < EPS && Math.abs(b - that.b) < EPS
                && center.epsilonEquals(that.center, EPS)
                && (normal.epsilonEquals(that.normal, EPS) || normal.negate().epsilonEquals(that.normal, EPS));
    }

    @Override
    public int hashCode() {
        double tol = 1e-7;
        return Objects.hash(
                Math.round(center.x / tol), Math.round(center.y / tol), Math.round(center.z / tol),
                Math.round(a / tol), Math.round(b / tol),
                Math.round(Math.abs(normal.x) / tol), Math.round(Math.abs(normal.y) / tol), Math.round(Math.abs(normal.z) / tol));
    }

    @Override
    public String toString() {
        return String.format("Ellipse[center=%s, a=%.6f, b=%.6f]", center, a, b);
    }
}
