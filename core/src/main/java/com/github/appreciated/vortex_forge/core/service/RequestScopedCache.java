package com.github.appreciated.vortex_forge.core.service;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Lightweight per-request cache backed by Spring's {@link RequestContextHolder}.
 * <p>
 * When invoked inside an active web/Vaadin request, computed values are reused for the
 * remainder of that request and discarded automatically when the request ends. Outside a
 * web request (for example in unit tests or background jobs), the loader runs directly
 * without caching so callers never observe stale data.
 */
public final class RequestScopedCache {

    private static final String ATTRIBUTE_KEY = RequestScopedCache.class.getName() + ".entries";

    private RequestScopedCache() {
    }

    @SuppressWarnings("unchecked")
    public static <T> T getOrCompute(Object key, Supplier<T> loader) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return loader.get();
        }
        Map<Object, Object> cache = (Map<Object, Object>) attributes.getAttribute(ATTRIBUTE_KEY, RequestAttributes.SCOPE_REQUEST);
        if (cache == null) {
            cache = new HashMap<>();
            attributes.setAttribute(ATTRIBUTE_KEY, cache, RequestAttributes.SCOPE_REQUEST);
        }
        if (cache.containsKey(key)) {
            return (T) cache.get(key);
        }
        T value = loader.get();
        cache.put(key, value);
        return value;
    }

    @SuppressWarnings("unchecked")
    public static void evict(Object key) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return;
        }
        Map<Object, Object> cache = (Map<Object, Object>) attributes.getAttribute(ATTRIBUTE_KEY, RequestAttributes.SCOPE_REQUEST);
        if (cache != null) {
            cache.remove(key);
        }
    }
}
