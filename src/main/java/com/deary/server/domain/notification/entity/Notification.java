package com.deary.server.domain.notification.entity;

import com.deary.server.domain.push.entity.PushLanguage;
import com.deary.server.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 알림함의 알림 한 건. 문구는 저장하지 않고 종류와 대상 ID만 남긴다. 관련 데이터가 지워지면 DB가 함께 지운다.
 */
@Getter
@Entity
@Table(name = "notifications")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(name = "type", nullable = false, length = 30)
	private NotificationType type;

	@Column(name = "actor_id")
	private Long actorId;

	@Column(name = "diary_id")
	private Long diaryId;

	@Column(name = "comment_id")
	private Long commentId;

	@Column(name = "correction_id")
	private Long correctionId;

	@Column(name = "group_id")
	private Long groupId;

	@Column(name = "message_id")
	private Long messageId;

	@Column(name = "admin_push_notification_id")
	private Long adminPushNotificationId;

	@Enumerated(EnumType.STRING)
	@Column(name = "language", length = 2)
	private PushLanguage language;

	@Column(name = "read_at")
	private Instant readAt;

	private Notification(Long userId, NotificationType type, Long actorId, Long diaryId, Long commentId,
			Long correctionId, Long groupId) {
		this.userId = userId;
		this.type = type;
		this.actorId = actorId;
		this.diaryId = diaryId;
		this.commentId = commentId;
		this.correctionId = correctionId;
		this.groupId = groupId;
	}

	/**
	 * 교정 도착. AI 교정이면 actorId가 없다.
	 */
	public static Notification createCorrection(Long userId, Long actorId, Long diaryId, Long correctionId) {
		return new Notification(userId, NotificationType.CORRECTION, actorId, diaryId, null, correctionId, null);
	}

	public static Notification createCorrectionReaction(Long userId, Long actorId, Long diaryId) {
		return new Notification(userId, NotificationType.CORRECTION_REACTION, actorId, diaryId, null, null, null);
	}

	/**
	 * 운영자 공지·광고. 받은 기기 언어의 문구를 보여 주도록 언어를 함께 남긴다.
	 */
	public static Notification createAnnouncement(Long userId, Long adminPushNotificationId, PushLanguage language) {
		Notification notification = new Notification(userId, NotificationType.ANNOUNCEMENT, null, null, null, null, null);
		notification.adminPushNotificationId = adminPushNotificationId;
		notification.language = language;
		return notification;
	}

	public static Notification createAiCorrectionFailed(Long userId, Long diaryId) {
		return new Notification(userId, NotificationType.AI_CORRECTION_FAILED, null, diaryId, null, null, null);
	}

	public static Notification createAiNudge(Long userId, Long diaryId) {
		return new Notification(userId, NotificationType.AI_NUDGE, null, diaryId, null, null, null);
	}

	public static Notification createComment(Long userId, Long actorId, Long diaryId, Long commentId) {
		return new Notification(userId, NotificationType.COMMENT, actorId, diaryId, commentId, null, null);
	}

	/**
	 * 내 댓글에 답글이 달림. commentId는 답글 ID다.
	 */
	public static Notification createCommentReply(Long userId, Long actorId, Long diaryId, Long commentId) {
		return new Notification(userId, NotificationType.COMMENT_REPLY, actorId, diaryId, commentId, null, null);
	}

	/**
	 * 내 그룹에 새 기록이 올라옴. 여러 그룹에 공개돼도 한 사람에게 한 건이고 groupId는 알린 그룹이다.
	 */
	public static Notification createGroupDiary(Long userId, Long actorId, Long diaryId, Long groupId) {
		return new Notification(userId, NotificationType.GROUP_DIARY, actorId, diaryId, null, null, groupId);
	}

	/**
	 * 쪽지 도착. actorId는 보낸 사람이다.
	 */
	public static Notification createMessage(Long userId, Long actorId, Long messageId) {
		Notification notification = new Notification(userId, NotificationType.MESSAGE, actorId, null, null, null, null);
		notification.messageId = messageId;
		return notification;
	}

	public boolean isRead() {
		return readAt != null;
	}

}
