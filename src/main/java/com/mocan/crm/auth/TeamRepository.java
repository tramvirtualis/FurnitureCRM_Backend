package com.mocan.crm.auth;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface TeamRepository extends JpaRepository<Team, Long> {

	boolean existsByNameIgnoreCase(String name);

	boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

	Page<Team> findByManagerId(Long managerId, Pageable pageable);

	Optional<Team> findFirstByManagerIdOrderByIdAsc(Long managerId);

}
