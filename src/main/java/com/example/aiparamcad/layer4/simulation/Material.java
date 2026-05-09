package com.example.aiparamcad.layer4.simulation;

public class Material {
    public String name;
    public double elasticModulus;   // MPa
    public double poissonRatio;
    public double density;          // kg/mm³
    public double yieldStrength;    // MPa
    public double ultimateStrength; // MPa
    public double costPerKg = 1.0;  // 元/kg

    // Thermal properties
    public double thermalConductivity;  // W/(mm·K) — note mm units
    public double specificHeat;         // J/(kg·K)
    public double thermalExpansion;     // 1/K

    // S-N fatigue (Basquin: σ_a = σ_f' * (2N_f)^b)
    public double fatigueStrengthCoeff = 900;   // σ_f' in MPa
    public double fatigueStrengthExponent = -0.1; // b
    public double enduranceLimit = 200;         // MPa, infinite life threshold
    public double fatigueDuctilityCoeff = 0.5;   // ε_f'
    public double fatigueDuctilityExponent = -0.6; // c

    public Material(String name, double E, double nu, double rho,
                    double yield, double ultimate) {
        this.name = name;
        this.elasticModulus = E;
        this.poissonRatio = nu;
        this.density = rho;
        this.yieldStrength = yield;
        this.ultimateStrength = ultimate;
    }

    /** Shear modulus G = E/(2(1+ν)) */
    public double shearModulus() {
        return elasticModulus / (2 * (1 + poissonRatio));
    }

    // Presets
    public static final Material STEEL_AISI_1020 =
            new Material("AISI 1020 Steel", 200_000, 0.29, 7.85e-6, 350, 420);
    public static final Material AL_6061_T6 =
            new Material("AL 6061-T6", 69_000, 0.33, 2.70e-6, 276, 310);
    public static final Material TI_6AL4V =
            new Material("Ti-6Al-4V", 113_800, 0.34, 4.43e-6, 880, 950);

    static {
        STEEL_AISI_1020.costPerKg = 5.0;
        AL_6061_T6.costPerKg = 20.0;
        TI_6AL4V.costPerKg = 150.0;

        // Thermal: k in W/(mm·K), cp in J/(kg·K), α in 1/K
        STEEL_AISI_1020.thermalConductivity = 0.050;   // 50 W/(m·K)
        STEEL_AISI_1020.specificHeat = 500;
        STEEL_AISI_1020.thermalExpansion = 1.2e-5;

        AL_6061_T6.thermalConductivity = 0.167;        // 167 W/(m·K)
        AL_6061_T6.specificHeat = 896;
        AL_6061_T6.thermalExpansion = 2.4e-5;

        TI_6AL4V.thermalConductivity = 0.0072;         // 7.2 W/(m·K)
        TI_6AL4V.specificHeat = 560;
        TI_6AL4V.thermalExpansion = 9.0e-6;

        // Fatigue (S-N curve parameters from literature)
        STEEL_AISI_1020.fatigueStrengthCoeff = 900;
        STEEL_AISI_1020.fatigueStrengthExponent = -0.1;
        STEEL_AISI_1020.enduranceLimit = 210;

        AL_6061_T6.fatigueStrengthCoeff = 600;
        AL_6061_T6.fatigueStrengthExponent = -0.08;
        AL_6061_T6.enduranceLimit = 100;

        TI_6AL4V.fatigueStrengthCoeff = 1500;
        TI_6AL4V.fatigueStrengthExponent = -0.07;
        TI_6AL4V.enduranceLimit = 500;
    }

    @Override
    public String toString() {
        return String.format("Material[%s E=%.0fGPa σ_y=%.0fMPa ρ=%.1fg/cm³]",
                name, elasticModulus / 1000.0, yieldStrength, density * 1_000_000);
    }
}
