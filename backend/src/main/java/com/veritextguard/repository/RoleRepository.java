package com.veritextguard.repository;

import com.veritextguard.entity.RoleEntity;
import com.veritextguard.entity.RoleName;

import java.util.Optional;

public interface RoleRepository {

    Optional<RoleEntity> findByRoleName(RoleName roleName);
}
