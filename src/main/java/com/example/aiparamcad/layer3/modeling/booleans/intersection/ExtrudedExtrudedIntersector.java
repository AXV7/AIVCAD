package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * Extruded-Extruded surface intersector.
 * Samples both profile curves to find intersection seeds,
 * then numerically traces the intersection curve.
 */
public class ExtrudedExtrudedIntersector implements Intersector {

    private static final double TOL = 1e-6;
    private static final int U_SAMPLES = 64;
    private static final int V_SAMPLES = 16;
    private final NumericalIntersector numerical = new NumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        if (!(faceA.surface instanceof ExtrudedSurface) || !(faceB.surface instanceof ExtrudedSurface)) {
            return Collections.emptyList();
        }
        ExtrudedSurface e1 = (ExtrudedSurface) faceA.surface;
        ExtrudedSurface e2 = (ExtrudedSurface) faceB.surface;

        List<Vec3> seeds = findSeeds(e1, e2);
        if (seeds.isEmpty()) return Collections.emptyList();

        List<Vec3> tracePts = numerical.trace(e1, e2, seeds);
        if (tracePts.size() < 2) return Collections.emptyList();

        return buildResult(tracePts, e1, e2);
    }

    private List<Vec3> findSeeds(ExtrudedSurface e1, ExtrudedSurface e2) {
        List<Vec3> seeds = new ArrayList<>();
        double uMin1 = e1.getUMin(), uMax1 = e1.getUMax();
        double vMin1 = e1.getVMin(), vMax1 = e1.getVMax();
        double du1 = (uMax1 - uMin1) / U_SAMPLES;
        double dv1 = (vMax1 - vMin1) / V_SAMPLES;

        for (int i = 0; i <= U_SAMPLES; i++) {
            double u1 = uMin1 + i * du1;
            for (int j = 0; j <= V_SAMPLES; j++) {
                double v1 = vMin1 + j * dv1;
                Vec3 pt1 = e1.pointAt(u1, v1);
                double[] uv2 = e2.closestParam(pt1, 30, 30);
                if (uv2 != null && e2.isParamInDomain(uv2[0], uv2[1])) {
                    Vec3 pt2 = e2.pointAt(uv2[0], uv2[1]);
                    if (pt1.distanceTo(pt2) < TOL * 100) {
                        seeds.add(pt1.add(pt2).mul(0.5));
                    }
                }
            }
        }
        return seeds;
    }

    private List<IntersectionCurve> buildResult(List<Vec3> pts, ExtrudedSurface e1, ExtrudedSurface e2) {
        List<double[]> uv1 = new ArrayList<>();
        List<double[]> uv2 = new ArrayList<>();
        for (Vec3 p : pts) {
            uv1.add(e1.toParams(p));
            uv2.add(e2.toParams(p));
        }
        IntersectionCurve ic = new IntersectionCurve(pts, new Pcurve2D(uv1), new Pcurve2D(uv2), null, null, null);
        return Collections.singletonList(ic);
    }
}
