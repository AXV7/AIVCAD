package com.example.aiparamcad.layer2.optimization.solver;

/**
 * 薄壁压力容器求解器。
 *
 * 圆柱壳:
 *   环向应力 σ_h = p·R/t
 *   纵向应力 σ_l = p·R/(2t)
 *
 * 球壳:
 *   薄膜应力 σ = p·R/(2t)
 *
 * 适用条件: t/R < 0.1 (薄壁假设)
 */
public class PressureVessel {

    public enum Shape { CYLINDRICAL, SPHERICAL }

    public static class Conditions {
        public Shape shape = Shape.CYLINDRICAL;
        public double innerRadius;       // mm
        public double wallThickness;     // mm
        public double internalPressure;  // MPa
        public double yieldStrength;     // MPa
        public double density = 0;       // kg/mm³
    }

    public static class Result {
        public double hoopStress;        // MPa
        public double longitudinalStress;// MPa
        public double vonMisesStress;    // MPa
        public double safetyFactor;
        public double weight;            // kg
        public double volume;            // mm³ 内容积
        public boolean passed;

        @Override
        public String toString() {
            return String.format("Vessel[σ_h=%.1f, σ_l=%.1f, SF=%.2f, V=%.0fmm³, %s]",
                    hoopStress, longitudinalStress, safetyFactor, volume,
                    passed ? "PASS" : "FAIL");
        }
    }

    public Result analyze(Conditions c) {
        double R = c.innerRadius;
        double t = c.wallThickness;
        double p = c.internalPressure;

        if (t < 1e-9) {
            Result r = new Result();
            r.passed = false;
            return r;
        }

        double ratio = t / R;
        Result r = new Result();

        if (c.shape == Shape.CYLINDRICAL) {
            r.hoopStress = p * R / t;
            r.longitudinalStress = p * R / (2 * t);
            // Von Mises (平面应力): σ_vm = √(σ_h² - σ_h·σ_l + σ_l²)
            double sh = r.hoopStress, sl = r.longitudinalStress;
            r.vonMisesStress = Math.sqrt(sh * sh - sh * sl + sl * sl);
            r.volume = Math.PI * R * R; // 单位长度
        } else {
            r.hoopStress = p * R / (2 * t);
            r.longitudinalStress = r.hoopStress;
            r.vonMisesStress = r.hoopStress;
            r.volume = 4.0 / 3.0 * Math.PI * R * R * R;
        }

        r.safetyFactor = r.vonMisesStress < 1e-9 ? 99 : c.yieldStrength / r.vonMisesStress;
        r.passed = r.safetyFactor >= 1.0 && ratio < 0.1;

        if (c.density > 0) {
            double surfaceArea = c.shape == Shape.CYLINDRICAL
                    ? 2 * Math.PI * (R + t / 2)  // 单位长度
                    : 4 * Math.PI * Math.pow(R + t / 2, 2);
            r.weight = c.density * surfaceArea * t;
        }

        return r;
    }
}
