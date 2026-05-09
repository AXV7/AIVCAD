package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 圆柱-圆锥求交器。
 * 轴平行时：在横截面中两圆求交，沿共同的绝对高度方向采样。
 * 轴不平行时：委托 GenericNumericalIntersector。
 */
public class CylinderConeIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int Z_SAMPLES = 128;
    private final GenericNumericalIntersector genericNumerical = new GenericNumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        CylindricalSurface cyl;
        ConicalSurface cone;

        if (faceA.surface instanceof CylindricalSurface && faceB.surface instanceof ConicalSurface) {
            cyl = (CylindricalSurface) faceA.surface;
            cone = (ConicalSurface) faceB.surface;
        } else if (faceA.surface instanceof ConicalSurface && faceB.surface instanceof CylindricalSurface) {
            cone = (ConicalSurface) faceA.surface;
            cyl = (CylindricalSurface) faceB.surface;
        } else {
            return Collections.emptyList();
        }

        if (!cyl.axisDirection.isParallelTo(cone.axisDirection, EPS)) {
            return genericNumerical.intersect(faceA, faceB);
        }

        return intersectParallelAxes(cyl, cone);
    }

    private List<IntersectionCurve> intersectParallelAxes(CylindricalSurface cyl, ConicalSurface cone) {
        Vec3 axDir = cyl.axisDirection;

        // 两轴在径向平面内的偏移
        Vec3 diff = cyl.axisOrigin.sub(cone.axisOrigin);
        Vec3 projOnAxis = axDir.mul(diff.dot(axDir));
        Vec3 radialDiff = diff.sub(projOnAxis);
        double axisDist = radialDiff.length();
        if (axisDist < EPS) return Collections.emptyList(); // 共轴情况：退化
        Vec3 radialDir = radialDiff.normalize();
        Vec3 perpDir = axDir.cross(radialDir).normalize();

        // 统一到绝对高度（沿公共轴方向的距离）
        double cylOff = cyl.axisOrigin.dot(axDir);
        double coneOff = cone.axisOrigin.dot(axDir);
        double absZMin = Math.max(cylOff + cyl.zMin, coneOff + cone.getVMin());
        double absZMax = Math.min(cylOff + cyl.zMax, coneOff + cone.getVMax());
        if (absZMin >= absZMax) return Collections.emptyList();

        List<Vec3> curve1 = new ArrayList<>();
        List<Vec3> curve2 = new ArrayList<>();

        for (int i = 0; i <= Z_SAMPLES; i++) {
            double absZ = absZMin + (absZMax - absZMin) * i / Z_SAMPLES;
            double cylZ = absZ - cylOff;
            double coneV = absZ - coneOff;
            double coneR = cone.getRadiusAt(coneV);

            double r1 = cyl.radius;
            double r2 = coneR;
            double d = axisDist;

            if (d > r1 + r2 + EPS || d < Math.abs(r1 - r2) - EPS) {
                continue;
            }

            double x = (d * d + r1 * r1 - r2 * r2) / (2.0 * d);
            double disc = r1 * r1 - x * x;
            if (disc < -EPS) continue;
            double h = Math.sqrt(Math.max(0, disc));

            // 圆柱轴上的当前横截面中心
            Vec3 cylAxisPt = cyl.axisOrigin.add(axDir.mul(cylZ));
            Vec3 basePt = cylAxisPt.add(radialDir.mul(x));

            Vec3 p1 = basePt.add(perpDir.mul(h));
            Vec3 p2 = basePt.sub(perpDir.mul(h));

            // 验证在圆锥参数域内
            if (cone.isParamInDomain(cone.toParams(p1)[0], cone.toParams(p1)[1])) {
                curve1.add(p1);
            }
            if (cone.isParamInDomain(cone.toParams(p2)[0], cone.toParams(p2)[1])) {
                curve2.add(p2);
            }
        }

        List<IntersectionCurve> result = new ArrayList<>();
        if (curve1.size() >= 2) {
            result.add(buildCurve(simplifyPolyline(curve1), cyl, cone));
        }
        if (curve2.size() >= 2) {
            result.add(buildCurve(simplifyPolyline(curve2), cyl, cone));
        }
        return result;
    }

    private List<Vec3> simplifyPolyline(List<Vec3> pts) {
        if (pts.size() <= 64) return pts;
        List<Vec3> result = new ArrayList<>();
        int step = pts.size() / 64;
        for (int i = 0; i < pts.size(); i += Math.max(1, step)) {
            result.add(pts.get(i));
        }
        if (result.get(result.size() - 1) != pts.get(pts.size() - 1)) {
            result.add(pts.get(pts.size() - 1));
        }
        return result;
    }

    private IntersectionCurve buildCurve(List<Vec3> pts, CylindricalSurface cyl, ConicalSurface cone) {
        List<double[]> uvCyl = new ArrayList<>();
        List<double[]> uvCone = new ArrayList<>();
        for (Vec3 p : pts) {
            double[] c = cyl.toParams(p);
            double[] k = cone.toParams(p);
            uvCyl.add(new double[]{c[0], c[1]});
            uvCone.add(new double[]{k[0], k[1]});
        }
        return new IntersectionCurve(pts, new Pcurve2D(uvCyl), new Pcurve2D(uvCone), null, null, null);
    }
}
