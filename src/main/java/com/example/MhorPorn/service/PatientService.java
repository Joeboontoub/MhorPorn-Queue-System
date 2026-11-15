package com.example.MhorPorn.service;

import com.example.MhorPorn.entity.Patient;
import com.example.MhorPorn.repository.PatientRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service // บอก Spring Boot ว่าคลาสนี้คือ Service Layer
public class PatientService {

    @Autowired
    private PatientRepository patientRepository;

    // ฟังก์ชันสำหรับลงทะเบียนผู้ป่วย: ถ้าเลขบัตรนี้เคยลงทะเบียนแล้ว ให้ใช้ประวัติเดิม
    // (เดิมจะบันทึกใหม่ทุกครั้ง ทำให้ผู้ป่วยเก่าที่กลับมาอีกรอบเจอ error เลขบัตรซ้ำ)
    public Patient registerPatient(Patient patient) {
        Patient existing = patientRepository.findByIdCardNumber(patient.getIdCardNumber());
        if (existing == null) {
            return patientRepository.save(patient);
        }
        // อัปเดตเบอร์โทรถ้ากรอกมาใหม่ ส่วนชื่อ-นามสกุลไม่ทับ ให้พยาบาลตรวจกับบัตรตัวจริงตอนผู้ป่วยมาถึง
        if (patient.getPhoneNumber() != null && !patient.getPhoneNumber().isBlank()) {
            existing.setPhoneNumber(patient.getPhoneNumber());
        }
        return patientRepository.save(existing);
    }

    // สำหรับหน้าจองคิวสาธารณะ: ใช้ประวัติเดิมถ้ามี แต่ไม่แก้ไขข้อมูลเดิมใดๆ
    // (คนนอกกรอกเลขบัตรของคนอื่นได้ จึงไม่ให้หน้าสาธารณะเขียนทับข้อมูลผู้ป่วย)
    public Patient findOrCreate(Patient patient) {
        Patient existing = patientRepository.findByIdCardNumber(patient.getIdCardNumber());
        return existing != null ? existing : patientRepository.save(patient);
    }

    // ฟังก์ชันดึงข้อมูลผู้ป่วยทั้งหมด
    public List<Patient> getAllPatients() {
        return patientRepository.findAll();
    }

    // ฟังก์ชันค้นหาผู้ป่วยด้วยเลขบัตรประชาชน
    public Patient getPatientByIdCard(String idCard) {
        return patientRepository.findByIdCardNumber(idCard);
    }
}