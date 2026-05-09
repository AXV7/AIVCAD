package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 圆柱-圆环面求交器。
 * 在圆环面 UV 网格上采样，寻找交线种子点，然后沿交线推进追踪。
 * 交线方向 = torus.normal(u,v) x cylinder.normal(theta,z)。
 */
public class CylinderTorusIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int GRID_SAMPLES = 64;
    private static final double STEP = 0.03;
    private static final int MAX_MARCH_POINTS = 2000;
    private static final double SEED_TOL = 0.01;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        ToroidalSurface torus;
        CylindricalSurface cyl;

        if (faceA.surface instanceof ToroidalSurface && faceB.surface instanceof CylindricalSurface) {
            torus = (ToroidalSurface) faceA.surface;
            cyl = (CylindricalSurface) faceB.surface;
        } else if (faceA.surface instanceof CylindricalSurface && faceB.surface instanceof ToroidalSurface) {
            torus = (ToroidalSurface) faceB.surface;
            cyl = (CylindricalSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }

        return computeIntersection(torus, cyl);
    }

    private List<IntersectionCurve> computeIntersection(ToroidalSurface torus, CylindricalSurface cyl) {
        // 在 torus UV 网格上找种子点
        List<double[]> seedUVs = findSeeds(torus, cyl);
        if (seedUVs.isEmpty()) return Collections.emptyList();

        // 去重并推进
        Set<String> visited = new HashSet<>();
        List<List<Vec3>> branches = new ArrayList<>();

        for (double[] seedUV : seedUVs) {
            double u = seedUV[0];
            double v = seedUV[1];
            Vec3 seedPt = torus.pointAt(u, v);

            double[] cylUV = cyl.toParams(seedPt);
            Vec3 cylPt = cyl.pointAt(cylUV[0], cylUV[1]);
            seedPt = seedPt.add(cylPt).mul(0.5);

            String key = snapKey(seedPt);
            if (visited.contains(key)) continue;

            List<Vec3> curve = marchFromSeed(torus, cyl, u, v, visited);
            if (curve.size() >= 2) {
                branches.add(curve);
            }
        }

        return buildResult(branches, torus, cyl);
    }

    /**
     * 在圆环面 UV 网格上寻找种子点：圆环面上点对于圆柱的有向距离过零点。
     */
    private List<double[]> findSeeds(ToroidalSurface torus, CylindricalSurface cyl) {
        List<double[]> seeds = new ArrayList<>();
        int nU = GRID_SAMPLES, nV = GRID_SAMPLES;
        double uMin = torus.getUMin(), uMax = torus.getUMax();
        double vMin = torus.getVMin(), vMax = torus.getVMax();
        double du = (uMax - uMin) / nU;
        double dv = (vMax - vMin) / nV;

        // 预计算有向距离网格
        double[][] sdf = new double[nU + 1][nV + 1];
        for (int i = 0; i <= nU; i++) {
            double u = uMin + i * du;
            for (int j = 0; j <= nV; j++) {
                double v = vMin + j * dv;
                Vec3 pt = torus.pointAt(u, v);
                sdf[i][j] = signedDistToCylinder(pt, cyl);
            }
        }

        // 扫描相邻单元的符号变化
        for (int i = 0; i < nU; i++) {
            for (int j = 0; j < nV; j++) {
                double d00 = sdf[i][j];
                double d10 = sdf[i + 1][j];
                double d01 = sdf[i][j + 1];
                double d11 = sdf[i + 1][j + 1];

                // 检查水平边
                if (d00 * d10 < 0 && Math.abs(d00 - d10) < 10.0) {
                    double t = d00 / (d00 - d10);
                    double u = uMin + (i + t) * du;
                    double v = vMin + j * dv;
                    seeds.add(new double[]{u, v});
                }
                // 检查垂直边
                if (d00 * d01 < 0 && Math.abs(d00 - d01) < 10.0) {
                    double t = d00 / (d00 - d01);
                    double u = uMin + i * du;
                    double v = vMin + (j + t) * dv;
                    seeds.add(new double[]{u, v});
                }
            }
        }

        return seeds;
    }

    /**
     * 计算点对圆柱的有向距离：distanceToAxis(pt) - radius。
     */
    private double signedDistToCylinder(Vec3 pt, CylindricalSurface cyl) {
        double dist = cyl.distanceToAxis(pt);
        return dist - cyl.radius;
    }

    /**
     * 从种子点出发，沿交线推进。
     */
    private List<Vec3> marchFromSeed(ToroidalSurface torus, CylindricalSurface cyl,
                                      double startU, double startV, Set<String> visited) {
        Vec3 seed = torus.pointAt(startU, startV);
        double[] cylUV = cyl.toParams(seed);
        Vec3 seedOnCyl = cyl.pointAt(cylUV[0], cylUV[1]);
        seed = seed.add(seedOnCyl).mul(0.5);

        // 向前和向后推进
        List<Vec3> forward = marchDirection(torus, cyl, seed, startU, startV, true, visited);
        List<Vec3> backward = marchDirection(torus, cyl, seed, startU, startV, false, visited);

        List<Vec3> curve = new ArrayList<>();
        for (int i = backward.size() - 1; i >= 0; i--) curve.add(backward.get(i));
        curve.add(seed);
        curve.addAll(forward);
        return curve;
    }

    /**
     * 沿一个方向推进。
     */
    private List<Vec3> marchDirection(ToroidalSurface torus, CylindricalSurface cyl,
                                       Vec3 startPt, double startU, double startV,
                                       boolean forward, Set<String> visited) {
        List<Vec3> points = new ArrayList<>();
        Vec3 current = startPt;
        double curU = startU;
        double curV = startV;

        for (int iter = 0; iter < MAX_MARCH_POINTS; iter++) {
            visited.add(snapKey(current));

            // 当前点在圆柱上的参数
            double[] cylUV = cyl.toParams(current);
            if (!cyl.isParamInDomain(cylUV[0], cylUV[1])) break;

            // 法向量和推进方向
            Vec3 nTorus = torus.normalAt(curU, curV);
            Vec3 nCyl = cyl.normalAt(cylUV[0], cylUV[1]);
            Vec3 tangent = nTorus.cross(nCyl);
            double tanLen = tangent.length();
            if (tanLen < 1e-10) break;
            tangent = tangent.normalize();
            if (!forward) tangent = tangent.negate();

            // 沿切线步进
            Vec3 next = current.add(tangent.mul(STEP));

            // 投影回圆环面
            double[] torusUV = torus.toParams(next);
            if (!torus.isParamInDomain(torusUV[0], torusUV[1])) break;
            Vec3 ptOnTorus = torus.pointAt(torusUV[0], torusUV[1]);

            // 投影回圆柱面
            cylUV = cyl.toParams(next);
            if (!cyl.isParamInDomain(cylUV[0], cylUV[1])) break;
            Vec3 ptOnCyl = cyl.pointAt(cylUV[0], cylUV[1]);

            // 取中点作为下一交点
            next = ptOnTorus.add(ptOnCyl).mul(0.5);

            String key = snapKey(next);
            if (visited.contains(key)) break;

            points.add(next);
            current = next;
            curU = torusUV[0];
            curV = torusUV[1];
        }
        return points;
    }

    private String snapKey(Vec3 p) {
        double grid = 1e-4;
        long x = Math.round(p.x / grid);
        long y = Math.round(p.y / grid);
        long z = Math.round(p.z / grid);
        return x + "," + y + "," + z;
    }

    private List<IntersectionCurve> buildResult(List<List<Vec3>> branches,
                                                 ToroidalSurface torus, CylindricalSurface cyl) {
        List<IntersectionCurve> result = new ArrayList<>();
        for (List<Vec3> branch : branches) {
            if (branch.size() < 2) continue;

            List<Vec3> polyline = simplifyPolyline(branch);
            List<double[]> uvTorus = new ArrayList<>();
            List<double[]> uvCyl = new ArrayList<>();

            for (Vec3 p : polyline) {
                double[] tu = torus.toParams(p);
                double[] cu = cyl.toParams(p);
                uvTorus.add(new double[]{tu[0], tu[1]});
                uvCyl.add(new double[]{cu[0], cu[1]});
            }

            result.add(new IntersectionCurve(polyline,
                    new Pcurve2D(uvTorus), new Pcurve2D(uvCyl), null, null, null));
        }
        return result;
    }

    private List<Vec3> simplifyPolyline(List<Vec3> pts) {
        if (pts.size() <= 128) return pts;
        int step = pts.size() / 128;
        List<Vec3> result = new ArrayList<>();
        for (int i = 0; i < pts.size(); i += Math.max(1, step)) {
            result.add(pts.get(i));
        }
        if (result.get(result.size() - 1) != pts.get(pts.size() - 1)) {
            result.add(pts.get(pts.size() - 1));
        }
        return result;
    }
}
