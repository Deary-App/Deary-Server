package com.deary.server.domain.notification.repository;

import com.deary.server.domain.notification.entity.Notification;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

	/**
	 * 최신 알림이 위. 서로 차단한 사람이 일으킨 알림, 숨겨졌거나 자리만 남은 댓글의 알림, 숨겨진 쪽지의 알림은 뺀다.
	 */
	@Query("""
			select n from Notification n
			where n.userId = :userId
			and (:cursor is null or n.id < :cursor)
			and not exists (
				select b.id from UserBlock b
				where (b.blocker.id = :userId and b.blocked.id = n.actorId)
				or (b.blocker.id = n.actorId and b.blocked.id = :userId)
			)
			and not exists (
				select c.id from DiaryComment c
				where c.id = n.commentId and (c.hiddenAt is not null or c.deletedAt is not null)
			)
			and not exists (
				select m.id from Message m
				where m.id = n.messageId and m.hiddenAt is not null
			)
			order by n.id desc
			""")
	List<Notification> findAllNotification(@Param("userId") Long userId, @Param("cursor") Long cursor, Limit limit);

	/**
	 * 목록과 같은 조건으로 안 읽은 알림 수를 센다.
	 */
	@Query("""
			select count(n) from Notification n
			where n.userId = :userId
			and n.readAt is null
			and not exists (
				select b.id from UserBlock b
				where (b.blocker.id = :userId and b.blocked.id = n.actorId)
				or (b.blocker.id = n.actorId and b.blocked.id = :userId)
			)
			and not exists (
				select c.id from DiaryComment c
				where c.id = n.commentId and (c.hiddenAt is not null or c.deletedAt is not null)
			)
			and not exists (
				select m.id from Message m
				where m.id = n.messageId and m.hiddenAt is not null
			)
			""")
	long countUnreadNotification(@Param("userId") Long userId);

	boolean existsNotificationByIdAndUserId(Long id, Long userId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update Notification n set n.readAt = :now, n.updatedAt = :now
			where n.id = :notificationId and n.userId = :userId and n.readAt is null
			""")
	int updateNotificationRead(@Param("userId") Long userId, @Param("notificationId") Long notificationId,
			@Param("now") Instant now);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update Notification n set n.readAt = :now, n.updatedAt = :now
			where n.userId = :userId and n.readAt is null
			""")
	int updateAllNotificationRead(@Param("userId") Long userId, @Param("now") Instant now);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from Notification n where n.createdAt < :before")
	int deleteAllNotificationByCreatedAtBefore(@Param("before") Instant before);

}
