package com.example.aiparamcad.layer4.simulation.load;

import com.example.aiparamcad.layer3.modeling.math.Vec3;

/** Concentrated force distributed evenly over a face. */
public record ForceLoad(String name, String targetFace, Vec3 direction, double magnitude)
        implements StructuralLoad {

    public ForceLoad {
        double len = Math.sqrt(direction.x*direction.x + direction.y*direction.y + direction.z*direction.z);
        if (len > 1e-12)
            direction = Vec3.of(direction.x / len, direction.y / len, direction.z / len);
    }

    public static ForceLoad of(String name, Vec3 vector, String targetFace) {
        double mag = Math.sqrt(vector.x*vector.x + vector.y*vector.y + vector.z*vector.z);
        return new ForceLoad(name, targetFace, vector, mag);
    }
}
