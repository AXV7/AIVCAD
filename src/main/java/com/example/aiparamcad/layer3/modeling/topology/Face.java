package com.example.aiparamcad.layer3.modeling.topology;
import com.example.aiparamcad.layer3.modeling.math.Vec3;

import com.example.aiparamcad.layer3.modeling.geometry.surface.Surface;

import java.util.*;

/**
 * 面（不可变或通过构建器构建）。
 * 包含一个曲面、若干环（第一个必须为外环，后续为内环）以及方向标志。
 * sameSense 为 true 表示面法向与曲面自然法向一致。
 */
public class Face {

    public final int id;                 // 可选标识
    public final Surface surface;
    private final List<Loop> loops;       // 第一个为外环，其余为内环（孔）
    private boolean sameSense;           // true = 与曲面自然法向一致

    public Face(int id, Surface surface, boolean sameSense) {
        this.id = id;
        this.surface = surface;
        this.sameSense = sameSense;
        this.loops = new ArrayList<>();
    }

    public boolean isSameSense() { return sameSense; }

    public void setSameSense(boolean sameSense) { this.sameSense = sameSense; }

    /** 添加一个环（外部调用时需确保第一个是外环） */
    public void addLoop(Loop loop) {
        loops.add(loop);
    }

    /** 获取所有环（不可修改列表） */
    public List<Loop> getLoops() {
        return Collections.unmodifiableList(loops);
    }

    /** 获取外环（第一个环） */
    public Loop getOuterLoop() {
        return loops.isEmpty() ? null : loops.get(0);
    }

    /** 返回内环数量（不含外环） */
    public int getHoleCount() {
        return Math.max(0, loops.size() - 1);
    }

    /** 当前面的有效法向（考虑 sameSense） */
    public Vec3 normalAt(double u, double v) {
        Vec3 n = surface.normalAt(u, v);
        return sameSense ? n : n.negate();
    }

    /** 面的边界顶点（来自外环） */
    public List<Vertex> outerVertices() {
        if (loops.isEmpty()) return Collections.emptyList();
        return loops.get(0).vertices();
    }

    @Override
    public String toString() {
        return "Face[" + id + ", surface=" + surface + ", sense=" + sameSense + ", loops=" + loops.size() + "]";
    }
}