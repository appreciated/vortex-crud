package com.github.appreciated.vortex_forge.test.jpa.ui.additional_fields.textarea;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface JpaTextAreaTestRepository extends JpaRepository<JpaTextAreaTestEntity, Long> {
}