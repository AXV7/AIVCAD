package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 平面-球面求交器。
 * 平面与球面的交线始终是圆（或点，或为空）。
 */
public class PlaneSphereIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int CIRCLE_SAMPLES = 64;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        PlaneSurface plane;
        SphereSurface sphere;

        if (faceA.surface instanceof PlaneSurface && faceB.surface instanceof SphereSurface) {
            plane = (PlaneSurface) faceA.surface;
            sphere = (SphereSurface) faceB.surface;
        } else if (faceA.surface instanceof SphereSurface && faceB.surface instanceof PlaneSurface) {
            plane = (PlaneSurface) faceB.surface;
            sphere = (SphereSurface) faceA.surface;
        } else {
            return Collections.emptyList();
        }

        double dist = Math.abs(plane.signedDistanceTo(sphere.center));
        if (dist > sphere.radius + EPS) return Collections.emptyList();

        double circleRadius = Math.sqrt(Math.max(0, sphere.radius * sphere.radius - dist * dist));
        if (circleRadius < EPS) return Collections.emptyList(); // tangent = point
        Vec3 circleCenter = plane.project(sphere.center);
        CircleCurve circle = new CircleCurve(circleCenter, circleRadius, plane.normal);

        List<Vec3> polyline = circle.discretize(CIRCLE_SAMPLES);
        Pcurve2D pcurveA = buildPcurve(polyline, plane);
        Pcurve2D pcurveB = buildSpherePcurve(polyline, sphere);

        IntersectionCurve ic = new IntersectionCurve(polyline, pcurveA, pcurveB, circle, null, null);
        return Collections.singletonList(ic);
    }

    private Pcurve2D buildPcurve(List<Vec3> pts, PlaneSurface plane) {
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : pts) {
            double[] pr = plane.toParams(p);
            uv.add(new double[]{pr[0], pr[1]});
        }
        return new Pcurve2D(uv);
    }

    private Pcurve2D buildSpherePcurve(List<Vec3> pts, SphereSurface sphere) {
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : pts) {
            double[] pr = sphere.toParams(p);
            uv.add(new double[]{pr[0], pr[1]});
        }
        return new Pcurve2D(uv);
    }
}
