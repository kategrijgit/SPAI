package com.smartplan.backend.plans;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ArchivedPlanRepository extends JpaRepository<ArchivedPlanEntity, UUID> {
    List<ArchivedPlanEntity> findAllByOwner_IdOrderByCreatedAtDesc(UUID ownerId);
}
