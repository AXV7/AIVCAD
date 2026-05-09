package com.example.aiparamcad.layer2.optimization.solver;

/**
 * 压杆稳定性检查（欧拉临界力 + Johnson 短柱修正）。
 *
 * 欧拉临界力: P_cr = π²EI / (KL)²
 *
 * 其中:
 *   K = 有效长度系数:
 *       1.0  — 两端铰支
 *       0.5  — 两端固支
 *       2.0  — 悬臂
 *       0.7  — 一端固支一端铰支
 *
 * 适用范围: 细长比 λ = KL/r > λ_critical ≈ √(2π²E/σ_y)
 * 短柱时用 Johnson 抛物线公式修正:
 *   P_cr_johnson = σ_y·A·(1 - σ_y·(KL/r)²/(4π²E))
 */
public class BucklingCheck {

    public enum EndCondition {
        PINNED_PINNED(1.0),
        FIXED_FIXED(0.5),
        FIXED_FREE(2.0),
        FIXED_PINNED(0.7);

        public final double K;
        EndCondition(double K) { this.K = K; }
    }

    public static class Conditions {
        public double length;             // mm
        public SectionProperties section;
        public EndCondition ends = EndCondition.PINNED_PINNED;
        public double axialLoad;          // N
        public double elasticModulus;     // MPa
        public double yieldStrength;      // MPa
    }

    public static class Result {
        public double slendernessRatio;   // λ = KL/r
        public double eulerLoad;          // N
        public double criticalLoad;       // N (含短柱修正)
        public double safetyFactor;
        public boolean isLongColumn;      // true = 欧拉, false = Johnson
        public boolean passed;

        @Override
        public String toString() {
            return String.format("Buckling[λ=%.1f, P_cr=%.0fN, SF=%.2f, %s, %s]",
                    slendernessRatio, criticalLoad, safetyFactor,
                    isLongColumn ? "欧拉" : "Johnson",
                    passed ? "PASS" : "FAIL");
        }
    }

    public Result analyze(Conditions c) {
        double K = c.ends.K;
        double L = c.length;
        double E = c.elasticModulus;
        double sigmaY = c.yieldStrength;
        double A = c.section.area;
        double rMin = Math.min(c.section.rx, c.section.ry);  // 最小回转半径

        if (rMin < 1e-12 || A < 1e-12) {
            Result fail = new Result();
            fail.passed = false;
            return fail;
        }

        double lambda = K * L / rMin;
        double P_euler = Math.PI * Math.PI * E * Math.min(c.section.Ixx, c.section.Iyy)
                / ((K * L) * (K * L));

        // 临界细长比（欧拉/Johnson 分界）
        double lambdaCrit = Math.sqrt(2 * Math.PI * Math.PI * E / sigmaY);

        double P_cr;
        boolean isLong = lambda > lambdaCrit;

        if (isLong) {
            P_cr = P_euler;
        } else {
            // Johnson 公式
            P_cr = sigmaY * A * (1 - sigmaY * lambda * lambda / (4 * Math.PI * Math.PI * E));
        }

        Result r = new Result();
        r.slendernessRatio = lambda;
        r.eulerLoad = P_euler;
        r.criticalLoad = P_cr;
        r.safetyFactor = c.axialLoad < 1e-6 ? 99 : P_cr / c.axialLoad;
        r.isLongColumn = isLong;
        r.passed = r.safetyFactor >= 1.0;
        return r;
    }
}
