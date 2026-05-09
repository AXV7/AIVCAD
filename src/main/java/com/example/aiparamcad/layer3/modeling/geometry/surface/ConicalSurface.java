package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 表示三维空间中的圆锥面（或圆台面），不可变。
 * 由轴原点、轴方向、高度、底面半径和顶面半径定义。
 * 参数域：u = θ (角度，[0, 2π))，v = h (高度，[0, height])。
 * 法向量指向外侧（与轴向和径向的合成方向相关）。
 */
public class ConicalSurface extends Surface {

    public final Vec3 axisOrigin;       // 轴上一点（通常取高度为0处的点，即底面中心）
    public final Vec3 axisDirection;    // 单位轴向（指向高度增加方向）
    public final double baseRadius;     // 底面半径（h=0）
    public final double topRadius;      // 顶面半径（h=height）
    public final double height;         // 总高度

    // 局部坐标系：uDir, vDir 与轴正交，构成右手系
    private final Vec3 uDir, vDir;

    /**
     * 构造一个圆锥面（或圆台面）。
     * @param axisOrigin 轴上的参考点，对应高度 h=0（底面中心）
     * @param axisDirection 轴向（单位向量，指向高度增加方向）
     * @param baseRadius 底面半径（h=0），必须 ≥ 0
     * @param topRadius 顶面半径（h=height），必须 ≥ 0
     * @param height 总高度，必须 > 0
     */
    public ConicalSurface(Vec3 axisOrigin, Vec3 axisDirection,
                          double baseRadius, double topRadius, double height) {
        if (height <= 0) throw new IllegalArgumentException("Height must be positive");
        if (baseRadius < 0 || topRadius < 0) throw new IllegalArgumentException("Radius cannot be negative");
        this.axisOrigin = axisOrigin;
        this.axisDirection = axisDirection.normalize();
        this.baseRadius = baseRadius;
        this.topRadius = topRadius;
        this.height = height;
        // 建立正交的 uDir, vDir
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
     * 便捷构造：正圆锥（顶点在顶面，半径=0）。
     */
    public static ConicalSurface createCone(Vec3 baseCenter, Vec3 axisDir,
                                            double baseRadius, double height) {
        return new ConicalSurface(baseCenter, axisDir, baseRadius, 0.0, height);
    }

    /**
     * 便捷构造：圆台（上下半径相同则为圆柱，但建议用 CylindricalSurface）。
     */
    public static ConicalSurface createFrustum(Vec3 baseCenter, Vec3 axisDir,
                                               double baseRadius, double topRadius, double height) {
        return new ConicalSurface(baseCenter, axisDir, baseRadius, topRadius, height);
    }

    // ========== Surface 抽象方法实现 ==========

    @Override
    public Vec3 pointAt(double theta, double h) {
        double r = getRadiusAt(h);
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        Vec3 radial = uDir.mul(cos).add(vDir.mul(sin));
        Vec3 axisPoint = axisOrigin.add(axisDirection.mul(h));
        return axisPoint.add(radial.mul(r));
    }

    @Override
    public double getUMin() { return 0.0; }

    @Override
    public double getUMax() { return 2.0 * Math.PI; }

    @Override
    public double getVMin() { return 0.0; }

    @Override
    public double getVMax() { return height; }

    @Override
    public SurfaceType getType() { return SurfaceType.CONICAL; }

    @Override
    public Vec3 normalAt(double theta, double h) {
        // 外法向：未归一化的法向可通过偏导叉积得到，这里计算解析式
        double r = getRadiusAt(h);
        double drdh = (topRadius - baseRadius) / height; // 半径对高度的导数
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        Vec3 radialDir = uDir.mul(cos).add(vDir.mul(sin)); // 单位径向
        // 切向量 tθ = ∂/∂θ = r * (-sin*uDir + cos*vDir) ，长度 r
        // 切向量 th = ∂/∂h = axisDirection + drdh * radialDir
        // 法向 = tθ × th (指向外侧若朝向增加θ方向？)
        Vec3 tTheta = radialDir.mul(r).rotate(axisDirection, Math.PI/2); // 实际上径向旋转90度
        // 简单方式：径向与轴的组合，圆锥面的外法向方向为 (radialDir - drdh * axisDirection) 归一化
        // 实际上法向 = radialDir - drdh * axisDirection  (未归一化)
        Vec3 normal = radialDir.sub(axisDirection.mul(drdh));
        double len = normal.length();
        if (len < 1e-12) {
            return axisDirection; // 退化为平面，轴方向为法向
        }
        return normal.normalize();
    }

    // ========== 便捷方法 ==========

    /**
     * 计算指定高度处的半径（线性插值）。
     */
    public double getRadiusAt(double h) {
        double t = h / height; // 0..1
        return baseRadius + (topRadius - baseRadius) * t;
    }

    /**
     * 将空间点投影到圆锥面上（沿径向）。
     */
    public Vec3 project(Vec3 point) {
        Vec3 v = point.sub(axisOrigin);
        double axialDist = v.dot(axisDirection);
        double clampedH = Math.max(0, Math.min(height, axialDist));
        Vec3 axialPoint = axisOrigin.add(axisDirection.mul(clampedH));
        Vec3 radialVec = point.sub(axialPoint);
        double len = radialVec.length();
        if (len < 1e-12) {
            radialVec = uDir;
        } else {
            radialVec = radialVec.normalize();
        }
        double r = getRadiusAt(clampedH);
        return axialPoint.add(radialVec.mul(r));
    }

    /**
     * 获取空间点在圆锥面上的参数 (θ, h)。
     * @return [θ, h]，θ ∈ [0, 2π)
     */
    public double[] toParams(Vec3 point) {
        Vec3 v = point.sub(axisOrigin);
        double h = v.dot(axisDirection);
        Vec3 axialComp = axisDirection.mul(h);
        Vec3 radial = v.sub(axialComp);
        double r = getRadiusAt(h);
        double x = radial.dot(uDir) / r;
        double y = radial.dot(vDir) / r;
        double theta = Math.atan2(y, x);
        if (theta < 0) theta += 2.0 * Math.PI;
        return new double[]{theta, h};
    }

    /**
     * 判断参数 (θ, h) 是否在面域内。
     */
    @Override
    public boolean isParamInDomain(double u, double v) {
        double theta = u % (2.0 * Math.PI);
        if (theta < 0) theta += 2.0 * Math.PI;
        return theta >= getUMin() - 1e-12 && theta <= getUMax() + 1e-12 &&
                v >= getVMin() - 1e-12 && v <= getVMax() + 1e-12;
    }

    // ========== 相等性与哈希 ==========

    private static final double EPS = 1e-7;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ConicalSurface)) return false;
        ConicalSurface that = (ConicalSurface) o;
        return Math.abs(this.baseRadius - that.baseRadius) < EPS &&
                Math.abs(this.topRadius - that.topRadius) < EPS &&
                Math.abs(this.height - that.height) < EPS &&
                this.axisDirection.epsilonEquals(that.axisDirection, EPS) &&
                // 轴原点只要能确定同一条直线且高度对应一致，则相等
                Math.abs(this.axisOrigin.sub(that.axisOrigin).dot(this.axisDirection)) < EPS &&
                this.axisOrigin.sub(that.axisOrigin)
                        .sub(this.axisDirection.mul(this.axisOrigin.sub(that.axisOrigin).dot(this.axisDirection)))
                        .length() < EPS;
    }

    @Override
    public int hashCode() {
        double tol = 1e-7;
        long br = Math.round(baseRadius / tol);
        long tr = Math.round(topRadius / tol);
        long h = Math.round(height / tol);
        long ax = Math.round(axisDirection.x / tol);
        long ay = Math.round(axisDirection.y / tol);
        long az = Math.round(axisDirection.z / tol);
        // 将 axisOrigin 投影到垂直于轴线方向的平面上，使得同一直线上的不同参考点哈希一致
        double proj = axisOrigin.dot(axisDirection);
        long cx = Math.round((axisOrigin.x - axisDirection.x * proj) / tol);
        long cy = Math.round((axisOrigin.y - axisDirection.y * proj) / tol);
        long cz = Math.round((axisOrigin.z - axisDirection.z * proj) / tol);
        return Objects.hash(br, tr, h, ax, ay, az, cx, cy, cz);
    }

    @Override
    public String toString() {
        return String.format("Cone[axis=%s, dir=%s, baseR=%.6f, topR=%.6f, h=%.6f]",
                axisOrigin, axisDirection, baseRadius, topRadius, height);
    }
}