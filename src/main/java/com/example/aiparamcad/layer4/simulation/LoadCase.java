package com.example.aiparamcad.layer4.simulation;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer4.simulation.load.*;

/**
 * @deprecated Use {@link StructuralLoad} / {@link ThermalLoad} sealed hierarchies instead.
 */
@Deprecated
public class LoadCase {
    public enum LoadType { FORCE, PRESSURE, TORQUE, DISPLACEMENT }

    public String name;
    public LoadType type = LoadType.FORCE;
    public Vec3 origin;
    public Vec3 vector;      // direction + magnitude (force N, pressure MPa, torque N·mm, displacement mm)
    public String targetFace; // boundary set name

    // Type-specific fields
    public double scalarMagnitude; // override: pressure in MPa, torque in N·mm, displacement in mm
    public Vec3 axis = Vec3.UNIT_Z;       // torque axis
    public Vec3 displacementValue;        // enforced displacement for DISPLACEMENT type
    public double convectionCoeff = 0;    // W/(mm²·K) for thermal convection BC
    public double ambientTemp = 20;       // °C for thermal convection BC

    public LoadCase(String name, LoadType type, Vec3 origin, Vec3 vector, String targetFace) {
        this.name = name;
        this.type = type;
        this.origin = origin;
        this.vector = vector;
        this.targetFace = targetFace;
    }

    /** Convenience: pressure load (MPa) on a face. */
    public static LoadCase pressure(String name, double mpa, String targetFace) {
        LoadCase lc = new LoadCase(name, LoadType.PRESSURE, Vec3.ZERO, Vec3.ZERO, targetFace);
        lc.scalarMagnitude = mpa;
        return lc;
    }

    /** Convenience: torque (N·mm) about an axis on a face. */
    public static LoadCase torque(String name, double nmm, Vec3 axis, String targetFace) {
        LoadCase lc = new LoadCase(name, LoadType.TORQUE, Vec3.ZERO, new Vec3(nmm, 0, 0), targetFace);
        lc.scalarMagnitude = nmm;
        lc.axis = axis;
        return lc;
    }

    /** Convenience: enforced displacement on a face. */
    public static LoadCase displacement(String name, Vec3 disp, String targetFace) {
        LoadCase lc = new LoadCase(name, LoadType.DISPLACEMENT, Vec3.ZERO, disp, targetFace);
        lc.displacementValue = disp;
        return lc;
    }

    /** Convenience: thermal convection BC on a face. */
    public static LoadCase convection(String name, double h, double tAmb, String targetFace) {
        LoadCase lc = new LoadCase(name, LoadType.PRESSURE, Vec3.ZERO, Vec3.ZERO, targetFace);
        lc.convectionCoeff = h;
        lc.ambientTemp = tAmb;
        return lc;
    }

    public double magnitude() {
        if (type == LoadType.PRESSURE || type == LoadType.TORQUE)
            return scalarMagnitude > 0 ? scalarMagnitude : vector.length();
        return vector.length();
    }

    @Override
    public String toString() {
        return String.format("Load[%s %s %.1f @%s]", name, type, magnitude(), targetFace);
    }

    /** Convert to the appropriate {@link StructuralLoad} subtype. */
    public StructuralLoad toStructural() {
        return switch (this.type) {
            case FORCE -> {
                Vec3 dir = vector.length() > 1e-12 ? vector.normalize() : Vec3.UNIT_Z;
                yield new ForceLoad(name, targetFace, dir, magnitude());
            }
            case PRESSURE -> new PressureLoad(name, targetFace,
                    scalarMagnitude > 0 ? scalarMagnitude : magnitude());
            case TORQUE -> new TorqueLoad(name, targetFace,
                    scalarMagnitude > 0 ? scalarMagnitude : magnitude(), axis);
            case DISPLACEMENT -> {
                Vec3 disp = displacementValue != null ? displacementValue : vector;
                yield new DisplacementBC(name, targetFace, disp);
            }
        };
    }

    /** Convert to the appropriate {@link ThermalLoad} subtype. */
    public ThermalLoad toThermal() {
        if (convectionCoeff > 0)
            return new ConvectionBC(name, targetFace, convectionCoeff, ambientTemp);
        double temp = displacementValue != null ? displacementValue.x : ambientTemp;
        return new FixedTemperatureBC(name, targetFace, temp);
    }
}
