package com.example.aiparamcad.layer3.modeling.booleans.splitter;

import com.example.aiparamcad.layer3.modeling.geometry.surface.CylindricalSurface;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer3.modeling.booleans.intersection.Pcurve2D;

import java.util.*;

public class CylinderDomainMapper implements DomainMapper {
    private final CylindricalSurface cyl;

    public CylinderDomainMapper(CylindricalSurface cyl) {
        this.cyl = cyl;
    }

    @Override
    public double[] toParams(Vec3 point) {
        Vec3 rel = point.sub(cyl.axisOrigin);
        double z = rel.dot(cyl.axisDirection);
        Vec3 radial = rel.sub(cyl.axisDirection.mul(z));
        double len = radial.length();
        if (len < 1e-12) {
            // 点在轴上，角度任意，暂取0
            return new double[]{0.0, z};
        }
        double theta = Math.atan2(radial.dot(cyl.vDir), radial.dot(cyl.uDir));
        if (theta < 0) theta += 2 * Math.PI;
        return new double[]{theta, z};
    }

    @Override
    public Vec3 to3D(double theta, double z) {
        return cyl.axisOrigin.add(cyl.axisDirection.mul(z))
                .add(cyl.uDir.mul(cyl.radius * Math.cos(theta)))
                .add(cyl.vDir.mul(cyl.radius * Math.sin(theta)));
    }

    @Override
    public List<double[]> loopToPolygon(Loop loop) {
        // 原理同平面，但必须注意θ的周期性：将所有点调整到同一周期区间
        List<double[]> raw = new ArrayList<>();
        for (CoEdge ce : loop.getCoEdges()) {
            List<double[]> edgePts = edgeToPcurve(ce.edge, ce.reversed);
            if (raw.isEmpty()) {
                raw.addAll(edgePts);
            } else {
                raw.addAll(edgePts.subList(1, edgePts.size()));
            }
        }
        // 调整使得连续点之间θ跳变不超过π，保持在同一周期
        return adjustThetaContinuity(raw);
    }

    @Override
    public List<double[]> edgeToPcurve(Edge edge, boolean reversed) {
        List<Vec3> pts3D = sampleEdge3D(edge);
        if (reversed) java.util.Collections.reverse(pts3D);
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : pts3D) uv.add(toParams(p));
        return adjustThetaContinuity(uv);
    }

    private List<Vec3> sampleEdge3D(Edge edge) {
        List<Vec3> pts = new ArrayList<>();
        if (edge.curve instanceof com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve) {
            com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve circle = (com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve) edge.curve;
            double startAngle = circle.parameterOf(edge.start.point);
            double endAngle = circle.parameterOf(edge.end.point);
            if (startAngle > endAngle) endAngle += 2 * Math.PI;
            int n = 32;
            for (int i = 0; i <= n; i++) {
                double angle = startAngle + (endAngle - startAngle) * i / n;
                Vec3 pt = circle.center.add(circle.u.mul(circle.radius * Math.cos(angle)))
                        .add(circle.v.mul(circle.radius * Math.sin(angle)));
                pts.add(pt);
            }
        } else {
            pts.add(edge.start.point);
            pts.add(edge.end.point);
        }
        return pts;
    }

    /** 调整θ序列使其连续（无2π跳跃） */
    private List<double[]> adjustThetaContinuity(List<double[]> points) {
        if (points.size() < 2) return points;
        List<double[]> adjusted = new ArrayList<>();
        adjusted.add(points.get(0));
        double cumulativeShift = 0;
        double prevTheta = points.get(0)[0];
        for (int i = 1; i < points.size(); i++) {
            double theta = points.get(i)[0];
            double diff = theta - prevTheta;
            if (diff > Math.PI) {
                cumulativeShift -= 2 * Math.PI;
            } else if (diff < -Math.PI) {
                cumulativeShift += 2 * Math.PI;
            }
            double newTheta = theta + cumulativeShift;
            adjusted.add(new double[]{newTheta, points.get(i)[1]});
            prevTheta = theta;
        }
        return adjusted;
    }
}