package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer3.modeling.api.CadKernel;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanEngine;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanOp;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.operations.*;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

import java.io.File;

/**
 * Rotor iron core with rectangular slot cutters.
 * Uses ExtrudeOperation + Profile2D.rectangle for proper
 * rectangular slot cross-section.
 */
public class    RotorCoreDemo {

    public static void main(String[] args) throws Exception {
        CadKernel cad = new CadKernel();
        GeometryFactory gf = cad.getGeometryFactory();
        PrimBuilder pb = new PrimBuilder(gf);
        ExtrudeOperation extrudeOp = new ExtrudeOperation(gf);

        // ── Parameters ──
        double outerR      = 55;
        double innerR      = 15;
        double coreLen     = 60;
        int    slotCount   = 24;
        double slotW       = 8.0;   // 槽宽 (切向)
        double slotH       = 12.0;  // 槽深 (径向)
        double slotCenterR = 45;    // 槽分布圆半径
        int    holeCount   = 6;
        double holeR       = 8;
        double holeCircleR = 32;

        // ── 1. Solid core body ──
        Shell core = pb.solidCylinder(outerR, coreLen, 0);
        System.out.println("Solid core: " + core.faceCount() + " faces, closed=" + core.isClosed());

        // ── 2. Rounded-rectangle slot cutter ──
        // Two cylinders at slot ends (R = slotW/2) + rectangular middle → UNION.
        // Cylinder end caps produce CircleCurve intersections on rotor cylinder
        // surface → proper cavity walls via buildCylinderStrip in FaceSplitter.
        double endR = slotW / 2.0;
        double halfStraight = (slotH - slotW) / 2.0;

        // Inner & outer rounded-end cylinders
        Shell cylInner = pb.solidCylinder(endR, coreLen + 4, -2,
                slotCenterR - halfStraight, 0);
        Shell cylOuter = pb.solidCylinder(endR, coreLen + 4, -2,
                slotCenterR + halfStraight, 0);

        // Middle box: offset Z by 0.5mm to avoid coplanar faces with cylinders
        Profile2D midProfile = Profile2D.rectangle(slotW, slotH - slotW);
        Shell midBox = extrudeOp.extrude(midProfile, Vec3.UNIT_Z, coreLen + 3);
        midBox = TransformUtil.transformShell(midBox,
                new Vec3(0, 0, -1.5), Vec3.UNIT_Z, 0, gf);
        midBox = TransformUtil.transformShell(midBox,
                new Vec3(slotCenterR, 0, 0), Vec3.UNIT_Z, 0, gf);

        // Union into single slot cutter
        Shell slotCutter = BooleanEngine.compute(cylInner, cylOuter, BooleanOp.UNION, gf);
        System.out.println("cylInner U cylOuter: " + slotCutter.faceCount()
                + " faces, closed=" + slotCutter.isClosed());
        slotCutter = BooleanEngine.compute(slotCutter, midBox, BooleanOp.UNION, gf);
        System.out.println("slotCutter (rounded rect): " + slotCutter.faceCount()
                + " faces, closed=" + slotCutter.isClosed());

        Shell allSlots = new PatternOperation(gf).circular(
                slotCutter, Vec3.ZERO, Vec3.UNIT_Z, slotCount, 2 * Math.PI);
        System.out.println("All slots tool: " + allSlots.faceCount()
                + " faces, closed=" + allSlots.isClosed());

        core = BooleanEngine.compute(core, allSlots, BooleanOp.SUBTRACT, gf);
        System.out.println("After slots: " + core.faceCount() + " faces, closed=" + core.isClosed());

        // ── 3. Center bore ──
        Shell bore = pb.solidCylinder(innerR, coreLen + 4, -2);
        core = BooleanEngine.compute(core, bore, BooleanOp.SUBTRACT, gf);
        System.out.println("After bore: " + core.faceCount() + " faces, closed=" + core.isClosed());

        // ── 4. Weight-reduction holes ──
        Shell oneHole = pb.solidCylinder(holeR, coreLen + 4, -2);
        oneHole = TransformUtil.transformShell(oneHole,
                new Vec3(holeCircleR, 0, 0), Vec3.UNIT_Z, 0, gf);
        Shell allHoles = new PatternOperation(gf).circular(
                oneHole, Vec3.ZERO, Vec3.UNIT_Z, holeCount, 2 * Math.PI);

        core = BooleanEngine.compute(core, allHoles, BooleanOp.SUBTRACT, gf);
        System.out.println("After weight holes: " + core.faceCount() + " faces, closed=" + core.isClosed());

        // ── 5. Export ──
        String path = "E:/java/AI-ParamCAD/output_parts/rotor_core.step";
        new File(path).getParentFile().mkdirs();
        cad.saveStep(core, path);
        System.out.println("\nExported: " + path);
        try { System.out.printf("Volume: %.0f mm³%n", cad.getVolume(core)); }
        catch (Exception e) { System.out.println("Volume: (n/a — complex geometry)"); }
        System.out.println("Faces: " + core.faceCount());
        System.out.println("Closed: " + core.isClosed());
    }
}
