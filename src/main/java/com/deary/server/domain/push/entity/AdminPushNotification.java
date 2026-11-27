package com.deary.server.domain.push.entity;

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
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 운영자가 직접 보낸 푸시 한 건의 기록. 언어별 문구는 입력한 언어만 채운다.
 */
@Getter
@Entity
@Table(name = "admin_push_notifications")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminPushNotification extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "request_key", nullable = false, unique = true, length = 64)
	private String requestKey;

	@Enumerated(EnumType.STRING)
	@Column(name = "target_type", nullable = false, length = 20)
	private AdminPushTargetType targetType;

	@Column(name = "target_user_ids", columnDefinition = "bigint[]")
	private Long[] targetUserIds;

	@Column(name = "target_group_id")
	private Long targetGroupId;

	@Column(name = "advertising", nullable = false)
	private boolean advertising;

	@Column(name = "link", length = 500)
	private String link;

	@Column(name = "title_ko", length = 100)
	private String titleKo;

	@Column(name = "body_ko", length = 500)
	private String bodyKo;

	@Column(name = "title_ja", length = 100)
	private String titleJa;

	@Column(name = "body_ja", length = 500)
	private String bodyJa;

	@Column(name = "title_en", length = 100)
	private String titleEn;

	@Column(name = "body_en", length = 500)
	private String bodyEn;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private AdminPushStatus status;

	@Column(name = "recipient_count", nullable = false)
	private int recipientCount;

	@Column(name = "device_count", nullable = false)
	private int deviceCount;

	@Column(name = "accepted_count", nullable = false)
	private int acceptedCount;

	@Column(name = "expired_count", nullable = false)
	private int expiredCount;

	@Column(name = "failed_count", nullable = false)
	private int failedCount;

	@Column(name = "sent_at")
	private Instant sentAt;

	public static AdminPushNotification create(String requestKey, AdminPushTargetType targetType,
			List<Long> targetUserIds, Long targetGroupId, boolean advertising, String link) {
		AdminPushNotification notification = new AdminPushNotification();
		notification.requestKey = requestKey;
		notification.targetType = targetType;
		notification.targetUserIds = targetUserIds == null ? null : targetUserIds.toArray(Long[]::new);
		notification.targetGroupId = targetGroupId;
		notification.advertising = advertising;
		notification.link = link;
		notification.status = AdminPushStatus.SENDING;
		return notification;
	}

	public void putMessage(PushLanguage language, String title, String body) {
		switch (language) {
			case KO -> {
				this.titleKo = title;
				this.bodyKo = body;
			}
			case JA -> {
				this.titleJa = title;
				this.bodyJa = body;
			}
			case EN -> {
				this.titleEn = title;
				this.bodyEn = body;
			}
		}
	}

	/**
	 * 입력한 언어의 제목. 그 언어 문구를 쓰지 않았으면 null이다.
	 */
	public String title(PushLanguage language) {
		return switch (language) {
			case KO -> titleKo;
			case JA -> titleJa;
			case EN -> titleEn;
		};
	}

	public String body(PushLanguage language) {
		return switch (language) {
			case KO -> bodyKo;
			case JA -> bodyJa;
			case EN -> bodyEn;
		};
	}

	public List<PushLanguage> languages() {
		return List.of(PushLanguage.values()).stream()
				.filter(language -> title(language) != null)
				.toList();
	}

	public List<Long> targetUserIdList() {
		return targetUserIds == null ? List.of() : List.of(targetUserIds);
	}

	public void complete(int recipientCount, int deviceCount, int acceptedCount, int expiredCount, int failedCount,
			Instant now) {
		this.status = AdminPushStatus.SENT;
		this.recipientCount = recipientCount;
		this.deviceCount = deviceCount;
		this.acceptedCount = acceptedCount;
		this.expiredCount = expiredCount;
		this.failedCount = failedCount;
		this.sentAt = now;
	}

	public void fail(Instant now) {
		this.status = AdminPushStatus.FAILED;
		this.sentAt = now;
	}

}
