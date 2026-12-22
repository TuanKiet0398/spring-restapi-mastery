package com.spring.springrestwithai.feature.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);

    Optional<User> findByEmail(String email);

    /**
     * Fetch-joins only the to-one {@code company}. Fetch-joining the {@code roles} collection here would make
     * Hibernate paginate in memory (HHH90003004); {@code User.roles} is {@code @BatchSize}d instead, so a page
     * costs one select + one count + one batched roles select.
     */
    @Override
    @EntityGraph(attributePaths = "company")
    Page<User> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"company", "roles"})
    Optional<User> findById(Long id);
}
