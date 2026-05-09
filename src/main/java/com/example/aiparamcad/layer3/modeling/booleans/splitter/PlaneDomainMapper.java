package com.example.aiparamcad.layer3.modeling.booleans.splitter;

import com.example.aiparamcad.layer3.modeling.geometry.surface.PlaneSurface;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer3.modeling.booleans.intersection.Pcurve2D;

import java.util.List;
import java.util.ArrayList;

public class PlaneDomainMapper implements DomainMapper {
    private final PlaneSurface plane;

    public PlaneDomainMapper(PlaneSurface plane) {
        this.plane = plane;
    }

    @Override
    public double[] toParams(Vec3 point) {
        Vec3 rel = point.sub(plane.origin);
        double u = rel.dot(plane.uDir);
        double v = rel.dot(plane.vDir);
        return new double[]{u, v};
    }

    @Override
    public Vec3 to3D(double u, double v) {
        return plane.origin.add(plane.uDir.mul(u)).add(plane.vDir.mul(v));
    }

    @Override
    public List<double[]> loopToPolygon(Loop loop) {
        List<double[]> poly = new ArrayList<>();
        for (CoEdge ce : loop.getCoEdges()) {
            // 采样拉直曲线段以获得二维多边形顶点（简化：只取起点和终点，但对弯曲边需要更密采样）
            List<double[]> edgePts = edgeToPcurve(ce.edge, ce.reversed);
            if (poly.isEmpty()) {
                poly.addAll(edgePts);
            } else {
                // 避免重复点：跳过第一个点（与上一个终点相同），加入剩余点
                if (edgePts.size() > 0) {
                    poly.addAll(edgePts.subList(1, edgePts.size()));
                }
            }
        }
        return poly;
    }

    @Override
    public List<double[]> edgeToPcurve(Edge edge, boolean reversed) {
        // 将边的三维点投影到平面参数域
        List<Vec3> pts = sampleEdge3D(edge);
        if (reversed) {
            java.util.Collections.reverse(pts);
        }
        List<double[]> uvPts = new ArrayList<>();
        for (Vec3 pt : pts) {
            uvPts.add(toParams(pt));
        }
        return uvPts;
    }

    /** 采样一条边的三维点（直线取端点，圆弧采样32点） */
    private List<Vec3> sampleEdge3D(Edge edge) {
        List<Vec3> pts = new ArrayList<>();
        if (edge.curve instanceof com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve) {
            // 圆边采样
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
            // 直线或其他曲线，简单取起点终点
            pts.add(edge.start.point);
            pts.add(edge.end.point);
        }
        return pts;
    }
}