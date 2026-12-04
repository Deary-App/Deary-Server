package com.deary.server.domain.group.controller;

import com.deary.server.domain.group.dto.request.GroupAiProfileModifyRequest;
import com.deary.server.domain.group.dto.request.GroupNotificationModifyRequest;
import com.deary.server.domain.group.dto.request.GroupSaveRequest;
import com.deary.server.domain.group.dto.response.GroupAiProfileFindResponse;
import com.deary.server.domain.group.dto.response.GroupFindAllResponse;
import com.deary.server.domain.group.dto.response.GroupFindResponse;
import com.deary.server.domain.group.dto.response.GroupInviteFindResponse;
import com.deary.server.domain.group.dto.response.GroupMemberFindAllResponse;
import com.deary.server.domain.group.service.GroupService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Group", description = "그룹 만들기·관리와 그룹 코드로 들어오기")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class GroupController {

	private final GroupService groupService;

	@Operation(summary = "그룹 만들기", description = "그룹을 만들고 그룹장이 된다. 그룹 코드(8자리)와 초대 링크가 함께 만들어진다. 그룹은 사람당 10개, 그룹당 30명까지.")
	@ApiResponse(responseCode = "201", description = "만들기 성공")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT), 이름 2~20자 아님 (GROUP_INVALID_NAME)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "409", description = "내 그룹이 이미 10개 (GROUP_LIMIT_EXCEEDED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/groups")
	public ResponseEntity<BaseResponse<GroupFindResponse>> createGroup(
			@AuthenticationPrincipal AuthUser authUser,
			@Valid @RequestBody GroupSaveRequest request
	) {
		return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.of(
				HttpStatus.CREATED, "그룹을 만들었습니다.", groupService.generateGroup(authUser.userId(), request)));
	}

	@Operation(summary = "내 그룹 목록", description = "내가 들어간 그룹을 들어간 순서로 조회한다. 탐색의 그룹 탭과 설정 > 내 그룹에 쓴다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@GetMapping("/users/me/groups")
	public BaseResponse<GroupFindAllResponse> readAllMyGroup(@AuthenticationPrincipal AuthUser authUser) {
		return BaseResponse.ok("내 그룹을 조회했습니다.", groupService.findAllMyGroup(authUser.userId()));
	}

	@Operation(summary = "그룹 정보", description = "그룹 이름·멤버 수·내 역할·그룹 코드와 초대 링크를 조회한다. 멤버만 볼 수 있다. 그룹장·멤버 모두 친구를 초대할 수 있다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "404", description = "없거나 삭제됐거나 내가 멤버가 아님 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping("/groups/{groupId}")
	public BaseResponse<GroupFindResponse> readGroup(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long groupId) {
		return BaseResponse.ok("그룹을 조회했습니다.", groupService.findGroup(authUser.userId(), groupId));
	}

	@Operation(summary = "그룹 이름 바꾸기", description = "그룹장만 바꿀 수 있다.")
	@ApiResponse(responseCode = "200", description = "변경 성공")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT), 이름 2~20자 아님 (GROUP_INVALID_NAME)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "403", description = "그룹장이 아님 (GROUP_NOT_OWNER)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "그룹 없음 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PatchMapping("/groups/{groupId}")
	public BaseResponse<GroupFindResponse> updateGroup(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long groupId,
			@Valid @RequestBody GroupSaveRequest request
	) {
		return BaseResponse.ok("그룹 이름을 바꿨습니다.", groupService.modifyGroupName(authUser.userId(), groupId, request));
	}

	@Operation(summary = "그룹 새 기록 알림 설정", description = "이 그룹에 멤버가 새 기록을 올렸을 때 푸시를 받을지 정한다. 멤버마다 따로 정하고, 꺼도 알림함에는 쌓인다. 그룹에 들어오면 켜진 상태로 시작한다. 알림 설정의 그룹 새 기록 전체 설정(groupDiary)이 꺼져 있으면 여기를 켜 두어도 푸시하지 않는다.")
	@ApiResponse(responseCode = "200", description = "변경 성공. 바뀐 그룹 정보 반환")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없거나 삭제됐거나 내가 멤버가 아님 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PutMapping("/groups/{groupId}/notification-setting")
	public BaseResponse<GroupFindResponse> updateGroupNotification(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long groupId,
			@Valid @RequestBody GroupNotificationModifyRequest request
	) {
		return BaseResponse.ok("그룹 알림 설정을 바꿨습니다.", groupService.modifyGroupNotification(authUser.userId(), groupId, request));
	}

	@Operation(summary = "그룹 삭제", description = "그룹장만 삭제할 수 있다. 멤버는 모두 빠지고 그룹 코드·초대 링크는 더 쓸 수 없다.")
	@ApiResponse(responseCode = "200", description = "삭제 성공")
	@ApiResponse(responseCode = "403", description = "그룹장이 아님 (GROUP_NOT_OWNER)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "그룹 없음 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@DeleteMapping("/groups/{groupId}")
	public BaseResponse<Void> deleteGroup(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long groupId) {
		groupService.removeGroup(authUser.userId(), groupId);
		return BaseResponse.ok("그룹을 삭제했습니다.");
	}

	@Operation(summary = "그룹 AI 프로필", description = "그룹 AI 이름·사진·말투와 기다리는 시간을 조회한다. 멤버 모두 볼 수 있고, editable은 그룹장만 true다. 그룹 하나에만 공개한 기록의 AI 교정은 멤버 모두에게 이 그룹 AI로 보인다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "404", description = "그룹 없음 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping("/groups/{groupId}/ai-profile")
	public BaseResponse<GroupAiProfileFindResponse> readGroupAiProfile(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long groupId) {
		return BaseResponse.ok("그룹 AI 프로필을 조회했습니다.", groupService.findGroupAiProfile(authUser.userId(), groupId));
	}

	@Operation(summary = "그룹 AI 프로필 수정", description = "그룹장만 바꿀 수 있다. 사진은 그룹 AI 사진 업로드 URL 발급(POST /uploads/groups/{groupId}/ai-image)으로 올린 path를 보내고, 기본 사진이면 null. 이미 저장된 사진은 그대로 다시 보내도 된다(그룹장이 바뀐 경우 포함). 저장한 뒤 자동 검수를 한다. 기다리는 시간은 이 그룹에 공개한 기록에 멤버 교정이 없을 때 그룹 AI가 교정하기까지의 시간이다(작성자의 AI 교정이 켜져 있을 때).")
	@ApiResponse(responseCode = "200", description = "저장 성공")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT), 그룹 AI 사진 경로가 아님 (AI_PROFILE_INVALID_IMAGE), 직접 입력 말투 누락 (AI_PROFILE_CUSTOM_TONE_REQUIRED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "403", description = "그룹장이 아님 (GROUP_NOT_OWNER)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "그룹 없음 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PutMapping("/groups/{groupId}/ai-profile")
	public BaseResponse<GroupAiProfileFindResponse> updateGroupAiProfile(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long groupId,
			@Valid @RequestBody GroupAiProfileModifyRequest request
	) {
		return BaseResponse.ok("그룹 AI 프로필을 저장했습니다.", groupService.modifyGroupAiProfile(authUser.userId(), groupId, request));
	}

	@Operation(summary = "그룹 코드 다시 만들기", description = "그룹장만 할 수 있다. 새 코드가 만들어지면 이전 코드와 초대 링크는 바로 쓸 수 없다.")
	@ApiResponse(responseCode = "200", description = "변경 성공. 새 코드가 담긴 그룹 정보 반환")
	@ApiResponse(responseCode = "403", description = "그룹장이 아님 (GROUP_NOT_OWNER)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "그룹 없음 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/groups/{groupId}/invite-code")
	public BaseResponse<GroupFindResponse> createInviteCode(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long groupId) {
		return BaseResponse.ok("그룹 코드를 다시 만들었습니다.", groupService.modifyInviteCode(authUser.userId(), groupId));
	}

	@Operation(summary = "그룹 멤버 목록", description = "그룹장 먼저, 그다음 들어온 순서로 조회한다. 멤버만 볼 수 있다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "404", description = "그룹 없음 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping("/groups/{groupId}/members")
	public BaseResponse<GroupMemberFindAllResponse> readAllGroupMember(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long groupId) {
		return BaseResponse.ok("그룹 멤버를 조회했습니다.", groupService.findAllGroupMember(authUser.userId(), groupId));
	}

	@Operation(summary = "그룹 나가기", description = "멤버가 그룹에서 나간다. 그룹장은 나갈 수 없고 그룹을 삭제해야 한다.")
	@ApiResponse(responseCode = "200", description = "나가기 성공")
	@ApiResponse(responseCode = "400", description = "그룹장은 나갈 수 없음 (GROUP_OWNER_CANNOT_LEAVE)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "그룹 없음 (GROUP_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@DeleteMapping("/groups/{groupId}/members/me")
	public BaseResponse<Void> deleteMyMembership(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long groupId) {
		groupService.removeMyMembership(authUser.userId(), groupId);
		return BaseResponse.ok("그룹에서 나갔습니다.");
	}

	@Operation(summary = "멤버 내보내기", description = "그룹장이 멤버를 내보낸다. 내보낸 사람은 같은 그룹에 다시 들어올 수 없다.")
	@ApiResponse(responseCode = "200", description = "내보내기 성공")
	@ApiResponse(responseCode = "400", description = "그룹장은 내보낼 수 없음 (GROUP_CANNOT_REMOVE_OWNER)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "403", description = "그룹장이 아님 (GROUP_NOT_OWNER)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "그룹 없음 (GROUP_NOT_FOUND), 멤버가 아님 (GROUP_MEMBER_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@DeleteMapping("/groups/{groupId}/members/{userId}")
	public BaseResponse<Void> deleteGroupMember(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long groupId,
			@PathVariable Long userId
	) {
		groupService.removeGroupMember(authUser.userId(), groupId, userId);
		return BaseResponse.ok("멤버를 내보냈습니다.");
	}

	@Operation(summary = "그룹 코드 미리보기", description = "그룹 코드로 들어가기 전에 그룹 이름과 인원을 조회한다(\"'우리 스터디'에 들어갈까요?\"). 들어갈 수 없으면 들어가기와 같은 오류를 돌려준다. 대소문자는 구분하지 않는다. 틀린 코드를 10분에 10번 넘게 넣으면 잠시 막는다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "403", description = "내보내진 사람 (GROUP_BANNED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "코드가 바뀌었거나 없거나 삭제된 그룹 (GROUP_INVITE_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "409", description = "이미 멤버 (GROUP_ALREADY_MEMBER), 인원 초과 (GROUP_FULL), 내 그룹이 이미 10개 (GROUP_LIMIT_EXCEEDED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "429", description = "틀린 코드를 너무 많이 넣음 (GROUP_TOO_MANY_INVITE_ATTEMPTS)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping("/group-invites/{inviteCode}")
	public BaseResponse<GroupInviteFindResponse> readGroupInvite(@AuthenticationPrincipal AuthUser authUser, @PathVariable String inviteCode) {
		return BaseResponse.ok("그룹 코드를 확인했습니다.", groupService.findGroupInvite(authUser.userId(), inviteCode));
	}

	@Operation(summary = "그룹 코드로 들어가기", description = "그룹 코드나 초대 링크로 그룹에 들어간다. 앱이 없거나 가입 전이면 앱이 코드를 들고 있다가 가입을 마친 뒤 호출한다.")
	@ApiResponse(responseCode = "200", description = "들어가기 성공. 그룹 정보 반환")
	@ApiResponse(responseCode = "403", description = "내보내진 사람 (GROUP_BANNED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "코드가 바뀌었거나 없거나 삭제된 그룹 (GROUP_INVITE_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "409", description = "이미 멤버 (GROUP_ALREADY_MEMBER), 인원 초과 (GROUP_FULL), 내 그룹이 이미 10개 (GROUP_LIMIT_EXCEEDED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "429", description = "틀린 코드를 너무 많이 넣음 (GROUP_TOO_MANY_INVITE_ATTEMPTS)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/group-invites/{inviteCode}/join")
	public BaseResponse<GroupFindResponse> processGroupJoin(@AuthenticationPrincipal AuthUser authUser, @PathVariable String inviteCode) {
		return BaseResponse.ok("그룹에 들어갔습니다.", groupService.handleGroupJoin(authUser.userId(), inviteCode));
	}

}
