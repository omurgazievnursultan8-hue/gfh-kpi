package com.gfh.kpi.org;

import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import java.util.function.Function;

/**
 * Detects cycles in a parent-pointer hierarchy. Reusable for the org-unit tree and the
 * user-manager chain — the caller supplies the {@code parentLookup}.
 */
public final class OrgCycleValidator {

    private static final int MAX_DEPTH = 1000;

    private OrgCycleValidator() {}

    /**
     * Asserts that making {@code proposedParentId} the parent of {@code nodeId} introduces
     * no cycle.
     *
     * @param nodeId           the node being re-parented (may be {@code null} for a new node)
     * @param proposedParentId the candidate parent (may be {@code null} for a root)
     * @param parentLookup     maps a node id to its current parent id (or {@code null})
     * @throws ApiException {@link ErrorCode#CYCLE_DETECTED} if a cycle would result
     */
    public static void assertNoCycle(Long nodeId, Long proposedParentId,
                                     Function<Long, Long> parentLookup) {
        if (proposedParentId == null) {
            return;
        }
        if (proposedParentId.equals(nodeId)) {
            throw new ApiException(ErrorCode.CYCLE_DETECTED);
        }
        Long current = proposedParentId;
        int depth = 0;
        while (current != null) {
            if (current.equals(nodeId)) {
                throw new ApiException(ErrorCode.CYCLE_DETECTED);
            }
            if (++depth > MAX_DEPTH) {
                throw new ApiException(ErrorCode.CYCLE_DETECTED);
            }
            current = parentLookup.apply(current);
        }
    }
}
