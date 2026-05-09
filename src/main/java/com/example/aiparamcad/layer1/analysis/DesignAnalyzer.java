package com.example.aiparamcad.layer1.analysis;

import java.util.List;

public interface DesignAnalyzer {
    List<DesignProposal> analyze(DesignRequirement req);
    default boolean canHandle(DesignRequirement req) { return true; }
}
