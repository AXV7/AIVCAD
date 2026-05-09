package com.example.aiparamcad.layer3.modeling.topology;

import java.util.*;

/**
 * 环（面边界），由一系列有向边顺序连接而成。
 * 外环标记为 isOuter=true，内环（孔）标记为 false。
 * 环创建后可追加边，但完成后通常不修改。
 */
public class Loop {

    public final int id;                  // 可选标识，方便调试
    public final boolean isOuter;
    private final List<CoEdge> coEdges;    // 有向边序列（顺序相连）

    public Loop(int id, boolean isOuter) {
        this.id = id;
        this.isOuter = isOuter;
        this.coEdges = new ArrayList<>();
    }

    /** 添加一条有向边到环末尾 */
    public void addCoEdge(CoEdge ce) {
        coEdges.add(ce);
    }

    /** 便捷方法：根据无向边和方向添加 */
    public void addEdge(Edge edge, boolean reversed) {
        addCoEdge(new CoEdge(edge, reversed));
    }

    /** 获取所有有向边（不可修改列表） */
    public List<CoEdge> getCoEdges() {
        return Collections.unmodifiableList(coEdges);
    }

    /** 环的顶点序列（去掉了重复的闭合点） */
    public List<Vertex> vertices() {
        List<Vertex> verts = new ArrayList<>();
        for (CoEdge ce : coEdges) {
            verts.add(ce.start());
        }
        return verts;
    }

    /** 边数量 */
    public int edgeCount() {
        return coEdges.size();
    }

    @Override
    public String toString() {
        return (isOuter ? "OuterLoop" : "InnerLoop") + coEdges;
    }
}