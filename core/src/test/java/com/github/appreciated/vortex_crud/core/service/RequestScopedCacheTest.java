package com.github.appreciated.vortex_crud.core.service;

import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.workflow.DynamicStateWorkflow;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class RequestScopedCacheTest {

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void computesEveryTimeOutsideWebRequest() {
        AtomicInteger calls = new AtomicInteger();
        assertEquals(1, RequestScopedCache.getOrCompute("k", calls::incrementAndGet));
        assertEquals(2, RequestScopedCache.getOrCompute("k", calls::incrementAndGet));
    }

    @Test
    void cachesWithinSameRequestAndResetsOnNextRequest() {
        AtomicInteger calls = new AtomicInteger();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        assertEquals(1, RequestScopedCache.getOrCompute("k", calls::incrementAndGet));
        assertEquals(1, RequestScopedCache.getOrCompute("k", calls::incrementAndGet));

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        assertEquals(2, RequestScopedCache.getOrCompute("k", calls::incrementAndGet));
    }

    @Test
    @SuppressWarnings("unchecked")
    void dynamicStateWorkflowQueriesDefinitionsOncePerRequest() {
        VortexCrudDataStore<String, String> store = mock(VortexCrudDataStore.class);
        when(store.getRecordsFromTableWhereFiltersEqual(anyList(), anyInt(), anyInt()))
                .thenReturn(List.of("todo->in_progress"));

        var workflow = DynamicStateWorkflow.<String, Object, String, String>builder()
                .definitions(store)
                .fromField("from_status")
                .toField("to_status")
                .build();

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        assertTrue(workflow.isTransitionAllowed("todo", "in_progress"));
        assertTrue(workflow.isTransitionAllowed("todo", "in_progress"));
        assertTrue(workflow.isTransitionAllowed("todo", "in_progress"));

        verify(store, times(1)).getRecordsFromTableWhereFiltersEqual(anyList(), anyInt(), anyInt());
    }
}
