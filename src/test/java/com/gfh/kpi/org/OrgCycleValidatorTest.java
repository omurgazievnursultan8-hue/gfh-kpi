package com.gfh.kpi.org;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class OrgCycleValidatorTest {

    /** parent pointers: 4 -> 3 -> 2 -> 1 -> null; 6 -> 5 -> null */
    private Function<Long, Long> lookup() {
        Map<Long, Long> parents = new HashMap<>();
        parents.put(1L, null);
        parents.put(2L, 1L);
        parents.put(3L, 2L);
        parents.put(4L, 3L);
        parents.put(5L, null);
        parents.put(6L, 5L);
        return parents::get;
    }

    @Test
    void rejectsSelfParent() {
        assertThatThrownBy(() -> OrgCycleValidator.assertNoCycle(1L, 1L, lookup()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> org.assertj.core.api.Assertions
                        .assertThat(((ApiException) ex).errorCode())
                        .isEqualTo(ErrorCode.CYCLE_DETECTED));
    }

    @Test
    void rejectsDirectCycle() {
        // make node 1 a child of 2, but 2 already descends from 1
        assertThatThrownBy(() -> OrgCycleValidator.assertNoCycle(1L, 2L, lookup()))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsDeepCycle() {
        // make node 1 a child of 4, chain 4->3->2->1
        assertThatThrownBy(() -> OrgCycleValidator.assertNoCycle(1L, 4L, lookup()))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void allowsValidReparent() {
        // move node 1 under 6 (branch 6->5->null) — no cycle
        assertThatCode(() -> OrgCycleValidator.assertNoCycle(1L, 6L, lookup()))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsRootWhenParentIsNull() {
        assertThatCode(() -> OrgCycleValidator.assertNoCycle(1L, null, lookup()))
                .doesNotThrowAnyException();
    }
}
