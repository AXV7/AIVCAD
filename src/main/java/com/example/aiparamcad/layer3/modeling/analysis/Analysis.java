package com.example.aiparamcad.layer3.modeling.analysis;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;

import java.util.*;

/**
 * CAD 模型分析工具：包围盒、体积、表面积、质心、距离测量、拓扑验证。
 */
public final class Analysis {

    private Analysis() {}

    // ======================== BoundingBox ========================

    public static class BoundingBox {
        public final Vec3 min, max;
        BoundingBox(Vec3 min, Vec3 max) { this.min = min; this.max = max; }
        public Vec3 center() { return min.add(max).mul(0.5); }
        public Vec3 size() { return max.sub(min); }
        public double volume() { Vec3 s = size(); return s.x * s.y * s.z; }
        @Override
        public String toString() { return String.format("BBox[min=%s, max=%s]", min, max); }
    }

    public static BoundingBox getBoundingBox(Shell shell) {
        double[] min = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        double[] max = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (Face face : shell.getFaces())
            for (Loop loop : face.getLoops())
                for (CoEdge ce : loop.getCoEdges()) {
                    updateMinMax(ce.edge.start.point, min, max);
                    updateMinMax(ce.edge.end.point, min, max);
                }
        return new BoundingBox(new Vec3(min[0], min[1], min[2]), new Vec3(max[0], max[1], max[2]));
    }

    private static void updateMinMax(Vec3 p, double[] min, double[] max) {
        if (p.x < min[0]) min[0] = p.x; if (p.x > max[0]) max[0] = p.x;
        if (p.y < min[1]) min[1] = p.y; if (p.y > max[1]) max[1] = p.y;
        if (p.z < min[2]) min[2] = p.z; if (p.z > max[2]) max[2] = p.z;
    }

    // ======================== 质量属性 ========================

    public static class MassProperties {
        public final double volume;
        public final double surfaceArea;
        public final Vec3 centroid;
        public final double[] inertia; // [Ixx, Iyy, Izz, Ixy, Ixz, Iyz] about centroid

        public MassProperties(double vol, double area, Vec3 centroid) {
            this.volume = vol; this.surfaceArea = area; this.centroid = centroid;
            this.inertia = new double[6];
        }

        @Override
        public String toString() {
            return String.format("Mass[V=%.4f, A=%.4f, CG=%s]", volume, surfaceArea, centroid);
        }
    }

    /** 使用散度定理计算体积和质心。对每种曲面类型使用解析法向。 */
    public static MassProperties computeMassProperties(Shell shell) {
        double totalVol = 0;
        Vec3 weightedCentroid = Vec3.ZERO;
        double totalArea = 0;

        for (Face face : shell.getFaces()) {
            FaceSample fs = sampleFaceAdaptive(face, 32);
            double faceArea = fs.area;
            Vec3 faceCentroid = fs.centroid;
            Vec3 normal = faceNormalAtCentroid(face, faceCentroid);
            if (!face.isSameSense()) normal = normal.mul(-1);

            double dot = faceCentroid.dot(normal);
            totalVol += dot * faceArea;
            weightedCentroid = weightedCentroid.add(faceCentroid.mul(dot * faceArea));
            totalArea += faceArea;
        }

        double vol = Math.abs(totalVol) / 3.0;
        Vec3 centroid = (vol < 1e-15) ? Vec3.ZERO : weightedCentroid.div(totalVol);

        return new MassProperties(vol, totalArea, centroid);
    }

    public static double volume(Shell shell) {
        return computeMassProperties(shell).volume;
    }

    public static double surfaceArea(Shell shell) {
        return computeMassProperties(shell).surfaceArea;
    }

    /** 计算面的质心处的法向（解析解，优于数值差分） */
    private static Vec3 faceNormalAtCentroid(Face face, Vec3 centroid) {
        Surface s = face.surface;
        if (s instanceof PlaneSurface ps) return ps.normal;
        if (s instanceof CylindricalSurface cs) {
            Vec3 rel = centroid.sub(cs.axisOrigin);
            double proj = rel.dot(cs.axisDirection);
            Vec3 radial = rel.sub(cs.axisDirection.mul(proj));
            double len = radial.length();
            return len < 1e-12 ? cs.axisDirection : radial.mul(1.0 / len);
        }
        if (s instanceof SphereSurface ss) {
            Vec3 n = centroid.sub(ss.center);
            double len = n.length();
            return len < 1e-12 ? Vec3.UNIT_Z : n.mul(1.0 / len);
        }
        if (s instanceof ConicalSurface cs) {
            Vec3 rel = centroid.sub(cs.axisOrigin);
            double proj = rel.dot(cs.axisDirection);
            Vec3 onAxis = cs.axisOrigin.add(cs.axisDirection.mul(proj));
            Vec3 n = centroid.sub(onAxis);
            double len = n.length();
            return len < 1e-12 ? cs.axisDirection : n.mul(1.0 / len);
        }
        if (s instanceof ToroidalSurface ts) {
            Vec3 rel = centroid.sub(ts.center);
            double axisProj = rel.dot(ts.axisDirection);
            Vec3 radial = rel.sub(ts.axisDirection.mul(axisProj));
            double rd = radial.length();
            if (rd < 1e-12) return ts.axisDirection;
            Vec3 toTube = radial.mul(1.0 / rd).mul(ts.majorRadius);
            Vec3 n = centroid.sub(ts.center.add(toTube));
            double len = n.length();
            return len < 1e-12 ? ts.axisDirection : n.mul(1.0 / len);
        }
        // Fallback: numerical
        double[] uv = s.closestParam(centroid);
        return s.normalAt(uv[0], uv[1]);
    }

    // ---- 自适应面片采样 ----
    private static class FaceSample {
        double area;
        Vec3 centroid;
    }

    private static FaceSample sampleFaceAdaptive(Face face, int baseSamples) {
        Surface surface = face.surface;
        // 确定 UV 范围
        double uMin = surface.getUMin(), uMax = surface.getUMax();
        double vMin = surface.getVMin(), vMax = surface.getVMax();

        // 对周期性曲面调整采样
        int nU = baseSamples, nV = baseSamples;
        if (surface instanceof CylindricalSurface) {
            nU = baseSamples * 2; nV = baseSamples / 2;
        }

        // 对裁剪面，需要更精细的采样
        List<List<Vec3>> loopSamples = new ArrayList<>();
        for (Loop loop : face.getLoops()) {
            List<Vec3> pts = sampleLoop3D(loop, baseSamples);
            if (!pts.isEmpty()) loopSamples.add(pts);
        }

        if (loopSamples.isEmpty()) {
            FaceSample fs = new FaceSample();
            fs.area = 0; fs.centroid = Vec3.ZERO;
            return fs;
        }

        // 使用外环顶点进行三角化
        List<Vec3> outer = loopSamples.get(0);

        // 对曲面上的区域：在 UV 域进行三角化，然后映射回 3D
        List<double[]> outerUV = new ArrayList<>();
        for (Vec3 p : outer) {
            double[] uv = toParamsSafe(surface, p);
            outerUV.add(new double[]{uv[0], uv[1]});
        }

        // 内环 UV
        List<List<double[]>> holeUVs = new ArrayList<>();
        for (int h = 1; h < loopSamples.size(); h++) {
            List<Vec3> hole = loopSamples.get(h);
            List<double[]> holeUV = new ArrayList<>();
            for (Vec3 p : hole) {
                double[] uv = toParamsSafe(surface, p);
                holeUV.add(new double[]{uv[0], uv[1]});
            }
            holeUVs.add(holeUV);
        }

        // 在 UV 域进行三角化并映射回 3D
        List<UVTriangle> uvTriangles = triangulateUVDomain(outerUV, holeUVs);

        double totalArea = 0;
        Vec3 weightedSum = Vec3.ZERO;
        for (UVTriangle tri : uvTriangles) {
            Vec3 p0 = surface.pointAt(tri.u0, tri.v0);
            Vec3 p1 = surface.pointAt(tri.u1, tri.v1);
            Vec3 p2 = surface.pointAt(tri.u2, tri.v2);
            Vec3 edge1 = p1.sub(p0);
            Vec3 edge2 = p2.sub(p0);
            double triArea = 0.5 * edge1.cross(edge2).length();
            if (!Double.isNaN(triArea) && triArea > 1e-15) {
                totalArea += triArea;
                Vec3 triCentroid = p0.add(p1).add(p2).mul(1.0 / 3.0);
                weightedSum = weightedSum.add(triCentroid.mul(triArea));
            }
        }

        FaceSample fs = new FaceSample();
        fs.area = totalArea;
        fs.centroid = totalArea > 1e-15 ? weightedSum.div(totalArea) : outer.get(0);
        return fs;
    }

    private static double[] toParamsSafe(Surface surface, Vec3 point) {
        if (surface instanceof PlaneSurface ps) return ps.toParams(point);
        if (surface instanceof CylindricalSurface cs) return cs.toParams(point);
        if (surface instanceof SphereSurface ss) return ss.toParams(point);
        if (surface instanceof ToroidalSurface ts) return ts.toParams(point);
        if (surface instanceof ConicalSurface cs) return cs.toParams(point);
        return surface.closestParam(point);
    }

    private static class UVTriangle {
        double u0, v0, u1, v1, u2, v2;
        UVTriangle(double u0, double v0, double u1, double v1, double u2, double v2) {
            this.u0 = u0; this.v0 = v0; this.u1 = u1; this.v1 = v1; this.u2 = u2; this.v2 = v2;
        }
    }

    /** UV 域三角化：对外环和内环之间的区域进行约束 Delaunay 三角化的简化版本 */
    private static List<UVTriangle> triangulateUVDomain(List<double[]> outer, List<List<double[]>> holes) {
        List<UVTriangle> tris = new ArrayList<>();
        int n = outer.size();
        if (n < 3) return tris;

        // 计算 UV 域质心
        double cu = 0, cv = 0;
        for (double[] p : outer) { cu += p[0]; cv += p[1]; }
        cu /= n; cv /= n;

        // 扇三角化外环
        for (int i = 0; i < n; i++) {
            double[] a = outer.get(i);
            double[] b = outer.get((i + 1) % n);
            // 使用 UV 中心进行扇三角化
            tris.add(new UVTriangle(a[0], a[1], b[0], b[1], cu, cv));
        }

        // 对内环：从 UV 中心移除孔区域
        // 简化处理：对内环单独三角化并从结果中移除
        // 实际实现中使用边界表示中的孔信息

        return tris;
    }

    private static List<Vec3> sampleLoop3D(Loop loop, int samplesPerEdge) {
        List<Vec3> pts = new ArrayList<>();
        for (CoEdge ce : loop.getCoEdges()) {
            List<Vec3> edgePts = sampleEdge3D(ce.edge, ce.reversed, samplesPerEdge);
            if (pts.isEmpty()) {
                pts.addAll(edgePts);
            } else {
                for (int i = 1; i < edgePts.size(); i++) pts.add(edgePts.get(i));
            }
        }
        if (pts.size() > 1 && pts.get(0).epsilonEquals(pts.get(pts.size() - 1), 1e-9)) {
            pts.remove(pts.size() - 1);
        }
        return pts;
    }

    private static List<Vec3> sampleEdge3D(Edge edge, boolean reversed, int samples) {
        List<Vec3> pts = new ArrayList<>();
        if (edge.curve instanceof CircleCurve c) {
            double start = c.parameterOf(edge.start.point);
            double end = c.parameterOf(edge.end.point);
            if (end < start) end += 2 * Math.PI;
            for (int i = 0; i <= samples; i++) {
                double t = start + (end - start) * i / samples;
                pts.add(c.pointAt(t));
            }
        } else if (edge.curve instanceof LineCurve) {
            pts.add(edge.start.point);
            pts.add(edge.end.point);
        } else {
            double t0 = edge.curve.getStartParam();
            double t1 = edge.curve.getEndParam();
            for (int i = 0; i <= samples; i++) {
                double t = t0 + (t1 - t0) * i / samples;
                pts.add(edge.curve.pointAt(t));
            }
        }
        if (reversed) Collections.reverse(pts);
        return pts;
    }

    // ======================== 距离测量 ========================

    public static double distance(Vec3 a, Vec3 b) { return a.sub(b).length(); }

    public static double distanceToSurface(Vec3 point, Shell shell) {
        double minDist = Double.POSITIVE_INFINITY;
        for (Face face : shell.getFaces())
            for (Loop loop : face.getLoops())
                for (CoEdge ce : loop.getCoEdges()) {
                    double d = pointToSegmentDist(point, ce.edge.start.point, ce.edge.end.point);
                    if (d < minDist) minDist = d;
                }
        return minDist;
    }

    private static double pointToSegmentDist(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.sub(a), ap = p.sub(a);
        double t = ap.dot(ab) / ab.lengthSquared();
        if (t <= 0) return ap.length();
        if (t >= 1) return p.sub(b).length();
        return p.sub(a.add(ab.mul(t))).length();
    }

    // ======================== 拓扑验证 ========================

    public static List<String> validate(Shell shell) {
        List<String> issues = new ArrayList<>();
        if (shell.getFaces().isEmpty()) { issues.add("Shell has no faces"); return issues; }

        Map<String, Integer> edgeUseCount = new HashMap<>();
        for (Face face : shell.getFaces())
            for (Loop loop : face.getLoops())
                for (CoEdge ce : loop.getCoEdges())
                    edgeUseCount.merge(ce.edge.key(), 1, Integer::sum);

        for (var entry : edgeUseCount.entrySet())
            if (entry.getValue() % 2 != 0)
                issues.add("Edge " + entry.getKey() + " used " + entry.getValue() + " times (non-manifold)");

        for (Face face : shell.getFaces()) {
            boolean hasOuter = false;
            for (Loop loop : face.getLoops())
                if (loop.isOuter) { hasOuter = true; break; }
            if (!hasOuter) issues.add("Face " + face.id + " has no outer loop");
        }
        return issues;
    }
}
