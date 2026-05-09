package com.example.aiparamcad.layer3.modeling.parametric;

import com.example.aiparamcad.layer3.modeling.booleans.BooleanEngine;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanOp;
import com.example.aiparamcad.layer5.export.StepExporter;
import com.example.aiparamcad.layer3.modeling.parametric.feature.*;
import com.example.aiparamcad.layer3.modeling.parametric.sketch.Sketch;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * 参数化文档：特征树 + 尺寸表 + 全局重建。
 *
 * 特征按添加顺序存储。当尺寸变更时，
 * 调用 rebuildAll() 从第一个特征开始全量重建。
 */
public class ParametricDocument {

    private static final Logger LOG = LoggerFactory.getLogger(ParametricDocument.class);

    private final String name;
    private final DimensionTable dimensions;
    private final List<ParametricFeature> features = new ArrayList<>();
    private final GeometryFactory gf;

    private boolean needsRebuild = true;
    private Shell finalShell;

    public ParametricDocument(String name, GeometryFactory gf) {
        this.name = name;
        this.gf = gf;
        this.dimensions = new DimensionTable();
    }

    public ParametricDocument(String name, DimensionTable dimensions, GeometryFactory gf) {
        this.name = name;
        this.gf = gf;
        this.dimensions = dimensions;
    }

    // ---- 尺寸管理 ----

    public DimensionTable getDimensions() { return dimensions; }

    public ParametricDocument addParameter(String name, double value) {
        dimensions.add(name, value);
        return this;
    }

    public ParametricDocument addParameter(String name, double value, double min, double max) {
        dimensions.add(name, value, min, max);
        return this;
    }

    /**
     * 修改尺寸值并标记需要重建。
     */
    public ParametricDocument setParameter(String name, double newValue) {
        if (!dimensions.contains(name)) {
            throw new NoSuchElementException("Parameter not found: " + name);
        }
        dimensions.setValue(name, newValue);
        needsRebuild = true;
        invalidateAll();
        return this;
    }

    // ---- 特征管理 ----

    public ParametricDocument addFeature(ParametricFeature feature) {
        features.add(feature);
        needsRebuild = true;
        return this;
    }

    /**
     * 添加拉伸特征。
     */
    public ParametricExtrude addExtrude(String name, Sketch sketch, String heightParam) {
        ParametricExtrude f = new ParametricExtrude(name, sketch, heightParam, dimensions, gf);
        features.add(f);
        needsRebuild = true;
        return f;
    }

    /**
     * 添加旋转特征。
     */
    public ParametricRevolve addRevolve(String name, Sketch sketch, String angleParam, int segments) {
        ParametricRevolve f = new ParametricRevolve(name, sketch, angleParam, segments, dimensions, gf);
        features.add(f);
        needsRebuild = true;
        return f;
    }

    public List<ParametricFeature> getFeatures() {
        return Collections.unmodifiableList(features);
    }

    // ---- 重建 ----

    /**
     * 全量重建所有特征，按顺序链式传递几何。
     * - Extrude/Revolve 等生成特征的结果通过布尔并累加
     * - Fillet 等修饰特征作用于当前累加几何
     */
    public Shell rebuildAll() {
        LOG.info("[{}] Rebuilding {} features...", name, features.size());
        Shell current = null;

        for (ParametricFeature f : features) {
            Shell result;
            if (f instanceof ParametricFillet pf) {
                if (current == null) {
                    LOG.warn("[{}] Fillet '{}' has no target geometry, skipping", name, pf.getName());
                    continue;
                }
                pf = pf.withTarget(current);
                result = pf.rebuild();
            } else {
                result = f.rebuild();
            }

            if (result != null) {
                if (current == null) {
                    current = result;
                } else {
                    current = BooleanEngine.compute(current, result, BooleanOp.UNION, gf);
                }
            }
        }

        finalShell = current;
        needsRebuild = false;
        LOG.info("[{}] Rebuild complete.", name);
        return finalShell;
    }

    /**
     * 获取最终几何（如需要则先重建）。
     */
    public Shell getShell() {
        if (needsRebuild || finalShell == null) {
            return rebuildAll();
        }
        return finalShell;
    }

    public boolean isDirty() { return needsRebuild; }

    /**
     * 导出到 STEP 文件。
     */
    public void exportStep(String filePath) throws Exception {
        Shell shell = getShell();
        if (shell != null) {
            StepExporter.export(shell, filePath);
            LOG.info("Exported {} to {}", name, filePath);
        }
    }

    private void invalidateAll() {
        for (ParametricFeature f : features) {
            f.invalidate();
        }
        finalShell = null;
    }

    @Override
    public String toString() {
        return String.format("ParametricDocument[%s, params=%d, features=%d]",
                name, dimensions.size(), features.size());
    }
}
