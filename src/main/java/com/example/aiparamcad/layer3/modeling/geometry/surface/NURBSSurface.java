package com.example.aiparamcad.layer3.modeling.geometry.surface;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.Arrays;
import java.util.Objects;

/**
 * NURBS 曲面（张量积）。
 * 参数域 (u,v) ∈ [u_{degU}, u_{m+1}] × [v_{degV}, v_{n+1}]。
 * 不可变。
 */
public class NURBSSurface extends Surface {

    public final int degU, degV;
    public final Vec3[][] controlPoints; // [m+1][n+1]
    public final double[][] weights;     // [m+1][n+1]
    public final double[] knotsU, knotsV;

    private static final double EPS = 1e-12;

    public NURBSSurface(int degU, int degV,
                        Vec3[][] controlPoints,
                        double[][] weights,
                        double[] knotsU, double[] knotsV) {
        if (degU < 1 || degV < 1) throw new IllegalArgumentException("Degrees must be >= 1");
        int m = controlPoints.length - 1;
        int n = controlPoints[0].length - 1;
        if (knotsU.length != m + degU + 2)
            throw new IllegalArgumentException("knotsU length mismatch");
        if (knotsV.length != n + degV + 2)
            throw new IllegalArgumentException("knotsV length mismatch");
        this.degU = degU;
        this.degV = degV;
        this.knotsU = knotsU.clone();
        this.knotsV = knotsV.clone();
        this.controlPoints = deepCopy(controlPoints);
        if (weights != null) {
            this.weights = deepCopy(weights);
        } else {
            this.weights = new double[m + 1][n + 1];
            for (int i = 0; i <= m; i++)
                for (int j = 0; j <= n; j++)
                    this.weights[i][j] = 1.0;
        }
    }

    /** 从 NURBS 控制数据构建 NURBS 曲面。控制点按 [i][j] 布局。 */
    public static NURBSSurface fromControlGrid(int degU, int degV,
                                               Vec3[][] cp, double[][] w,
                                               double[] ku, double[] kv) {
        return new NURBSSurface(degU, degV, cp, w, ku, kv);
    }

    @Override
    public Vec3 pointAt(double u, double v) {
        int spanU = findSpanU(u);
        int spanV = findSpanV(v);
        double[] Nu = basisFunctionsU(u, spanU);
        double[] Nv = basisFunctionsV(v, spanV);
        Vec3 Sw = Vec3.ZERO;
        double wSum = 0;
        for (int i = 0; i <= degU; i++) {
            int ci = spanU - degU + i;
            for (int j = 0; j <= degV; j++) {
                int cj = spanV - degV + j;
                double r = Nu[i] * Nv[j] * weights[ci][cj];
                Sw = Sw.add(controlPoints[ci][cj].mul(r));
                wSum += r;
            }
        }
        return (Math.abs(wSum) < EPS) ? controlPoints[0][0] : Sw.div(wSum);
    }

    @Override
    public double getUMin() { return knotsU[degU]; }
    @Override
    public double getUMax() { return knotsU[knotsU.length - 1 - degU]; }
    @Override
    public double getVMin() { return knotsV[degV]; }
    @Override
    public double getVMax() { return knotsV[knotsV.length - 1 - degV]; }

    @Override
    public SurfaceType getType() { return SurfaceType.NURBS; }

    public int numControlU() { return controlPoints.length - 1; }
    public int numControlV() { return controlPoints[0].length - 1; }

    // ---- span / basis ----
    private int findSpanU(double u) {
        int m = numControlU();
        if (u >= knotsU[m + 1]) return m;
        if (u <= knotsU[degU]) return degU;
        int lo = degU, hi = m + 1;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (u < knotsU[mid]) hi = mid;
            else lo = mid + 1;
        }
        return lo - 1;
    }

    private int findSpanV(double v) {
        int n = numControlV();
        if (v >= knotsV[n + 1]) return n;
        if (v <= knotsV[degV]) return degV;
        int lo = degV, hi = n + 1;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (v < knotsV[mid]) hi = mid;
            else lo = mid + 1;
        }
        return lo - 1;
    }

    private double[] basisFunctionsU(double u, int span) {
        int m = numControlU();
        double[] N = new double[m + 1];
        N[span] = 1.0;
        double[] left = new double[degU + 1];
        double[] right = new double[degU + 1];
        for (int j = 1; j <= degU; j++) {
            left[j] = u - knotsU[span + 1 - j];
            right[j] = knotsU[span + j] - u;
            double saved = 0;
            for (int r = 0; r < j; r++) {
                double denom = right[r + 1] + left[j - r];
                double tmp = N[span - j + 1 + r] / (Math.abs(denom) < EPS ? 1.0 : denom);
                N[span - j + 1 + r] = saved + right[r + 1] * tmp;
                saved = left[j - r] * tmp;
            }
            N[span + 1] = saved;
        }
        // Extract non-zero window
        double[] result = new double[degU + 1];
        for (int i = 0; i <= degU; i++)
            result[i] = N[span - degU + i];
        return result;
    }

    private double[] basisFunctionsV(double v, int span) {
        int n = numControlV();
        double[] N = new double[n + 1];
        N[span] = 1.0;
        double[] left = new double[degV + 1];
        double[] right = new double[degV + 1];
        for (int j = 1; j <= degV; j++) {
            left[j] = v - knotsV[span + 1 - j];
            right[j] = knotsV[span + j] - v;
            double saved = 0;
            for (int r = 0; r < j; r++) {
                double denom = right[r + 1] + left[j - r];
                double tmp = N[span - j + 1 + r] / (Math.abs(denom) < EPS ? 1.0 : denom);
                N[span - j + 1 + r] = saved + right[r + 1] * tmp;
                saved = left[j - r] * tmp;
            }
            N[span + 1] = saved;
        }
        double[] result = new double[degV + 1];
        for (int j = 0; j <= degV; j++)
            result[j] = N[span - degV + j];
        return result;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof NURBSSurface)) return false;
        NURBSSurface that = (NURBSSurface) o;
        return degU == that.degU && degV == that.degV
                && Arrays.deepEquals(controlPoints, that.controlPoints)
                && Arrays.deepEquals(weights, that.weights)
                && Arrays.equals(knotsU, that.knotsU)
                && Arrays.equals(knotsV, that.knotsV);
    }

    @Override
    public int hashCode() {
        return Objects.hash(degU, degV, Arrays.deepHashCode(controlPoints),
                Arrays.deepHashCode(weights), Arrays.hashCode(knotsU), Arrays.hashCode(knotsV));
    }

    @Override
    public String toString() {
        return String.format("NURBSSurface[deg=(%d,%d), cp=(%d,%d)]",
                degU, degV, numControlU() + 1, numControlV() + 1);
    }

    private static Vec3[][] deepCopy(Vec3[][] src) {
        Vec3[][] dst = new Vec3[src.length][];
        for (int i = 0; i < src.length; i++) dst[i] = src[i].clone();
        return dst;
    }

    private static double[][] deepCopy(double[][] src) {
        double[][] dst = new double[src.length][];
        for (int i = 0; i < src.length; i++) dst[i] = src[i].clone();
        return dst;
    }
}
