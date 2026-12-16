package com.veritextguard.repository;

import com.veritextguard.entity.RoleEntity;
import com.veritextguard.entity.RoleName;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcRoleRepository implements RoleRepository {

    private static final RowMapper<RoleEntity> ROLE_ROW_MAPPER = (rs, rowNum) -> new RoleEntity(
            rs.getObject("role_id", UUID.class),
            RoleName.valueOf(rs.getString("role_name")),
            rs.getString("description")
    );

    private final JdbcTemplate jdbcTemplate;

    public JdbcRoleRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<RoleEntity> findByRoleName(RoleName roleName) {
        String sql = "SELECT role_id, role_name, description FROM roles WHERE role_name = ?";
        List<RoleEntity> rows = jdbcTemplate.query(sql, ROLE_ROW_MAPPER, roleName.name());
        return rows.stream().findFirst();
    }
}
