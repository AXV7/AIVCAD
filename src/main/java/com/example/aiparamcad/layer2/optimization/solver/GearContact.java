package com.example.aiparamcad.layer2.optimization.solver;

/**
 * 齿轮接触应力求解器（赫兹线接触理论）。
 *
 * σ_H = √( F_t · E* / (π · b · R*) )
 *
 * 其中:
 *   F_t = 切向力
 *   E*  = 等效弹性模量 = 2 / ((1-ν₁²)/E₁ + (1-ν₂²)/E₂)
 *   R*  = 等效曲率半径 = 1 / (1/R₁ + 1/R₂)
 *   b   = 齿宽
 *
 * 也包含齿根弯曲应力 (Lewis 公式):
 *   σ_F = F_t / (b · m · Y)
 *
 * 其中 Y = Lewis 形状系数
 */
public class GearContact {

    public static class Conditions {
        // 齿轮 A
        public double radiusA;           // 节圆半径 mm
        public int teethA;
        public double module;            // 模数 mm
        // 齿轮 B
        public double radiusB;
        public double teethB;
        // 共同
        public double faceWidth;         // 齿宽 mm
        public double pressureAngle = 20; // 压力角 °
        public double torque;            // N·mm (主动轮)
        public double elasticModulus;    // MPa (两轮相同材料)
        public double poissonRatio = 0.3;
        public double yieldStrength;     // MPa
        public double fatigueLimit;      // MPa (弯曲疲劳)
    }

    public static class Result {
        public double tangentialForce;    // N
        public double contactStress;      // MPa
        public double bendingStress;      // MPa (齿根)
        public double contactSafety;
        public double bendingSafety;
        public boolean passed;

        @Override
        public String toString() {
            return String.format("Gear[σ_H=%.0f, σ_F=%.0f, SF_contact=%.2f, SF_bend=%.2f, %s]",
                    contactStress, bendingStress, contactSafety, bendingSafety,
                    passed ? "PASS" : "FAIL");
        }
    }

    public Result analyze(Conditions c) {
        // 切向力
        double Ft = c.torque / c.radiusA;

        // 等效弹性模量
        double E1 = c.elasticModulus, nu = c.poissonRatio;
        double Estar = E1 / (2 * (1 - nu * nu));  // 两轮相同材料简化

        // 等效曲率半径
        double R1 = c.radiusA * Math.sin(Math.toRadians(c.pressureAngle));
        double R2 = c.radiusB * Math.sin(Math.toRadians(c.pressureAngle));
        double Rstar = 1.0 / (1.0 / R1 + 1.0 / R2);

        // 赫兹接触应力
        double sigmaH = Math.sqrt(Ft * Estar / (Math.PI * c.faceWidth * Rstar));

        // Lewis 齿根弯曲应力
        double Y = lewisFormFactor((int) c.teethA);
        double m = c.module;
        double sigmaF = Ft / (c.faceWidth * m * Y);

        // 许用接触应力 ≈ 2.5 × 疲劳极限 (AGMA 近似)
        double allowableContact = 2.5 * c.fatigueLimit;
        double allowableBending = c.fatigueLimit;

        Result r = new Result();
        r.tangentialForce = Ft;
        r.contactStress = sigmaH;
        r.bendingStress = sigmaF;
        r.contactSafety = sigmaH < 1e-9 ? 99 : allowableContact / sigmaH;
        r.bendingSafety = sigmaF < 1e-9 ? 99 : allowableBending / sigmaF;
        r.passed = r.contactSafety >= 1.0 && r.bendingSafety >= 1.0;
        return r;
    }

    /** Lewis 形状系数 (近似) */
    private double lewisFormFactor(int teeth) {
        if (teeth <= 12) return 0.24;
        if (teeth <= 14) return 0.27;
        if (teeth <= 17) return 0.29;
        if (teeth <= 21) return 0.31;
        if (teeth <= 26) return 0.33;
        if (teeth <= 34) return 0.35;
        if (teeth <= 54) return 0.37;
        return 0.39;
    }
}
