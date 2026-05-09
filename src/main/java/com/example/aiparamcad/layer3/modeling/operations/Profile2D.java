package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.*;

/**
 * 2D 闭合轮廓（多边形）。
 */
public class Profile2D {

    private final List<double[]> points;

    public Profile2D(List<double[]> points) {
        if (points.size() < 3) throw new IllegalArgumentException("Profile must have at least 3 points");
        this.points = new ArrayList<>(points);
    }

    public static Profile2D rectangle(double width, double height) {
        double hw = width / 2, hh = height / 2;
        return new Profile2D(Arrays.asList(
                new double[]{-hw, -hh},
                new double[]{hw, -hh},
                new double[]{hw, hh},
                new double[]{-hw, hh}
        ));
    }

    public static Profile2D circle(double radius, int segments) {
        List<double[]> pts = new ArrayList<>();
        for (int i = 0; i < segments; i++) {
            double a = 2 * Math.PI * i / segments;
            pts.add(new double[]{radius * Math.cos(a), radius * Math.sin(a)});
        }
        return new Profile2D(pts);
    }

    public static Profile2D regularPolygon(int sides, double radius) {
        List<double[]> pts = new ArrayList<>();
        for (int i = 0; i < sides; i++) {
            double a = 2 * Math.PI * i / sides - Math.PI / 2;
            pts.add(new double[]{radius * Math.cos(a), radius * Math.sin(a)});
        }
        return new Profile2D(pts);
    }

    public int size() { return points.size(); }

    public double[] get(int i) { return points.get(i); }

    public List<double[]> getPoints() { return Collections.unmodifiableList(points); }

    /**
     * 将 2D 点嵌入到指定平面上得到 3D 点。
     */
    public Vec3 embed(double u, double v, Vec3 origin, Vec3 uDir, Vec3 vDir) {
        return origin.add(uDir.mul(u)).add(vDir.mul(v));
    }

    /**
     * 获取 2D 点之间的边向量。
     */
    public double[] edge(int i) {
        double[] a = points.get(i);
        double[] b = points.get((i + 1) % points.size());
        return new double[]{b[0] - a[0], b[1] - a[1]};
    }
}
