package com.example.aiparamcad.layer4.simulation.physics;

public class ThermalResult extends PhysicsResult {
    public double maxTemperature, minTemperature;
    public double[] temperatures;
    public double[] heatFlux;

    public ThermalResult() {
        super(PhysicsType.THERMAL);
    }
}
