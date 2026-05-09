package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 几何变换工具：平移、旋转 Shell/Face/Surface/Curve。
 */
public final class TransformUtil {

    private TransformUtil() {}

    public static Shell transformShell(Shell source, Vec3 t, Vec3 axis, double angle, GeometryFactory gf) {
        Shell copy = new Shell();
        Map<String, Vertex> vCache = new HashMap<>();

        for (Face face : source.getFaces()) {
            Face newFace = new Face(gf.nextFaceId(),
                    transformSurface(face.surface, t, axis, angle, gf),
                    face.isSameSense());
            for (Loop loop : face.getLoops()) {
                Loop newLoop = new Loop(gf.nextLoopId(), loop.isOuter);
                for (CoEdge ce : loop.getCoEdges()) {
                    Vertex ns = transformV(ce.edge.start, t, axis, angle, vCache, gf);
                    Vertex ne = transformV(ce.edge.end, t, axis, angle, vCache, gf);
                    Edge newe = gf.edge(ns, ne, transformCrv(ce.edge.curve, t, axis, angle, gf));
                    newLoop.addEdge(newe, ce.reversed);
                }
                newFace.addLoop(newLoop);
            }
            copy.addFace(newFace);
        }
        return copy;
    }

    private static Vertex transformV(Vertex v, Vec3 t, Vec3 axis, double angle,
                                      Map<String, Vertex> cache, GeometryFactory gf) {
        Vec3 pt = v.point;
        if (angle != 0) pt = pt.rotate(axis, angle);
        pt = pt.add(t);
        final Vec3 finalPt = pt;
        String key = String.format("V(%.7f,%.7f,%.7f)", finalPt.x, finalPt.y, finalPt.z);
        return cache.computeIfAbsent(key, k -> gf.vertex(finalPt));
    }

    private static Curve transformCrv(Curve c, Vec3 t, Vec3 axis, double angle, GeometryFactory gf) {
        if (c instanceof LineCurve lc) {
            Vec3 s = lc.getStart(), e = lc.getEnd();
            if (angle != 0) { s = s.rotate(axis, angle); e = e.rotate(axis, angle); }
            return gf.line(s.add(t), e.add(t));
        } else if (c instanceof CircleCurve cc) {
            Vec3 cn = cc.center, n = cc.normal;
            if (angle != 0) { cn = cn.rotate(axis, angle); n = n.rotate(axis, angle); }
            return gf.circle(cn.add(t), cc.radius, n);
        }
        return c;
    }

    public static Surface transformSurface(Surface s, Vec3 t, Vec3 axis, double angle, GeometryFactory gf) {
        if (s instanceof PlaneSurface ps) {
            Vec3 o = ps.origin, n = ps.normal;
            if (angle != 0) { o = o.rotate(axis, angle); n = n.rotate(axis, angle); }
            return gf.plane(o.add(t), n);
        } else if (s instanceof CylindricalSurface cs) {
            Vec3 o = cs.axisOrigin, d = cs.axisDirection;
            if (angle != 0) { o = o.rotate(axis, angle); d = d.rotate(axis, angle); }
            return gf.cylinder(o.add(t), d, cs.radius, cs.zMin, cs.zMax);
        } else if (s instanceof ConicalSurface cs) {
            Vec3 o = cs.axisOrigin, d = cs.axisDirection;
            if (angle != 0) { o = o.rotate(axis, angle); d = d.rotate(axis, angle); }
            return gf.cone(o.add(t), d, cs.baseRadius, cs.topRadius, cs.height);
        } else if (s instanceof SphereSurface ss) {
            Vec3 c = ss.center;
            if (angle != 0) { c = c.rotate(axis, angle); }
            return gf.sphere(c.add(t), ss.radius);
        } else if (s instanceof ToroidalSurface ts) {
            Vec3 c = ts.center, d = ts.axisDirection;
            if (angle != 0) { c = c.rotate(axis, angle); d = d.rotate(axis, angle); }
            return gf.torus(c.add(t), d, ts.majorRadius, ts.minorRadius);
        } else if (s instanceof ExtrudedSurface es) {
            Curve profile = transformCrv(es.profile, t, axis, angle, gf);
            Vec3 d = es.extrusionDir;
            if (angle != 0) { d = d.rotate(axis, angle); }
            return gf.extrudedSurface(profile, d, es.vMin, es.vMax);
        } else if (s instanceof NURBSSurface ns) {
            Vec3[][] cp = new Vec3[ns.controlPoints.length][ns.controlPoints[0].length];
            for (int i = 0; i < ns.controlPoints.length; i++) {
                for (int j = 0; j < ns.controlPoints[0].length; j++) {
                    Vec3 p = ns.controlPoints[i][j];
                    if (angle != 0) p = p.rotate(axis, angle);
                    cp[i][j] = p.add(t);
                }
            }
            double[][] w = ns.weights != null ? cloneWeights(ns.weights) : null;
            return new NURBSSurface(ns.degU, ns.degV, cp, w,
                    ns.knotsU.clone(), ns.knotsV.clone());
        }
        return s;
    }

    private static double[][] cloneWeights(double[][] w) {
        double[][] copy = new double[w.length][];
        for (int i = 0; i < w.length; i++) copy[i] = w[i].clone();
        return copy;
    }
}
