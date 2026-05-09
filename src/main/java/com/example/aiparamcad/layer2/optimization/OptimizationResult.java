package com.example.aiparamcad.layer2.optimization;

import com.example.aiparamcad.layer2.optimization.solver.ScoreFunction;

import java.util.*;

public class OptimizationResult {
    public double[] optimalParams;
    public double bestScore;
    public ScoreFunction.DesignCandidate bestCandidate;
    public List<IterationRecord> history = new ArrayList<>();
    public int iterationsUsed;
    public long elapsedMs;
    public boolean converged;

    public static class IterationRecord {
        public double[] params;
        public double score;
    }

    public static OptimizationResult of(double[] params, double score,
                                         ScoreFunction.DesignCandidate candidate,
                                         int iterations, long elapsed, boolean converged) {
        OptimizationResult r = new OptimizationResult();
        r.optimalParams = params;
        r.bestScore = score;
        r.bestCandidate = candidate;
        r.iterationsUsed = iterations;
        r.elapsedMs = elapsed;
        r.converged = converged;
        return r;
    }

    @Override
    public String toString() {
        return String.format("OptResult[score=%.2f, iters=%d, time=%dms, conv=%s]",
                bestScore, iterationsUsed, elapsedMs, converged);
    }
}
