package com.deary.server.domain.ai.entity;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * AI 교정 결과에 보일 AI 프로필. 지금은 사용자 소유만 있고, 그룹 AI는 그룹 기능에서 추가한다.
 */
@Getter
@Entity
@Table(name = "ai_profiles")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiProfile extends BaseTimeEntity {

	public static final String DEFAULT_NAME = "Deary";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "name", nullable = false, length = 20)
	private String name;

	@Column(name = "image_path")
	private String imagePath;

	@Enumerated(EnumType.STRING)
	@Column(name = "tone", nullable = false, length = 10)
	private AiTone tone;

	@Column(name = "custom_tone", length = 50)
	private String customTone;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private User user;

	private AiProfile(User user) {
		this.user = user;
	}

	public static AiProfile create(User user, AiProfileInfo info) {
		AiProfile profile = new AiProfile(user);
		profile.modify(info);
		return profile;
	}

	public void modify(AiProfileInfo info) {
		this.name = info.name();
		this.imagePath = info.imagePath();
		this.tone = info.tone();
		this.customTone = info.tone() == AiTone.CUSTOM ? info.customTone() : null;
	}

}
