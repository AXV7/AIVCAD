package com.example.aiparamcad.layer2.optimization.strategy;

import com.example.aiparamcad.layer2.optimization.*;
import java.util.Arrays;

public class NelderMeadStrategy implements OptimizationStrategy {

    private static final double ALPHA = 1.0;
    private static final double GAMMA = 2.0;
    private static final double RHO   = 0.5;
    private static final double SIGMA = 0.5;

    @Override
    public OptimizationResult optimize(DesignEvaluator evaluator,
                                        VariableDefinition[] vars,
                                        OptimizationConfig config) {
        long start = System.currentTimeMillis();
        int n = vars.length;
        int m = n + 1;

        double[][] simplex = new double[m][n];
        double[] scores = new double[m];

        for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                simplex[i][j] = vars[j].initialValue;
                if (i == j + 1) {
                    double offset = (vars[j].maxValue - vars[j].minValue) * 0.2;
                    simplex[i][j] = vars[j].clamp(vars[j].initialValue + offset);
                }
            }
        }

        for (int i = 0; i < m; i++) {
            scores[i] = evaluator.evaluate(simplex[i]);
        }

        int iterations = 0;
        int evaluations = m;

        while (iterations < config.maxIterations) {
            if (System.currentTimeMillis() - start > config.timeLimitMs) break;

            sort(simplex, scores);
            if (stdDev(scores) < config.convergenceTol) break;

            double[] centroid = centroid(simplex, n);

            // Reflect
            double[] reflected = scale(centroid, simplex[n], ALPHA);
            clamp(reflected, vars);
            double sf = evaluator.evaluate(reflected);
            evaluations++;

            if (sf > scores[n - 1] && sf <= scores[0]) {
                simplex[n] = reflected; scores[n] = sf;
            } else if (sf > scores[0]) {
                double[] expanded = scale(centroid, simplex[n], -GAMMA);
                clamp(expanded, vars);
                double se = evaluator.evaluate(expanded);
                evaluations++;
                if (se > sf) { simplex[n] = expanded; scores[n] = se; }
                else         { simplex[n] = reflected; scores[n] = sf; }
            } else {
                double[] contracted = scale(centroid, simplex[n], -RHO);
                clamp(contracted, vars);
                double sc = evaluator.evaluate(contracted);
                evaluations++;
                if (sc > scores[n]) {
                    simplex[n] = contracted; scores[n] = sc;
                } else {
                    for (int i = 1; i < m; i++) {
                        for (int j = 0; j < n; j++) {
                            simplex[i][j] = simplex[0][j] + SIGMA * (simplex[i][j] - simplex[0][j]);
                        }
                        clamp(simplex[i], vars);
                        scores[i] = evaluator.evaluate(simplex[i]);
                        evaluations++;
                    }
                }
            }
            iterations++;
        }

        sort(simplex, scores);
        long elapsed = System.currentTimeMillis() - start;
        var full = evaluator.evaluateFull(simplex[0]);
        boolean conv = stdDev(scores) < config.convergenceTol;

        return OptimizationResult.of(simplex[0].clone(), scores[0], full.candidate(),
                evaluations, elapsed, conv);
    }

    private void sort(double[][] simplex, double[] scores) {
        int n = scores.length;
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        Arrays.sort(idx, (a, b) -> Double.compare(scores[b], scores[a]));
        double[][] ss = new double[n][];
        double[] sv = new double[n];
        for (int i = 0; i < n; i++) { ss[i] = simplex[idx[i]]; sv[i] = scores[idx[i]]; }
        System.arraycopy(ss, 0, simplex, 0, n);
        System.arraycopy(sv, 0, scores, 0, n);
    }

    private double[] centroid(double[][] simplex, int n) {
        double[] c = new double[n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                c[j] += simplex[i][j];
        for (int j = 0; j < n; j++) c[j] /= n;
        return c;
    }

    private double[] scale(double[] centroid, double[] worst, double s) {
        double[] r = new double[centroid.length];
        for (int i = 0; i < r.length; i++)
            r[i] = centroid[i] + s * (centroid[i] - worst[i]);
        return r;
    }

    private void clamp(double[] point, VariableDefinition[] vars) {
        for (int i = 0; i < point.length; i++)
            point[i] = vars[i].clamp(point[i]);
    }

    private double stdDev(double[] vals) {
        double mean = Arrays.stream(vals).average().orElse(0);
        double var = Arrays.stream(vals).map(v -> (v - mean) * (v - mean)).average().orElse(0);
        return Math.sqrt(var);
    }
}
