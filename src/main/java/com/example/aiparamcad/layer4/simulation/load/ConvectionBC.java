package com.example.aiparamcad.layer4.simulation.load;

/** Convection boundary condition: q = h * (T_ambient - T_surface). */
public record ConvectionBC(String name, String targetFace,
                           double heatTransferCoeff_W_mm2K,
                           double ambientTemp_C) implements ThermalLoad {

    public static ConvectionBC of(String name, double h, double tAmb, String targetFace) {
        return new ConvectionBC(name, targetFace, h, tAmb);
    }
}
