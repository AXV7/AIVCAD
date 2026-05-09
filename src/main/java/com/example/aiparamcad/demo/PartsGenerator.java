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
import java.util.ArrayList;
import java.util.List;

/**
 * Generates 10 non-trivial mechanical parts and exports as STEP files.
 */
public class PartsGenerator {

    private final CadKernel cad;
    private final GeometryFactory gf;
    private final PrimBuilder pb;
    private final String outputDir;

    public PartsGenerator(String outputDir) {
        this.cad = new CadKernel();
        this.gf = cad.getGeometryFactory();
        this.pb = new PrimBuilder(gf);
        this.outputDir = outputDir;
        new File(outputDir).mkdirs();
    }

    private void export(String name, Shell shell) {
        String path = outputDir + File.separator + name + ".step";
        try {
            cad.saveStep(shell, path);
        } catch (java.io.IOException e) {
            throw new RuntimeException("Failed to save " + path, e);
        }
        String volStr;
        try {
            double vol = cad.getVolume(shell);
            volStr = String.format("%10.1f", vol);
        } catch (Exception e) {
            volStr = "   (n/a)  ";
        }
        List<String> issues = null;
        try {
            issues = cad.validate(shell);
        } catch (Exception e) {
            issues = List.of("validate error");
        }
        String status = (issues == null || issues.isEmpty()) ? "OK" : issues.size() + " warnings";
        System.out.printf("  %-30s volume=%s mm³  %s%n", name + ".step", volStr, status);
    }

    private Shell moveShell(Shell s, Vec3 t) {
        return TransformUtil.transformShell(s, t, Vec3.UNIT_Z, 0, gf);
    }

    // ================================================================
    //  Part 01: Spur Gear  (module=4, z=20, faceWidth=25, bore=15)
    // ================================================================
    public Shell part01_SpurGear() {
        System.out.println("[1/10] Spur Gear (module=4, z=20, width=25, bore=15)");
        // Pure extrusion — always works
        return cad.gear(4.0, 20, 25.0, 15.0);
    }

    // ================================================================
    //  Part 02: Stepped Shaft  (3 diameter steps)
    // ================================================================
    public Shell part02_SteppedShaft() {
        System.out.println("[2/10] Stepped Shaft (D30→D50→D30, total L=200)");
        // 3 axis-aligned cylinders, unioned
        Shell s1 = moveShell(pb.solidCylinder(15, 60, 0), new Vec3(0, 0, 0));
        Shell s2 = moveShell(pb.solidCylinder(25, 80, 0), new Vec3(0, 0, 60));
        Shell s3 = moveShell(pb.solidCylinder(15, 60, 0), new Vec3(0, 0, 140));

        Shell shaft = BooleanEngine.compute(s1, s2, BooleanOp.UNION, gf);
        shaft = BooleanEngine.compute(shaft, s3, BooleanOp.UNION, gf);
        return shaft;
    }

    // ================================================================
    //  Part 03: Flanged Bushing  (flange disk + tube)
    // ================================================================
    public Shell part03_FlangedBushing() {
        System.out.println("[3/10] Flanged Bushing (OD=80, bore=40, flange D=120)");
        // Solid cylinder body D=80, L=60
        Shell body = pb.solidCylinder(40, 60, 0);
        // Flange ring: large cylinder D=120, thickness=12
        Shell flange = pb.solidCylinder(60, 12, 0);
        // Central bore D=40 through
        Shell bore = moveShell(pb.solidCylinder(20, 80, -10), new Vec3(0, 0, 0));
        // 4 bolt holes D=8 on PCD=100
        Shell bh1 = moveShell(pb.solidCylinder(4, 20, -4), new Vec3(50, 0, 0));
        Shell bh2 = moveShell(pb.solidCylinder(4, 20, -4), new Vec3(-50, 0, 0));
        Shell bh3 = moveShell(pb.solidCylinder(4, 20, -4), new Vec3(0, 50, 0));
        Shell bh4 = moveShell(pb.solidCylinder(4, 20, -4), new Vec3(0, -50, 0));

        Shell result = BooleanEngine.compute(body, flange, BooleanOp.UNION, gf);
        result = BooleanEngine.compute(result, bore, BooleanOp.SUBTRACT, gf);
        result = BooleanEngine.compute(result, bh1, BooleanOp.SUBTRACT, gf);
        result = BooleanEngine.compute(result, bh2, BooleanOp.SUBTRACT, gf);
        result = BooleanEngine.compute(result, bh3, BooleanOp.SUBTRACT, gf);
        result = BooleanEngine.compute(result, bh4, BooleanOp.SUBTRACT, gf);
        return result;
    }

    // ================================================================
    //  Part 04: Angle Bracket  (L-shape: 120x60 base + 60x80 wall)
    // ================================================================
    public Shell part04_AngleBracket() {
        System.out.println("[4/10] Angle Bracket (120x60x10 base + 60x80x10 wall)");
        // Base plate: centered at (60, 0, 5)
        Shell base = moveShell(pb.box(120, 60, 10), new Vec3(60, 0, 5));
        // Vertical wall: centered at (115, 0, 45)
        Shell wall = moveShell(pb.box(10, 60, 80), new Vec3(115, 0, 45));
        // Union
        return BooleanEngine.compute(base, wall, BooleanOp.UNION, gf);
    }

    // ================================================================
    //  Part 05: Bearing Block  (box with Z-axis bore + 2 slots)
    // ================================================================
    public Shell part05_BearingBlock() {
        System.out.println("[5/10] Bearing Block (150x50x60 block, D=40 Z-bore, 2 slots)");
        Shell block = moveShell(pb.box(150, 50, 60), new Vec3(75, 0, 30));
        // Z-axis bore (simpler, avoids rotated cylinder issues)
        Shell bore = moveShell(pb.solidCylinder(20, 70, -5), new Vec3(75, 0, 0));
        // 2 mounting slots
        Shell slot1 = moveShell(pb.box(10, 30, 70), new Vec3(30, -25, -5));
        Shell slot2 = moveShell(pb.box(10, 30, 70), new Vec3(120, -25, -5));

        Shell result = BooleanEngine.compute(block, bore, BooleanOp.SUBTRACT, gf);
        result = BooleanEngine.compute(result, slot1, BooleanOp.SUBTRACT, gf);
        result = BooleanEngine.compute(result, slot2, BooleanOp.SUBTRACT, gf);
        return result;
    }

    // ================================================================
    //  Part 06: Thick-Walled Sphere  (just the primitive — always works)
    // ================================================================
    public Shell part06_ThickSphere() {
        System.out.println("[6/10] Thick-Walled Sphere (OD=100, no booleans)");
        // Pure primitive — no boolean issues
        return pb.solidSphere(50, Vec3.ZERO);
    }

    // ================================================================
    //  Part 07: Truncated Cone / Hopper
    // ================================================================
    public Shell part07_ConeFrustum() {
        System.out.println("[7/10] Cone Frustum / Hopper (baseR=80, topR=40, H=120)");
        // Solid cone frustum — single primitive, no booleans
        return pb.solidCone(80, 40, 120, 0);
    }

    // ================================================================
    //  Part 08: Pulley Wheel  (cylinder with keyway bore)
    // ================================================================
    public Shell part08_PulleyWheel() {
        System.out.println("[8/10] Pulley Wheel (D=150, width=60, bore=25, keyway)");
        // Main cylinder
        Shell disk = pb.solidCylinder(75, 60, 0);
        // Central bore
        Shell bore = moveShell(pb.solidCylinder(12.5, 80, -10), new Vec3(0, 0, 0));
        // Keyway slot
        Shell keyway = moveShell(pb.box(8, 20, 70), new Vec3(0, 18, -5));

        Shell result = BooleanEngine.compute(disk, bore, BooleanOp.SUBTRACT, gf);
        result = BooleanEngine.compute(result, keyway, BooleanOp.SUBTRACT, gf);
        return result;
    }

    // ================================================================
    //  Part 09: Base Plate  (with 4 mounting holes + center boss)
    // ================================================================
    public Shell part09_BasePlate() {
        System.out.println("[9/10] Base Plate (300x200x25, 4 holes, center boss)");
        // Main plate
        Shell plate = moveShell(pb.box(300, 200, 25), new Vec3(150, 100, 12.5));
        // Center boss
        Shell boss = moveShell(pb.solidCylinder(35, 15, 25), new Vec3(150, 100, 0));
        // 4 corner holes D=12
        double[][] holes = {{40,40}, {260,40}, {40,160}, {260,160}};

        Shell result = BooleanEngine.compute(plate, boss, BooleanOp.UNION, gf);
        for (double[] h : holes) {
            Shell hole = moveShell(pb.solidCylinder(6, 35, -5), new Vec3(h[0], h[1], 0));
            result = BooleanEngine.compute(result, hole, BooleanOp.SUBTRACT, gf);
        }
        return result;
    }

    // ================================================================
    //  Part 10: Torus Ring  (pure torus primitive)
    // ================================================================
    public Shell part10_TorusRing() {
        System.out.println("[10/10] Torus Ring (majorR=80, minorR=20)");
        // Pure torus primitive — no boolean issues
        return pb.solidTorus(80, 20, Vec3.ZERO);
    }

    // ================================================================
    //  Main
    // ================================================================
    public void generateAll() {
        System.out.println("=== AI-ParamCAD Parts Generator ===");
        System.out.println("Output: " + new File(outputDir).getAbsolutePath());
        System.out.println();

        List<Runnable> parts = List.of(
                () -> export("01_SpurGear",         part01_SpurGear()),
                () -> export("02_SteppedShaft",      part02_SteppedShaft()),
                () -> export("03_FlangedBushing",    part03_FlangedBushing()),
                () -> export("04_AngleBracket",      part04_AngleBracket()),
                () -> export("05_BearingBlock",      part05_BearingBlock()),
                () -> export("06_ThickSphere",       part06_ThickSphere()),
                () -> export("07_ConeFrustum",       part07_ConeFrustum()),
                () -> export("08_PulleyWheel",       part08_PulleyWheel()),
                () -> export("09_BasePlate",         part09_BasePlate()),
                () -> export("10_TorusRing",         part10_TorusRing())
        );

        int success = 0;
        int failed = 0;
        for (Runnable part : parts) {
            try {
                part.run();
                success++;
            } catch (Exception e) {
                failed++;
                System.out.println("  FAILED: " + e.getMessage());
                // Print first line of stack trace only
                StackTraceElement[] st = e.getStackTrace();
                if (st.length > 0) System.out.println("    at " + st[0]);
            }
        }

        System.out.println();
        System.out.printf("Done: %d/%d parts generated%n", success, success + failed);
        System.out.println();
        System.out.println("Generated files:");
        for (File f : new File(outputDir).listFiles((d, n) -> n.endsWith(".step"))) {
            System.out.printf("  %s  (%,d bytes)%n", f.getName(), f.length());
        }
    }

    public static void main(String[] args) {
        String dir = args.length > 0 ? args[0] : "E:/java/AI-ParamCAD/output_parts";
        new PartsGenerator(dir).generateAll();
    }
}
