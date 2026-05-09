package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 圆柱-球面求交器。
 * 角度参数化：在圆柱的每个 θ 处求解球面方程得到 z。
 * 交线是圆柱面上的一条或两条闭合曲线。
 */
public class CylinderSphereIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int SAMPLES = 128;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        CylindricalSurface cyl;
        SphereSurface sphere;

        if (faceA.surface instanceof CylindricalSurface && faceB.surface instanceof SphereSurface) {
            cyl = (CylindricalSurface) faceA.surface;
            sphere = (SphereSurface) faceB.surface;
        } else if (faceA.surface instanceof SphereSurface && faceB.surface instanceof CylindricalSurface) {
            sphere = (SphereSurface) faceA.surface;
            cyl = (CylindricalSurface) faceB.surface;
        } else {
            return Collections.emptyList();
        }

        // 球心在圆柱局部坐标系中的位置
        Vec3 relCenter = sphere.center.sub(cyl.axisOrigin);
        double cx = relCenter.dot(cyl.uDir);
        double cy = relCenter.dot(cyl.vDir);
        double cz = relCenter.dot(cyl.axisDirection);
        double R2 = sphere.radius * sphere.radius;

        // 上下两个分支分别追踪
        List<Vec3> branchUpper = null;
        List<Vec3> branchLower = null;
        List<List<Vec3>> branches = new ArrayList<>();

        for (int i = 0; i <= SAMPLES; i++) {
            double theta = 2.0 * Math.PI * i / SAMPLES;
            double cos = Math.cos(theta);
            double sin = Math.sin(theta);

            double px = cyl.radius * cos;
            double py = cyl.radius * sin;
            double dx = px - cx;
            double dy = py - cy;
            double horizDistSq = dx * dx + dy * dy;

            if (horizDistSq > R2 + EPS) {
                // 该角度无交点，刷新所有分支
                flushBranch(branchUpper, branches); branchUpper = null;
                flushBranch(branchLower, branches); branchLower = null;
                continue;
            }

            double dz = Math.sqrt(Math.max(0, R2 - horizDistSq));
            double zUpper = cz + dz;
            double zLower = cz - dz;

            // 上分支
            if (zUpper >= cyl.zMin - EPS && zUpper <= cyl.zMax + EPS) {
                Vec3 pt = cylPoint(theta, zUpper, cyl);
                if (branchUpper == null) branchUpper = new ArrayList<>();
                branchUpper.add(pt);
            } else {
                flushBranch(branchUpper, branches); branchUpper = null;
            }

            // 下分支
            if (zLower >= cyl.zMin - EPS && zLower <= cyl.zMax + EPS) {
                Vec3 pt = cylPoint(theta, zLower, cyl);
                if (branchLower == null) branchLower = new ArrayList<>();
                branchLower.add(pt);
            } else {
                flushBranch(branchLower, branches); branchLower = null;
            }
        }

        // 收尾：θ=2π 回到起点，闭合分支
        flushBranch(branchUpper, branches);
        flushBranch(branchLower, branches);

        return buildResult(branches, cyl, sphere);
    }

    private Vec3 cylPoint(double theta, double z, CylindricalSurface cyl) {
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        return cyl.axisOrigin
                .add(cyl.uDir.mul(cyl.radius * cos))
                .add(cyl.vDir.mul(cyl.radius * sin))
                .add(cyl.axisDirection.mul(z));
    }

    private void flushBranch(List<Vec3> branch, List<List<Vec3>> branches) {
        if (branch != null && branch.size() >= 2) {
            branches.add(new ArrayList<>(branch));
        }
    }

    private List<IntersectionCurve> buildResult(List<List<Vec3>> branches,
                                                  CylindricalSurface cyl, SphereSurface sphere) {
        List<IntersectionCurve> result = new ArrayList<>();
        for (List<Vec3> branch : branches) {
            if (branch.size() < 2) continue;
            List<double[]> uvCyl = new ArrayList<>();
            List<double[]> uvSph = new ArrayList<>();
            for (Vec3 p : branch) {
                double[] c = cyl.toParams(p);
                double[] s = sphere.toParams(p);
                uvCyl.add(new double[]{c[0], c[1]});
                uvSph.add(new double[]{s[0], s[1]});
            }
            result.add(new IntersectionCurve(branch, new Pcurve2D(uvCyl), new Pcurve2D(uvSph), null, null, null));
        }
        return result;
    }
}
