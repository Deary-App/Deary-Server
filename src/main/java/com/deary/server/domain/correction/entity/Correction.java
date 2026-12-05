package com.deary.server.domain.correction.entity;

import com.deary.server.domain.diary.entity.DiarySentence;
import com.deary.server.domain.user.entity.User;
import com.deary.server.global.entity.BaseTimeEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "corrections")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Correction extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "comment", nullable = false, length = 1000)
	private String comment;

	@Column(name = "read_at")
	private Instant readAt;

	@Column(name = "hidden_at")
	private Instant hiddenAt;

	// 사람 교정의 별을 프로필 보관함에 옮긴 시각. 비어 있으면 아직 옮기지 않은 별이다.
	// 별 옮기기 쿼리로만 바꾸므로, 다른 저장이 조회 시점의 값으로 덮어쓰지 않게 일반 UPDATE에서 뺀다.
	@Column(name = "star_collected_at", updatable = false)
	private Instant starCollectedAt;

	@Column(name = "ai", nullable = false)
	private boolean ai;

	// 그룹 하나에만 공개한 기록을 그룹 AI가 교정했으면 그 그룹. 멤버 모두에게 그룹 AI로 보인다.
	@Column(name = "ai_group_id")
	private Long aiGroupId;

	// AI 교정이면 교정한 시점의 AI 이름·사진. 비어 있으면(이 값을 저장하기 전 교정) 현재 AI 프로필로 보인다.
	@Column(name = "ai_name", length = 20)
	private String aiName;

	// 기본 사진이거나 운영자가 내린 사진이면 비어 있다.
	@Column(name = "ai_image_path")
	private String aiImagePath;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "request_id", nullable = false, unique = true)
	private CorrectionRequest request;

	// AI 교정이면 비어 있다.
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "corrector_id")
	private User corrector;

	@OneToMany(mappedBy = "correction", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<CorrectionItem> items = new ArrayList<>();

	private Correction(CorrectionRequest request, User corrector, String comment) {
		this.request = request;
		this.corrector = corrector;
		this.comment = comment;
	}

	public static Correction create(CorrectionRequest request, User corrector, String comment) {
		return new Correction(request, corrector, comment);
	}

	public static Correction createByAi(CorrectionRequest request, String comment, Long aiGroupId, String aiName,
			String aiImagePath) {
		Correction correction = new Correction(request, null, comment);
		correction.ai = true;
		correction.aiGroupId = aiGroupId;
		correction.aiName = aiName;
		correction.aiImagePath = aiImagePath;
		return correction;
	}

	public Long getCorrectorId() {
		return corrector == null ? null : corrector.getId();
	}

	public void addItem(DiarySentence sentence, boolean changed,
			String correctedContent, String reason) {
		items.add(CorrectionItem.create(this, sentence, changed, correctedContent, reason));
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	/**
	 * 운영자가 숨긴 교정과 정지된 사용자의 교정은 교정한 본인에게만 보인다. AI 교정은 숨긴 경우에만 가린다.
	 */
	public boolean isVisibleTo(Long viewerId) {
		if (ai) {
			return !isHidden();
		}
		return corrector.getId().equals(viewerId) || (!isHidden() && !corrector.isSuspended());
	}

	public void hide(Instant now) {
		if (hiddenAt == null) {
			hiddenAt = now;
		}
	}

	public void unhide() {
		hiddenAt = null;
	}

	public void markRead(Instant now) {
		if (readAt == null) {
			readAt = now;
		}
	}

}
