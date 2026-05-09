package com.example.aiparamcad.layer3.modeling.parametric.sketch;

/**
 * 2D 草图点，坐标为可修改的自由变量（求解器可调整）。
 */
public class SketchPoint extends SketchEntity {

    private double x, y;
    private boolean fixed;

    public SketchPoint(double x, double y) {
        this.x = x;
        this.y = y;
        this.fixed = false;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public boolean isFixed() { return fixed; }

    public void setX(double x) { if (!fixed) this.x = x; }
    public void setY(double y) { if (!fixed) this.y = y; }
    public void setPosition(double x, double y) { setX(x); setY(y); }

    public void setFixed(boolean fixed) { this.fixed = fixed; }
    public SketchPoint fixed() { this.fixed = true; return this; }

    /** 点到另一点的距离 */
    public double distanceTo(SketchPoint other) {
        double dx = x - other.x, dy = y - other.y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    @Override
    public String getType() { return "Point"; }

    @Override
    public String toString() {
        return String.format("P%d(%.4f, %.4f)%s", id, x, y, fixed ? "[F]" : "");
    }
}
