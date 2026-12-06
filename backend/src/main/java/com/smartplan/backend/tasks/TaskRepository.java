package com.smartplan.backend.tasks;

import com.smartplan.backend.auth.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskRepository extends JpaRepository<TaskEntity, String> {
    // Временно сохраняем старый метод: TaskService пока им пользуется.
    List<TaskEntity> findAllByOrderByDateAscStartAsc();

    // Задачи конкретного аккаунта.
    List<TaskEntity> findAllByOwnerOrderByDateAscStartAsc(UserEntity owner);

    // Задачи, сохранённые до появления аккаунтов.
    List<TaskEntity> findAllByOwnerIsNull();

    // Удалить только задачи указанного аккаунта.
    void deleteAllByOwner(UserEntity owner);
}