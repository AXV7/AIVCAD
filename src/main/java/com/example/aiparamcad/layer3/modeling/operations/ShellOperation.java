package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.analysis.Analysis;
import com.example.aiparamcad.layer3.modeling.booleans.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 抽壳操作：将实体掏空，形成等壁厚壳体。
 * 对每个面构建偏移切割体，通过布尔减法去除内部材料。
 */
public class ShellOperation {

    private final GeometryFactory gf;

    public ShellOperation(GeometryFactory gf) {
        this.gf = gf;
    }

    public Shell shell(Shell target, double thickness) {
        if (thickness <= 0) throw new IllegalArgumentException("Thickness must be positive");

        Analysis.BoundingBox bb = Analysis.getBoundingBox(target);
        double bx = bb.size().x, by = bb.size().y, bz = bb.size().z;
        if (bx <= 2 * thickness || by <= 2 * thickness || bz <= 2 * thickness) return target;

        List<Shell> cutters = new ArrayList<>();
        for (Face face : target.getFaces()) {
            Shell cutter = buildFaceCutter(face, target, thickness);
            if (cutter != null) cutters.add(cutter);
        }

        if (cutters.isEmpty()) return target;

        Shell allCutters = cutters.get(0);
        for (int i = 1; i < cutters.size(); i++) {
            allCutters = BooleanEngine.compute(allCutters, cutters.get(i), BooleanOp.UNION, gf);
        }

        return BooleanEngine.compute(target, allCutters, BooleanOp.SUBTRACT, gf);
    }

    private Shell buildFaceCutter(Face face, Shell target, double thickness) {
        Surface s = face.surface;
        if (s instanceof PlaneSurface ps) {
            return buildPlaneCutter(ps, face, target, thickness);
        } else if (s instanceof CylindricalSurface cs) {
            return buildCylinderCutter(cs, thickness);
        } else if (s instanceof ConicalSurface cs) {
            return buildConeCutter(cs, thickness);
        } else if (s instanceof SphereSurface ss) {
            return buildSphereCutter(ss, thickness);
        } else if (s instanceof ToroidalSurface ts) {
            return buildTorusCutter(ts, thickness);
        } else if (s instanceof ExtrudedSurface es) {
            return buildExtrudedCutter(es, thickness);
        }
        return null;
    }

    private Shell buildPlaneCutter(PlaneSurface ps, Face face, Shell target, double thickness) {
        Vec3 inward = face.isSameSense() ? ps.normal.mul(-1) : ps.normal;
        Vec3 offsetOrigin = ps.origin.add(inward.mul(thickness));

        Analysis.BoundingBox bb = Analysis.getBoundingBox(target);
        double margin = 10.0;
        double sx = bb.size().x + margin;
        double sy = bb.size().y + margin;
        double depth = Math.max(sx, Math.max(sy, bb.size().z + margin)) * 2;

        PrimBuilder pb = new PrimBuilder(gf);
        Shell slab = pb.box(sx, sy, depth);

        Shell aligned = alignToDirection(slab, inward);
        return TransformUtil.transformShell(aligned, offsetOrigin, Vec3.UNIT_Z, 0, gf);
    }

    private Shell buildCylinderCutter(CylindricalSurface cs, double thickness) {
        double newR = cs.radius - thickness;
        if (newR <= 0) return null;
        PrimBuilder pb = new PrimBuilder(gf);
        Shell cyl = pb.solidCylinder(newR, cs.zMax - cs.zMin, 0);
        Vec3 rotAxis = Vec3.UNIT_Z.cross(cs.axisDirection);
        double angle = Vec3.UNIT_Z.angleTo(cs.axisDirection);
        if (rotAxis.length() < 1e-9) rotAxis = Vec3.UNIT_X;
        else rotAxis = rotAxis.normalize();
        return TransformUtil.transformShell(cyl, cs.axisOrigin, rotAxis, angle, gf);
    }

    private Shell buildConeCutter(ConicalSurface cs, double thickness) {
        double br = cs.baseRadius - thickness;
        double tr = cs.topRadius - thickness;
        if (br <= 0 || tr <= 0) return null;
        PrimBuilder pb = new PrimBuilder(gf);
        Shell cone = pb.solidCone(br, tr, cs.height, 0);
        double angle = Vec3.UNIT_Z.angleTo(cs.axisDirection);
        Vec3 rotAxis = Vec3.UNIT_Z.cross(cs.axisDirection);
        if (rotAxis.length() < 1e-9) rotAxis = Vec3.UNIT_X;
        return TransformUtil.transformShell(cone, cs.axisOrigin, rotAxis.normalize(), angle, gf);
    }

    private Shell buildSphereCutter(SphereSurface ss, double thickness) {
        double newR = ss.radius - thickness;
        if (newR <= 0) return null;
        PrimBuilder pb = new PrimBuilder(gf);
        return pb.solidSphere(newR, ss.center);
    }

    private Shell buildTorusCutter(ToroidalSurface ts, double thickness) {
        double newMinor = ts.minorRadius - thickness;
        if (newMinor <= 0) return null;
        PrimBuilder pb = new PrimBuilder(gf);
        Shell torus = pb.solidTorus(ts.majorRadius, newMinor, Vec3.ZERO);
        double angle = Vec3.UNIT_Z.angleTo(ts.axisDirection);
        Vec3 rotAxis = Vec3.UNIT_Z.cross(ts.axisDirection);
        if (rotAxis.length() < 1e-9) rotAxis = Vec3.UNIT_X;
        return TransformUtil.transformShell(torus, ts.center, rotAxis.normalize(), angle, gf);
    }

    /** 拉伸面的抽壳：偏移 profile 构建内部实体 */
    private Shell buildExtrudedCutter(ExtrudedSurface es, double thickness) {
        // 对拉伸面采样构建包围盒，然后偏移构建切割体
        // 简单策略：在拉伸面上采样点，构建一个略小于拉伸体的包围盒切割体
        int nU = 16, nV = 4;
        double uMin = es.getUMin(), uMax = es.getUMax();
        double vMin = es.getVMin(), vMax = es.getVMax();
        double du = (uMax - uMin) / nU;
        double dv = (vMax - vMin) / nV;

        Vec3 min = new Vec3(Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE);
        Vec3 max = new Vec3(-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE);
        for (int i = 0; i <= nU; i++) {
            double u = uMin + i * du;
            for (int j = 0; j <= nV; j++) {
                double v = vMin + j * dv;
                Vec3 pt = es.pointAt(u, v);
                Vec3 inward = es.normalAt(u, v).mul(-thickness);
                Vec3 innerPt = pt.add(inward);
                min = new Vec3(Math.min(min.x, innerPt.x), Math.min(min.y, innerPt.y), Math.min(min.z, innerPt.z));
                max = new Vec3(Math.max(max.x, innerPt.x), Math.max(max.y, innerPt.y), Math.max(max.z, innerPt.z));
            }
        }

        PrimBuilder pb = new PrimBuilder(gf);
        Vec3 size = max.sub(min);
        Shell box = pb.box(Math.max(size.x, thickness), Math.max(size.y, thickness), Math.max(size.z, thickness));
        Vec3 center = min.add(max).mul(0.5);
        return TransformUtil.transformShell(box, center, Vec3.UNIT_Z, 0, gf);
    }

    private Shell alignToDirection(Shell shell, Vec3 dir) {
        if (Math.abs(dir.dot(Vec3.UNIT_Z) - 1.0) < 1e-9) return shell;
        Vec3 rotAxis = Vec3.UNIT_Z.cross(dir);
        if (rotAxis.length() < 1e-9) rotAxis = Vec3.UNIT_X;
        rotAxis = rotAxis.normalize();
        double angle = Math.acos(Vec3.UNIT_Z.dot(dir.normalize()));
        return TransformUtil.transformShell(shell, Vec3.ZERO, rotAxis, angle, gf);
    }
}
