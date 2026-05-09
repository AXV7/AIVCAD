package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import java.util.List;
import java.util.ArrayList;

/**
 * 二维参数曲线（定义在曲面参数域上的曲线）。
 * 当前使用折线表示，后续可扩展为 NURBS 等精确曲线，接口不变。
 */
public class Pcurve2D {

    /** 二维点序列，每个点为 double[] {u, v} */
    private final List<double[]> points;

    public Pcurve2D(List<double[]> points) {
        this.points = new ArrayList<>(points);
    }

    public List<double[]> getPoints() {
        return points;
    }

    public int size() {
        return points.size();
    }

    /** 起点 */
    public double[] start() {
        return points.get(0);
    }

    /** 终点 */
    public double[] end() {
        return points.get(points.size() - 1);
    }

    @Override
    public String toString() {
        return "Pcurve2D[" + points.size() + " pts]";
    }
}