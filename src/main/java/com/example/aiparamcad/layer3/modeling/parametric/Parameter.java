package com.example.aiparamcad.layer3.modeling.parametric;

/**
 * 命名的数值参数，支持表达式求值和边界约束。
 * 不可变值类型——修改时创建新实例。
 */
public class Parameter {

    private final String name;
    private final double value;
    private final double minValue;
    private final double maxValue;
    private final String expression;

    public Parameter(String name, double value) {
        this(name, value, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, null);
    }

    public Parameter(String name, double value, double minValue, double maxValue) {
        this(name, value, minValue, maxValue, null);
    }

    public Parameter(String name, double value, double minValue, double maxValue, String expression) {
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("Parameter name required");
        this.name = name;
        this.value = clamp(value, minValue, maxValue);
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.expression = expression;
    }

    public String getName() { return name; }
    public double getValue() { return value; }
    public double getMinValue() { return minValue; }
    public double getMaxValue() { return maxValue; }
    public String getExpression() { return expression; }
    public boolean isBounded() { return !Double.isInfinite(minValue) || !Double.isInfinite(maxValue); }

    public Parameter withValue(double newValue) {
        return new Parameter(name, newValue, minValue, maxValue, expression);
    }

    public Parameter withBounds(double min, double max) {
        return new Parameter(name, value, min, max, expression);
    }

    public Parameter withExpression(String expr) {
        return new Parameter(name, value, minValue, maxValue, expr);
    }

    private static double clamp(double v, double min, double max) {
        if (v < min) return min;
        if (v > max) return max;
        return v;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Parameter p)) return false;
        return name.equals(p.name);
    }

    @Override
    public int hashCode() { return name.hashCode(); }

    @Override
    public String toString() {
        return String.format("%s = %.6f", name, value);
    }
}
