package com.example.aiparamcad.layer3.modeling.geometry.curve;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 表示三维空间中的一段有限直线（不可变）。
 * 参数域为 [0, 1]，其中 t=0 对应起点，t=1 对应终点。
 */
public class LineCurve extends Curve {

    private final Vec3 start;
    private final Vec3 end;
    private final Vec3 direction;  // 单位方向向量 (end - start).normalize()
    private final double length;

    /**
     * 通过起点和终点构造直线段。
     */
    public LineCurve(Vec3 start, Vec3 end) {
        this.start = start;
        this.end = end;
        Vec3 delta = end.sub(start);
        this.length = delta.length();
        if (length < 1e-12) {
            // 退化为点，方向设为任意单位向量
            this.direction = Vec3.UNIT_X;
        } else {
            this.direction = delta.normalize();
        }
    }

    /**
     * 通过起点、方向向量和长度构造直线段。
     * @param start 起点
     * @param direction 单位方向向量（将自动归一化）
     * @param length 长度（必须 > 0）
     */
    public LineCurve(Vec3 start, Vec3 direction, double length) {
        if (length <= 0) throw new IllegalArgumentException("Length must be positive");
        this.start = start;
        this.direction = direction.normalize();
        this.length = length;
        this.end = start.add(this.direction.mul(length));
    }

    // ========== Curve 抽象方法实现 ==========

    @Override
    public Vec3 pointAt(double t) {
        // t=0 -> start, t=1 -> end
        return start.add(direction.mul(t * length));
    }

    @Override
    public double getStartParam() {
        return 0.0;
    }

    @Override
    public double getEndParam() {
        return 1.0;
    }

    @Override
    public CurveType getType() {
        return CurveType.LINE;
    }

    // ========== 便捷属性 ==========

    public Vec3 getStart() {
        return start;
    }

    public Vec3 getEnd() {
        return end;
    }

    public Vec3 getDirection() {
        return direction;
    }

    public double getLength() {
        return length;
    }

    // ========== 解析切线（常向量） ==========

    @Override
    public Vec3 tangentAt(double t) {
        return direction;
    }

    // ========== 点投影与最近点 ==========

    /**
     * 计算空间点在直线上的投影参数 t（范围不限，可为任意实数）。
     * 投影到无限长直线上。
     */
    public double projectParameter(Vec3 point) {
        Vec3 rel = point.sub(start);
        double t = rel.dot(direction) / length;
        return t;
    }

    /**
     * 计算空间点到线段的最短距离点（限制在参数 [0,1] 内）。
     */
    public Vec3 closestPoint(Vec3 point) {
        double t = projectParameter(point);
        if (t <= 0) return start;
        if (t >= 1) return end;
        return pointAt(t);
    }

    /**
     * 覆写基类的最近参数方法，提供精确解。
     */
    @Override
    public double closestParam(Vec3 point, int unused) {
        double t = projectParameter(point);
        return Math.max(0, Math.min(1, t));
    }

    // ========== 相等性与哈希 ==========

    private static final double EPS = 1e-7;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LineCurve)) return false;
        LineCurve that = (LineCurve) o;
        // 两条线段相等：起点和终点分别在容差内相等（方向自然一致）
        return this.start.epsilonEquals(that.start, EPS) &&
                this.end.epsilonEquals(that.end, EPS);
    }

    @Override
    public int hashCode() {
        // 基于起点和终点坐标量化
        double tol = 1e-7;
        long sxi = Math.round(start.x / tol);
        long syi = Math.round(start.y / tol);
        long szi = Math.round(start.z / tol);
        long exi = Math.round(end.x / tol);
        long eyi = Math.round(end.y / tol);
        long ezi = Math.round(end.z / tol);
        return Objects.hash(sxi, syi, szi, exi, eyi, ezi);
    }

    @Override
    public String toString() {
        return String.format("Line[%s -> %s]", start, end);
    }
}