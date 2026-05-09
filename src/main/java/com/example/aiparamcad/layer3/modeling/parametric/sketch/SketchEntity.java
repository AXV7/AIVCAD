package com.example.aiparamcad.layer3.modeling.parametric.sketch;

/**
 * 草图实体基类。
 */
public abstract class SketchEntity {
    protected final int id;
    private static int nextId = 1;

    protected SketchEntity() {
        this.id = nextId++;
    }

    public int getId() { return id; }
    public abstract String getType();
}
