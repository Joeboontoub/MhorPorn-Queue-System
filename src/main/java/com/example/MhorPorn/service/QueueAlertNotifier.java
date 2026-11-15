package com.example.MhorPorn.service;

import com.example.MhorPorn.entity.QueueRecord;
import com.example.MhorPorn.entity.QueueStatus;
import com.example.MhorPorn.repository.QueueRecordRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.EnumSet;
import java.util.Map;

// ทุกครั้งที่คิวในโรงพยาบาลเปลี่ยน ตรวจว่าผู้ป่วยคนไหนควรได้รับแจ้งเตือนบนมือถือ
//  - "ใกล้ถึงคิว": เหลือคิวก่อนหน้าไม่เกินค่าที่ตั้งไว้ (ค่าเริ่มต้น 5)
//  - "ถึงคิวแล้ว": หมอเรียกเข้าห้องตรวจ
// แต่ละแบบส่งครั้งเดียวต่อคิว
@Service
public class QueueAlertNotifier {

    private static final EnumSet<QueueStatus> WATCHED = EnumSet.of(
            QueueStatus.WAITING_TRIAGE, QueueStatus.WAITING_DOCTOR,
            QueueStatus.IN_PROGRESS, QueueStatus.IN_EXAMINATION);

    private final QueueRecordRepository queueRepository;
    private final QueueStatusService statusService;
    private final PushNotificationService push;

    public QueueAlertNotifier(QueueRecordRepository queueRepository, QueueStatusService statusService,
                              PushNotificationService push) {
        this.queueRepository = queueRepository;
        this.statusService = statusService;
        this.push = push;
    }

    // ทำงานแยก thread ไม่ให้หน้าเว็บของพยาบาล/หมอช้าลงระหว่างส่งแจ้งเตือน
    // synchronized กันกรณีคิวเปลี่ยนพร้อมกันหลายครั้ง แล้วส่งแจ้งเตือนซ้ำ
    @Async
    public synchronized void checkAndNotify() {
        for (QueueRecord queue : queueRepository.findByStatusInAndFcmTokenIsNotNull(WATCHED)) {
            Map<String, Object> s = statusService.buildStatus(queue);
            boolean called = (boolean) s.get("called");
            boolean near = (boolean) s.get("near");

            if (called && !queue.isNotifiedCalled()) {
                notify(queue, "called", "🔔 ถึงคิวของคุณแล้ว!",
                        "คิว " + queue.getQueueNumber() + " เชิญเข้าห้องตรวจได้เลย");
                queue.setNotifiedCalled(true);
                queue.setNotifiedNear(true);
            } else if (near && !called && !queue.isNotifiedNear()) {
                int ahead = (int) s.get("queuesAhead");
                String when = (int) s.get("step") == 1
                        ? "กรุณาเดินทางมาโรงพยาบาล และยืนยันที่จุดคัดกรอง"
                        : "กรุณามารอหน้าห้องตรวจ";
                notify(queue, "near", "⏰ อีก " + ahead + " คิวจะถึงคุณ", when);
                queue.setNotifiedNear(true);
            } else {
                continue;
            }
            queueRepository.save(queue);
        }
    }

    private void notify(QueueRecord queue, String type, String title, String body) {
        boolean tokenValid = push.send(queue.getFcmToken(), title, body,
                Map.of("type", type, "token", queue.getAccessToken()));
        if (!tokenValid) {
            queue.setFcmToken(null); // ผู้ใช้ลบแอปไปแล้ว ไม่ต้องส่งอีก
        }
    }
}
