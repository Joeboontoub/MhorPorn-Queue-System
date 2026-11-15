package com.example.MhorPorn.controller;

import com.example.MhorPorn.service.AdminService;
import com.example.MhorPorn.service.QueueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1") // กำหนดเส้นทางหลักสำหรับ API เวอร์ชัน 1
public class ApiQueueController {

    @Autowired
    private QueueService queueService;

    @Autowired
    private AdminService adminService;

    // 1. API สำหรับดึงรายชื่อคิวที่กำลังรอพบแพทย์ (ให้คนไข้เปิดดูผ่านแอปมือถือจากที่บ้านได้)
    // ส่งเฉพาะเลขคิวและสถานะ (เดิมส่ง entity ทั้งก้อน ทำให้เลขบัตรประชาชน ชื่อ เบอร์โทร และประวัติแพ้ยาของผู้ป่วยหลุดออกไปให้ใครก็เปิดดูได้)
    @GetMapping("/queues/waiting")
    public List<Map<String, String>> getWaitingDoctorQueues() {
        return queueService.getWaitingDoctorQueues().stream()
                .map(q -> Map.of("queueNumber", q.getQueueNumber(), "status", q.getStatus().name()))
                .toList();
    }

    // 2. API สำหรับดึงสถิติของโรงพยาบาล (ให้ผู้อำนวยการเปิดดู Dashboard ผ่านแอปมือถือ)
    @GetMapping("/stats")
    public Map<String, Long> getHospitalStats() {
        return adminService.getDashboardStats();
    }
}