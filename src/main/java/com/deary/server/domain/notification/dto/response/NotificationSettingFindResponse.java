package com.deary.server.domain.notification.dto.response;

import com.deary.server.domain.notification.entity.NotificationSetting;
import io.swagger.v3.oas.annotations.media.Schema;

public record NotificationSettingFindResponse(
		@Schema(description = "교정 도착·고마워요 푸시")
		boolean correction,
		@Schema(description = "내 기록에 댓글 푸시")
		boolean comment,
		@Schema(description = "내 댓글에 답글 푸시")
		boolean commentReply
) {

	public static NotificationSettingFindResponse from(NotificationSetting setting) {
		return new NotificationSettingFindResponse(
				setting.isCorrection(), setting.isComment(), setting.isCommentReply());
	}

}
