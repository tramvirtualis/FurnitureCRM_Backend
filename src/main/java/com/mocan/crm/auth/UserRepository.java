package com.mocan.crm.auth;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface UserRepository extends JpaRepository<User, Long> {

	// email truyền vào phải đã chuẩn hóa bằng User.normalizeEmail
	Optional<User> findByEmail(String email);

}
