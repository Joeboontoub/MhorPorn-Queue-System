package com.example.MhorPorn.service;

import com.example.MhorPorn.entity.BookingChannel;
import com.example.MhorPorn.entity.Patient;
import com.example.MhorPorn.entity.QueueRecord;
import com.example.MhorPorn.entity.QueueStatus;
import com.example.MhorPorn.repository.QueueRecordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class QueueService {

    // สถานะที่ถือว่าคิวยังไม่จบ (ใช้กันผู้ป่วยจองซ้ำในวันเดียวกัน)
    private static final Set<QueueStatus> ACTIVE_STATUSES = EnumSet.of(
            QueueStatus.WAITING_TRIAGE, QueueStatus.WAITING_DOCTOR,
            QueueStatus.IN_PROGRESS, QueueStatus.IN_EXAMINATION);

    @Autowired
    private QueueRecordRepository queueRepository;

    // ออกคิวให้ผู้ป่วยที่มาถึงจุดคัดกรองแล้ว (พยาบาลลงทะเบียนให้)
    @Transactional // ป้องกันข้อมูลสูญหายหรือเซฟไม่สมบูรณ์
    public QueueRecord generateQueue(Patient patient) {
        QueueRecord queue = newQueue(patient, BookingChannel.WALK_IN);
        queue.setCheckedInAt(LocalDateTime.now()); // มาถึงแล้ว
        return queueRepository.save(queue);
    }

    // ผู้ป่วยจองคิววันนี้ผ่านมือถือ: ถ้ามีคิวที่ยังไม่จบของวันนี้อยู่แล้ว ให้คืนคิวเดิม ไม่ออกคิวซ้ำ
    @Transactional
    public QueueRecord bookOnline(Patient patient, String symptomNote) {
        Optional<QueueRecord> existing = findActiveQueueToday(patient);
        if (existing.isPresent()) {
            return existing.get();
        }
        QueueRecord queue = newQueue(patient, BookingChannel.ONLINE);
        queue.setSymptomNote(symptomNote);
        return queueRepository.save(queue);
    }

    public Optional<QueueRecord> findActiveQueueToday(Patient patient) {
        return queueRepository.findFirstByPatientIdAndStatusInAndCreatedAtAfterOrderByIdDesc(
                patient.getId(), ACTIVE_STATUSES, LocalDate.now().atStartOfDay());
    }

    private QueueRecord newQueue(Patient patient, BookingChannel channel) {
        QueueRecord queue = new QueueRecord();
        queue.setPatient(patient);
        queue.setBookingChannel(channel);
        queue.setStatus(QueueStatus.WAITING_TRIAGE);

        // เลขคิวรันใหม่ทุกวัน เช่น Q-20261115-001 (เดิมนับรวมทุกวัน ทำให้เลขไม่เริ่ม 001 ตามวันที่)
        LocalDate today = LocalDate.now();
        String datePrefix = today.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long todayCount = queueRepository.countByCreatedAtBetween(
                today.atStartOfDay(), today.plusDays(1).atStartOfDay()) + 1;
        queue.setQueueNumber("Q-" + datePrefix + "-" + String.format("%03d", todayCount));
        return queue;
    }

    // คิวรอคัดกรองที่ผู้ป่วยมาถึงแล้ว เรียงตามเลขคิว
    // (คนที่จองจากบ้านได้ลำดับตามเวลาที่จอง จึงรอที่บ้านได้โดยไม่เสียที่ในคิว)
    public List<QueueRecord> getWaitingTriageQueues() {
        return queueRepository.findByStatusOrderByIdAsc(QueueStatus.WAITING_TRIAGE).stream()
                .filter(q -> !q.isAwaitingArrival())
                .toList();
    }

    // คิวที่จองผ่านแอปและรอผู้ป่วยมาถึง (แสดงในหน้าพยาบาล)
    public List<QueueRecord> getPendingOnlineBookings() {
        return queueRepository.findByStatusOrderByIdAsc(QueueStatus.WAITING_TRIAGE).stream()
                .filter(QueueRecord::isAwaitingArrival)
                .toList();
    }

    public List<QueueRecord> getWaitingDoctorQueues() {
        return queueRepository.findByStatusOrderByIdAsc(QueueStatus.WAITING_DOCTOR);
    }

    // ดึงคิวที่กำลังได้รับการตรวจอยู่ในห้องตรวจขณะนี้
    public List<QueueRecord> getInExaminationQueues() {
        return queueRepository.findByStatusOrderByIdAsc(QueueStatus.IN_EXAMINATION);
    }

    // พยาบาลยืนยันว่าผู้ป่วยที่จองออนไลน์มาถึงแล้ว -> เข้าคิวรอคัดกรองตามเวลาที่มาถึง
    @Transactional
    public QueueRecord checkIn(Long queueId) {
        QueueRecord queue = queueRepository.findById(queueId).orElseThrow();
        if (queue.getCheckedInAt() == null) {
            queue.setCheckedInAt(LocalDateTime.now());
        }
        return queueRepository.save(queue);
    }

    // ยกเลิกคิว (ได้เฉพาะคิวที่ยังไม่ผ่านการคัดกรอง)
    @Transactional
    public boolean cancel(QueueRecord queue) {
        if (queue.getStatus() != QueueStatus.WAITING_TRIAGE) {
            return false;
        }
        queue.setStatus(QueueStatus.CANCELLED);
        queueRepository.save(queue);
        return true;
    }

    public Optional<QueueRecord> findByAccessToken(String token) {
        return queueRepository.findByAccessToken(token);
    }

    // จำนวนคิวที่จะได้เข้าห้องตรวจก่อนคิวนี้ (ใช้แสดง "อีกกี่คิว" และเตือนผู้ป่วยในหน้าสถานะ)
    //  - รอพบแพทย์: คนที่รอพบแพทย์อยู่ก่อนหน้า
    //  - รอคัดกรอง (มาถึงแล้วหรือยังอยู่ที่บ้าน): ทุกคนที่รอพบแพทย์ + คนรอคัดกรองที่เลขคิวมาก่อน
    // ไม่นับคนที่อยู่ในห้องตรวจแล้ว และไม่นับคิวที่ยกเลิก/เสร็จแล้ว
    public int countQueuesAhead(QueueRecord queue) {
        List<QueueRecord> doctorLine = getWaitingDoctorQueues();
        if (queue.getStatus() == QueueStatus.WAITING_DOCTOR) {
            return (int) doctorLine.stream().filter(q -> q.getId() < queue.getId()).count();
        }
        if (queue.getStatus() == QueueStatus.WAITING_TRIAGE) {
            long triageAhead = queueRepository.findByStatusOrderByIdAsc(QueueStatus.WAITING_TRIAGE).stream()
                    .filter(q -> q.getId() < queue.getId())
                    .count();
            return doctorLine.size() + (int) triageAhead;
        }
        return 0;
    }
}
