package com.mocan.crm.project;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProjectStageChangeRepository extends JpaRepository<ProjectStageChange, Long> {

	List<ProjectStageChange> findByProjectIdOrderByIdAsc(Long projectId);

}
