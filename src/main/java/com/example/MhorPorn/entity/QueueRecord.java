package com.example.MhorPorn.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "queue_records")
@NoArgsConstructor
@AllArgsConstructor
public class QueueRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id; // รหัสอ้างอิงของคิวในระบบฐานข้อมูล

    @Column(name = "queue_number", nullable = false, length = 30)
    private String queueNumber; // หมายเลขคิวที่จะแสดงบนหน้าจอ เช่น A001, B012

    @Enumerated(EnumType.STRING) // บันทึกค่า Enum เป็นตัวอักษรลง Database
    @JdbcTypeCode(SqlTypes.VARCHAR) // เก็บเป็น VARCHAR ไม่ใช่ ENUM ของ MySQL เพิ่มสถานะใหม่ได้โดยไม่ต้องแก้ตาราง
    @Column(name = "status", nullable = false, length = 30)
    private QueueStatus status; // สถานะของคิว (ดึงมาจากไฟล์ QueueStatus ที่เราเพิ่งสร้าง)

    // การเชื่อมความสัมพันธ์ (Relationship)
    // @ManyToOne คือ คิวหลายใบ สามารถเป็นของคนไข้ 1 คนได้
    @ManyToOne(fetch = FetchType.LAZY) 
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient; 

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt; // เวลาที่กดออกบัตรคิว

    @Column(name = "updated_at")
    private LocalDateTime updatedAt; // เวลาที่มีการเปลี่ยนสถานะล่าสุด

    // --- ระบบจองคิวผ่านแอป ---

    @Enumerated(EnumType.STRING)
    @Column(name = "booking_channel", length = 10)
    private BookingChannel bookingChannel; // ช่องทางรับคิว (null = ข้อมูลเก่าก่อนมีระบบจอง ถือว่า WALK_IN)

    @Column(name = "checked_in_at")
    private LocalDateTime checkedInAt; // เวลาที่ผู้ป่วยมาถึงโรงพยาบาลจริง (คิวจองออนไลน์จะว่างจนกว่าพยาบาลกดยืนยัน)

    @Column(name = "symptom_note", columnDefinition = "TEXT")
    private String symptomNote; // อาการเบื้องต้นที่ผู้ป่วยกรอกตอนจอง

    // รหัสลับสำหรับเปิดหน้าสถานะคิวของผู้ป่วย (ใช้แทน id เพื่อไม่ให้เดาลิงก์ของคนอื่นได้)
    @JsonIgnore // ห้ามส่งออกไปทาง API สาธารณะ
    @Column(name = "access_token", length = 36, unique = true)
    private String accessToken;

    // --- แจ้งเตือนผ่านแอปมือถือ (Firebase Cloud Messaging) ---

    @JsonIgnore
    @Column(name = "fcm_token", length = 512)
    private String fcmToken; // รหัสเครื่องมือถือที่ใช้ส่งแจ้งเตือน (แอปส่งมาให้ตอนจอง)

    @Column(name = "notified_near")
    private Boolean notifiedNear; // ส่งแจ้งเตือน "ใกล้ถึงคิว" ไปแล้วหรือยัง (กันส่งซ้ำ)

    @Column(name = "notified_called")
    private Boolean notifiedCalled; // ส่งแจ้งเตือน "ถึงคิวเข้าห้องตรวจ" ไปแล้วหรือยัง

    public String getFcmToken() {
        return fcmToken;
    }

    public void setFcmToken(String fcmToken) {
        this.fcmToken = fcmToken;
    }

    public boolean isNotifiedNear() {
        return Boolean.TRUE.equals(notifiedNear);
    }

    public void setNotifiedNear(boolean notifiedNear) {
        this.notifiedNear = notifiedNear;
    }

    public boolean isNotifiedCalled() {
        return Boolean.TRUE.equals(notifiedCalled);
    }

    public void setNotifiedCalled(boolean notifiedCalled) {
        this.notifiedCalled = notifiedCalled;
    }

    // ฟังก์ชันทำงานอัตโนมัติก่อนบันทึกคิวใหม่ลงฐานข้อมูล
    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = QueueStatus.WAITING_TRIAGE; // เซ็ตสถานะเริ่มต้นให้เป็น "รอคัดกรอง" อัตโนมัติ
        }
        if (this.bookingChannel == null) {
            this.bookingChannel = BookingChannel.WALK_IN;
        }
        if (this.accessToken == null) {
            this.accessToken = UUID.randomUUID().toString();
        }
    }

    // คิวจองออนไลน์ที่ผู้ป่วยยังเดินทางมาไม่ถึง (คิวที่ถูกยกเลิกแล้วไม่นับ)
    public boolean isAwaitingArrival() {
        return bookingChannel == BookingChannel.ONLINE && checkedInAt == null
                && status == QueueStatus.WAITING_TRIAGE;
    }

    public boolean isOnlineBooking() {
        return bookingChannel == BookingChannel.ONLINE;
    }

    // เวลาที่ใช้เรียงลำดับคิวรอคัดกรอง: นับจากเวลาที่มาถึงจริง (ข้อมูลเก่าที่ไม่มีเวลามาถึง ใช้เวลาออกคิวแทน)
    public LocalDateTime getArrivalTime() {
        return checkedInAt != null ? checkedInAt : createdAt;
    }

    public BookingChannel getBookingChannel() {
        return bookingChannel;
    }

    public void setBookingChannel(BookingChannel bookingChannel) {
        this.bookingChannel = bookingChannel;
    }

    public LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(LocalDateTime checkedInAt) {
        this.checkedInAt = checkedInAt;
    }

    public String getSymptomNote() {
        return symptomNote;
    }

    public void setSymptomNote(String symptomNote) {
        this.symptomNote = symptomNote;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    // ฟังก์ชันทำงานอัตโนมัติเมื่อมีการแก้ไขสถานะคิว
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getQueueNumber() {
		return queueNumber;
	}

	public void setQueueNumber(String queueNumber) {
		this.queueNumber = queueNumber;
	}

	public QueueStatus getStatus() {
		return status;
	}

	public void setStatus(QueueStatus status) {
		this.status = status;
	}

	public Patient getPatient() {
		return patient;
	}

	public void setPatient(Patient patient) {
		this.patient = patient;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}
}