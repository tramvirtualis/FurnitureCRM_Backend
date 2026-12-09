package com.mocan.crm.project;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProjectMilestoneEventRepository extends JpaRepository<ProjectMilestoneEvent, Long> {

	List<ProjectMilestoneEvent> findByProjectIdOrderByIdAsc(Long projectId);

}
