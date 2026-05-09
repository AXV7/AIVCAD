package com.example.aiparamcad.layer3.modeling.booleans.selection;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;

import java.util.*;

public class PatchClassifier {

    private static final double EPS_RAY = 1e-6;
    private static final Vec3[] RAY_DIRS = {
            new Vec3(1.0, 0.3, 0.1).normalize(),
            new Vec3(-0.5, 0.8, 0.2).normalize(),
            new Vec3(0.2, -0.6, 0.7).normalize()
    };

    public boolean isInside(Face patch, Shell another) {
        Vec3 samplePt = samplePointInsideFace(patch);
        // 将采样点向实体内部偏移微小量，避免落在边界上导致射线投射歧义
        Vec3 inward = inwardDirection(patch, samplePt);
        Vec3 offsetPt = samplePt.add(inward.mul(EPS_RAY));
        int insideVotes = 0;
        for (Vec3 dir : RAY_DIRS) {
            int hits = rayCastCount(offsetPt, dir, another);
            if (hits % 2 == 1) {
                insideVotes++;
            }
        }
        return insideVotes > RAY_DIRS.length / 2;
    }

    /** 计算面上一点指向实体内部的单位方向（与面法向相反） */
    private static Vec3 inwardDirection(Face face, Vec3 pt) {
        Vec3 surfNormal = surfaceNormalAt(face.surface, pt);
        return face.isSameSense() ? surfNormal.negate() : surfNormal;
    }

    /** 获取曲面上一点的法向 */
    private static Vec3 surfaceNormalAt(Surface surface, Vec3 pt) {
        if (surface instanceof CylindricalSurface cs) {
            double[] uv = cs.toParams(pt);
            return cs.normalAt(uv[0], uv[1]);
        }
        if (surface instanceof PlaneSurface ps) {
            double[] uv = ps.toParams(pt);
            return ps.normalAt(uv[0], uv[1]);
        }
        if (surface instanceof ConicalSurface cs) {
            double[] uv = cs.toParams(pt);
            return cs.normalAt(uv[0], uv[1]);
        }
        if (surface instanceof SphereSurface ss) {
            double[] uv = ss.toParams(pt);
            return ss.normalAt(uv[0], uv[1]);
        }
        if (surface instanceof ToroidalSurface ts) {
            double[] uv = ts.toParams(pt);
            return ts.normalAt(uv[0], uv[1]);
        }
        if (surface instanceof ExtrudedSurface es) {
            double[] uv = es.toParams(pt);
            return es.normalAt(uv[0], uv[1]);
        }
        // NURBSSurface 及其他：使用 (0,0) 处法向近似
        return surface.normalAt(0, 0);
    }

    private Vec3 samplePointInsideFace(Face face) {
        Surface surface = face.surface;
        if (surface instanceof CylindricalSurface) {
            CylindricalSurface cyl = (CylindricalSurface) surface;
            double zMin = Double.POSITIVE_INFINITY, zMax = Double.NEGATIVE_INFINITY;
            double tMin = Double.POSITIVE_INFINITY, tMax = Double.NEGATIVE_INFINITY;
            for (Loop loop : face.getLoops()) {
                for (CoEdge ce : loop.getCoEdges()) {
                    Vec3 p = ce.start().point;
                    double z = p.sub(cyl.axisOrigin).dot(cyl.axisDirection);
                    zMin = Math.min(zMin, z);
                    zMax = Math.max(zMax, z);
                    double[] uv = cyl.toParams(p);
                    tMin = Math.min(tMin, uv[0]);
                    tMax = Math.max(tMax, uv[0]);
                }
            }
            double zMid = (zMin + zMax) / 2.0;
            double theta = (tMin + tMax) / 2.0;
            return cyl.pointAt(theta, zMid);
        }

        // 平面或其它：取外环顶点平均
        List<Loop> loops = face.getLoops();
        if (loops.isEmpty()) return Vec3.ZERO;

        Loop outerLoop = loops.get(0);
        Vec3 sum = Vec3.ZERO;
        int count = 0;
        for (CoEdge ce : outerLoop.getCoEdges()) {
            sum = sum.add(ce.start().point);
            count++;
        }
        if (count == 0) return Vec3.ZERO;
        Vec3 centroid = sum.mul(1.0 / count);

        // 如果有内环（孔），质心可能落在孔内，需偏移到有效区域
        if (loops.size() > 1 && surface instanceof PlaneSurface) {
            PlaneSurface plane = (PlaneSurface) surface;
            boolean insideHole = isPointInsideAnyInnerLoop(centroid, loops, plane);
            if (insideHole) {
                // 向外环的一个顶点方向偏移，直到离开所有内环
                List<CoEdge> outerCoEdges = outerLoop.getCoEdges();
                Vec3 outerPt = outerCoEdges.get(0).start().point;
                Vec3 dir = outerPt.sub(centroid);
                double totalDist = dir.length();
                if (totalDist < 1e-9 && outerCoEdges.size() > 1) {
                    outerPt = outerCoEdges.get(1).start().point;
                    dir = outerPt.sub(centroid);
                    totalDist = dir.length();
                }
                if (totalDist > 1e-9) {
                    dir = dir.mul(1.0 / totalDist);
                    // 二分搜索：找到离开孔边界后的第一个有效点
                    double lo = 0, hi = totalDist;
                    for (int iter = 0; iter < 20; iter++) {
                        double mid = (lo + hi) / 2.0;
                        Vec3 candidate = centroid.add(dir.mul(mid));
                        if (isPointInsideAnyInnerLoop(candidate, loops, plane)) {
                            lo = mid;
                        } else {
                            hi = mid;
                        }
                    }
                    // 向外多偏移 10%，确保采样点远离内环边界
                    double safeDist = hi + (totalDist - hi) * 0.1;
                    if (safeDist > totalDist) safeDist = totalDist * 0.95;
                    return centroid.add(dir.mul(safeDist));
                }
            }
        }
        return centroid;
    }

    /** 判断点是否在面的任一内环（孔）内 */
    private boolean isPointInsideAnyInnerLoop(Vec3 pt, List<Loop> loops, PlaneSurface plane) {
        Vec3[] uv = buildPlaneUVAxes(plane.normal);
        double px = pt.sub(plane.origin).dot(uv[0]);
        double py = pt.sub(plane.origin).dot(uv[1]);
        for (int i = 1; i < loops.size(); i++) {
            Loop inner = loops.get(i);
            if (pointInLoop2D(px, py, inner, plane.origin, uv[0], uv[1])) {
                return true;
            }
        }
        return false;
    }

    private int rayCastCount(Vec3 origin, Vec3 dir, Shell shell) {
        int count = 0;
        for (Face face : shell.getFaces()) {
            List<Double> ts = intersectRayFace(origin, dir, face);
            for (double t : ts) {
                if (t > EPS_RAY) {
                    Vec3 hit = origin.add(dir.mul(t));
                    if (isHitInsideFace(hit, face)) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private List<Double> intersectRayFace(Vec3 o, Vec3 d, Face face) {
        Surface surface = face.surface;
        if (surface instanceof PlaneSurface) {
            return intersectRayPlane(o, d, (PlaneSurface) surface);
        } else if (surface instanceof CylindricalSurface) {
            return intersectRayCylinder(o, d, (CylindricalSurface) surface);
        } else if (surface instanceof SphereSurface) {
            return intersectRaySphere(o, d, (SphereSurface) surface);
        } else if (surface instanceof ConicalSurface) {
            return intersectRayCone(o, d, (ConicalSurface) surface);
        } else if (surface instanceof ToroidalSurface) {
            return intersectRayTorus(o, d, (ToroidalSurface) surface);
        } else if (surface instanceof ExtrudedSurface) {
            return intersectRayExtruded(o, d, (ExtrudedSurface) surface);
        }
        return Collections.emptyList();
    }

    private boolean isHitInsideFace(Vec3 hit, Face face) {
        Surface surface = face.surface;
        if (surface instanceof PlaneSurface) {
            return isInsidePlaneFace(hit, face, (PlaneSurface) surface);
        } else if (surface instanceof CylindricalSurface) {
            return isInsideCylFace(hit, face, (CylindricalSurface) surface);
        } else if (surface instanceof SphereSurface) {
            return isInsideSphericalFace(hit, face, (SphereSurface) surface);
        } else if (surface instanceof ConicalSurface) {
            return isInsideConicalFace(hit, face, (ConicalSurface) surface);
        } else if (surface instanceof ToroidalSurface) {
            return isInsideToroidalFace(hit, face, (ToroidalSurface) surface);
        } else if (surface instanceof ExtrudedSurface) {
            return isInsideExtrudedFace(hit, face, (ExtrudedSurface) surface);
        }
        return true;
    }

    // ── Plane ──

    private List<Double> intersectRayPlane(Vec3 o, Vec3 d, PlaneSurface p) {
        double denom = p.normal.dot(d);
        if (Math.abs(denom) < EPS_RAY) return Collections.emptyList();
        double t = p.origin.sub(o).dot(p.normal) / denom;
        return t > EPS_RAY ? Collections.singletonList(t) : Collections.emptyList();
    }

    // ── Cylinder ──

    private List<Double> intersectRayCylinder(Vec3 o, Vec3 d, CylindricalSurface c) {
        Vec3 ax = c.axisDirection;
        Vec3 dp = o.sub(c.axisOrigin);
        Vec3 dPerp = d.sub(ax.mul(d.dot(ax)));
        Vec3 oPerp = dp.sub(ax.mul(dp.dot(ax)));
        double a = dPerp.dot(dPerp);
        if (a < EPS_RAY) return Collections.emptyList();
        double b = 2 * oPerp.dot(dPerp);
        double cc = oPerp.dot(oPerp) - c.radius * c.radius;
        double disc = b * b - 4 * a * cc;
        if (disc < 0) return Collections.emptyList();
        double sq = Math.sqrt(disc);
        return filterByZRange(o, d, ax, c.axisOrigin, c.zMin, c.zMax,
                (-b - sq) / (2 * a), (-b + sq) / (2 * a));
    }

    // ── Sphere: |o + t*d - center|² = radius² ──

    private List<Double> intersectRaySphere(Vec3 o, Vec3 d, SphereSurface s) {
        Vec3 oc = o.sub(s.center);
        double a = d.dot(d);
        double b = 2 * oc.dot(d);
        double c = oc.dot(oc) - s.radius * s.radius;
        double disc = b * b - 4 * a * c;
        if (disc < 0) return Collections.emptyList();
        double sq = Math.sqrt(disc);
        double t1 = (-b - sq) / (2 * a);
        double t2 = (-b + sq) / (2 * a);
        List<Double> result = new ArrayList<>();
        if (t1 > EPS_RAY) {
            Vec3 hit = o.add(d.mul(t1));
            double[] uv = s.toParams(hit);
            if (s.isParamInDomain(uv[0], uv[1])) result.add(t1);
        }
        if (t2 > EPS_RAY) {
            Vec3 hit = o.add(d.mul(t2));
            double[] uv = s.toParams(hit);
            if (s.isParamInDomain(uv[0], uv[1])) result.add(t2);
        }
        return result;
    }

    // ── Cone: |perp| = r(h) ──

    private List<Double> intersectRayCone(Vec3 o, Vec3 d, ConicalSurface cone) {
        Vec3 ax = cone.axisDirection;
        Vec3 ao = cone.axisOrigin;
        double height = cone.height;
        double rBase = cone.baseRadius;
        double drdh = (cone.topRadius - rBase) / height; // dr/dh

        double h0 = o.sub(ao).dot(ax);     // ray origin height along axis
        double hd = d.dot(ax);              // height change per t

        Vec3 perpO = o.sub(ao).sub(ax.mul(h0));  // perpendicular component at origin
        Vec3 perpD = d.sub(ax.mul(hd));          // perpendicular component of direction

        // Equation: |perpO + t*perpD|² = (rBase + drdh*(h0 + t*hd))²
        double a = perpD.dot(perpD) - drdh * drdh * hd * hd;
        double b = 2 * (perpO.dot(perpD) - drdh * (rBase + drdh * h0) * hd);
        double c = perpO.dot(perpO) - (rBase + drdh * h0) * (rBase + drdh * h0);

        double disc = b * b - 4 * a * c;
        if (disc < 0) return Collections.emptyList();
        double sq = Math.sqrt(disc);
        double t1 = (-b - sq) / (2 * a);
        double t2 = (-b + sq) / (2 * a);

        return filterByZRange(o, d, ax, ao, cone.getVMin(), cone.getVMax(), t1, t2);
    }

    // ── Torus: numerical sampling along ray ──

    private List<Double> intersectRayTorus(Vec3 o, Vec3 d, ToroidalSurface torus) {
        // Sample the ray from t=0 to a max distance, check proximity to torus surface
        double maxT = estimateBoundingDistance(o, d, torus.center, torus.majorRadius + torus.minorRadius);
        int steps = 100;
        double dt = maxT / steps;
        List<Double> hits = new ArrayList<>();
        double prevDist = distToTorus(o, torus);
        for (int i = 1; i <= steps; i++) {
            double t = i * dt;
            double dist = distToTorus(o.add(d.mul(t)), torus);
            if (prevDist > 0 != dist > 0) {
                // Sign change → root between prev and current
                double tRoot = refineTorusRoot(o, d, torus, (i - 1) * dt, t);
                if (tRoot > EPS_RAY) hits.add(tRoot);
            }
            prevDist = dist;
            if (hits.size() >= 4) break; // max 4 intersections for torus
        }
        return hits;
    }

    private double distToTorus(Vec3 p, ToroidalSurface torus) {
        Vec3 rel = p.sub(torus.center);
        double axisDist = rel.dot(torus.axisDirection);
        double radialDist = Math.sqrt(Math.max(0, rel.dot(rel) - axisDist * axisDist));
        double phi = Math.atan2(axisDist, radialDist - torus.majorRadius);
        Vec3 surfacePt = torus.pointAt(0, phi); // rough: use theta=0
        // Better: compute closest point
        double R = torus.majorRadius;
        double r = torus.minorRadius;
        // Distance from torus tube centerline: radialDist to R
        double tubeDist = Math.sqrt((radialDist - R) * (radialDist - R) + axisDist * axisDist) - r;
        return tubeDist;
    }

    private double refineTorusRoot(Vec3 o, Vec3 d, ToroidalSurface torus, double tLo, double tHi) {
        for (int i = 0; i < 20; i++) {
            double tMid = (tLo + tHi) / 2;
            double dist = distToTorus(o.add(d.mul(tMid)), torus);
            if (Math.abs(dist) < EPS_RAY * 10) return tMid;
            if (distToTorus(o.add(d.mul(tLo)), torus) * dist < 0) tHi = tMid;
            else tLo = tMid;
        }
        return (tLo + tHi) / 2;
    }

    // ── ExtrudedSurface: numerical sampling ──

    private List<Double> intersectRayExtruded(Vec3 o, Vec3 d, ExtrudedSurface es) {
        // Sample along the profile curve at u positions, treat each as a ray-vs-infinite-line test
        int uSamples = 50;
        double uMin = es.getUMin(), uMax = es.getUMax();
        double du = (uMax - uMin) / uSamples;
        List<Double> hits = new ArrayList<>();

        for (int i = 0; i < uSamples; i++) {
            double u = uMin + i * du;
            Vec3 profilePt = es.profile.pointAt(u);
            // The extruded surface is a ruled surface: at each u, points along extrusion direction
            // Ray intersection with this line: find t, v such that o + t*d = profilePt + v*extrusionDir
            Vec3 exDir = es.extrusionDir;
            Vec3 w = o.sub(profilePt);
            double det = d.x * exDir.y - d.y * exDir.x;
            if (Math.abs(det) < EPS_RAY) continue;
            // Solve 2x2 in XY plane (or pick best projection)
            double t = (w.x * exDir.y - w.y * exDir.x) / (-d.x * exDir.y + d.y * exDir.x);
            double v = (d.x * w.y - d.y * w.x) / (d.x * exDir.y - d.y * exDir.x);
            // Verify in Z
            if (Math.abs((o.z + t * d.z) - (profilePt.z + v * exDir.z)) > EPS_RAY * 10) continue;
            if (t > EPS_RAY && v >= es.vMin - EPS_RAY && v <= es.vMax + EPS_RAY) {
                hits.add(t);
            }
        }
        // Deduplicate close hits
        return deduplicateHits(hits);
    }

    // ── Face-inside checks for new surface types ──

    private boolean isInsideSphericalFace(Vec3 hit, Face face, SphereSurface sphere) {
        // Check if the hit's theta/phi is within the face's bounded region
        // Use face loop bounds: get theta/phi range from loop vertices
        double[] uv = sphere.toParams(hit);
        double theta = uv[0], phi = uv[1];
        double tMin = Double.MAX_VALUE, tMax = -Double.MAX_VALUE;
        double pMin = Double.MAX_VALUE, pMax = -Double.MAX_VALUE;
        for (Loop l : face.getLoops()) {
            for (CoEdge ce : l.getCoEdges()) {
                double[] vtxUV = sphere.toParams(ce.start().point);
                tMin = Math.min(tMin, vtxUV[0]); tMax = Math.max(tMax, vtxUV[0]);
                pMin = Math.min(pMin, vtxUV[1]); pMax = Math.max(pMax, vtxUV[1]);
            }
        }
        // Expand range for wraparound
        return theta >= tMin - 1e-6 && theta <= tMax + 1e-6
                && phi >= pMin - 1e-6 && phi <= pMax + 1e-6;
    }

    private boolean isInsideConicalFace(Vec3 hit, Face face, ConicalSurface cone) {
        // Check if hit height is within face bounds
        double h = hit.sub(cone.axisOrigin).dot(cone.axisDirection);
        double hMin = Double.MAX_VALUE, hMax = -Double.MAX_VALUE;
        for (Loop l : face.getLoops())
            for (CoEdge ce : l.getCoEdges()) {
                double proj = ce.start().point.sub(cone.axisOrigin).dot(cone.axisDirection);
                hMin = Math.min(hMin, proj);
                hMax = Math.max(hMax, proj);
            }
        return h >= hMin - EPS_RAY && h <= hMax + EPS_RAY;
    }

    private boolean isInsideToroidalFace(Vec3 hit, Face face, ToroidalSurface torus) {
        // Accept hit if within the torus tube distance tolerance
        return Math.abs(distToTorus(hit, torus)) < 1e-3;
    }

    private boolean isInsideExtrudedFace(Vec3 hit, Face face, ExtrudedSurface es) {
        double v = hit.sub(es.profile.getStartPoint()).dot(es.extrusionDir);
        return v >= es.vMin - EPS_RAY && v <= es.vMax + EPS_RAY;
    }

    // ── Helpers ──

    private List<Double> filterByZRange(Vec3 o, Vec3 d, Vec3 ax, Vec3 ao,
                                         double zMin, double zMax, double t1, double t2) {
        List<Double> result = new ArrayList<>();
        for (double t : new double[]{t1, t2}) {
            if (t > EPS_RAY) {
                double h = o.add(d.mul(t)).sub(ao).dot(ax);
                if (h >= zMin - EPS_RAY && h <= zMax + EPS_RAY) {
                    result.add(t);
                }
            }
        }
        return result;
    }

    private double estimateBoundingDistance(Vec3 o, Vec3 d, Vec3 center, double radius) {
        // Distance from ray origin to bounding sphere — return a safe max t
        double distToCenter = o.sub(center).length();
        return distToCenter + radius * 2;
    }

    private List<Double> deduplicateHits(List<Double> raw) {
        if (raw.size() <= 1) return raw;
        raw.sort(Double::compare);
        List<Double> deduped = new ArrayList<>();
        deduped.add(raw.get(0));
        for (int i = 1; i < raw.size(); i++) {
            if (raw.get(i) - deduped.get(deduped.size() - 1) > EPS_RAY * 10) {
                deduped.add(raw.get(i));
            }
        }
        return deduped;
    }

    private boolean isInsidePlaneFace(Vec3 hit, Face face, PlaneSurface plane) {
        Vec3[] uv = buildPlaneUVAxes(plane.normal);
        Vec3 u = uv[0], v = uv[1];
        Vec3 rel = hit.sub(plane.origin);
        double px = rel.dot(u), py = rel.dot(v);
        boolean inside = false;
        for (Loop loop : face.getLoops()) {
            boolean loopHit = pointInLoop2D(px, py, loop, plane.origin, u, v);
            if (loop.isOuter) {
                if (loopHit) inside = true;
            } else {
                if (loopHit) inside = false;
            }
        }
        return inside;
    }

    private boolean isInsideCylFace(Vec3 hit, Face face, CylindricalSurface cyl) {
        Vec3 ax = cyl.axisDirection;
        double hMin = Double.MAX_VALUE, hMax = -Double.MAX_VALUE;
        for (Loop l : face.getLoops())
            for (CoEdge ce : l.getCoEdges()) {
                double proj = ce.start().point.sub(cyl.axisOrigin).dot(ax);
                hMin = Math.min(hMin, proj);
                hMax = Math.max(hMax, proj);
            }
        double h = hit.sub(cyl.axisOrigin).dot(ax);
        return h >= hMin - EPS_RAY && h <= hMax + EPS_RAY;
    }

    private Vec3[] buildPlaneUVAxes(Vec3 normal) {
        Vec3 ref = Math.abs(normal.z) < 0.9 ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        Vec3 u = normal.cross(ref).normalize();
        Vec3 v = u.cross(normal).normalize();
        return new Vec3[]{u, v};
    }

    private boolean pointInLoop2D(double px, double py, Loop loop, Vec3 orig, Vec3 u, Vec3 v) {
        int crossings = 0;
        for (CoEdge ce : loop.getCoEdges()) {
            List<double[]> pts = sampleEdge2D(ce.edge, ce.reversed, orig, u, v);
            for (int i = 0; i < pts.size() - 1; i++) {
                double x1 = pts.get(i)[0], y1 = pts.get(i)[1];
                double x2 = pts.get(i + 1)[0], y2 = pts.get(i + 1)[1];
                if (((y1 > py) != (y2 > py)) && (px < (x2 - x1) * (py - y1) / (y2 - y1) + x1)) {
                    crossings++;
                }
            }
        }
        return (crossings % 2 == 1);
    }

    private List<double[]> sampleEdge2D(Edge edge, boolean reversed, Vec3 orig, Vec3 u, Vec3 v) {
        List<double[]> pts = new ArrayList<>();
        if (edge.curve instanceof CircleCurve) {
            CircleCurve c = (CircleCurve) edge.curve;
            double startA = Math.atan2(edge.start.point.y - c.center.y, edge.start.point.x - c.center.x);
            double endA = Math.atan2(edge.end.point.y - c.center.y, edge.end.point.x - c.center.x);
            if (edge.start.equals(edge.end) || Math.abs(startA - endA) < 1e-12) {
                startA = 0;  // 从0开始避免 cos(π/2) 浮点精度问题
                endA = 2 * Math.PI;
            } else if (endA < startA) {
                endA += 2 * Math.PI;
            }
            int N = 32;
            for (int i = 0; i <= N; i++) {
                double ang = startA + (endA - startA) * i / N;
                Vec3 pt = new Vec3(c.center.x + c.radius * Math.cos(ang),
                        c.center.y + c.radius * Math.sin(ang),
                        c.center.z);
                Vec3 rel = pt.sub(orig);
                pts.add(new double[]{rel.dot(u), rel.dot(v)});
            }
            if (reversed) Collections.reverse(pts);
        } else {
            Vec3 p1 = edge.start.point, p2 = edge.end.point;
            if (reversed) { Vec3 tmp = p1; p1 = p2; p2 = tmp; }
            Vec3 r1 = p1.sub(orig), r2 = p2.sub(orig);
            pts.add(new double[]{r1.dot(u), r1.dot(v)});
            pts.add(new double[]{r2.dot(u), r2.dot(v)});
        }
        return pts;
    }
}