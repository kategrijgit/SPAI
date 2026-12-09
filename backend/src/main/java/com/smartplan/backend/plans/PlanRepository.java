package com.smartplan.backend.plans;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlanRepository extends JpaRepository<PlanEntity, Long> {
    @EntityGraph(attributePaths = "tasks")
    List<PlanEntity> findAllByOwner_IdOrderByCreatedAtDesc(Long ownerId);

    Optional<PlanEntity> findByIdAndOwner_Id(Long id, Long ownerId);
}
