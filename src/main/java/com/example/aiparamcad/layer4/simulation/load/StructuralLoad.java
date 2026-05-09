package com.example.aiparamcad.layer4.simulation.load;

/** Sealed hierarchy for structural mechanics loads and boundary conditions. */
public sealed interface StructuralLoad
        permits ForceLoad, PressureLoad, TorqueLoad, DisplacementBC {
    String name();
    String targetFace();
}
