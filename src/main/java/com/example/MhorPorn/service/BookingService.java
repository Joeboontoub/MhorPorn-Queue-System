package com.example.MhorPorn.service;

import com.example.MhorPorn.entity.Patient;
import com.example.MhorPorn.entity.QueueRecord;
import com.example.MhorPorn.repository.QueueRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// กติกาการจองคิวของผู้ป่วย ใช้ร่วมกันทั้งหน้าเว็บ (/booking) และแอปมือถือ (/api/v1/bookings)
@Service
public class BookingService {

    // ข้อมูลที่ผู้ป่วยกรอกตอนจอง
    public record BookingForm(String idCardNumber, String firstName, String lastName,
                              String phoneNumber, String symptomNote, String fcmToken) {

        // ตัดช่องว่างหน้า-หลัง และแปลง null เป็นข้อความว่าง
        public BookingForm normalized() {
            return new BookingForm(clean(idCardNumber), clean(firstName), clean(lastName),
                    clean(phoneNumber), clean(symptomNote), clean(fcmToken));
        }

        private static String clean(String s) {
            return s == null ? "" : s.trim();
        }
    }

    private final PatientService patientService;
    private final QueueService queueService;
    private final QueueRecordRepository queueRepository;
    private final QueueEventPublisher events;

    public BookingService(PatientService patientService, QueueService queueService,
                          QueueRecordRepository queueRepository, QueueEventPublisher events) {
        this.patientService = patientService;
        this.queueService = queueService;
        this.queueRepository = queueRepository;
        this.events = events;
    }

    // ตรวจข้อมูลฝั่งเซิร์ฟเวอร์ (ฟอร์ม/แอปตรวจแล้วก็จริง แต่ข้ามได้ จึงต้องตรวจซ้ำที่นี่)
    public List<String> validate(BookingForm f) {
        List<String> errors = new ArrayList<>();
        if (!f.idCardNumber().matches("\\d{13}")) errors.add("เลขบัตรประชาชนต้องเป็นตัวเลข 13 หลัก");
        if (f.firstName().isEmpty() || f.lastName().isEmpty()) errors.add("กรุณากรอกชื่อและนามสกุล");
        if (!f.phoneNumber().matches("0\\d{9}")) errors.add("เบอร์โทรศัพท์ต้องเป็นตัวเลข 10 หลัก ขึ้นต้นด้วย 0");
        if (f.symptomNote().length() > 500) errors.add("อาการเบื้องต้นยาวได้ไม่เกิน 500 ตัวอักษร");
        if (f.fcmToken().length() > 512) errors.add("รหัสเครื่องไม่ถูกต้อง");
        return errors;
    }

    // จองคิว (เรียกหลัง validate ผ่านแล้ว) ถ้าวันนี้มีคิวที่ยังไม่จบอยู่แล้ว จะได้คิวเดิม
    @Transactional
    public QueueRecord book(BookingForm f) {
        Patient patient = new Patient();
        patient.setIdCardNumber(f.idCardNumber());
        patient.setFirstName(f.firstName());
        patient.setLastName(f.lastName());
        patient.setPhoneNumber(f.phoneNumber());

        Patient saved = patientService.findOrCreate(patient);
        QueueRecord queue = queueService.bookOnline(saved, f.symptomNote().isEmpty() ? null : f.symptomNote());
        if (!f.fcmToken().isEmpty()) {
            queue.setFcmToken(f.fcmToken());
            queue = queueRepository.save(queue);
        }
        events.queueChanged(QueueEventPublisher.NEW_BOOKING);
        return queue;
    }

    public Optional<QueueRecord> findByToken(String token) {
        return queueService.findByAccessToken(token);
    }

    // ค้นหาคิวของวันนี้ด้วยเลขบัตร + เบอร์โทรที่ใช้ตอนจอง (กรณีปิดหน้าสถานะไปแล้ว หรือเปลี่ยนเครื่อง)
    public Optional<QueueRecord> findTodayQueue(String idCardNumber, String phoneNumber) {
        Patient patient = patientService.getPatientByIdCard(idCardNumber == null ? "" : idCardNumber.trim());
        if (patient == null || phoneNumber == null || !phoneNumber.trim().equals(patient.getPhoneNumber())) {
            return Optional.empty();
        }
        return queueService.findActiveQueueToday(patient);
    }

    // ผู้ป่วยยกเลิกคิวเอง
    @Transactional
    public boolean cancel(QueueRecord queue) {
        boolean cancelled = queueService.cancel(queue);
        if (cancelled) {
            events.queueChanged();
        }
        return cancelled;
    }

    // แอปส่งรหัสเครื่องใหม่มา (Firebase เปลี่ยนรหัสเครื่องได้เป็นครั้งคราว)
    @Transactional
    public void registerDevice(QueueRecord queue, String fcmToken) {
        queue.setFcmToken(fcmToken == null || fcmToken.isBlank() ? null : fcmToken.trim());
        queueRepository.save(queue);
        events.queueChanged(); // ถ้าใกล้ถึงคิวอยู่แล้ว จะได้รับแจ้งเตือนทันที
    }
}
