package com.example.aiparamcad.layer2.optimization;

import com.example.aiparamcad.layer2.optimization.solver.ScoreFunction;
import com.example.aiparamcad.layer1.analysis.DesignProposal;
import com.example.aiparamcad.layer2.optimization.strategy.*;

/**
 * Main optimization loop — picks strategy based on variable count,
 * wraps DesignEvaluator, and returns optimal parameters.
 */
public class OptimizationLoop {

    public OptimizationResult optimize(DesignProposal proposal, OptimizationConfig config) {
        VariableDefinition[] vars = proposal.variables.toArray(new VariableDefinition[0]);
        if (vars.length == 0) {
            return OptimizationResult.of(new double[0], 100.0,
                    emptyCandidate(proposal), 0, 0, true);
        }

        ScoreFunction.Target target = buildTarget(proposal);

        DesignEvaluator evaluator = new DesignEvaluator(proposal, target);

        OptimizationStrategy strategy;
        if (vars.length <= 3) {
            strategy = new GridSearchStrategy();
        } else {
            strategy = new NelderMeadStrategy();
        }

        return strategy.optimize(evaluator, vars, config);
    }

    private ScoreFunction.Target buildTarget(DesignProposal proposal) {
        ScoreFunction.Target t = new ScoreFunction.Target();

        // Apply design constraints from the proposal
        Object sfObj  = proposal.metadata.get("minSafetyFactor");
        Object defObj = proposal.metadata.get("maxDeflection");
        Object strObj = proposal.metadata.get("maxStress");
        Object wtObj  = proposal.metadata.get("maxWeight");
        Object costObj = proposal.metadata.get("maxCost");

        if (sfObj instanceof Number n)  t.minSafetyFactor = n.doubleValue();
        if (defObj instanceof Number n) t.maxDeflection  = n.doubleValue();
        if (strObj instanceof Number n) t.maxStress      = n.doubleValue();
        if (wtObj instanceof Number n)  t.maxWeight      = n.doubleValue();
        if (costObj instanceof Number n) t.maxCost       = n.doubleValue();

        // Set penalty weights based on objective priorities (defaults from ScoreFunction.Target)
        for (String obj : proposal.objectives) {
            if ("maximizeSafety".equals(obj)) t.weightSF = 80.0;
            if ("minimizeWeight".equals(obj)) t.maxWeight = 1.0; // aggressive
        }

        return t;
    }

    private ScoreFunction.DesignCandidate emptyCandidate(DesignProposal p) {
        ScoreFunction.DesignCandidate c = new ScoreFunction.DesignCandidate();
        c.label = p.title;
        c.safetyFactor = 99;
        return c;
    }
}
