package com.deary.server.domain.notification.entity;

import com.deary.server.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 알림 종류별 푸시 수신 설정. 행이 없으면 모두 켜진 것으로 본다. 꺼도 알림함에는 쌓이고 푸시만 보내지 않는다.
 * 그룹 새 기록 알림은 여기 전체 설정과 그룹마다 정한 설정이 모두 켜져 있어야 푸시한다.
 */
@Getter
@Entity
@Table(name = "notification_settings")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationSetting extends BaseTimeEntity {

	@Id
	@Column(name = "user_id")
	private Long userId;

	@Column(name = "correction", nullable = false)
	private boolean correction;

	@Column(name = "comment", nullable = false)
	private boolean comment;

	@Column(name = "comment_reply", nullable = false)
	private boolean commentReply;

	@Column(name = "group_diary", nullable = false)
	private boolean groupDiary;

	@Column(name = "message", nullable = false)
	private boolean message;

	private NotificationSetting(Long userId) {
		this.userId = userId;
		this.correction = true;
		this.comment = true;
		this.commentReply = true;
		this.groupDiary = true;
		this.message = true;
	}

	public static NotificationSetting createDefault(Long userId) {
		return new NotificationSetting(userId);
	}

	public void modify(boolean correction, boolean comment, boolean commentReply, boolean groupDiary, boolean message) {
		this.correction = correction;
		this.comment = comment;
		this.commentReply = commentReply;
		this.groupDiary = groupDiary;
		this.message = message;
	}

	/**
	 * 이 종류의 푸시를 받는지. 고마워요는 교정 설정을 따른다. 그룹 새 기록은 전체 설정을 보고, 그룹마다 정한 설정은 따로 확인한다.
	 * 쪽지는 쪽지 설정을 따른다. AI 교정 실패·안내는 끌 수 없어 여기서는 막지 않는다.
	 */
	public boolean allowsPush(NotificationType type) {
		return switch (type) {
			case CORRECTION, CORRECTION_REACTION -> correction;
			case COMMENT -> comment;
			case COMMENT_REPLY -> commentReply;
			case GROUP_DIARY -> groupDiary;
			case MESSAGE -> message;
			case AI_CORRECTION_FAILED, AI_NUDGE, ANNOUNCEMENT -> true;
		};
	}

}
