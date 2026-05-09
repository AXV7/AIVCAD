package com.example.aiparamcad.layer4.simulation.load;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

/** Torque (N·mm) applied about an axis on a face. */
public record TorqueLoad(String name, String targetFace, double torqueNmm, Vec3 axis)
        implements StructuralLoad {

    public TorqueLoad {
        double len = Math.sqrt(axis.x*axis.x + axis.y*axis.y + axis.z*axis.z);
        if (len > 1e-12)
            axis = Vec3.of(axis.x / len, axis.y / len, axis.z / len);
    }

    public static TorqueLoad of(String name, double nmm, Vec3 axis, String targetFace) {
        return new TorqueLoad(name, targetFace, nmm, axis);
    }
}
