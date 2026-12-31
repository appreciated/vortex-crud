package com.github.appreciated.vortex_forge.test.jpa.ui.form_slide;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface JpaImageRepository extends JpaRepository<JpaImageEntity, Integer> {
}
