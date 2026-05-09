package com.example.aiparamcad.layer3.modeling.geometry.curve;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 三维空间中的抛物线（不可变）。
 * 由顶点和焦点定义。参数化：pointAt(t) = vertex + uDir*t + vDir*(t²/(4p))
 * 其中 p = 顶点到焦点的距离，t ∈ [tMin, tMax]。
 */
public class ParabolaCurve extends Curve {

    public final Vec3 vertex;
    public final Vec3 focus;
    public final Vec3 normal;
    public final Vec3 uDir, vDir;    // uDir: 顶点→焦点方向, vDir: uDir×normal
    public final double p;            // 焦距（顶点到焦点距离）
    private final double tMin, tMax;

    private static final double EPS = 1e-7;

    public ParabolaCurve(Vec3 vertex, Vec3 focus, Vec3 normal, double tMin, double tMax) {
        this.vertex = vertex;
        this.focus = focus;
        this.normal = normal.normalize();
        this.tMin = tMin;
        this.tMax = tMax;
        Vec3 axis = focus.sub(vertex);
        this.p = axis.length();
        if (p < EPS) throw new IllegalArgumentException("Vertex and focus must be distinct");
        this.uDir = axis.normalize();
        this.vDir = this.normal.cross(this.uDir).normalize();
    }

    @Override
    public Vec3 pointAt(double t) {
        // 参数化：沿轴方向 t，垂直方向 t²/(4p)
        double lateral = t * t / (4.0 * p);
        return vertex.add(uDir.mul(t)).add(vDir.mul(lateral));
    }

    @Override
    public double getStartParam() { return tMin; }

    @Override
    public double getEndParam() { return tMax; }

    @Override
    public CurveType getType() { return CurveType.PARABOLA; }

    @Override
    public Vec3 tangentAt(double t) {
        Vec3 d = uDir.add(vDir.mul(t / (2.0 * p)));
        return d.normalize();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ParabolaCurve)) return false;
        ParabolaCurve that = (ParabolaCurve) o;
        return Math.abs(tMin - that.tMin) < EPS && Math.abs(tMax - that.tMax) < EPS
                && vertex.epsilonEquals(that.vertex, EPS) && focus.epsilonEquals(that.focus, EPS)
                && (normal.epsilonEquals(that.normal, EPS) || normal.negate().epsilonEquals(that.normal, EPS));
    }

    @Override
    public int hashCode() {
        double tol = 1e-7;
        return Objects.hash(
                Math.round(vertex.x / tol), Math.round(vertex.y / tol), Math.round(vertex.z / tol),
                Math.round(focus.x / tol), Math.round(focus.y / tol), Math.round(focus.z / tol),
                Math.round(tMin / tol), Math.round(tMax / tol));
    }

    @Override
    public String toString() {
        return String.format("Parabola[vertex=%s, focus=%s, t=[%.3f,%.3f]]", vertex, focus, tMin, tMax);
    }
}
