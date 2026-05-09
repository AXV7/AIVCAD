package com.example.aiparamcad.layer3.modeling.geometry.curve;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Arrays;
import java.util.Objects;

/**
 * NURBS 曲线（Non-Uniform Rational B-Spline）。
 * 参数域 [u_degree, u_{n+1}]，即 knot vector 中跳过首尾 degree 个重复节点的有效区间。
 * 不可变。
 */
public class NURBSCurve extends Curve {

    public final int degree;
    public final Vec3[] controlPoints;   // P₀..Pₙ
    public final double[] weights;       // w₀..wₙ
    public final double[] knots;         // [u₀..u_{n+p+1}], 长度 = n + degree + 2

    private static final double EPS = 1e-12;

    /**
     * @param degree 曲线次数 (p ≥ 1)
     * @param controlPoints 控制点数组
     * @param weights 权重数组（可 null，默认为 1）
     * @param knots 节点向量，长度必须 = controlPoints.length + degree + 1
     */
    public NURBSCurve(int degree, Vec3[] controlPoints, double[] weights, double[] knots) {
        if (degree < 1) throw new IllegalArgumentException("Degree must be >= 1");
        int n = controlPoints.length - 1;
        if (knots.length != n + degree + 2)
            throw new IllegalArgumentException("Knots length must be n + degree + 2, got " + knots.length);
        this.degree = degree;
        this.controlPoints = controlPoints.clone();
        this.knots = knots.clone();
        if (weights != null) {
            if (weights.length != controlPoints.length)
                throw new IllegalArgumentException("Weights length must match control points");
            this.weights = weights.clone();
        } else {
            this.weights = new double[controlPoints.length];
            Arrays.fill(this.weights, 1.0);
        }
    }

    @Override
    public Vec3 pointAt(double u) {
        double[] N = basisFunctions(u);
        double wSum = 0;
        for (int i = 0; i <= numControlPoints(); i++) wSum += N[i] * weights[i];
        if (Math.abs(wSum) < EPS) return controlPoints[0];
        Vec3 sum = Vec3.ZERO;
        for (int i = 0; i <= numControlPoints(); i++) {
            double r = N[i] * weights[i] / wSum;
            sum = sum.add(controlPoints[i].mul(r));
        }
        return sum;
    }

    @Override
    public double getStartParam() {
        return knots[degree];
    }

    @Override
    public double getEndParam() {
        return knots[knots.length - 1 - degree];
    }

    @Override
    public CurveType getType() {
        return CurveType.NURBS;
    }

    /** 导数 C'(u)，解析计算 */
    public Vec3 derivativeAt(double u) {
        double[] N = basisFunctions(u);
        double[] Nd = basisDerivatives(u);
        Vec3 A = Vec3.ZERO;
        double wA = 0;
        Vec3 B = Vec3.ZERO;
        double wB = 0;
        int n = numControlPoints();
        for (int i = 0; i <= n; i++) {
            A = A.add(controlPoints[i].mul(Nd[i] * weights[i]));
            wA += Nd[i] * weights[i];
            B = B.add(controlPoints[i].mul(N[i] * weights[i]));
            wB += N[i] * weights[i];
        }
        if (Math.abs(wB) < EPS) return Vec3.UNIT_X;
        return A.sub(B.mul(wA / wB)).div(wB);
    }

    /** 计算某参数处的所有非零 B-spline 基函数值 */
    public double[] basisFunctions(double u) {
        int n = numControlPoints();
        double[] N = new double[n + 1];
        int span = findSpan(u);
        N[span] = 1.0;
        double[] left = new double[degree + 1];
        double[] right = new double[degree + 1];
        for (int j = 1; j <= degree; j++) {
            left[j] = u - knots[span + 1 - j];
            right[j] = knots[span + j] - u;
            double saved = 0;
            for (int r = 0; r < j; r++) {
                double denom = right[r + 1] + left[j - r];
                double tmp = N[span - j + 1 + r] / (Math.abs(denom) < EPS ? 1.0 : denom);
                N[span - j + 1 + r] = saved + right[r + 1] * tmp;
                saved = left[j - r] * tmp;
            }
            N[span + 1] = saved;
        }
        return N;
    }

    /** 基函数一阶导数 */
    public double[] basisDerivatives(double u) {
        int n = numControlPoints();
        double[] Nd = new double[n + 1];
        double[] N = basisFunctions(u);
        int span = findSpan(u);
        for (int i = span - degree; i <= span; i++) {
            double a = knots[i + degree] - knots[i];
            double b = knots[i + degree + 1] - knots[i + 1];
            double t1 = (Math.abs(a) < EPS) ? 0 : degree * N[i] / a;
            double t2 = (Math.abs(b) < EPS) ? 0 : degree * (i + 1 <= n ? N[i + 1] : 0) / b;
            Nd[i] = t1 - t2;
        }
        return Nd;
    }

    /** 找到 u 所在的节点区间索引 */
    public int findSpan(double u) {
        int n = numControlPoints();
        if (u >= knots[n + 1]) return n;
        if (u <= knots[degree]) return degree;
        int lo = degree, hi = n + 1;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (u < knots[mid]) hi = mid;
            else lo = mid + 1;
        }
        return lo - 1;
    }

    public int numControlPoints() {
        return controlPoints.length - 1;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof NURBSCurve)) return false;
        NURBSCurve that = (NURBSCurve) o;
        return degree == that.degree
                && Arrays.equals(controlPoints, that.controlPoints)
                && Arrays.equals(weights, that.weights)
                && Arrays.equals(knots, that.knots);
    }

    @Override
    public int hashCode() {
        return Objects.hash(degree, Arrays.hashCode(controlPoints),
                Arrays.hashCode(weights), Arrays.hashCode(knots));
    }

    @Override
    public String toString() {
        return String.format("NURBSCurve[deg=%d, cp=%d]", degree, controlPoints.length);
    }
}
