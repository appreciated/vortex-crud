package com.github.appreciated.vortex_forge.core.config.model;

/** @param description tells records with the same title apart, can be empty */
public record SearchResult(String title, String description, String routePath, String routeTitle, Object id) {
}
