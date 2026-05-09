package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * Torus-ExtrudedSurface intersector.
 * Samples the torus surface to find seeds, then numerically traces the intersection.
 */
public class TorusExtrudedIntersector implements Intersector {

    private static final double TOL = 1e-6;
    private static final int THETA_SAMPLES = 64;
    private static final int PHI_SAMPLES = 64;
    private final NumericalIntersector numerical = new NumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        ToroidalSurface torus;
        ExtrudedSurface ext;

        if (faceA.surface instanceof ToroidalSurface && faceB.surface instanceof ExtrudedSurface) {
            torus = (ToroidalSurface) faceA.surface;
            ext = (ExtrudedSurface) faceB.surface;
        } else if (faceA.surface instanceof ExtrudedSurface && faceB.surface instanceof ToroidalSurface) {
            torus = (ToroidalSurface) faceB.surface;
            ext = (ExtrudedSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }

        List<Vec3> seeds = findSeeds(torus, ext);
        if (seeds.isEmpty()) return Collections.emptyList();

        List<Vec3> tracePts = numerical.trace(torus, ext, seeds);
        if (tracePts.size() < 2) return Collections.emptyList();

        return buildResult(tracePts, torus, ext);
    }

    private List<Vec3> findSeeds(ToroidalSurface torus, ExtrudedSurface ext) {
        List<Vec3> seeds = new ArrayList<>();
        for (int i = 0; i <= THETA_SAMPLES; i++) {
            double theta = 2 * Math.PI * i / THETA_SAMPLES;
            for (int j = 0; j <= PHI_SAMPLES; j++) {
                double phi = 2 * Math.PI * j / PHI_SAMPLES;
                Vec3 pt = torus.pointAt(theta, phi);
                double[] uvExt = ext.closestParam(pt, 30, 30);
                if (uvExt != null && ext.isParamInDomain(uvExt[0], uvExt[1])) {
                    Vec3 ptExt = ext.pointAt(uvExt[0], uvExt[1]);
                    if (pt.distanceTo(ptExt) < TOL * 100) {
                        seeds.add(pt.add(ptExt).mul(0.5));
                    }
                }
            }
        }
        return seeds;
    }

    private List<IntersectionCurve> buildResult(List<Vec3> pts, ToroidalSurface torus, ExtrudedSurface ext) {
        List<double[]> uvTor = new ArrayList<>();
        List<double[]> uvExt = new ArrayList<>();
        for (Vec3 p : pts) {
            uvTor.add(torus.toParams(p));
            uvExt.add(ext.toParams(p));
        }
        IntersectionCurve ic = new IntersectionCurve(pts, new Pcurve2D(uvTor), new Pcurve2D(uvExt), null, null, null);
        return Collections.singletonList(ic);
    }
}
