package com.example.aiparamcad.layer2.optimization;

public class OptimizationConfig {
    public int maxIterations = 200;
    public double convergenceTol = 1e-4;
    public long timeLimitMs = 10_000;

    public static OptimizationConfig defaults() {
        return new OptimizationConfig();
    }

    public OptimizationConfig withMaxIterations(int n) {
        this.maxIterations = n;
        return this;
    }

    public OptimizationConfig withTimeLimit(long ms) {
        this.timeLimitMs = ms;
        return this;
    }
}
