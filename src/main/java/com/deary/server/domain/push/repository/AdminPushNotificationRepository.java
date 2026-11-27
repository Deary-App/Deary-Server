package com.deary.server.domain.push.repository;

import com.deary.server.domain.push.entity.AdminPushNotification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminPushNotificationRepository extends JpaRepository<AdminPushNotification, Long> {

	Optional<AdminPushNotification> findAdminPushNotificationByRequestKey(String requestKey);

	List<AdminPushNotification> findAllAdminPushNotificationByOrderByIdDesc(Limit limit);

}
