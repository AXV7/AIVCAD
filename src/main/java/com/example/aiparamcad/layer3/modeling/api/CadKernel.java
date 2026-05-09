package com.example.aiparamcad.layer3.modeling.api;

import com.example.aiparamcad.layer3.modeling.analysis.Analysis;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanEngine;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanOp;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.operations.*;
import com.example.aiparamcad.layer3.modeling.parametric.DimensionTable;
import com.example.aiparamcad.layer3.modeling.parametric.ParametricDocument;
import com.example.aiparamcad.layer3.modeling.parametric.constraint.Constraints;
import com.example.aiparamcad.layer3.modeling.parametric.feature.ParametricExtrude;
import com.example.aiparamcad.layer3.modeling.parametric.feature.ParametricRevolve;
import com.example.aiparamcad.layer3.modeling.parametric.sketch.Sketch;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer5.export.StepExporter;
import com.example.aiparamcad.layer5.export.StepImporter;

import java.io.IOException;
import java.util.List;

public class CadKernel {

    private final GeometryFactory gf = new GeometryFactory();
    private final PrimBuilder pb = new PrimBuilder(gf);

    public GeometryFactory getGeometryFactory() {
        return gf;
    }

    // ─── Primitives ───

    public Shell box(double lx, double ly, double lz) {
        return pb.box(lx, ly, lz);
    }

    public Shell cylinder(double radius, double height) {
        return pb.solidCylinder(radius, height, 0);
    }

    public Shell sphere(double radius) {
        return pb.solidSphere(radius, new Vec3(0, 0, 0));
    }

    public Shell torus(double majorR, double minorR) {
        return pb.solidTorus(majorR, minorR, new Vec3(0, 0, 0));
    }

    public Shell cone(double baseR, double topR, double height) {
        return pb.solidCone(baseR, topR, height, 0);
    }

    // ─── Boolean operations ───

    public Shell union(Shell a, Shell b) {
        return BooleanEngine.compute(a, b, BooleanOp.UNION, gf);
    }

    public Shell subtract(Shell a, Shell b) {
        return BooleanEngine.compute(a, b, BooleanOp.SUBTRACT, gf);
    }

    public Shell intersect(Shell a, Shell b) {
        return BooleanEngine.compute(a, b, BooleanOp.INTERSECT, gf);
    }

    // ─── Feature operations ───

    public Shell extrude(Profile2D profile, Vec3 direction, double distance) {
        return new ExtrudeOperation(gf).extrude(profile, direction, distance);
    }

    public Shell revolve(Profile2D profile, Vec3 axisOrigin, Vec3 axisDir, double angle) {
        return new RevolveOperation(gf).revolve(profile, angle, 32);
    }

    public Shell fillet(Shell s, int faceId1, int faceId2, double radius) {
        return new FilletOperation(gf).fillet(s, radius);
    }

    public Shell chamfer(Shell s, int faceId1, int faceId2, double distance) {
        return new ChamferOperation(gf).chamfer(s, distance);
    }

    public Shell hole(Shell s, Vec3 position, Vec3 direction, double diameter, double depth, boolean blind) {
        HoleOperation.HoleType type = blind ? HoleOperation.HoleType.BLIND : HoleOperation.HoleType.THROUGH;
        return new HoleOperation(gf).createHole(s, position, direction, diameter, depth, type);
    }

    public Shell shell(Shell s, double wallThickness) {
        return new ShellOperation(gf).shell(s, wallThickness);
    }

    public Shell draft(Shell s, int neutralFaceId, Vec3 direction, double angle, List<Integer> faceIds) {
        return new DraftOperation(gf).draft(s, Math.toRadians(angle));
    }

    public Shell rectangularPattern(Shell feature, Vec3 dir1, double spacing1, int count1,
                                     Vec3 dir2, double spacing2, int count2) {
        return new PatternOperation(gf).rectangular(feature, dir1, count1, dir2, count2);
    }

    public Shell circularPattern(Shell feature, Vec3 axisOrigin, Vec3 axisDir, int count) {
        return new PatternOperation(gf).circular(feature, axisOrigin, axisDir, count, 2 * Math.PI);
    }

    public Shell thread(Shell cylinder, double nominalDiameter, double length, double pitch, String standard) {
        return new ThreadGenerator(gf).cutExternalThread(cylinder, nominalDiameter / 2.0, length, pitch, standard);
    }

    public Shell gear(double module, int numTeeth, double pressureAngle, double faceWidth, double boreRadius) {
        return new GearGenerator(gf).createGear(module, numTeeth, pressureAngle, faceWidth, boreRadius);
    }

    public Shell gear(double module, int numTeeth, double pressureAngle, double faceWidth) {
        return new GearGenerator(gf).createGear(module, numTeeth, pressureAngle, faceWidth);
    }

    // ─── Analysis ───

    public Analysis.BoundingBox getBoundingBox(Shell s) {
        return Analysis.getBoundingBox(s);
    }

    public double getVolume(Shell s) {
        return Analysis.volume(s);
    }

    public double getSurfaceArea(Shell s) {
        return Analysis.surfaceArea(s);
    }

    public List<String> validate(Shell s) {
        return Analysis.validate(s);
    }

    // ─── STEP import/export ───

    public void saveStep(Shell s, String path) throws IOException {
        StepExporter.export(s, path);
    }

    public Shell loadStep(String path) throws IOException {
        return new StepImporter(gf).importFile(path);
    }

    // ─── Parametric document ───

    public CadDocument createDocument(String name) {
        return new CadDocument(gf, name);
    }
}
