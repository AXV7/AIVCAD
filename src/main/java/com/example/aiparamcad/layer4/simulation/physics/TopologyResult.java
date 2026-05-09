package com.example.aiparamcad.layer4.simulation.physics;

public class TopologyResult extends PhysicsResult {
    public double[] densities;
    public double finalCompliance;
    public double finalVolumeFraction;
    public int iterations;

    public TopologyResult() {
        super(PhysicsType.TOPOLOGY);
    }
}
