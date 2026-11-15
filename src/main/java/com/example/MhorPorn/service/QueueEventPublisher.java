package com.example.MhorPorn.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// จุดเดียวที่ประกาศว่า "คิวเปลี่ยนแล้ว"
//  1. ส่ง WebSocket ให้หน้าจอ TV / พยาบาล / หน้าเว็บผู้ป่วย อัปเดตทันที
//  2. ตรวจและส่งแจ้งเตือนไปที่แอปมือถือ
@Service
public class QueueEventPublisher {

    public static final String UPDATE = "UPDATE";
    public static final String NEW_BOOKING = "NEW_BOOKING";

    private final SimpMessagingTemplate messagingTemplate;
    private final QueueAlertNotifier alertNotifier;

    public QueueEventPublisher(SimpMessagingTemplate messagingTemplate, QueueAlertNotifier alertNotifier) {
        this.messagingTemplate = messagingTemplate;
        this.alertNotifier = alertNotifier;
    }

    public void queueChanged(String eventType) {
        // ถ้าเรียกระหว่างบันทึกข้อมูล (transaction) ให้รอบันทึกเสร็จก่อน
        // ไม่งั้นหน้าจอและระบบแจ้งเตือนอาจอ่านเจอข้อมูลเก่า
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publish(eventType);
                }
            });
        } else {
            publish(eventType);
        }
    }

    public void queueChanged() {
        queueChanged(UPDATE);
    }

    private void publish(String eventType) {
        messagingTemplate.convertAndSend("/topic/queue-updates", eventType);
        alertNotifier.checkAndNotify();
    }
}
