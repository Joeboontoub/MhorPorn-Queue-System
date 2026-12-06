package com.example.MhorPorn.controller;

import com.example.MhorPorn.entity.Patient;
import com.example.MhorPorn.entity.QueueRecord;
import com.example.MhorPorn.entity.TriageRecord;
import com.example.MhorPorn.repository.QueueRecordRepository;
import com.example.MhorPorn.service.PatientService;
import com.example.MhorPorn.service.QueueService;
import com.example.MhorPorn.service.TriageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.List;

@Controller
public class QueueController {
	
	@Autowired
    private com.example.MhorPorn.service.QueueEventPublisher events; // แจ้งหน้าจอทั้งหมด + ส่งแจ้งเตือนแอปมือถือ เมื่อคิวเปลี่ยน
    @Autowired
    private QueueService queueService;
    @Autowired
    private PatientService patientService;
    @Autowired
    private TriageService triageService;
    @Autowired
    private QueueRecordRepository queueRepository;
    @Autowired
    private com.example.MhorPorn.repository.TriageRecordRepository triageRepository;

    @org.springframework.beans.factory.annotation.Value("${mhorporn.alert-threshold:5}")
    private int alertThreshold;

    // Never let a request choose the database id or the linked records of a bound entity.
    // Spring also binds URI variables, so POST /triage/{id} put the QUEUE id into TriageRecord.id,
    // and Hibernate 7 (Spring Boot 4) then rejects the save as an update of a missing row.
    // The same rule keeps a crafted "id" form field out of the Patient bound on POST /register.
    @org.springframework.web.bind.annotation.InitBinder
    void protectIds(org.springframework.web.bind.WebDataBinder binder) {
        binder.setDisallowedFields("id", "queueRecord", "queueRecord.*", "createdAt");
    }

    @GetMapping("/")
    public String showDashboard(Model model) {
        List<QueueRecord> waitingQueues = queueService.getWaitingTriageQueues();
        model.addAttribute("queues", waitingQueues);
        List<QueueRecord> bookings = queueService.getPendingOnlineBookings(); // คิวที่จองผ่านแอป รอผู้ป่วยมาถึง
        model.addAttribute("bookings", bookings);
        // จำนวนคิวก่อนหน้าของแต่ละคนที่ยังอยู่บ้าน ให้พยาบาลรู้ว่าใครควรมาถึงแล้ว
        java.util.Map<Long, Integer> bookingAhead = new java.util.HashMap<>();
        bookings.forEach(b -> bookingAhead.put(b.getId(), queueService.countQueuesAhead(b)));
        model.addAttribute("bookingAhead", bookingAhead);
        model.addAttribute("alertThreshold", alertThreshold);
        return "dashboard";
    }

    // พยาบาลยืนยันว่าผู้ป่วยที่จองผ่านแอปมาถึงแล้ว
    @PostMapping("/checkin/{id}")
    public String checkInBooking(@PathVariable("id") Long id, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        QueueRecord queue = queueService.checkIn(id);
        events.queueChanged();
        redirectAttributes.addFlashAttribute("successMsg", "✅ ยืนยันผู้ป่วยคิว " + queue.getQueueNumber() + " มาถึงแล้ว เข้าคิวรอคัดกรอง");
        return "redirect:/";
    }

    // พยาบาลยกเลิกคิว (เช่น ผู้ป่วยจองแล้วไม่มา)
    @PostMapping("/cancel/{id}")
    public String cancelQueue(@PathVariable("id") Long id, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        QueueRecord queue = queueRepository.findById(id).orElseThrow();
        if (queueService.cancel(queue)) {
            events.queueChanged();
            redirectAttributes.addFlashAttribute("successMsg", "ยกเลิกคิว " + queue.getQueueNumber() + " แล้ว");
        }
        return "redirect:/";
    }

    @GetMapping("/register")
    public String showRegisterForm(Model model) {
        model.addAttribute("patient", new Patient());
        return "register";
    }

    @PostMapping("/register")
    public String registerPatient(@ModelAttribute Patient patient, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        Patient savedPatient = patientService.registerPatient(patient);
        var bookedToday = queueService.findActiveQueueToday(savedPatient);
        if (bookedToday.isPresent()) {
            // ผู้ป่วยมีคิวของวันนี้อยู่แล้ว (เช่น จองผ่านแอปมา) ใช้คิวเดิมและยืนยันว่ามาถึง ไม่ออกคิวซ้ำ
            QueueRecord queue = queueService.checkIn(bookedToday.get().getId());
            redirectAttributes.addFlashAttribute("successMsg", "✅ ผู้ป่วยมีคิวของวันนี้อยู่แล้ว (" + queue.getQueueNumber() + ") ยืนยันมาถึงเรียบร้อย");
        } else {
            queueService.generateQueue(savedPatient);
            redirectAttributes.addFlashAttribute("successMsg", "✅ ลงทะเบียนผู้ป่วยและออกหมายเลขคิวสำเร็จ!");
        }
        events.queueChanged();
        return "redirect:/";
    }

    // --- ส่วนที่เพิ่มใหม่สำหรับระบบคัดกรอง ---

    // เปิดหน้าฟอร์มคัดกรองอาการ โดยอ้างอิงจาก ID ของคิว
    @GetMapping("/triage/{id}")
    public String showTriageForm(@PathVariable("id") Long id, Model model) {
        QueueRecord queue = queueRepository.findById(id).orElseThrow();
        model.addAttribute("queue", queue);
        model.addAttribute("triage", new TriageRecord()); // ส่ง Object ว่างไปรอรับค่าสัญญาณชีพ
        return "triage";
    }

    // รับข้อมูลสัญญาณชีพมาบันทึก
    @PostMapping("/triage/{id}")
    public String saveTriage(@PathVariable("id") Long id, @ModelAttribute TriageRecord triage, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        triageService.saveTriageAndUpdateQueue(triage, id);
        redirectAttributes.addFlashAttribute("successMsg", "✅ บันทึกสัญญาณชีพและส่งผู้ป่วยเข้าห้องตรวจสำเร็จ!");
        events.queueChanged();
        return "redirect:/"; 
    }
    
    // เปิดหน้าแดชบอร์ดคิวรอตรวจของคุณหมอ
    @GetMapping("/doctor")
    public String showDoctorDashboard(Model model) {
        List<QueueRecord> doctorQueues = queueService.getWaitingDoctorQueues();
        model.addAttribute("queues", doctorQueues);
        model.addAttribute("examQueues", queueService.getInExaminationQueues()); // เรียกเข้าห้องแล้ว รอกดตรวจเสร็จ
        return "doctor-dashboard";
    }
 // เปิดหน้าห้องตรวจของแพทย์ เพื่อดูประวัติและข้อมูลคัดกรอง
    @GetMapping("/examine/{id}")
    public String showExamineRoom(@PathVariable("id") Long id, Model model) {
        QueueRecord queue = queueRepository.findById(id).orElseThrow();
        TriageRecord triage = triageRepository.findByQueueRecordId(id); // ดึงข้อมูลสัญญาณชีพที่พยาบาลบันทึกไว้
        
        model.addAttribute("queue", queue);
        model.addAttribute("triage", triage);
        return "examine";
    }

    // เมื่อแพทย์กดปุ่ม "📢 เรียกเข้าห้องตรวจ" (จบการตรวจใช้ /finish/{id})
    @PostMapping("/examine/{id}")
    public String startExamination(@PathVariable("id") Long id, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        // เปลี่ยนสถานะคิวที่ถูกเรียกให้เป็น "กำลังตรวจในห้อง"
        QueueRecord queue = queueRepository.findById(id).orElseThrow();
        queue.setStatus(com.example.MhorPorn.entity.QueueStatus.IN_EXAMINATION);
        queueRepository.save(queue);
        
        // ส่งสัญญาณ WebSocket อัปเดตหน้าจอ TV และมือถือทันที
        events.queueChanged();
        
        redirectAttributes.addFlashAttribute("successMsg", "✅ เรียกคิว " + queue.getQueueNumber() + " เข้าห้องตรวจเรียบร้อยแล้ว");
        return "redirect:/examine/" + id; // เปิดหน้าห้องตรวจของผู้ป่วยคนนี้ต่อเลย
    }

    // เพิ่มฟังก์ชันกด "ตรวจเสร็จสิ้น" สำหรับหมอเมื่อตรวจคนไข้คนนั้นเสร็จแล้ว
    @PostMapping("/finish/{id}")
    public String finishExamination(@PathVariable("id") Long id, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        QueueRecord queue = queueRepository.findById(id).orElseThrow();
        queue.setStatus(com.example.MhorPorn.entity.QueueStatus.COMPLETED);
        queueRepository.save(queue);
        
        events.queueChanged();
        
        redirectAttributes.addFlashAttribute("successMsg", "✅ ตรวจคิว " + queue.getQueueNumber() + " เสร็จสิ้น");
        return "redirect:/doctor"; 
    }
 // --- ส่วนหน้าจอ TV สาธารณะ ---
    @GetMapping("/tv")
    public String showTvDisplay(Model model) {
        model.addAttribute("triageQueues", queueService.getWaitingTriageQueues());
        model.addAttribute("doctorQueues", queueService.getWaitingDoctorQueues());
        model.addAttribute("currentQueues", queueService.getInExaminationQueues()); // เพิ่มบรรทัดนี้
        return "tv-display";
    }
}