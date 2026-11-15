package com.example.MhorPorn.service;

import com.example.MhorPorn.entity.QueueRecord;
import com.example.MhorPorn.entity.QueueStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

// คำนวณสถานะคิวที่ผู้ป่วยเห็น ใช้ร่วมกันทั้งหน้าเว็บ แอปมือถือ และระบบส่งแจ้งเตือน
@Service
public class QueueStatusService {

    private final QueueService queueService;
    private final int alertThreshold;

    public QueueStatusService(QueueService queueService,
                              @Value("${mhorporn.alert-threshold:5}") int alertThreshold) {
        this.queueService = queueService;
        this.alertThreshold = alertThreshold;
    }

    public int getAlertThreshold() {
        return alertThreshold;
    }

    // ข้อมูลสถานะทั้งหมดที่หน้าจอผู้ป่วยต้องใช้
    public Map<String, Object> buildStatus(QueueRecord queue) {
        int step = step(queue);
        boolean waiting = step >= 1 && step <= 3;
        int ahead = waiting ? queueService.countQueuesAhead(queue) : 0;

        Map<String, Object> s = new LinkedHashMap<>();
        s.put("queueNumber", queue.getQueueNumber());
        s.put("step", step);                 // 0 ยกเลิก, 1 จองแล้ว, 2 รอคัดกรอง, 3 รอพบแพทย์, 4 เข้าห้องตรวจ, 5 เสร็จ
        s.put("statusText", statusText(queue));
        s.put("queuesAhead", ahead);
        s.put("alertThreshold", alertThreshold);
        s.put("near", waiting && ahead <= alertThreshold); // ใกล้ถึงคิว
        s.put("called", step == 4);                         // ถูกเรียกเข้าห้องตรวจ
        s.put("canCancel", queue.getStatus() == QueueStatus.WAITING_TRIAGE);
        s.put("advice", advice(step, ahead));
        return s;
    }

    public int step(QueueRecord queue) {
        if (queue.isAwaitingArrival()) return 1;
        return switch (queue.getStatus()) {
            case CANCELLED -> 0;
            case WAITING_TRIAGE -> 2;
            case WAITING_DOCTOR -> 3;
            case IN_PROGRESS, IN_EXAMINATION -> 4;
            case COMPLETED -> 5;
        };
    }

    public String statusText(QueueRecord queue) {
        if (queue.isAwaitingArrival()) return "จองแล้ว รอยืนยันที่จุดคัดกรอง";
        return switch (queue.getStatus()) {
            case WAITING_TRIAGE -> "รอซักประวัติ (คัดกรอง)";
            case WAITING_DOCTOR -> "รอพบแพทย์";
            case IN_PROGRESS, IN_EXAMINATION -> "กำลังตรวจ เชิญเข้าห้องตรวจ";
            case COMPLETED -> "ตรวจเสร็จสิ้น";
            case CANCELLED -> "ยกเลิกแล้ว";
        };
    }

    // คำแนะนำว่าผู้ป่วยควรทำอะไรต่อ ตามขั้นตอนและจำนวนคิวที่เหลือ
    private String advice(int step, int ahead) {
        boolean near = ahead <= alertThreshold;
        return switch (step) {
            case 1 -> near
                    ? "ใกล้ถึงคิวของคุณแล้ว กรุณาเดินทางมาโรงพยาบาล และแสดงบัตรประชาชนที่จุดคัดกรอง"
                    : "รอที่บ้านได้เลย ระบบจะแจ้งเตือนเมื่อเหลือ " + alertThreshold + " คิว แล้วค่อยเดินทางมา";
            case 2 -> "กรุณารอบริเวณจุดคัดกรอง พยาบาลจะเรียกซักประวัติตามลำดับ";
            case 3 -> near
                    ? "ใกล้ถึงคิวแล้ว กรุณามารอหน้าห้องตรวจ"
                    : "ซักประวัติเรียบร้อย พักรอได้ ระบบจะแจ้งเตือนเมื่อเหลือ " + alertThreshold + " คิว";
            case 4 -> "ถึงคิวของคุณแล้ว เชิญเข้าห้องตรวจ";
            case 5 -> "ตรวจเสร็จสิ้น กรุณาติดต่อรับยา/ชำระเงินตามขั้นตอนของโรงพยาบาล";
            default -> "คิวนี้ถูกยกเลิกแล้ว หากต้องการพบแพทย์ กรุณาจองคิวใหม่";
        };
    }
}
