package com.example.aiparamcad.layer3.modeling.parametric;

import java.util.*;

/**
 * 设计尺寸表，管理命名参数的集合。
 * 支持参数创建、查询、修改和公式定义。
 */
public class DimensionTable {

    private final Map<String, Parameter> parameters = new LinkedHashMap<>();

    public DimensionTable add(Parameter p) {
        parameters.put(p.getName(), p);
        return this;
    }

    public DimensionTable add(String name, double value) {
        return add(new Parameter(name, value));
    }

    public DimensionTable add(String name, double value, double min, double max) {
        return add(new Parameter(name, value, min, max));
    }

    public Parameter get(String name) {
        Parameter p = parameters.get(name);
        if (p == null) throw new NoSuchElementException("Parameter not found: " + name);
        return p;
    }

    public double getValue(String name) {
        return get(name).getValue();
    }

    public boolean contains(String name) {
        return parameters.containsKey(name);
    }

    public DimensionTable setValue(String name, double newValue) {
        Parameter old = get(name);
        parameters.put(name, old.withValue(newValue));
        return this;
    }

    public Set<String> names() {
        return Collections.unmodifiableSet(parameters.keySet());
    }

    public Collection<Parameter> all() {
        return Collections.unmodifiableCollection(parameters.values());
    }

    public int size() { return parameters.size(); }

    /**
     * 根据配置映射求值表达式中的引用。
     * 简单版本：均支持 ${name} 语法。
     */
    public double evaluate(String expression) {
        if (expression == null) return 0;
        String result = expression;
        for (Parameter p : parameters.values()) {
            result = result.replace("${" + p.getName() + "}", String.valueOf(p.getValue()));
        }
        try {
            return Double.parseDouble(result);
        } catch (NumberFormatException e) {
            return 0; // 无法求值的表达式返回 0
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("DimensionTable[\n");
        for (Parameter p : parameters.values()) {
            sb.append("  ").append(p).append("\n");
        }
        return sb.append("]").toString();
    }
}
