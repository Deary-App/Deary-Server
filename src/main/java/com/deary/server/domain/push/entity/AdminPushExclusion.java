package com.deary.server.domain.push.entity;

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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 운영자 푸시를 보내지 않을 사용자. 대상 조건과 관계없이 모든 운영자 푸시에서 빠진다. 서비스 알림에는 영향이 없다.
 */
@Getter
@Entity
@Table(name = "admin_push_exclusions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminPushExclusion extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "memo", length = 200)
	private String memo;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private User user;

	public static AdminPushExclusion create(User user, String memo) {
		AdminPushExclusion exclusion = new AdminPushExclusion();
		exclusion.user = user;
		exclusion.memo = memo;
		return exclusion;
	}

	public void updateMemo(String memo) {
		this.memo = memo;
	}

}
