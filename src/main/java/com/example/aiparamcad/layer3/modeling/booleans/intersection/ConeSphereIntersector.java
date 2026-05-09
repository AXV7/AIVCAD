package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 圆锥-球面求交器。
 * 参数化角度θ，对每个θ解关于z的二次方程得到交点。
 * 圆锥半径 r(z) = baseR + k*z，其中 k = (topR - baseR)/height。
 */
public class ConeSphereIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int SAMPLES = 128;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        ConicalSurface cone;
        SphereSurface sphere;

        if (faceA.surface instanceof ConicalSurface && faceB.surface instanceof SphereSurface) {
            cone = (ConicalSurface) faceA.surface;
            sphere = (SphereSurface) faceB.surface;
        } else if (faceA.surface instanceof SphereSurface && faceB.surface instanceof ConicalSurface) {
            sphere = (SphereSurface) faceA.surface;
            cone = (ConicalSurface) faceB.surface;
        } else {
            return Collections.emptyList();
        }

        // 球心在圆锥局部坐标中的位置
        Vec3 ref = (Math.abs(cone.axisDirection.z) < 0.9) ? Vec3.UNIT_Z : Vec3.UNIT_X;
        Vec3 uDir = cone.axisDirection.cross(ref).normalize();
        Vec3 vDir = cone.axisDirection.cross(uDir).normalize();

        Vec3 relCenter = sphere.center.sub(cone.axisOrigin);
        double cx = relCenter.dot(uDir);
        double cy = relCenter.dot(vDir);
        double cz = relCenter.dot(cone.axisDirection);
        double C2 = cx * cx + cy * cy + cz * cz;
        double R2 = sphere.radius * sphere.radius;

        double baseR = cone.baseRadius;
        double topR = cone.topRadius;
        double hCone = cone.height;
        double k = (topR - baseR) / hCone; // dr/dz

        // 对于每个 θ，求解二次方程 A*z² + B*z + C = 0
        // A = 1 + k²
        // B = 2*(baseR*k - k*p - cz)  其中 p = cosθ*cx + sinθ*cy
        // C = baseR² - 2*baseR*p + C² - R²
        double A = 1.0 + k * k;

        List<List<Vec3>> branches = new ArrayList<>();
        List<Vec3> branchUpper = null;
        List<Vec3> branchLower = null;

        for (int i = 0; i <= SAMPLES; i++) {
            double theta = 2.0 * Math.PI * i / SAMPLES;
            double cos = Math.cos(theta);
            double sin = Math.sin(theta);
            double p = cos * cx + sin * cy;

            double B = 2.0 * (baseR * k - k * p - cz);
            double C = baseR * baseR - 2.0 * baseR * p + C2 - R2;

            double disc = B * B - 4.0 * A * C;

            if (disc < -EPS) {
                finishBranch(branchUpper, branches);
                finishBranch(branchLower, branches);
                branchUpper = null;
                branchLower = null;
                continue;
            }

            double sqrtDisc = Math.sqrt(Math.max(0, disc));
            double z1 = (-B + sqrtDisc) / (2.0 * A);
            double z2 = (-B - sqrtDisc) / (2.0 * A);

            // 上分支 (z1 > z2 通常)
            if (z1 >= cone.getVMin() - EPS && z1 <= cone.getVMax() + EPS) {
                Vec3 pt = pointOnCone(theta, z1, cone, uDir, vDir);
                if (branchUpper == null) branchUpper = new ArrayList<>();
                branchUpper.add(pt);
            } else {
                finishBranch(branchUpper, branches);
                branchUpper = null;
            }

            if (z2 >= cone.getVMin() - EPS && z2 <= cone.getVMax() + EPS) {
                Vec3 pt = pointOnCone(theta, z2, cone, uDir, vDir);
                if (branchLower == null) branchLower = new ArrayList<>();
                branchLower.add(pt);
            } else {
                finishBranch(branchLower, branches);
                branchLower = null;
            }
        }

        finishBranch(branchUpper, branches);
        finishBranch(branchLower, branches);

        return buildResult(branches, cone, sphere, uDir, vDir);
    }

    private Vec3 pointOnCone(double theta, double z, ConicalSurface cone,
                              Vec3 uDir, Vec3 vDir) {
        double r = cone.getRadiusAt(z);
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        return cone.axisOrigin
                .add(uDir.mul(r * cos))
                .add(vDir.mul(r * sin))
                .add(cone.axisDirection.mul(z));
    }

    private void finishBranch(List<Vec3> branch, List<List<Vec3>> branches) {
        if (branch != null && branch.size() >= 2) {
            branches.add(branch);
        }
    }

    private List<IntersectionCurve> buildResult(List<List<Vec3>> branches,
                                                  ConicalSurface cone, SphereSurface sphere,
                                                  Vec3 uDir, Vec3 vDir) {
        List<IntersectionCurve> result = new ArrayList<>();
        for (List<Vec3> branch : branches) {
            if (branch.size() < 2) continue;
            List<double[]> uvCone = new ArrayList<>();
            List<double[]> uvSph = new ArrayList<>();
            for (Vec3 p : branch) {
                double[] c = cone.toParams(p);
                double[] s = sphere.toParams(p);
                uvCone.add(new double[]{c[0], c[1]});
                uvSph.add(new double[]{s[0], s[1]});
            }
            result.add(new IntersectionCurve(branch, new Pcurve2D(uvCone), new Pcurve2D(uvSph), null, null, null));
        }
        return result;
    }
}
