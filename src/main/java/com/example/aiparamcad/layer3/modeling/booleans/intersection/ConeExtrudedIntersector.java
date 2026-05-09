package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * Cone-ExtrudedSurface intersector.
 * Samples the conical surface along theta and height to find seeds,
 * then numerically traces the intersection curve.
 */
public class ConeExtrudedIntersector implements Intersector {

    private static final double TOL = 1e-6;
    private static final int THETA_SAMPLES = 64;
    private static final int Z_SAMPLES = 16;
    private final NumericalIntersector numerical = new NumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        ConicalSurface cone;
        ExtrudedSurface ext;

        if (faceA.surface instanceof ConicalSurface && faceB.surface instanceof ExtrudedSurface) {
            cone = (ConicalSurface) faceA.surface;
            ext = (ExtrudedSurface) faceB.surface;
        } else if (faceA.surface instanceof ExtrudedSurface && faceB.surface instanceof ConicalSurface) {
            cone = (ConicalSurface) faceB.surface;
            ext = (ExtrudedSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }

        List<Vec3> seeds = findSeeds(cone, ext);
        if (seeds.isEmpty()) return Collections.emptyList();

        List<Vec3> tracePts = numerical.trace(cone, ext, seeds);
        if (tracePts.size() < 2) return Collections.emptyList();

        return buildResult(tracePts, cone, ext);
    }

    private List<Vec3> findSeeds(ConicalSurface cone, ExtrudedSurface ext) {
        List<Vec3> seeds = new ArrayList<>();
        for (int i = 0; i <= THETA_SAMPLES; i++) {
            double theta = 2 * Math.PI * i / THETA_SAMPLES;
            for (int j = 0; j <= Z_SAMPLES; j++) {
                double h = cone.height * j / Z_SAMPLES;
                Vec3 pt = cone.pointAt(theta, h);
                double[] uvExt = ext.closestParam(pt, 30, 30);
                Vec3 ptExt = ext.pointAt(uvExt[0], uvExt[1]);
                if (pt.distanceTo(ptExt) < TOL * 100) {
                    seeds.add(pt.add(ptExt).mul(0.5));
                }
            }
        }
        return seeds;
    }

    private List<IntersectionCurve> buildResult(List<Vec3> pts, ConicalSurface cone, ExtrudedSurface ext) {
        List<double[]> uvCone = new ArrayList<>();
        List<double[]> uvExt = new ArrayList<>();
        for (Vec3 p : pts) {
            uvCone.add(cone.toParams(p));
            uvExt.add(ext.toParams(p));
        }
        IntersectionCurve ic = new IntersectionCurve(pts, new Pcurve2D(uvCone), new Pcurve2D(uvExt), null, null, null);
        return Collections.singletonList(ic);
    }
}
