package com.example.MhorPorn.service;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.Notification;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

// ส่งแจ้งเตือนไปที่แอปมือถือผ่าน Firebase Cloud Messaging (ฟรี)
// ถ้ายังไม่ได้ตั้งค่าไฟล์กุญแจ Firebase ระบบยังทำงานได้ปกติ แค่ไม่ส่งแจ้งเตือน (เขียน log แทน)
@Service
public class PushNotificationService {

    // ชื่อช่องแจ้งเตือนในแอป Android ต้องตรงกับที่แอปสร้างไว้ (ตั้งเสียงและความสำคัญสูง)
    public static final String ANDROID_CHANNEL_ID = "queue_alerts";

    private static final Logger log = LoggerFactory.getLogger(PushNotificationService.class);

    @Value("${mhorporn.firebase.credentials:}")
    private String credentialsPath;

    private FirebaseMessaging messaging;

    @PostConstruct
    void init() {
        if (credentialsPath == null || credentialsPath.isBlank()) {
            log.info("Push notifications disabled: set mhorporn.firebase.credentials in application-local.properties");
            return;
        }
        Path path = Path.of(credentialsPath);
        if (!Files.exists(path)) {
            log.warn("Push notifications disabled: Firebase key file not found at {}", path.toAbsolutePath());
            return;
        }
        try (FileInputStream in = new FileInputStream(path.toFile())) {
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(in))
                    .build();
            FirebaseApp app = FirebaseApp.getApps().isEmpty()
                    ? FirebaseApp.initializeApp(options)
                    : FirebaseApp.getInstance();
            messaging = FirebaseMessaging.getInstance(app);
            log.info("Push notifications enabled (key file: {})", path.getFileName());
        } catch (Exception e) {
            log.error("Push notifications disabled: cannot read Firebase key file", e);
        }
    }

    public boolean isEnabled() {
        return messaging != null;
    }

    /**
     * ส่งแจ้งเตือนไปที่เครื่องเดียว
     * @return false ถ้ารหัสเครื่องใช้ไม่ได้แล้ว (เช่น ผู้ใช้ลบแอป) เพื่อให้ผู้เรียกล้างรหัสนั้นทิ้ง
     */
    public boolean send(String deviceToken, String title, String body, Map<String, String> data) {
        if (!isEnabled()) {
            log.info("[push disabled] would send to device: {} - {}", title, body);
            return true;
        }
        Message message = Message.builder()
                .setToken(deviceToken)
                .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                .putAllData(data)
                .setAndroidConfig(AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH) // ปลุกเครื่องแม้ปิดจอ
                        .setNotification(AndroidNotification.builder()
                                .setChannelId(ANDROID_CHANNEL_ID)
                                .setSound("default")
                                .build())
                        .build())
                .build();
        try {
            messaging.send(message);
            log.info("Push sent: {} - {}", title, body);
            return true;
        } catch (FirebaseMessagingException e) {
            if (e.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED
                    || e.getMessagingErrorCode() == MessagingErrorCode.INVALID_ARGUMENT) {
                log.warn("Device token is no longer valid, removing it");
                return false;
            }
            log.error("Failed to send push notification", e);
            return true; // ปัญหาชั่วคราว (เช่น เน็ตหลุด) เก็บรหัสเครื่องไว้
        }
    }
}
