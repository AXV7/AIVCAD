package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.PlaneSurface;
import com.example.aiparamcad.layer3.modeling.geometry.curve.LineCurve;
import com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

public class PlanePlaneIntersector implements Intersector {

    private static final double EPS = 1e-7;

    @Override
    public List<IntersectionCurve> intersect(Face faceA, Face faceB) {
        PlaneSurface pa = (PlaneSurface) faceA.surface;
        PlaneSurface pb = (PlaneSurface) faceB.surface;

        Vec3 dir = pa.normal.cross(pb.normal);
        if (dir.length() < EPS) return Collections.emptyList();
        dir = dir.normalize();

        Vec3 pointOnLine = findPointOnLine(pa, pb, dir);
        if (pointOnLine == null) return Collections.emptyList();

        List<double[]> intervalsA = clipLineToFaceExact(pointOnLine, dir, faceA);
        List<double[]> intervalsB = clipLineToFaceExact(pointOnLine, dir, faceB);
        
        if (intervalsA.isEmpty() || intervalsB.isEmpty()) return Collections.emptyList();

        List<double[]> intersections = intersectIntervals(intervalsA, intervalsB);
        if (intersections.isEmpty()) return Collections.emptyList();

        List<IntersectionCurve> result = new ArrayList<>();
        for (double[] interval : intersections) {
            double t0 = interval[0], t1 = interval[1];
            if (t1 - t0 < EPS) continue;
            Vec3 p0 = pointOnLine.add(dir.mul(t0));
            Vec3 p1 = pointOnLine.add(dir.mul(t1));
            List<Vec3> polyline = Arrays.asList(p0, p1);
            Pcurve2D pcurveA = mapToPlaneParams(polyline, pa);
            Pcurve2D pcurveB = mapToPlaneParams(polyline, pb);
            LineCurve exactLine = new LineCurve(p0, p1);
            result.add(new IntersectionCurve(polyline, pcurveA, pcurveB, exactLine, null, null));
        }
        return result;
    }

    private Vec3 findPointOnLine(PlaneSurface pa, PlaneSurface pb, Vec3 dir) {
        Vec3 n1 = pa.normal, n2 = pb.normal;
        double d1 = n1.dot(pa.origin), d2 = n2.dot(pb.origin);
        Vec3 n3 = dir.cross(n1);
        double det = n1.dot(n2.cross(n3));
        if (Math.abs(det) < EPS) {
            return findPointOnLineAlternative(pa, pb, dir);
        }
        return n2.cross(n3).mul(d1).add(n3.cross(n1).mul(d2)).mul(1.0 / det);
    }
    
    private Vec3 findPointOnLineAlternative(PlaneSurface pa, PlaneSurface pb, Vec3 dir) {
        Vec3 n1 = pa.normal, n2 = pb.normal;
        double d1 = n1.dot(pa.origin), d2 = n2.dot(pb.origin);
        
        Vec3 cross = n1.cross(n2);
        double crossLenSq = cross.lengthSquared();
        
        if (crossLenSq < EPS * EPS) {
            return null;
        }
        
        double a = n1.dot(n1);
        double b = n1.dot(n2);
        double c = n2.dot(n2);
        double det2 = a * c - b * b;
        
        if (Math.abs(det2) < EPS) {
            return null;
        }
        
        double s = (c * d1 - b * d2) / det2;
        double t = (a * d2 - b * d1) / det2;
        
        return n1.mul(s).add(n2.mul(t));
    }

    private List<double[]> clipLineToFaceExact(Vec3 point, Vec3 dir, Face face) {
        List<Double> tVals = new ArrayList<>();
        
        for (Loop loop : face.getLoops()) {
            for (CoEdge ce : loop.getCoEdges()) {
                Edge edge = ce.edge;
                Vertex vStart = ce.reversed ? edge.end : edge.start;
                Vertex vEnd   = ce.reversed ? edge.start : edge.end;

                if (edge.curve instanceof LineCurve) {
                    Double t = intersectLineSegmentWithLine(vStart.point, vEnd.point, point, dir);
                    if (t != null) {
                        tVals.add(t);
                    }
                } else if (edge.curve instanceof CircleCurve) {
                    CircleCurve circle = (CircleCurve) edge.curve;
                    double paramStart = circle.parameterOf(vStart.point);
                    double paramEnd   = circle.parameterOf(vEnd.point);
                    
                    boolean isFullCircle = vStart.point.epsilonEquals(vEnd.point, 1e-7);
                    if (isFullCircle) {
                        paramStart = 0.0;
                        paramEnd = 2 * Math.PI;
                    } else {
                        if (paramEnd < paramStart) paramEnd += 2 * Math.PI;
                    }
                    
                    List<Double> ts = intersectCircleArcWithLineAll(circle, paramStart, paramEnd, point, dir);
                    tVals.addAll(ts);
                }
            }
        }
        
        if (tVals.isEmpty()) {
            boolean inFace = isPointInFace(point, face);
            if (inFace) {
                return Collections.singletonList(new double[]{Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY});
            } else {
                return Collections.emptyList();
            }
        }
        
        Collections.sort(tVals);
        List<Double> unique = new ArrayList<>();
        for (double t : tVals) {
            if (unique.isEmpty() || Math.abs(t - unique.get(unique.size()-1)) > EPS)
                unique.add(t);
        }
        
        List<double[]> intervals = new ArrayList<>();
        for (int i = 0; i < unique.size() - 1; i++) {
            double midT = (unique.get(i) + unique.get(i+1)) / 2;
            Vec3 midPt = point.add(dir.mul(midT));
            if (isPointInFace(midPt, face)) {
                intervals.add(new double[]{unique.get(i), unique.get(i+1)});
            }
        }
        
        return intervals;
    }
    
    private List<Double> intersectCircleArcWithLineAll(CircleCurve circle, double tStart, double tEnd, Vec3 linePt, Vec3 lineDir) {
        Vec3 xDir = circle.u;
        Vec3 yDir = circle.v;
        double R = circle.radius;

        Vec3 w = linePt.sub(circle.center);
        double wDotX = w.dot(xDir);
        double wDotY = w.dot(yDir);
        double dirDotX = lineDir.dot(xDir);
        double dirDotY = lineDir.dot(yDir);

        double a = dirDotX * dirDotX + dirDotY * dirDotY;
        if (Math.abs(a) < EPS) return Collections.emptyList();
        
        double b = 2 * (wDotX * dirDotX + wDotY * dirDotY);
        double c = wDotX * wDotX + wDotY * wDotY - R * R;
        double disc = b * b - 4 * a * c;
        
        if (disc < -EPS) return Collections.emptyList();
        if (disc < 0) disc = 0;
        disc = Math.sqrt(disc);
        
        List<Double> result = new ArrayList<>();
        double u1 = (-b - disc) / (2 * a);
        double u2 = (-b + disc) / (2 * a);
        
        for (double u : new double[]{u1, u2}) {
            Vec3 inter = linePt.add(lineDir.mul(u));
            Vec3 rel = inter.sub(circle.center);
            double angle = Math.atan2(rel.dot(yDir), rel.dot(xDir));
            if (angle < 0) angle += 2 * Math.PI;
            
            double ang = angle;
            if (ang < tStart) ang += 2*Math.PI;
            
            if (ang >= tStart - EPS && ang <= tEnd + EPS) {
                result.add(u);
            }
        }
        
        return result;
    }

    private Double intersectLineSegmentWithLine(Vec3 a, Vec3 b, Vec3 linePt, Vec3 lineDir) {
        Vec3 ab = b.sub(a);
        Vec3 cross = ab.cross(lineDir);
        if (cross.length() < EPS) {
            Vec3 ac = a.sub(linePt);
            if (ac.cross(lineDir).length() < EPS) {
                Vec3 mid = a.add(b).mul(0.5);
                return mid.sub(linePt).dot(lineDir);
            }
            return null;
        }
        Vec3 ac = a.sub(linePt);
        double t = ac.cross(ab).dot(cross) / cross.lengthSquared();
        double s = ac.cross(lineDir).dot(cross) / cross.lengthSquared();
        if (s >= -EPS && s <= 1.0 + EPS) {
            return t;
        }
        return null;
    }

    private Double intersectCircleArcWithLine(CircleCurve circle, double tStart, double tEnd, Vec3 linePt, Vec3 lineDir) {
        Vec3 xDir = circle.u;
        Vec3 yDir = circle.v;
        double R = circle.radius;

        Vec3 w = linePt.sub(circle.center);
        double wDotX = w.dot(xDir);
        double wDotY = w.dot(yDir);
        double dirDotX = lineDir.dot(xDir);
        double dirDotY = lineDir.dot(yDir);

        double a = dirDotX * dirDotX + dirDotY * dirDotY;
        if (Math.abs(a) < EPS) {
            return null;
        }
        
        double b = 2 * (wDotX * dirDotX + wDotY * dirDotY);
        double c = wDotX * wDotX + wDotY * wDotY - R * R;
        double disc = b * b - 4 * a * c;
        
        if (disc < -EPS) {
            return null;
        }
        if (disc < 0) disc = 0;
        disc = Math.sqrt(disc);
        
        List<Double> candidates = new ArrayList<>();
        double u1 = (-b - disc) / (2 * a);
        double u2 = (-b + disc) / (2 * a);
        
        for (double u : new double[]{u1, u2}) {
            Vec3 inter = linePt.add(lineDir.mul(u));
            Vec3 rel = inter.sub(circle.center);
            double angle = Math.atan2(rel.dot(yDir), rel.dot(xDir));
            if (angle < 0) angle += 2 * Math.PI;
            
            double tS = tStart;
            double tE = tEnd;
            
            double ang = angle;
            if (ang < tS) ang += 2*Math.PI;
            
            boolean inRange = (ang >= tS - EPS && ang <= tE + EPS);
            
            if (inRange) {
                candidates.add(u);
            }
        }
        
        if (candidates.isEmpty()) {
            return null;
        }
        
        return candidates.get(0);
    }

    private boolean isPointInFace(Vec3 pt, Face face) {
        if (!(face.surface instanceof PlaneSurface)) return false;
        PlaneSurface plane = (PlaneSurface) face.surface;
        
        Vec3 rel = pt.sub(plane.origin);
        double distToPlane = Math.abs(rel.dot(plane.normal));
        if (distToPlane > EPS) return false;
        
        double u = rel.dot(plane.uDir);
        double v = rel.dot(plane.vDir);

        boolean isCircularFace = (face.getLoops().size() == 1 &&
                                  face.getLoops().get(0).getCoEdges().size() == 1 &&
                                  face.getLoops().get(0).getCoEdges().get(0).edge.curve instanceof CircleCurve);

        if (isCircularFace) {
            CoEdge ce = face.getLoops().get(0).getCoEdges().get(0);
            CircleCurve circle = (CircleCurve) ce.edge.curve;
            double distToCenter = pt.distanceTo(circle.center);
            return distToCenter <= circle.radius + EPS;
        }

        int crossings = 0;
        for (Loop loop : face.getLoops()) {
            List<Vec2> poly = buildLoopPolygon2D(loop, plane);
            for (int i = 0; i < poly.size(); i++) {
                Vec2 a = poly.get(i);
                Vec2 b = poly.get((i + 1) % poly.size());
                if ((a.v > v) != (b.v > v)) {
                    double intersectU = a.u + (b.u - a.u) * (v - a.v) / (b.v - a.v);
                    if (u < intersectU) crossings++;
                }
            }
        }
        return (crossings % 2 == 1);
    }

    private List<Vec2> buildLoopPolygon2D(Loop loop, PlaneSurface plane) {
        List<Vec2> poly = new ArrayList<>();
        for (CoEdge ce : loop.getCoEdges()) {
            Edge edge = ce.edge;
            List<Vec3> points = sampleEdge(edge, ce.reversed);
            for (Vec3 p : points) {
                Vec3 rel = p.sub(plane.origin);
                poly.add(new Vec2(rel.dot(plane.uDir), rel.dot(plane.vDir)));
            }
        }
        return poly;
    }

    private List<Vec3> sampleEdge(Edge edge, boolean reversed) {
        List<Vec3> pts = new ArrayList<>();
        if (edge.curve instanceof CircleCurve) {
            CircleCurve c = (CircleCurve) edge.curve;
            double start = c.parameterOf(edge.start.point);
            double end = c.parameterOf(edge.end.point);
            if (end < start) end += 2 * Math.PI;
            int n = 64; // 足够密度
            for (int i = 0; i <= n; i++) {
                double t = start + (end - start) * i / n;
                pts.add(c.pointAt(t));
            }
        } else {
            pts.add(edge.start.point);
            pts.add(edge.end.point);
        }
        if (reversed) Collections.reverse(pts);
        return pts;
    }

    private List<double[]> intersectIntervals(List<double[]> listA, List<double[]> listB) {
        List<double[]> res = new ArrayList<>();
        for (double[] a : listA) {
            for (double[] b : listB) {
                double start = Math.max(a[0], b[0]);
                double end = Math.min(a[1], b[1]);
                if (end - start > EPS) res.add(new double[]{start, end});
            }
        }
        return res;
    }

    private Pcurve2D mapToPlaneParams(List<Vec3> points, PlaneSurface plane) {
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : points) {
            Vec3 rel = p.sub(plane.origin);
            uv.add(new double[]{rel.dot(plane.uDir), rel.dot(plane.vDir)});
        }
        return new Pcurve2D(uv);
    }

    private static class Vec2 {
        double u, v;
        Vec2(double u, double v) { this.u = u; this.v = v; }
    }
}