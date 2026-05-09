package com.example.aiparamcad.layer3.modeling.topology;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 全局几何对象工厂，确保几何相同的 Vertex / Edge / Curve / Surface 在内存中只有一份实例。
 * 所有拓扑构造必须通过此工厂进行，禁止直接 new。
 */
public class GeometryFactory {

    private static final Logger logger = LoggerFactory.getLogger(GeometryFactory.class);
    private static final double TOL = 1e-7; // 与 Vec3 的容差对齐

    private final Map<String, Vertex>  vertexCache  = new HashMap<>();
    private final Map<String, Edge>    edgeCache    = new HashMap<>();
    private final Map<String, Curve>   curveCache   = new HashMap<>();
    private final Map<String, Surface> surfaceCache = new HashMap<>();
    private final AtomicLong uniqueEdgeCounter = new AtomicLong(0);

    // ----- ID 生成器（Face / Loop / …）-----
    private int nextFaceId = 0;
    private int nextLoopId = 0;

    // ==================== 顶点 ====================
    /**
     * 创建或获取容差网格内的唯一顶点。
     */
    public Vertex vertex(double x, double y, double z) {
        long ix = Math.round(x / TOL);
        long iy = Math.round(y / TOL);
        long iz = Math.round(z / TOL);
        String key = String.format("V(%d,%d,%d)", ix, iy, iz);

        Vertex cached = vertexCache.get(key);
        if (cached != null) {
            logger.debug("顶点缓存命中: " + key + " -> " + cached.point);
        }

        return vertexCache.computeIfAbsent(key, k -> {
            logger.debug("新建顶点: " + key + " at (" + x + "," + y + "," + z + ")");
            Vec3 p = new Vec3(x, y, z);
            return new Vertex(p, key);
        });
    }

    /** 通过 Vec3 创建顶点 */
    public Vertex vertex(Vec3 point) {
        return vertex(point.x, point.y, point.z);
    }

    // ==================== 曲线 ====================
    public CircleCurve circle(Vec3 center, double radius, Vec3 normal) {
        Vec3 n = normal.normalize();
        String key = String.format("CIRC(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                center.x, center.y, center.z, radius, n.x, n.y, n.z);
        return (CircleCurve) curveCache.computeIfAbsent(key, k -> new CircleCurve(center, radius, n));
    }

    public LineCurve line(Vec3 start, Vec3 end) {
        String key = String.format("LINE(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                start.x, start.y, start.z, end.x, end.y, end.z);
        return (LineCurve) curveCache.computeIfAbsent(key, k -> new LineCurve(start, end));
    }

    // ==================== 曲面 ====================
    public PlaneSurface plane(Vec3 origin, Vec3 normal) {
        Vec3 n = normal.normalize();
        String key = String.format("PLANE(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                origin.x, origin.y, origin.z, n.x, n.y, n.z);
        return (PlaneSurface) surfaceCache.computeIfAbsent(key, k -> new PlaneSurface(origin, n));
    }

    /** 创建有限范围平面 */
    public PlaneSurface planeBounded(Vec3 origin, Vec3 normal,
                                     double uMin, double uMax,
                                     double vMin, double vMax) {
        Vec3 n = normal.normalize();
        String key = String.format("PLANEB(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                origin.x, origin.y, origin.z, n.x, n.y, n.z, uMin, uMax, vMin, vMax);
        return (PlaneSurface) surfaceCache.computeIfAbsent(key, k ->
                new PlaneSurface(origin, n, uMin, uMax, vMin, vMax));
    }

    public CylindricalSurface cylinder(Vec3 axisOrigin, Vec3 axisDirection,
                                       double radius, double zMin, double zMax) {
        Vec3 dir = axisDirection.normalize();
        String key = String.format("CYL(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                axisOrigin.x, axisOrigin.y, axisOrigin.z,
                dir.x, dir.y, dir.z, radius, zMin, zMax);
        return (CylindricalSurface) surfaceCache.computeIfAbsent(key, k ->
                new CylindricalSurface(axisOrigin, dir, radius, zMin, zMax));
    }

    public ConicalSurface cone(Vec3 axisOrigin, Vec3 axisDirection,
                               double baseRadius, double topRadius, double height) {
        Vec3 dir = axisDirection.normalize();
        String key = String.format("CONE(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                axisOrigin.x, axisOrigin.y, axisOrigin.z,
                dir.x, dir.y, dir.z, baseRadius, topRadius, height);
        return (ConicalSurface) surfaceCache.computeIfAbsent(key, k ->
                new ConicalSurface(axisOrigin, dir, baseRadius, topRadius, height));
    }

    public SphereSurface sphere(Vec3 center, double radius) {
        String key = String.format("SPHERE(%.7f,%.7f,%.7f,%.7f)",
                center.x, center.y, center.z, radius);
        return (SphereSurface) surfaceCache.computeIfAbsent(key, k ->
                new SphereSurface(center, radius));
    }

    public ToroidalSurface torus(Vec3 center, Vec3 axisDirection,
                                  double majorRadius, double minorRadius) {
        Vec3 dir = axisDirection.normalize();
        String key = String.format("TORUS(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                center.x, center.y, center.z, dir.x, dir.y, dir.z,
                majorRadius, minorRadius);
        return (ToroidalSurface) surfaceCache.computeIfAbsent(key, k ->
                new ToroidalSurface(center, dir, majorRadius, minorRadius));
    }

    /** 创建 phi 范围受限的圆环面片（用于面分割后的环带） */
    public ToroidalSurface torus(Vec3 center, Vec3 axisDirection,
                                  double majorRadius, double minorRadius,
                                  double phiMin, double phiMax) {
        Vec3 dir = axisDirection.normalize();
        String key = String.format("TORUSPHI(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                center.x, center.y, center.z, dir.x, dir.y, dir.z,
                majorRadius, minorRadius, phiMin, phiMax);
        return (ToroidalSurface) surfaceCache.computeIfAbsent(key, k ->
                new ToroidalSurface(center, dir, majorRadius, minorRadius, phiMin, phiMax));
    }

    public InvoluteCurve involute(double baseRadius, double rotation, boolean mirror,
                                   double tMin, double tMax, double zOffset) {
        String key = String.format("INVOL(%.7f,%.7f,%s,%.7f,%.7f,%.7f)",
                baseRadius, rotation, mirror, tMin, tMax, zOffset);
        return (InvoluteCurve) curveCache.computeIfAbsent(key, k ->
                new InvoluteCurve(baseRadius, rotation, mirror, tMin, tMax, zOffset));
    }

    public NURBSCurve nurbsCurve(int degree, Vec3[] controlPoints, double[] weights, double[] knots) {
        // NURBS keys are complex — use content-based hashing via Arrays.deepHashCode
        StringBuilder sb = new StringBuilder("NURBSC(").append(degree).append(",");
        for (Vec3 cp : controlPoints) sb.append(String.format("(%.6f,%.6f,%.6f)", cp.x, cp.y, cp.z));
        sb.append(",");
        if (weights != null) for (double w : weights) sb.append(String.format("%.6f,", w));
        sb.append(",");
        for (double k : knots) sb.append(String.format("%.6f,", k));
        sb.append(")");
        String key = sb.toString();
        return (NURBSCurve) curveCache.computeIfAbsent(key, k ->
                new NURBSCurve(degree, controlPoints, weights, knots));
    }

    public EllipseCurve ellipse(Vec3 center, double a, double b, Vec3 normal) {
        Vec3 n = normal.normalize();
        String key = String.format("ELLIP(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                center.x, center.y, center.z, a, b, n.x, n.y, n.z);
        return (EllipseCurve) curveCache.computeIfAbsent(key, k -> new EllipseCurve(center, a, b, n));
    }

    public HyperbolaCurve hyperbola(Vec3 center, double a, double b, Vec3 normal,
                                     double tMin, double tMax) {
        Vec3 n = normal.normalize();
        String key = String.format("HYP(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                center.x, center.y, center.z, a, b, n.x, n.y, n.z, tMin, tMax);
        return (HyperbolaCurve) curveCache.computeIfAbsent(key, k ->
                new HyperbolaCurve(center, a, b, n, tMin, tMax));
    }

    public ParabolaCurve parabola(Vec3 vertex, Vec3 focus, Vec3 normal, double tMin, double tMax) {
        Vec3 n = normal.normalize();
        String key = String.format("PARA(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                vertex.x, vertex.y, vertex.z, focus.x, focus.y, focus.z, n.x, n.y, n.z, tMin, tMax);
        return (ParabolaCurve) curveCache.computeIfAbsent(key, k ->
                new ParabolaCurve(vertex, focus, n, tMin, tMax));
    }

    public ExtrudedSurface extrudedSurface(Curve profile, Vec3 extrusionDir,
                                            double vMin, double vMax) {
        String curveKey = curveKeyString(profile);
        Vec3 dir = extrusionDir.normalize();
        String key = String.format("EXTR(%.7f,%.7f,%.7f,%.7f,%.7f,%s)",
                dir.x, dir.y, dir.z, vMin, vMax, curveKey);
        return (ExtrudedSurface) surfaceCache.computeIfAbsent(key, k ->
                new ExtrudedSurface(profile, dir, vMin, vMax));
    }

    public NURBSSurface nurbsSurface(int degU, int degV,
                                      Vec3[][] controlPoints, double[][] weights,
                                      double[] knotsU, double[] knotsV) {
        StringBuilder sb = new StringBuilder("NURBSS(").append(degU).append(",").append(degV);
        for (Vec3[] row : controlPoints)
            for (Vec3 cp : row)
                sb.append(String.format("(%.6f,%.6f,%.6f)", cp.x, cp.y, cp.z));
        if (weights != null) for (double[] row : weights) for (double w : row) sb.append(String.format("%.6f", w));
        for (double k : knotsU) sb.append(String.format("%.6f", k));
        sb.append(",");
        for (double k : knotsV) sb.append(String.format("%.6f", k));
        sb.append(")");
        String key = sb.toString();
        return (NURBSSurface) surfaceCache.computeIfAbsent(key, k ->
                NURBSSurface.fromControlGrid(degU, degV, controlPoints, weights, knotsU, knotsV));
    }

    // ==================== 边 ====================
    /**
     * 创建或获取无向边。通过端点排序保证 (start, end) 对无序，方向由 CoEdge 控制。
     */
    public Edge edge(Vertex start, Vertex end, Curve curve) {
        Vertex v0 = start;
        Vertex v1 = end;
        if (compareVertex(v0, v1) > 0) {
            v0 = end;
            v1 = start;
        }
        final Vertex finalV0 = v0;
        final Vertex finalV1 = v1;
        String curveKey = curveKeyString(curve);
        String key = String.format("E(%s,%s,%s)", finalV0.key(), finalV1.key(), curveKey);
        return edgeCache.computeIfAbsent(key, k -> new Edge(finalV0, finalV1, curve, key));
    }

    /** 获取已经存在的边（方便查找），可能返回 null */
    public Edge findEdge(Vertex start, Vertex end, Curve curve) {
        Vertex v0 = start, v1 = end;
        if (compareVertex(v0, v1) > 0) { v0 = end; v1 = start; }
        String key = String.format("E(%s,%s,%s)", v0.key(), v1.key(), curveKeyString(curve));
        return edgeCache.get(key);
    }

    /**
     * 创建一条不缓存的边（用于要在一环中多次使用的几何边）。
     * 注意：该方法产生的边不会被其他面共享，仅用于解决拓扑重复问题。
     */
    public Edge createUniqueEdge(Vertex start, Vertex end, Curve curve) {
        Vertex v0 = start, v1 = end;
        if (compareVertex(v0, v1) > 0) { v0 = end; v1 = start; }
        String uniqueKey = "UNIQUE_" + v0.key() + "_" + v1.key() + "_" + curveKeyString(curve) + "_" + uniqueEdgeCounter.incrementAndGet();
        return new Edge(v0, v1, curve, uniqueKey);
    }

    // ==================== ID 生成器 ====================
    public int nextFaceId() {
        return nextFaceId++;
    }

    public int nextLoopId() {
        return nextLoopId++;
    }

    // ==================== 工具方法 ====================
    private int compareVertex(Vertex a, Vertex b) {
        Vec3 pa = a.point, pb = b.point;
        if (Math.abs(pa.x - pb.x) > TOL) return Double.compare(pa.x, pb.x);
        if (Math.abs(pa.y - pb.y) > TOL) return Double.compare(pa.y, pb.y);
        return Double.compare(pa.z, pb.z);
    }

    private String curveKeyString(Curve curve) {
        if (curve instanceof CircleCurve) {
            CircleCurve c = (CircleCurve) curve;
            return String.format("CIRC(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                    c.center.x, c.center.y, c.center.z, c.radius,
                    c.normal.x, c.normal.y, c.normal.z);
        } else if (curve instanceof LineCurve) {
            LineCurve l = (LineCurve) curve;
            return String.format("LINE(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                    l.getStart().x, l.getStart().y, l.getStart().z,
                    l.getEnd().x, l.getEnd().y, l.getEnd().z);
        } else if (curve instanceof InvoluteCurve) {
            InvoluteCurve ic = (InvoluteCurve) curve;
            return String.format("INVOL(%.7f,%.7f,%s,%.7f,%.7f,%.7f)",
                    ic.baseRadius, ic.rotation, ic.mirror, ic.tMin, ic.tMax, ic.zOffset);
        } else if (curve instanceof NURBSCurve) {
            NURBSCurve nc = (NURBSCurve) curve;
            return String.format("NURBSC(%d,%d)", nc.degree, nc.controlPoints.length);
        } else if (curve instanceof EllipseCurve) {
            EllipseCurve ec = (EllipseCurve) curve;
            return String.format("ELLIP(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                    ec.center.x, ec.center.y, ec.center.z, ec.a, ec.b,
                    ec.normal.x, ec.normal.y, ec.normal.z);
        } else if (curve instanceof HyperbolaCurve) {
            HyperbolaCurve hc = (HyperbolaCurve) curve;
            return String.format("HYP(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                    hc.center.x, hc.center.y, hc.center.z, hc.a, hc.b,
                    hc.normal.x, hc.normal.y, hc.normal.z);
        } else if (curve instanceof ParabolaCurve) {
            ParabolaCurve pc = (ParabolaCurve) curve;
            return String.format("PARA(%.7f,%.7f,%.7f,%.7f,%.7f,%.7f)",
                    pc.vertex.x, pc.vertex.y, pc.vertex.z,
                    pc.focus.x, pc.focus.y, pc.focus.z);
        }
        return curve.toString();
    }

    // ==================== 统计与调试 ====================
    public int vertexCount() { return vertexCache.size(); }
    public int edgeCount()   { return edgeCache.size(); }
    public int curveCount()  { return curveCache.size(); }
    public int surfaceCount(){ return surfaceCache.size(); }

    /** 获取所有已创建的边（用于调试） */
    public Collection<Edge> getAllEdges() {
        return Collections.unmodifiableCollection(edgeCache.values());
    }

    public void clearAll() {
        vertexCache.clear();
        edgeCache.clear();
        curveCache.clear();
        surfaceCache.clear();
        nextFaceId = 0;
        nextLoopId = 0;
    }
}