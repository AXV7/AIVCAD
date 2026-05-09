package com.example.aiparamcad.layer3.modeling.topology;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 三维顶点（不可变）。
 * 由 GeometryFactory 统一创建，确保相同坐标的顶点在内存中只有一份实例。
 */
public class Vertex {

    public final Vec3 point;
    private final String key;   // 工厂使用的唯一标识（基于容差网格）

    /**
     * 包级私有构造器，由 GeometryFactory 调用。
     */
    Vertex(Vec3 point, String key) {
        this.point = point;
        this.key = key;
    }

    /** 返回工厂缓存用的唯一键（不可变）。 */
    public String key() {
        return key;
    }

    /** 便捷获取 x 坐标 */
    public double x() { return point.x; }
    /** 便捷获取 y 坐标 */
    public double y() { return point.y; }
    /** 便捷获取 z 坐标 */
    public double z() { return point.z; }

    /** 到另一个顶点的距离 */
    public double distanceTo(Vertex other) {
        return point.distanceTo(other.point);
    }

    /** 与其他顶点是否在容差内重合 */
    public boolean coincides(Vertex other, double tolerance) {
        return point.epsilonEquals(other.point, tolerance);
    }

    /** 使用默认容差判断是否重合 */
    public boolean coincides(Vertex other) {
        return coincides(other, 1e-7);
    }

    // ========== 相等性与哈希 ==========
    /**
     * 基于 key 的相等判断，与工厂保持一致。
     * 两个顶点相等当且仅当它们在同一容差网格内。
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vertex)) return false;
        return this.key.equals(((Vertex) o).key);
    }

    @Override
    public int hashCode() {
        return key.hashCode();
    }

    @Override
    public String toString() {
        return String.format("V(%.7f, %.7f, %.7f)", point.x, point.y, point.z);
    }
}