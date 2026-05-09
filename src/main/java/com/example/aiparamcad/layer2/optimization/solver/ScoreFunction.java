package com.example.aiparamcad.layer2.optimization.solver;

import java.util.*;

/**
 * 多目标评分函数，将仿真结果聚合为单一评分供 AI 优化决策。
 *
 * 评分公式（惩罚函数法）:
 *   score = baseScore - Σ weight_i * violation_i²
 *
 * baseScore = 100 - costPenalty - weightPenalty
 * violation = max(0, required - actual) / required  (归一化缺额)
 *
 * 得分越高越好，100 = 完美。
 */
public class ScoreFunction {

    public static class Target {
        public double minSafetyFactor = 1.5;
        public double maxDeflection = Double.POSITIVE_INFINITY;  // mm
        public double maxStress = Double.POSITIVE_INFINITY;      // MPa
        public double maxWeight = Double.POSITIVE_INFINITY;      // kg
        public double maxCost = Double.POSITIVE_INFINITY;        // 元

        // 违规惩罚权重
        public double weightSF = 50.0;
        public double weightDeflection = 30.0;
        public double weightStress = 40.0;
    }

    public static class DesignCandidate {
        public String label;
        public double safetyFactor;
        public double maxDeflection;
        public double maxStress;
        public double weight;
        public double cost;
        public Map<String, Object> extra = new LinkedHashMap<>();

        @Override
        public String toString() {
            return String.format("%s[SF=%.2f, δ=%.3f, σ=%.1f, W=%.3fkg, ¥%.1f]",
                    label, safetyFactor, maxDeflection, maxStress, weight, cost);
        }
    }

    /** 对单个候选方案评分 */
    public double score(DesignCandidate c, Target target) {
        double penalty = 0;

        // 安全系数违规
        if (c.safetyFactor < target.minSafetyFactor) {
            double v = (target.minSafetyFactor - c.safetyFactor) / target.minSafetyFactor;
            penalty += target.weightSF * v * v;
        }

        // 挠度违规
        if (c.maxDeflection > target.maxDeflection && target.maxDeflection > 0
                && target.maxDeflection < Double.POSITIVE_INFINITY) {
            double v = (c.maxDeflection - target.maxDeflection) / target.maxDeflection;
            penalty += target.weightDeflection * v * v;
        }

        // 应力违规
        if (c.maxStress > target.maxStress && target.maxStress > 0
                && target.maxStress < Double.POSITIVE_INFINITY) {
            double v = (c.maxStress - target.maxStress) / target.maxStress;
            penalty += target.weightStress * v * v;
        }

        // 基础分
        double base = 100;

        // 重量惩罚 (轻量化奖励)
        if (c.weight > target.maxWeight && target.maxWeight > 0
                && target.maxWeight < Double.POSITIVE_INFINITY) {
            base -= 20 * c.weight / target.maxWeight;
        } else if (c.weight > 0 && target.maxWeight > 0 && target.maxWeight < Double.POSITIVE_INFINITY) {
            base -= 10 * c.weight / target.maxWeight; // 轻于目标仍轻微扣分
        }

        // 成本惩罚
        if (c.cost > target.maxCost && target.maxCost > 0
                && target.maxCost < Double.POSITIVE_INFINITY) {
            base -= 20 * c.cost / target.maxCost;
        } else if (c.cost > 0 && target.maxCost > 0 && target.maxCost < Double.POSITIVE_INFINITY) {
            base -= 10 * c.cost / target.maxCost;
        }

        return Math.max(0, base - penalty);
    }

    /** 从 BeamSolver.Result 构造候选方案 */
    public static DesignCandidate fromBeamResult(String label, BeamSolver.Result r,
                                                   double costPerKg) {
        DesignCandidate c = new DesignCandidate();
        c.label = label;
        c.safetyFactor = r.safetyFactor;
        c.maxDeflection = r.maxDeflection;
        c.maxStress = r.vonMisesStress;
        c.weight = r.weight;
        c.cost = r.weight * costPerKg;
        return c;
    }

    /** 从 PressureVessel.Result 构造候选方案 */
    public static DesignCandidate fromVesselResult(String label, PressureVessel.Result r,
                                                     double costPerKg) {
        DesignCandidate c = new DesignCandidate();
        c.label = label;
        c.safetyFactor = r.safetyFactor;
        c.maxStress = r.vonMisesStress;
        c.weight = r.weight;
        c.cost = r.weight * costPerKg;
        return c;
    }

    /** 从 GearContact.Result 构造候选方案 */
    public static DesignCandidate fromGearResult(String label, GearContact.Result r,
                                                   double weight, double costPerKg) {
        DesignCandidate c = new DesignCandidate();
        c.label = label;
        c.safetyFactor = Math.min(r.contactSafety, r.bendingSafety);
        c.maxStress = Math.max(r.contactStress, r.bendingStress);
        c.weight = weight;
        c.cost = weight * costPerKg;
        return c;
    }

    /** 从 BucklingCheck.Result 构造候选方案 */
    public static DesignCandidate fromBucklingResult(String label, BucklingCheck.Result r,
                                                       double weight, double costPerKg) {
        DesignCandidate c = new DesignCandidate();
        c.label = label;
        c.safetyFactor = r.safetyFactor;
        c.weight = weight;
        c.cost = weight * costPerKg;
        return c;
    }

    /** 批量评分并排序 */
    public List<DesignCandidate> rank(List<DesignCandidate> candidates, Target target) {
        List<DesignCandidate> sorted = new ArrayList<>(candidates);
        sorted.sort(Comparator.comparingDouble(c -> -score(c, target)));
        return sorted;
    }

    /** 综合评分（多求解器合并）*/
    public DesignCandidate mergeAndScore(String label,
                                          List<DesignCandidate> subResults,
                                          Target target) {
        DesignCandidate merged = new DesignCandidate();
        merged.label = label;
        merged.safetyFactor = subResults.stream()
                .mapToDouble(c -> c.safetyFactor).min().orElse(0);
        merged.maxDeflection = subResults.stream()
                .mapToDouble(c -> c.maxDeflection).max().orElse(0);
        merged.maxStress = subResults.stream()
                .mapToDouble(c -> c.maxStress).max().orElse(0);
        merged.weight = subResults.stream()
                .mapToDouble(c -> c.weight).sum();
        merged.cost = subResults.stream()
                .mapToDouble(c -> c.cost).sum();
        return merged;
    }
}
