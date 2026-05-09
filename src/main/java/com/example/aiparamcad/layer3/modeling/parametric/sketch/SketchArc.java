package com.example.aiparamcad.layer3.modeling.parametric.sketch;

/**
 * 2D 草图圆弧，由圆心、起点、终点定义。
 */
public class SketchArc extends SketchEntity {

    private final SketchPoint center;
    private final SketchPoint start;
    private final SketchPoint end;
    private final boolean counterClockwise;

    public SketchArc(SketchPoint center, SketchPoint start, SketchPoint end, boolean ccw) {
        this.center = center;
        this.start = start;
        this.end = end;
        this.counterClockwise = ccw;
    }

    public SketchPoint getCenter() { return center; }
    public SketchPoint getStart() { return start; }
    public SketchPoint getEnd() { return end; }
    public boolean isCounterClockwise() { return counterClockwise; }

    public double getRadius() {
        return center.distanceTo(start);
    }

    @Override
    public String getType() { return "Arc"; }
}
