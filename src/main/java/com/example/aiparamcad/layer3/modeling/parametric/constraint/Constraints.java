package com.example.aiparamcad.layer3.modeling.parametric.constraint;

import com.example.aiparamcad.layer3.modeling.parametric.sketch.*;
import java.util.Map;

/**
 * 所有具体约束类型的实现。
 */
public final class Constraints {

    private Constraints() {}

    /** 两点间距离约束 */
    public static class DistanceConstraint extends Constraint {
        private final SketchPoint p1, p2;

        public DistanceConstraint(SketchPoint p1, SketchPoint p2, double distance) {
            super(ConstraintType.DISTANCE, distance);
            this.p1 = p1; this.p2 = p2;
        }

        @Override
        public double evaluate() {
            double dx = p1.getX() - p2.getX(), dy = p1.getY() - p2.getY();
            return Math.sqrt(dx * dx + dy * dy) - targetValue;
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            double dx = p1.getX() - p2.getX(), dy = p1.getY() - p2.getY();
            double dist = Math.sqrt(dx * dx + dy * dy);
            if (dist < 1e-12) return;
            double gx1 = dx / dist, gy1 = dy / dist;
            addGrad(idx, p1, gx1, gy1, grad);
            addGrad(idx, p2, -gx1, -gy1, grad);
        }

        @Override
        public String toString() {
            return String.format("Distance[%.4f]", targetValue);
        }
    }

    /** 两点水平约束 (y1 == y2) */
    public static class HorizontalConstraint extends Constraint {
        private final SketchPoint p1, p2;

        public HorizontalConstraint(SketchPoint p1, SketchPoint p2) {
            super(ConstraintType.HORIZONTAL, 0);
            this.p1 = p1; this.p2 = p2;
        }

        @Override
        public double evaluate() {
            return p1.getY() - p2.getY();
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            addGrad(idx, p1, 0, 1, grad);
            addGrad(idx, p2, 0, -1, grad);
        }

        @Override
        public String toString() { return "Horizontal"; }
    }

    /** 两点竖直约束 (x1 == x2) */
    public static class VerticalConstraint extends Constraint {
        private final SketchPoint p1, p2;

        public VerticalConstraint(SketchPoint p1, SketchPoint p2) {
            super(ConstraintType.VERTICAL, 0);
            this.p1 = p1; this.p2 = p2;
        }

        @Override
        public double evaluate() {
            return p1.getX() - p2.getX();
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            addGrad(idx, p1, 1, 0, grad);
            addGrad(idx, p2, -1, 0, grad);
        }

        @Override
        public String toString() { return "Vertical"; }
    }

    /** 点重合约束（分解为 X 和 Y 两个独立残差，避免秩亏）。 */
    public static class CoincidentConstraint extends Constraint {
        private final SketchPoint p1, p2;

        public CoincidentConstraint(SketchPoint p1, SketchPoint p2) {
            super(ConstraintType.COINCIDENT, 0);
            this.p1 = p1; this.p2 = p2;
        }

        @Override
        public int residualCount() { return 2; }

        @Override
        public double evaluate() {
            double dx = p1.getX() - p2.getX(), dy = p1.getY() - p2.getY();
            return Math.sqrt(dx * dx + dy * dy);
        }

        @Override
        public double evaluate(int index) {
            if (index == 0) return p1.getX() - p2.getX();
            else return p1.getY() - p2.getY();
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            double dx = p1.getX() - p2.getX(), dy = p1.getY() - p2.getY();
            addGrad(idx, p1, 2 * dx, 2 * dy, grad);
            addGrad(idx, p2, -2 * dx, -2 * dy, grad);
        }

        @Override
        public void accumulateGradient(int index, Map<SketchPoint, Integer> idx, double[] grad) {
            if (index == 0) {
                addGrad(idx, p1, 1, 0, grad);
                addGrad(idx, p2, -1, 0, grad);
            } else {
                addGrad(idx, p1, 0, 1, grad);
                addGrad(idx, p2, 0, -1, grad);
            }
        }

        @Override
        public String toString() { return "Coincident"; }
    }

    /** 两条线平行约束 (cross product of direction vectors = 0) */
    public static class ParallelConstraint extends Constraint {
        private final SketchLine l1, l2;

        public ParallelConstraint(SketchLine l1, SketchLine l2) {
            super(ConstraintType.PARALLEL, 0);
            this.l1 = l1; this.l2 = l2;
        }

        @Override
        public double evaluate() {
            double d1x = l1.getEnd().getX() - l1.getStart().getX();
            double d1y = l1.getEnd().getY() - l1.getStart().getY();
            double d2x = l2.getEnd().getX() - l2.getStart().getX();
            double d2y = l2.getEnd().getY() - l2.getStart().getY();
            return d1x * d2y - d1y * d2x; // 2D cross product
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            double d1x = l1.getEnd().getX() - l1.getStart().getX();
            double d1y = l1.getEnd().getY() - l1.getStart().getY();
            double d2x = l2.getEnd().getX() - l2.getStart().getX();
            double d2y = l2.getEnd().getY() - l2.getStart().getY();
            // ∂/∂l1.end.x = d2y, ∂/∂l1.end.y = -d2x
            addGrad(idx, l1.getEnd(), d2y, -d2x, grad);
            addGrad(idx, l1.getStart(), -d2y, d2x, grad);
            // ∂/∂l2.end.x = -d1y, ∂/∂l2.end.y = d1x
            addGrad(idx, l2.getEnd(), -d1y, d1x, grad);
            addGrad(idx, l2.getStart(), d1y, -d1x, grad);
        }

        @Override
        public String toString() { return "Parallel"; }
    }

    /** 两条线垂直约束 (dot product = 0) */
    public static class PerpendicularConstraint extends Constraint {
        private final SketchLine l1, l2;

        public PerpendicularConstraint(SketchLine l1, SketchLine l2) {
            super(ConstraintType.PERPENDICULAR, 0);
            this.l1 = l1; this.l2 = l2;
        }

        @Override
        public double evaluate() {
            double d1x = l1.getEnd().getX() - l1.getStart().getX();
            double d1y = l1.getEnd().getY() - l1.getStart().getY();
            double d2x = l2.getEnd().getX() - l2.getStart().getX();
            double d2y = l2.getEnd().getY() - l2.getStart().getY();
            return d1x * d2x + d1y * d2y;
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            double d1x = l1.getEnd().getX() - l1.getStart().getX();
            double d1y = l1.getEnd().getY() - l1.getStart().getY();
            double d2x = l2.getEnd().getX() - l2.getStart().getX();
            double d2y = l2.getEnd().getY() - l2.getStart().getY();
            addGrad(idx, l1.getEnd(), d2x, d2y, grad);
            addGrad(idx, l1.getStart(), -d2x, -d2y, grad);
            addGrad(idx, l2.getEnd(), d1x, d1y, grad);
            addGrad(idx, l2.getStart(), -d1x, -d1y, grad);
        }

        @Override
        public String toString() { return "Perpendicular"; }
    }

    /** 固定点位置约束（单坐标） */
    public static class FixedCoordinateConstraint extends Constraint {
        private final SketchPoint point;
        private final boolean isX; // true = fix X, false = fix Y
        private final double value;

        public FixedCoordinateConstraint(SketchPoint point, boolean isX, double value) {
            super(ConstraintType.COINCIDENT, value);
            this.point = point;
            this.isX = isX;
            this.value = value;
        }

        @Override
        public double evaluate() {
            return (isX ? point.getX() : point.getY()) - value;
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            addGrad(idx, point, isX ? 1 : 0, isX ? 0 : 1, grad);
        }

        @Override
        public String toString() {
            return String.format("Fix%s[%.4f]", isX ? "X" : "Y", value);
        }
    }

    /** 等长约束：两条线的长度相等 */
    public static class EqualLengthConstraint extends Constraint {
        private final SketchLine l1, l2;

        public EqualLengthConstraint(SketchLine l1, SketchLine l2) {
            super(ConstraintType.EQUAL_LENGTH, 0);
            this.l1 = l1; this.l2 = l2;
        }

        @Override
        public double evaluate() {
            return l1.length() - l2.length();
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            double len1 = l1.length(), len2 = l2.length();
            if (len1 > 1e-12) {
                double dx1 = l1.getEnd().getX() - l1.getStart().getX();
                double dy1 = l1.getEnd().getY() - l1.getStart().getY();
                addGrad(idx, l1.getEnd(),   dx1 / len1,  dy1 / len1, grad);
                addGrad(idx, l1.getStart(), -dx1 / len1, -dy1 / len1, grad);
            }
            if (len2 > 1e-12) {
                double dx2 = l2.getEnd().getX() - l2.getStart().getX();
                double dy2 = l2.getEnd().getY() - l2.getStart().getY();
                addGrad(idx, l2.getEnd(),   -dx2 / len2, -dy2 / len2, grad);
                addGrad(idx, l2.getStart(),  dx2 / len2,  dy2 / len2, grad);
            }
        }

        @Override
        public String toString() { return "EqualLength"; }
    }

    /** 相切约束：两条线在共享端点处方向一致（共线）。两残差：方向向量的叉积 + 端点重合的一维。 */
    public static class TangentConstraint extends Constraint {
        private final SketchLine l1, l2;

        public TangentConstraint(SketchLine l1, SketchLine l2) {
            super(ConstraintType.TANGENT, 0);
            this.l1 = l1; this.l2 = l2;
        }

        @Override
        public int residualCount() { return 2; }

        @Override
        public double evaluate() {
            double d1x = l1.getEnd().getX() - l1.getStart().getX();
            double d1y = l1.getEnd().getY() - l1.getStart().getY();
            double d2x = l2.getEnd().getX() - l2.getStart().getX();
            double d2y = l2.getEnd().getY() - l2.getStart().getY();
            return d1x * d2y - d1y * d2x; // 2D cross product
        }

        @Override
        public double evaluate(int index) {
            double d1x = l1.getEnd().getX() - l1.getStart().getX();
            double d1y = l1.getEnd().getY() - l1.getStart().getY();
            double d2x = l2.getEnd().getX() - l2.getStart().getX();
            double d2y = l2.getEnd().getY() - l2.getStart().getY();
            if (index == 0) {
                return d1x * d2y - d1y * d2x; // 方向一致（平行）
            } else {
                // 共享端点接近：l1.end 与 l2.start 的距离分量
                double px = l1.getEnd().getX() - l2.getStart().getX();
                double py = l1.getEnd().getY() - l2.getStart().getY();
                return Math.sqrt(px * px + py * py);
            }
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            // 与 Parallel 相同的梯度
            double d1x = l1.getEnd().getX() - l1.getStart().getX();
            double d1y = l1.getEnd().getY() - l1.getStart().getY();
            double d2x = l2.getEnd().getX() - l2.getStart().getX();
            double d2y = l2.getEnd().getY() - l2.getStart().getY();
            addGrad(idx, l1.getEnd(), d2y, -d2x, grad);
            addGrad(idx, l1.getStart(), -d2y, d2x, grad);
            addGrad(idx, l2.getEnd(), -d1y, d1x, grad);
            addGrad(idx, l2.getStart(), d1y, -d1x, grad);
        }

        @Override
        public void accumulateGradient(int index, Map<SketchPoint, Integer> idx, double[] grad) {
            if (index == 0) {
                accumulateGradient(idx, grad);
            } else {
                double px = l1.getEnd().getX() - l2.getStart().getX();
                double py = l1.getEnd().getY() - l2.getStart().getY();
                double dist = Math.sqrt(px * px + py * py);
                if (dist < 1e-12) return;
                addGrad(idx, l1.getEnd(), px / dist, py / dist, grad);
                addGrad(idx, l2.getStart(), -px / dist, -py / dist, grad);
            }
        }

        @Override
        public String toString() { return "Tangent"; }
    }

    /** 固定角度约束：两条线之间的夹角固定为 targetValue（弧度） */
    public static class FixAngleConstraint extends Constraint {
        private final SketchLine l1, l2;

        public FixAngleConstraint(SketchLine l1, SketchLine l2, double angleRad) {
            super(ConstraintType.FIX_ANGLE, angleRad);
            this.l1 = l1; this.l2 = l2;
        }

        @Override
        public double evaluate() {
            double d1x = l1.getEnd().getX() - l1.getStart().getX();
            double d1y = l1.getEnd().getY() - l1.getStart().getY();
            double d2x = l2.getEnd().getX() - l2.getStart().getX();
            double d2y = l2.getEnd().getY() - l2.getStart().getY();
            double len1 = Math.sqrt(d1x * d1x + d1y * d1y);
            double len2 = Math.sqrt(d2x * d2x + d2y * d2y);
            if (len1 < 1e-12 || len2 < 1e-12) return 0;
            double cosAngle = (d1x * d2x + d1y * d2y) / (len1 * len2);
            double angle = Math.acos(Math.max(-1.0, Math.min(1.0, cosAngle)));
            return angle - targetValue;
        }

        @Override
        public void accumulateGradient(Map<SketchPoint, Integer> idx, double[] grad) {
            double d1x = l1.getEnd().getX() - l1.getStart().getX();
            double d1y = l1.getEnd().getY() - l1.getStart().getY();
            double d2x = l2.getEnd().getX() - l2.getStart().getX();
            double d2y = l2.getEnd().getY() - l2.getStart().getY();
            double len1Sq = d1x * d1x + d1y * d1y;
            double len2Sq = d2x * d2x + d2y * d2y;
            double len1 = Math.sqrt(len1Sq);
            double len2 = Math.sqrt(len2Sq);
            if (len1 < 1e-12 || len2 < 1e-12) return;

            double dot = d1x * d2x + d1y * d2y;
            double cosAngle = dot / (len1 * len2);
            double sinAngle = Math.sqrt(Math.max(0, 1.0 - cosAngle * cosAngle));
            if (sinAngle < 1e-12) return;

            // ∂(acos(cosθ))/∂θ = -1/sin(θ), ∂cosθ/∂var → gradient
            double scale = -1.0 / sinAngle;

            // ∂cosθ/∂l1.end
            double gx1e = scale * (d2x / (len1 * len2) - d1x * dot / (len1Sq * len1 * len2));
            double gy1e = scale * (d2y / (len1 * len2) - d1y * dot / (len1Sq * len1 * len2));
            addGrad(idx, l1.getEnd(), gx1e, gy1e, grad);
            addGrad(idx, l1.getStart(), -gx1e, -gy1e, grad);

            double gx2e = scale * (d1x / (len1 * len2) - d2x * dot / (len1 * len2Sq * len2));
            double gy2e = scale * (d1y / (len1 * len2) - d2y * dot / (len1 * len2Sq * len2));
            addGrad(idx, l2.getEnd(), gx2e, gy2e, grad);
            addGrad(idx, l2.getStart(), -gx2e, -gy2e, grad);
        }

        @Override
        public String toString() {
            return String.format("FixAngle[%.1f°]", Math.toDegrees(targetValue));
        }
    }

    // ---- 辅助方法 ----

    static void addGrad(Map<SketchPoint, Integer> idx, SketchPoint p, double gx, double gy, double[] grad) {
        Integer i = idx.get(p);
        if (i == null) return;
        grad[i] += gx;
        grad[i + 1] += gy;
    }
}
