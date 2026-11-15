package com.example.MhorPorn.controller;

import com.example.MhorPorn.entity.Patient;
import com.example.MhorPorn.entity.QueueRecord;
import com.example.MhorPorn.service.BookingService;
import com.example.MhorPorn.service.BookingService.BookingForm;
import com.example.MhorPorn.service.QueueService;
import com.example.MhorPorn.service.QueueStatusService;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;
import java.util.Optional;

// หน้าจองคิวสำหรับผู้ป่วยบนเว็บ (เปิดจากมือถือ ไม่ต้องล็อกอิน)
// กติกาการจองอยู่ใน BookingService ใช้ร่วมกับแอปมือถือ (AppBookingApiController)
@Controller
@RequestMapping("/booking")
public class BookingController {

    private final BookingService bookingService;
    private final QueueService queueService;
    private final QueueStatusService statusService;

    public BookingController(BookingService bookingService, QueueService queueService,
                             QueueStatusService statusService) {
        this.bookingService = bookingService;
        this.queueService = queueService;
        this.statusService = statusService;
    }

    // หน้าฟอร์มจองคิว
    @GetMapping
    public String showBookingForm(Model model) {
        model.addAttribute("patient", new Patient());
        model.addAttribute("waitingCount", queueService.getWaitingTriageQueues().size());
        return "booking";
    }

    // รับข้อมูลการจอง
    @PostMapping
    public String book(@RequestParam(defaultValue = "") String idCardNumber,
                       @RequestParam(defaultValue = "") String firstName,
                       @RequestParam(defaultValue = "") String lastName,
                       @RequestParam(defaultValue = "") String phoneNumber,
                       @RequestParam(required = false) String symptomNote,
                       Model model) {
        BookingForm form = new BookingForm(idCardNumber, firstName, lastName, phoneNumber, symptomNote, null).normalized();
        List<String> errors = bookingService.validate(form);
        if (!errors.isEmpty()) {
            Patient patient = new Patient();
            patient.setIdCardNumber(form.idCardNumber());
            patient.setFirstName(form.firstName());
            patient.setLastName(form.lastName());
            patient.setPhoneNumber(form.phoneNumber());
            model.addAttribute("patient", patient);
            model.addAttribute("symptomNote", form.symptomNote());
            model.addAttribute("errors", errors);
            model.addAttribute("waitingCount", queueService.getWaitingTriageQueues().size());
            return "booking";
        }
        QueueRecord queue = bookingService.book(form);
        return "redirect:/booking/status/" + queue.getAccessToken();
    }

    // หน้าสถานะคิวของผู้ป่วย
    @GetMapping("/status/{token}")
    public String showStatus(@PathVariable String token, Model model) {
        Optional<QueueRecord> queue = bookingService.findByToken(token);
        if (queue.isEmpty()) {
            return "redirect:/booking?notfound=1";
        }
        model.addAttribute("token", token);
        model.addAttribute("status", statusService.buildStatus(queue.get()));
        return "booking-status";
    }

    // ข้อมูลสถานะคิวแบบ JSON ให้หน้าสถานะดึงไปอัปเดตเองโดยไม่ต้องโหลดหน้าใหม่
    // (ถ้าโหลดหน้าใหม่ เบราว์เซอร์จะยกเลิกสิทธิ์เล่นเสียงแจ้งเตือนที่ผู้ป่วยกดอนุญาตไว้)
    @GetMapping("/api/status/{token}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> statusJson(@PathVariable String token) {
        return bookingService.findByToken(token)
                .map(q -> ResponseEntity.ok(statusService.buildStatus(q)))
                .orElse(ResponseEntity.notFound().build());
    }

    // ผู้ป่วยยกเลิกคิวเอง
    @PostMapping("/status/{token}/cancel")
    public String cancel(@PathVariable String token) {
        bookingService.findByToken(token).ifPresent(bookingService::cancel);
        return "redirect:/booking/status/" + token;
    }

    // ค้นหาคิวของตัวเองอีกครั้ง (กรณีปิดหน้าสถานะไปแล้ว) ด้วยเลขบัตร + เบอร์โทรที่ใช้ตอนจอง
    @PostMapping("/find")
    public String find(@RequestParam(defaultValue = "") String idCardNumber,
                       @RequestParam(defaultValue = "") String phoneNumber,
                       RedirectAttributes redirectAttributes) {
        Optional<QueueRecord> queue = bookingService.findTodayQueue(idCardNumber, phoneNumber);
        if (queue.isPresent()) {
            return "redirect:/booking/status/" + queue.get().getAccessToken();
        }
        redirectAttributes.addFlashAttribute("findError", "ไม่พบคิวที่ยังไม่เสร็จของวันนี้ กรุณาตรวจสอบเลขบัตรและเบอร์โทร");
        return "redirect:/booking";
    }
}
