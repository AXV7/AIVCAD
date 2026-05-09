package com.example.aiparamcad.layer2.optimization.strategy;

import com.example.aiparamcad.layer2.optimization.solver.ScoreFunction;
import com.example.aiparamcad.layer2.optimization.*;

public class GridSearchStrategy implements OptimizationStrategy {

    @Override
    public OptimizationResult optimize(DesignEvaluator evaluator,
                                        VariableDefinition[] variables,
                                        OptimizationConfig config) {
        long start = System.currentTimeMillis();
        int n = variables.length;

        double[][] axes = new double[n][];
        int totalCombos = 1;
        for (int i = 0; i < n; i++) {
            int steps = variables[i].gridPoints();
            if (steps > 100) steps = 100;
            axes[i] = new double[steps];
            for (int j = 0; j < steps; j++) {
                axes[i][j] = variables[i].minValue + j * variables[i].stepSize;
            }
            totalCombos *= steps;
        }

        double[] bestParams = new double[n];
        double bestScore = Double.NEGATIVE_INFINITY;
        ScoreFunction.DesignCandidate bestCandidate = null;
        int[] indices = new int[n];
        double[] current = new double[n];
        int evaluated = 0;

        while (indices[0] < axes[0].length && evaluated < totalCombos) {
            for (int i = 0; i < n; i++) current[i] = axes[i][indices[i]];

            var full = evaluator.evaluateFull(current);
            evaluated++;

            if (full.score() > bestScore) {
                bestScore = full.score();
                bestParams = current.clone();
                bestCandidate = full.candidate();
            }

            if (System.currentTimeMillis() - start > config.timeLimitMs) break;

            int pos = n - 1;
            while (pos >= 0) {
                indices[pos]++;
                if (indices[pos] < axes[pos].length) break;
                indices[pos] = 0;
                pos--;
            }
            if (pos < 0) break;
        }

        long elapsed = System.currentTimeMillis() - start;
        return OptimizationResult.of(bestParams, bestScore, bestCandidate,
                evaluated, elapsed, true);
    }
}
