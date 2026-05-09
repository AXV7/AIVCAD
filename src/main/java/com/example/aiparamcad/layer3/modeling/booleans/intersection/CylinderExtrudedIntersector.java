package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * Cylinder-ExtrudedSurface intersector.
 *
 * Uses numerical sampling and tracing to compute the intersection curve:
 *   1. Sample both surfaces to find initial seed points on the intersection.
 *   2. March along the intersection from each seed, guided by the cross product
 *      of the two surface normals (the tangent direction of the intersection curve).
 *   3. Simplify the traced polyline for manageable output size.
 *   4. Build Pcurve2D for both surfaces.
 */
public class CylinderExtrudedIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int SAMPLES = 64;
    private final NumericalIntersector numerical = new NumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        CylindricalSurface cyl;
        ExtrudedSurface extruded;
        boolean cylIsA;

        if (faceA.surface instanceof CylindricalSurface && faceB.surface instanceof ExtrudedSurface) {
            cyl = (CylindricalSurface) faceA.surface;
            extruded = (ExtrudedSurface) faceB.surface;
            cylIsA = true;
        } else if (faceA.surface instanceof ExtrudedSurface && faceB.surface instanceof CylindricalSurface) {
            cyl = (CylindricalSurface) faceB.surface;
            extruded = (ExtrudedSurface) faceA.surface;
            cylIsA = false;
        } else {
            return Collections.emptyList();
        }

        return intersectCylinderExtruded(cyl, extruded, cylIsA);
    }

    private List<IntersectionCurve> intersectCylinderExtruded(
            CylindricalSurface cyl, ExtrudedSurface extruded, boolean cylIsA) {

        // 1. Find seed points by sampling both surfaces
        List<Vec3> seeds = numerical.findSeeds(cyl, extruded);
        if (seeds.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. Trace along the intersection from each seed
        List<Vec3> tracePts = numerical.trace(cyl, extruded, seeds);
        if (tracePts.size() < 2) {
            return Collections.emptyList();
        }

        // 3. Simplify the polyline to a manageable sample count
        List<Vec3> polyline = simplifyPolyline(tracePts);

        // 4. Build pcurves for both surfaces in the correct face order
        Pcurve2D pcurveA = cylIsA ? buildCylinderPcurve(polyline, cyl) : buildExtrudedPcurve(polyline, extruded);
        Pcurve2D pcurveB = cylIsA ? buildExtrudedPcurve(polyline, extruded) : buildCylinderPcurve(polyline, cyl);

        IntersectionCurve ic = new IntersectionCurve(polyline, pcurveA, pcurveB, null, null, null);
        return Collections.singletonList(ic);
    }

    /**
     * Reduce a dense polyline to approximately SAMPLES evenly-spaced points.
     */
    private List<Vec3> simplifyPolyline(List<Vec3> pts) {
        if (pts.size() <= SAMPLES * 2) {
            return new ArrayList<>(pts);
        }
        int step = pts.size() / SAMPLES;
        if (step < 1) {
            step = 1;
        }
        List<Vec3> result = new ArrayList<>();
        for (int i = 0; i < pts.size(); i += step) {
            result.add(pts.get(i));
        }
        return result;
    }

    /**
     * Build a parameter-domain curve on the cylinder surface.
     * Uses the cylindrical toParams() method which returns (theta, z).
     */
    private Pcurve2D buildCylinderPcurve(List<Vec3> pts, CylindricalSurface cyl) {
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : pts) {
            double[] pr = cyl.toParams(p);
            uv.add(new double[]{pr[0], pr[1]});
        }
        return new Pcurve2D(uv);
    }

    /**
     * Build a parameter-domain curve on the extruded surface.
     * Uses closestParam grid search since ExtrudedSurface does not provide
     * an analytic toParams method. Additionally refines by projecting back
     * along the extrusion direction when the initial estimate is close.
     */
    private Pcurve2D buildExtrudedPcurve(List<Vec3> pts, ExtrudedSurface extruded) {
        List<double[]> uv = new ArrayList<>();
        Vec3 extrusionDir = extruded.extrusionDir;
        double uMin = extruded.getUMin();
        double uMax = extruded.getUMax();

        for (Vec3 p : pts) {
            // Find the closest profile point parameter for the given 3D point
            double u = extruded.profile.closestParam(p, 50);
            u = Math.max(uMin, Math.min(uMax, u));
            Vec3 profilePt = extruded.profile.pointAt(u);

            // Compute v by projecting the offset back onto the extrusion direction
            double v = p.sub(profilePt).dot(extrusionDir);

            // Verify the reconstruction is close; if not, refine
            Vec3 reconstructed = profilePt.add(extrusionDir.mul(v));
            double error = p.distanceTo(reconstructed);
            if (error > 1e-3) {
                // Fall back to the inherited grid search
                double[] pr = extruded.closestParam(p, 30, 30);
                uv.add(new double[]{pr[0], pr[1]});
            } else {
                v = Math.max(extruded.getVMin(), Math.min(extruded.getVMax(), v));
                uv.add(new double[]{u, v});
            }
        }
        return new Pcurve2D(uv);
    }
}
