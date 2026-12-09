package com.mocan.crm.project;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

interface ProjectRepository extends JpaRepository<Project, Long>, JpaSpecificationExecutor<Project> {

	// Khóa dòng khi đổi giai đoạn, sửa, hủy để hai thao tác cùng lúc không ghi chồng
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Project> findWithLockById(Long id);

}
