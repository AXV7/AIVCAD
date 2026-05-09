package com.example.aiparamcad.layer4.simulation.load;

/** Prescribed fixed temperature boundary condition on a face. */
public record FixedTemperatureBC(String name, String targetFace, double temperature_C)
        implements ThermalLoad {

    public static FixedTemperatureBC of(String name, double temp, String targetFace) {
        return new FixedTemperatureBC(name, targetFace, temp);
    }
}
