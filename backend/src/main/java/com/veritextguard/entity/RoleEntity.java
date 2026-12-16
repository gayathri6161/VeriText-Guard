package com.veritextguard.entity;

import java.util.UUID;

public record RoleEntity(
        UUID roleId,
        RoleName roleName,
        String description
) {
}
