package com.example.aiparamcad.layer2.optimization.strategy;

import com.example.aiparamcad.layer2.optimization.DesignEvaluator;
import com.example.aiparamcad.layer2.optimization.OptimizationConfig;
import com.example.aiparamcad.layer2.optimization.OptimizationResult;
import com.example.aiparamcad.layer2.optimization.VariableDefinition;

public interface OptimizationStrategy {
    OptimizationResult optimize(DesignEvaluator evaluator,
                                 VariableDefinition[] variables,
                                 OptimizationConfig config);
}
