package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.geometry.curve.Curve;
import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Objects;

/**
 * 由 2D 曲线沿方向拉伸形成的曲面。
 *
 * 参数化：u 沿轮廓曲线，v 沿拉伸方向。
 *   pointAt(u, v) = profile.pointAt(u) + extrusionDir * v
 *
 * 用于齿轮渐开线齿廓、自定义拉伸特征等。
 */
public class ExtrudedSurface extends Surface {

    public final Curve profile;
    public final Vec3 extrusionDir;
    public final double vMin, vMax;

    public ExtrudedSurface(Curve profile, Vec3 extrusionDir, double vMin, double vMax) {
        this.profile = profile;
        this.extrusionDir = extrusionDir.normalize();
        this.vMin = vMin;
        this.vMax = vMax;
    }

    @Override
    public Vec3 pointAt(double u, double v) {
        return profile.pointAt(u).add(extrusionDir.mul(v));
    }

    @Override
    public double getUMin() { return profile.getStartParam(); }

    @Override
    public double getUMax() { return profile.getEndParam(); }

    @Override
    public double getVMin() { return vMin; }

    @Override
    public double getVMax() { return vMax; }

    @Override
    public SurfaceType getType() { return SurfaceType.EXTRUDED; }

    @Override
    public Vec3 normalAt(double u, double v) {
        Vec3 curveTangent = profile.tangentAt(u);
        return curveTangent.cross(extrusionDir).normalize();
    }

    /** 将 3D 点逆向投影到参数域 (u, v) */
    public double[] toParams(Vec3 point) {
        // v = projection onto extrusion direction
        double v = point.sub(profile.getStartPoint()).dot(extrusionDir);
        // Project point back along extrusion direction to find profile point
        Vec3 onProfile = point.sub(extrusionDir.mul(v));
        double u = profile.closestParam(onProfile);
        return new double[]{u, v};
    }

    // ========== 相等性与哈希 ==========

    private static final double EPS = 1e-7;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ExtrudedSurface)) return false;
        ExtrudedSurface that = (ExtrudedSurface) o;
        return profile.equals(that.profile) &&
                extrusionDir.epsilonEquals(that.extrusionDir, EPS) &&
                Math.abs(vMin - that.vMin) < EPS &&
                Math.abs(vMax - that.vMax) < EPS;
    }

    @Override
    public int hashCode() {
        double tol = 1e-7;
        return Objects.hash(profile,
                Math.round(extrusionDir.x / tol),
                Math.round(extrusionDir.y / tol),
                Math.round(extrusionDir.z / tol),
                Math.round(vMin / tol),
                Math.round(vMax / tol));
    }

    @Override
    public String toString() {
        return String.format("Extruded[profile=%s, dir=%s, v∈[%.4f,%.4f]]",
                profile, extrusionDir, vMin, vMax);
    }
}
