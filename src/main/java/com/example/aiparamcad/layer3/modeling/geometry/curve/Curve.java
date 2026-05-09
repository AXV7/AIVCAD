package com.example.aiparamcad.layer3.modeling.geometry.curve;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import java.util.*;

/**
 * 抽象曲线基类，定义参数化曲线的公共接口。
 * 所有曲线均为不可变对象，子类需提供具体的几何定义。
 */
public abstract class Curve {

    /** 曲线类型枚举，用于求交分发和工厂缓存 */
    public enum CurveType {
        LINE,
        CIRCLE,
        ELLIPSE,
        HYPERBOLA,
        PARABOLA,
        INVOLUTE,
        NURBS
    }

    // ========== 子类必须实现的核心方法 ==========

    /** 返回曲线上参数 t 对应的点 */
    public abstract Vec3 pointAt(double t);

    /** 返回参数范围的起点 */
    public abstract double getStartParam();

    /** 返回参数范围的终点 */
    public abstract double getEndParam();

    /** 返回曲线类型 */
    public abstract CurveType getType();

    // ========== 便捷端点获取 ==========

    /** 获取曲线起点（参数起点处的点） */
    public Vec3 getStartPoint() {
        return pointAt(getStartParam());
    }

    /** 获取曲线终点（参数终点处的点） */
    public Vec3 getEndPoint() {
        return pointAt(getEndParam());
    }

    // ========== 切线计算（默认使用数值微分） ==========

    /**
     * 返回参数 t 处的单位切向量（默认使用中心差分，子类可覆写以获得解析解）
     */
    public Vec3 tangentAt(double t) {
        double eps = 1e-7; // 差分步长
        double t0 = t - eps;
        double t1 = t + eps;
        double start = getStartParam();
        double end = getEndParam();
        // 夹紧到参数域内
        if (t0 < start) t0 = start;
        if (t1 > end) t1 = end;
        Vec3 p0 = pointAt(t0);
        Vec3 p1 = pointAt(t1);
        Vec3 dir = p1.sub(p0);
        double len = dir.length();
        if (len < 1e-12) {
            // 退化为零，尝试单侧差分
            if (Math.abs(t - start) < 1e-12) {
                Vec3 p2 = pointAt(start + 2 * eps);
                dir = p2.sub(pointAt(start + eps));
            } else {
                Vec3 p2 = pointAt(end - 2 * eps);
                dir = pointAt(end - eps).sub(p2);
            }
            len = dir.length();
            if (len < 1e-12) return Vec3.UNIT_X; // 无法确定方向
        }
        return dir.normalize();
    }

    // ========== 闭合判断 ==========

    /**
     * 判断曲线是否闭合（起点与终点在容差内重合）
     */
    public boolean isClosed(double tolerance) {
        return getStartPoint().distanceTo(getEndPoint()) < tolerance;
    }

    /** 使用默认容差判断闭合 */
    public boolean isClosed() {
        return isClosed(1e-7);
    }

    // ========== 曲线长度（数值积分） ==========

    /**
     * 计算曲线的近似长度，使用分段弦长累加
     */
    public double length(int numSegments) {
        double total = 0.0;
        double t0 = getStartParam();
        double t1 = getEndParam();
        double dt = (t1 - t0) / numSegments;
        Vec3 prev = pointAt(t0);
        for (int i = 1; i <= numSegments; i++) {
            double t = t0 + i * dt;
            Vec3 curr = pointAt(t);
            total += prev.distanceTo(curr);
            prev = curr;
        }
        return total;
    }

    /** 使用默认分段数计算长度 */
    public double length() {
        return length(128);
    }

    // ========== 均匀离散化 ==========

    /**
     * 将曲线离散为 n 个等参数间隔的点（包括起点和终点，共 n+1 个点）
     */
    public List<Vec3> discretize(int n) {
        List<Vec3> points = new ArrayList<>(n + 1);
        double start = getStartParam();
        double end = getEndParam();
        double dt = (end - start) / n;
        for (int i = 0; i <= n; i++) {
            points.add(pointAt(start + i * dt));
        }
        return points;
    }

    /**
     * 将曲线离散为等距离的采样点（通过弧长参数化近似）
     */
    public List<Vec3> discretizeByLength(int targetPoints) {
        // 先密集采样，再按弧长均匀抽取（简化实现）
        List<Vec3> dense = discretize(200);
        double totalLen = 0;
        List<Double> accumLen = new ArrayList<>(dense.size());
        accumLen.add(0.0);
        for (int i = 1; i < dense.size(); i++) {
            totalLen += dense.get(i).distanceTo(dense.get(i - 1));
            accumLen.add(totalLen);
        }
        List<Vec3> result = new ArrayList<>();
        result.add(dense.get(0));
        double step = totalLen / (targetPoints - 1);
        double targetDist = step;
        int segIdx = 1;
        while (result.size() < targetPoints - 1 && segIdx < dense.size()) {
            double segStart = accumLen.get(segIdx - 1);
            double segEnd = accumLen.get(segIdx);
            if (targetDist <= segEnd) {
                double t = (targetDist - segStart) / (segEnd - segStart);
                Vec3 p = dense.get(segIdx - 1).add(
                        dense.get(segIdx).sub(dense.get(segIdx - 1)).mul(t));
                result.add(p);
                targetDist += step;
            } else {
                segIdx++;
            }
        }
        result.add(dense.get(dense.size() - 1));
        return result;
    }

    // ========== 点投影（最近点，默认通过采样搜索） ==========

    /**
     * 在曲线上找到最接近给定点的参数 t（通过密集采样 + 局部细化）
     */
    public double closestParam(Vec3 point, int samples) {
        double bestT = getStartParam();
        double bestDist = Double.MAX_VALUE;
        double start = getStartParam();
        double end = getEndParam();
        double dt = (end - start) / samples;
        // 粗搜索
        double t = start;
        for (int i = 0; i <= samples; i++) {
            double dist = pointAt(t).distanceTo(point);
            if (dist < bestDist) {
                bestDist = dist;
                bestT = t;
            }
            t += dt;
        }
        // 局部细化：黄金分割搜索或简单二分，此处省略，返回粗参数
        return bestT;
    }

    public double closestParam(Vec3 point) {
        return closestParam(point, 100);
    }

    // ========== 相等性与哈希 ==========

    /**
     * 基于几何特征的相等判断，子类必须实现，这里提供默认的引用比较
     */
    @Override
    public abstract boolean equals(Object o);

    @Override
    public abstract int hashCode();

    @Override
    public String toString() {
        return getType() + "[" + getStartPoint() + " -> " + getEndPoint() + "]";
    }
}