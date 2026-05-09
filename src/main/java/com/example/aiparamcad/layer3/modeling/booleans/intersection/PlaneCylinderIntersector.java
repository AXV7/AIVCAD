package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve;
import com.example.aiparamcad.layer3.modeling.geometry.curve.LineCurve;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class PlaneCylinderIntersector implements Intersector {

    private static final Logger logger = LoggerFactory.getLogger(PlaneCylinderIntersector.class);
    private static final double EPS = 1e-7;
    private static final int SAMPLES = 64;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        PlaneSurface plane;
        CylindricalSurface cyl;

        if (faceA.surface instanceof PlaneSurface && faceB.surface instanceof CylindricalSurface) {
            plane = (PlaneSurface) faceA.surface;
            cyl = (CylindricalSurface) faceB.surface;
        } else if (faceA.surface instanceof CylindricalSurface && faceB.surface instanceof PlaneSurface) {
            plane = (PlaneSurface) faceB.surface;
            cyl = (CylindricalSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }

        double dot = plane.normal.dot(cyl.axisDirection);
        double absDot = Math.abs(dot);

        // 情况1：平面法向与轴平行（平面垂直于轴）→ 交线为圆
        if (absDot > 1.0 - EPS) {
            return intersectCircle(plane, cyl);
        }
        // 情况2：平面法向与轴垂直（平面平行于轴）→ 交线为两条平行直线
        else if (absDot < EPS) {
            return intersectLines(plane, cyl);
        }
        // 情况3：斜交 → 椭圆，数值采样
        else {
            return intersectEllipse(plane, cyl);
        }
    }

    /** 情况1：平面垂直于圆柱轴，交线为圆 */
    private List<IntersectionCurve> intersectCircle(PlaneSurface plane, CylindricalSurface cyl) {
        double t = plane.origin.sub(cyl.axisOrigin).dot(plane.normal) / plane.normal.dot(cyl.axisDirection);
        Vec3 center = cyl.axisOrigin.add(cyl.axisDirection.mul(t));
        double zCenter = center.sub(cyl.axisOrigin).dot(cyl.axisDirection);
        if (zCenter < cyl.zMin - EPS || zCenter > cyl.zMax + EPS) {
            return Collections.emptyList();
        }

        List<Vec3> polyline = new ArrayList<>(SAMPLES);
        List<double[]> pcurvePlane = new ArrayList<>(SAMPLES);
        List<double[]> pcurveCyl = new ArrayList<>(SAMPLES);

        Vec3 uDir = cyl.uDir;
        Vec3 vDir = cyl.vDir;

        double angleStep = 2 * Math.PI / SAMPLES;
        for (int i = 0; i < SAMPLES; i++) {
            double theta = i * angleStep;
            double cos = Math.cos(theta);
            double sin = Math.sin(theta);
            Vec3 radial = uDir.mul(cos).add(vDir.mul(sin));
            Vec3 pt = center.add(radial.mul(cyl.radius));

            polyline.add(pt);
            pcurveCyl.add(new double[]{theta, zCenter});
            Vec3 rel = pt.sub(plane.origin);
            double u = rel.dot(plane.uDir);
            double v = rel.dot(plane.vDir);
            pcurvePlane.add(new double[]{u, v});
        }

        // 使用圆柱轴方向作为圆的法向量，确保与 buildCylinderStrip 使用相同法向量
        // (当平面法向与轴相反时，如底面 plane.normal=(0,0,-1)，会导致接缝顶点不匹配)
        CircleCurve exactCircle = new CircleCurve(center, cyl.radius, cyl.axisDirection);
        Pcurve2D pcA = new Pcurve2D(pcurvePlane);
        Pcurve2D pcB = new Pcurve2D(pcurveCyl);

        IntersectionCurve curve = new IntersectionCurve(polyline, pcA, pcB, exactCircle, null, null);
        return Collections.singletonList(curve);
    }

    /** 情况2：平面平行于圆柱轴，交线为两条平行直线段 */
    private List<IntersectionCurve> intersectLines(PlaneSurface plane, CylindricalSurface cyl) {
        Vec3 axisToPlane = plane.origin.sub(cyl.axisOrigin);
        double dist = Math.abs(axisToPlane.dot(plane.normal));

        if (dist > cyl.radius + EPS) {
            return Collections.emptyList();
        }

        // 距离小于半径，两条平行直线
        List<IntersectionCurve> result = new ArrayList<>();

        // 计算两条直线的位置（在平面内，垂直于轴的方向偏移）
        double offset = Math.sqrt(cyl.radius * cyl.radius - dist * dist);
        
        // 交线方向就是圆柱轴方向
        Vec3 lineDir = cyl.axisDirection;
        
        // 计算偏移方向（平面内垂直于轴的向量）
        Vec3 offsetDir = plane.normal.cross(cyl.axisDirection).normalize();

        logger.debug("[PlaneCylinder] plane.normal=" + plane.normal + 
                ", cyl.axis=" + cyl.axisDirection + 
                ", lineDir=" + lineDir +
                ", offsetDir=" + offsetDir +
                ", dist=" + dist + 
                ", offset=" + offset);

        // 第一条直线：从平面上的一点沿offsetDir偏移
        Vec3 line1Base = plane.origin.add(offsetDir.mul(offset));
        // 第二条直线：反方向偏移
        Vec3 line2Base = plane.origin.sub(offsetDir.mul(offset));

        double[] range1 = clipLineToCylinder(line1Base, lineDir, cyl);
        double[] range2 = clipLineToCylinder(line2Base, lineDir, cyl);

        logger.debug("[PlaneCylinder] range1=" + Arrays.toString(range1) + 
                ", range2=" + Arrays.toString(range2));

        if (range1 != null) {
            result.add(createLineCurve(range1, line1Base, lineDir, plane, cyl));
        }
        if (range2 != null) {
            result.add(createLineCurve(range2, line2Base, lineDir, plane, cyl));
        }

        return result;
    }

    /** 情况3：平面斜交圆柱轴，交线为椭圆，数值采样 */
    private List<IntersectionCurve> intersectEllipse(PlaneSurface plane, CylindricalSurface cyl) {
        double dot = plane.normal.dot(cyl.axisDirection);
        int N = 128;
        List<Vec3> polyline = new ArrayList<>();
        List<double[]> pcurvePlane = new ArrayList<>();
        List<double[]> pcurveCyl = new ArrayList<>();

        for (int i = 0; i < N; i++) {
            double theta = 2 * Math.PI * i / N;
            double cos = Math.cos(theta);
            double sin = Math.sin(theta);
            Vec3 radial = cyl.uDir.mul(cos).add(cyl.vDir.mul(sin));

            double num = plane.origin.sub(cyl.axisOrigin).sub(radial.mul(cyl.radius)).dot(plane.normal);
            double z = num / dot;

            if (z < cyl.zMin - EPS || z > cyl.zMax + EPS) continue;

            Vec3 pt = cyl.axisOrigin.add(cyl.axisDirection.mul(z)).add(radial.mul(cyl.radius));
            polyline.add(pt);
            pcurveCyl.add(new double[]{theta, z});
            Vec3 rel = pt.sub(plane.origin);
            pcurvePlane.add(new double[]{rel.dot(plane.uDir), rel.dot(plane.vDir)});
        }

        if (polyline.size() < 3) return Collections.emptyList();

        Pcurve2D pcA = new Pcurve2D(pcurvePlane);
        Pcurve2D pcB = new Pcurve2D(pcurveCyl);
        return Collections.singletonList(new IntersectionCurve(polyline, pcA, pcB, null, null, null));
    }

    private double[] clipLineToCylinder(Vec3 base, Vec3 dir, CylindricalSurface cyl) {
        double tMin = Double.NEGATIVE_INFINITY;
        double tMax = Double.POSITIVE_INFINITY;

        double dirProj = dir.dot(cyl.axisDirection);
        logger.debug("  [clipLine] dirProj=" + dirProj + ", base=" + base);
        
        if (Math.abs(dirProj) > EPS) {
            double baseZ = base.sub(cyl.axisOrigin).dot(cyl.axisDirection);
            double t1 = (cyl.zMin - baseZ) / dirProj;
            double t2 = (cyl.zMax - baseZ) / dirProj;
            if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            logger.debug("    [clipLine] t1=" + t1 + ", t2=" + t2 + ", tMin=" + tMin + ", tMax=" + tMax);
        } else {
            double z = base.sub(cyl.axisOrigin).dot(cyl.axisDirection);
            logger.debug("    [clipLine] 直线垂直于轴, z=" + z + ", zRange=[" + cyl.zMin + ", " + cyl.zMax + "]");
            if (z < cyl.zMin - EPS || z > cyl.zMax + EPS) {
                return null;
            }
            // 直线在有效z范围内，使用默认参数范围 [0, 1]
            tMin = 0.0;
            tMax = 1.0;
        }

        if (tMax - tMin < EPS) return null;
        return new double[]{tMin, tMax};
    }

    /** 创建直线段的交线对象 */
    private IntersectionCurve createLineCurve(double[] range, Vec3 base, Vec3 dir, 
                                              PlaneSurface plane, CylindricalSurface cyl) {
        Vec3 p0 = base.add(dir.mul(range[0]));
        Vec3 p1 = base.add(dir.mul(range[1]));

        List<Vec3> polyline = Arrays.asList(p0, p1);

        // 平面参数域的pcurve
        List<double[]> pcurvePlane = new ArrayList<>();
        for (Vec3 p : polyline) {
            Vec3 rel = p.sub(plane.origin);
            double u = rel.dot(plane.uDir);
            double v = rel.dot(plane.vDir);
            pcurvePlane.add(new double[]{u, v});
        }

        // 圆柱参数域的pcurve
        List<double[]> pcurveCyl = new ArrayList<>();
        for (Vec3 p : polyline) {
            Vec3 rel = p.sub(cyl.axisOrigin);
            double v = rel.dot(cyl.axisDirection);
            Vec3 radial = rel.sub(cyl.axisDirection.mul(v));
            double u = Math.atan2(radial.dot(cyl.vDir), radial.dot(cyl.uDir));
            if (u < 0) u += 2 * Math.PI;
            pcurveCyl.add(new double[]{u, v});
        }

        LineCurve exactLine = new LineCurve(p0, p1);
        Pcurve2D pcA = new Pcurve2D(pcurvePlane);
        Pcurve2D pcB = new Pcurve2D(pcurveCyl);

        return new IntersectionCurve(polyline, pcA, pcB, exactLine, null, null);
    }
}