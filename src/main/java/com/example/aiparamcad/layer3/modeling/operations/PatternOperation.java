package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.booleans.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 阵列操作：矩形阵列和圆形阵列。
 */
public class PatternOperation {

    private final GeometryFactory gf;

    public PatternOperation(GeometryFactory gf) {
        this.gf = gf;
    }

    /**
     * 矩形阵列。
     */
    public Shell rectangular(Shell source, Vec3 dir1, int count1,
                              Vec3 dir2, int count2) {
        if (count1 < 1 || count2 < 1) return source;
        Shell result = source;
        for (int i = 0; i < count1; i++) {
            for (int j = 0; j < count2; j++) {
                if (i == 0 && j == 0) continue;
                Vec3 offset = dir1.mul(i).add(dir2.mul(j));
                Shell copy = transformShell(source, offset, Vec3.UNIT_Z, 0, null);
                final Shell r = result;
                final Shell c = copy;
                result = BooleanEngine.compute(r, c, BooleanOp.UNION, gf);
            }
        }
        return result;
    }

    /**
     * 圆形阵列：绕轴旋转复制。
     * @param source 源实体
     * @param axisOrigin 旋转轴上一点
     * @param axisDir 旋转轴方向
     * @param count 总个数（含源）
     * @param totalAngle 总旋转角度（弧度）
     * @return 合并后的实体
     */
    public Shell circular(Shell source, Vec3 axisOrigin, Vec3 axisDir,
                           int count, double totalAngle) {
        if (count < 2) return source;
        Shell result = source;
        double angleStep = totalAngle / count;
        Vec3 axis = axisDir.normalize();

        for (int i = 1; i < count; i++) {
            double angle = i * angleStep;
            Shell copy = transformShell(source, Vec3.ZERO, axis, angle, axisOrigin);
            final Shell r = result;
            final Shell c = copy;
            result = BooleanEngine.compute(r, c, BooleanOp.UNION, gf);
        }
        return result;
    }

    /**
     * 刚性变换 Shell。
     * @param translation 平移向量
     * @param axisDir 旋转轴方向
     * @param angle 旋转角度 (0 = 不旋转)
     * @param rotCenter 旋转中心 (null = 世界原点)
     */
    private Shell transformShell(Shell source, Vec3 translation, Vec3 axisDir,
                                  double angle, Vec3 rotCenter) {
        Shell copy = new Shell();
        Map<String, Vertex> vertexMap = new HashMap<>();
        Map<String, Curve> curveMap = new HashMap<>();
        Map<String, Surface> surfaceMap = new HashMap<>();

        for (Face face : source.getFaces()) {
            Surface newSurf = transformSurface(face.surface, translation, axisDir, angle, rotCenter, surfaceMap);
            Face newFace = new Face(gf.nextFaceId(), newSurf, face.isSameSense());

            for (Loop loop : face.getLoops()) {
                Loop newLoop = new Loop(gf.nextLoopId(), loop.isOuter);
                for (CoEdge ce : loop.getCoEdges()) {
                    Vertex newStart = transformVertex(ce.edge.start, translation, axisDir, angle, rotCenter, vertexMap);
                    Vertex newEnd = transformVertex(ce.edge.end, translation, axisDir, angle, rotCenter, vertexMap);
                    Curve newCurve = transformCurve(ce.edge.curve, translation, axisDir, angle, rotCenter, curveMap);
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
                                    Vec3 rotCenter, Map<String, Vertex> cache) {
        Vec3 pt = v.point;
        if (angle != 0) {
            if (rotCenter != null) {
                pt = pt.sub(rotCenter).rotate(axis, angle).add(rotCenter);
            } else {
                pt = pt.rotate(axis, angle);
            }
        }
        pt = pt.add(t);
        final Vec3 p = pt;
        String key = String.format("V(%.7f,%.7f,%.7f)", p.x, p.y, p.z);
        return cache.computeIfAbsent(key, k -> gf.vertex(p));
    }

    private Curve transformCurve(Curve c, Vec3 t, Vec3 axis, double angle,
                                  Vec3 rotCenter, Map<String, Curve> cache) {
        if (c instanceof LineCurve lc) {
            Vec3 s = lc.getStart(), e = lc.getEnd();
            if (angle != 0) {
                if (rotCenter != null) {
                    s = s.sub(rotCenter).rotate(axis, angle).add(rotCenter);
                    e = e.sub(rotCenter).rotate(axis, angle).add(rotCenter);
                } else {
                    s = s.rotate(axis, angle);
                    e = e.rotate(axis, angle);
                }
            }
            s = s.add(t); e = e.add(t);
            final Vec3 ss = s, ee = e;
            String key = String.format("LINE(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                    ss.x, ss.y, ss.z, ee.x, ee.y, ee.z);
            return cache.computeIfAbsent(key, k -> new LineCurve(ss, ee));
        } else if (c instanceof CircleCurve cc) {
            Vec3 center = cc.center;
            Vec3 normal = cc.normal;
            if (angle != 0) {
                if (rotCenter != null) {
                    center = center.sub(rotCenter).rotate(axis, angle).add(rotCenter);
                } else {
                    center = center.rotate(axis, angle);
                }
                normal = normal.rotate(axis, angle);
            }
            center = center.add(t);
            return gf.circle(center, cc.radius, normal);
        }
        return c;
    }

    private Surface transformSurface(Surface s, Vec3 t, Vec3 axis, double angle,
                                      Vec3 rotCenter, Map<String, Surface> cache) {
        if (s instanceof PlaneSurface ps) {
            Vec3 origin = ps.origin, normal = ps.normal;
            if (angle != 0) {
                if (rotCenter != null) {
                    origin = origin.sub(rotCenter).rotate(axis, angle).add(rotCenter);
                } else {
                    origin = origin.rotate(axis, angle);
                }
                normal = normal.rotate(axis, angle);
            }
            origin = origin.add(t);
            return gf.plane(origin, normal);
        } else if (s instanceof CylindricalSurface cs) {
            Vec3 origin = cs.axisOrigin, dir = cs.axisDirection;
            if (angle != 0) {
                if (rotCenter != null) {
                    origin = origin.sub(rotCenter).rotate(axis, angle).add(rotCenter);
                } else {
                    origin = origin.rotate(axis, angle);
                }
                dir = dir.rotate(axis, angle);
            }
            origin = origin.add(t);
            return gf.cylinder(origin, dir, cs.radius, cs.zMin, cs.zMax);
        } else if (s instanceof ConicalSurface cs) {
            Vec3 origin = cs.axisOrigin, dir = cs.axisDirection;
            if (angle != 0) {
                if (rotCenter != null) {
                    origin = origin.sub(rotCenter).rotate(axis, angle).add(rotCenter);
                } else {
                    origin = origin.rotate(axis, angle);
                }
                dir = dir.rotate(axis, angle);
            }
            origin = origin.add(t);
            return gf.cone(origin, dir, cs.baseRadius, cs.topRadius, cs.height);
        }
        return s;
    }
}
