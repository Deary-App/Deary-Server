package com.deary.server.domain.upload.controller;

import com.deary.server.domain.upload.dto.request.DiaryImageUploadRequest;
import com.deary.server.domain.upload.dto.response.DiaryImageUploadIssueResponse;
import com.deary.server.domain.upload.dto.response.UploadUrlIssueResponse;
import com.deary.server.domain.upload.service.UploadService;
import com.deary.server.global.exception.dto.ErrorDto;
import com.deary.server.global.response.BaseResponse;
import com.deary.server.global.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Upload", description = "사진 업로드 URL")
@RestController
@RequestMapping("/api/v1/uploads")
@RequiredArgsConstructor
public class UploadController {

	private final UploadService uploadService;

	@Operation(summary = "프로필 사진 업로드 URL 발급", description = "앱이 사진을 Storage에 직접 올릴 임시 URL과 저장 경로를 발급한다. 업로드 후 회원가입 정보 저장 시 profileImagePath에, 내 AI 프로필 저장 시 imagePath에 path를 보낸다. 그룹 AI 사진은 그룹 AI 사진 업로드 URL 발급을 쓴다.")
	@ApiResponse(responseCode = "200", description = "발급 성공")
	@ApiResponse(responseCode = "401", description = "인증 실패 (COMMON_UNAUTHORIZED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "503", description = "Storage 연결 실패 (STORAGE_UNAVAILABLE)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/profile-image")
	public BaseResponse<UploadUrlIssueResponse> createProfileImageUpload(@AuthenticationPrincipal AuthUser authUser) {
		return BaseResponse.ok("업로드 URL을 발급했습니다.", uploadService.generateProfileImageUploadUrl(authUser.userId()));
	}

	@Operation(summary = "그룹 AI 사진 업로드 URL 발급", description = "그룹장만 받을 수 있다. 그룹 AI 사진을 그룹 폴더에 올릴 임시 URL과 저장 경로를 발급한다. 업로드 후 그룹 AI 프로필 수정(PUT /groups/{groupId}/ai-profile) 시 imagePath에 path를 보낸다. 그룹 폴더라 그룹장이 바뀌거나 탈퇴해도 사진이 남는다.")
	@ApiResponse(responseCode = "200", description = "발급 성공")
	@ApiResponse(responseCode = "401", description = "인증 실패 (COMMON_UNAUTHORIZED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "403", description = "그룹장이 아님 (GROUP_NOT_OWNER)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "그룹 없음 또는 멤버가 아님 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "503", description = "Storage 연결 실패 (STORAGE_UNAVAILABLE)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/groups/{groupId}/ai-image")
	public BaseResponse<UploadUrlIssueResponse> createGroupAiImageUpload(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long groupId
	) {
		return BaseResponse.ok("업로드 URL을 발급했습니다.",
				uploadService.generateGroupAiImageUploadUrl(authUser.userId(), groupId));
	}

	@Operation(summary = "일기 사진 업로드 URL 발급", description = "일기 사진 1–3장의 업로드 URL과 저장 경로를 발급한다. 업로드 후 일기 작성 시 photos[].path에 보낸다.")
	@ApiResponse(responseCode = "200", description = "발급 성공")
	@ApiResponse(responseCode = "400", description = "장수 오류 (COMMON_INVALID_INPUT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "503", description = "Storage 연결 실패 (STORAGE_UNAVAILABLE)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/diary-images")
	public BaseResponse<DiaryImageUploadIssueResponse> createDiaryImageUploads(
			@AuthenticationPrincipal AuthUser authUser,
			@Valid @RequestBody DiaryImageUploadRequest request
	) {
		return BaseResponse.ok("업로드 URL을 발급했습니다.",
				uploadService.generateDiaryImageUploadUrls(authUser.userId(), request.count()));
	}

}
