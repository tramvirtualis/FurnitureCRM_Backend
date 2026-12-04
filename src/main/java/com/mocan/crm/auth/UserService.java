package com.mocan.crm.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.auth.dto.UserResponse;
import com.mocan.crm.common.error.BusinessException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserService {

	private final UserRepository userRepository;
	private final UserMapper userMapper;
	private final PasswordEncoder passwordEncoder;

	@Transactional(readOnly = true)
	public UserResponse getProfile(Long userId) {
		return userRepository.findById(userId)
				.map(userMapper::toResponse)
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND",
						"Không tìm thấy người dùng."));
	}

	/**
	 * Tạo tài khoản ADMIN đầu tiên khi hệ thống chưa có người dùng nào.
	 *
	 * @return true nếu đã tạo, false nếu đã có người dùng từ trước
	 */
	@Transactional
	public boolean createInitialAdminIfNoUsers(String email, String rawPassword, String fullName) {
		if (userRepository.count() > 0) {
			return false;
		}
		userRepository.save(new User(email, passwordEncoder.encode(rawPassword), fullName, Role.ADMIN));
		return true;
	}

}
