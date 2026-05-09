package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 平面-圆环面求交器。
 * 对每个大圆角度 theta 采样，解析求解小圆角度 phi 使其落在平面上。
 * 方程：A*cos(phi) + B*sin(phi) = C，其中 A、B、C 依赖于 theta。
 * 解：phi = atan2(B, A) +/- acos(C / sqrt(A^2+B^2))，可得到 0、1 或 2 个 phi 值。
 */
public class PlaneTorusIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int NUM_SAMPLES = 128;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        PlaneSurface plane;
        ToroidalSurface torus;

        if (faceA.surface instanceof PlaneSurface && faceB.surface instanceof ToroidalSurface) {
            plane = (PlaneSurface) faceA.surface;
            torus = (ToroidalSurface) faceB.surface;
        } else if (faceA.surface instanceof ToroidalSurface && faceB.surface instanceof PlaneSurface) {
            plane = (PlaneSurface) faceB.surface;
            torus = (ToroidalSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }

        return computeIntersection(plane, torus);
    }

    private List<IntersectionCurve> computeIntersection(PlaneSurface plane, ToroidalSurface torus) {
        Vec3 center = torus.center;
        Vec3 axisDir = torus.axisDirection;
        double R = torus.majorRadius;
        double r = torus.minorRadius;
        Vec3 normal = plane.normal;
        Vec3 origin = plane.origin;

        // 建立 torus 的局部坐标系 uDir, vDir，与 axisDir 正交
        Vec3 ref = (Math.abs(axisDir.z) < 0.9) ? Vec3.UNIT_Z : Vec3.UNIT_X;
        Vec3 uDir = axisDir.cross(ref).normalize();
        Vec3 vDir = axisDir.cross(uDir).normalize();

        // 常数项：B = r * axisDir.dot(normal) 与 theta 无关
        double Bconst = r * axisDir.dot(normal);

        // 用未归一化 phi 追踪两条分支
        List<double[]> branch1Raw = new ArrayList<>(); // phi1 = alpha + beta 分支
        List<double[]> branch2Raw = new ArrayList<>(); // phi2 = alpha - beta 分支
        Double prevPhi1 = null;
        Double prevPhi2 = null;
        boolean wasActive1 = false;
        boolean wasActive2 = false;

        List<List<double[]>> allBranches = new ArrayList<>();

        for (int i = 0; i <= NUM_SAMPLES; i++) {
            double theta = 2.0 * Math.PI * i / NUM_SAMPLES;
            double cosTheta = Math.cos(theta);
            double sinTheta = Math.sin(theta);

            Vec3 radialDir = uDir.mul(cosTheta).add(vDir.mul(sinTheta));

            // A = r * radialDir.dot(normal)
            double A = r * radialDir.dot(normal);
            double B = Bconst;

            // C = (origin - center - R * radialDir).dot(normal)
            // 方程：A*cos(phi) + B*sin(phi) = C
            Vec3 ptOnMajorCircle = center.add(radialDir.mul(R));
            double Cval = origin.sub(ptOnMajorCircle).dot(normal);

            double Cmag = Math.sqrt(A * A + B * B);

            boolean active1 = false;
            boolean active2 = false;

            if (Cmag > EPS) {
                double ratio = Cval / Cmag;
                // ratio 必须在 [-1, 1] 范围内才有解
                if (ratio >= -1.0 - EPS && ratio <= 1.0 + EPS) {
                    ratio = Math.max(-1.0, Math.min(1.0, ratio));
                    double alpha = Math.atan2(B, A);
                    double beta = Math.acos(ratio);

                    double phi1 = alpha + beta;  // 总是 >= phi2
                    double phi2 = alpha - beta;

                    // 与上一 theta 的 phi 值比较，保持连续性（调整 2π 整数倍）
                    if (prevPhi1 != null) {
                        double diff = phi1 - prevPhi1;
                        double TWO_PI = 2.0 * Math.PI;
                        phi1 -= Math.round(diff / TWO_PI) * TWO_PI;
                    }
                    if (prevPhi2 != null) {
                        double diff = phi2 - prevPhi2;
                        double TWO_PI = 2.0 * Math.PI;
                        phi2 -= Math.round(diff / TWO_PI) * TWO_PI;
                    }

                    boolean doubleRoot = Math.abs(phi1 - phi2) < EPS;

                    active1 = true;
                    active2 = !doubleRoot;

                    if (active1) {
                        // 存储归一化后的 phi 给 pcurve
                        double phi1Norm = ((phi1 % (2.0 * Math.PI)) + 2.0 * Math.PI) % (2.0 * Math.PI);
                        branch1Raw.add(new double[]{theta, phi1Norm});
                        prevPhi1 = phi1;
                    }
                    if (active2) {
                        double phi2Norm = ((phi2 % (2.0 * Math.PI)) + 2.0 * Math.PI) % (2.0 * Math.PI);
                        branch2Raw.add(new double[]{theta, phi2Norm});
                        prevPhi2 = phi2;
                    }
                }
            }

            // 处理不连续：分支失活时保存并重置
            if (!active1 && wasActive1) {
                flushBranch(branch1Raw, allBranches);
                branch1Raw = new ArrayList<>();
                prevPhi1 = null;
            }
            if (!active2 && wasActive2) {
                flushBranch(branch2Raw, allBranches);
                branch2Raw = new ArrayList<>();
                prevPhi2 = null;
            }

            wasActive1 = active1;
            wasActive2 = active2;
        }

        // 最终收尾
        flushBranch(branch1Raw, allBranches);
        flushBranch(branch2Raw, allBranches);

        return buildResult(allBranches, torus, plane);
    }

    private void flushBranch(List<double[]> branch, List<List<double[]>> allBranches) {
        if (branch != null && branch.size() >= 2) {
            allBranches.add(new ArrayList<>(branch));
        }
    }

    private List<IntersectionCurve> buildResult(List<List<double[]>> allBranches,
                                                 ToroidalSurface torus, PlaneSurface plane) {
        List<IntersectionCurve> result = new ArrayList<>();
        for (List<double[]> branch : allBranches) {
            if (branch.size() < 2) continue;

            List<Vec3> polyline = new ArrayList<>();
            List<double[]> uvTorus = new ArrayList<>();
            List<double[]> uvPlane = new ArrayList<>();

            for (double[] uv : branch) {
                double theta = uv[0];
                double phi = uv[1];
                Vec3 pt = torus.pointAt(theta, phi);
                polyline.add(pt);
                uvTorus.add(new double[]{theta, phi});
                double[] puv = plane.toParams(pt);
                uvPlane.add(new double[]{puv[0], puv[1]});
            }

            result.add(new IntersectionCurve(polyline,
                    new Pcurve2D(uvTorus), new Pcurve2D(uvPlane), null, null, null));
        }
        return result;
    }
}
