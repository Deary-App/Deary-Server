package com.deary.server.domain.message.entity;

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

/**
 * 쪽지 한 통. 글자만 보내고 고치거나 지울 수 없다. 신고로 숨기면 보낸 사람에게만 보인다.
 */
@Getter
@Entity
@Table(name = "messages")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Message extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "sender_id", nullable = false)
	private User sender;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "recipient_id", nullable = false)
	private User recipient;

	@Column(name = "content", nullable = false, length = 300)
	private String content;

	@Column(name = "read_at")
	private Instant readAt;

	@Column(name = "hidden_at")
	private Instant hiddenAt;

	private Message(User sender, User recipient, String content) {
		this.sender = sender;
		this.recipient = recipient;
		this.content = content;
	}

	public static Message create(User sender, User recipient, String content) {
		return new Message(sender, recipient, content);
	}

	public boolean isSentBy(Long userId) {
		return sender.getId().equals(userId);
	}

	public boolean isRead() {
		return readAt != null;
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	/**
	 * 숨긴 쪽지는 보낸 사람에게만 보인다.
	 */
	public boolean isVisibleTo(Long viewerId) {
		return isSentBy(viewerId) || (recipient.getId().equals(viewerId) && !isHidden());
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
