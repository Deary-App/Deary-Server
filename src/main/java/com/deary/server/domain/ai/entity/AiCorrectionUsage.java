package com.deary.server.domain.ai.entity;

import com.deary.server.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * AI 교정 한 번(실패 후 다시 시도 포함)의 사용 기록. 기록(일기)을 지워도 남아 하루 횟수에서 빠지지 않는다.
 * 공급자가 응답을 돌려준 호출만 callCount로 세고, 한 번도 응답하지 않고 끝나면(API 오류) 하루 횟수에서 뺀다.
 */
@Getter
@Entity
@Table(name = "ai_correction_usages")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiCorrectionUsage extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "correction_request_id", nullable = false)
	private Long correctionRequestId;

	@Column(name = "usage_date", nullable = false)
	private LocalDate usageDate;

	@Column(name = "call_count", nullable = false)
	private int callCount;

	@Column(name = "ended_at")
	private Instant endedAt;

	public static AiCorrectionUsage start(Long userId, Long correctionRequestId, LocalDate usageDate) {
		AiCorrectionUsage usage = new AiCorrectionUsage();
		usage.userId = userId;
		usage.correctionRequestId = correctionRequestId;
		usage.usageDate = usageDate;
		return usage;
	}

	public void recordCall() {
		this.callCount++;
	}

	public void end(Instant now) {
		if (endedAt == null) {
			this.endedAt = now;
		}
	}

}
