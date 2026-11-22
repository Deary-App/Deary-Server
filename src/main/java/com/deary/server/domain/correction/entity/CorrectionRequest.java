package com.deary.server.domain.correction.entity;

import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.user.entity.User;
import com.deary.server.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "correction_requests")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CorrectionRequest extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private CorrectionRequestStatus status;

	@Column(name = "claim_expires_at")
	private Instant claimExpiresAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	@Column(name = "ai_due_at")
	private Instant aiDueAt;

	@Column(name = "ai_attempt_count", nullable = false)
	private int aiAttemptCount;

	@Column(name = "ai_failed_at")
	private Instant aiFailedAt;

	@Column(name = "ai_failure_notified_at")
	private Instant aiFailureNotifiedAt;

	@Column(name = "ai_requested_at")
	private Instant aiRequestedAt;

	@Version
	@Column(name = "version", nullable = false)
	private Long version;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "diary_id", nullable = false, unique = true)
	private Diary diary;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "claimed_by")
	private User claimedBy;

	private CorrectionRequest(Diary diary) {
		this.diary = diary;
		this.status = CorrectionRequestStatus.OPEN;
	}

	public static CorrectionRequest open(Diary diary) {
		return new CorrectionRequest(diary);
	}

	public void claim(User corrector, Instant expiresAt) {
		this.status = CorrectionRequestStatus.CLAIMED;
		this.claimedBy = corrector;
		this.claimExpiresAt = expiresAt;
	}

	public void release() {
		this.status = CorrectionRequestStatus.OPEN;
		this.claimedBy = null;
		this.claimExpiresAt = null;
	}

	public void complete(Instant now) {
		this.status = CorrectionRequestStatus.COMPLETED;
		this.completedAt = now;
		this.claimedBy = null;
		this.claimExpiresAt = null;
		this.aiDueAt = null;
	}

	/**
	 * 이 시각이 지나도 교정이 없으면 AI가 교정한다. null이면 AI 교정 예정이 없다.
	 */
	public void scheduleAi(Instant dueAt) {
		this.aiDueAt = dueAt;
	}

	/**
	 * AI가 교정을 맡는다. 맡은 사람(claimedBy)이 비어 있는 선점이라 사람에게는 "교정 중"으로 보인다.
	 */
	public void claimForAi(Instant expiresAt) {
		this.status = CorrectionRequestStatus.CLAIMED;
		this.claimedBy = null;
		this.claimExpiresAt = expiresAt;
		this.aiAttemptCount++;
	}

	/**
	 * 하루 횟수에 세는 AI 교정을 지금 요청한다(AI에게 바로 받기 등). 전에 실패했어도 처음부터 다시 시도한다.
	 */
	public void requestAiNow(Instant now, Instant expiresAt) {
		this.aiRequestedAt = now;
		this.aiDueAt = now;
		this.aiFailedAt = null;
		this.aiFailureNotifiedAt = null;
		this.aiAttemptCount = 0;
		claimForAi(expiresAt);
	}

	public boolean isAiCorrectingAt(Instant now) {
		return isClaimedByAi() && isClaimActiveAt(now);
	}

	public boolean isClaimedByAi() {
		return status == CorrectionRequestStatus.CLAIMED && claimedBy == null;
	}

	/**
	 * AI 교정이 실패해 잠시 뒤 다시 시도한다. 그동안은 사람도 맡을 수 있다.
	 */
	public void retryAiAt(Instant dueAt) {
		release();
		this.aiDueAt = dueAt;
	}

	/**
	 * 다시 시도해도 AI 교정이 안 되면 사람 교정을 기다리는 상태로 돌린다.
	 */
	public void failAi(Instant now) {
		release();
		this.aiDueAt = null;
		this.aiFailedAt = now;
		this.aiFailureNotifiedAt = null;
	}

	public void markAiFailureNotified(Instant now) {
		if (aiFailedAt != null && aiFailureNotifiedAt == null) {
			this.aiFailureNotifiedAt = now;
		}
	}

	public boolean isAiFailed() {
		return aiFailedAt != null && status != CorrectionRequestStatus.COMPLETED;
	}

	public void reopen() {
		this.status = CorrectionRequestStatus.OPEN;
		this.completedAt = null;
		this.claimedBy = null;
		this.claimExpiresAt = null;
	}

	public boolean isClaimedActiveBy(Long userId, Instant now) {
		return isClaimActiveAt(now) && claimedBy != null && claimedBy.getId().equals(userId);
	}

	public CorrectionProgress progressAt(Instant now) {
		if (status == CorrectionRequestStatus.COMPLETED) {
			return CorrectionProgress.COMPLETED;
		}
		if (isClaimActiveAt(now)) {
			return CorrectionProgress.IN_PROGRESS;
		}
		return CorrectionProgress.WAITING;
	}

	public boolean isCorrectableBy(Long userId, Instant now) {
		if (status == CorrectionRequestStatus.COMPLETED) {
			return false;
		}
		return !isClaimActiveAt(now) || (claimedBy != null && claimedBy.getId().equals(userId));
	}

	public boolean isClaimActiveAt(Instant now) {
		return status == CorrectionRequestStatus.CLAIMED && claimExpiresAt != null && claimExpiresAt.isAfter(now);
	}

}
