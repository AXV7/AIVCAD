package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import java.util.List;

public class IntersectionCurve {

    /** 三维空间离散采样点（保留，用于调试或裁剪后备） */
    private final List<Vec3> polyline3D;

    /** 在面A参数域上的二维曲线（离散） */
    private final Pcurve2D pcurveA;

    /** 在面B参数域上的二维曲线（离散） */
    private final Pcurve2D pcurveB;

    /** 精确的三维曲线（若可用）：CircleCurve 或 LineCurve 等 */
    private final Object exactCurve3D;

    /** 在面A参数域上的精确二维曲线（若可用） */
    private final Object exactPcurveA;

    /** 在面B参数域上的精确二维曲线（若可用） */
    private final Object exactPcurveB;

    public IntersectionCurve(List<Vec3> polyline3D, Pcurve2D pcurveA, Pcurve2D pcurveB,
                             Object exactCurve3D, Object exactPcurveA, Object exactPcurveB) {
        this.polyline3D = polyline3D;
        this.pcurveA = pcurveA;
        this.pcurveB = pcurveB;
        this.exactCurve3D = exactCurve3D;
        this.exactPcurveA = exactPcurveA;
        this.exactPcurveB = exactPcurveB;
    }

    /** 快捷构造（仅离散点） */
    public static IntersectionCurve from3DPolyline(List<Vec3> points) {
        return new IntersectionCurve(points, null, null, null, null, null);
    }

    public List<Vec3> getPolyline3D() { return polyline3D; }
    public Pcurve2D getPcurveA() { return pcurveA; }
    public Pcurve2D getPcurveB() { return pcurveB; }
    public Object getExactCurve3D() { return exactCurve3D; }
    public Object getExactPcurveA() { return exactPcurveA; }
    public Object getExactPcurveB() { return exactPcurveB; }
}