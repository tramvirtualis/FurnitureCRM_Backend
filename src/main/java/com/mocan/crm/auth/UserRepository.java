package com.mocan.crm.auth;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

	// email truyền vào phải đã chuẩn hóa bằng User.normalizeEmail
	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	boolean existsByEmailAndIdNot(String email, Long id);

	// Khóa dòng các ADMIN đang hoạt động để kiểm tra "còn ít nhất một ADMIN" không bị chạy chen nhau
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT u FROM User u WHERE u.role = com.mocan.crm.auth.Role.ADMIN AND u.active = true")
	List<User> lockActiveAdmins();

	boolean existsByTeamId(Long teamId);

	// Thành viên các nhóm do người này làm trưởng nhóm
	@Query(value = "SELECT u.id FROM users u JOIN teams t ON u.team_id = t.id WHERE t.manager_id = :managerId",
			nativeQuery = true)
	List<Long> findMemberIdsOfTeamsManagedBy(@Param("managerId") Long managerId);

	// Số thành viên của nhiều nhóm trong một câu query
	@Query("SELECT u.teamId AS teamId, count(u) AS memberCount FROM User u "
			+ "WHERE u.teamId IN :teamIds GROUP BY u.teamId")
	List<TeamMemberCount> countMembersByTeamIds(@Param("teamIds") Collection<Long> teamIds);

	interface TeamMemberCount {

		Long getTeamId();

		long getMemberCount();

	}

}
