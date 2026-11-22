package com.deary.server.domain.ai.entity;

import com.deary.server.domain.user.entity.User;
import com.deary.server.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * AI 교정 설정. 켜짐 여부는 AI_CORRECTION 약관 동의가 기준이라 여기에는 기다리는 시간만 둔다.
 */
@Getter
@Entity
@Table(name = "ai_correction_settings")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiCorrectionSetting extends BaseTimeEntity {

	@Id
	@Column(name = "user_id")
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(name = "waiting_time", nullable = false, length = 10)
	private AiWaitingTime waitingTime;

	@Column(name = "nudge_sent_at")
	private Instant nudgeSentAt;

	@MapsId
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id")
	private User user;

	private AiCorrectionSetting(User user, AiWaitingTime waitingTime) {
		this.user = user;
		this.waitingTime = waitingTime;
	}

	public static AiCorrectionSetting create(User user, AiWaitingTime waitingTime) {
		return new AiCorrectionSetting(user, waitingTime);
	}

	public void modifyWaitingTime(AiWaitingTime waitingTime) {
		this.waitingTime = waitingTime;
	}

	public boolean isNudgeSent() {
		return nudgeSentAt != null;
	}

	public void markNudgeSent(Instant now) {
		this.nudgeSentAt = now;
	}

}
