package com.example.aiparamcad.layer3.modeling.booleans.stitching;

import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class EdgePairer {

    private static final Logger logger = LoggerFactory.getLogger(EdgePairer.class);

    public void pair(Shell shell) {
        // 收集所有环的边（外环 + 内环）
        List<CoEdge> allCoEdges = new ArrayList<>();
        for (Face face : shell.getFaces()) {
            for (Loop loop : face.getLoops()) {
                allCoEdges.addAll(loop.getCoEdges());
            }
        }

        // 按几何边分组
        Map<EdgeKey, List<CoEdge>> edgeMap = new HashMap<>();
        for (CoEdge ce : allCoEdges) {
            Edge e = ce.edge;
            EdgeKey key = new EdgeKey(e.start, e.end, e.curve);
            edgeMap.computeIfAbsent(key, k -> new ArrayList<>()).add(ce);
        }

        int pairedCount = 0;
        int unpairedCount = 0;

        // 第一轮：恰好 2 条 CoEdge 时配对
        List<CoEdge> unpaired = new ArrayList<>();
        for (List<CoEdge> list : edgeMap.values()) {
            if (list.size() == 2) {
                CoEdge ce1 = list.get(0), ce2 = list.get(1);
                ce1.setPartner(ce2);
                ce2.setPartner(ce1);
                pairedCount++;
            } else if (list.size() > 2) {
                logger.warn("几何边 " + list.get(0).edge + " 引用数=" + list.size() + "，可能为非流形");
                unpaired.addAll(list);
            } else {
                unpaired.addAll(list);
                unpairedCount++;
            }
        }

        logger.info("边配对: {} 对配对, {} 条未配对 (共 {} 条边, {} 唯一边)",
                pairedCount, unpairedCount, allCoEdges.size(), edgeMap.size());

        // 第二轮：对未配对的边，按端点几何位置容差配对
        if (!unpaired.isEmpty()) {
            pairByProximity(unpaired);
        }
    }

    /**
     * 对未配对的 CoEdge 按端点几何位置进行容差配对。
     * 处理因曲线 key 不同（如 LineCurve 端点微小差异）导致的边不共享问题。
     */
    private void pairByProximity(List<CoEdge> unpaired) {
        double tol = 1e-6;
        boolean[] paired = new boolean[unpaired.size()];

        for (int i = 0; i < unpaired.size(); i++) {
            if (paired[i]) continue;
            CoEdge cei = unpaired.get(i);
            Edge ei = cei.edge;

            for (int j = i + 1; j < unpaired.size(); j++) {
                if (paired[j]) continue;
                CoEdge cej = unpaired.get(j);
                Edge ej = cej.edge;

                // 检查端点几何等价（允许互换）
                boolean sameDir = ei.start.point.epsilonEquals(ej.start.point, tol)
                        && ei.end.point.epsilonEquals(ej.end.point, tol);
                boolean revDir = ei.start.point.epsilonEquals(ej.end.point, tol)
                        && ei.end.point.epsilonEquals(ej.start.point, tol);

                if (sameDir || revDir) {
                    // 检查曲线类型一致且长度近似
                    if (ei.curve.getClass() == ej.curve.getClass()
                            && Math.abs(ei.curve.length() - ej.curve.length()) < tol) {
                        cei.setPartner(cej);
                        cej.setPartner(cei);
                        paired[i] = true;
                        paired[j] = true;
                        logger.debug("容差配对: {} ←→ {}", ei.key(), ej.key());
                        break;
                    }
                }
            }
        }
    }

    private static class EdgeKey {
        final Vertex[] vertices;
        final Curve curve;

        EdgeKey(Vertex start, Vertex end, Curve curve) {
            this.curve = curve;
            this.vertices = new Vertex[]{start, end};
            if (compareVertex(start, end) > 0) {
                vertices[0] = end;
                vertices[1] = start;
            }
        }

        private static int compareVertex(Vertex a, Vertex b) {
            double eps = 1e-7;
            if (Math.abs(a.point.x - b.point.x) > eps) return Double.compare(a.point.x, b.point.x);
            if (Math.abs(a.point.y - b.point.y) > eps) return Double.compare(a.point.y, b.point.y);
            return Double.compare(a.point.z, b.point.z);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof EdgeKey)) return false;
            EdgeKey other = (EdgeKey) o;
            if (!curve.equals(other.curve)) return false;
            return (vertices[0].equals(other.vertices[0]) && vertices[1].equals(other.vertices[1]))
                    || (vertices[0].equals(other.vertices[1]) && vertices[1].equals(other.vertices[0]));
        }

        @Override
        public int hashCode() {
            int hash1 = vertices[0].hashCode();
            int hash2 = vertices[1].hashCode();
            if (hash1 > hash2) {
                int temp = hash1;
                hash1 = hash2;
                hash2 = temp;
            }
            return 31 * (31 * hash1 + hash2) + curve.hashCode();
        }
    }
}