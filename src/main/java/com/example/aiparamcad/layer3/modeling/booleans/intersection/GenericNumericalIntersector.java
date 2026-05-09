package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 通用数值求交器，处理未注册解析求交器的曲面组合。
 * 使用数值追踪沿交线推进来找到两个曲面之间的交线。
 */
public class GenericNumericalIntersector implements Intersector {

    private static final int SAMPLES = 64;
    private final NumericalIntersector numerical = new NumericalIntersector();

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        Surface sA = faceA.surface;
        Surface sB = faceB.surface;

        List<Vec3> seeds = numerical.findSeeds(sA, sB);
        if (seeds.isEmpty()) return Collections.emptyList();

        List<Vec3> tracePts = numerical.trace(sA, sB, seeds);
        if (tracePts.size() < 2) return Collections.emptyList();

        List<Vec3> polyline = simplifyPolyline(tracePts);

        Pcurve2D pcurveA = buildPcurve(polyline, sA);
        Pcurve2D pcurveB = buildPcurve(polyline, sB);

        IntersectionCurve ic = new IntersectionCurve(polyline, pcurveA, pcurveB, null, null, null);
        return Collections.singletonList(ic);
    }

    private List<Vec3> simplifyPolyline(List<Vec3> pts) {
        if (pts.size() <= SAMPLES * 2) return pts;
        int step = pts.size() / SAMPLES;
        List<Vec3> result = new ArrayList<>();
        for (int i = 0; i < pts.size(); i += Math.max(1, step)) {
            result.add(pts.get(i));
        }
        return result;
    }

    private Pcurve2D buildPcurve(List<Vec3> pts, Surface surface) {
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : pts) {
            double[] pr;
            if (surface instanceof PlaneSurface) pr = ((PlaneSurface) surface).toParams(p);
            else if (surface instanceof CylindricalSurface) pr = ((CylindricalSurface) surface).toParams(p);
            else if (surface instanceof ConicalSurface) pr = ((ConicalSurface) surface).toParams(p);
            else if (surface instanceof SphereSurface) pr = ((SphereSurface) surface).toParams(p);
            else if (surface instanceof ToroidalSurface) pr = ((ToroidalSurface) surface).toParams(p);
            else if (surface instanceof ExtrudedSurface) pr = ((ExtrudedSurface) surface).toParams(p);
            else if (surface instanceof NURBSSurface) pr = surface.closestParam(p, 30, 30);
            else pr = surface.closestParam(p, 30, 30);
            uv.add(new double[]{pr[0], pr[1]});
        }
        return new Pcurve2D(uv);
    }
}
