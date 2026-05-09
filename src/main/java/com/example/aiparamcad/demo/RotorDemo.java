package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer3.modeling.api.CadKernel;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanEngine;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanOp;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.operations.*;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

/**
 * Demonstrates generating a simple rotor structure:
 *   central hub (cylinder) + radial blades (extruded rect) → circular pattern → STEP export
 */
public class RotorDemo {

    public static void main(String[] args) throws Exception {
        CadKernel cad = new CadKernel();
        GeometryFactory gf = cad.getGeometryFactory();
        PrimBuilder pb = new PrimBuilder(gf);

        // ── 1. Hub: central cylinder  ──
        double hubRadius = 20;
        double hubHeight = 60;
        Shell hub = pb.solidCylinder(hubRadius, hubHeight, 0);
        System.out.println("Hub volume: " + cad.getVolume(hub) + " mm³");

        // ── 2. Single blade: extrude a rectangle along radial direction  ──
        double bladeLength  = 40;   // radial length
        double bladeWidth   = 4;    // thickness
        double bladeHeight  = 50;   // axial height
        double hubGap       = 2;    // gap between blade root and hub surface

        // Blade profile: rectangle (width=thickness, height=axial), rotated later
        Profile2D bladeProfile = Profile2D.rectangle(bladeWidth, bladeHeight);

        // Extrude radially outward (X direction)
        Shell blade = new ExtrudeOperation(gf).extrude(bladeProfile, Vec3.UNIT_X, bladeLength);

        // Move blade so its root edge is at (hubRadius + hubGap, 0, hubHeight/2 - bladeHeight/2)
        double bladeX = hubRadius + hubGap;
        double bladeZ = hubHeight / 2.0 - bladeHeight / 2.0;
        blade = TransformUtil.transformShell(blade, new Vec3(bladeX, 0, bladeZ), Vec3.UNIT_Z, 0, gf);

        // ── 3. Circular pattern: 6 blades around Z axis  ──
        int bladeCount = 6;
        Shell allBlades = new PatternOperation(gf).circular(blade, Vec3.ZERO, Vec3.UNIT_Z, bladeCount, 2 * Math.PI);
        System.out.println("All blades faces: " + allBlades.faceCount());

        // ── 4. Union hub + blades  ──
        Shell rotor = BooleanEngine.compute(hub, allBlades, BooleanOp.UNION, gf);
        System.out.println("Rotor faces: " + rotor.faceCount());

        // ── 5. Optional: center bore (hole through hub)  ──
        double boreRadius = 8;
        Shell bore = pb.solidCylinder(boreRadius, hubHeight + 10, -5);
        rotor = BooleanEngine.compute(rotor, bore, BooleanOp.SUBTRACT, gf);
        System.out.println("Rotor after bore faces: " + rotor.faceCount());

        // ── 6. Export  ──
        String path = "E:/java/AI-ParamCAD/output_parts/rotor.step";
        cad.saveStep(rotor, path);
        System.out.println("\nExported: " + path);
        System.out.println("Final volume: " + cad.getVolume(rotor) + " mm³");
    }
}
