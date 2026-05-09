package com.example.aiparamcad.layer3.modeling.geometry.curve;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 表示三维空间中的一个完整圆（不可变）。
 * 由圆心、半径和法向量（单位向量）定义，参数域为 [0, 2π]。
 */
public class CircleCurve extends Curve {

    public final Vec3 center;
    public final double radius;
    public final Vec3 normal;       // 单位法向量，决定圆所在平面

    // 局部坐标系：u 和 v 是与 normal 垂直的两个单位向量，构成右手系
    public final Vec3 u, v;

    /**
     * 构造一个完整的圆。
     * @param center 圆心
     * @param radius 半径（必须 > 0）
     * @param normal 法向量（会自动归一化）
     */
    public CircleCurve(Vec3 center, double radius, Vec3 normal) {
        if (radius <= 0) throw new IllegalArgumentException("Radius must be positive");
        this.center = center;
        this.radius = radius;
        this.normal = normal.normalize();
        // 建立局部坐标系
        if (Math.abs(this.normal.z) < 0.9) {
            this.u = this.normal.cross(Vec3.UNIT_Z).normalize();
        } else {
            this.u = this.normal.cross(Vec3.UNIT_X).normalize();
        }
        this.v = this.normal.cross(this.u).normalize();
    }

    // ========== Curve 抽象方法实现 ==========

    @Override
    public Vec3 pointAt(double t) {
        double angle = t; // t 直接作为角度
        return center.add(u.mul(radius * Math.cos(angle)))
                .add(v.mul(radius * Math.sin(angle)));
    }

    @Override
    public double getStartParam() {
        return 0.0;
    }

    @Override
    public double getEndParam() {
        return 2.0 * Math.PI;
    }

    @Override
    public CurveType getType() {
        return CurveType.CIRCLE;
    }

    // ========== 切线、法线等 ==========

    /**
     * 解析计算单位切向量（与 normal 和径向垂直，指向参数增加方向）。
     */
    @Override
    public Vec3 tangentAt(double t) {
        // 径向方向
        Vec3 radial = u.mul(Math.cos(t)).add(v.mul(Math.sin(t))); // 单位径向
        return normal.cross(radial).normalize();
    }

    /**
     * 返回参数 t 处的单位外法向（指向径向向外）。
     */
    public Vec3 outwardNormalAt(double t) {
        return u.mul(Math.cos(t)).add(v.mul(Math.sin(t)));
    }

    // ========== 实用方法 ==========

    /**
     * 计算圆上一点的参数（角度），范围 [0, 2π)。
     * 如果点不在圆上，返回其投影点对应的角度。
     */
    public double parameterOf(Vec3 point) {
        Vec3 radial = point.sub(center);
        // 投影到圆平面
        double axial = radial.dot(normal);
        Vec3 radialOnPlane = radial.sub(normal.mul(axial));
        double len = radialOnPlane.length();
        if (len < 1e-12) return 0.0; // 点与圆心重合
        double x = radialOnPlane.dot(u) / len;
        double y = radialOnPlane.dot(v) / len;
        double angle = Math.atan2(y, x);
        if (angle < 0) angle += 2 * Math.PI;
        return angle;
    }

    /**
     * 判断点是否在圆上（到圆周距离小于容差）。
     */
    public boolean containsPoint(Vec3 point, double tolerance) {
        double distToCenter = point.distanceTo(center);
        // 平面偏离
        double axial = point.sub(center).dot(normal);
        return Math.abs(axial) < tolerance && Math.abs(distToCenter - radius) < tolerance;
    }

    /**
     * 圆的周长。
     */
    public double circumference() {
        return 2.0 * Math.PI * radius;
    }

    /**
     * 圆弧长度（角度范围直接用参数差 * 半径）。
     */
    public double arcLength(double tStart, double tEnd) {
        return radius * Math.abs(tEnd - tStart);
    }

    // ========== 相等性与哈希（基于几何容差） ==========

    private static final double EPS = 1e-7;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CircleCurve)) return false;
        CircleCurve that = (CircleCurve) o;
        return Math.abs(this.radius - that.radius) < EPS &&
                this.center.epsilonEquals(that.center, EPS) &&
                (this.normal.epsilonEquals(that.normal, EPS) ||
                        this.normal.negate().epsilonEquals(that.normal, EPS)); // 法向量方向可反
    }

    @Override
    public int hashCode() {
        // 量化到容差以便哈希一致
        double tol = 1e-7;
        long rx = Math.round(center.x / tol);
        long ry = Math.round(center.y / tol);
        long rz = Math.round(center.z / tol);
        long r = Math.round(radius / tol);
        // 法向量不考虑方向，取绝对值
        long nx = Math.round(Math.abs(normal.x) / tol);
        long ny = Math.round(Math.abs(normal.y) / tol);
        long nz = Math.round(Math.abs(normal.z) / tol);
        return Objects.hash(rx, ry, rz, r, nx, ny, nz);
    }

    @Override
    public String toString() {
        return String.format("Circle[center=%s, radius=%.6f, normal=%s]",
                center, radius, normal);
    }
}