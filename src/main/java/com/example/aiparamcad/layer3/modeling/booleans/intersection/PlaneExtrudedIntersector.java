package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * Plane-ExtrudedSurface intersector.
 *
 * An extruded surface is defined by a profile curve swept along an extrusion direction.
 * The intersection of a plane with an extruded surface can be found by:
 *
 *   1. Sample the profile curve at N points.
 *   2. For each profile point, the extruded line is: profilePoint(u) + v * extrusionDir.
 *   3. Solve for v where this line intersects the plane:
 *        plane.signedDistanceTo(profilePoint(u) + v * extrusionDir) = 0
 *      => v = -(profilePoint(u) - planeOrigin).dot(planeNormal) / extrusionDir.dot(planeNormal)
 *   4. If v is within the v-range of the extruded surface, it is a valid intersection point.
 *   5. Connect adjacent valid intersection points to form polyline segments.
 *   6. Build Pcurve2D for both surfaces.
 */
public class PlaneExtrudedIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int PROFILE_SAMPLES = 128;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        PlaneSurface plane;
        ExtrudedSurface extruded;

        if (faceA.surface instanceof PlaneSurface && faceB.surface instanceof ExtrudedSurface) {
            plane = (PlaneSurface) faceA.surface;
            extruded = (ExtrudedSurface) faceB.surface;
        } else if (faceA.surface instanceof ExtrudedSurface && faceB.surface instanceof PlaneSurface) {
            plane = (PlaneSurface) faceB.surface;
            extruded = (ExtrudedSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }

        return intersectPlaneExtruded(plane, extruded);
    }

    private List<IntersectionCurve> intersectPlaneExtruded(PlaneSurface plane, ExtrudedSurface extruded) {
        // Check for degenerate case: extrusion direction parallel to plane
        double denom = extruded.extrusionDir.dot(plane.normal);
        if (Math.abs(denom) < EPS) {
            // Extrusion direction lies in the plane. Check if the profile lies in the plane.
            // Sample the profile to determine if any points are on the plane.
            return intersectParallelCase(plane, extruded);
        }

        double uMin = extruded.getUMin();
        double uMax = extruded.getUMax();
        double vMin = extruded.getVMin();
        double vMax = extruded.getVMax();
        double du = (uMax - uMin) / PROFILE_SAMPLES;

        List<Vec3> polyline = new ArrayList<>();
        List<double[]> pcurvePlane = new ArrayList<>();
        List<double[]> pcurveExtruded = new ArrayList<>();

        for (int i = 0; i <= PROFILE_SAMPLES; i++) {
            double u = uMin + i * du;
            Vec3 profilePt = extruded.profile.pointAt(u);
            double numerator = -(profilePt.sub(plane.origin).dot(plane.normal));
            double v = numerator / denom;

            if (v >= vMin - EPS && v <= vMax + EPS) {
                // Clamp v to valid range for boundary points
                v = Math.max(vMin, Math.min(vMax, v));
                Vec3 pt = profilePt.add(extruded.extrusionDir.mul(v));

                polyline.add(pt);

                // Plane pcurve
                Vec3 rel = pt.sub(plane.origin);
                double pu = rel.dot(plane.uDir);
                double pv_coord = rel.dot(plane.vDir);
                pcurvePlane.add(new double[]{pu, pv_coord});

                // Extruded pcurve
                pcurveExtruded.add(new double[]{u, v});
            }
        }

        if (polyline.size() < 2) {
            return Collections.emptyList();
        }

        Pcurve2D pcA = new Pcurve2D(pcurvePlane);
        Pcurve2D pcB = new Pcurve2D(pcurveExtruded);

        IntersectionCurve ic = new IntersectionCurve(polyline, pcA, pcB, null, null, null);
        return Collections.singletonList(ic);
    }

    /**
     * Handle the case where the extrusion direction is parallel to the plane.
     * In this case, only points of the profile that lie in the plane contribute to the intersection.
     * The intersection curve is a copy of the profile (or portions thereof) lying in the plane.
     */
    private List<IntersectionCurve> intersectParallelCase(PlaneSurface plane, ExtrudedSurface extruded) {
        double uMin = extruded.getUMin();
        double uMax = extruded.getUMax();
        double du = (uMax - uMin) / PROFILE_SAMPLES;

        List<Vec3> polyline = new ArrayList<>();
        List<double[]> pcurvePlane = new ArrayList<>();
        List<double[]> pcurveExtruded = new ArrayList<>();

        for (int i = 0; i <= PROFILE_SAMPLES; i++) {
            double u = uMin + i * du;
            Vec3 profilePt = extruded.profile.pointAt(u);

            // Check if the profile point is on the plane (distance near zero)
            double dist = plane.signedDistanceTo(profilePt);
            if (Math.abs(dist) < EPS) {
                // For the extruded surface, any v within range produces the same point
                // Use vMid as a representative parameter
                double vMid = (extruded.getVMin() + extruded.getVMax()) * 0.5;

                polyline.add(profilePt);

                Vec3 rel = profilePt.sub(plane.origin);
                pcurvePlane.add(new double[]{rel.dot(plane.uDir), rel.dot(plane.vDir)});
                pcurveExtruded.add(new double[]{u, vMid});
            }
        }

        if (polyline.size() < 2) {
            return Collections.emptyList();
        }

        Pcurve2D pcA = new Pcurve2D(pcurvePlane);
        Pcurve2D pcB = new Pcurve2D(pcurveExtruded);

        IntersectionCurve ic = new IntersectionCurve(polyline, pcA, pcB, null, null, null);
        return Collections.singletonList(ic);
    }
}
