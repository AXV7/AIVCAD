package com.example.aiparamcad.layer3.modeling.booleans.splitter;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer3.modeling.booleans.intersection.IntersectionCurve;
import com.example.aiparamcad.layer3.modeling.booleans.intersection.Pcurve2D;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class FaceSplitter {

    private static final Logger logger = LoggerFactory.getLogger(FaceSplitter.class);

    private final GeometryFactory gf;
    private final ParamDomainSplitter paramSplitter;

    public FaceSplitter(GeometryFactory gf) {
        this.gf = gf;
        this.paramSplitter = new ParamDomainSplitter();
    }

    public List<Face> split(Face face, List<IntersectionCurve> curves, boolean isFaceA) {
        if (curves == null || curves.isEmpty()) {
            return Collections.singletonList(face);
        }

        if (face.surface instanceof PlaneSurface) {
            return splitPlanarFace(face, curves, isFaceA);
        } else if (face.surface instanceof CylindricalSurface) {
            return splitCylindricalFace(face, curves, isFaceA);
        } else if (face.surface instanceof ConicalSurface) {
            return splitConicalFace(face, curves, isFaceA);
        } else if (face.surface instanceof SphereSurface) {
            return splitSphericalFace(face, curves, isFaceA);
        } else if (face.surface instanceof ToroidalSurface) {
            return splitToroidalFace(face, curves, isFaceA);
        } else if (face.surface instanceof ExtrudedSurface) {
            return splitExtrudedFace(face, curves, isFaceA);
        }
        return splitGeneralFace(face, curves, isFaceA);
    }

    // ==================== 平面分割 ====================
    private List<Face> splitPlanarFace(Face face, List<IntersectionCurve> curves, boolean isFaceA) {
        PlaneSurface plane = (PlaneSurface) face.surface;

        Loop outerLoop = face.getLoops().get(0);
        Loop copiedOuterLoop = copyLoop(outerLoop, gf.nextLoopId());

        Face result = new Face(gf.nextFaceId(), plane, face.isSameSense());
        result.addLoop(copiedOuterLoop);

        for (int i = 1; i < face.getLoops().size(); i++) {
            result.addLoop(copyLoop(face.getLoops().get(i), gf.nextLoopId()));
        }

        boolean outerReversed = copiedOuterLoop.getCoEdges().get(0).reversed;
        List<Vec3> segmentPoints = new ArrayList<>();

        for (IntersectionCurve ic : curves) {
            Object exact = ic.getExactCurve3D();
            if (exact instanceof CircleCurve) {
                CircleCurve cc = (CircleCurve) exact;
                Edge holeEdge = createCircularEdge(cc);
                Loop innerLoop = new Loop(gf.nextLoopId(), false);
                innerLoop.addEdge(holeEdge, !outerReversed);
                result.addLoop(innerLoop);
            } else if (exact instanceof LineCurve) {
                LineCurve lc = (LineCurve) exact;
                segmentPoints.add(lc.getStart());
                segmentPoints.add(lc.getEnd());
            } else {
                Pcurve2D pcurve = isFaceA ? ic.getPcurveA() : ic.getPcurveB();
                if (pcurve != null) {
                    List<Vec3> pts3D = new ArrayList<>();
                    for (double[] uv : pcurve.getPoints()) {
                        pts3D.add(to3D(uv[0], uv[1], plane));
                    }
                    if (pts3D.size() >= 3) {
                        CircleCurve fittedCircle = fitCircleFromPoints(pts3D, plane.normal);
                        if (fittedCircle != null) {
                            Edge holeEdge = createCircularEdge(fittedCircle);
                            Loop innerLoop = new Loop(gf.nextLoopId(), false);
                            innerLoop.addEdge(holeEdge, !outerReversed);
                            result.addLoop(innerLoop);
                        } else {
                            List<Edge> edges = buildEdgesFromPolyline(pts3D);
                            if (edges != null) {
                                Loop innerLoop = new Loop(gf.nextLoopId(), false);
                                for (Edge e : edges) innerLoop.addEdge(e, !outerReversed);
                                result.addLoop(innerLoop);
                            }
                        }
                    } else if (pts3D.size() == 2) {
                        segmentPoints.add(pts3D.get(0));
                        segmentPoints.add(pts3D.get(1));
                    }
                }
            }
        }

        if (!segmentPoints.isEmpty()) {
            List<List<Vec3>> closedLoops = connectSegmentPointsIntoLoops(segmentPoints);
            for (List<Vec3> loopPts : closedLoops) {
                List<Edge> loopEdges = buildEdgesFromPolyline(loopPts);
                if (loopEdges != null && !loopEdges.isEmpty()) {
                    Loop innerLoop = new Loop(gf.nextLoopId(), false);
                    for (Edge e : loopEdges) innerLoop.addEdge(e, !outerReversed);
                    result.addLoop(innerLoop);
                }
            }
        }

        return result.getLoops().size() > 1 ? Collections.singletonList(result) : Collections.singletonList(face);
    }

    /**
     * 将一组 3D 点（每对相邻点构成线段）连接成闭合环。
     * 点按顺序两两成对出现：pts[0]↔pts[1], pts[2]↔pts[3], ...
     * 通过端点匹配将线段连接成闭合多边形。
     */
    private static List<List<Vec3>> connectSegmentPointsIntoLoops(List<Vec3> points) {
        if (points.size() < 4) return Collections.emptyList();

        List<Segment> segments = new ArrayList<>();
        for (int i = 0; i + 1 < points.size(); i += 2) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            if (a.distanceTo(b) < 1e-10) continue;
            segments.add(new Segment(a, b));
        }
        if (segments.size() < 2) return Collections.emptyList();

        boolean[] used = new boolean[segments.size()];
        List<List<Vec3>> loops = new ArrayList<>();
        double tol = 1e-7;

        for (int startIdx = 0; startIdx < segments.size(); startIdx++) {
            if (used[startIdx]) continue;

            List<Vec3> loop = new ArrayList<>();
            Segment first = segments.get(startIdx);
            loop.add(first.a);
            loop.add(first.b);
            used[startIdx] = true;

            Vec3 currentEnd = first.b;
            boolean extended;
            do {
                extended = false;
                for (int j = 0; j < segments.size(); j++) {
                    if (used[j]) continue;
                    Segment seg = segments.get(j);

                    if (seg.a.epsilonEquals(currentEnd, tol)) {
                        loop.add(seg.b);
                        currentEnd = seg.b;
                        used[j] = true;
                        extended = true;
                        break;
                    } else if (seg.b.epsilonEquals(currentEnd, tol)) {
                        loop.add(seg.a);
                        currentEnd = seg.a;
                        used[j] = true;
                        extended = true;
                        break;
                    }
                }
            } while (extended && currentEnd.distanceTo(first.a) > tol);

            if (loop.size() >= 3 && currentEnd.epsilonEquals(first.a, tol)) {
                if (loop.get(0).epsilonEquals(loop.get(loop.size() - 1), tol)) {
                    loop.remove(loop.size() - 1);
                }
                loops.add(loop);
            }
        }

        return loops;
    }

    private static class Segment {
        final Vec3 a, b;
        Segment(Vec3 a, Vec3 b) { this.a = a; this.b = b; }
    }

    // ==================== 圆柱面分割 ====================
    private List<Face> splitCylindricalFace(Face face, List<IntersectionCurve> curves, boolean isFaceA) {
        CylindricalSurface cyl = (CylindricalSurface) face.surface;

        // 1. 收集所有分割 z 值
        TreeSet<Double> splitZs = new TreeSet<>();
        for (IntersectionCurve ic : curves) {
            Pcurve2D pcurve = isFaceA ? ic.getPcurveA() : ic.getPcurveB();
            List<double[]> uvPoints = null;
            if (pcurve != null && pcurve.size() >= 2) {
                uvPoints = pcurve.getPoints();
            } else {
                List<Vec3> pts = ic.getPolyline3D();
                if (pts != null && pts.size() >= 2) {
                    uvPoints = new ArrayList<>();
                    for (Vec3 p : pts) {
                        double[] uv = cyl.toParams(p);
                        uvPoints.add(new double[]{uv[0], uv[1]});
                    }
                }
            }
            if (uvPoints != null && !uvPoints.isEmpty()) {
                // 判断是否为水平交线（所有点的 z 值在容差内一致）
                double z0 = uvPoints.get(0)[1];
                boolean allSameZ = true;
                for (int i = 1; i < uvPoints.size(); i++) {
                    if (Math.abs(uvPoints.get(i)[1] - z0) > 1e-4) {
                        allSameZ = false;
                        break;
                    }
                }
                if (allSameZ && z0 > cyl.zMin + 1e-6 && z0 < cyl.zMax - 1e-6) {
                    splitZs.add(z0);
                }
            }
        }

        if (splitZs.isEmpty()) {
            // 没有水平交线，但存在非水平交线：回退到通用分割器添加内环
            return splitGeneralFace(face, curves, isFaceA);
        }

        // 2. 直接按 z 值切分圆柱面
        List<Face> newFaces = new ArrayList<>();
        double zStart = cyl.zMin;
        for (double zEnd : splitZs) {
            newFaces.add(buildCylinderStrip(face, cyl, zStart, zEnd));
            zStart = zEnd;
        }
        newFaces.add(buildCylinderStrip(face, cyl, zStart, cyl.zMax));
        return newFaces;
    }

    // ==================== 圆锥面分割 ====================
    private List<Face> splitConicalFace(Face face, List<IntersectionCurve> curves, boolean isFaceA) {
        ConicalSurface cone = (ConicalSurface) face.surface;

        TreeSet<Double> splitHs = new TreeSet<>();
        for (IntersectionCurve ic : curves) {
            Pcurve2D pcurve = isFaceA ? ic.getPcurveA() : ic.getPcurveB();
            List<double[]> uvPoints = null;
            if (pcurve != null && pcurve.size() >= 2) {
                uvPoints = pcurve.getPoints();
            } else {
                List<Vec3> pts = ic.getPolyline3D();
                if (pts != null && pts.size() >= 2) {
                    uvPoints = new ArrayList<>();
                    for (Vec3 p : pts) {
                        double[] uv = cone.toParams(p);
                        uvPoints.add(new double[]{uv[0], uv[1]});
                    }
                }
            }
            if (uvPoints != null && !uvPoints.isEmpty()) {
                double h0 = uvPoints.get(0)[1];
                boolean allSameH = true;
                for (int i = 1; i < uvPoints.size(); i++) {
                    if (Math.abs(uvPoints.get(i)[1] - h0) > 1e-4) {
                        allSameH = false;
                        break;
                    }
                }
                if (allSameH && h0 > 1e-6 && h0 < cone.height - 1e-6) {
                    splitHs.add(h0);
                }
            }
        }

        if (splitHs.isEmpty()) return splitGeneralFace(face, curves, isFaceA);

        List<Face> newFaces = new ArrayList<>();
        double hStart = 0;
        for (double hEnd : splitHs) {
            Face strip = buildConeStrip(face, cone, hStart, hEnd);
            if (strip != null) newFaces.add(strip);
            hStart = hEnd;
        }
        Face last = buildConeStrip(face, cone, hStart, cone.height);
        if (last != null) newFaces.add(last);
        return newFaces.isEmpty() ? Collections.singletonList(face) : newFaces;
    }

    private Face buildConeStrip(Face original, ConicalSurface originalCone,
                                 double h0, double h1) {
        if (h1 - h0 < 1e-9) return null;

        Vec3 axisOrigin = originalCone.axisOrigin;
        Vec3 axisDir = originalCone.axisDirection;

        double r0 = originalCone.baseRadius + (originalCone.topRadius - originalCone.baseRadius) * (h0 / originalCone.height);
        double r1 = originalCone.baseRadius + (originalCone.topRadius - originalCone.baseRadius) * (h1 / originalCone.height);

        ConicalSurface stripSurf = gf.cone(
                axisOrigin.add(axisDir.mul(h0)), axisDir, r0, r1, h1 - h0);

        Vec3 centerBot = axisOrigin.add(axisDir.mul(h0));
        Vec3 centerTop = axisOrigin.add(axisDir.mul(h1));

        CircleCurve botCircle = gf.circle(centerBot, r0, axisDir);
        CircleCurve topCircle = gf.circle(centerTop, r1, axisDir);

        Edge eBot = createCircularEdge(botCircle);
        Edge eTop = createCircularEdge(topCircle);

        Vertex vBot = eBot.start;
        Vertex vTop = eTop.start;
        Edge seamRight = gf.edge(vBot, vTop, gf.line(vBot.point, vTop.point));
        Edge seamLeft  = gf.createUniqueEdge(vBot, vTop, gf.line(vBot.point, vTop.point));

        Face face = new Face(gf.nextFaceId(), stripSurf, original.isSameSense());
        Loop loop = new Loop(gf.nextLoopId(), true);
        loop.addEdge(eBot, false);
        loop.addEdge(seamRight, false);
        loop.addEdge(eTop, true);
        loop.addEdge(seamLeft, true);
        face.addLoop(loop);
        return face;
    }

    // ==================== 球面分割 ====================
    private List<Face> splitSphericalFace(Face face, List<IntersectionCurve> curves, boolean isFaceA) {
        SphereSurface sphere = (SphereSurface) face.surface;

        TreeSet<Double> splitPhis = new TreeSet<>();
        for (IntersectionCurve ic : curves) {
            Pcurve2D pcurve = isFaceA ? ic.getPcurveA() : ic.getPcurveB();
            List<double[]> uvPoints = null;
            if (pcurve != null && pcurve.size() >= 2) {
                uvPoints = pcurve.getPoints();
            } else {
                List<Vec3> pts = ic.getPolyline3D();
                if (pts != null && pts.size() >= 2) {
                    uvPoints = new ArrayList<>();
                    for (Vec3 p : pts) {
                        double[] uv = sphere.toParams(p);
                        uvPoints.add(new double[]{uv[0], uv[1]});
                    }
                }
            }
            if (uvPoints != null && !uvPoints.isEmpty()) {
                double phi0 = uvPoints.get(0)[1];
                boolean allSamePhi = true;
                for (int i = 1; i < uvPoints.size(); i++) {
                    if (Math.abs(uvPoints.get(i)[1] - phi0) > 1e-3) {
                        allSamePhi = false;
                        break;
                    }
                }
                double phiMin = sphere.getVMin();
                double phiMax = sphere.getVMax();
                if (allSamePhi && phi0 > phiMin + 1e-4 && phi0 < phiMax - 1e-4) {
                    splitPhis.add(phi0);
                }
            }
        }

        if (splitPhis.isEmpty()) return splitGeneralFace(face, curves, isFaceA);

        // Build split faces — simplified: fall back to hole-based approach for now
        // Proper spherical face splitting requires building latitudinal seams
        return splitGeneralFace(face, curves, isFaceA);
    }

    // ==================== 通用曲面分割（锥面/球面/环面/拉伸面） ====================
    private List<Face> splitGeneralFace(Face face, List<IntersectionCurve> curves, boolean isFaceA) {
        Surface surface = face.surface;

        List<Loop> newLoops = new ArrayList<>();
        for (Loop loop : face.getLoops()) {
            newLoops.add(copyLoop(loop, gf.nextLoopId()));
        }

        Face result = new Face(gf.nextFaceId(), surface, face.isSameSense());
        for (Loop loop : newLoops) {
            result.addLoop(loop);
        }

        boolean outerReversed = newLoops.get(0).getCoEdges().get(0).reversed;

        // Collect segment points from open curves for stitching into closed loops
        List<Vec3> segmentPoints = new ArrayList<>();

        for (IntersectionCurve ic : curves) {
            Object exact = ic.getExactCurve3D();
            if (exact instanceof CircleCurve) {
                CircleCurve cc = (CircleCurve) exact;
                Edge holeEdge = createCircularEdge(cc);
                Loop innerLoop = new Loop(gf.nextLoopId(), false);
                innerLoop.addEdge(holeEdge, !outerReversed);
                result.addLoop(innerLoop);
            } else if (exact instanceof LineCurve) {
                LineCurve lc = (LineCurve) exact;
                segmentPoints.add(lc.getStart());
                segmentPoints.add(lc.getEnd());
            } else {
                Pcurve2D pcurve = isFaceA ? ic.getPcurveA() : ic.getPcurveB();
                if (pcurve != null) {
                    List<Vec3> pts3D = new ArrayList<>();
                    for (double[] uv : pcurve.getPoints()) {
                        pts3D.add(surface.pointAt(uv[0], uv[1]));
                    }
                    if (pts3D.size() >= 3) {
                        List<Edge> edges = buildEdgesFromPolyline(pts3D);
                        if (edges != null && !edges.isEmpty()) {
                            Loop innerLoop = new Loop(gf.nextLoopId(), false);
                            for (Edge e : edges) innerLoop.addEdge(e, !outerReversed);
                            result.addLoop(innerLoop);
                        }
                    } else if (pts3D.size() == 2) {
                        segmentPoints.add(pts3D.get(0));
                        segmentPoints.add(pts3D.get(1));
                    }
                }
            }
        }

        // 将线段端点连接成闭合环
        if (!segmentPoints.isEmpty()) {
            List<List<Vec3>> closedLoops = connectSegmentPointsIntoLoops(segmentPoints);
            for (List<Vec3> loopPts : closedLoops) {
                List<Edge> loopEdges = buildEdgesFromPolyline(loopPts);
                if (loopEdges != null && !loopEdges.isEmpty()) {
                    Loop innerLoop = new Loop(gf.nextLoopId(), false);
                    for (Edge e : loopEdges) innerLoop.addEdge(e, !outerReversed);
                    result.addLoop(innerLoop);
                }
            }
        }

        return result.getLoops().size() > newLoops.size()
                ? Collections.singletonList(result) : Collections.singletonList(face);
    }

    /** 在圆柱面上构造一个 z ∈ [z0, z1] 的面片。使用确定性接缝顶点以确保边共享。 */
    private Face buildCylinderStrip(Face original, CylindricalSurface originalCyl,
                                    double z0, double z1) {
        if (z1 - z0 < 1e-9) return null;

        Vec3 axisOrigin = originalCyl.axisOrigin;
        Vec3 axisDir = originalCyl.axisDirection;
        double r = originalCyl.radius;

        CylindricalSurface stripSurf = gf.cylinder(axisOrigin, axisDir, r, z0, z1);

        // 上下圆弧中心
        Vec3 centerBot = axisOrigin.add(axisDir.mul(z0));
        Vec3 centerTop = axisOrigin.add(axisDir.mul(z1));
        CircleCurve botCircle = gf.circle(centerBot, r, axisDir);
        CircleCurve topCircle = gf.circle(centerTop, r, axisDir);

        // 确定性接缝点，确保与相邻面共享边
        Edge eBot = createCircularEdge(botCircle);
        Edge eTop = createCircularEdge(topCircle);

        // 接缝边：圆柱面参数域 θ=0 和 θ=2π 是两条不同的裁剪边，
        // 使用两个独立的 Edge 对象避免同一 Edge 在一环中出现两次。
        Vertex vBot = eBot.start;
        Vertex vTop = eTop.start;
        Edge seamRight = gf.edge(vBot, vTop, gf.line(vBot.point, vTop.point));
        Edge seamLeft  = gf.createUniqueEdge(vBot, vTop, gf.line(vBot.point, vTop.point));

        Face face = new Face(gf.nextFaceId(), stripSurf, original.isSameSense());
        Loop loop = new Loop(gf.nextLoopId(), true);
        loop.addEdge(eBot, true);
        loop.addEdge(seamRight, false);
        loop.addEdge(eTop, false);
        loop.addEdge(seamLeft, true);
        face.addLoop(loop);
        return face;
    }

    /**
     * 从 Pcurve2D 构建闭合裁剪多边形。
     * 沿 pcurve 正向路径前进，然后沿反向偏移路径返回，形成细长切割带。
     */
    private List<double[]> buildClipFromPcurve(Pcurve2D pcurve, CylindricalSurface cyl, int offsetIndex) {
        List<double[]> points = pcurve.getPoints();
        return buildClipFromUVPolyline(points, offsetIndex);
    }

    /**
     * 从 UV 折线构建闭合裁剪多边形。
     * 正向路径 + 微小偏移的反向路径 = 切割带。
     * @param offsetIndex 偏移的坐标索引：0=u/θ, 1=v/z。圆柱面应用 1 以避免 θ 方向共线。
     */
    private List<double[]> buildClipFromUVPolyline(List<double[]> uvPoints, int offsetIndex) {
        if (uvPoints.size() < 2) return null;
        double offset = 1e-3;

        List<double[]> clip = new ArrayList<>();
        for (double[] pt : uvPoints) {
            clip.add(new double[]{pt[0], pt[1]});
        }
        for (int i = uvPoints.size() - 1; i >= 0; i--) {
            double[] pt = uvPoints.get(i);
            double[] back = {pt[0], pt[1]};
            back[offsetIndex] += offset;
            clip.add(back);
        }
        return clip;
    }

    /** 默认偏移 u 方向 */
    private List<double[]> buildClipFromUVPolyline(List<double[]> uvPoints) {
        return buildClipFromUVPolyline(uvPoints, 0);
    }

    // ------------------------ 通用辅助 ------------------------
    private Loop copyLoop(Loop original, int newLoopId) {
        Loop copy = new Loop(newLoopId, original.isOuter);
        for (CoEdge ce : original.getCoEdges()) {
            copy.addCoEdge(new CoEdge(ce.edge, ce.reversed));
        }
        return copy;
    }

    private List<Edge> buildEdgesFromPolyline(List<Vec3> pts3D) {
        List<Vec3> unique = new ArrayList<>();
        for (Vec3 p : pts3D) {
            if (unique.isEmpty() || p.sub(unique.get(unique.size() - 1)).length() > 1e-9) {
                unique.add(p);
            }
        }
        if (unique.size() > 1 && unique.get(0).sub(unique.get(unique.size() - 1)).length() < 1e-9) {
            unique.remove(unique.size() - 1);
        }
        if (unique.size() < 3) return null;

        List<Edge> edges = new ArrayList<>();
        for (int i = 0; i < unique.size(); i++) {
            Vec3 p0 = unique.get(i);
            Vec3 p1 = unique.get((i + 1) % unique.size());
            if (p0.sub(p1).length() < 1e-9) continue;
            Vertex v0 = gf.vertex(p0);
            Vertex v1 = gf.vertex(p1);
            LineCurve lc = gf.line(p0, p1);
            edges.add(gf.edge(v0, v1, lc));
        }
        return edges.isEmpty() ? null : edges;
    }

    private Vec3 to3D(double u, double v, PlaneSurface plane) {
        return plane.origin.add(plane.uDir.mul(u)).add(plane.vDir.mul(v));
    }

    // ------------------------ 圆柱专用 ------------------------
    private List<double[]> buildOuterPolygonInParam(Face face, CylindricalSurface cyl) {
        Loop outerLoop = face.getLoops().get(0);
        List<Vec3> pts3D = new ArrayList<>();
        for (CoEdge ce : outerLoop.getCoEdges()) {
            List<Vec3> edgePts = sampleEdge(ce.edge, ce.reversed, 64);
            if (pts3D.isEmpty()) pts3D.addAll(edgePts);
            else {
                for (int i = 1; i < edgePts.size(); i++) pts3D.add(edgePts.get(i));
            }
        }
        List<double[]> uv = new ArrayList<>();
        for (Vec3 p : pts3D) {
            double[] pr = cyl.toParams(p);
            uv.add(new double[]{pr[0], pr[1]});
        }
        return uv;
    }

    private Loop mapPolygonTo3DLoop(List<double[]> poly, CylindricalSurface cyl) {
        Loop loop = new Loop(gf.nextLoopId(), true);
        for (int i = 0; i < poly.size(); i++) {
            double[] curr = poly.get(i);
            double[] next = poly.get((i + 1) % poly.size());
            Vec3 p0 = cyl.pointAt(curr[0], curr[1]);
            Vec3 p1 = cyl.pointAt(next[0], next[1]);
            Vertex v0 = gf.vertex(p0);
            Vertex v1 = gf.vertex(p1);
            // 参数域中的直线在圆柱面上近似为直线段，对于分割边界可接受
            LineCurve curve = new LineCurve(p0, p1);
            Edge edge = gf.edge(v0, v1, curve);
            loop.addEdge(edge, false);
        }
        return loop;
    }

    private List<Vec3> sampleEdge(Edge edge, boolean reversed, int samples) {
        List<Vec3> pts = new ArrayList<>();
        if (edge.curve instanceof CircleCurve) {
            CircleCurve c = (CircleCurve) edge.curve;
            double start = c.parameterOf(edge.start.point);
            double end = c.parameterOf(edge.end.point);
            if (end < start) end += 2 * Math.PI;
            for (int i = 0; i <= samples; i++) {
                double t = start + (end - start) * i / samples;
                pts.add(c.pointAt(t));
            }
        } else {
            pts.add(edge.start.point);
            pts.add(edge.end.point);
        }
        if (reversed) Collections.reverse(pts);
        return pts;
    }

    // ------------------------ 边连接成环 ------------------------
    private List<List<PolylineEdge>> connectEdgesIntoLoops(List<PolylineEdge> edges) {
        double eps = 1e-6;
        List<PolylineEdge> remaining = new ArrayList<>(edges);
        List<List<PolylineEdge>> loops = new ArrayList<>();

        while (!remaining.isEmpty()) {
            List<PolylineEdge> loop = new ArrayList<>();
            PolylineEdge first = remaining.remove(0);
            loop.add(first);
            Vec3 target = first.end;
            boolean found;

            do {
                found = false;
                for (int j = 0; j < remaining.size(); j++) {
                    PolylineEdge e = remaining.get(j);
                    if (e.start.epsilonEquals(target, eps)) {
                        loop.add(e);
                        target = e.end;
                        remaining.remove(j);
                        found = true;
                        break;
                    }
                    // 反向匹配时翻转边
                    if (e.end.epsilonEquals(target, eps)) {
                        PolylineEdge flipped = new PolylineEdge(e.end, e.start);
                        loop.add(flipped);
                        target = flipped.end;
                        remaining.remove(j);
                        found = true;
                        break;
                    }
                }
            } while (found && !target.epsilonEquals(first.start, eps));

            if (loop.size() >= 2) loops.add(loop);
        }
        return loops;
    }

    private List<Vec3> extractOrderedPoints(List<PolylineEdge> loop) {
        List<Vec3> pts = new ArrayList<>();
        for (PolylineEdge e : loop) {
            if (pts.isEmpty()) {
                pts.add(e.start);
            } else if (!pts.get(pts.size() - 1).epsilonEquals(e.start, 1e-7)) {
                pts.add(e.start);
            }
            pts.add(e.end);
        }
        return pts;
    }

    // 内部数据结构
    private static class PolylineEdge {
        final Vec3 start, end;
        PolylineEdge(Vec3 s, Vec3 e) {
            this.start = s;
            this.end = e;
        }
    }

    // ==================== 圆柱面周期性处理辅助方法 ====================

    /**
     * 检测多边形是否跨越 0/2π 边界
     */
    private boolean spansAngleBoundary(List<double[]> polygon) {
        if (polygon == null || polygon.size() < 2) return false;
        double maxAngleDiff = 0;
        for (int i = 0; i < polygon.size(); i++) {
            double a1 = polygon.get(i)[0];
            double a2 = polygon.get((i + 1) % polygon.size())[0];
            double diff = Math.abs(a2 - a1);
            if (diff > Math.PI) {
                return true; // 相邻点角度差超过 π，说明跨越边界
            }
            maxAngleDiff = Math.max(maxAngleDiff, diff);
        }
        return false;
    }

    /**
     * 将多边形展开到连续的角度范围（避免 0/2π 跳跃）
     */
    private List<double[]> expandPolygonForContinuity(List<double[]> polygon) {
        if (polygon == null || polygon.isEmpty()) return polygon;
        
        List<double[]> expanded = new ArrayList<>();
        double[] first = polygon.get(0);
        expanded.add(new double[]{first[0], first[1]});
        
        for (int i = 1; i < polygon.size(); i++) {
            double[] prev = expanded.get(i - 1);
            double[] curr = polygon.get(i);
            
            double angle = curr[0];
            double prevAngle = prev[0];
            
            // 如果角度跳跃超过 π，说明跨越了边界，需要调整
            if (angle - prevAngle > Math.PI) {
                angle -= 2 * Math.PI;
            } else if (prevAngle - angle > Math.PI) {
                angle += 2 * Math.PI;
            }
            
            expanded.add(new double[]{angle, curr[1]});
        }
        
        return expanded;
    }

    /**
     * 将所有内环多边形根据外环的范围进行展开
     */
    private List<List<double[]>> expandHolePolygons(List<List<double[]>> holes, List<double[]> outerPolygon) {
        if (holes.isEmpty()) return holes;
        
        // 找到外环的最小角度作为参考
        double minOuterAngle = Double.MAX_VALUE;
        for (double[] pt : outerPolygon) {
            minOuterAngle = Math.min(minOuterAngle, pt[0]);
        }
        
        List<List<double[]>> expanded = new ArrayList<>();
        for (List<double[]> hole : holes) {
            List<double[]> expandedHole = new ArrayList<>();
            
            if (!hole.isEmpty()) {
                // 以第一个点为基准，调整后续点使其连续
                double[] first = hole.get(0);
                // 将第一个点调整到外环范围内
                double adjustedFirstAngle = first[0];
                while (adjustedFirstAngle < minOuterAngle - Math.PI) {
                    adjustedFirstAngle += 2 * Math.PI;
                }
                while (adjustedFirstAngle > minOuterAngle + Math.PI) {
                    adjustedFirstAngle -= 2 * Math.PI;
                }
                
                expandedHole.add(new double[]{adjustedFirstAngle, first[1]});
                
                for (int i = 1; i < hole.size(); i++) {
                    double[] prev = expandedHole.get(i - 1);
                    double[] curr = hole.get(i);
                    
                    double angle = curr[0];
                    double prevAngle = prev[0];
                    
                    // 保持连续性
                    if (angle - prevAngle > Math.PI) {
                        angle -= 2 * Math.PI;
                    } else if (prevAngle - angle > Math.PI) {
                        angle += 2 * Math.PI;
                    }
                    
                    expandedHole.add(new double[]{angle, curr[1]});
                }
            }
            
            expanded.add(expandedHole);
        }
        
        return expanded;
    }

    /**
     * 将展开的多边形折叠回 [0, 2π] 范围
     */
    private List<List<double[]>> foldPolygonsBack(List<List<double[]>> polygons) {
        List<List<double[]>> folded = new ArrayList<>();

        for (List<double[]> poly : polygons) {
            List<double[]> foldedPoly = new ArrayList<>();
            for (double[] pt : poly) {
                double angle = pt[0] % (2 * Math.PI);
                if (angle < 0) angle += 2 * Math.PI;
                foldedPoly.add(new double[]{angle, pt[1]});
            }
            folded.add(foldedPoly);
        }

        return folded;
    }

    // ------------------------ 圆拟合与共享边构造 ------------------------

    /**
     * 为给定的圆曲线创建拓扑边。使用确定性接缝顶点，确保从不同代码路径
     * 创建的相同圆获得相同的 Edge 对象（经由 GeometryFactory 缓存）。
     */
    private Edge createCircularEdge(CircleCurve circle) {
        Vec3 seamPt = deterministicSeamPoint(circle.center, circle.radius, circle.normal);
        Vertex v = gf.vertex(seamPt);
        return gf.edge(v, v, circle);
    }

    /** 计算圆上的确定性接缝点，不依赖 uDir/vDir 的内部约定 */
    private static Vec3 deterministicSeamPoint(Vec3 center, double radius, Vec3 normal) {
        Vec3 ref = (Math.abs(normal.z) < 0.9) ? Vec3.UNIT_Z : Vec3.UNIT_X;
        Vec3 seamDir = normal.cross(ref);
        double len = seamDir.length();
        if (len < 1e-12) {
            ref = Vec3.UNIT_Y;
            seamDir = normal.cross(ref);
            len = seamDir.length();
        }
        seamDir = seamDir.mul(1.0 / len);
        return center.add(seamDir.mul(radius));
    }

    /** 从平面上的 3D 点列拟合圆，所有点必须近似共面 */
    private static CircleCurve fitCircleFromPoints(List<Vec3> pts, Vec3 planeNormal) {
        if (pts.size() < 5) return null;
        Vec3 n = planeNormal.normalize();

        // 建立平面 UV 坐标系
        Vec3 ref = (Math.abs(n.z) < 0.9) ? Vec3.UNIT_Z : Vec3.UNIT_X;
        Vec3 u = n.cross(ref).normalize();
        Vec3 v = n.cross(u).normalize();

        // 将所有点投影到 2D（以 p0 为原点）
        Vec3 p0 = pts.get(0);
        List<double[]> uvPts = new ArrayList<>();
        Vec3 centroid = Vec3.ZERO;
        for (Vec3 p : pts) {
            Vec3 rel = p.sub(p0);
            double uVal = rel.dot(u);
            double vVal = rel.dot(v);
            uvPts.add(new double[]{uVal, vVal});
            centroid = centroid.add(new Vec3(uVal, vVal, 0));
        }
        centroid = centroid.mul(1.0 / pts.size());
        double cx = centroid.x, cy = centroid.y;

        // 最小二乘圆拟合：sum ((ui-cx)^2 + (vi-cy)^2 - R^2)^2
        // 令 wi = ui^2 + vi^2, 解 [cx, cy] 使 |(ui-cx)^2+(vi-cy)^2-R^2| 最小
        // 线性化：(ui-cx)^2+(vi-cy)^2 = ui^2+vi^2 - 2ui*cx - 2vi*cy + cx^2+cy^2
        // = wi - 2ui*cx - 2vi*cy + C
        // 所有点共圆意味着 wi = 2ui*cx + 2vi*cy + (R^2 - cx^2 - cy^2)
        // = 2ui*cx + 2vi*cy + D
        // 对 N 个点形成超定线性方程组 A·[cx,cy,D]^T = b
        int m = uvPts.size();
        double[][] A = new double[3][3];
        double[] B = new double[3];
        for (double[] uv : uvPts) {
            double ui = uv[0], vi = uv[1];
            double wi = ui * ui + vi * vi;
            A[0][0] += 2 * ui * 2 * ui;
            A[0][1] += 2 * ui * 2 * vi;
            A[0][2] += 2 * ui;
            A[1][0] += 2 * vi * 2 * ui;
            A[1][1] += 2 * vi * 2 * vi;
            A[1][2] += 2 * vi;
            A[2][0] += 2 * ui;
            A[2][1] += 2 * vi;
            A[2][2] += 1;
            B[0] += 2 * ui * wi;
            B[1] += 2 * vi * wi;
            B[2] += wi;
        }

        // 解 3×3 线性系统（高斯消元）
        double det = A[0][0] * (A[1][1] * A[2][2] - A[1][2] * A[2][1])
                   - A[0][1] * (A[1][0] * A[2][2] - A[1][2] * A[2][0])
                   + A[0][2] * (A[1][0] * A[2][1] - A[1][1] * A[2][0]);
        if (Math.abs(det) < 1e-15) return null;

        double invDet = 1.0 / det;
        double cxFit = invDet * (B[0] * (A[1][1] * A[2][2] - A[1][2] * A[2][1])
                               - A[0][1] * (B[1] * A[2][2] - A[1][2] * B[2])
                               + A[0][2] * (B[1] * A[2][1] - A[1][1] * B[2]));
        double cyFit = invDet * (A[0][0] * (B[1] * A[2][2] - A[1][2] * B[2])
                               - B[0] * (A[1][0] * A[2][2] - A[1][2] * A[2][0])
                               + A[0][2] * (A[1][0] * B[2] - B[1] * A[2][0]));
        double D = invDet * (A[0][0] * (A[1][1] * B[2] - B[1] * A[2][1])
                           - A[0][1] * (A[1][0] * B[2] - B[1] * A[2][0])
                           + B[0] * (A[1][0] * A[2][1] - A[1][1] * A[2][0]));

        double R2 = D + cxFit * cxFit + cyFit * cyFit;
        if (R2 <= 1e-10) return null;
        double fittedRadius = Math.sqrt(R2);

        // 重建 3D 圆心
        Vec3 center3D = p0.add(u.mul(cxFit)).add(v.mul(cyFit));

        // 验证拟合质量：所有点到圆心的距离与半径的偏差
        double maxErr = 0;
        for (Vec3 p : pts) {
            double dist = p.sub(center3D).length();
            double err = Math.abs(dist - fittedRadius);
            if (err > maxErr) maxErr = err;
        }
        if (maxErr > 0.1 * fittedRadius && maxErr > 0.5) return null;

        return new CircleCurve(center3D, fittedRadius, n);
    }

    // ==================== 圆环面分割 ====================

    /**
     * 圆环面分割：检测常量 φ（小圆角度）的交线，将圆环沿 φ 方向切分为环带。
     * Torus 参数: u=θ(大圆角, [0,2π)), v=φ(小圆角, [0,2π))。
     */
    private List<Face> splitToroidalFace(Face face, List<IntersectionCurve> curves, boolean isFaceA) {
        ToroidalSurface torus = (ToroidalSurface) face.surface;

        TreeSet<Double> splitPhis = new TreeSet<>();
        for (IntersectionCurve ic : curves) {
            Pcurve2D pcurve = isFaceA ? ic.getPcurveA() : ic.getPcurveB();
            List<double[]> uvPoints = null;
            if (pcurve != null && pcurve.size() >= 2) {
                uvPoints = pcurve.getPoints();
            } else {
                List<Vec3> pts = ic.getPolyline3D();
                if (pts != null && pts.size() >= 2) {
                    uvPoints = new ArrayList<>();
                    for (Vec3 p : pts) {
                        double[] uv = torus.toParams(p);
                        uvPoints.add(new double[]{uv[0], uv[1]});
                    }
                }
            }
            if (uvPoints != null && !uvPoints.isEmpty()) {
                double phi0 = uvPoints.get(0)[1];
                boolean allSamePhi = true;
                for (int i = 1; i < uvPoints.size(); i++) {
                    if (Math.abs(uvPoints.get(i)[1] - phi0) > 1e-3) {
                        allSamePhi = false;
                        break;
                    }
                }
                double phiMin = torus.getVMin();
                double phiMax = torus.getVMax();
                if (allSamePhi && phi0 > phiMin + 1e-4 && phi0 < phiMax - 1e-4) {
                    splitPhis.add(phi0);
                }
            }
        }

        if (splitPhis.isEmpty()) return splitGeneralFace(face, curves, isFaceA);

        List<Face> newFaces = new ArrayList<>();
        double phiStart = torus.getVMin();
        for (double phiEnd : splitPhis) {
            Face strip = buildTorusStrip(face, torus, phiStart, phiEnd);
            if (strip != null) newFaces.add(strip);
            phiStart = phiEnd;
        }
        Face last = buildTorusStrip(face, torus, phiStart, torus.getVMax());
        if (last != null) newFaces.add(last);
        return newFaces.isEmpty() ? Collections.singletonList(face) : newFaces;
    }

    /**
     * 构建圆环面带：φ ∈ [phi0, phi1]。
     * 环带边界是两个常量 φ 的圆（minor 圆），分别位于管截面的上下两端。
     */
    private Face buildTorusStrip(Face original, ToroidalSurface originalTorus,
                                  double phi0, double phi1) {
        if (phi1 - phi0 < 1e-9) return null;

        ToroidalSurface stripSurf = gf.torus(originalTorus.center, originalTorus.axisDirection,
                originalTorus.majorRadius, originalTorus.minorRadius, phi0, phi1);

        // 计算两个边界圆: 常量 φ 处, 旋转 θ 扫出整圆
        // pointAt(θ, φ) = center + (R + r*cosφ)*(cosθ*uDir + sinθ*vDir) + r*sinφ*axisDir
        Vec3 ax = originalTorus.axisDirection;
        double R = originalTorus.majorRadius;
        double r = originalTorus.minorRadius;

        // 常量 φ0 处的圆: center_phi = center + r*sin(φ0)*ax, radius_phi = R + r*cos(φ0), normal = ax
        double rPhi0 = R + r * Math.cos(phi0);
        Vec3 cPhi0 = originalTorus.center.add(ax.mul(r * Math.sin(phi0)));
        CircleCurve circleBot = gf.circle(cPhi0, rPhi0, ax);

        double rPhi1 = R + r * Math.cos(phi1);
        Vec3 cPhi1 = originalTorus.center.add(ax.mul(r * Math.sin(phi1)));
        CircleCurve circleTop = gf.circle(cPhi1, rPhi1, ax);

        Edge eBot = createCircularEdge(circleBot);
        Edge eTop = createCircularEdge(circleTop);

        // 接缝边：θ=0 处的两条轴向边
        Vertex vBot = eBot.start;
        Vertex vTop = eTop.start;
        Edge seamRight = gf.edge(vBot, vTop, gf.line(vBot.point, vTop.point));
        Edge seamLeft  = gf.createUniqueEdge(vBot, vTop, gf.line(vBot.point, vTop.point));

        Face face = new Face(gf.nextFaceId(), stripSurf, original.isSameSense());
        Loop loop = new Loop(gf.nextLoopId(), true);
        loop.addEdge(eBot, false);
        loop.addEdge(seamRight, false);
        loop.addEdge(eTop, true);
        loop.addEdge(seamLeft, true);
        face.addLoop(loop);
        return face;
    }

    // ==================== 挤出曲面分割 ====================

    /**
     * 挤出曲面分割：检测常量 v（拉伸方向）的交线，将曲面沿 v 方向切分为条带。
     * ExtrudedSurface 参数: u=轮廓参数, v=拉伸方向坐标 ∈ [vMin, vMax]。
     */
    private List<Face> splitExtrudedFace(Face face, List<IntersectionCurve> curves, boolean isFaceA) {
        ExtrudedSurface extruded = (ExtrudedSurface) face.surface;

        TreeSet<Double> splitVs = new TreeSet<>();
        for (IntersectionCurve ic : curves) {
            Pcurve2D pcurve = isFaceA ? ic.getPcurveA() : ic.getPcurveB();
            List<double[]> uvPoints = null;
            if (pcurve != null && pcurve.size() >= 2) {
                uvPoints = pcurve.getPoints();
            } else {
                List<Vec3> pts = ic.getPolyline3D();
                if (pts != null && pts.size() >= 2) {
                    uvPoints = new ArrayList<>();
                    for (Vec3 p : pts) {
                        double[] uv = extruded.toParams(p);
                        uvPoints.add(new double[]{uv[0], uv[1]});
                    }
                }
            }
            if (uvPoints != null && !uvPoints.isEmpty()) {
                double v0 = uvPoints.get(0)[1];
                boolean allSameV = true;
                for (int i = 1; i < uvPoints.size(); i++) {
                    if (Math.abs(uvPoints.get(i)[1] - v0) > 1e-4) {
                        allSameV = false;
                        break;
                    }
                }
                if (allSameV && v0 > extruded.vMin + 1e-6 && v0 < extruded.vMax - 1e-6) {
                    splitVs.add(v0);
                }
            }
        }

        if (splitVs.isEmpty()) return splitGeneralFace(face, curves, isFaceA);

        List<Face> newFaces = new ArrayList<>();
        double vStart = extruded.vMin;
        for (double vEnd : splitVs) {
            Face strip = buildExtrudedStrip(face, extruded, vStart, vEnd);
            if (strip != null) newFaces.add(strip);
            vStart = vEnd;
        }
        Face last = buildExtrudedStrip(face, extruded, vStart, extruded.vMax);
        if (last != null) newFaces.add(last);
        return newFaces.isEmpty() ? Collections.singletonList(face) : newFaces;
    }

    /**
     * 构建挤出曲面带：v ∈ [v0, v1]。
     * 边界是两条沿轮廓的参数曲线（在 v=v0 和 v=v1 处）。
     */
    private Face buildExtrudedStrip(Face original, ExtrudedSurface originalExtruded,
                                     double v0, double v1) {
        if (v1 - v0 < 1e-9) return null;

        ExtrudedSurface stripSurf = gf.extrudedSurface(
                originalExtruded.profile, originalExtruded.extrusionDir, v0, v1);

        // 边界曲线: 轮廓曲线沿拉伸方向偏移 v 得到
        Curve profile = originalExtruded.profile;
        Vec3 dir = originalExtruded.extrusionDir;
        double uMin = profile.getStartParam();
        double uMax = profile.getEndParam();

        Vec3 pStart0 = profile.pointAt(uMin).add(dir.mul(v0));
        Vec3 pEnd0   = profile.pointAt(uMax).add(dir.mul(v0));
        Vec3 pStart1 = profile.pointAt(uMin).add(dir.mul(v1));
        Vec3 pEnd1   = profile.pointAt(uMax).add(dir.mul(v1));

        // 上下边界：沿轮廓的参数曲线，用于环的上下边
        // 简化处理：将轮廓采样为折线，用直线段逼近
        int nSamples = 24;
        List<Vec3> botPts = new ArrayList<>();
        List<Vec3> topPts = new ArrayList<>();
        for (int i = 0; i <= nSamples; i++) {
            double t = uMin + (uMax - uMin) * i / nSamples;
            Vec3 onProfile = profile.pointAt(t);
            botPts.add(onProfile.add(dir.mul(v0)));
            topPts.add(onProfile.add(dir.mul(v1)));
        }

        // 构建折线边
        List<Edge> botEdges = buildPolylineEdgeLoop(botPts);
        List<Edge> topEdges = buildPolylineEdgeLoop(topPts);
        if (botEdges == null || topEdges == null) return null;

        // 侧边（拉伸方向接缝）
        Vertex vBot0 = botEdges.get(0).start;
        Vertex vTop0 = gf.vertex(pStart1);
        Edge seamRight = gf.edge(vBot0, vTop0, gf.line(vBot0.point, vTop0.point));
        Edge seamLeft  = gf.createUniqueEdge(vBot0, vTop0, gf.line(vBot0.point, vTop0.point));

        Face face = new Face(gf.nextFaceId(), stripSurf, original.isSameSense());
        Loop loop = new Loop(gf.nextLoopId(), true);

        // 下边界（正向）
        for (Edge e : botEdges) loop.addEdge(e, false);
        // 右侧缝
        loop.addEdge(seamRight, false);
        // 上边界（反向——需要翻转上边界折线的方向）
        // 用 for-reverse 来翻转上边界
        Collections.reverse(topEdges);
        for (Edge e : topEdges) loop.addEdge(e, true);
        // 左侧缝
        loop.addEdge(seamLeft, true);

        face.addLoop(loop);
        return face;
    }

    /**
     * 从采样点构建闭合的折线边环。
     */
    private List<Edge> buildPolylineEdgeLoop(List<Vec3> sampledPoints) {
        List<Vec3> unique = new ArrayList<>();
        for (Vec3 p : sampledPoints) {
            if (unique.isEmpty() || p.sub(unique.get(unique.size() - 1)).length() > 1e-9) {
                unique.add(p);
            }
        }
        if (unique.size() > 1 && unique.get(0).sub(unique.get(unique.size() - 1)).length() < 1e-9) {
            unique.remove(unique.size() - 1);
        }
        if (unique.size() < 2) return null;

        List<Edge> edges = new ArrayList<>();
        for (int i = 0; i < unique.size(); i++) {
            Vec3 p0 = unique.get(i);
            Vec3 p1 = unique.get((i + 1) % unique.size());
            if (p0.sub(p1).length() < 1e-9) continue;
            Vertex v0 = gf.vertex(p0);
            Vertex v1 = gf.vertex(p1);
            edges.add(gf.edge(v0, v1, gf.line(p0, p1)));
        }
        return edges.isEmpty() ? null : edges;
    }
}