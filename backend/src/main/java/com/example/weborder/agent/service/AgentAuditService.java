package com.example.weborder.agent.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.entity.AgentAuditAlert;
import com.example.weborder.entity.AgentAuditRun;
import java.util.Map;

/**
 * The audit & recovery agent: periodically re-checks recent agent operations
 * and business invariants against the database, opens alerts on discrepancies
 * and — only after an admin confirmation gated by the safety reviewer —
 * executes a deterministic repair. See docs/agent/audit-recovery-design.md.
 */
public interface AgentAuditService {

    /** run all checks now; returns the persisted sweep record */
    AgentAuditRun runAudit(String triggeredBy);

    /** open-alert counts, last sweep info — for the admin page header */
    Map<String, Object> summary();

    Page<AgentAuditRun> runs(int page, int size);

    Page<AgentAuditAlert> alerts(int page, int size, String status);

    /**
     * Step 1 of a repair: re-verify the discrepancy, run the safety review of
     * the proposed fix, and mint a one-time confirm token for the admin.
     */
    Map<String, Object> prepareRepair(Long adminId, Long alertId);

    /**
     * Step 2: consume the token, re-verify once more, apply the fix through a
     * transaction, close the alert and log the action.
     */
    Map<String, Object> executeRepair(Long adminId, Long alertId, String token);

    void dismiss(Long adminId, Long alertId);
}
