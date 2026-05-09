package com.example.aiparamcad.layer3.modeling.parametric.feature;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.operations.*;
import com.example.aiparamcad.layer3.modeling.parametric.*;
import com.example.aiparamcad.layer3.modeling.parametric.sketch.*;
import com.example.aiparamcad.layer3.modeling.topology.*;
import java.util.List;

/**
 * 参数化拉伸特征。
 * 绑定：草图轮廓 + 高度参数 + 方向。
 */
public class ParametricExtrude extends ParametricFeature {

    private final Sketch sketch;
    private final String heightParamName;
    private final DimensionTable dimensions;
    private final Vec3 direction;
    private final GeometryFactory gf;

    public ParametricExtrude(String name, Sketch sketch, String heightParamName,
                             DimensionTable dimensions, GeometryFactory gf) {
        this(name, sketch, heightParamName, dimensions, Vec3.UNIT_Z, gf);
    }

    public ParametricExtrude(String name, Sketch sketch, String heightParamName,
                             DimensionTable dimensions, Vec3 direction, GeometryFactory gf) {
        super(name);
        this.sketch = sketch;
        this.heightParamName = heightParamName;
        this.dimensions = dimensions;
        this.direction = direction;
        this.gf = gf;
    }

    @Override
    public Shell rebuild() {
        double height = dimensions.getValue(heightParamName);
        List<double[]> profile = sketch.exportProfile();
        if (profile.size() < 3) {
            cachedShell = null;
            return null;
        }
        Profile2D p = new Profile2D(profile);
        ExtrudeOperation op = new ExtrudeOperation(gf);
        cachedShell = op.extrude(p, direction, height);
        return cachedShell;
    }

    public Sketch getSketch() { return sketch; }
}
