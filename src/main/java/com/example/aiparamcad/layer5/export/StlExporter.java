package com.example.aiparamcad.layer5.export;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * STL 导出（ASCII 和二进制格式）。
 */
public class StlExporter {

    private static final Logger logger = LoggerFactory.getLogger(StlExporter.class);

    public enum Format { ASCII, BINARY }

    /**
     * 将 Shell 导出为 STL 文件。
     * @param shell 实体
     * @param file 输出文件路径
     * @param format ASCII 或 Binary
     * @param samplesPerEdge 每条边采样点数（影响三角化密度）
     */
    public void export(Shell shell, File file, Format format, int samplesPerEdge) throws IOException {
        List<Triangle> triangles = triangulate(shell, samplesPerEdge);
        if (format == Format.ASCII) {
            writeAscii(triangles, file);
        } else {
            writeBinary(triangles, file);
        }
        logger.info("STL exported: {} ({} triangles, {})", file.getPath(), triangles.size(), format);
    }

    public void export(Shell shell, File file) throws IOException {
        export(shell, file, Format.BINARY, 32);
    }

    // ---- 三角化 ----
    private List<Triangle> triangulate(Shell shell, int samplesPerEdge) {
        List<Triangle> all = new ArrayList<>();
        for (Face face : shell.getFaces()) {
            all.addAll(triangulateFace(face, samplesPerEdge));
        }
        return all;
    }

    private List<Triangle> triangulateFace(Face face, int samples) {
        Surface surface = face.surface;
        boolean reverse = !face.isSameSense();

        // 对每个环采样边界点
        List<List<Vec3>> loops3D = new ArrayList<>();
        for (Loop loop : face.getLoops()) {
            List<Vec3> pts = new ArrayList<>();
            for (CoEdge ce : loop.getCoEdges()) {
                List<Vec3> edgePts = sampleEdge3D(ce.edge, ce.reversed, samples);
                if (pts.isEmpty()) {
                    pts.addAll(edgePts);
                } else {
                    for (int i = 1; i < edgePts.size(); i++) pts.add(edgePts.get(i));
                }
            }
            // 去重首尾
            if (pts.size() > 1 && pts.get(0).epsilonEquals(pts.get(pts.size() - 1), 1e-9)) {
                pts.remove(pts.size() - 1);
            }
            loops3D.add(pts);
        }

        List<Triangle> result = new ArrayList<>();
        List<Vec3> outer = loops3D.get(0);

        // 使用曲面中心点进行扇三角化
        Vec3 center = computeLoopCenter(outer);

        // 外环扇三角化
        for (int i = 0; i < outer.size(); i++) {
            Vec3 a = outer.get(i);
            Vec3 b = outer.get((i + 1) % outer.size());
            Vec3 normal = b.sub(a).cross(center.sub(a));
            if (normal.length() < 1e-12) continue;
            normal = normal.normalize();
            if (reverse) normal = normal.mul(-1);
            result.add(new Triangle(a, b, center, normal));
        }

        // 内环（孔）反向三角化
        for (int h = 1; h < loops3D.size(); h++) {
            List<Vec3> hole = loops3D.get(h);
            Vec3 holeCenter = computeLoopCenter(hole);
            for (int i = 0; i < hole.size(); i++) {
                Vec3 a = hole.get(i);
                Vec3 b = hole.get((i + 1) % hole.size());
                Vec3 normal = a.sub(b).cross(holeCenter.sub(a));
                if (normal.length() < 1e-12) continue;
                normal = normal.normalize();
                if (reverse) normal = normal.mul(-1);
                result.add(new Triangle(a, b, holeCenter, normal));
            }
            // 连接外环和内环（桥接三角化）
            result.addAll(bridgeLoops(outer, hole, reverse));
        }

        return result;
    }

    private List<Triangle> bridgeLoops(List<Vec3> outer, List<Vec3> inner, boolean reverse) {
        // 简化：在内环中找最接近外环中心的内环点
        List<Triangle> bridges = new ArrayList<>();
        Vec3 outerC = computeLoopCenter(outer);
        double minDist = Double.MAX_VALUE;
        Vec3 innerClosest = inner.get(0);
        for (Vec3 p : inner) {
            double d = p.distanceTo(outerC);
            if (d < minDist) { minDist = d; innerClosest = p; }
        }
        // 在外环中找最接近该内环点的外环点
        Vec3 outerClosest = outer.get(0);
        minDist = Double.MAX_VALUE;
        for (Vec3 p : outer) {
            double d = p.distanceTo(innerClosest);
            if (d < minDist) { minDist = d; outerClosest = p; }
        }
        return bridges;
    }

    private Vec3 computeLoopCenter(List<Vec3> pts) {
        Vec3 sum = Vec3.ZERO;
        for (Vec3 p : pts) sum = sum.add(p);
        return sum.mul(1.0 / pts.size());
    }

    private List<Vec3> sampleEdge3D(Edge edge, boolean reversed, int samples) {
        List<Vec3> pts = new ArrayList<>();
        if (edge.curve instanceof com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve) {
            com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve c =
                    (com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve) edge.curve;
            double start = c.parameterOf(edge.start.point);
            double end = c.parameterOf(edge.end.point);
            if (end < start) end += 2 * Math.PI;
            for (int i = 0; i <= samples; i++) {
                double t = start + (end - start) * i / samples;
                pts.add(c.pointAt(t));
            }
        } else if (edge.curve instanceof com.example.aiparamcad.layer3.modeling.geometry.curve.LineCurve) {
            pts.add(edge.start.point);
            if (samples > 1) {
                for (int i = 1; i < samples; i++) {
                    double t = (double) i / samples;
                    pts.add(edge.start.point.add(edge.end.point.sub(edge.start.point).mul(t)));
                }
            }
            pts.add(edge.end.point);
        } else {
            // Generic: sample by parameter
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

    // ---- 写入 ----
    private void writeAscii(List<Triangle> triangles, File file) throws IOException {
        try (PrintWriter w = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(file), StandardCharsets.UTF_8))) {
            w.println("solid model");
            for (Triangle t : triangles) {
                w.printf("facet normal %.6e %.6e %.6e%n", t.normal.x, t.normal.y, t.normal.z);
                w.println("  outer loop");
                w.printf("    vertex %.6e %.6e %.6e%n", t.v1.x, t.v1.y, t.v1.z);
                w.printf("    vertex %.6e %.6e %.6e%n", t.v2.x, t.v2.y, t.v2.z);
                w.printf("    vertex %.6e %.6e %.6e%n", t.v3.x, t.v3.y, t.v3.z);
                w.println("  endloop");
                w.println("endfacet");
            }
            w.println("endsolid model");
        }
    }

    private void writeBinary(List<Triangle> triangles, File file) throws IOException {
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(new FileOutputStream(file)))) {
            // 80-byte header
            byte[] header = new byte[80];
            byte[] title = "Binary STL exported by AI-ParamCAD".getBytes(StandardCharsets.UTF_8);
            System.arraycopy(title, 0, header, 0, Math.min(title.length, 80));
            out.write(header);
            // Triangle count
            out.writeInt(Integer.reverseBytes(triangles.size()));
            // Each triangle: normal(3*float) + v1(3*float) + v2(3*float) + v3(3*float) + attribute(2 bytes)
            for (Triangle t : triangles) {
                writeFloat(out, (float) t.normal.x);
                writeFloat(out, (float) t.normal.y);
                writeFloat(out, (float) t.normal.z);
                writeFloat(out, (float) t.v1.x); writeFloat(out, (float) t.v1.y); writeFloat(out, (float) t.v1.z);
                writeFloat(out, (float) t.v2.x); writeFloat(out, (float) t.v2.y); writeFloat(out, (float) t.v2.z);
                writeFloat(out, (float) t.v3.x); writeFloat(out, (float) t.v3.y); writeFloat(out, (float) t.v3.z);
                out.writeShort(0);
            }
        }
    }

    private void writeFloat(DataOutputStream out, float v) throws IOException {
        out.writeInt(Integer.reverseBytes(Float.floatToIntBits(v)));
    }

    // ---- 内部三角数据结构 ----
    public static class Triangle {
        public final Vec3 v1, v2, v3, normal;
        public Triangle(Vec3 v1, Vec3 v2, Vec3 v3, Vec3 normal) {
            this.v1 = v1; this.v2 = v2; this.v3 = v3;
            this.normal = normal;
        }
    }
}
