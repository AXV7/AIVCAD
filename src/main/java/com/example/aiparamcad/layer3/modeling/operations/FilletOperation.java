package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.booleans.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 圆角操作：滚动球算法。
 * 对凸边构建圆柱工具体并布尔求并，实现等半径圆角。
 */
public class FilletOperation {

    private final GeometryFactory gf;

    public FilletOperation(GeometryFactory gf) {
        this.gf = gf;
    }

    /**
     * 对实体的所有凸边应用等半径圆角。
     * 支持平面-平面、平面-圆柱、圆柱-圆柱等组合。
     * @param target 目标实体
     * @param radius 圆角半径
     * @return 圆角后的实体
     */
    public Shell fillet(Shell target, double radius) {
        if (radius <= 0) throw new IllegalArgumentException("Fillet radius must be positive");

        Set<String> processedEdges = new HashSet<>();
        List<Shell> filletTools = new ArrayList<>();

        for (Face face : target.getFaces()) {
            for (Loop loop : face.getLoops()) {
                for (CoEdge ce : loop.getCoEdges()) {
                    String edgeKey = edgeKey(ce.edge);
                    if (processedEdges.contains(edgeKey)) continue;
                    processedEdges.add(edgeKey);

                    Face other = findAdjacentFace(target, ce.edge, face);
                    if (other == null) continue;

                    if (!isConvexEdge(ce.edge, face.surface, other.surface)) continue;

                    Shell tool = buildFilletTool(ce.edge, face.surface, other.surface, radius);
                    if (tool != null) filletTools.add(tool);
                }
            }
        }

        if (filletTools.isEmpty()) return target;

        Shell allTools = filletTools.get(0);
        for (int i = 1; i < filletTools.size(); i++) {
            final Shell a = allTools;
            final Shell b = filletTools.get(i);
            allTools = BooleanEngine.compute(a, b, BooleanOp.UNION, gf);
        }

        final Shell t = target;
        final Shell tools = allTools;
        return BooleanEngine.compute(t, tools, BooleanOp.UNION, gf);
    }

    /**
     * 判断边是否为凸边。在边的中点处取两面法向量，叉积与边方向比较。
     */
    private boolean isConvexEdge(Edge edge, Surface s1, Surface s2) {
        Vec3 mid = edge.start.point.midpoint(edge.end.point);
        Vec3 edgeDir = edge.end.point.sub(edge.start.point).normalize();

        Vec3 n1 = surfaceNormalAt(s1, mid);
        Vec3 n2 = surfaceNormalAt(s2, mid);
        if (n1 == null || n2 == null) return false;

        Vec3 cross = n1.cross(n2);
        if (cross.length() < 1e-9) return false;
        return cross.normalize().dot(edgeDir) > 0;
    }

    private Vec3 surfaceNormalAt(Surface s, Vec3 pt) {
        if (s instanceof PlaneSurface ps) return ps.normal;
        if (s instanceof CylindricalSurface cs) {
            double[] uv = cs.toParams(pt);
            return cs.normalAt(uv[0], uv[1]);
        }
        if (s instanceof ConicalSurface cs) {
            double[] uv = cs.toParams(pt);
            return cs.normalAt(uv[0], uv[1]);
        }
        if (s instanceof SphereSurface ss) {
            double[] uv = ss.toParams(pt);
            return ss.normalAt(uv[0], uv[1]);
        }
        if (s instanceof ToroidalSurface ts) {
            double[] uv = ts.toParams(pt);
            return ts.normalAt(uv[0], uv[1]);
        }
        if (s instanceof ExtrudedSurface es) {
            double[] uv = es.toParams(pt);
            return es.normalAt(uv[0], uv[1]);
        }
        if (s instanceof NURBSSurface ns) {
            double[] uv = ns.closestParam(pt, 30, 30);
            return ns.normalAt(uv[0], uv[1]);
        }
        return null;
    }

    /**
     * 为两个曲面之间的凸边构建圆角工具体。
     */
    private Shell buildFilletTool(Edge edge, Surface s1, Surface s2, double r) {
        if (s1 instanceof PlaneSurface && s2 instanceof PlaneSurface) {
            return buildFilletToolPlanePlane(edge, (PlaneSurface) s1, (PlaneSurface) s2, r);
        }
        if ((s1 instanceof PlaneSurface && s2 instanceof CylindricalSurface)
                || (s2 instanceof PlaneSurface && s1 instanceof CylindricalSurface)) {
            PlaneSurface ps = s1 instanceof PlaneSurface ? (PlaneSurface) s1 : (PlaneSurface) s2;
            CylindricalSurface cs = s1 instanceof CylindricalSurface ? (CylindricalSurface) s1 : (CylindricalSurface) s2;
            return buildFilletToolPlaneCylinder(edge, ps, cs, r);
        }
        if (s1 instanceof CylindricalSurface && s2 instanceof CylindricalSurface) {
            return buildFilletToolCylCyl(edge, (CylindricalSurface) s1, (CylindricalSurface) s2, r);
        }
        // 其他组合：采样边中点，在两面偏移距离 r 处构建球形工具近似
        return buildFilletToolSampled(edge, s1, s2, r);
    }

    private Shell buildFilletToolPlanePlane(Edge edge, PlaneSurface ps1, PlaneSurface ps2, double r) {
        // 偏移两个平面：沿各自法向向外偏移 radius
        Vec3 o1 = ps1.origin.add(ps1.normal.mul(r));
        Vec3 o2 = ps2.origin.add(ps2.normal.mul(r));

        // 两个偏移平面的交线方向 = n1 × n2
        Vec3 spineDir = ps1.normal.cross(ps2.normal);
        if (spineDir.length() < 1e-9) return null; // 平行平面
        spineDir = spineDir.normalize();

        // 交线上的一点：从 o1 向 o2 的方向投影
        // 解 spineOrigin 使得在交线上
        Vec3 diff = o2.sub(o1);
        double n1DotSpine = ps1.normal.dot(spineDir);
        double n2DotSpine = ps2.normal.dot(spineDir);
        // 交线满足 n1·P + d1 = 0 和 n2·P + d2 = 0
        // 其中 d1 = -n1·o1, d2 = -n2·o2
        double d1 = -ps1.normal.dot(o1);
        double d2 = -ps2.normal.dot(o2);

        // 找一个在交线上的点：设 z=0，解 2×2 线性方程组
        double det = ps1.normal.x * ps2.normal.y - ps1.normal.y * ps2.normal.x;
        double spineX, spineY, spineZ;
        if (Math.abs(det) > 1e-9) {
            spineX = (-d1 * ps2.normal.y + d2 * ps1.normal.y) / det;
            spineY = (-ps1.normal.x * d2 + ps2.normal.x * d1) / det;
            spineZ = 0;
        } else {
            // 用 y=0 解
            det = ps1.normal.x * ps2.normal.z - ps1.normal.z * ps2.normal.x;
            spineX = (-d1 * ps2.normal.z + d2 * ps1.normal.z) / det;
            spineY = 0;
            spineZ = (-ps1.normal.x * d2 + ps2.normal.x * d1) / det;
        }
        Vec3 spineOrigin = new Vec3(spineX, spineY, spineZ);

        // 将脊线原点投影到靠近边的位置
        Vec3 edgeMid = edge.start.point.midpoint(edge.end.point);
        double t = edgeMid.sub(spineOrigin).dot(spineDir);
        spineOrigin = spineOrigin.add(spineDir.mul(t));

        // 圆柱长度：覆盖边的长度 + 两端各多出 radius
        double edgeLen = edge.start.point.distanceTo(edge.end.point);
        double height = edgeLen + r * 3;

        PrimBuilder pb = new PrimBuilder(gf);
        Shell cyl = pb.solidCylinder(r, height, 0);
        return alignCylinder(cyl, spineOrigin.sub(spineDir.mul(height / 2)), spineDir, height);
    }

    /**
     * 平面-圆柱边圆角：偏移平面与偏移圆柱求交得脊线圆，沿脊线扫掠得环面工具。
     */
    private Shell buildFilletToolPlaneCylinder(Edge edge, PlaneSurface ps, CylindricalSurface cs, double r) {
        Vec3 offsetPlaneOrigin = ps.origin.add(ps.normal.mul(r));
        double offsetRadius = cs.radius - r;
        if (offsetRadius <= 0) return null;

        // 偏移平面与偏移圆柱的交线 → 圆
        double planeDotAxis = ps.normal.dot(cs.axisDirection);
        if (Math.abs(planeDotAxis) > 1e-9) {
            // 斜交 → 椭圆，用数值近似：构建环面扫掠
            Vec3 edgeMid = edge.start.point.midpoint(edge.end.point);
            double[] uv = cs.toParams(edgeMid);
            double z = uv[1];
            double spineRadius = offsetRadius;
            Vec3 spineCenter = cs.axisOrigin.add(cs.axisDirection.mul(z))
                    .add(ps.normal.mul(-ps.normal.dot(cs.axisOrigin.add(cs.axisDirection.mul(z)).sub(offsetPlaneOrigin))));
            // 简化：构建环面工具
            PrimBuilder pb = new PrimBuilder(gf);
            Shell torus = pb.solidTorus(spineRadius, r, spineCenter);
            return torus;
        }

        // 平面垂直于圆柱轴 → 交线为圆
        double z = offsetPlaneOrigin.sub(cs.axisOrigin).dot(cs.axisDirection);
        Vec3 spineCenter = cs.axisOrigin.add(cs.axisDirection.mul(z));
        double spineRadius = offsetRadius;
        PrimBuilder pb = new PrimBuilder(gf);
        return pb.solidTorus(spineRadius, r, spineCenter);
    }

    /**
     * 圆柱-圆柱边圆角：偏移两圆柱求交得脊线，沿脊线扫掠。
     * 同轴/平行圆柱：脊线为直线，扫得圆柱工具。
     * 非平行圆柱：数值追踪脊线，串联球体近似。
     */
    private Shell buildFilletToolCylCyl(Edge edge, CylindricalSurface cs1, CylindricalSurface cs2, double r) {
        double r1 = cs1.radius - r;
        double r2 = cs2.radius - r;
        if (r1 <= 0 || r2 <= 0) return null;

        double axisDot = Math.abs(cs1.axisDirection.dot(cs2.axisDirection));
        if (axisDot > 0.9999) {
            return buildFilletToolParallelCylinders(edge, cs1, cs2, r, r1, r2);
        }
        return buildFilletToolSampled(edge, cs1, cs2, r);
    }

    /**
     * 平行/同轴圆柱的圆角：偏移圆柱的交线为直线。
     * 若两轴重合，脊线位于偏移圆柱面的交线处（圆柱面径向偏移后的圆柱面交线）。
     * 若两轴平行但不重合，偏移圆柱的交线为平行于轴的直线。
     */
    private Shell buildFilletToolParallelCylinders(Edge edge, CylindricalSurface cs1,
                                                    CylindricalSurface cs2, double r,
                                                    double r1, double r2) {
        double axisDist = cs1.axisOrigin.sub(cs2.axisOrigin)
                .sub(cs1.axisDirection.mul(cs1.axisDirection.dot(cs1.axisOrigin.sub(cs2.axisOrigin)))).length();

        Vec3 edgeMid = edge.start.point.midpoint(edge.end.point);
        double z0 = cs1.axisDirection.dot(edgeMid.sub(cs1.axisOrigin));
        double zLen = edge.start.point.distanceTo(edge.end.point) + r * 3;

        if (axisDist < 1e-7) {
            // 同轴圆柱：脊线在距轴 r1 处（即偏移后圆柱面的位置）
            // 脊线是半径为 r1 的圆 → 构建圆环工具
            Vec3 spineCenter = cs1.axisOrigin.add(cs1.axisDirection.mul(z0));
            PrimBuilder pb = new PrimBuilder(gf);
            return pb.solidTorus(r1, r, spineCenter);
        }

        // 平行但不同轴 → 偏移后两圆柱面交于平行于轴的直线
        // 找到偏移圆柱面的交线位置
        double d = axisDist;
        // 两个半径为 r1, r2，中心距为 d 的圆的交点（在垂直于轴的平面内）
        double cx = (d * d + r1 * r1 - r2 * r2) / (2 * d);
        double cySq = r1 * r1 - cx * cx;
        if (cySq < 0) return null; // 偏移圆柱不相交
        double cy = Math.sqrt(cySq);

        Vec3 radialDir = cs2.axisOrigin.sub(cs1.axisOrigin)
                .sub(cs1.axisDirection.mul(cs1.axisDirection.dot(cs2.axisOrigin.sub(cs1.axisOrigin)))).normalize();
        Vec3 perpDir = cs1.axisDirection.cross(radialDir).normalize();

        // 两条脊线（两个交点）
        Vec3 spineBase = cs1.axisOrigin.add(radialDir.mul(cx)).add(cs1.axisDirection.mul(z0));
        Vec3 spinePt1 = spineBase.add(perpDir.mul(cy));
        Vec3 spinePt2 = spineBase.sub(perpDir.mul(cy));

        // 选择更靠近边的脊线
        Vec3 spineOrigin = spinePt1.distanceTo(edgeMid) < spinePt2.distanceTo(edgeMid) ? spinePt1 : spinePt2;

        PrimBuilder pb = new PrimBuilder(gf);
        Shell cyl = pb.solidCylinder(r, zLen, 0);
        return alignCylinder(cyl, spineOrigin.sub(cs1.axisDirection.mul(zLen / 2)), cs1.axisDirection, zLen);
    }

    /**
     * 通用采样法：沿边采样，在每个采样点计算两面偏移 r 的交点（球心），
     * 构建小圆柱/球体近似圆角。
     */
    private Shell buildFilletToolSampled(Edge edge, Surface s1, Surface s2, double r) {
        List<Vec3> spinePts = new ArrayList<>();
        int N = 16;
        for (int i = 0; i <= N; i++) {
            double t = i / (double) N;
            Vec3 pt = Vec3.lerp(edge.start.point, edge.end.point, t);
            Vec3 n1 = surfaceNormalAt(s1, pt);
            Vec3 n2 = surfaceNormalAt(s2, pt);
            if (n1 == null || n2 == null) continue;
            Vec3 bisector = n1.add(n2).normalize();
            if (bisector.length() < 1e-9) continue;
            // 球心在角平分线方向上，距离 = r / cos(halfAngle)?
            // 简化：球心在两面偏移交线的方向
            double cosHalf = n1.dot(bisector);
            if (Math.abs(cosHalf) < 1e-9) continue;
            double dist = r / cosHalf;
            spinePts.add(pt.add(bisector.mul(dist)));
        }
        if (spinePts.size() < 2) return null;

        // 沿脊线串联小球体
        List<Shell> tools = new ArrayList<>();
        PrimBuilder pb = new PrimBuilder(gf);
        for (Vec3 sp : spinePts) {
            tools.add(pb.solidSphere(r, sp));
        }
        Shell result = tools.get(0);
        for (int i = 1; i < tools.size(); i++) {
            result = BooleanEngine.compute(result, tools.get(i), BooleanOp.UNION, gf);
        }
        return result;
    }

    /** 将原点处沿 +Z 构建的圆柱变换到指定轴位置。 */
    private Shell alignCylinder(Shell cyl, Vec3 newOrigin, Vec3 newDir, double height) {
        if (Math.abs(newDir.z) > 0.9999) {
            return transformShell(cyl, newOrigin, Vec3.UNIT_Z, 0);
        }
        Vec3 rotAxis = Vec3.UNIT_Z.cross(newDir).normalize();
        double angle = Math.acos(Vec3.UNIT_Z.dot(newDir));
        return transformShell(cyl, newOrigin, rotAxis, angle);
    }

    private Shell transformShell(Shell source, Vec3 t, Vec3 axis, double angle) {
        Shell copy = new Shell();
        Map<String, Vertex> vCache = new HashMap<>();

        for (Face face : source.getFaces()) {
            Face newFace = new Face(gf.nextFaceId(),
                    transformSurface(face.surface, t, axis, angle),
                    face.isSameSense());
            for (Loop loop : face.getLoops()) {
                Loop newLoop = new Loop(gf.nextLoopId(), loop.isOuter);
                for (CoEdge ce : loop.getCoEdges()) {
                    Vertex ns = transformV(ce.edge.start, t, axis, angle, vCache);
                    Vertex ne = transformV(ce.edge.end, t, axis, angle, vCache);
                    Curve nc = transformCrv(ce.edge.curve, t, axis, angle);
                    Edge newe = gf.edge(ns, ne, nc);
                    newLoop.addEdge(newe, ce.reversed);
                }
                newFace.addLoop(newLoop);
            }
            copy.addFace(newFace);
        }
        return copy;
    }

    private Vertex transformV(Vertex v, Vec3 t, Vec3 axis, double angle, Map<String, Vertex> cache) {
        Vec3 pt = v.point;
        if (angle != 0) pt = pt.rotate(axis, angle);
        pt = pt.add(t);
        final Vec3 p = pt;
        String key = String.format("V(%.7f,%.7f,%.7f)", p.x, p.y, p.z);
        return cache.computeIfAbsent(key, k -> gf.vertex(p));
    }

    private Curve transformCrv(Curve c, Vec3 t, Vec3 axis, double angle) {
        if (c instanceof LineCurve lc) {
            Vec3 s = lc.getStart(), e = lc.getEnd();
            if (angle != 0) { s = s.rotate(axis, angle); e = e.rotate(axis, angle); }
            return new LineCurve(s.add(t), e.add(t));
        } else if (c instanceof CircleCurve cc) {
            Vec3 cn = cc.center, n = cc.normal;
            if (angle != 0) { cn = cn.rotate(axis, angle); n = n.rotate(axis, angle); }
            return gf.circle(cn.add(t), cc.radius, n);
        }
        return c;
    }

    private Surface transformSurface(Surface s, Vec3 t, Vec3 axis, double angle) {
        if (s instanceof PlaneSurface ps) {
            Vec3 o = ps.origin, n = ps.normal;
            if (angle != 0) { o = o.rotate(axis, angle); n = n.rotate(axis, angle); }
            return gf.plane(o.add(t), n);
        } else if (s instanceof CylindricalSurface cs) {
            Vec3 o = cs.axisOrigin, d = cs.axisDirection;
            if (angle != 0) { o = o.rotate(axis, angle); d = d.rotate(axis, angle); }
            return gf.cylinder(o.add(t), d, cs.radius, cs.zMin, cs.zMax);
        }
        return s;
    }

    private Face findAdjacentFace(Shell shell, Edge edge, Face exclude) {
        for (Face face : shell.getFaces()) {
            if (face == exclude) continue;
            for (Loop loop : face.getLoops()) {
                for (CoEdge ce : loop.getCoEdges()) {
                    if (ce.edge == edge || edgeKey(ce.edge).equals(edgeKey(edge))) {
                        return face;
                    }
                }
            }
        }
        return null;
    }

    private String edgeKey(Edge e) {
        if (e.start == null || e.end == null || e.curve == null) return "";
        Vec3 s = e.start.point, d = e.end.point;
        return String.format("E(%.6f,%.6f,%.6f)-(%.6f,%.6f,%.6f)",
                s.x, s.y, s.z, d.x, d.y, d.z);
    }
}
