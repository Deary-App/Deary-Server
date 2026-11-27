package com.deary.server.domain.push.dto.request;

import com.deary.server.domain.push.entity.AdminPushTargetType;
import com.deary.server.domain.push.entity.PushLanguage;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record AdminPushSaveRequest(
		@Schema(description = "작성할 때마다 새로 만드는 값(UUID 등). 같은 값으로 다시 보내면 새로 보내지 않고 처음 기록을 돌려준다",
				example = "3f1c2a7e-8a3b-4f5d-9c1e-2b7d6a4e9f10")
		@NotBlank(message = "요청 키를 보내 주세요.")
		@Size(max = 64, message = "요청 키는 64자 이하여야 합니다.")
		@Pattern(regexp = "^[A-Za-z0-9-]+$", message = "요청 키는 영문·숫자·하이픈만 쓸 수 있습니다.")
		String requestKey,

		@Schema(description = "받을 사람: ALL(모두), USERS(userIds), GROUP(groupId의 멤버)", example = "ALL")
		@NotNull(message = "받을 사람을 선택해 주세요.")
		AdminPushTargetType targetType,

		@Schema(description = "USERS일 때 받을 사용자 ID")
		@Size(max = 1000, message = "사용자 ID는 1000개까지 입력할 수 있습니다.")
		List<@NotNull(message = "사용자 ID를 비워 둘 수 없습니다.") @Positive(message = "사용자 ID는 양수여야 합니다.") Long> userIds,

		@Schema(description = "GROUP일 때 받을 그룹 ID", example = "1")
		@Positive(message = "그룹 ID는 양수여야 합니다.")
		Long groupId,

		@Schema(description = "광고성 알림 여부. true면 광고성 정보 알림(ADVERTISING)에 동의한 사람에게만, 한국 시간 8시~21시에만 보내고 제목에 (광고)와 본문에 수신 거부 방법을 붙인다",
				example = "false")
		boolean advertising,

		@Schema(description = "알림을 눌렀을 때 열 링크. 비우면 앱만 연다. https:// 또는 앱 스킴(deary…://)만 쓸 수 있다",
				example = "https://deary.app/notice/1")
		@Size(max = 500, message = "링크는 500자 이하여야 합니다.")
		@Pattern(regexp = "^(https://|deary[a-z0-9-]*://)\\S+$", message = "링크는 https:// 또는 앱 스킴(deary://)으로 시작해야 합니다.")
		String link,

		@Schema(description = "언어별 문구. 문구를 쓴 언어의 기기에만 보낸다")
		@NotEmpty(message = "문구를 하나 이상 입력해 주세요.")
		@Size(max = 3, message = "문구는 언어마다 하나씩, 3개까지 입력할 수 있습니다.")
		List<@NotNull(message = "문구를 비워 둘 수 없습니다.") @Valid Message> messages
) {

	public record Message(
			@Schema(description = "문구 언어(기기 언어)", example = "KO")
			@NotNull(message = "문구 언어를 선택해 주세요.")
			PushLanguage language,

			@Schema(description = "알림 제목", example = "새 기능이 나왔어요")
			@NotBlank(message = "제목을 입력해 주세요.")
			@Size(max = 90, message = "제목은 90자 이하로 입력해 주세요.")
			String title,

			@Schema(description = "알림 본문", example = "이제 그룹에서 AI 교정을 받을 수 있어요.")
			@NotBlank(message = "본문을 입력해 주세요.")
			@Size(max = 400, message = "본문은 400자 이하로 입력해 주세요.")
			String body
	) {
	}

}
