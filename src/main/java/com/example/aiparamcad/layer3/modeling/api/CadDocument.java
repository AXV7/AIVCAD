package com.example.aiparamcad.layer3.modeling.api;

import com.example.aiparamcad.layer3.modeling.parametric.DimensionTable;
import com.example.aiparamcad.layer3.modeling.parametric.ParametricDocument;
import com.example.aiparamcad.layer3.modeling.parametric.constraint.Constraint;
import com.example.aiparamcad.layer3.modeling.parametric.constraint.ConstraintSolver;
import com.example.aiparamcad.layer3.modeling.parametric.constraint.Constraints;
import com.example.aiparamcad.layer3.modeling.parametric.sketch.Sketch;
import com.example.aiparamcad.layer3.modeling.parametric.sketch.SketchPoint;
import com.example.aiparamcad.layer3.modeling.parametric.sketch.SketchLine;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer5.export.StepExporter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class CadDocument {

    private final GeometryFactory gf;
    private final ParametricDocument doc;
    private Sketch currentSketch;
    private final List<SketchPoint> pendingPoints = new ArrayList<>();
    private final List<SketchLine> pendingLines = new ArrayList<>();
    private final List<Constraint> pendingConstraints = new ArrayList<>();

    public CadDocument(GeometryFactory gf, String name) {
        this.gf = gf;
        this.doc = new ParametricDocument(name, gf);
    }

    public CadDocument addParameter(String name, double defaultValue) {
        doc.addParameter(name, defaultValue);
        return this;
    }

    public CadDocument addSketch(String name) {
        currentSketch = new Sketch(name);
        pendingPoints.clear();
        pendingLines.clear();
        pendingConstraints.clear();
        return this;
    }

    public CadDocument rectangle(double x, double y, double w, double h) {
        if (currentSketch == null) addSketch("default");
        SketchPoint[] corners = currentSketch.createRectangle(x, y, w, h);
        // corners are [bottomLeft, bottomRight, topRight, topLeft]
        for (SketchPoint p : corners) pendingPoints.add(p);
        return this;
    }

    public CadDocument addHorizontalConstraint() {
        if (pendingPoints.size() >= 2) {
            int n = pendingPoints.size();
            pendingConstraints.add(new Constraints.HorizontalConstraint(
                pendingPoints.get(n - 2), pendingPoints.get(n - 1)));
        }
        return this;
    }

    public CadDocument addVerticalConstraint() {
        if (pendingPoints.size() >= 2) {
            int n = pendingPoints.size();
            pendingConstraints.add(new Constraints.VerticalConstraint(
                pendingPoints.get(n - 2), pendingPoints.get(n - 1)));
        }
        return this;
    }

    public CadDocument addDistanceConstraint(String paramName) {
        if (pendingPoints.size() >= 2) {
            int n = pendingPoints.size();
            double dist = doc.getDimensions().getValue(paramName);
            pendingConstraints.add(new Constraints.DistanceConstraint(
                pendingPoints.get(n - 2), pendingPoints.get(n - 1), dist));
        }
        return this;
    }

    public CadDocument addCoincidentConstraint() {
        if (pendingPoints.size() >= 2) {
            int n = pendingPoints.size();
            pendingConstraints.add(new Constraints.CoincidentConstraint(
                pendingPoints.get(n - 2), pendingPoints.get(n - 1)));
        }
        return this;
    }

    public CadDocument addParallelConstraint() {
        if (pendingLines.size() >= 2) {
            int n = pendingLines.size();
            pendingConstraints.add(new Constraints.ParallelConstraint(
                pendingLines.get(n - 2), pendingLines.get(n - 1)));
        }
        return this;
    }

    public CadDocument addPerpendicularConstraint() {
        if (pendingLines.size() >= 2) {
            int n = pendingLines.size();
            pendingConstraints.add(new Constraints.PerpendicularConstraint(
                pendingLines.get(n - 2), pendingLines.get(n - 1)));
        }
        return this;
    }

    public CadDocument addExtrude(String featureName, String sketchName, String heightParam) {
        new ConstraintSolver().solve(currentSketch, pendingConstraints);
        doc.addExtrude(featureName, currentSketch, heightParam);
        return this;
    }

    public CadDocument addRevolve(String featureName, String sketchName, String angleParam) {
        new ConstraintSolver().solve(currentSketch, pendingConstraints);
        doc.addRevolve(featureName, currentSketch, angleParam, 32);
        return this;
    }

    public Shell rebuild() {
        return doc.rebuildAll();
    }

    public CadDocument setParameter(String name, double value) {
        doc.setParameter(name, value);
        return this;
    }

    public void saveStep(String path) throws IOException {
        StepExporter.export(rebuild(), path);
    }
}
