package com.example.aiparamcad.layer4.simulation.load;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

/** Enforced displacement boundary condition on a face. */
public record DisplacementBC(String name, String targetFace, Vec3 displacement)
        implements StructuralLoad {
}
