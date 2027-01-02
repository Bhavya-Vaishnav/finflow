package com.finflow.identity.iam.repository;

import com.finflow.identity.iam.entity.UserRoleEntity;
import com.finflow.identity.iam.entity.UserRoleId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRoleRepository extends JpaRepository<UserRoleEntity, UserRoleId> {
}
