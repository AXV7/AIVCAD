package com.example.aiparamcad.layer2.optimization;

import com.example.aiparamcad.layer2.optimization.solver.*;
import com.example.aiparamcad.layer1.analysis.DesignDomain;
import com.example.aiparamcad.layer1.analysis.DesignProposal;

import java.util.*;

/**
 * Converts optimization variable vector (double[]) into solver-specific Conditions objects.
 *
 * Uses variable names from the DesignProposal to know which parameter maps to which field.
 * Section type is inferred from the geometryTemplate "type" key.
 */
public class ParamMapping {

    /** Build a name→value index for the proposal's variables */
    private static Map<String, Double> index(DesignProposal proposal, double[] params) {
        Map<String, Double> map = new LinkedHashMap<>();
        for (int i = 0; i < proposal.variables.size() && i < params.length; i++) {
            map.put(proposal.variables.get(i).name, params[i]);
        }
        return map;
    }

    /** Main entry: dispatch by domain */
    public static Object map(DesignProposal proposal, double[] params) {
        return switch (proposal.domain) {
            case BEAM       -> mapBeam(proposal, params);
            case SHAFT      -> mapBeam(proposal, params);
            case COLUMN     -> mapBeam(proposal, params); // same solver, different interpretation
            case BRACKET    -> mapBeam(proposal, params);
            case PRESSURE_VESSEL -> mapPressureVessel(proposal, params);
            case PIPE       -> mapPressureVessel(proposal, params);
            case GEAR_PAIR  -> mapGear(proposal, params);
            default -> throw new IllegalArgumentException("No mapping for domain: " + proposal.domain);
        };
    }

    // ─── Beam / Cantilever / Shaft / Bracket / Column ───

    private static BeamSolver.Conditions mapBeam(DesignProposal proposal, double[] params) {
        Map<String, Double> v = index(proposal, params);
        String type = proposal.geometryTemplate.getOrDefault("type", "SolidRectangle");

        BeamSolver.Conditions c = new BeamSolver.Conditions();
        c.length = v.getOrDefault("length", 1000.0);
        c.forceMagnitude = getMetadataDouble(proposal, "forceMag", 1000.0);
        c.torque = getMetadataDouble(proposal, "torque", 0.0);
        c.elasticModulus = proposal.recommendedMaterial.elasticModulus;
        c.yieldStrength = proposal.recommendedMaterial.yieldStrength;
        c.density = proposal.recommendedMaterial.density;
        c.support = parseSupport(proposal.metadata.get("support"));
        c.loadType = parseLoadType(proposal.metadata.get("loadType"));
        c.section = buildSection(type, v);
        return c;
    }

    private static BeamSolver.Support parseSupport(Object s) {
        if (s == null) return BeamSolver.Support.CANTILEVER;
        String str = s.toString().toUpperCase();
        return switch (str) {
            case "CANTILEVER" -> BeamSolver.Support.CANTILEVER;
            case "SIMPLY_SUPPORTED" -> BeamSolver.Support.SIMPLY_SUPPORTED;
            case "FIXED_FIXED" -> BeamSolver.Support.FIXED_FIXED;
            default -> BeamSolver.Support.CANTILEVER;
        };
    }

    private static BeamSolver.LoadType parseLoadType(Object lt) {
        if (lt == null) return BeamSolver.LoadType.POINT_END;
        String str = lt.toString().toUpperCase();
        return switch (str) {
            case "UNIFORM" -> BeamSolver.LoadType.UNIFORM;
            case "POINT_CENTER" -> BeamSolver.LoadType.POINT_CENTER;
            default -> BeamSolver.LoadType.POINT_END;
        };
    }

    private static SectionProperties buildSection(String type, Map<String, Double> v) {
        return switch (type) {
            case "IBeam" -> {
                double h  = v.getOrDefault("height", 200.0);
                double b  = v.getOrDefault("width", 100.0);
                double tf = v.getOrDefault("flangeThickness", 10.0);
                double tw = v.getOrDefault("webThickness", 6.0);
                yield SectionProperties.iBeam(h, b, tf, tw);
            }
            case "BoxSection" -> {
                double h  = v.getOrDefault("height", 200.0);
                double b  = v.getOrDefault("width", 100.0);
                double tw = v.getOrDefault("wallThickness", 8.0);
                double bo = b / 2, ho = h / 2;
                double bi = Math.max(0, bo - tw), hi = Math.max(0, ho - tw);
                // Outer CCW → cut → inner CW → reverse cut (bridges cancel)
                double[][] poly = {
                    { bo,  ho}, {-bo,  ho}, {-bo, -ho}, { bo, -ho},
                    { bo,  ho},                                           // cut start
                    { bi,  hi}, { bi, -hi}, {-bi, -hi}, {-bi,  hi},
                    { bi,  hi}                                            // reverse cut start
                };
                yield SectionProperties.fromPolygon(poly);
            }
            case "Tube" -> {
                double outerR = v.getOrDefault("outerRadius", 50.0);
                double wallT = v.getOrDefault("wallThickness", 5.0);
                double innerR = Math.max(0, outerR - wallT);
                yield SectionProperties.tube(outerR, innerR);
            }
            case "SolidCircle" -> {
                double r = v.getOrDefault("radius", 50.0);
                yield SectionProperties.circle(r);
            }
            default -> { // SolidRectangle
                double w = v.getOrDefault("width", 100.0);
                double h = v.getOrDefault("height", 200.0);
                yield SectionProperties.rectangle(w, h);
            }
        };
    }

    // ─── Pressure Vessel / Pipe ───

    private static PressureVessel.Conditions mapPressureVessel(DesignProposal proposal, double[] params) {
        Map<String, Double> v = index(proposal, params);
        PressureVessel.Conditions c = new PressureVessel.Conditions();
        c.innerRadius = v.getOrDefault("innerRadius", 250.0);
        c.wallThickness = v.getOrDefault("wallThickness", 10.0);
        c.internalPressure = getMetadataDouble(proposal, "pressure", 1.0);
        c.yieldStrength = proposal.recommendedMaterial.yieldStrength;
        c.density = proposal.recommendedMaterial.density;

        String shape = proposal.geometryTemplate.getOrDefault("shape", "CYLINDRICAL");
        c.shape = "SPHERICAL".equalsIgnoreCase(shape)
                ? PressureVessel.Shape.SPHERICAL
                : PressureVessel.Shape.CYLINDRICAL;
        return c;
    }

    // ─── Gear ───

    private static GearContact.Conditions mapGear(DesignProposal proposal, double[] params) {
        Map<String, Double> v = index(proposal, params);
        GearContact.Conditions c = new GearContact.Conditions();
        double module = v.getOrDefault("module", 4.0);
        double teethA = v.getOrDefault("teeth", 20.0);
        double ratio  = getMetadataDouble(proposal, "gearRatio", 1.0);
        c.module = module;
        c.teethA = (int) teethA;
        c.radiusA = module * teethA / 2.0;
        c.teethB = Math.max(1, teethA * ratio);
        c.radiusB = module * c.teethB / 2.0;
        c.faceWidth = v.getOrDefault("faceWidth", 40.0);
        c.pressureAngle = getMetadataDouble(proposal, "pressureAngle", 20.0);
        c.torque = getMetadataDouble(proposal, "torque", 100_000.0);
        c.elasticModulus = proposal.recommendedMaterial.elasticModulus;
        c.poissonRatio = proposal.recommendedMaterial.poissonRatio;
        c.yieldStrength = proposal.recommendedMaterial.yieldStrength;
        c.fatigueLimit = proposal.recommendedMaterial.yieldStrength * 0.5;
        return c;
    }

    // ─── Helpers ───

    private static double getMetadataDouble(DesignProposal proposal, String key, double def) {
        Object val = proposal.metadata.get(key);
        if (val instanceof Double d) return d;
        if (val instanceof Integer i) return i.doubleValue();
        if (val instanceof String s) {
            try { return Double.parseDouble(s); } catch (NumberFormatException e) { return def; }
        }
        return def;
    }
}
