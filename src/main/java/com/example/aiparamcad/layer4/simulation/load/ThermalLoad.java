package com.example.aiparamcad.layer4.simulation.load;

/** Sealed hierarchy for thermal analysis boundary conditions. */
public sealed interface ThermalLoad
        permits ConvectionBC, FixedTemperatureBC {
    String name();
    String targetFace();
}
