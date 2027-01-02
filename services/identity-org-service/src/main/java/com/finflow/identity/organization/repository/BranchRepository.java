package com.finflow.identity.organization.repository;

import java.util.UUID;

import com.finflow.identity.organization.entity.BranchEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<BranchEntity, UUID> {
}
