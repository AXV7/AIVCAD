package com.example.aiparamcad.layer2.optimization.solver;

import com.example.aiparamcad.layer3.modeling.analysis.Analysis;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

/**
 * 梁求解器：欧拉-伯努利梁理论。
 *
 * 支持：
 *   悬臂梁 (端部集中力/均布力)
 *   简支梁 (中点集中力/均布力)
 *   传动轴 (弯扭组合)
 *
 * 截面属性由 SectionProperties 提供。
 */
public class BeamSolver {

    public enum Support { CANTILEVER, SIMPLY_SUPPORTED, FIXED_FIXED }
    public enum LoadType { POINT_END, UNIFORM, POINT_CENTER }

    public static class Conditions {
        public double length;           // mm
        public SectionProperties section;
        public Support support = Support.CANTILEVER;
        public LoadType loadType = LoadType.POINT_END;
        public double forceMagnitude;   // N
        public double torque;           // N·mm (轴用)
        public double elasticModulus;   // MPa
        public double yieldStrength;    // MPa
        public double density = 0;      // kg/mm³ (不填则不计算重量)
    }

    public static class Result {
        public double maxDeflection;      // mm
        public double maxBendingStress;   // MPa
        public double maxShearStress;     // MPa (扭剪)
        public double vonMisesStress;     // MPa
        public double safetyFactor;
        public double weight;             // kg
        public boolean passed;

        @Override
        public String toString() {
            return String.format("Beam[δ=%.3fmm, σ=%.1fMPa, SF=%.2f, W=%.3fkg, %s]",
                    maxDeflection, vonMisesStress, safetyFactor, weight,
                    passed ? "PASS" : "FAIL");
        }
    }

    public Result analyze(Conditions c) {
        SectionProperties sec = c.section;
        double L = c.length;
        double E = c.elasticModulus;
        double F = c.forceMagnitude;
        double I = sec.Ixx;  // 弯曲惯性矩

        // 挠度
        double deflection;
        double bendingMoment;
        switch (c.support) {
            case CANTILEVER:
                if (c.loadType == LoadType.UNIFORM) {
                    double w = F / L;
                    deflection = w * Math.pow(L, 4) / (8 * E * I);
                    bendingMoment = w * L * L / 2;
                } else {
                    deflection = F * Math.pow(L, 3) / (3 * E * I);
                    bendingMoment = F * L;
                }
                break;
            case SIMPLY_SUPPORTED:
                if (c.loadType == LoadType.UNIFORM) {
                    double w = F / L;
                    deflection = 5 * w * Math.pow(L, 4) / (384 * E * I);
                    bendingMoment = w * L * L / 8;
                } else {
                    deflection = F * Math.pow(L, 3) / (48 * E * I);
                    bendingMoment = F * L / 4;
                }
                break;
            case FIXED_FIXED:
                if (c.loadType == LoadType.UNIFORM) {
                    double w = F / L;
                    deflection = w * Math.pow(L, 4) / (384 * E * I);
                    bendingMoment = w * L * L / 12;
                } else {
                    deflection = F * Math.pow(L, 3) / (192 * E * I);
                    bendingMoment = F * L / 8;
                }
                break;
            default:
                deflection = 0; bendingMoment = 0;
        }

        // 弯曲应力
        double bendingStress = bendingMoment / Math.max(sec.SxTop, sec.SxBot);

        // 扭转应力 (如有扭矩)
        double shearStress = 0;
        if (c.torque > 0 && sec.area > 1e-15) {
            double J = sec.Ixx + sec.Iyy;  // 极惯性矩 (对圆截面精确)
            double rMax = Math.max(Math.abs(sec.yMin), Math.abs(sec.yMax));
            if (rMax > 1e-12 && J > 1e-15) {
                shearStress = c.torque * rMax / J;
            }
        }

        // Von Mises 等效应力
        double vm = Math.sqrt(bendingStress * bendingStress + 3 * shearStress * shearStress);

        double sf = (vm < 1e-9) ? 99 : c.yieldStrength / vm;

        // 重量
        double weight = c.density > 0 ? c.density * sec.area * L : 0;

        Result r = new Result();
        r.maxDeflection = deflection;
        r.maxBendingStress = bendingStress;
        r.maxShearStress = shearStress;
        r.vonMisesStress = vm;
        r.safetyFactor = sf;
        r.weight = weight;
        r.passed = sf >= 1.0;
        return r;
    }

    /** 从 Shell 自动推断梁参数 (通过包围盒 + 最小截面估算) */
    public Result analyzeFromShell(Shell shell, Vec3 loadPoint, Vec3 loadVector,
                                    double elasticModulus, double yieldStrength, double density) {
        Analysis.BoundingBox bb = Analysis.getBoundingBox(shell);
        Vec3 size = bb.size();

        // 找最长方向作为梁长
        double L;
        SectionProperties sec;
        if (size.x >= size.y && size.x >= size.z) {
            L = size.x;
            sec = SectionProperties.rectangle(size.y, size.z);
        } else if (size.y >= size.x && size.y >= size.z) {
            L = size.y;
            sec = SectionProperties.rectangle(size.x, size.z);
        } else {
            L = size.z;
            sec = SectionProperties.rectangle(size.x, size.y);
        }

        Conditions c = new Conditions();
        c.length = L;
        c.section = sec;
        c.forceMagnitude = loadVector.length();
        c.elasticModulus = elasticModulus;
        c.yieldStrength = yieldStrength;
        c.density = density;
        return analyze(c);
    }
}
