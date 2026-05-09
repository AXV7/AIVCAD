package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 圆柱-圆柱求交器。
 * 当前支持两个圆柱轴平行的情况（交线为直线段）。
 * 轴不平行的情况后续用数值追踪实现。
 */
public class CylinderCylinderIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int NUMERICAL_SAMPLES = 64;
    private final NumericalIntersector numerical = new NumericalIntersector();
    private final GenericNumericalIntersector genericNumerical = new GenericNumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        CylindricalSurface ca = (CylindricalSurface) faceA.surface;
        CylindricalSurface cb = (CylindricalSurface) faceB.surface;

        // 1. 检查轴是否平行
        if (!ca.axisDirection.isParallelTo(cb.axisDirection, EPS)) {
            return genericNumerical.intersect(faceA, faceB);
        }

        // 2. 计算两轴之间的距离
        Vec3 diff = ca.axisOrigin.sub(cb.axisOrigin);
        Vec3 projOnAxis = ca.axisDirection.mul(diff.dot(ca.axisDirection));
        Vec3 radialDiff = diff.sub(projOnAxis);
        double axisDistance = radialDiff.length();

        // 3. 判断相交情况
        double rSum = ca.radius + cb.radius;
        double rDiff = Math.abs(ca.radius - cb.radius);

        if (axisDistance > rSum + EPS || axisDistance < rDiff - EPS) {
            // 不相交
            return Collections.emptyList();
        }

        // 4. 计算交线所在的平面（两个圆柱的公共对称面）
        // 对于轴平行圆柱，交线是两条直线段，位于一个平行于轴的平面上
        Vec3 planeNormal = radialDiff.normalize();  // 两轴连线方向
        Vec3 lineDir = ca.axisDirection;            // 交线方向（平行于轴）

        // 5. 计算交线位置（在垂直于轴的截面上）
        // 两个圆的交点
        double d = axisDistance;
        double r1 = ca.radius, r2 = cb.radius;

        // 计算两个圆在截面上的交点到两轴连线的垂直距离（使用两圆相交公式）
        double x = (d*d + r1*r1 - r2*r2) / (2 * d);
        double h = Math.sqrt(Math.max(0, r1*r1 - x*x));

        // 两条交线的起点位置（在垂直于轴的平面上）
        Vec3 basePoint = ca.axisOrigin.add(radialDiff.normalize().mul(x));

        // 垂直于两轴连线的方向
        Vec3 perpDir = lineDir.cross(planeNormal).normalize();

        // 第一条交线
        Vec3 line1Pt = basePoint.add(perpDir.mul(h));
        // 第二条交线
        Vec3 line2Pt = basePoint.sub(perpDir.mul(h));

        // 6. 生成两条交线（每条交线是两个点的折线）并裁剪到圆柱高度范围
        // 同时计算 pcurve，使 FaceSplitter 可正确分割圆柱面
        List<IntersectionCurve> result = new ArrayList<>();

        double[] tRange1 = clipLineToCylinders(line1Pt, lineDir, ca, cb);
        if (tRange1 != null) {
            Vec3 p0 = line1Pt.add(lineDir.mul(tRange1[0]));
            Vec3 p1 = line1Pt.add(lineDir.mul(tRange1[1]));
            result.add(buildIntersectionCurve(p0, p1, ca, cb));
        }

        double[] tRange2 = clipLineToCylinders(line2Pt, lineDir, ca, cb);
        if (tRange2 != null) {
            Vec3 p0 = line2Pt.add(lineDir.mul(tRange2[0]));
            Vec3 p1 = line2Pt.add(lineDir.mul(tRange2[1]));
            result.add(buildIntersectionCurve(p0, p1, ca, cb));
        }

        return result;
    }

    /**
     * 从交线端点构建带 pcurve 的 IntersectionCurve。
     */
    private IntersectionCurve buildIntersectionCurve(Vec3 p0, Vec3 p1,
                                                      CylindricalSurface ca, CylindricalSurface cb) {
        List<Vec3> polyline = Arrays.asList(p0, p1);

        // 构建 pcurveA（在 ca 参数域上）
        double[] uvA0 = ca.toParams(p0);
        double[] uvA1 = ca.toParams(p1);
        List<double[]> pcurveAPts = new ArrayList<>();
        pcurveAPts.add(new double[]{uvA0[0], uvA0[1]});
        pcurveAPts.add(new double[]{uvA1[0], uvA1[1]});
        Pcurve2D pcurveA = new Pcurve2D(pcurveAPts);

        // 构建 pcurveB（在 cb 参数域上）
        double[] uvB0 = cb.toParams(p0);
        double[] uvB1 = cb.toParams(p1);
        List<double[]> pcurveBPts = new ArrayList<>();
        pcurveBPts.add(new double[]{uvB0[0], uvB0[1]});
        pcurveBPts.add(new double[]{uvB1[0], uvB1[1]});
        Pcurve2D pcurveB = new Pcurve2D(pcurveBPts);

        return new IntersectionCurve(polyline, pcurveA, pcurveB, null, null, null);
    }

    /**
     * 将直线段裁剪到两个圆柱的高度范围内
     */
    private double[] clipLineToCylinders(Vec3 point, Vec3 dir, CylindricalSurface ca, CylindricalSurface cb) {
        double tMin = Double.NEGATIVE_INFINITY;
        double tMax = Double.POSITIVE_INFINITY;

        // 裁剪到ca的高度
        for (CylindricalSurface c : new CylindricalSurface[]{ca, cb}) {
            Vec3 ax = c.axisDirection;
            Vec3 o = c.axisOrigin;
            // 当前点在轴上的投影
            double proj = point.sub(o).dot(ax);
            double dirProj = dir.dot(ax);
            if (Math.abs(dirProj) > EPS) {
                double t1 = (c.zMin - proj) / dirProj;
                double t2 = (c.zMax - proj) / dirProj;
                if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
                tMin = Math.max(tMin, t1);
                tMax = Math.min(tMax, t2);
            } else {
                // 方向垂直于轴，检查当前点是否在范围内
                if (proj < c.zMin - EPS || proj > c.zMax + EPS) {
                    return null;
                }
            }
        }
        if (tMax - tMin < EPS) return null;
        return new double[]{tMin, tMax};
    }
}