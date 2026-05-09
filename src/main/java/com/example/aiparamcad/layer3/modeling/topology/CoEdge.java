package com.example.aiparamcad.layer3.modeling.topology;

/**
 * 有向边（不可变）。
 * 引用一条无向边，并指示该边在此环中的遍历方向。
 * partner 字段在拓扑缝合时由系统设置。
 */
public class CoEdge {

    public final Edge edge;
    public final boolean reversed;   // true 表示与 edge 的自然方向相反
    CoEdge partner;                  // 配对的有向边（共享同一条 edge 但方向相反），包级私有

    public CoEdge(Edge edge, boolean reversed) {
        this.edge = edge;
        this.reversed = reversed;
        this.partner = null;
    }

    /** 获取配对的有向边（仅同包可设置） */
    public CoEdge getPartner() {
        return partner;
    }

    /** 设置配对的有向边 */
    public void setPartner(CoEdge partner) {
        this.partner = partner;
    }

    /** 当前方向下的起点 */
    public Vertex start() {
        return reversed ? edge.end : edge.start;
    }

    /** 当前方向下的终点 */
    public Vertex end() {
        return reversed ? edge.start : edge.end;
    }

    @Override
    public String toString() {
        String dir = reversed ? "<-" : "->";
        return "CoEdge(" + start() + dir + end() + ")";
    }
}