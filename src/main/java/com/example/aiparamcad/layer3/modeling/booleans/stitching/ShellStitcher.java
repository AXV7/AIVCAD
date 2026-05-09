package com.example.aiparamcad.layer3.modeling.booleans.stitching;

import com.example.aiparamcad.layer3.modeling.topology.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * 将一组面片缝合成封闭壳，包括顶点合并与边配对。
 */
public class ShellStitcher {

    private static final Logger logger = LoggerFactory.getLogger(ShellStitcher.class);

    /**
     * 缝合面片列表。通过 GeometryFactory 将重合顶点合并为唯一实例，
     * 确保共享边的不同面引用相同的 Edge 对象，使 EdgePairer 能正确配对。
     */
    public Shell stitch(List<Face> faces, GeometryFactory gf) {
        // 1. 顶点映射：旧顶点 → 工厂中的唯一顶点
        Map<Vertex, Vertex> vertexMap = new HashMap<>();
        for (Face face : faces) {
            for (Loop loop : face.getLoops()) {
                for (CoEdge ce : loop.getCoEdges()) {
                    canonicalizeVertex(ce.edge.start, vertexMap, gf);
                    canonicalizeVertex(ce.edge.end, vertexMap, gf);
                }
            }
        }
        // 1b. 二级容差焊接：处理落在网格单元边界的邻近顶点
        weldCloseVertices(vertexMap, 1e-7);

        // 2. 使用工厂中的唯一边重建所有 CoEdge
        Shell shell = new Shell();
        for (Face face : faces) {
            Face newFace = new Face(gf.nextFaceId(), face.surface, face.isSameSense());
            for (Loop loop : face.getLoops()) {
                Loop newLoop = new Loop(gf.nextLoopId(), loop.isOuter);
                for (CoEdge ce : loop.getCoEdges()) {
                    // CoEdge 的逻辑方向：desiredStart → desiredEnd
                    Vertex desiredStart = ce.reversed
                            ? vertexMap.get(ce.edge.end)
                            : vertexMap.get(ce.edge.start);
                    Vertex desiredEnd = ce.reversed
                            ? vertexMap.get(ce.edge.start)
                            : vertexMap.get(ce.edge.end);
                    Edge edge = gf.edge(desiredStart, desiredEnd, ce.edge.curve);
                    // gf.edge 会按坐标排序端点。若 edge.start 等于 desiredEnd
                    // 说明排序时交换了，需将 reversed 设为 true。
                    boolean newReversed;
                    if (desiredStart.equals(desiredEnd)) {
                        // 闭合边（如整圆）：无法通过端点判断方向，保留原标志
                        newReversed = ce.reversed;
                    } else {
                        newReversed = edge.start.equals(desiredEnd);
                    }
                    newLoop.addEdge(edge, newReversed);
                }
                newFace.addLoop(newLoop);
            }
            shell.addFace(newFace);
        }

        // 3. 边配对
        new EdgePairer().pair(shell);

        return shell;
    }

    private void canonicalizeVertex(Vertex v, Map<Vertex, Vertex> map, GeometryFactory gf) {
        if (map.containsKey(v)) return;
        Vertex canonical = gf.vertex(v.point);
        if (canonical == v) {
            map.put(v, v);
        } else {
            logger.debug("顶点合并: {} → {}", v, canonical);
            map.put(v, canonical);
        }
    }

    /**
     * 容差焊接：当两个顶点距离 < 1e-7 但落在不同网格单元时，
     * GeometryFactory 不会合并它们。此处做第二级合并。
     */
    private void weldCloseVertices(Map<Vertex, Vertex> map, double tolerance) {
        List<Vertex> keys = new ArrayList<>(map.keySet());
        // 构建反向映射：规范顶点 → 原始顶点列表
        Map<Vertex, List<Vertex>> canonToOriginals = new LinkedHashMap<>();
        for (Map.Entry<Vertex, Vertex> e : map.entrySet()) {
            canonToOriginals.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        }

        List<Vertex> canonicalVertices = new ArrayList<>(canonToOriginals.keySet());
        for (int i = 0; i < canonicalVertices.size(); i++) {
            Vertex vi = canonicalVertices.get(i);
            for (int j = i + 1; j < canonicalVertices.size(); j++) {
                Vertex vj = canonicalVertices.get(j);
                if (vi.point.distanceTo(vj.point) < tolerance) {
                    List<Vertex> originals = canonToOriginals.remove(vj);
                    if (originals != null) {
                        for (Vertex orig : originals) {
                            map.put(orig, vi);
                            logger.debug("容差焊接: {} → {} (dist={})", vj, vi,
                                    vi.point.distanceTo(vj.point));
                        }
                        canonToOriginals.get(vi).addAll(originals);
                    }
                }
            }
        }
    }
}
