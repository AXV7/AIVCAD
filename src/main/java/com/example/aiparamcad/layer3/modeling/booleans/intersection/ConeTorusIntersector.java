package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 圆锥面-圆环面求交器。
 * 在圆环面 UV 网格上采样，寻找交线种子点，然后沿交线推进追踪。
 */
public class ConeTorusIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int GRID_SAMPLES = 64;
    private static final double STEP = 0.03;
    private static final int MAX_MARCH_POINTS = 2000;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        ToroidalSurface torus;
        ConicalSurface cone;
        if (faceA.surface instanceof ToroidalSurface && faceB.surface instanceof ConicalSurface) {
            torus = (ToroidalSurface) faceA.surface;
            cone = (ConicalSurface) faceB.surface;
        } else if (faceA.surface instanceof ConicalSurface && faceB.surface instanceof ToroidalSurface) {
            torus = (ToroidalSurface) faceB.surface;
            cone = (ConicalSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }
        return compute(torus, cone);
    }

    private List<IntersectionCurve> compute(ToroidalSurface torus, ConicalSurface cone) {
        List<double[]> seeds = findSeeds(torus, cone);
        if (seeds.isEmpty()) return Collections.emptyList();

        Set<String> visited = new HashSet<>();
        List<List<Vec3>> branches = new ArrayList<>();
        for (double[] seed : seeds) {
            Vec3 seedPt = torus.pointAt(seed[0], seed[1]);
            double[] cuv = cone.toParams(seedPt);
            seedPt = seedPt.add(cone.pointAt(cuv[0], cuv[1])).mul(0.5);
            if (visited.contains(snap(seedPt))) continue;
            List<Vec3> curve = march(torus, cone, seed[0], seed[1], visited);
            if (curve.size() >= 2) branches.add(curve);
        }
        return buildResult(branches, torus, cone);
    }

    private List<double[]> findSeeds(ToroidalSurface torus, ConicalSurface cone) {
        List<double[]> seeds = new ArrayList<>();
        int nU = GRID_SAMPLES, nV = GRID_SAMPLES;
        double du = 2.0 * Math.PI / nU, dv = 2.0 * Math.PI / nV;
        double[][] sdf = new double[nU + 1][nV + 1];
        for (int i = 0; i <= nU; i++)
            for (int j = 0; j <= nV; j++)
                sdf[i][j] = signedDistToCone(torus.pointAt(i * du, j * dv), cone);

        for (int i = 0; i < nU; i++)
            for (int j = 0; j < nV; j++) {
                if (sdf[i][j] * sdf[i + 1][j] < 0 && Math.abs(sdf[i][j] - sdf[i + 1][j]) < 10.0) {
                    double t = sdf[i][j] / (sdf[i][j] - sdf[i + 1][j]);
                    seeds.add(new double[]{(i + t) * du, j * dv});
                }
                if (sdf[i][j] * sdf[i][j + 1] < 0 && Math.abs(sdf[i][j] - sdf[i][j + 1]) < 10.0) {
                    double t = sdf[i][j] / (sdf[i][j] - sdf[i][j + 1]);
                    seeds.add(new double[]{i * du, (j + t) * dv});
                }
            }
        return seeds;
    }

    /** 点到圆锥面的有向距离 */
    private double signedDistToCone(Vec3 pt, ConicalSurface cone) {
        Vec3 rel = pt.sub(cone.axisOrigin);
        double h = rel.dot(cone.axisDirection);
        Vec3 onAxis = cone.axisOrigin.add(cone.axisDirection.mul(h));
        double radialDist = pt.sub(onAxis).length();
        double coneRadius = cone.getRadiusAt(h);
        return radialDist - coneRadius;
    }

    private List<Vec3> march(ToroidalSurface torus, ConicalSurface cone,
                             double u0, double v0, Set<String> visited) {
        Vec3 seed = torus.pointAt(u0, v0);
        double[] cuv = cone.toParams(seed);
        seed = seed.add(cone.pointAt(cuv[0], cuv[1])).mul(0.5);
        List<Vec3> fwd = marchDir(torus, cone, seed, u0, v0, true, visited);
        List<Vec3> bwd = marchDir(torus, cone, seed, u0, v0, false, visited);
        List<Vec3> curve = new ArrayList<>();
        for (int i = bwd.size() - 1; i >= 0; i--) curve.add(bwd.get(i));
        curve.add(seed);
        curve.addAll(fwd);
        return curve;
    }

    private List<Vec3> marchDir(ToroidalSurface torus, ConicalSurface cone,
                                Vec3 start, double u, double v, boolean forward, Set<String> visited) {
        List<Vec3> pts = new ArrayList<>();
        Vec3 cur = start;
        double cu = u, cv = v;
        for (int iter = 0; iter < MAX_MARCH_POINTS; iter++) {
            visited.add(snap(cur));
            Vec3 nTorus = torus.normalAt(cu, cv);
            double[] coneUV = cone.toParams(cur);
            Vec3 nCone = cone.normalAt(coneUV[0], coneUV[1]);
            Vec3 tangent = nTorus.cross(nCone);
            double tl = tangent.length();
            if (tl < 1e-10) break;
            tangent = forward ? tangent.normalize() : tangent.normalize().negate();
            Vec3 next = cur.add(tangent.mul(STEP));
            double[] tuv = torus.toParams(next);
            if (!torus.isParamInDomain(tuv[0], tuv[1])) break;
            double[] cuv2 = cone.toParams(next);
            if (!cone.isParamInDomain(cuv2[0], cuv2[1])) break;
            next = torus.pointAt(tuv[0], tuv[1]).add(cone.pointAt(cuv2[0], cuv2[1])).mul(0.5);
            if (visited.contains(snap(next))) break;
            pts.add(next);
            cur = next; cu = tuv[0]; cv = tuv[1];
        }
        return pts;
    }

    private String snap(Vec3 p) {
        double g = 1e-4;
        return Math.round(p.x / g) + "," + Math.round(p.y / g) + "," + Math.round(p.z / g);
    }

    private List<IntersectionCurve> buildResult(List<List<Vec3>> branches,
                                                 ToroidalSurface torus, ConicalSurface cone) {
        List<IntersectionCurve> result = new ArrayList<>();
        for (List<Vec3> b : branches) {
            if (b.size() < 2) continue;
            List<Vec3> poly = simplify(b);
            List<double[]> uvT = new ArrayList<>(), uvC = new ArrayList<>();
            for (Vec3 p : poly) {
                double[] t = torus.toParams(p), c = cone.toParams(p);
                uvT.add(new double[]{t[0], t[1]}); uvC.add(new double[]{c[0], c[1]});
            }
            result.add(new IntersectionCurve(poly, new Pcurve2D(uvT), new Pcurve2D(uvC), null, null, null));
        }
        return result;
    }

    private List<Vec3> simplify(List<Vec3> pts) {
        if (pts.size() <= 128) return pts;
        int step = pts.size() / 128;
        List<Vec3> r = new ArrayList<>();
        for (int i = 0; i < pts.size(); i += Math.max(1, step)) r.add(pts.get(i));
        if (r.get(r.size() - 1) != pts.get(pts.size() - 1)) r.add(pts.get(pts.size() - 1));
        return r;
    }
}
