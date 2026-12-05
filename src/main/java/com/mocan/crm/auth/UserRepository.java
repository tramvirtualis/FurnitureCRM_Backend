package com.mocan.crm.auth;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface UserRepository extends JpaRepository<User, Long> {

	// email truyền vào phải đã chuẩn hóa bằng User.normalizeEmail
	Optional<User> findByEmail(String email);

	// Thành viên các nhóm do người này làm trưởng nhóm
	@Query(value = "SELECT u.id FROM users u JOIN teams t ON u.team_id = t.id WHERE t.manager_id = :managerId",
			nativeQuery = true)
	List<Long> findMemberIdsOfTeamsManagedBy(@Param("managerId") Long managerId);

}
