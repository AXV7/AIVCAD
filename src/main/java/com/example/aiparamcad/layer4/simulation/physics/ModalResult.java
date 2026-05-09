package com.example.aiparamcad.layer4.simulation.physics;

public class ModalResult extends PhysicsResult {
    public double[] frequencies;      // Hz
    public double[][] modeShapes;     // [modeIdx][dof] — eigenvectors
    public double maxDisplacement;

    public ModalResult() {
        super(PhysicsType.MODAL);
    }
}
