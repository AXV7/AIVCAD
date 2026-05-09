package com.example.aiparamcad.layer4.simulation;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;

public class FEAResult {
    public double maxDisplacement;
    public double maxVonMisesStress;
    public double safetyFactor;
    public Vec3 maxStressLocation;
    public double[] displacementField;   // full DOF solution (3×nodeCount)
    public double[] nodalStress;         // von Mises stress per node
    public int nodeCount;
    public int elementCount;
    public long solveTimeMs;
    public boolean passed;

    /** Multi-physics coupling: attach additional result data. */
    public Map<String, Object> metadata = new LinkedHashMap<>();

    public static FEAResult pass(double disp, double stress, double sf,
                                  int nodes, int elems, long timeMs) {
        FEAResult r = new FEAResult();
        r.maxDisplacement = disp;
        r.maxVonMisesStress = stress;
        r.safetyFactor = sf;
        r.nodeCount = nodes;
        r.elementCount = elems;
        r.solveTimeMs = timeMs;
        r.passed = true;
        return r;
    }

    public static FEAResult fail(double disp, double stress, double sf,
                                  int nodes, int elems, long timeMs) {
        FEAResult r = pass(disp, stress, sf, nodes, elems, timeMs);
        r.passed = false;
        return r;
    }

    @Override
    public String toString() {
        return String.format("FEA[δ=%.3fmm, σ=%.1fMPa, SF=%.2f, %d nodes, %s]",
                maxDisplacement, maxVonMisesStress, safetyFactor, nodeCount,
                passed ? "PASS" : "FAIL");
    }
}
