package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * Sphere-ExtrudedSurface intersector.
 * Samples the sphere surface to find seeds, then numerically traces the intersection.
 */
public class SphereExtrudedIntersector implements Intersector {

    private static final double TOL = 1e-6;
    private static final int THETA_SAMPLES = 64;
    private static final int PHI_SAMPLES = 32;
    private final NumericalIntersector numerical = new NumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        SphereSurface sphere;
        ExtrudedSurface ext;

        if (faceA.surface instanceof SphereSurface && faceB.surface instanceof ExtrudedSurface) {
            sphere = (SphereSurface) faceA.surface;
            ext = (ExtrudedSurface) faceB.surface;
        } else if (faceA.surface instanceof ExtrudedSurface && faceB.surface instanceof SphereSurface) {
            sphere = (SphereSurface) faceB.surface;
            ext = (ExtrudedSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }

        List<Vec3> seeds = findSeeds(sphere, ext);
        if (seeds.isEmpty()) return Collections.emptyList();

        List<Vec3> tracePts = numerical.trace(sphere, ext, seeds);
        if (tracePts.size() < 2) return Collections.emptyList();

        return buildResult(tracePts, sphere, ext);
    }

    private List<Vec3> findSeeds(SphereSurface sphere, ExtrudedSurface ext) {
        List<Vec3> seeds = new ArrayList<>();
        for (int i = 0; i <= THETA_SAMPLES; i++) {
            double theta = 2 * Math.PI * i / THETA_SAMPLES;
            for (int j = 0; j <= PHI_SAMPLES; j++) {
                double phi = sphere.getVMin() + (sphere.getVMax() - sphere.getVMin()) * j / PHI_SAMPLES;
                Vec3 pt = sphere.pointAt(theta, phi);
                double[] uvExt = ext.closestParam(pt, 30, 30);
                Vec3 ptExt = ext.pointAt(uvExt[0], uvExt[1]);
                if (pt.distanceTo(ptExt) < TOL * 100) {
                    seeds.add(pt.add(ptExt).mul(0.5));
                }
            }
        }
        return seeds;
    }

    private List<IntersectionCurve> buildResult(List<Vec3> pts, SphereSurface sphere, ExtrudedSurface ext) {
        List<double[]> uvSph = new ArrayList<>();
        List<double[]> uvExt = new ArrayList<>();
        for (Vec3 p : pts) {
            uvSph.add(sphere.toParams(p));
            uvExt.add(ext.toParams(p));
        }
        IntersectionCurve ic = new IntersectionCurve(pts, new Pcurve2D(uvSph), new Pcurve2D(uvExt), null, null, null);
        return Collections.singletonList(ic);
    }
}
