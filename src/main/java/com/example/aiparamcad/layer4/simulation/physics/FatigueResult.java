package com.example.aiparamcad.layer4.simulation.physics;

public class FatigueResult extends PhysicsResult {
    public double minCyclesToFailure;
    public double[] cyclesToFailure;
    public double[] damageFraction;
    public int minLifeNode;

    public FatigueResult() {
        super(PhysicsType.FATIGUE);
    }
}
