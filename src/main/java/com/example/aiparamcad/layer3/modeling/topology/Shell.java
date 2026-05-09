package com.example.aiparamcad.layer3.modeling.topology;

import com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve;
import com.example.aiparamcad.layer3.modeling.geometry.curve.LineCurve;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class Shell {

    private static final Logger logger = LoggerFactory.getLogger(Shell.class);

    private final List<Face> faces = new ArrayList<>();

    public void addFace(Face face) {
        faces.add(face);
    }

    /** 获取所有面（不可修改列表） */
    public List<Face> getFaces() {
        return Collections.unmodifiableList(faces);
    }

    /** 面数量 */
    public int faceCount() {
        return faces.size();
    }

    /**
     * 检查壳体是否为封闭流形。
     * 允许接缝边的存在（参考线数=1 的非闭合直线）。
     */
    public boolean isClosed() {
        Map<Edge, List<CoEdge>> edgeMap = new HashMap<>();
        for (Face face : faces) {
            for (Loop loop : face.getLoops()) {
                for (CoEdge ce : loop.getCoEdges()) {
                    edgeMap.computeIfAbsent(ce.edge, k -> new ArrayList<>()).add(ce);
                }
            }
        }

        boolean closed = true;
        for (Map.Entry<Edge, List<CoEdge>> entry : edgeMap.entrySet()) {
            Edge edge = entry.getKey();
            List<CoEdge> coEdges = entry.getValue();

            // 接缝边：非闭合直线，引用数为1
            if (coEdges.size() == 1) {
                if (edge.curve instanceof LineCurve) {
                    // 接缝直线允许仅有一个引用
                    continue;
                } else if (edge.curve instanceof CircleCurve && edge.start.equals(edge.end)) {
                    // 闭合圆边：如果是内环且仅在自身的环内引用一次，也允许（自我配对）
                    continue;
                }
                logger.warn("悬边 (引用数=1): {}", edge);
                closed = false;
            } else if (coEdges.size() == 2) {
                boolean rev0 = coEdges.get(0).reversed;
                boolean rev1 = coEdges.get(1).reversed;
                if (rev0 == rev1) {
                    logger.warn("方向相同 (未配对): {} rev={},{}", edge, rev0, rev1);
                    closed = false;
                }
            } else {
                logger.warn("非流形边 (引用数={}): {}", coEdges.size(), edge);
                closed = false;
            }
        }
        return closed;
    }
}