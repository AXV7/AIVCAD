package com.example.aiparamcad.layer4.simulation.physics;

public class DynamicResult extends PhysicsResult {
    public double[][] displacementHistory;
    public double[] timePoints;
    public double maxDisplacement;
    public double[] finalStress;

    public DynamicResult() {
        super(PhysicsType.DYNAMIC);
    }
}
