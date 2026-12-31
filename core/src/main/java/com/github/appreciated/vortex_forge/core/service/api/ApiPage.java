package com.github.appreciated.vortex_forge.core.service.api;

import java.util.List;
import java.util.Map;

public record ApiPage(List<Map<String, Object>> items, int page, int size, int total) {
}
