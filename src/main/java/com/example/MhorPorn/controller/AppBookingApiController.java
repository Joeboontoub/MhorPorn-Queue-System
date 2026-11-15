package com.example.MhorPorn.controller;

import com.example.MhorPorn.entity.QueueRecord;
import com.example.MhorPorn.service.BookingService;
import com.example.MhorPorn.service.BookingService.BookingForm;
import com.example.MhorPorn.service.QueueStatusService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// REST API สำหรับแอปมือถือ MhorPorn Queue (Android)
//
//   POST /api/v1/bookings                  จองคิว (ส่ง fcmToken มาด้วย เพื่อรับแจ้งเตือน)
//   GET  /api/v1/bookings/{token}          ดูสถานะคิว
//   PUT  /api/v1/bookings/{token}/device   อัปเดตรหัสเครื่องสำหรับแจ้งเตือน
//   POST /api/v1/bookings/{token}/cancel   ยกเลิกคิว
//   POST /api/v1/bookings/find             หาคิวของวันนี้ด้วยเลขบัตร + เบอร์โทร
//
// {token} คือรหัสลับของคิว (UUID) ที่ได้ตอนจอง ใช้แทนการล็อกอินของผู้ป่วย
@RestController
@RequestMapping("/api/v1/bookings")
public class AppBookingApiController {

    public record DeviceRequest(String fcmToken) {}
    public record FindRequest(String idCardNumber, String phoneNumber) {}

    private final BookingService bookingService;
    private final QueueStatusService statusService;

    public AppBookingApiController(BookingService bookingService, QueueStatusService statusService) {
        this.bookingService = bookingService;
        this.statusService = statusService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> book(@RequestBody BookingForm request) {
        BookingForm form = request.normalized();
        List<String> errors = bookingService.validate(form);
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("errors", errors));
        }
        QueueRecord queue = bookingService.book(form);
        return ResponseEntity.status(HttpStatus.CREATED).body(withToken(queue));
    }

    @GetMapping("/{token}")
    public ResponseEntity<Map<String, Object>> status(@PathVariable String token) {
        return bookingService.findByToken(token)
                .map(q -> ResponseEntity.ok(withToken(q)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{token}/device")
    public ResponseEntity<Void> registerDevice(@PathVariable String token, @RequestBody DeviceRequest request) {
        if (request.fcmToken() != null && request.fcmToken().length() > 512) {
            return ResponseEntity.badRequest().build();
        }
        return bookingService.findByToken(token)
                .map(q -> {
                    bookingService.registerDevice(q, request.fcmToken());
                    return ResponseEntity.noContent().<Void>build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{token}/cancel")
    public ResponseEntity<Map<String, Object>> cancel(@PathVariable String token) {
        return bookingService.findByToken(token)
                .map(q -> bookingService.cancel(q)
                        ? ResponseEntity.ok(withToken(q))
                        : ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(Map.<String, Object>of("errors", List.of("คิวนี้ผ่านการคัดกรองแล้ว ยกเลิกเองไม่ได้"))))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/find")
    public ResponseEntity<Map<String, Object>> find(@RequestBody FindRequest request) {
        return bookingService.findTodayQueue(request.idCardNumber(), request.phoneNumber())
                .map(q -> ResponseEntity.ok(withToken(q)))
                .orElse(ResponseEntity.notFound().build());
    }

    private Map<String, Object> withToken(QueueRecord queue) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("token", queue.getAccessToken());
        body.putAll(statusService.buildStatus(queue));
        return body;
    }
}
