package com.example.aiparamcad.layer4.simulation.physics;

public class BucklingResult extends PhysicsResult {
    public double[] loadMultipliers;
    public double[][] modeShapes;

    public BucklingResult() {
        super(PhysicsType.BUCKLING);
    }
}
