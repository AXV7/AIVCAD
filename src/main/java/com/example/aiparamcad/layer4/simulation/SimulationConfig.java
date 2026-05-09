package com.example.aiparamcad.layer4.simulation;

public class SimulationConfig {
    // ── Mesh ──
    public double elementSize = 5.0;     // mm

    // ── Solver ──
    public double solverTolerance = 1e-6;
    public int maxSolverIterations = 5000;
    public double minSafetyFactor = 1.5;
    public String fixedFace = "bottom";  // which boundary face to fix

    // ── Thermal ──
    public double ambientTemperature = 20.0;     // Celsius
    public double convectionCoefficient = 0.0;   // W/(mm²·K)

    // ── Modal ──
    public int numModes = 5;

    // ── Buckling ──
    public int numBucklingModes = 3;

    // ── Dynamic / Newmark-β ──
    public double timeStep = 0.001;      // seconds
    public double totalTime = 0.05;      // seconds
    public double newmarkBeta = 0.25;
    public double newmarkGamma = 0.5;
    public double rayleighAlpha = 0.0;    // mass-proportional damping
    public double rayleighBetaD = 0.0;    // stiffness-proportional damping

    // ── Topology optimization ──
    public double targetVolumeFraction = 0.4;
    public double simpPenalty = 3.0;
    public double topologyFilterRadius = 1.5; // × elementSize
    public int maxTopologyIterations = 50;

    public static SimulationConfig defaults() {
        return new SimulationConfig();
    }

    public SimulationConfig withElementSize(double es) {
        this.elementSize = es;
        return this;
    }

    public SimulationConfig withMinSafetyFactor(double sf) {
        this.minSafetyFactor = sf;
        return this;
    }

    public SimulationConfig withFixedFace(String face) {
        this.fixedFace = face;
        return this;
    }

    public SimulationConfig withNumModes(int n) {
        this.numModes = n;
        return this;
    }

    public SimulationConfig withTimeStep(double dt) {
        this.timeStep = dt;
        return this;
    }

    public SimulationConfig withTotalTime(double t) {
        this.totalTime = t;
        return this;
    }

    public SimulationConfig withNumBucklingModes(int n) {
        this.numBucklingModes = n;
        return this;
    }

    public SimulationConfig withSolverTolerance(double tol) {
        this.solverTolerance = tol;
        return this;
    }

    public SimulationConfig withMaxSolverIterations(int maxIter) {
        this.maxSolverIterations = maxIter;
        return this;
    }

    public SimulationConfig withTargetVolumeFraction(double vf) {
        this.targetVolumeFraction = vf;
        return this;
    }

    public SimulationConfig withMaxTopologyIterations(int maxIter) {
        this.maxTopologyIterations = maxIter;
        return this;
    }
}
