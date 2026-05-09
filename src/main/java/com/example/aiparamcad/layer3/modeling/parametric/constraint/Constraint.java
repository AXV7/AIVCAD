package com.example.aiparamcad.layer3.modeling.parametric.constraint;

import com.example.aiparamcad.layer3.modeling.parametric.sketch.*;

import java.util.Map;

/**
 * 约束：定义草图几何实体之间或实体与值之间的关系。
 * 求解器通过调整自由点来使约束误差归零。
 *
 * 约束可以有多个残差分量（例如重合约束包含 X 和 Y 两个分量）。
 * 默认情况下返回单个残差。
 */
public abstract class Constraint {

    protected final ConstraintType type;
    protected final double targetValue;

    protected Constraint(ConstraintType type, double targetValue) {
        this.type = type;
        this.targetValue = targetValue;
    }

    public ConstraintType getType() { return type; }
    public double getTargetValue() { return targetValue; }

    /** 此约束产生的残差数量（雅可比矩阵行数）。默认为 1。 */
    public int residualCount() { return 1; }

    /** 计算当前误差（单残差约束）。 */
    public abstract double evaluate();

    /**
     * 计算第 index 个残差分量。默认委托给 evaluate()。
     */
    public double evaluate(int index) {
        return evaluate();
    }

    /**
     * 写入此约束对指定变量的梯度（单残差约束）。
     */
    public abstract void accumulateGradient(Map<SketchPoint, Integer> pointToVarIndex, double[] grad);

    /**
     * 写入第 index 个残差分量的梯度。默认委托给单残差方法。
     */
    public void accumulateGradient(int index, Map<SketchPoint, Integer> pointToVarIndex, double[] grad) {
        accumulateGradient(pointToVarIndex, grad);
    }
}
