package com.example.aiparamcad.pipeline;

/** 流水线状态枚举 */
public enum PipelineState {
    IDLE,
    PARSING,
    ANALYZING,
    AWAITING_USER_SELECTION,
    OPTIMIZING,
    BUILDING,
    SIMULATING,
    CHECKING,
    EXPORTING,
    DONE,
    FAILED
}
