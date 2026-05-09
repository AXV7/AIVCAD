package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * Torus-Torus surface intersector.
 * Samples both torus surfaces to find intersection seeds,
 * then numerically traces each intersection curve branch.
 */
public class TorusTorusIntersector implements Intersector {

    private static final double TOL = 1e-6;
    private static final int THETA_SAMPLES = 64;
    private static final int PHI_SAMPLES = 64;
    private final NumericalIntersector numerical = new NumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        if (!(faceA.surface instanceof ToroidalSurface) || !(faceB.surface instanceof ToroidalSurface)) {
            return Collections.emptyList();
        }
        ToroidalSurface t1 = (ToroidalSurface) faceA.surface;
        ToroidalSurface t2 = (ToroidalSurface) faceB.surface;

        List<Vec3> seeds = findSeeds(t1, t2);
        if (seeds.isEmpty()) return Collections.emptyList();

        List<Vec3> tracePts = numerical.trace(t1, t2, seeds);
        if (tracePts.size() < 2) return Collections.emptyList();

        return buildResult(tracePts, t1, t2);
    }

    private List<Vec3> findSeeds(ToroidalSurface t1, ToroidalSurface t2) {
        List<Vec3> seeds = new ArrayList<>();
        for (int i = 0; i <= THETA_SAMPLES; i++) {
            double theta = 2 * Math.PI * i / THETA_SAMPLES;
            for (int j = 0; j <= PHI_SAMPLES; j++) {
                double phi = 2 * Math.PI * j / PHI_SAMPLES;
                Vec3 pt1 = t1.pointAt(theta, phi);
                double[] uv2 = t2.closestParam(pt1, 30, 30);
                if (uv2 != null && t2.isParamInDomain(uv2[0], uv2[1])) {
                    Vec3 pt2 = t2.pointAt(uv2[0], uv2[1]);
                    if (pt1.distanceTo(pt2) < TOL * 100) {
                        seeds.add(pt1.add(pt2).mul(0.5));
                    }
                }
            }
        }
        return seeds;
    }

    private List<IntersectionCurve> buildResult(List<Vec3> pts, ToroidalSurface t1, ToroidalSurface t2) {
        List<double[]> uv1 = new ArrayList<>();
        List<double[]> uv2 = new ArrayList<>();
        for (Vec3 p : pts) {
            uv1.add(t1.toParams(p));
            uv2.add(t2.toParams(p));
        }
        IntersectionCurve ic = new IntersectionCurve(pts, new Pcurve2D(uv1), new Pcurve2D(uv2), null, null, null);
        return Collections.singletonList(ic);
    }
}
