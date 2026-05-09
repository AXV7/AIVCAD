package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class BoundedPlaneCylinderIntersector implements Intersector {

    private static final Logger logger = LoggerFactory.getLogger(BoundedPlaneCylinderIntersector.class);
    private static final double EPS = 1e-7;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        // 识别平面和圆柱
        PlaneSurface plane;
        CylindricalSurface cyl;
        Face planeFace;

        if (faceA.surface instanceof PlaneSurface && faceB.surface instanceof CylindricalSurface) {
            plane = (PlaneSurface) faceA.surface;
            cyl = (CylindricalSurface) faceB.surface;
            planeFace = faceA;
        } else if (faceA.surface instanceof CylindricalSurface && faceB.surface instanceof PlaneSurface) {
            plane = (PlaneSurface) faceB.surface;
            cyl = (CylindricalSurface) faceA.surface;
            planeFace = faceB;
        } else {
            return Collections.emptyList();
        }

        logger.debug("[BoundedPlaneCyl] planeFace id={}, surf={}, cylFace surf={}, cyl r={}",
                planeFace.id, plane.origin, cyl.axisOrigin, cyl.radius);

        // 用无限平面逻辑生成交线候选（可能是圆或直线）
        PlaneCylinderIntersector baseIntersector = new PlaneCylinderIntersector();
        List<IntersectionCurve> candidates = baseIntersector.intersect(faceA, faceB);
        logger.debug("[BoundedPlaneCyl] candidates from base: {}, plane origin={}, cyl origin={}, cyl r={}, zRange=[{},{}]",
                candidates.size(), plane.origin, cyl.axisOrigin, cyl.radius, cyl.zMin, cyl.zMax);
        if (candidates.isEmpty()) return Collections.emptyList();

        List<IntersectionCurve> result = new ArrayList<>();
        for (IntersectionCurve ic : candidates) {
            Object exactCurve = ic.getExactCurve3D();
            
            // 情况1：交线为圆，需要裁剪到平面边界
            if (exactCurve instanceof CircleCurve) {
                CircleCurve circle = (CircleCurve) exactCurve;
                List<CircleArcSegment> arcs = clipCircleToFace(circle, plane, planeFace);
                logger.info("[BoundedPlaneCyl] clipCircleToFace: circle center={}, r={}, arcs={}",
                        circle.center, circle.radius, arcs.size());
                for (CircleArcSegment arc : arcs) {
                    List<Vec3> polyline3D = arc.samplePoints(32);
                    Pcurve2D pcurveA = buildPlanarPcurve(polyline3D, plane);
                    Pcurve2D pcurveB = buildCylindricalPcurve(polyline3D, cyl);
                    CircleCurve exactCircle = arc.getCurve(cyl);
                    IntersectionCurve newIc = new IntersectionCurve(polyline3D, pcurveA, pcurveB,
                            exactCircle, null, null);
                    result.add(newIc);
                }
            }
            // 情况2：交线为直线段，直接使用（已由基类正确裁剪）
            else if (exactCurve instanceof LineCurve) {
                LineCurve line = (LineCurve) exactCurve;

                Vec3 p0 = line.getStart();
                Vec3 p1 = line.getEnd();

                if (Double.isNaN(p0.x) || Double.isInfinite(p0.x) ||
                    Double.isNaN(p1.x) || Double.isInfinite(p1.x)) {
                    logger.debug("[BoundedPlaneCylinder] 跳过无效直线: p0=" + p0 + ", p1=" + p1);
                    continue;
                }

                result.add(ic);
            }
            // 情况3：斜交椭圆或其他数值曲线，直接使用
            else {
                result.add(ic);
            }
        }
        logger.info("[BoundedPlaneCyl] final result: {} curves", result.size());
        return result;
    }

    /** 将直线裁剪到圆柱的高度范围内 */
    private double[] clipLineToCylinderHeight(LineCurve line, CylindricalSurface cyl) {
        Vec3 dir = line.getDirection();
        Vec3 base = line.getStart();
        
        double tMin = 0.0;
        double tMax = 1.0;
        
        // 计算直线在轴向上的投影
        double dirProj = dir.dot(cyl.axisDirection);
        if (Math.abs(dirProj) > EPS) {
            double baseZ = base.sub(cyl.axisOrigin).dot(cyl.axisDirection);
            double t1 = (cyl.zMin - baseZ) / dirProj;
            double t2 = (cyl.zMax - baseZ) / dirProj;
            if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
        } else {
            // 直线垂直于轴，检查当前点是否在范围内
            double z = base.sub(cyl.axisOrigin).dot(cyl.axisDirection);
            if (z < cyl.zMin - EPS || z > cyl.zMax + EPS) {
                return null;
            }
        }
        
        if (tMax - tMin < EPS) return null;
        return new double[]{tMin, tMax};
    }

    /** 裁剪圆到平面多边形，返回在面内的圆弧段列表 */
    private List<CircleArcSegment> clipCircleToFace(CircleCurve circle, PlaneSurface plane, Face planeFace) {
        // 将平面边界环取样成线段集合（考虑外环和内环）
        List<LineSegment2D> edges = extractFaceEdges2D(planeFace, plane);

        // 圆的参数角度范围 [0, 2π)
        List<Double> breakParams = new ArrayList<>();
        breakParams.add(0.0);
        breakParams.add(2 * Math.PI);

        // 对每条边，求与圆的交点
        for (LineSegment2D seg : edges) {
            double[] params = intersectCircleWithLineSegment2D(circle, seg, plane);
            if (params != null) {
                for (double t : params) {
                    if (t >= 0 && t <= 2 * Math.PI + EPS) {
                        double normalized = t % (2 * Math.PI);
                        if (normalized < 0) normalized += 2 * Math.PI;
                        breakParams.add(normalized);
                    }
                }
            }
        }
        Collections.sort(breakParams);
        // 去重
        List<Double> uniqueParams = new ArrayList<>();
        for (double p : breakParams) {
            if (uniqueParams.isEmpty() || p - uniqueParams.get(uniqueParams.size()-1) > EPS)
                uniqueParams.add(p);
        }

        // 对每段弧，取中点检测是否在面内
        List<CircleArcSegment> arcs = new ArrayList<>();
        for (int i = 0; i < uniqueParams.size() - 1; i++) {
            double t1 = uniqueParams.get(i);
            double t2 = uniqueParams.get(i+1);
            if (t2 - t1 < EPS) continue;
            double tMid = (t1 + t2) / 2.0;
            Vec3 midPt = circle.pointAt(tMid);
            if (isPointInFace2D(midPt, plane, planeFace)) {
                arcs.add(new CircleArcSegment(circle, t1, t2));
            }
        }
        return arcs;
    }

    /** 提取面的边界环在平面参数空间中的线段 */
    private List<LineSegment2D> extractFaceEdges2D(Face face, PlaneSurface plane) {
        List<LineSegment2D> segs = new ArrayList<>();
        for (Loop loop : face.getLoops()) {
            // 对每个 CoEdge，取样边点并映射到 UV
            List<Vec3> pts3D = new ArrayList<>();
            for (CoEdge ce : loop.getCoEdges()) {
                List<Vec3> edgePts = sampleEdge(ce.edge, ce.reversed);
                if (pts3D.isEmpty()) {
                    pts3D.addAll(edgePts);
                } else {
                    // 避免重复起点
                    for (int i = 1; i < edgePts.size(); i++) pts3D.add(edgePts.get(i));
                }
            }
            // 映射到 UV
            List<Vec2> ptsUV = new ArrayList<>();
            for (Vec3 p : pts3D) {
                Vec3 rel = p.sub(plane.origin);
                double u = rel.dot(plane.uDir);
                double v = rel.dot(plane.vDir);
                ptsUV.add(new Vec2(u, v));
            }
            // 构造线段
            for (int i = 0; i < ptsUV.size(); i++) {
                Vec2 a = ptsUV.get(i);
                Vec2 b = ptsUV.get((i+1) % ptsUV.size());
                if (a.sub(b).length() > EPS)
                    segs.add(new LineSegment2D(a, b));
            }
        }
        return segs;
    }

    /** 圆与线段（在平面参数空间）求交，返回交点对应的圆参数 t */
    private double[] intersectCircleWithLineSegment2D(CircleCurve circle, LineSegment2D seg, PlaneSurface plane) {
        // 将圆映射到平面 UV 空间：圆心 UV，半径不变
        Vec3 center3D = circle.center;
        Vec3 rel = center3D.sub(plane.origin);
        double cu = rel.dot(plane.uDir);
        double cv = rel.dot(plane.vDir);
        // 圆在平面上的投影仍是圆，方向量采用平面 uDir 和 vDir（圆可能不在平面内！）
        // 但圆在平面上的投影可能是椭圆？不，圆所在平面与当前平面不平行！
        // 关键：我们裁剪的是圆柱与平面的交线圆，这个圆确实位于当前平面上，所以圆的法向就是平面法向，圆心在平面上。
        // 验证：交线圆所在平面就是当前平面，所以圆心在平面上，圆也在平面上。
        // 因此，圆在平面的 UV 空间中是一个精确的圆，半径为 circle.radius。
        double r = circle.radius;
        // 线段求交：线段端点 p0, p1
        Vec2 p0 = seg.p0;
        Vec2 p1 = seg.p1;
        Vec2 d = p1.sub(p0);
        Vec2 f = p0.sub(new Vec2(cu, cv));

        double a = d.dot(d);
        double b = 2 * f.dot(d);
        double c = f.dot(f) - r * r;
        double disc = b*b - 4*a*c;
        if (disc < 0) return null;
        disc = Math.sqrt(disc);
        double t1 = (-b - disc) / (2*a);
        double t2 = (-b + disc) / (2*a);
        List<Double> params = new ArrayList<>();
        if (t1 >= 0 && t1 <= 1) params.add(t1);
        if (t2 >= 0 && t2 <= 1 && Math.abs(t2-t1) > EPS) params.add(t2);

        if (params.isEmpty()) return null;
        // 将线段上的参数 t 转换回圆上的角度参数
        double[] result = new double[params.size()];
        for (int i = 0; i < params.size(); i++) {
            double t = params.get(i);
            Vec2 interUV = p0.add(d.mul(t));
            // 根据 UV 坐标计算圆的角度（注意圆的参数化可能依赖圆的局部坐标系）
            // 我们使用 circle 原始参数化：circle.pointAt(theta) = center + radius*cos(theta)*xDir + radius*sin(theta)*yDir
            // 需要计算 xDir, yDir。从 CircleCurve 获取法向 normal，找一个正交方向。
            Vec3 xDir = circle.normal.cross(new Vec3(1,0,0));
            if (xDir.length() < EPS) xDir = circle.normal.cross(new Vec3(0,1,0));
            xDir = xDir.normalize();
            Vec3 yDir = circle.normal.cross(xDir).normalize();
            // 交点的三维坐标
            Vec3 pt3D = plane.origin.add(plane.uDir.mul(interUV.u)).add(plane.vDir.mul(interUV.v));
            Vec3 vRel = pt3D.sub(circle.center);
            double theta = Math.atan2(vRel.dot(yDir), vRel.dot(xDir));
            if (theta < 0) theta += 2*Math.PI;
            result[i] = theta;
        }
        return result;
    }

    /** 射线法判断点在面内，使用平面 UV 坐标 */
    private boolean isPointInFace2D(Vec3 pt3D, PlaneSurface plane, Face face) {
        Vec3 rel = pt3D.sub(plane.origin);
        double u = rel.dot(plane.uDir);
        double v = rel.dot(plane.vDir);
        int crossings = 0;
        for (Loop loop : face.getLoops()) {
            List<Vec2> poly = new ArrayList<>();
            for (CoEdge ce : loop.getCoEdges()) {
                List<Vec3> pts = sampleEdge(ce.edge, ce.reversed);
                for (Vec3 p : pts) {
                    Vec3 r = p.sub(plane.origin);
                    poly.add(new Vec2(r.dot(plane.uDir), r.dot(plane.vDir)));
                }
            }
            // 射线法（水平向右）
            for (int i = 0; i < poly.size(); i++) {
                Vec2 a = poly.get(i);
                Vec2 b = poly.get((i + 1) % poly.size());
                if ((a.v > v) != (b.v > v)) {
                    double intersectU = a.u + (b.u - a.u) * (v - a.v) / (b.v - a.v);
                    if (u < intersectU) crossings++;
                }
            }
        }
        return (crossings % 2 == 1);
    }

    // 采样边点（简化）
    private List<Vec3> sampleEdge(Edge edge, boolean reversed) {
        List<Vec3> pts = new ArrayList<>();
        if (edge.curve instanceof CircleCurve) {
            CircleCurve c = (CircleCurve) edge.curve;
            // 闭合边（接缝边）要采样完整圆，不能用相同起点/终点的参数
            if (edge.isClosed()) {
                int n = 32;
                for (int i = 0; i <= n; i++) {
                    double t = 2 * Math.PI * i / n;
                    pts.add(c.pointAt(t));
                }
            } else {
                double start = c.parameterOf(edge.start.point);
                double end = c.parameterOf(edge.end.point);
                if (end < start) end += 2 * Math.PI;
                int n = 32;
                for (int i = 0; i <= n; i++) {
                    double t = start + (end - start) * i / n;
                    pts.add(c.pointAt(t));
                }
            }
        } else {
            pts.add(edge.start.point);
            pts.add(edge.end.point);
        }
        if (reversed) Collections.reverse(pts);
        return pts;
    }

    // 构建平面 pcurve
    private Pcurve2D buildPlanarPcurve(List<Vec3> points, PlaneSurface plane) {
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : points) {
            Vec3 rel = p.sub(plane.origin);
            uv.add(new double[]{rel.dot(plane.uDir), rel.dot(plane.vDir)});
        }
        return new Pcurve2D(uv);
    }

    private Pcurve2D buildCylindricalPcurve(List<Vec3> points, CylindricalSurface cyl) {
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : points) {
            Vec3 rel = p.sub(cyl.axisOrigin);
            double v = rel.dot(cyl.axisDirection);
            Vec3 radial = rel.sub(cyl.axisDirection.mul(v));
            double u = Math.atan2(radial.dot(cyl.vDir), radial.dot(cyl.uDir));
            if (u < 0) u += 2*Math.PI;
            uv.add(new double[]{u, v});
        }
        return new Pcurve2D(uv);
    }

    // 辅助类
    private static class Vec2 {
        double u, v;
        Vec2(double u, double v) { this.u = u; this.v = v; }
        Vec2 sub(Vec2 o) { return new Vec2(u-o.u, v-o.v); }
        Vec2 add(Vec2 o) { return new Vec2(u+o.u, v+o.v); }
        Vec2 mul(double s) { return new Vec2(u*s, v*s); }
        double dot(Vec2 o) { return u*o.u + v*o.v; }
        double length() { return Math.sqrt(u*u+v*v); }
    }

    private static class LineSegment2D {
        Vec2 p0, p1;
        LineSegment2D(Vec2 p0, Vec2 p1) { this.p0 = p0; this.p1 = p1; }
    }

    private static class CircleArcSegment {
        CircleCurve circle;
        double tStart, tEnd;
        CircleArcSegment(CircleCurve c, double t1, double t2) { this.circle=c; this.tStart=t1; this.tEnd=t2; }
        List<Vec3> samplePoints(int n) {
            List<Vec3> pts = new ArrayList<>();
            double dt = (tEnd - tStart) / n;
            for (int i=0; i<=n; i++) pts.add(circle.pointAt(tStart + i*dt));
            return pts;
        }
        CircleCurve getCurve(CylindricalSurface cyl) {
            return circle;
        }
    }
}