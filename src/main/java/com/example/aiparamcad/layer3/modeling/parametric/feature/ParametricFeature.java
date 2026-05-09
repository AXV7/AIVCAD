package com.example.aiparamcad.layer3.modeling.parametric.feature;

import com.example.aiparamcad.layer3.modeling.topology.*;

/**
 * 参数化特征基类。
 * 每个特征持有从 DimensionTable 解析出的参数值，
 * rebuild() 生成 3D 几何。
 */
public abstract class ParametricFeature {

    protected final String name;
    protected Shell cachedShell;

    protected ParametricFeature(String name) {
        this.name = name;
    }

    public String getName() { return name; }

    /** 重建几何。返回生成的 Shell。 */
    public abstract Shell rebuild();

    /** 获取最近一次重建的几何（可能为 null）。 */
    public Shell getShell() { return cachedShell; }

    /** 标记需要重建。 */
    public void invalidate() { cachedShell = null; }

    /** 特征是否已生成几何。 */
    public boolean isValid() { return cachedShell != null; }
}
