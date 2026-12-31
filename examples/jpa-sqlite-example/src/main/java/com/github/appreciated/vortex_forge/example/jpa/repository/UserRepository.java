package com.github.appreciated.vortex_forge.example.jpa.repository;

import com.github.appreciated.vortex_forge.example.jpa.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, Integer> {
}
