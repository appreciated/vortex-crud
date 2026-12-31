package com.github.appreciated.vortex_forge.example.jpa.repository;

import com.github.appreciated.vortex_forge.example.jpa.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<Document, Integer> {
}
