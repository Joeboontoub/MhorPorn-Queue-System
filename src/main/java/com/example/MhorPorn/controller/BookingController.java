package com.example.MhorPorn.controller;

import com.example.MhorPorn.entity.Patient;
import com.example.MhorPorn.entity.QueueRecord;
import com.example.MhorPorn.entity.QueueStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseBody;
import java.util.LinkedHashMap;
import java.util.Map;
import com.example.MhorPorn.service.PatientService;
import com.example.MhorPorn.service.QueueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// หน้าจองคิวสำหรับผู้ป่วย (เปิดจากมือถือ ไม่ต้องล็อกอิน)
@Controller
@RequestMapping("/booking")
public class BookingController {

    @Autowired
    private PatientService patientService;
    @Autowired
    private QueueService queueService;
    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    // เตือนผู้ป่วยเมื่อเหลือคิวก่อนหน้าไม่เกินจำนวนนี้ (ตั้งค่าใน application.properties)
    @Value("${mhorporn.alert-threshold:5}")
    private int alertThreshold;

    // หน้าฟอร์มจองคิว
    @GetMapping
    public String showBookingForm(Model model) {
        model.addAttribute("patient", new Patient());
        model.addAttribute("waitingCount", queueService.getWaitingTriageQueues().size());
        return "booking";
    }

    // รับข้อมูลการจอง
    @PostMapping
    public String book(@RequestParam String idCardNumber,
                       @RequestParam String firstName,
                       @RequestParam String lastName,
                       @RequestParam String phoneNumber,
                       @RequestParam(required = false) String symptomNote,
                       Model model) {
        Patient patient = new Patient();
        patient.setIdCardNumber(idCardNumber.trim());
        patient.setFirstName(firstName.trim());
        patient.setLastName(lastName.trim());
        patient.setPhoneNumber(phoneNumber.trim());

        // ตรวจข้อมูลฝั่งเซิร์ฟเวอร์ (ฟอร์มในเบราว์เซอร์ตรวจแล้วก็จริง แต่ข้ามได้ จึงต้องตรวจซ้ำที่นี่)
        List<String> errors = new ArrayList<>();
        if (!patient.getIdCardNumber().matches("\\d{13}")) errors.add("เลขบัตรประชาชนต้องเป็นตัวเลข 13 หลัก");
        if (patient.getFirstName().isEmpty() || patient.getLastName().isEmpty()) errors.add("กรุณากรอกชื่อและนามสกุล");
        if (!patient.getPhoneNumber().matches("0\\d{9}")) errors.add("เบอร์โทรศัพท์ต้องเป็นตัวเลข 10 หลัก ขึ้นต้นด้วย 0");
        String note = symptomNote == null ? "" : symptomNote.trim();
        if (note.length() > 500) errors.add("อาการเบื้องต้นยาวได้ไม่เกิน 500 ตัวอักษร");

        if (!errors.isEmpty()) {
            model.addAttribute("patient", patient);
            model.addAttribute("symptomNote", note);
            model.addAttribute("errors", errors);
            model.addAttribute("waitingCount", queueService.getWaitingTriageQueues().size());
            return "booking";
        }

        Patient saved = patientService.findOrCreate(patient);
        QueueRecord queue = queueService.bookOnline(saved, note.isEmpty() ? null : note);

        // แจ้งหน้าพยาบาลทันทีว่ามีการจองใหม่
        messagingTemplate.convertAndSend("/topic/queue-updates", "NEW_BOOKING");
        return "redirect:/booking/status/" + queue.getAccessToken();
    }

    // หน้าสถานะคิวของผู้ป่วย
    @GetMapping("/status/{token}")
    public String showStatus(@PathVariable String token, Model model) {
        Optional<QueueRecord> queue = queueService.findByAccessToken(token);
        if (queue.isEmpty()) {
            return "redirect:/booking?notfound=1";
        }
        model.addAttribute("token", token);
        model.addAttribute("status", buildStatus(queue.get()));
        return "booking-status";
    }

    // ข้อมูลสถานะคิวแบบ JSON ให้หน้าสถานะดึงไปอัปเดตเองโดยไม่ต้องโหลดหน้าใหม่
    // (ถ้าโหลดหน้าใหม่ เบราว์เซอร์จะยกเลิกสิทธิ์เล่นเสียงแจ้งเตือนที่ผู้ป่วยกดอนุญาตไว้)
    @GetMapping("/api/status/{token}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> statusJson(@PathVariable String token) {
        return queueService.findByAccessToken(token)
                .map(q -> ResponseEntity.ok(buildStatus(q)))
                .orElse(ResponseEntity.notFound().build());
    }

    // รวมข้อมูลที่หน้าสถานะต้องใช้ไว้ที่เดียว (ทั้งตอนเปิดหน้าครั้งแรกและตอนอัปเดต)
    private Map<String, Object> buildStatus(QueueRecord queue) {
        int step = step(queue);
        int ahead = queueService.countQueuesAhead(queue);
        boolean waiting = step >= 1 && step <= 3;

        Map<String, Object> s = new LinkedHashMap<>();
        s.put("queueNumber", queue.getQueueNumber());
        s.put("step", step);                 // 0 ยกเลิก, 1 จองแล้ว, 2 รอคัดกรอง, 3 รอพบแพทย์, 4 เข้าห้องตรวจ, 5 เสร็จ
        s.put("statusText", statusText(queue));
        s.put("queuesAhead", waiting ? ahead : 0);
        s.put("alertThreshold", alertThreshold);
        s.put("near", waiting && ahead <= alertThreshold); // ใกล้ถึงคิว -> หน้าเว็บเล่นเสียงเตือน
        s.put("called", step == 4);                         // ถูกเรียกเข้าห้องตรวจ -> เสียงเตือนอีกครั้ง
        s.put("canCancel", queue.getStatus() == QueueStatus.WAITING_TRIAGE);
        s.put("advice", advice(queue, step, ahead));
        return s;
    }

    private int step(QueueRecord queue) {
        if (queue.isAwaitingArrival()) return 1;
        return switch (queue.getStatus()) {
            case CANCELLED -> 0;
            case WAITING_TRIAGE -> 2;
            case WAITING_DOCTOR -> 3;
            case IN_PROGRESS, IN_EXAMINATION -> 4;
            case COMPLETED -> 5;
        };
    }

    // คำแนะนำว่าผู้ป่วยควรทำอะไรต่อ ตามขั้นตอนและจำนวนคิวที่เหลือ
    private String advice(QueueRecord queue, int step, int ahead) {
        boolean near = ahead <= alertThreshold;
        return switch (step) {
            case 1 -> near
                    ? "ใกล้ถึงคิวของคุณแล้ว กรุณาเดินทางมาโรงพยาบาล และแสดงบัตรประชาชนที่จุดคัดกรอง"
                    : "รอที่บ้านได้เลย ระบบจะส่งเสียงเตือนเมื่อเหลือ " + alertThreshold + " คิว แล้วค่อยเดินทางมา";
            case 2 -> "กรุณารอบริเวณจุดคัดกรอง พยาบาลจะเรียกซักประวัติตามลำดับ";
            case 3 -> near
                    ? "ใกล้ถึงคิวแล้ว กรุณามารอหน้าห้องตรวจ"
                    : "ซักประวัติเรียบร้อย พักรอได้ ระบบจะเตือนเมื่อเหลือ " + alertThreshold + " คิว";
            case 4 -> "ถึงคิวของคุณแล้ว เชิญเข้าห้องตรวจ";
            case 5 -> "ตรวจเสร็จสิ้น กรุณาติดต่อรับยา/ชำระเงินตามขั้นตอนของโรงพยาบาล";
            default -> "คิวนี้ถูกยกเลิกแล้ว หากต้องการพบแพทย์ กรุณาจองคิวใหม่";
        };
    }

    // ผู้ป่วยยกเลิกคิวเอง
    @PostMapping("/status/{token}/cancel")
    public String cancel(@PathVariable String token, RedirectAttributes redirectAttributes) {
        Optional<QueueRecord> queue = queueService.findByAccessToken(token);
        if (queue.isPresent() && queueService.cancel(queue.get())) {
            messagingTemplate.convertAndSend("/topic/queue-updates", "UPDATE");
        }
        return "redirect:/booking/status/" + token;
    }

    // ค้นหาคิวของตัวเองอีกครั้ง (กรณีปิดหน้าสถานะไปแล้ว) ด้วยเลขบัตร + เบอร์โทรที่ใช้ตอนจอง
    @PostMapping("/find")
    public String find(@RequestParam String idCardNumber, @RequestParam String phoneNumber,
                       RedirectAttributes redirectAttributes) {
        Patient patient = patientService.getPatientByIdCard(idCardNumber.trim());
        if (patient != null && phoneNumber.trim().equals(patient.getPhoneNumber())) {
            Optional<QueueRecord> queue = queueService.findActiveQueueToday(patient);
            if (queue.isPresent()) {
                return "redirect:/booking/status/" + queue.get().getAccessToken();
            }
        }
        redirectAttributes.addFlashAttribute("findError", "ไม่พบคิวที่ยังไม่เสร็จของวันนี้ กรุณาตรวจสอบเลขบัตรและเบอร์โทร");
        return "redirect:/booking";
    }

    private String statusText(QueueRecord queue) {
        if (queue.isAwaitingArrival()) return "จองแล้ว รอยืนยันที่จุดคัดกรอง";
        return switch (queue.getStatus()) {
            case WAITING_TRIAGE -> "รอซักประวัติ (คัดกรอง)";
            case WAITING_DOCTOR -> "รอพบแพทย์";
            case IN_PROGRESS, IN_EXAMINATION -> "กำลังตรวจ เชิญเข้าห้องตรวจ";
            case COMPLETED -> "ตรวจเสร็จสิ้น";
            case CANCELLED -> "ยกเลิกแล้ว";
        };
    }
}
