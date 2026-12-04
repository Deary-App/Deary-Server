package com.deary.server.domain.group.entity;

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
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 그룹 멤버. 들어온 시각은 createdAt이고, 그룹장이 탈퇴하면 가장 먼저 들어온 멤버가 그룹장이 된다.
 */
@Getter
@Entity
@Table(name = "group_members")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupMember extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false, length = 10)
	private GroupRole role;

	/**
	 * 이 그룹의 새 기록 푸시를 받는지. 꺼도 알림함에는 쌓인다.
	 */
	@Column(name = "diary_notification", nullable = false)
	private boolean diaryNotification;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "group_id", nullable = false)
	private Group group;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	private GroupMember(Group group, User user, GroupRole role) {
		this.group = group;
		this.user = user;
		this.role = role;
		this.diaryNotification = true;
	}

	public static GroupMember create(Group group, User user, GroupRole role) {
		return new GroupMember(group, user, role);
	}

	public boolean isOwner() {
		return role == GroupRole.OWNER;
	}

	public void modifyDiaryNotification(boolean diaryNotification) {
		this.diaryNotification = diaryNotification;
	}

	public void promoteToOwner() {
		this.role = GroupRole.OWNER;
	}

}
