package com.example.weborder.agent.tool;

/** Deterministic action risk levels — see docs/agent/risk-policy.md. */
public enum RiskLevel {
    /** auto-executable, read-only */
    LOW,
    /** executes only after user confirmation (one click) */
    MEDIUM,
    /** mandatory strong confirmation (preview + confirm) */
    HIGH
}
