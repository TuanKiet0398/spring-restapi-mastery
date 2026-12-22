package com.spring.springrestwithai.feature.permission;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

import java.util.Optional;

public interface PermissionRepository extends JpaRepository<Permission, Long> {
    boolean existsByApiPathAndMethod(String apiPath, String method);

    Optional<Permission> findByApiPathAndMethod(String apiPath, String method);

    boolean existsByApiPathAndMethodAndIdNot(String apiPath, String method, Long id);

    @Query("SELECT DISTINCT p FROM Permission p LEFT JOIN FETCH p.roles WHERE p.method = :method")
    List<Permission> findByMethodWithRoles(@Param("method") String method);
}
