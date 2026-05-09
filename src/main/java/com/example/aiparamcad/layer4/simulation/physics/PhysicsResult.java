package com.example.aiparamcad.layer4.simulation.physics;

import java.util.LinkedHashMap;
import java.util.Map;

public abstract class PhysicsResult {
    public PhysicsType physicsType;
    public long solveTimeMs;
    public boolean passed;
    public Map<String, Object> metadata = new LinkedHashMap<>();

    protected PhysicsResult(PhysicsType type) {
        this.physicsType = type;
    }
}
