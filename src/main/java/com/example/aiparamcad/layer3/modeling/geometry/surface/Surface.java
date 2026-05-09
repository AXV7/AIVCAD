package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * 抽象曲面基类，定义参数化曲面的公共接口。
 * 所有曲面均为不可变对象，子类需提供具体的几何定义。
 */
public abstract class Surface {

    /** 曲面类型枚举，用于工厂缓存和求交分发 */
    public enum SurfaceType {
        PLANE,
        CYLINDRICAL,
        CONICAL,
        SPHERE,
        TOROIDAL,
        EXTRUDED,
        NURBS
    }

    // ========== 子类必须实现的核心方法 ==========

    /** 返回曲面在参数 (u, v) 处的点 */
    public abstract Vec3 pointAt(double u, double v);

    /** 返回 u 参数的最小值（含） */
    public abstract double getUMin();

    /** 返回 u 参数的最大值（含） */
    public abstract double getUMax();

    /** 返回 v 参数的最小值（含） */
    public abstract double getVMin();

    /** 返回 v 参数的最大值（含） */
    public abstract double getVMax();

    /** 返回曲面类型 */
    public abstract SurfaceType getType();

    // ========== 法向量计算（默认使用数值微分） ==========

    /**
     * 返回曲面在 (u, v) 处的单位法向量（默认使用中心差分，子类可覆写以获得解析解）
     */
    public Vec3 normalAt(double u, double v) {
        double eps = 1e-7;
        double uMin = getUMin(), uMax = getUMax();
        double vMin = getVMin(), vMax = getVMax();

        double u0 = Math.max(u - eps, uMin);
        double u1 = Math.min(u + eps, uMax);
        double v0 = Math.max(v - eps, vMin);
        double v1 = Math.min(v + eps, vMax);

        // 偏导数 du 和 dv
        Vec3 pU0 = pointAt(u0, v);
        Vec3 pU1 = pointAt(u1, v);
        Vec3 du = pU1.sub(pU0).div(u1 - u0);

        Vec3 pV0 = pointAt(u, v0);
        Vec3 pV1 = pointAt(u, v1);
        Vec3 dv = pV1.sub(pV0).div(v1 - v0);

        Vec3 normal = du.cross(dv);
        double len = normal.length();
        if (len < 1e-12) {
            // 退化，返回 Z 轴或者尝试其他差分
            return Vec3.UNIT_Z;
        }
        return normal.normalize();
    }

    // ========== 参数域判断 ==========

    /**
     * 判断参数 (u, v) 是否在曲面的定义域内
     */
    public boolean isParamInDomain(double u, double v) {
        return u >= getUMin() - 1e-12 && u <= getUMax() + 1e-12 &&
                v >= getVMin() - 1e-12 && v <= getVMax() + 1e-12;
    }

    // ========== 离散化与网格 ==========

    /**
     * 将曲面离散为均匀采样的三维点阵
     * @param nU u 方向采样点数
     * @param nV v 方向采样点数
     * @return 二维数组 [nU][nV]，按行 (u 变化) 和列 (v 变化) 排列
     */
    public Vec3[][] discretize(int nU, int nV) {
        if (nU < 2 || nV < 2) throw new IllegalArgumentException("nU and nV must be at least 2");
        Vec3[][] grid = new Vec3[nU][nV];
        double uMin = getUMin(), uMax = getUMax();
        double vMin = getVMin(), vMax = getVMax();
        double du = (uMax - uMin) / (nU - 1);
        double dv = (vMax - vMin) / (nV - 1);
        for (int i = 0; i < nU; i++) {
            double u = uMin + i * du;
            for (int j = 0; j < nV; j++) {
                double v = vMin + j * dv;
                grid[i][j] = pointAt(u, v);
            }
        }
        return grid;
    }

    // ========== 点投影（最近点，默认通过采样搜索） ==========

    /**
     * 在曲面上寻找最接近给定点的参数坐标 (u, v)
     * @param point 目标点
     * @param samplesU u 方向采样数
     * @param samplesV v 方向采样数
     * @return 二维数组 [u, v]
     */
    public double[] closestParam(Vec3 point, int samplesU, int samplesV) {
        double bestU = getUMin(), bestV = getVMin();
        double bestDist = Double.MAX_VALUE;
        double uMin = getUMin(), uMax = getUMax();
        double vMin = getVMin(), vMax = getVMax();
        double du = (uMax - uMin) / (samplesU - 1);
        double dv = (vMax - vMin) / (samplesV - 1);
        for (int i = 0; i < samplesU; i++) {
            double u = uMin + i * du;
            for (int j = 0; j < samplesV; j++) {
                double v = vMin + j * dv;
                double dist = pointAt(u, v).distanceTo(point);
                if (dist < bestDist) {
                    bestDist = dist;
                    bestU = u;
                    bestV = v;
                }
            }
        }
        return new double[]{bestU, bestV};
    }

    /** 默认采样数 100x100 */
    public double[] closestParam(Vec3 point) {
        return closestParam(point, 100, 100);
    }

    // ========== 相等性与哈希 ==========

    @Override
    public abstract boolean equals(Object o);

    @Override
    public abstract int hashCode();

    @Override
    public String toString() {
        return getType() + " [u:" + getUMin() + "-" + getUMax() +
                ", v:" + getVMin() + "-" + getVMax() + "]";
    }
}