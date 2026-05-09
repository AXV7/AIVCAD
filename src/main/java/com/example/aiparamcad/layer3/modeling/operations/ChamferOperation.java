package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.analysis.Analysis;
import com.example.aiparamcad.layer3.modeling.booleans.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 倒角操作：沿边创建斜面。
 * 通过对每个平面构建偏移切割体，与原实体求交得到倒角效果。
 */
public class ChamferOperation {

    private final GeometryFactory gf;

    public ChamferOperation(GeometryFactory gf) {
        this.gf = gf;
    }

    public Shell chamfer(Shell target, double distance) {
        if (distance <= 0) throw new IllegalArgumentException("Chamfer distance must be positive");

        Analysis.BoundingBox bb = Analysis.getBoundingBox(target);
        if (bb.size().x <= 4 * distance || bb.size().y <= 4 * distance || bb.size().z <= 4 * distance)
            return target;

        List<Shell> cutters = new ArrayList<>();
        PrimBuilder pb = new PrimBuilder(gf);

        for (Face face : target.getFaces()) {
            Shell cutter = buildChamferCutter(face, target, distance, bb, pb);
            if (cutter != null) cutters.add(cutter);
        }

        if (cutters.isEmpty()) return target;
        Shell allCutters = cutters.get(0);
        for (int i = 1; i < cutters.size(); i++)
            allCutters = BooleanEngine.compute(allCutters, cutters.get(i), BooleanOp.UNION, gf);

        return BooleanEngine.compute(target, allCutters, BooleanOp.INTERSECT, gf);
    }

    private Shell buildChamferCutter(Face face, Shell target, double d,
                                      Analysis.BoundingBox bb, PrimBuilder pb) {
        Surface s = face.surface;
        if (s instanceof PlaneSurface ps) {
            Vec3 inward = face.isSameSense() ? ps.normal.mul(-1) : ps.normal;
            Vec3 offsetO = ps.origin.add(inward.mul(d));
            double margin = 5.0;
            double sx = bb.size().x + margin, sy = bb.size().y + margin;
            double depth = Math.max(sx, Math.max(sy, bb.size().z + margin)) * 3;
            Shell slab = pb.box(sx, sy, depth);
            Shell aligned = alignToDirection(slab, inward);
            return TransformUtil.transformShell(aligned, offsetO, Vec3.UNIT_Z, 0, gf);
        } else if (s instanceof CylindricalSurface cs) {
            double newR = cs.radius - d;
            if (newR <= 0) return null;
            Shell cyl = pb.solidCylinder(newR, cs.zMax - cs.zMin, 0);
            Vec3 rotAxis = Vec3.UNIT_Z.cross(cs.axisDirection);
            double angle = Vec3.UNIT_Z.angleTo(cs.axisDirection);
            if (rotAxis.length() < 1e-9) rotAxis = Vec3.UNIT_X;
            else rotAxis = rotAxis.normalize();
            return TransformUtil.transformShell(cyl, cs.axisOrigin, rotAxis, angle, gf);
        } else if (s instanceof ConicalSurface cs) {
            double br = cs.baseRadius - d;
            double tr = cs.topRadius - d;
            if (br <= 0 || tr <= 0) return null;
            Shell cone = pb.solidCone(br, tr, cs.height, 0);
            Vec3 rotAxis = Vec3.UNIT_Z.cross(cs.axisDirection);
            double angle = Vec3.UNIT_Z.angleTo(cs.axisDirection);
            if (rotAxis.length() < 1e-9) rotAxis = Vec3.UNIT_X;
            else rotAxis = rotAxis.normalize();
            return TransformUtil.transformShell(cone, cs.axisOrigin, rotAxis, angle, gf);
        } else if (s instanceof SphereSurface ss) {
            double newR = ss.radius - d;
            if (newR <= 0) return null;
            return pb.solidSphere(newR, ss.center);
        } else if (s instanceof ToroidalSurface ts) {
            double newMinor = ts.minorRadius - d;
            if (newMinor <= 0) return null;
            return pb.solidTorus(ts.majorRadius, newMinor, ts.center);
        } else {
            // 挤出曲面/NURBS 等: 用包围盒近似构建偏移切割体
            return buildChamferCutterGeneric(face, target, d, bb, pb);
        }
    }

    /**
     * 通用倒角切割体：对面采样，沿内法向偏移距离 d，
     * 用包围盒构建近似切割体。
     */
    private Shell buildChamferCutterGeneric(Face face, Shell target, double d,
                                            Analysis.BoundingBox bb, PrimBuilder pb) {
        Vec3 center = face.surface.pointAt(
                (face.surface.getUMin() + face.surface.getUMax()) / 2,
                (face.surface.getVMin() + face.surface.getVMax()) / 2);
        Vec3 normal = face.surface.normalAt(
                (face.surface.getUMin() + face.surface.getUMax()) / 2,
                (face.surface.getVMin() + face.surface.getVMax()) / 2);
        Vec3 inward = face.isSameSense() ? normal.mul(-1) : normal;
        Vec3 offsetO = center.add(inward.mul(d));
        double margin = 5.0;
        double sx = bb.size().x + margin, sy = bb.size().y + margin;
        double depth = Math.max(sx, Math.max(sy, bb.size().z + margin)) * 3;
        Shell slab = pb.box(sx, sy, depth);
        Shell aligned = alignToDirection(slab, inward);
        return TransformUtil.transformShell(aligned, offsetO, Vec3.UNIT_Z, 0, gf);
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
