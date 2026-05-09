package com.example.aiparamcad.layer4.simulation.load;

/** Uniform pressure (MPa) applied normal to a face. */
public record PressureLoad(String name, String targetFace, double pressureMPa)
        implements StructuralLoad {

    public static PressureLoad of(String name, double mpa, String targetFace) {
        return new PressureLoad(name, targetFace, mpa);
    }
}
