package com.example.aiparamcad.layer2.optimization;

import com.example.aiparamcad.layer2.optimization.solver.*;
import com.example.aiparamcad.layer1.analysis.DesignDomain;
import com.example.aiparamcad.layer1.analysis.DesignProposal;

public class DesignEvaluator {

    private final DesignProposal proposal;
    private final ScoreFunction scoreFn;
    private final ScoreFunction.Target target;

    public DesignEvaluator(DesignProposal proposal, ScoreFunction.Target target) {
        this.proposal = proposal;
        this.scoreFn = new ScoreFunction();
        this.target = target;
    }

    public double evaluate(double[] params) {
        return evaluateFull(params).score;
    }

    public DesignCandidateWithScore evaluateFull(double[] params) {
        DesignDomain domain = proposal.domain;
        Object conditions = ParamMapping.map(proposal, params);

        ScoreFunction.DesignCandidate candidate = switch (domain) {
            case BEAM, SHAFT, COLUMN, BRACKET -> {
                BeamSolver.Conditions c = (BeamSolver.Conditions) conditions;
                BeamSolver.Result r = new BeamSolver().analyze(c);
                yield ScoreFunction.fromBeamResult(proposal.title, r,
                        proposal.recommendedMaterial.costPerKg);
            }
            case PRESSURE_VESSEL, PIPE -> {
                PressureVessel.Conditions c = (PressureVessel.Conditions) conditions;
                PressureVessel.Result r = new PressureVessel().analyze(c);
                yield ScoreFunction.fromVesselResult(proposal.title, r,
                        proposal.recommendedMaterial.costPerKg);
            }
            case GEAR_PAIR -> {
                GearContact.Conditions c = (GearContact.Conditions) conditions;
                GearContact.Result r = new GearContact().analyze(c);
                double weight = Math.PI * c.radiusA * c.radiusA * c.faceWidth
                        * proposal.recommendedMaterial.density;
                yield ScoreFunction.fromGearResult(proposal.title, r, weight,
                        proposal.recommendedMaterial.costPerKg);
            }
            default -> {
                var fb = new ScoreFunction.DesignCandidate();
                fb.label = proposal.title;
                fb.safetyFactor = 99;
                yield fb;
            }
        };

        double score = scoreFn.score(candidate, target);
        return new DesignCandidateWithScore(candidate, score);
    }

    public record DesignCandidateWithScore(ScoreFunction.DesignCandidate candidate, double score) {}
}
