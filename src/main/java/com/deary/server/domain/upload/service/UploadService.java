package com.deary.server.domain.upload.service;

import com.deary.server.domain.upload.dto.response.DiaryImageUploadIssueResponse;
import com.deary.server.domain.upload.dto.response.UploadUrlIssueResponse;
import com.deary.server.domain.group.service.GroupService;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.storage.StorageProperties;
import com.deary.server.global.storage.SupabaseStorageClient;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UploadService {

	private final SupabaseStorageClient storageClient;
	private final StorageProperties storageProperties;
	private final StoragePathPolicy storagePathPolicy;
	private final UserService userService;
	private final GroupService groupService;

	public UploadUrlIssueResponse generateProfileImageUploadUrl(Long userId) {
		userService.findUser(userId);
		String path = storagePathPolicy.generateProfileImagePath(userId);
		String uploadUrl = storageClient.createUploadUrl(storageProperties.profileBucket(), path);
		return new UploadUrlIssueResponse(path, uploadUrl);
	}

	/**
	 * 그룹 AI 사진 업로드 URL. 그룹장만 받을 수 있다.
	 */
	public UploadUrlIssueResponse generateGroupAiImageUploadUrl(Long userId, Long groupId) {
		groupService.validateOwner(userId, groupId);
		String path = storagePathPolicy.generateGroupAiImagePath(groupId);
		String uploadUrl = storageClient.createUploadUrl(storageProperties.profileBucket(), path);
		return new UploadUrlIssueResponse(path, uploadUrl);
	}

	public DiaryImageUploadIssueResponse generateDiaryImageUploadUrls(Long userId, int count) {
		userService.findUser(userId);
		List<UploadUrlIssueResponse> uploads = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			String path = storagePathPolicy.generateDiaryImagePath(userId);
			uploads.add(new UploadUrlIssueResponse(path, storageClient.createUploadUrl(storageProperties.diaryBucket(), path)));
		}
		return new DiaryImageUploadIssueResponse(uploads);
	}

}
