package com.github.appreciated.vortex_forge.test.jpa.ui.global_route_action;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface JpaGlobalRouteActionRepository extends JpaRepository<JpaGlobalRouteActionEntity, Long>, JpaSpecificationExecutor<JpaGlobalRouteActionEntity> {
}
