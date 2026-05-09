package com.example.aiparamcad.layer3.modeling.parametric.sketch;

/**
 * 2D 草图直线段，由起点和终点定义。
 */
public class SketchLine extends SketchEntity {

    private final SketchPoint start;
    private final SketchPoint end;

    public SketchLine(SketchPoint start, SketchPoint end) {
        this.start = start;
        this.end = end;
    }

    public SketchPoint getStart() { return start; }
    public SketchPoint getEnd() { return end; }

    public double length() { return start.distanceTo(end); }

    /** 方向角（弧度，相对 X 轴） */
    public double angle() {
        return Math.atan2(end.getY() - start.getY(), end.getX() - start.getX());
    }

    /** 中点 */
    public double[] midpoint() {
        return new double[]{(start.getX() + end.getX()) / 2, (start.getY() + end.getY()) / 2};
    }

    @Override
    public String getType() { return "Line"; }

    @Override
    public String toString() {
        return String.format("Line[%s -> %s]", start, end);
    }
}
