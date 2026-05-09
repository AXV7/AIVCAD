package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 表示三维空间中的有限圆柱面（不可变）。
 * 由轴起点、轴方向、半径和高度范围定义。
 * 参数域：u = θ (角度，[0, 2π))，v = z (高度，[zMin, zMax])。
 * 法向量指向外侧（径向向外）。
 */
public class CylindricalSurface extends Surface {

    public final Vec3 axisOrigin;      // 轴上一点（通常取高度最小处）
    public final Vec3 axisDirection;   // 单位轴向（指向高度增加方向）
    public final double radius;
    public final double zMin, zMax;    // 沿轴的距离范围

    // 局部坐标系：uDir, vDir 与轴正交，构成右手系
    public final Vec3 uDir, vDir;

    /**
     * 构造有限圆柱面。
     * @param axisOrigin 轴上一点（通常取高度下端点）
     * @param axisDirection 轴向（单位向量，高度增加方向）
     * @param radius 半径（必须 > 0）
     * @param zMin 沿轴的最小高度值（对应 axisOrigin 的投影位置）
     * @param zMax 沿轴的最大高度值（对应 axisOrigin + axisDirection * zMax 的位置）
     */
    public CylindricalSurface(Vec3 axisOrigin, Vec3 axisDirection,
                              double radius, double zMin, double zMax) {
        if (radius <= 0) throw new IllegalArgumentException("Radius must be positive");
        if (zMin >= zMax) throw new IllegalArgumentException("zMin must be less than zMax");
        this.axisOrigin = axisOrigin;
        this.axisDirection = axisDirection.normalize();
        this.radius = radius;
        this.zMin = zMin;
        this.zMax = zMax;
        // 建立正交 uDir, vDir
        Vec3 ref;
        if (Math.abs(this.axisDirection.z) < 0.9) {
            ref = Vec3.UNIT_Z;
        } else {
            ref = Vec3.UNIT_X;
        }
        this.uDir = this.axisDirection.cross(ref).normalize();
        this.vDir = this.axisDirection.cross(this.uDir).normalize();
    }

    /**
     * 便捷构造：圆柱面从 z=0 到 z=height（轴为 Z）。
     */
    public static CylindricalSurface createAlongZ(Vec3 center, double radius, double height) {
        return new CylindricalSurface(center, Vec3.UNIT_Z, radius, 0, height);
    }

    // ========== Surface 抽象方法实现 ==========

    @Override
    public Vec3 pointAt(double theta, double z) {
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        // 径向向量
        Vec3 radial = uDir.mul(cos).add(vDir.mul(sin));
        // 轴上的点
        Vec3 axisPoint = axisOrigin.add(axisDirection.mul(z));
        return axisPoint.add(radial.mul(radius));
    }

    @Override
    public double getUMin() { return 0.0; }

    @Override
    public double getUMax() { return 2.0 * Math.PI; }

    @Override
    public double getVMin() { return zMin; }

    @Override
    public double getVMax() { return zMax; }

    @Override
    public SurfaceType getType() { return SurfaceType.CYLINDRICAL; }

    @Override
    public Vec3 normalAt(double theta, double z) {
        // 法向量指向外侧，即径向向外
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        return uDir.mul(cos).add(vDir.mul(sin)).normalize();
    }

    // ========== 便捷方法 ==========

    /**
     * 计算点到轴线的距离。
     */
    public double distanceToAxis(Vec3 point) {
        Vec3 v = point.sub(axisOrigin);
        double proj = v.dot(axisDirection);
        Vec3 projected = axisDirection.mul(proj);
        return v.sub(projected).length();
    }

    /**
     * 将空间点投影到圆柱面上（沿径向）。
     * 若点在轴线上则投影到 uDir 方向。
     */
    public Vec3 project(Vec3 point) {
        Vec3 v = point.sub(axisOrigin);
        double axialDist = v.dot(axisDirection);
        Vec3 axialPoint = axisOrigin.add(axisDirection.mul(axialDist));
        Vec3 radialVec = point.sub(axialPoint);
        double len = radialVec.length();
        if (len < 1e-12) {
            radialVec = uDir;
        } else {
            radialVec = radialVec.normalize();
        }
        return axialPoint.add(radialVec.mul(radius));
    }

    /**
     * 获取空间点在圆柱面上的参数 (θ, z)。
     * @return [θ, z] (θ 范围 [0, 2π))
     */
    public double[] toParams(Vec3 point) {
        Vec3 v = point.sub(axisOrigin);
        double z = v.dot(axisDirection);
        Vec3 axialComp = axisDirection.mul(z);
        Vec3 radial = v.sub(axialComp);
        double x = radial.dot(uDir) / radius;
        double y = radial.dot(vDir) / radius;
        double theta = Math.atan2(y, x);
        if (theta < 0) theta += 2.0 * Math.PI;
        return new double[]{theta, z};
    }

    /**
     * 判断参数 (θ, z) 是否在面域内（考虑周期性）。
     */
    @Override
    public boolean isParamInDomain(double u, double v) {
        // u 允许超过 [0, 2π)，但实际判断时取模；v 必须严格在 [zMin, zMax]
        double theta = u % (2.0 * Math.PI);
        if (theta < 0) theta += 2.0 * Math.PI;
        return theta >= getUMin() - 1e-12 && theta <= getUMax() + 1e-12 &&
                v >= zMin - 1e-12 && v <= zMax + 1e-12;
    }

    // ========== 相等性与哈希 ==========

    private static final double EPS = 1e-7;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CylindricalSurface)) return false;
        CylindricalSurface that = (CylindricalSurface) o;
        // 比较半径、轴方向（允许反向，但高度也要对应调整？）
        // 为简化，要求轴方向一致，或可处理反向，此处暂要求方向相同
        return Math.abs(this.radius - that.radius) < EPS &&
                this.axisDirection.epsilonEquals(that.axisDirection, EPS) &&
                // 轴原点可以在轴上线段内移动，但整体圆柱相同当且仅当高度区间相同且轴相同。
                // 这里用轴原点在对方轴上的投影位置相等来保证
                Math.abs(this.axisOrigin.sub(that.axisOrigin).dot(this.axisDirection)) < EPS &&
                Math.abs(this.zMin - that.zMin) < EPS &&
                Math.abs(this.zMax - that.zMax) < EPS &&
                // 垂直于轴的方向上，轴原点的径向差应为0
                this.axisOrigin.sub(that.axisOrigin)
                        .sub(this.axisDirection.mul(this.axisOrigin.sub(that.axisOrigin).dot(this.axisDirection)))
                        .length() < EPS;
    }

    @Override
    public int hashCode() {
        double tol = 1e-7;
        long r = Math.round(radius / tol);
        long ax = Math.round(axisDirection.x / tol);
        long ay = Math.round(axisDirection.y / tol);
        long az = Math.round(axisDirection.z / tol);
        long zMinR = Math.round(zMin / tol);
        long zMaxR = Math.round(zMax / tol);
        // 轴原点的垂直分量？我们用一个参考点来哈希，但不完全严谨。
        // 为了缓存效率，可量化为轴线上一点的坐标 + 方向
        Vec3 axisPoint = axisOrigin.add(axisDirection.mul(zMin)); // 底部中心点
        long cx = Math.round(axisPoint.x / tol);
        long cy = Math.round(axisPoint.y / tol);
        long cz = Math.round(axisPoint.z / tol);
        return Objects.hash(r, ax, ay, az, zMinR, zMaxR, cx, cy, cz);
    }

    @Override
    public String toString() {
        return String.format("Cylinder[axis=%s, dir=%s, r=%.6f, z=%.3f-%.3f]",
                axisOrigin, axisDirection, radius, zMin, zMax);
    }
}