package com.spring.springrestwithai.feature.role;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * The paged list uses the inherited {@code findAll(Pageable)}: fetch-joining {@code permissions} there would make
 * Hibernate paginate in memory (HHH90003004), so {@code Role.permissions} is {@code @BatchSize}d instead.
 */
public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findFirstByName(String name);

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);

    @Override
    @EntityGraph(attributePaths = "permissions")
    Optional<Role> findById(Long id);
}
