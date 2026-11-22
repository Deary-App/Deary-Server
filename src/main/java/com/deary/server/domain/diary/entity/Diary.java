package com.deary.server.domain.diary.entity;

import com.deary.server.domain.group.entity.Group;
import com.deary.server.domain.profile.entity.Language;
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
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "diaries")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Diary extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "diary_date", nullable = false)
	private LocalDate diaryDate;

	@Column(name = "title", nullable = false, length = 80)
	private String title;

	@Column(name = "content", nullable = false, length = 2000)
	private String content;

	@Column(name = "language", nullable = false, length = 2)
	private Language language;

	@Column(name = "hidden_at")
	private Instant hiddenAt;

	// true면 전체 공개, false면 나만 보기
	@Column(name = "is_public", nullable = false)
	private boolean isPublic;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@OrderBy("sortOrder asc")
	@OneToMany(mappedBy = "diary", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<DiaryPhoto> photos = new ArrayList<>();

	@OrderBy("sentenceIndex asc")
	@OneToMany(mappedBy = "diary", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<DiarySentence> sentences = new ArrayList<>();

	@OneToMany(mappedBy = "diary", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<DiaryGroup> diaryGroups = new ArrayList<>();

	private Diary(User user, LocalDate diaryDate, String title, String content, Language language, boolean isPublic) {
		this.user = user;
		this.diaryDate = diaryDate;
		this.title = title;
		this.content = content;
		this.language = language;
		this.isPublic = isPublic;
	}

	public static Diary create(User user, LocalDate diaryDate, String title, String content, Language language) {
		return create(user, diaryDate, title, content, language, true);
	}

	public static Diary create(User user, LocalDate diaryDate, String title, String content, Language language,
			boolean isPublic) {
		return new Diary(user, diaryDate, title, content, language, isPublic);
	}

	/**
	 * 공개 범위를 정한다. 전체 공개와 그룹 여러 개를 함께 고를 수 있고, 둘 다 없으면 나만 보기다.
	 */
	public void changeAudience(boolean isPublic, Collection<Group> groups) {
		this.isPublic = isPublic;
		Set<Long> groupIds = groups.stream().map(Group::getId).collect(Collectors.toSet());
		diaryGroups.removeIf(diaryGroup -> !groupIds.contains(diaryGroup.getGroupId()));
		Set<Long> existing = groupIds();
		groups.stream()
				.filter(group -> !existing.contains(group.getId()))
				.forEach(group -> diaryGroups.add(DiaryGroup.create(this, group)));
	}

	/**
	 * 그룹을 나가거나 내보내지거나 그룹이 삭제되면 그 그룹 공개를 뺀다. 남은 범위가 없으면 나만 보기가 된다.
	 */
	public void removeGroup(Long groupId) {
		diaryGroups.removeIf(diaryGroup -> diaryGroup.getGroupId().equals(groupId));
	}

	public Set<Long> groupIds() {
		return diaryGroups.stream().map(DiaryGroup::getGroupId).collect(Collectors.toSet());
	}

	/**
	 * 나만 보기. 작성자만 보고, 사람 교정 없이 AI가 바로 교정한다.
	 */
	public boolean isPrivate() {
		return !isPublic && diaryGroups.isEmpty();
	}

	/**
	 * 그룹 하나에만 공개한 기록이면 그 그룹. 이 기록의 AI 교정은 그 그룹 AI로 보인다.
	 */
	public Optional<Long> findOnlyGroupId() {
		if (isPublic || diaryGroups.size() != 1) {
			return Optional.empty();
		}
		return Optional.of(diaryGroups.getFirst().getGroupId());
	}

	public void addPhoto(String storagePath, DiaryPhoto.Layout layout) {
		photos.add(DiaryPhoto.create(this, storagePath, photos.size(), layout));
	}

	public void addSentence(String sentence) {
		sentences.add(DiarySentence.create(this, sentences.size(), sentence));
	}

	public boolean isWrittenBy(Long userId) {
		return user.getId().equals(userId);
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	/**
	 * 이 사람이 볼 수 있는지. 보기 권한은 여기 한 곳에서 정하고(DiaryVisibilityService가 viewer의 그룹을 채워 부른다),
	 * 목록 조회는 DiaryRepository의 같은 조건을 쓴다. 작성자는 항상 보고, 다른 사람은 운영자가 숨기지 않았고 작성자가
	 * 정지되지 않았으며, 전체 공개이거나 내가 멤버인 그룹에 공개됐을 때만 본다.
	 * 차단 관계와 내가 신고한 기록은 호출하는 쪽에서 따로 뺀다.
	 *
	 * @param viewerGroupIds 보는 사람이 멤버인 그룹
	 */
	public boolean isVisibleTo(Long viewerId, Set<Long> viewerGroupIds) {
		if (isWrittenBy(viewerId)) {
			return true;
		}
		if (isHidden() || user.isSuspended()) {
			return false;
		}
		return isPublic || diaryGroups.stream().anyMatch(diaryGroup -> viewerGroupIds.contains(diaryGroup.getGroupId()));
	}

	public void hide(Instant now) {
		if (hiddenAt == null) {
			hiddenAt = now;
		}
	}

	public void unhide() {
		hiddenAt = null;
	}

}
