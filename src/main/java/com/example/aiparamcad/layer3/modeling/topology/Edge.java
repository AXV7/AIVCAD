package com.example.aiparamcad.layer3.modeling.topology;

import com.example.aiparamcad.layer3.modeling.geometry.curve.Curve;
import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 无向边（不可变）。
 * 由 GeometryFactory 统一创建，确保几何相同的边在内存中只有一份实例。
 * 方向由 CoEdge 的 reversed 属性控制。
 */
public class Edge {

    public final Vertex start;
    public final Vertex end;
    public final Curve curve;
    private final String key;   // 工厂使用的唯一标识

    /**
     * 包级私有构造器，由 GeometryFactory 调用。
     * @param start 起点（已按规则排序）
     * @param end   终点（已按规则排序）
     * @param curve 底全曲线
     * @param key   唯一键
     */
    Edge(com.example.aiparamcad.layer3.modeling.topology.Vertex start, Vertex end, Curve curve, String key) {
        this.start = start;
        this.end = end;
        this.curve = curve;
        this.key = key;
    }

    /** 返回工厂缓存用的唯一键（不可变）。 */
    public String key() {
        return key;
    }

    // ========== 便捷几何方法 ==========

    /** 边的起点（三维坐标） */
    public Vec3 startPoint() {
        return start.point;
    }

    /** 边的终点（三维坐标） */
    public Vec3 endPoint() {
        return end.point;
    }

    /** 边的中点（三维坐标） */
    public Vec3 midPoint() {
        return start.point.midpoint(end.point);
    }

    /** 从起点到终点的向量 */
    public Vec3 direction() {
        return end.point.sub(start.point);
    }

    /** 边的几何长度 */
    public double length() {
        return curve.length();
    }

    /** 判断边是否闭合（起点与终点在容差内重合） */
    public boolean isClosed() {
        return start.point.epsilonEquals(end.point, 1e-7);
    }

    /** 反转端点顺序，返回一个新的 Vertex 数组 [新的start, 新的end] */
    public Vertex[] reversedVertices() {
        return new Vertex[]{end, start};
    }

    /** 判断该边是否由给定曲线和端点组成（不计方向） */
    public boolean matches(Vertex v1, Vertex v2, Curve c) {
        if (!this.curve.equals(c)) return false;
        // 检查端点集合相等（无序）
        return (start.equals(v1) && end.equals(v2)) ||
                (start.equals(v2) && end.equals(v1));
    }

    // ========== 相等性与哈希 ==========
    /**
     * 基于 key 的相等判断，与 GeometryFactory 保持一致。
     * 两条边相等当且仅当它们具有相同的无序端点对和相同的曲线。
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Edge)) return false;
        return this.key.equals(((Edge) o).key);
    }

    @Override
    public int hashCode() {
        return key.hashCode();
    }

    @Override
    public String toString() {
        return String.format("Edge[%s -> %s, %s]", start, end, curve);
    }
}