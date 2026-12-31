package com.github.appreciated.vortex_forge.example.jpa.repository;

import com.github.appreciated.vortex_forge.example.jpa.entity.TaskComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskCommentRepository extends JpaRepository<TaskComment, Integer> {
    List<TaskComment> findByTaskId(Integer taskId);

    List<TaskComment> findByUserId(Integer userId);
}