package com.deary.server.domain.diary.entity;

import com.deary.server.domain.group.entity.Group;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 기록을 공개한 그룹. 그 그룹 멤버가 기록을 보고 언어와 상관없이 교정할 수 있다.
 */
@Getter
@Entity
@Table(name = "diary_groups")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DiaryGroup extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "diary_id", nullable = false)
	private Diary diary;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "group_id", nullable = false)
	private Group group;

	private DiaryGroup(Diary diary, Group group) {
		this.diary = diary;
		this.group = group;
	}

	static DiaryGroup create(Diary diary, Group group) {
		return new DiaryGroup(diary, group);
	}

	public Long getGroupId() {
		return group.getId();
	}

}
