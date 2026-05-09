package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.booleans.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 孔操作：通过布尔减法在实体上创建孔。
 * 支持通孔、盲孔、沉头孔、埋头孔。
 */
public class HoleOperation {

    private final GeometryFactory gf;

    public HoleOperation(GeometryFactory gf) {
        this.gf = gf;
    }

    public enum HoleType { THROUGH, BLIND, COUNTERBORE, COUNTERSINK }

    public Shell createHole(Shell target, Vec3 center, Vec3 direction,
                            double diameter, double depth, HoleType type) {
        double radius = diameter / 2.0;
        Vec3 dir = direction.normalize();

        PrimBuilder pb = new PrimBuilder(gf);
        Shell tool;

        switch (type) {
            case THROUGH: {
                double longDepth = estimateThroughDepth(target, center, dir);
                tool = pb.solidCylinder(radius, longDepth, 0);
                tool = translateTool(tool, center, dir);
                break;
            }
            case BLIND: {
                tool = pb.solidCylinder(radius, depth, 0);
                tool = translateTool(tool, center, dir);
                break;
            }
            case COUNTERBORE: {
                double cbRadius = radius * 1.6;
                double cbDepth = depth * 0.3;
                Shell cbPart = pb.solidCylinder(cbRadius, cbDepth, 0);
                Shell holePart = pb.solidCylinder(radius, depth, 0);
                tool = BooleanEngine.compute(cbPart, holePart, BooleanOp.UNION, gf);
                tool = translateTool(tool, center, dir);
                break;
            }
            case COUNTERSINK: {
                double csTopRadius = radius * 1.6;
                double csDepth = radius * 1.2;
                Shell csPart = pb.solidCone(csTopRadius, 0, csDepth, 0);
                Shell holePart = pb.solidCylinder(radius, depth, 0);
                tool = BooleanEngine.compute(csPart, holePart, BooleanOp.UNION, gf);
                tool = translateTool(tool, center, dir);
                break;
            }
            default:
                throw new IllegalArgumentException("Unknown hole type: " + type);
        }

        return BooleanEngine.compute(target, tool, BooleanOp.SUBTRACT, gf);
    }

    private double estimateThroughDepth(Shell target, Vec3 center, Vec3 dir) {
        double maxDist = 0;
        for (Face face : target.getFaces()) {
            for (Loop loop : face.getLoops()) {
                for (CoEdge ce : loop.getCoEdges()) {
                    double d = Math.abs(ce.edge.start.point.sub(center).dot(dir));
                    if (d > maxDist) maxDist = d;
                    d = Math.abs(ce.edge.end.point.sub(center).dot(dir));
                    if (d > maxDist) maxDist = d;
                }
            }
        }
        return Math.max(maxDist * 2.5, 100);
    }

    /**
     * 将工具体从原点（沿 +Z 构建）变换到目标位置和方向。
     * 先旋转使 Z 对齐 direction，再平移到 center。
     */
    private Shell translateTool(Shell tool, Vec3 center, Vec3 dir) {
        Vec3 d = dir.normalize();
        if (Math.abs(d.z) > 0.9999) {
            // 方向平行于 Z，只需平移
            return transformShell(tool, center, Vec3.UNIT_Z, 0);
        }
        // 方向不平行于 Z：绕 Z×d 旋转 arccos(Z·d)
        Vec3 rotAxis = Vec3.UNIT_Z.cross(d).normalize();
        double angle = Math.acos(Vec3.UNIT_Z.dot(d));
        return transformShell(tool, center, rotAxis, angle);
    }

    private Shell transformShell(Shell source, Vec3 translation, Vec3 axisDir, double angle) {
        Shell copy = new Shell();
        Map<String, Vertex> vertexMap = new HashMap<>();
        Map<String, Curve> curveMap = new HashMap<>();
        Map<String, Surface> surfaceMap = new HashMap<>();

        for (Face face : source.getFaces()) {
            Surface newSurf = transformSurface(face.surface, translation, axisDir, angle, surfaceMap);
            Face newFace = new Face(gf.nextFaceId(), newSurf, face.isSameSense());

            for (Loop loop : face.getLoops()) {
                Loop newLoop = new Loop(gf.nextLoopId(), loop.isOuter);
                for (CoEdge ce : loop.getCoEdges()) {
                    Vertex newStart = transformVertex(ce.edge.start, translation, axisDir, angle, vertexMap);
                    Vertex newEnd = transformVertex(ce.edge.end, translation, axisDir, angle, vertexMap);
                    Curve newCurve = transformCurve(ce.edge.curve, translation, axisDir, angle, curveMap);
                    Edge newEdge = gf.edge(newStart, newEnd, newCurve);
                    newLoop.addEdge(newEdge, ce.reversed);
                }
                newFace.addLoop(newLoop);
            }
            copy.addFace(newFace);
        }
        return copy;
    }

    private Vertex transformVertex(Vertex v, Vec3 t, Vec3 axis, double angle,
                                    Map<String, Vertex> cache) {
        Vec3 pt = v.point;
        if (angle != 0) pt = pt.rotate(axis, angle);
        pt = pt.add(t);
        final Vec3 p = pt;
        String key = String.format("V(%.7f,%.7f,%.7f)", p.x, p.y, p.z);
        return cache.computeIfAbsent(key, k -> gf.vertex(p));
    }

    private Curve transformCurve(Curve c, Vec3 t, Vec3 axis, double angle,
                                  Map<String, Curve> cache) {
        if (c instanceof LineCurve lc) {
            Vec3 s = lc.getStart();
            Vec3 e = lc.getEnd();
            if (angle != 0) { s = s.rotate(axis, angle); e = e.rotate(axis, angle); }
            s = s.add(t); e = e.add(t);
            return new LineCurve(s, e);
        } else if (c instanceof CircleCurve cc) {
            Vec3 center = cc.center;
            Vec3 normal = cc.normal;
            if (angle != 0) { center = center.rotate(axis, angle); normal = normal.rotate(axis, angle); }
            center = center.add(t);
            return gf.circle(center, cc.radius, normal);
        }
        return c;
    }

    private Surface transformSurface(Surface s, Vec3 t, Vec3 axis, double angle,
                                      Map<String, Surface> cache) {
        if (s instanceof PlaneSurface ps) {
            Vec3 origin = ps.origin;
            Vec3 normal = ps.normal;
            if (angle != 0) { origin = origin.rotate(axis, angle); normal = normal.rotate(axis, angle); }
            origin = origin.add(t);
            return gf.plane(origin, normal);
        } else if (s instanceof CylindricalSurface cs) {
            Vec3 origin = cs.axisOrigin;
            Vec3 dir = cs.axisDirection;
            if (angle != 0) { origin = origin.rotate(axis, angle); dir = dir.rotate(axis, angle); }
            origin = origin.add(t);
            return gf.cylinder(origin, dir, cs.radius, cs.zMin, cs.zMax);
        } else if (s instanceof ConicalSurface cs) {
            Vec3 origin = cs.axisOrigin;
            Vec3 dir = cs.axisDirection;
            if (angle != 0) { origin = origin.rotate(axis, angle); dir = dir.rotate(axis, angle); }
            origin = origin.add(t);
            return gf.cone(origin, dir, cs.baseRadius, cs.topRadius, cs.height);
        }
        return s;
    }
}
