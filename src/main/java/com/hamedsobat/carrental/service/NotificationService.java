package com.hamedsobat.carrental.service;

import com.hamedsobat.carrental.dto.response.NotificationResponse;
import com.hamedsobat.carrental.entity.NotificationEntity;
import com.hamedsobat.carrental.messaging.event.ReservationEvent;
import com.hamedsobat.carrental.repository.NotificationRepository;
import com.hamedsobat.carrental.repository.ProcessedEventRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.hamedsobat.carrental.messaging.event.ReservationEventType.RESERVATION_CANCELLED;

@Service
public class NotificationService {
    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Transactional
    public void process(ReservationEvent event) {
        if (processedEventRepository.claim(event.eventId()) == 0) {
            return;
        }
        String action = event.type().equals(RESERVATION_CANCELLED.name()) ? "cancelled" : "confirmed";
        String message = "Reservation " + event.reference() + " is " + action + ".";
        notificationRepository.save(new NotificationEntity(event.eventId(), event.customerId(), message));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listRecent(String customerId) {
        return notificationRepository.findTop20ByCustomerIdOrderByCreatedAtDesc(customerId).stream().map(notification ->
                new NotificationResponse(notification.getId(), notification.getMessage(), notification.getCreatedAt())).toList();
    }
}
