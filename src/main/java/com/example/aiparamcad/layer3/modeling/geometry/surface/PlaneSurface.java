package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 表示三维空间中的一个无限平面（不可变）。
 * 平面由原点 origin 和单位法向量 normal 定义。
 * 参数域为 u, v，范围默认无限（-∞, +∞），但可设定有界范围以配合裁剪器。
 */
public class PlaneSurface extends Surface {

    public final Vec3 origin;
    public final Vec3 normal;   // 单位法向量
    public final Vec3 uDir;     // 单位 u 方向向量（与 normal 正交）
    public final Vec3 vDir;     // 单位 v 方向向量（与 normal 正交，右手系：uDir × vDir = normal）

    private final double uMin, uMax, vMin, vMax;
    private final boolean bounded; // 是否限定了有限范围

    /** 默认无限平面 */
    public PlaneSurface(Vec3 origin, Vec3 normal) {
        this.origin = origin;
        this.normal = normal.normalize();
        // 建立局部坐标系：u, v 与 normal 正交
        if (Math.abs(this.normal.z) < 0.9) {
            this.uDir = this.normal.cross(Vec3.UNIT_Z).normalize();
        } else {
            this.uDir = this.normal.cross(Vec3.UNIT_X).normalize();
        }
        this.vDir = this.normal.cross(this.uDir).normalize();
        this.uMin = Double.NEGATIVE_INFINITY;
        this.uMax = Double.POSITIVE_INFINITY;
        this.vMin = Double.NEGATIVE_INFINITY;
        this.vMax = Double.POSITIVE_INFINITY;
        this.bounded = false;
    }

    /** 有限矩形区域平面（用于有界参数域） */
    public PlaneSurface(Vec3 origin, Vec3 normal,
                        double uMin, double uMax,
                        double vMin, double vMax) {
        this.origin = origin;
        this.normal = normal.normalize();
        if (Math.abs(this.normal.z) < 0.9) {
            this.uDir = this.normal.cross(Vec3.UNIT_Z).normalize();
        } else {
            this.uDir = this.normal.cross(Vec3.UNIT_X).normalize();
        }
        this.vDir = this.normal.cross(this.uDir).normalize();
        this.uMin = uMin;
        this.uMax = uMax;
        this.vMin = vMin;
        this.vMax = vMax;
        this.bounded = true;
    }

    // ========== Surface 抽象方法实现 ==========

    @Override
    public Vec3 pointAt(double u, double v) {
        return origin.add(uDir.mul(u)).add(vDir.mul(v));
    }

    @Override
    public double getUMin() { return uMin; }

    @Override
    public double getUMax() { return uMax; }

    @Override
    public double getVMin() { return vMin; }

    @Override
    public double getVMax() { return vMax; }

    @Override
    public SurfaceType getType() { return SurfaceType.PLANE; }

    @Override
    public Vec3 normalAt(double u, double v) {
        return normal; // 常数法向量
    }

    // ========== 便捷方法 ==========

    /**
     * 计算点到平面的有向距离（正表示在法向量方向一侧）
     */
    public double signedDistanceTo(Vec3 point) {
        return point.sub(origin).dot(normal);
    }

    /**
     * 将空间点投影到平面上，返回投影点
     */
    public Vec3 project(Vec3 point) {
        double d = signedDistanceTo(point);
        return point.sub(normal.mul(d));
    }

    /**
     * 将空间点映射到参数坐标 (u, v)
     */
    public double[] toParams(Vec3 point) {
        Vec3 rel = project(point).sub(origin);
        double u = rel.dot(uDir);
        double v = rel.dot(vDir);
        return new double[]{u, v};
    }

    /**
     * 判断点是否在有限范围内（仅当有界且参数在范围内）
     */
    public boolean isInBounds(double u, double v) {
        if (!bounded) return true; // 无限平面，范围全包含
        return u >= uMin - 1e-9 && u <= uMax + 1e-9 &&
                v >= vMin - 1e-9 && v <= vMax + 1e-9;
    }

    // ========== 相等性与哈希 ==========

    private static final double EPS = 1e-7;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlaneSurface)) return false;
        PlaneSurface that = (PlaneSurface) o;
        // 相等的平面：原点在同一平面上，法向量平行（方向可反）
        return Math.abs(this.signedDistanceTo(that.origin)) < EPS &&
                (this.normal.epsilonEquals(that.normal, EPS) ||
                        this.normal.negate().epsilonEquals(that.normal, EPS));
    }

    @Override
    public int hashCode() {
        // 由于平面由原点所在位置和法向量唯一确定，但原点可沿平面移动，
        // 这里取原点到某个固定参考点的投影距离，结合法向量（不计方向）
        double refDist = 0.0;
        Vec3 refPoint = new Vec3(0, 0, 0);
        double signedDist = signedDistanceTo(refPoint);
        // 量化到容差网格
        double tol = 1e-7;
        long d = Math.round(signedDist / tol);
        long nx = Math.round(Math.abs(normal.x) / tol);
        long ny = Math.round(Math.abs(normal.y) / tol);
        long nz = Math.round(Math.abs(normal.z) / tol);
        return Objects.hash(d, nx, ny, nz);
    }

    @Override
    public String toString() {
        return String.format("Plane[origin=%s, normal=%s]", origin, normal);
    }
}