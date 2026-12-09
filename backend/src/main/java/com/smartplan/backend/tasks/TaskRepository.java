package com.smartplan.backend.tasks;

import com.smartplan.backend.auth.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskRepository extends JpaRepository<TaskEntity, Long> {
    List<TaskEntity> findAllByOwner(UserEntity owner);

    List<TaskEntity> findAllByOwnerOrderByDateAscStartAsc(UserEntity owner);
}
