package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 球面-球面求交器。
 * 两个球面的交线始终是圆（或点，或为空）。
 * 交线所在平面垂直于两球心连线。
 */
public class SphereSphereIntersector implements Intersector {

    private static final double EPS = 1e-7;
    private static final int CIRCLE_SAMPLES = 64;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        if (!(faceA.surface instanceof SphereSurface) || !(faceB.surface instanceof SphereSurface)) {
            return Collections.emptyList();
        }

        SphereSurface s1 = (SphereSurface) faceA.surface;
        SphereSurface s2 = (SphereSurface) faceB.surface;

        double d = s1.center.distanceTo(s2.center);
        if (d < EPS) return Collections.emptyList(); // 同心

        double r1 = s1.radius, r2 = s2.radius;
        if (d > r1 + r2 + EPS || d < Math.abs(r1 - r2) - EPS) {
            return Collections.emptyList(); // 不相交
        }

        // 交线圆的圆心在两球心连线上
        double x = (d * d + r1 * r1 - r2 * r2) / (2 * d);
        double h = Math.sqrt(Math.max(0, r1 * r1 - x * x));
        if (h < EPS) return Collections.emptyList(); // 相切

        Vec3 axis = s2.center.sub(s1.center).normalize();
        Vec3 circleCenter = s1.center.add(axis.mul(x));

        CircleCurve circle = new CircleCurve(circleCenter, h, axis);

        List<Vec3> polyline = circle.discretize(CIRCLE_SAMPLES);
        Pcurve2D pcurveA = buildSpherePcurve(polyline, s1);
        Pcurve2D pcurveB = buildSpherePcurve(polyline, s2);

        IntersectionCurve ic = new IntersectionCurve(polyline, pcurveA, pcurveB, circle, null, null);
        return Collections.singletonList(ic);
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
