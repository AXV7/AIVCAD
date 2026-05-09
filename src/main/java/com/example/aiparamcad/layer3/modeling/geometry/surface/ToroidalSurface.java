package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 圆环面，不可变。
 * 参数化：u = θ (大圆角度 [0, 2π))，v = φ (小圆角度 [0, 2π))。
 * pointAt(θ,φ) = center + (R + r*cosφ)*(cosθ*xDir + sinθ*yDir) + r*sinφ*axisDir
 */
public class ToroidalSurface extends Surface {

    public final Vec3 center;
    public final Vec3 axisDirection;
    public final double majorRadius;  // R, 大圆半径（环中心到管中心的距离）
    public final double minorRadius;  // r, 小圆半径（管半径）
    public final double phiMin;       // 小圆角度下限, default 0
    public final double phiMax;       // 小圆角度上限, default 2π

    private final Vec3 uDir, vDir;

    private static final double EPS = 1e-7;
    private static final double TWO_PI = 2.0 * Math.PI;

    public ToroidalSurface(Vec3 center, Vec3 axisDirection, double majorRadius, double minorRadius) {
        this(center, axisDirection, majorRadius, minorRadius, 0.0, TWO_PI);
    }

    /**
     * 带 phi 范围限制的圆环面。
     * phiMin/phiMax 定义小圆角度范围，用于面分割后的环带面片。
     */
    public ToroidalSurface(Vec3 center, Vec3 axisDirection, double majorRadius, double minorRadius,
                           double phiMin, double phiMax) {
        if (majorRadius <= 0) throw new IllegalArgumentException("Major radius must be positive");
        if (minorRadius <= 0) throw new IllegalArgumentException("Minor radius must be positive");
        this.center = center;
        this.axisDirection = axisDirection.normalize();
        this.majorRadius = majorRadius;
        this.minorRadius = minorRadius;
        this.phiMin = phiMin;
        this.phiMax = phiMax;

        Vec3 ref = (Math.abs(this.axisDirection.z) < 0.9) ? Vec3.UNIT_Z : Vec3.UNIT_X;
        this.uDir = this.axisDirection.cross(ref).normalize();
        this.vDir = this.axisDirection.cross(this.uDir).normalize();
    }

    @Override
    public Vec3 pointAt(double theta, double phi) {
        double r = majorRadius + minorRadius * Math.cos(phi);
        double x = center.x + r * Math.cos(theta) * uDir.x + r * Math.sin(theta) * vDir.x
                + minorRadius * Math.sin(phi) * axisDirection.x;
        double y = center.y + r * Math.cos(theta) * uDir.y + r * Math.sin(theta) * vDir.y
                + minorRadius * Math.sin(phi) * axisDirection.y;
        double z = center.z + r * Math.cos(theta) * uDir.z + r * Math.sin(theta) * vDir.z
                + minorRadius * Math.sin(phi) * axisDirection.z;
        return new Vec3(x, y, z);
    }

    @Override
    public double getUMin() { return 0.0; }

    @Override
    public double getUMax() { return TWO_PI; }

    @Override
    public double getVMin() { return phiMin; }

    @Override
    public double getVMax() { return phiMax; }

    @Override
    public SurfaceType getType() { return SurfaceType.TOROIDAL; }

    @Override
    public Vec3 normalAt(double theta, double phi) {
        double cosTheta = Math.cos(theta);
        double sinTheta = Math.sin(theta);
        double cosPhi = Math.cos(phi);
        double sinPhi = Math.sin(phi);
        double r = majorRadius + minorRadius * cosPhi;
        Vec3 radial = uDir.mul(cosTheta).add(vDir.mul(sinTheta));
        Vec3 normal = radial.mul(cosPhi).add(axisDirection.mul(sinPhi));
        double len = normal.length();
        if (len < 1e-12) return axisDirection;
        return normal.normalize();
    }

    public double[] toParams(Vec3 point) {
        Vec3 rel = point.sub(center);
        double axisDist = rel.dot(axisDirection);
        Vec3 radialVec = rel.sub(axisDirection.mul(axisDist));
        double radialDist = radialVec.length();
        if (radialDist < EPS) {
            double theta = 0.0;
            double phi = axisDist >= 0 ? Math.PI / 2 : -Math.PI / 2;
            return new double[]{theta, phi};
        }
        double theta = Math.atan2(radialVec.dot(vDir), radialVec.dot(uDir));
        if (theta < 0) theta += 2.0 * Math.PI;
        double phi = Math.atan2(axisDist, radialDist - majorRadius);
        return new double[]{theta, phi};
    }

    @Override
    public boolean isParamInDomain(double u, double v) {
        double theta = u % TWO_PI;
        if (theta < 0) theta += TWO_PI;
        double phi = v % TWO_PI;
        if (phi < 0) phi += TWO_PI;
        boolean uOk = theta >= getUMin() - 1e-12 && theta <= getUMax() + 1e-12;
        boolean vOk = phi >= phiMin - 1e-12 && phi <= phiMax + 1e-12;
        // 全范围圆环: phi 在 [0,2π) 内即可; 部分范围: 也必须检查 phi 是否在区间内
        if (Math.abs(phiMax - phiMin - TWO_PI) < 1e-10) {
            return uOk; // full torus: any phi is valid
        }
        return uOk && vOk;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ToroidalSurface)) return false;
        ToroidalSurface that = (ToroidalSurface) o;
        return Math.abs(this.majorRadius - that.majorRadius) < EPS &&
                Math.abs(this.minorRadius - that.minorRadius) < EPS &&
                Math.abs(this.phiMin - that.phiMin) < EPS &&
                Math.abs(this.phiMax - that.phiMax) < EPS &&
                this.axisDirection.epsilonEquals(that.axisDirection, EPS) &&
                this.center.epsilonEquals(that.center, EPS);
    }

    @Override
    public int hashCode() {
        double tol = 1e-7;
        long R = Math.round(majorRadius / tol);
        long r = Math.round(minorRadius / tol);
        long pmn = Math.round(phiMin / tol);
        long pmx = Math.round(phiMax / tol);
        long ax = Math.round(axisDirection.x / tol);
        long ay = Math.round(axisDirection.y / tol);
        long az = Math.round(axisDirection.z / tol);
        long cx = Math.round(center.x / tol);
        long cy = Math.round(center.y / tol);
        long cz = Math.round(center.z / tol);
        return Objects.hash(R, r, pmn, pmx, ax, ay, az, cx, cy, cz);
    }

    @Override
    public String toString() {
        if (Math.abs(phiMax - phiMin - TWO_PI) < 1e-10) {
            return String.format("Torus[center=%s, axis=%s, R=%.6f, r=%.6f]",
                    center, axisDirection, majorRadius, minorRadius);
        }
        return String.format("Torus[center=%s, axis=%s, R=%.6f, r=%.6f, phi=[%.4f,%.4f]]",
                center, axisDirection, majorRadius, minorRadius, phiMin, phiMax);
    }
}
