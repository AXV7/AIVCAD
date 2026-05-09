package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 圆锥-圆锥求交器。
 * 轴平行时：在横截面中两变半径圆求交，沿z方向采样追踪。
 * 轴不平行时：委托 GenericNumericalIntersector。
 */
public class ConeConeIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int Z_SAMPLES = 128;
    private final GenericNumericalIntersector genericNumerical = new GenericNumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        if (!(faceA.surface instanceof ConicalSurface) || !(faceB.surface instanceof ConicalSurface)) {
            return Collections.emptyList();
        }

        ConicalSurface c1 = (ConicalSurface) faceA.surface;
        ConicalSurface c2 = (ConicalSurface) faceB.surface;

        if (!c1.axisDirection.isParallelTo(c2.axisDirection, EPS)) {
            return genericNumerical.intersect(faceA, faceB);
        }

        return intersectParallelAxes(c1, c2);
    }

    private List<IntersectionCurve> intersectParallelAxes(ConicalSurface c1, ConicalSurface c2) {
        Vec3 diff = c1.axisOrigin.sub(c2.axisOrigin);
        Vec3 projOnAxis = c1.axisDirection.mul(diff.dot(c1.axisDirection));
        Vec3 radialDiff = diff.sub(projOnAxis);
        double axisDist = radialDiff.length();
        if (axisDist < EPS) return Collections.emptyList(); // 共轴情况：退化
        Vec3 radialDir = radialDiff.normalize();

        // 共同高度范围
        double zOff1 = c1.axisOrigin.dot(c1.axisDirection);
        double zOff2 = c2.axisOrigin.dot(c2.axisDirection);
        double zMin = Math.max(c1.getVMin() + zOff1, c2.getVMin() + zOff2);
        double zMax = Math.min(c1.getVMax() + zOff1, c2.getVMax() + zOff2);
        if (zMin >= zMax) return Collections.emptyList();

        List<Vec3> curve1 = new ArrayList<>();
        List<Vec3> curve2 = new ArrayList<>();

        for (int i = 0; i <= Z_SAMPLES; i++) {
            double z = zMin + (zMax - zMin) * i / Z_SAMPLES;
            double r1 = c1.getRadiusAt(z - zOff1);
            double r2 = c2.getRadiusAt(z - zOff2);
            double d = axisDist;

            if (d > r1 + r2 + EPS || d < Math.abs(r1 - r2) - EPS) {
                continue;
            }

            double x = (d * d + r1 * r1 - r2 * r2) / (2.0 * d);
            double disc = r1 * r1 - x * x;
            if (disc < -EPS) continue;
            double h = Math.sqrt(Math.max(0, disc));

            Vec3 basePt = c1.axisOrigin
                    .add(c1.axisDirection.mul(z - zOff1))
                    .add(radialDir.mul(x));
            Vec3 perpDir = c1.axisDirection.cross(radialDir).normalize();

            Vec3 p1 = basePt.add(perpDir.mul(h));
            Vec3 p2 = basePt.sub(perpDir.mul(h));

            if (c1.isParamInDomain(c1.toParams(p1)[0], c1.toParams(p1)[1])
                    && c2.isParamInDomain(c2.toParams(p1)[0], c2.toParams(p1)[1])) {
                curve1.add(p1);
            }
            if (c1.isParamInDomain(c1.toParams(p2)[0], c1.toParams(p2)[1])
                    && c2.isParamInDomain(c2.toParams(p2)[0], c2.toParams(p2)[1])) {
                curve2.add(p2);
            }
        }

        List<IntersectionCurve> result = new ArrayList<>();
        if (curve1.size() >= 2) {
            result.add(buildCurve(simplifyPolyline(curve1), c1, c2));
        }
        if (curve2.size() >= 2) {
            result.add(buildCurve(simplifyPolyline(curve2), c1, c2));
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

    private IntersectionCurve buildCurve(List<Vec3> pts, ConicalSurface c1, ConicalSurface c2) {
        List<double[]> uv1 = new ArrayList<>();
        List<double[]> uv2 = new ArrayList<>();
        for (Vec3 p : pts) {
            double[] a = c1.toParams(p);
            double[] b = c2.toParams(p);
            uv1.add(new double[]{a[0], a[1]});
            uv2.add(new double[]{b[0], b[1]});
        }
        return new IntersectionCurve(pts, new Pcurve2D(uv1), new Pcurve2D(uv2), null, null, null);
    }
}
