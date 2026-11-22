package com.deary.server.domain.group.entity;

import com.deary.server.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "groups")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Group extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "name", nullable = false, length = 20)
	private String name;

	@Column(name = "invite_code", nullable = false, length = 8, unique = true)
	private String inviteCode;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	private Group(String name, String inviteCode) {
		this.name = name;
		this.inviteCode = inviteCode;
	}

	public static Group create(String name, String inviteCode) {
		return new Group(name, inviteCode);
	}

	public void rename(String name) {
		this.name = name;
	}

	public void changeInviteCode(String inviteCode) {
		this.inviteCode = inviteCode;
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	public void delete(Instant now) {
		if (deletedAt == null) {
			deletedAt = now;
		}
	}

}
