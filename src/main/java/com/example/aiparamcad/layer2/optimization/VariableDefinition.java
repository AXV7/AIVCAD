package com.example.aiparamcad.layer2.optimization;

public class VariableDefinition {
    public String name;
    public double minValue;
    public double maxValue;
    public double initialValue;
    public double stepSize;
    public boolean isInteger;
    public VariableRole role = VariableRole.GEOMETRY;

    public VariableDefinition(String name, double min, double max, double init, double step) {
        this.name = name;
        this.minValue = min;
        this.maxValue = max;
        this.initialValue = init;
        this.stepSize = step;
    }

    public int gridPoints() {
        if (stepSize <= 0) return 1;
        return (int) Math.floor((maxValue - minValue) / stepSize) + 1;
    }

    public double clamp(double val) {
        return Math.max(minValue, Math.min(maxValue, val));
    }

    /** Verify value is within bounds */
    public boolean inBounds(double val) {
        return val >= minValue && val <= maxValue;
    }

    @Override
    public String toString() {
        return String.format("%s ∈ [%.2f, %.2f] step=%.4f", name, minValue, maxValue, stepSize);
    }
}
