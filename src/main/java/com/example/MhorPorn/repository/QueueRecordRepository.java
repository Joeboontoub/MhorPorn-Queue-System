package com.example.MhorPorn.repository;

import com.example.MhorPorn.entity.QueueRecord;
import com.example.MhorPorn.entity.QueueStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface QueueRecordRepository extends JpaRepository<QueueRecord, Long> {

    // ฟังก์ชันสำหรับดึงประวัติการจองคิวทั้งหมดของคนไข้คนนี้
    List<QueueRecord> findByPatientId(Long patientId);

    // ฟังก์ชันสำหรับดึงคิวทั้งหมดที่อยู่ในสถานะที่กำหนด (เช่น หาคิวที่รอตรวจทั้งหมด) เรียงตามลำดับที่ออกคิว
    List<QueueRecord> findByStatusOrderByIdAsc(QueueStatus status);

    // นับจำนวนคิวที่ออกในช่วงเวลาที่กำหนด (ใช้รันเลขคิวใหม่ทุกวัน)
    long countByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    // หาคิวจากรหัสลับในลิงก์หน้าสถานะคิวของผู้ป่วย
    Optional<QueueRecord> findByAccessToken(String accessToken);

    // คิวที่ยังไม่จบและมีแอปมือถือลงทะเบียนรับแจ้งเตือนไว้
    List<QueueRecord> findByStatusInAndFcmTokenIsNotNull(Collection<QueueStatus> statuses);

    // หาคิวล่าสุดที่ยังไม่จบของผู้ป่วยคนนี้ ตั้งแต่เวลาที่กำหนด (กันจองซ้ำในวันเดียวกัน)
    Optional<QueueRecord> findFirstByPatientIdAndStatusInAndCreatedAtAfterOrderByIdDesc(
            Long patientId, Collection<QueueStatus> statuses, LocalDateTime after);
}
