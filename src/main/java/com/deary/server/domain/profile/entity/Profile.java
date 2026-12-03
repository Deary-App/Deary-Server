package com.deary.server.domain.profile.entity;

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
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "profiles")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Profile extends BaseTimeEntity {

	@Id
	@Column(name = "user_id")
	private Long userId;

	@Column(name = "nickname", nullable = false, length = 20)
	private String nickname;

	@Column(name = "birth_date", nullable = false)
	private LocalDate birthDate;

	@Column(name = "nationality", nullable = false, length = 2)
	private String nationality;

	@Column(name = "native_language", nullable = false, length = 2)
	private Language nativeLanguage;

	@Column(name = "learning_language", nullable = false, length = 2)
	private Language learningLanguage;

	@Enumerated(EnumType.STRING)
	@Column(name = "learning_level", nullable = false, length = 10)
	private LearningLevel learningLevel;

	@Enumerated(EnumType.STRING)
	@Column(name = "gender", nullable = false, length = 15)
	private Gender gender;

	@Column(name = "profile_image_path")
	private String profileImagePath;

	@Column(name = "profile_image_hidden_at")
	private Instant profileImageHiddenAt;

	@Column(name = "bio", length = 50)
	private String bio;

	@Column(name = "bio_hidden_at")
	private Instant bioHiddenAt;

	@Version
	@Column(name = "version", nullable = false)
	private Long version;

	@MapsId
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id")
	private User user;

	private Profile(User user, ProfileInfo info) {
		this.user = user;
		apply(info);
	}

	public static Profile create(User user, ProfileInfo info) {
		return new Profile(user, info);
	}

	public void modify(ProfileInfo info) {
		apply(info);
	}

	public boolean isProfileImageHidden() {
		return profileImageHiddenAt != null;
	}

	public void hideProfileImage(Instant now) {
		if (profileImageHiddenAt == null) {
			profileImageHiddenAt = now;
		}
	}

	public void unhideProfileImage() {
		profileImageHiddenAt = null;
	}

	/**
	 * 자기소개를 바꾼다. 바꾸면 이전 자기소개의 숨김은 풀리고 새 글을 다시 검수한다.
	 */
	public void modifyBio(String bio) {
		if (!Objects.equals(this.bio, bio)) {
			this.bioHiddenAt = null;
		}
		this.bio = bio;
	}

	public boolean isBioHidden() {
		return bioHiddenAt != null;
	}

	public void hideBio(Instant now) {
		if (bioHiddenAt == null) {
			bioHiddenAt = now;
		}
	}

	public void unhideBio() {
		bioHiddenAt = null;
	}

	/**
	 * 다른 사람에게 보여 줄 자기소개. 숨겨졌으면 없다.
	 */
	public String publicBio() {
		return isBioHidden() ? null : bio;
	}

	private void apply(ProfileInfo info) {
		if (!Objects.equals(this.profileImagePath, info.profileImagePath())) {
			// 새 사진으로 바꾸면 운영자가 내린 이전 사진의 숨김은 풀린다
			this.profileImageHiddenAt = null;
		}
		this.nickname = info.nickname();
		this.birthDate = info.birthDate();
		this.nationality = info.nationality();
		this.nativeLanguage = info.nativeLanguage();
		this.learningLanguage = info.learningLanguage();
		this.learningLevel = info.learningLevel();
		this.gender = info.gender();
		this.profileImagePath = info.profileImagePath();
	}

	public record ProfileInfo(
			String nickname,
			LocalDate birthDate,
			String nationality,
			Language nativeLanguage,
			Language learningLanguage,
			LearningLevel learningLevel,
			Gender gender,
			String profileImagePath
	) {
	}

}
