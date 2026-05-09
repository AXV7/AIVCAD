package com.example.aiparamcad.layer3.modeling.geometry.curve;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 渐开线曲线：基圆半径为 rb 的圆的渐开线。
 *
 * 标准渐开线公式（在 XY 平面，t=0 处从 (rb, 0) 开始）：
 *   x(t) = rb * (cos(t) + t * sin(t))
 *   y(t) = rb * (sin(t) - t * cos(t))
 *
 * 其中 t >= 0。通过 rotation/mirror/zOffset 变换到位。
 *
 * 解析切线（非零 t）：
 *   tangent(t) ∝ (cos(t+rotation), sin(t+rotation), 0)  [mirror 时 y 取反]
 *
 * 参数域：t ∈ [tMin, tMax]，t >= 0。
 */
public class InvoluteCurve extends Curve {

    public final double baseRadius;
    public final double rotation;
    public final boolean mirror;
    public final double tMin;
    public final double tMax;
    public final double zOffset;

    public InvoluteCurve(double baseRadius, double rotation, boolean mirror,
                         double tMin, double tMax, double zOffset) {
        if (baseRadius <= 0) throw new IllegalArgumentException("baseRadius must be positive");
        this.baseRadius = baseRadius;
        this.rotation = rotation;
        this.mirror = mirror;
        this.tMin = tMin;
        this.tMax = tMax;
        this.zOffset = zOffset;
    }

    @Override
    public Vec3 pointAt(double t) {
        double x = baseRadius * (Math.cos(t) + t * Math.sin(t));
        double y = baseRadius * (Math.sin(t) - t * Math.cos(t));
        if (mirror) y = -y;
        double cosR = Math.cos(rotation), sinR = Math.sin(rotation);
        return new Vec3(cosR * x - sinR * y, sinR * x + cosR * y, zOffset);
    }

    @Override
    public Vec3 tangentAt(double t) {
        if (t < 1e-12) {
            // t ≈ 0 时退化为点，用单侧差分
            double eps = 1e-6;
            Vec3 p0 = pointAt(t);
            Vec3 p1 = pointAt(t + eps);
            Vec3 dir = p1.sub(p0);
            double len = dir.length();
            if (len < 1e-12) return new Vec3(Math.cos(rotation), Math.sin(rotation), 0);
            return dir.mul(1.0 / len);
        }
        // 解析导数：d/dt = rb * t * (cos(t), sin(t)) 旋转后
        double tx = baseRadius * t * Math.cos(t);
        double ty = baseRadius * t * Math.sin(t);
        if (mirror) ty = -ty;
        double cosR = Math.cos(rotation), sinR = Math.sin(rotation);
        Vec3 dir = new Vec3(cosR * tx - sinR * ty, sinR * tx + cosR * ty, 0);
        double len = dir.length();
        return dir.mul(1.0 / len);
    }

    @Override
    public double getStartParam() { return tMin; }

    @Override
    public double getEndParam() { return tMax; }

    @Override
    public CurveType getType() { return CurveType.INVOLUTE; }

    // ========== 相等性与哈希 ==========

    private static final double EPS = 1e-7;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof InvoluteCurve)) return false;
        InvoluteCurve that = (InvoluteCurve) o;
        return Math.abs(baseRadius - that.baseRadius) < EPS &&
                Math.abs(rotation - that.rotation) < EPS &&
                mirror == that.mirror &&
                Math.abs(tMin - that.tMin) < EPS &&
                Math.abs(tMax - that.tMax) < EPS &&
                Math.abs(zOffset - that.zOffset) < EPS;
    }

    @Override
    public int hashCode() {
        double tol = 1e-7;
        return Objects.hash(
                Math.round(baseRadius / tol),
                Math.round(rotation / tol),
                mirror,
                Math.round(tMin / tol),
                Math.round(tMax / tol),
                Math.round(zOffset / tol));
    }

    @Override
    public String toString() {
        return String.format("Involute[rb=%.6f, rot=%.4f, mirror=%s, t∈[%.4f,%.4f], z=%.4f]",
                baseRadius, rotation, mirror, tMin, tMax, zOffset);
    }
}
