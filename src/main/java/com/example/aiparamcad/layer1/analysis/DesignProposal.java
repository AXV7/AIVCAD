package com.example.aiparamcad.layer1.analysis;

import com.example.aiparamcad.layer2.optimization.VariableDefinition;
import com.example.aiparamcad.layer4.simulation.Material;
import com.example.aiparamcad.layer4.simulation.LoadCase;

import java.util.*;

public class DesignProposal {
    public String id;
    public String title;
    public String description;
    public DesignDomain domain;
    public List<VariableDefinition> variables = new ArrayList<>();
    public Map<String, String> geometryTemplate = new LinkedHashMap<>();
    public Map<String, String> solverMapping = new LinkedHashMap<>();
    public Material recommendedMaterial = Material.STEEL_AISI_1020;
    public List<LoadCase> loadCases = new ArrayList<>();
    public List<String> objectives = new ArrayList<>();
    public double estimatedCost;
    public Map<String, Object> metadata = new LinkedHashMap<>();

    public static DesignProposal of(String title, DesignDomain domain) {
        DesignProposal p = new DesignProposal();
        p.id = UUID.randomUUID().toString().substring(0, 8);
        p.title = title;
        p.domain = domain;
        return p;
    }

    public DesignProposal withDescription(String desc) {
        this.description = desc;
        return this;
    }

    public DesignProposal withVariable(VariableDefinition v) {
        this.variables.add(v);
        return this;
    }

    public DesignProposal withMaterial(Material mat) {
        this.recommendedMaterial = mat;
        return this;
    }

    public DesignProposal withLoadCase(LoadCase lc) {
        this.loadCases.add(lc);
        return this;
    }

    public DesignProposal withSolver(String key, String value) {
        this.solverMapping.put(key, value);
        return this;
    }

    public DesignProposal withGeometryTemplate(String key, String value) {
        this.geometryTemplate.put(key, value);
        return this;
    }

    public DesignProposal withMeta(String key, Object value) {
        this.metadata.put(key, value);
        return this;
    }

    @Override
    public String toString() {
        return String.format("Proposal[%s] %s: %d vars, domain=%s",
                id, title, variables.size(), domain);
    }
}
