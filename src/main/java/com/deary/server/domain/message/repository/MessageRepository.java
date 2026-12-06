package com.deary.server.domain.message.repository;

import com.deary.server.domain.message.entity.Message;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, Long> {

	/**
	 * 두 사람 사이에 사람 교정이 있었는지(어느 쪽이 교정했든).
	 */
	@Query("""
			select count(c) > 0 from Correction c
			where c.ai = false
			and ((c.corrector.id = :userId and c.request.diary.user.id = :otherUserId)
				or (c.corrector.id = :otherUserId and c.request.diary.user.id = :userId))
			""")
	boolean existsHumanCorrectionBetween(@Param("userId") Long userId, @Param("otherUserId") Long otherUserId);

	/**
	 * 한 사람이 다른 사람의 기록에 좋아요를 눌렀는지. 서로 눌렀는지는 양쪽으로 확인한다.
	 */
	@Query("""
			select count(l) > 0 from DiaryLike l
			where l.user.id = :likerId and l.diary.user.id = :authorId
			""")
	boolean existsDiaryLikeTo(@Param("likerId") Long likerId, @Param("authorId") Long authorId);

	/**
	 * 두 사람이 답글로 이야기한 적이 있는지(한 사람의 댓글에 다른 사람이 답글).
	 */
	@Query("""
			select count(r) > 0 from DiaryComment r
			where r.parent is not null
			and ((r.user.id = :userId and r.parent.user.id = :otherUserId)
				or (r.user.id = :otherUserId and r.parent.user.id = :userId))
			""")
	boolean existsCommentReplyBetween(@Param("userId") Long userId, @Param("otherUserId") Long otherUserId);

	boolean existsMessageBySenderIdAndRecipientId(Long senderId, Long recipientId);

	long countMessageBySenderIdAndCreatedAtGreaterThanEqual(Long senderId, Instant from);

	/**
	 * 쪽지함. 상대마다 한 줄이고 마지막 쪽지가 최신인 상대가 위. 숨긴 받은 쪽지와 내가 신고한 쪽지는 세지 않고,
	 * 서로 차단했거나 정지된 상대는 뺀다.
	 * group by는 select 별칭으로 묶는다. :userId가 든 식을 다시 쓰면 바인딩이 따로 잡혀 Postgres가 다른 식으로 본다.
	 */
	@Query("""
			select case when m.sender.id = :userId then m.recipient.id else m.sender.id end as counterpartId,
				max(m.id) as lastMessageId,
				count(m) as messageCount,
				sum(case when m.recipient.id = :userId and m.readAt is null then 1 else 0 end) as unreadCount
			from Message m
			where (m.sender.id = :userId or (m.recipient.id = :userId and m.hiddenAt is null))
			and m.sender.suspendedAt is null and m.recipient.suspendedAt is null
			and not exists (
				select b.id from UserBlock b
				where (b.blocker.id = m.sender.id and b.blocked.id = m.recipient.id)
				or (b.blocker.id = m.recipient.id and b.blocked.id = m.sender.id)
			)
			and not exists (
				select rp.id from Report rp
				where rp.reporter.id = :userId
				and rp.targetType = com.deary.server.domain.report.entity.ReportTargetType.MESSAGE
				and rp.targetId = m.id
			)
			group by counterpartId
			having (:cursor is null or max(m.id) < :cursor)
			order by max(m.id) desc
			""")
	List<MessageThread> findAllMessageThread(@Param("userId") Long userId, @Param("cursor") Long cursor, Limit limit);

	/**
	 * 한 상대와 주고받은 쪽지. 최신이 위. 숨긴 받은 쪽지와 내가 신고한 쪽지는 뺀다.
	 */
	@Query("""
			select m from Message m
			where ((m.sender.id = :userId and m.recipient.id = :otherUserId)
				or (m.sender.id = :otherUserId and m.recipient.id = :userId and m.hiddenAt is null))
			and (:cursor is null or m.id < :cursor)
			and not exists (
				select rp.id from Report rp
				where rp.reporter.id = :userId
				and rp.targetType = com.deary.server.domain.report.entity.ReportTargetType.MESSAGE
				and rp.targetId = m.id
			)
			order by m.id desc
			""")
	List<Message> findAllConversationMessage(@Param("userId") Long userId, @Param("otherUserId") Long otherUserId,
			@Param("cursor") Long cursor, Limit limit);

	/**
	 * 한 상대와 주고받은 쪽지 수. 대화 목록과 같은 조건으로 센다.
	 */
	@Query("""
			select count(m) from Message m
			where ((m.sender.id = :userId and m.recipient.id = :otherUserId)
				or (m.sender.id = :otherUserId and m.recipient.id = :userId and m.hiddenAt is null))
			and not exists (
				select rp.id from Report rp
				where rp.reporter.id = :userId
				and rp.targetType = com.deary.server.domain.report.entity.ReportTargetType.MESSAGE
				and rp.targetId = m.id
			)
			""")
	long countConversationMessage(@Param("userId") Long userId, @Param("otherUserId") Long otherUserId);

	/**
	 * 한 상대에게 받은 쪽지를 모두 읽음으로 바꾼다. 숨긴 쪽지는 바꾸지 않는다.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update Message m set m.readAt = :now, m.updatedAt = :now
			where m.recipient.id = :userId and m.sender.id = :otherUserId and m.readAt is null and m.hiddenAt is null
			""")
	int updateAllMessageRead(@Param("userId") Long userId, @Param("otherUserId") Long otherUserId,
			@Param("now") Instant now);

	interface MessageThread {

		Long getCounterpartId();

		Long getLastMessageId();

		long getMessageCount();

		long getUnreadCount();

	}

}
