package com.deary.server.domain.notification.entity;

/**
 * 알림함에 쌓는 알림 종류. 앱은 종류와 함께 내려간 ID로 알림을 눌렀을 때 열 화면을 정한다.
 */
public enum NotificationType {

	/** 내 기록에 교정이 도착함. 사람 교정이면 actor, AI 교정이면 aiName */
	CORRECTION,
	/** 내 교정에 고마워요가 도착함 */
	CORRECTION_REACTION,
	/** 내 기록에 댓글이 달림 */
	COMMENT,
	/** 내 댓글에 답글이 달림 */
	COMMENT_REPLY,
	/** 내 그룹에 새 기록이 올라옴 */
	GROUP_DIARY,
	/** 내 기록의 AI 교정이 실패함 */
	AI_CORRECTION_FAILED,
	/** 교정을 기다리는 내 기록에 AI 교정을 받아 보라는 안내 */
	AI_NUDGE,
	/** 운영자 공지·광고 푸시 */
	ANNOUNCEMENT,
	/** 쪽지가 도착함. actor가 보낸 사람이다 */
	MESSAGE

}
