package com.example.aiparamcad.layer3.modeling.parametric.sketch;

/**
 * 2D 草图圆，由圆心和半径点定义。
 */
public class SketchCircle extends SketchEntity {

    private final SketchPoint center;
    private final SketchPoint radiusPoint;

    public SketchCircle(SketchPoint center, SketchPoint radiusPoint) {
        this.center = center;
        this.radiusPoint = radiusPoint;
    }

    public SketchPoint getCenter() { return center; }
    public SketchPoint getRadiusPoint() { return radiusPoint; }

    public double getRadius() {
        return center.distanceTo(radiusPoint);
    }

    @Override
    public String getType() { return "Circle"; }
}
