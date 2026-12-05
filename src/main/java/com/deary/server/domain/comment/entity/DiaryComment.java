package com.deary.server.domain.comment.entity;

import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.user.entity.User;
import com.deary.server.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "diary_comments")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DiaryComment extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "content", nullable = false, length = 200)
	private String content;

	@Column(name = "hidden_at")
	private Instant hiddenAt;

	/**
	 * 답글이 있는 원댓글을 지우면 자리만 남기고 본문을 비운다.
	 */
	@Column(name = "deleted_at")
	private Instant deletedAt;

	/**
	 * 답글이면 원댓글. 답글의 답글은 없다.
	 */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "parent_id")
	private DiaryComment parent;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "diary_id", nullable = false)
	private Diary diary;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	private DiaryComment(Diary diary, User user, DiaryComment parent, String content) {
		this.diary = diary;
		this.user = user;
		this.parent = parent;
		this.content = content;
	}

	public static DiaryComment create(Diary diary, User user, String content) {
		return new DiaryComment(diary, user, null, content);
	}

	public static DiaryComment createReply(DiaryComment parent, User user, String content) {
		return new DiaryComment(parent.getDiary(), user, parent, content);
	}

	public boolean isReply() {
		return parent != null;
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	/**
	 * 답글이 있는 원댓글을 지울 때 자리만 남기고 본문을 비운다.
	 */
	public void markDeleted(Instant now) {
		if (deletedAt == null) {
			deletedAt = now;
			content = "";
		}
	}

	public boolean isWrittenBy(Long userId) {
		return user.getId().equals(userId);
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	/**
	 * 숨긴 댓글과 정지된 사용자의 댓글은 쓴 사람에게만 보인다. 삭제 자리만 남은 원댓글은 아무에게도 내용이 보이지 않는다.
	 */
	public boolean isVisibleTo(Long viewerId) {
		return !isDeleted() && (isWrittenBy(viewerId) || (!isHidden() && !user.isSuspended()));
	}

	/**
	 * 내 댓글이거나 내 기록에 달린 댓글이면 지울 수 있다.
	 */
	public boolean isRemovableBy(Long userId) {
		return isWrittenBy(userId) || diary.isWrittenBy(userId);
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
