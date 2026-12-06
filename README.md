<h1 align="center">🏥 MhorPorn Queue System <sub>(หมอพรออนไลน์)</sub></h1>

<p align="center">
  ระบบจัดการคิวโรงพยาบาล: ผู้ป่วยจองคิวจากที่บ้าน รอที่บ้านได้ แล้วได้รับแจ้งเตือนบนมือถือเมื่อใกล้ถึงคิว<br>
  <i>Hospital queue management: patients book from home, wait at home, and get a phone alert when their turn is near.</i>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-007396?logo=openjdk" alt="Java 21">
  <img src="https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot">
  <img src="https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white" alt="MySQL">
  <img src="https://img.shields.io/badge/WebSocket-STOMP-555" alt="WebSocket">
  <img src="https://img.shields.io/badge/Firebase-Cloud%20Messaging-FFCA28?logo=firebase&logoColor=black" alt="FCM">
  <a href="https://github.com/Joeboontoub/MhorPorn-Queue-System/actions/workflows/ci.yml"><img src="https://github.com/Joeboontoub/MhorPorn-Queue-System/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="License: MIT"></a>
</p>

<p align="center">
  <a href="https://github.com/Joeboontoub/MhorPorn-Queue-App"><b>📱 แอป Android / Android app</b></a>
  &nbsp;·&nbsp;
  <a href="CONTRIBUTING.md">🤝 Contributing</a>
  &nbsp;·&nbsp;
  <a href="SECURITY.md">🔒 Security</a>
  &nbsp;·&nbsp;
  <a href="#english">English ↓</a>
</p>

<p align="center">
  <img src="docs/nurse-dashboard.png" alt="Nurse dashboard" width="62%">
  &nbsp;
  <img src="docs/booking-status.png" alt="Patient queue status" width="30%">
</p>

---

## 🇹🇭 ภาษาไทย

### ปัญหาที่ระบบนี้แก้
ผู้ป่วยต้องมารอคิวที่โรงพยาบาลนานหลายชั่วโมง และ**กระจุกตัวหน้าห้องตรวจ** ระบบนี้ให้ผู้ป่วย**จองคิวจากที่บ้าน** ติดตามได้ว่า "อีกกี่คิวจะถึงห้องตรวจ" และ**ได้รับแจ้งเตือนบนมือถือเมื่อเหลือ 5 คิว** จึงค่อยเดินทางมา

### ขั้นตอนการทำงาน
```
ผู้ป่วยจองคิว (แอป/เว็บ) ─▶ พยาบาลยืนยันมาถึง + คัดกรอง ─▶ แพทย์เรียกเข้าห้องตรวจ ─▶ ตรวจเสร็จ
        │                                                        │
        └── 🔔 แจ้งเตือนเมื่อเหลือ 5 คิว ────────────────────── 🔔 "ถึงคิวของคุณแล้ว!"
```

### ฟีเจอร์

**ผู้ป่วย**
- จองคิวของวันนี้ผ่าน**แอป Android** หรือ**หน้าเว็บบนมือถือ** (ไม่ต้องล็อกอิน)
- หน้าสถานะคิว: เลขคิว, ขั้นตอน 5 ขั้น, **อีกกี่คิวจะถึงห้องตรวจ**, คำแนะนำว่าควรทำอะไรต่อ (อัปเดตทันทีผ่าน WebSocket)
- **แจ้งเตือนผ่าน Firebase Cloud Messaging แม้ปิดจอ** เมื่อเหลือ N คิว (ตั้งค่าได้) และเมื่อถูกเรียกเข้าห้องตรวจ
- ยกเลิกคิวเองได้ และค้นหาคิวเดิมด้วยเลขบัตร + เบอร์โทร

**พยาบาล (จุดคัดกรอง)**
- ตาราง "จองผ่านแอป" แสดงอาการเบื้องต้นและจำนวนคิวก่อนหน้า พร้อมป้าย **"ใกล้ถึงคิว"** ให้รู้ว่าใครควรมาถึงแล้ว
- ลงทะเบียน walk-in, ยืนยันการมาถึง, บันทึกสัญญาณชีพและระดับความเร่งด่วน (Triage)

**แพทย์**
- คิวรอพบแพทย์ → **📢 เรียกเข้าห้องตรวจ** (ขึ้นจอ TV และแจ้งเตือนมือถือผู้ป่วย) → ดูข้อมูลคัดกรอง → ตรวจเสร็จ

**จอ TV หน้าห้องตรวจ** และ **แดชบอร์ดผู้บริหาร** (สถิติแยกตามระดับความเร่งด่วน)

<p align="center">
  <img src="docs/tv-display.png" alt="TV display" width="70%">
</p>

### สถาปัตยกรรม
```mermaid
flowchart LR
    App["📱 Android app<br>(Java)"] -- REST API --> API
    Web["🌐 Patient web page"] --> MVC
    Staff["👩‍⚕️ Nurse / Doctor / Admin<br>(Thymeleaf)"] --> MVC
    subgraph Server["Spring Boot"]
        API["AppBookingApiController"] --> Svc
        MVC["Web controllers"] --> Svc
        Svc["BookingService<br>QueueService<br>QueueStatusService"] --> Pub["QueueEventPublisher"]
        Pub --> WS["WebSocket (STOMP)"]
        Pub --> Notifier["QueueAlertNotifier (@Async)"]
    end
    Svc --> DB[("MySQL")]
    WS -. live updates .-> App & Web & Staff & TV["📺 TV"]
    Notifier --> FCM["Firebase Cloud Messaging"] -. push even when screen is off .-> App
```

**จุดออกแบบที่สำคัญ**
- **ตรรกะเดียว ใช้หลายช่องทาง:** หน้าเว็บและแอปใช้ `BookingService` / `QueueStatusService` ชุดเดียวกัน ไม่เขียนซ้ำ
- **ส่งสัญญาณหลังบันทึกเสร็จ:** `QueueEventPublisher` รอ transaction commit ก่อนส่ง WebSocket และแจ้งเตือน หน้าจอจึงไม่อ่านเจอข้อมูลเก่า
- **แจ้งเตือนครั้งเดียวต่อเรื่อง:** เก็บสถานะ `notified_near` / `notified_called` ไว้ในคิว และส่งแบบ async ไม่ทำให้หน้าเว็บของพยาบาลช้าลง
- **ลำดับคิวตามเวลาจอง:** ผู้ป่วยที่จองจากบ้านได้ลำดับไว้แล้ว รอที่บ้านได้โดยไม่เสียที่
- **ความปลอดภัย:** ลิงก์สถานะคิวใช้รหัสสุ่ม (UUID) แทนเลขลำดับ, API สาธารณะไม่ส่งข้อมูลส่วนตัว, รหัสผ่านเข้ารหัส BCrypt, ข้อมูลลับอยู่นอก git

### API สำหรับแอปมือถือ
| Method | Path | ใช้ทำอะไร |
|---|---|---|
| `POST` | `/api/v1/bookings` | จองคิว (ส่ง `fcmToken` เพื่อรับแจ้งเตือน) |
| `GET` | `/api/v1/bookings/{token}` | ดูสถานะคิว |
| `PUT` | `/api/v1/bookings/{token}/device` | อัปเดตรหัสเครื่องสำหรับแจ้งเตือน |
| `POST` | `/api/v1/bookings/{token}/cancel` | ยกเลิกคิว |
| `POST` | `/api/v1/bookings/find` | ค้นหาคิวด้วยเลขบัตร + เบอร์โทร |

### วิธีรัน
**สิ่งที่ต้องมี:** JDK 21, MySQL 8

1. สร้างฐานข้อมูล: `CREATE DATABASE mhorporn_db;`
2. คัดลอก `application-local.properties.example` เป็น `application-local.properties` แล้วใส่รหัสผ่าน MySQL
3. (ไม่บังคับ) แจ้งเตือนมือถือ: ดาวน์โหลด service account key จาก Firebase Console ไว้ที่ `firebase-service-account.json` ถ้าไม่ใส่ ระบบยังทำงานได้ แค่ไม่ส่งแจ้งเตือน
4. รัน: `./mvnw spring-boot:run` → เปิด http://localhost:8080

| บัญชีทดสอบ | รหัสผ่าน | หน้า |
|---|---|---|
| `nurse` | `1234` | จุดคัดกรอง |
| `doctor` | `1234` | ห้องตรวจ |
| `admin` | `1234` | แดชบอร์ดผู้บริหาร |

หน้าที่ไม่ต้องล็อกอิน: `/booking` (ผู้ป่วยจองคิว), `/tv` (จอแสดงคิว)

### สิ่งที่จะพัฒนาต่อ
- เก็บบัญชีพนักงานในฐานข้อมูลแทนบัญชีทดสอบ
- เรียงคิวพบแพทย์ตามระดับความเร่งด่วน (Triage)
- ประมาณเวลารอเป็นนาทีจากสถิติการตรวจจริง
- Deploy บนเซิร์ฟเวอร์ HTTPS
- เปิด CSRF สำหรับหน้าเว็บของพนักงาน (ดู [SECURITY.md](SECURITY.md))

### เทคโนโลยีที่ใช้
Java 21 · Spring Boot 4 (Web, Data JPA, Security, WebSocket/STOMP) · Thymeleaf · MySQL 8 · Firebase Admin SDK (FCM) · Maven

### สัญญาอนุญาต
[MIT](LICENSE) ถ้าอยากร่วมพัฒนา อ่าน [CONTRIBUTING.md](CONTRIBUTING.md) และแจ้งช่องโหว่ตาม [SECURITY.md](SECURITY.md)

---

<a id="english"></a>

## 🇬🇧 English

### The problem
Patients wait for hours at the hospital and **crowd in front of the exam rooms**. With this system they **book from home**, see **how many queues are ahead of the exam room**, and get a **phone alert when 5 queues remain**, so they arrive just in time.

### Workflow
```
Patient books (app/web) ─▶ Nurse confirms arrival + triage ─▶ Doctor calls into exam room ─▶ Done
        │                                                       │
        └── 🔔 alert when 5 queues remain ──────────────────── 🔔 "It's your turn!"
```

### Features

**Patients**
- Book today's queue from the **Android app** or a **mobile web page** (no login)
- Status: queue number, 5-step progress, **queues ahead of the exam room**, next-step advice, live over WebSocket
- **Push notifications via Firebase Cloud Messaging, even with the screen off**, when N queues remain (configurable) and when called in
- Self-cancel; find an existing booking by ID card + phone number

**Nurses (triage desk)**
- "Booked via app" table with symptoms, queues ahead and a **"near"** badge, so staff know who should have arrived
- Walk-in registration, arrival check-in, vital signs and triage level

**Doctors**
- Waiting list → **📢 Call into exam room** (TV display + patient's phone) → triage details → finish

**TV display** for the waiting area and an **admin dashboard** (statistics by triage level)

### Architecture
See the diagram in the Thai section above.

**Key design decisions**
- **One set of rules for every channel:** the web page and the app share `BookingService` / `QueueStatusService`
- **Publish after commit:** `QueueEventPublisher` waits for the transaction to commit before sending WebSocket updates and push alerts, so screens never read stale data
- **Each alert once:** `notified_near` / `notified_called` flags per queue; alerts are sent `@Async` so staff pages stay fast
- **Order by booking time:** patients who book from home keep their place while they wait at home
- **Security:** status links use random UUID tokens (not guessable IDs), the public API exposes no personal data, BCrypt passwords, secrets kept out of git

### API for the mobile app
See the table in the Thai section above (`/api/v1/bookings`).

### Run locally
**Requirements:** JDK 21, MySQL 8

1. `CREATE DATABASE mhorporn_db;`
2. Copy `application-local.properties.example` to `application-local.properties` and set your MySQL password
3. (Optional) Push notifications: put a Firebase service account key at `firebase-service-account.json`. Without it, everything works except push.
4. `./mvnw spring-boot:run`, then open http://localhost:8080

Demo accounts: `nurse` / `doctor` / `admin`, password `1234`. Public pages: `/booking`, `/tv`.

### Roadmap
- Staff accounts stored in the database
- Order the doctor queue by triage level
- Estimated waiting time in minutes from real exam durations
- Deploy behind HTTPS
- CSRF protection for the staff pages (see [SECURITY.md](SECURITY.md))

### Tech stack
Java 21 · Spring Boot 4 (Web, Data JPA, Security, WebSocket/STOMP) · Thymeleaf · MySQL 8 · Firebase Admin SDK (FCM) · Maven

### License
[MIT](LICENSE). To contribute, read [CONTRIBUTING.md](CONTRIBUTING.md); to report a vulnerability, see [SECURITY.md](SECURITY.md).
