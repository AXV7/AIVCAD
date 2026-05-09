package com.example.aiparamcad.layer1.analysis;

import java.util.*;

public class DesignRequirement {
    public String rawText;
    public DesignDomain domain = DesignDomain.UNKNOWN;
    public Map<String, Double> loads = new LinkedHashMap<>();
    public Map<String, Double> constraints = new LinkedHashMap<>();
    public Map<String, Double> environment = new LinkedHashMap<>();
    public String materialHint;
    public List<String> objectives = new ArrayList<>();
    public Map<String, Object> metadata = new LinkedHashMap<>();

    public static DesignRequirement fromText(String text) {
        DesignRequirement r = new DesignRequirement();
        r.rawText = text;
        return r;
    }

    public double getLoad(String key, double defaultVal) {
        return loads.getOrDefault(key, defaultVal);
    }

    public double getConstraint(String key, double defaultVal) {
        return constraints.getOrDefault(key, defaultVal);
    }

    @Override
    public String toString() {
        return String.format("Req[domain=%s, loads=%s, constraints=%s, mat=%s]",
                domain, loads, constraints, materialHint);
    }
}
