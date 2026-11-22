package com.deary.server.domain.user.service;

import com.deary.server.domain.user.entity.User;
import com.deary.server.domain.user.exception.UserErrorCode;
import com.deary.server.domain.user.repository.UserRepository;
import com.deary.server.domain.upload.service.StoragePathPolicy;
import com.deary.server.global.exception.CustomException;
import com.deary.server.global.storage.StorageProperties;
import com.deary.server.global.storage.SupabaseStorageClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

	private final UserRepository userRepository;
	private final SupabaseStorageClient storageClient;
	private final StorageProperties storageProperties;
	private final StoragePathPolicy storagePathPolicy;

	/**
	 * 사용자 행을 잠근 채 조회한다. 호출한 쪽의 트랜잭션이 끝날 때까지 같은 사용자의 다른 잠금 요청은 기다린다.
	 */
	@Transactional
	public User findUserForUpdate(Long userId) {
		return userRepository.findUserForUpdate(userId)
				.orElseThrow(() -> new CustomException(UserErrorCode.USER_NOT_FOUND));
	}

	@Transactional(readOnly = true)
	public User findUser(Long userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new CustomException(UserErrorCode.USER_NOT_FOUND));
	}

	@Transactional(readOnly = true)
	public boolean isSuspended(Long userId) {
		return userRepository.existsUserByIdAndSuspendedAtIsNotNull(userId);
	}

	@Transactional
	public void removeUser(Long userId) {
		userRepository.deleteUserById(userId);
		storageClient.removeFolder(storageProperties.profileBucket(), storagePathPolicy.profileFolder(userId));
		storageClient.removeFolder(storageProperties.diaryBucket(), storagePathPolicy.diaryFolder(userId));
	}

}
