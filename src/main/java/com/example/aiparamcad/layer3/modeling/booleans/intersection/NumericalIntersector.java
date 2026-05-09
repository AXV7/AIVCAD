package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.Surface;
import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.*;

/**
 * 通用数值曲面-曲面求交追踪器。
 * 对没有解析解的曲面对，通过沿交线推进来追踪交线。
 */
public class NumericalIntersector {

    private static final double BASE_STEP = 0.05;
    private static final double MIN_STEP = 0.002;
    private static final double MAX_STEP = 0.5;
    private static final double TOL = 1e-6;
    private static final int MAX_POINTS = 2000;
    private static final int SEED_SAMPLES = 20;
    private static final int REFINE_ITERS = 3;

    /**
     * 在两个曲面上追踪交线。
     * @param surfaceA 曲面A
     * @param surfaceB 曲面B
     * @param seedPoints 起始点列表（每个点同时在两个曲面上）
     * @return 交线点列表
     */
    public List<Vec3> trace(Surface surfaceA, Surface surfaceB, List<Vec3> seedPoints) {
        Set<String> visited = new HashSet<>();
        List<Vec3> allPoints = new ArrayList<>();

        for (Vec3 seed : seedPoints) {
            String key = snapKey(seed);
            if (visited.contains(key)) continue;

            List<Vec3> curve = traceFromSeed(surfaceA, surfaceB, seed, visited);
            if (curve.size() >= 2) {
                allPoints.addAll(curve);
            }
        }
        return allPoints;
    }

    /**
     * 双向网格采样寻找种子点。
     * 分别从曲面 A 和曲面 B 的参数域采样，投影到对方曲面上，
     * 若距离足够近则认为找到交线上的种子点。
     */
    public List<Vec3> findSeeds(Surface surfaceA, Surface surfaceB) {
        Set<String> seedKeys = new HashSet<>();
        List<Vec3> seeds = new ArrayList<>();
        int nU = SEED_SAMPLES, nV = SEED_SAMPLES;

        // 从曲面 A 采样
        sampleSurfaceForSeeds(surfaceA, surfaceB, nU, nV, seedKeys, seeds);
        // 从曲面 B 采样（补充 A 的网格可能遗漏的区域）
        sampleSurfaceForSeeds(surfaceB, surfaceA, nU, nV, seedKeys, seeds);

        return seeds;
    }

    private void sampleSurfaceForSeeds(Surface surfFrom, Surface surfTo,
                                        int nU, int nV, Set<String> seedKeys, List<Vec3> seeds) {
        double uMin = surfFrom.getUMin(), uMax = surfFrom.getUMax();
        double vMin = surfFrom.getVMin(), vMax = surfFrom.getVMax();
        double du = (uMax - uMin) / nU;
        double dv = (vMax - vMin) / nV;

        for (int i = 0; i <= nU; i++) {
            double u = uMin + i * du;
            for (int j = 0; j <= nV; j++) {
                double v = vMin + j * dv;
                Vec3 ptFrom = surfFrom.pointAt(u, v);

                double[] uvTo = surfTo.closestParam(ptFrom, 30, 30);
                if (!surfTo.isParamInDomain(uvTo[0], uvTo[1])) continue;
                Vec3 ptTo = surfTo.pointAt(uvTo[0], uvTo[1]);

                if (ptFrom.distanceTo(ptTo) < TOL * 10) {
                    Vec3 mid = ptFrom.add(ptTo).mul(0.5);
                    String key = snapKey(mid);
                    if (seedKeys.add(key)) {
                        seeds.add(mid);
                    }
                }
            }
        }
    }

    private List<Vec3> traceFromSeed(Surface surfaceA, Surface surfaceB,
                                      Vec3 seed, Set<String> visited) {
        List<Vec3> forward = traceDirection(surfaceA, surfaceB, seed, true, visited);
        List<Vec3> backward = traceDirection(surfaceA, surfaceB, seed, false, visited);

        List<Vec3> curve = new ArrayList<>();
        for (int i = backward.size() - 2; i >= 0; i--) curve.add(backward.get(i));
        curve.add(seed);
        curve.addAll(forward);
        return curve;
    }

    private List<Vec3> traceDirection(Surface surfaceA, Surface surfaceB,
                                       Vec3 start, boolean forward, Set<String> visited) {
        List<Vec3> points = new ArrayList<>();
        Vec3 current = start;
        double step = BASE_STEP;

        for (int iter = 0; iter < MAX_POINTS; iter++) {
            visited.add(snapKey(current));

            double[] uvA = surfaceA.closestParam(current, 30, 30);
            double[] uvB = surfaceB.closestParam(current, 30, 30);

            // 如果当前点不在面域内，停止
            if (!surfaceA.isParamInDomain(uvA[0], uvA[1]) ||
                !surfaceB.isParamInDomain(uvB[0], uvB[1])) {
                break;
            }

            Vec3 nA = surfaceA.normalAt(uvA[0], uvA[1]);
            Vec3 nB = surfaceB.normalAt(uvB[0], uvB[1]);
            Vec3 tangent = nA.cross(nB);

            double len = tangent.length();
            if (len < 1e-10) break; // 曲面相切

            tangent = tangent.normalize();
            if (!forward) tangent = tangent.negate();

            // 自适应步长：法向量夹角越小（曲面接近相切），步长越小
            double angleQuality = len; // = sin(angle between normals)
            step = BASE_STEP * Math.min(1.0, angleQuality * 10);
            step = Math.max(MIN_STEP, Math.min(MAX_STEP, step));

            // 推进
            Vec3 next = current.add(tangent.mul(step));

            // 迭代精化：将推进后的点投影回两个曲面的交线上
            for (int refine = 0; refine < REFINE_ITERS; refine++) {
                double[] uvNextA = surfaceA.closestParam(next, 30, 30);
                double[] uvNextB = surfaceB.closestParam(next, 30, 30);

                if (!surfaceA.isParamInDomain(uvNextA[0], uvNextA[1]) ||
                    !surfaceB.isParamInDomain(uvNextB[0], uvNextB[1])) {
                    break;
                }

                Vec3 ptA = surfaceA.pointAt(uvNextA[0], uvNextA[1]);
                Vec3 ptB = surfaceB.pointAt(uvNextB[0], uvNextB[1]);
                next = ptA.add(ptB).mul(0.5);
            }

            // 验证精化后的点仍在域内
            double[] uvCheckA = surfaceA.closestParam(next, 30, 30);
            double[] uvCheckB = surfaceB.closestParam(next, 30, 30);
            if (!surfaceA.isParamInDomain(uvCheckA[0], uvCheckA[1]) ||
                !surfaceB.isParamInDomain(uvCheckB[0], uvCheckB[1])) {
                break;
            }

            points.add(next);
            current = next;
        }
        return points;
    }

    private String snapKey(Vec3 p) {
        double d = 1e-4;
        long x = Math.round(p.x / d);
        long y = Math.round(p.y / d);
        long z = Math.round(p.z / d);
        return x + "," + y + "," + z;
    }
}
