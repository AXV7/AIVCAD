package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 平面-圆锥求交器。
 * - 平面法向平行于圆锥轴：交线为圆
 * - 平面法向垂直于圆锥轴：交线为双曲线段（两条直线生成线方向上的交线）
 * - 倾斜：数值追踪
 */
public class PlaneConeIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int SAMPLES = 64;

    private final NumericalIntersector numerical = new NumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        PlaneSurface plane;
        ConicalSurface cone;

        if (faceA.surface instanceof PlaneSurface && faceB.surface instanceof ConicalSurface) {
            plane = (PlaneSurface) faceA.surface;
            cone = (ConicalSurface) faceB.surface;
        } else if (faceA.surface instanceof ConicalSurface && faceB.surface instanceof PlaneSurface) {
            plane = (PlaneSurface) faceB.surface;
            cone = (ConicalSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }

        double dot = Math.abs(plane.normal.dot(cone.axisDirection));

        if (dot > 1.0 - EPS) {
            return intersectCircleCase(plane, cone);
        } else if (dot < EPS) {
            return intersectPerpendicularCase(plane, cone);
        }

        // 倾斜情况：数值追踪
        return intersectNumerical(plane, cone);
    }

    // 平面垂直于圆锥轴 → 圆
    private List<IntersectionCurve> intersectCircleCase(PlaneSurface plane, ConicalSurface cone) {
        Vec3 projCenter = plane.project(cone.axisOrigin);
        double h = projCenter.sub(cone.axisOrigin).dot(cone.axisDirection);
        if (h < cone.getVMin() - EPS || h > cone.getVMax() + EPS) return Collections.emptyList();

        double r = cone.getRadiusAt(h);
        if (r < EPS) return Collections.emptyList();

        CircleCurve circle = new CircleCurve(projCenter, r, plane.normal);
        List<Vec3> polyline = circle.discretize(SAMPLES);
        Pcurve2D pcurveA = buildPcurve(polyline, plane);
        Pcurve2D pcurveB = buildConePcurve(polyline, cone);

        IntersectionCurve ic = new IntersectionCurve(polyline, pcurveA, pcurveB, circle, null, null);
        return Collections.singletonList(ic);
    }

    // 平面平行于圆锥轴 → 双曲线形
    private List<IntersectionCurve> intersectPerpendicularCase(PlaneSurface plane, ConicalSurface cone) {
        double dist = Math.abs(plane.signedDistanceTo(cone.axisOrigin));

        // 找到平面与圆锥两侧生成线方向的交点
        List<IntersectionCurve> result = new ArrayList<>();

        double drdh = (cone.topRadius - cone.baseRadius) / cone.height;
        double hMin = cone.getVMin(), hMax = cone.getVMax();

        // 在多个高度处计算交线点，用数值追踪
        List<Vec3> seedPoints = numerical.findSeeds(plane, cone);
        for (Vec3 seed : seedPoints) {
            if (plane.isInBounds(plane.toParams(seed)[0], plane.toParams(seed)[1]) &&
                cone.isParamInDomain(cone.toParams(seed)[0], cone.toParams(seed)[1])) {
                // seed is valid
            }
        }

        // 对垂直情况，采样圆锥的母线方向
        // 找到平面通过的生成线位置
        Vec3 projOrigin = plane.project(cone.axisOrigin);
        Vec3 inPlaneDir = projOrigin.sub(cone.axisOrigin);
        double inPlaneDist = inPlaneDir.length();

        // 在平面上沿垂直于轴的直线采样
        Vec3 perpDir = plane.normal.cross(cone.axisDirection).normalize();
        for (double t = -cone.getRadiusAt(hMax) * 1.5; t <= cone.getRadiusAt(hMax) * 1.5; t += 0.1) {
            Vec3 samplePt = projOrigin.add(perpDir.mul(t));
            double[] uvCone = cone.toParams(samplePt);
            if (cone.isParamInDomain(uvCone[0], uvCone[1])) {
                Vec3 onCone = cone.pointAt(uvCone[0], uvCone[1]);
                if (Math.abs(plane.signedDistanceTo(onCone)) < EPS) {
                    seedPoints.add(onCone);
                }
            }
        }

        if (seedPoints.isEmpty()) return result;

        List<Vec3> tracePts = numerical.trace(plane, cone, seedPoints);
        if (tracePts.size() < 2) return result;

        List<Vec3> polyline = new ArrayList<>(tracePts);
        Pcurve2D pcurveA = buildPcurve(polyline, plane);
        Pcurve2D pcurveB = buildConePcurve(polyline, cone);

        result.add(new IntersectionCurve(polyline, pcurveA, pcurveB, null, null, null));
        return result;
    }

    private List<IntersectionCurve> intersectNumerical(PlaneSurface plane, ConicalSurface cone) {
        List<Vec3> seeds = numerical.findSeeds(plane, cone);
        if (seeds.isEmpty()) return Collections.emptyList();

        List<Vec3> tracePts = numerical.trace(plane, cone, seeds);
        if (tracePts.size() < 2) return Collections.emptyList();

        List<Vec3> polyline = new ArrayList<>(tracePts);
        Pcurve2D pcurveA = buildPcurve(polyline, plane);
        Pcurve2D pcurveB = buildConePcurve(polyline, cone);

        IntersectionCurve ic = new IntersectionCurve(polyline, pcurveA, pcurveB, null, null, null);
        return Collections.singletonList(ic);
    }

    private Pcurve2D buildPcurve(List<Vec3> pts, PlaneSurface plane) {
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : pts) {
            double[] pr = plane.toParams(p);
            uv.add(new double[]{pr[0], pr[1]});
        }
        return new Pcurve2D(uv);
    }

    private Pcurve2D buildConePcurve(List<Vec3> pts, ConicalSurface cone) {
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : pts) {
            double[] pr = cone.toParams(p);
            uv.add(new double[]{pr[0], pr[1]});
        }
        return new Pcurve2D(uv);
    }
}
