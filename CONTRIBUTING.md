<h1 align="center">🤝 วิธีร่วมพัฒนา <sub>(Contributing)</sub></h1>

<p align="center">
  คู่มือนี้พาตั้งแต่ clone โปรเจกต์จนถึง merge pull request ได้โดยไม่ต้องถามใคร<br>
  <i>This guide takes you from a fresh clone to a merged pull request without having to ask anyone.</i>
</p>

<p align="center">
  <a href="README.md"><b>← README</b></a>
  &nbsp;·&nbsp;
  <a href="SECURITY.md"><b>🔒 SECURITY.md</b></a>
  &nbsp;·&nbsp;
  <a href="AGENTS.md"><b>🤖 AGENTS.md</b></a>
  &nbsp;·&nbsp;
  <a href="#english">English ↓</a>
</p>

> ⚠️ ไฟล์นี้มีสองภาษาในไฟล์เดียว **แก้ส่วนภาษาไทยต้องแก้ส่วนภาษาอังกฤษใน commit เดียวกันเสมอ** (และกลับกัน)
> This file is bilingual. **Change the Thai and English sections together, in the same commit.**

---

## 🇹🇭 ภาษาไทย

> 🛑 **ห้ามใช้ข้อมูลผู้ป่วยจริง** ทั้งในฐานข้อมูลที่ใช้พัฒนา ภาพหน้าจอ issue และ PR ใช้ข้อมูลที่สร้างขึ้นเองเท่านั้น

### 1. ติดตั้ง

ต้องมี **JDK 21**, **MySQL 8**, Git และ Node.js 24 (ใช้ตรวจเอกสารเท่านั้น)

```bash
git clone https://github.com/Joeboontoub/MhorPorn-Queue-System.git
cd MhorPorn-Queue-System
cp application-local.properties.example application-local.properties   # ใส่รหัส MySQL ของคุณ
mysql -u root -p -e "CREATE DATABASE mhorporn_db;"
./mvnw spring-boot:run        # เปิด http://localhost:8080
```

แจ้งเตือนมือถือเป็นตัวเลือก: วาง service account key ของ Firebase ไว้ที่ `firebase-service-account.json` ถ้าไม่มี ระบบยังทำงานได้ แค่ไม่ส่งแจ้งเตือน

### 2. โครงสร้างโปรเจกต์

```
src/main/java/com/example/MhorPorn/
  config/        Spring Security และ WebSocket
  controller/    หน้าเว็บ และ AppBookingApiController (API /api/v1 สำหรับแอป)
  service/       ตรรกะของคิว การจอง และการแจ้งเตือน
  entity/        ตารางในฐานข้อมูล
  repository/    Spring Data JPA
src/main/resources/templates/   หน้า Thymeleaf
scripts/         check-bilingual.mjs ตรวจว่าเอกสารมีครบสองภาษา
```

### 3. การตัดสินใจด้านดีไซน์ (กรุณาคงไว้ หรือคุยกันก่อนเปลี่ยน)

| การตัดสินใจ | เหตุผล |
| --- | --- |
| ความลับอยู่นอก git (`DB_PASSWORD`, `application-local.properties`, `firebase-service-account.json`) | repo เป็นสาธารณะ และรหัส MySQL เคยหลุดจนต้องเปลี่ยน |
| API สาธารณะไม่ส่งข้อมูลส่วนตัว และค้นคิวด้วย UUID เท่านั้น | API ไม่มีการล็อกอิน |
| หน้าเว็บและแอปใช้ service ชุดเดียวกัน | กติกาของคิวอยู่ที่เดียว ไม่เขียนซ้ำ |
| ส่ง WebSocket และแจ้งเตือนหลัง transaction commit | หน้าจอไม่อ่านเจอข้อมูลที่ยังไม่บันทึก |
| แก้ API `/api/v1` ต้องแก้แอป Android ด้วย | แอปที่ติดตั้งไปแล้วยังเรียกรูปแบบเดิม |
| ทุกอย่างบน GitHub มีสองภาษา (ไทยก่อน แล้วอังกฤษ) | ให้คนที่ไม่เก่งภาษาอังกฤษตามงานได้ทุกขั้น และถ้าแยกไฟล์ ฉบับแปลจะค่อย ๆ ไม่ตรงกัน |

### 4. ขั้นตอนการแก้ไข

1. **เลือกหรือเปิด issue** ใช้ template แจ้งปัญหาหรือขอฟีเจอร์ และห้ามใส่ข้อมูลผู้ป่วยจริง
2. **สร้าง branch** จาก `main` ล่าสุด: `git switch main && git pull && git switch -c fix/short-description`
3. **แก้งาน** ให้มีเรื่องเดียวต่อ PR
4. **ตรวจในเครื่อง** ด้วยคำสั่งเดียวกับที่ CI รัน แล้วลองขั้นตอนที่แก้กับ MySQL ในเครื่อง:
   ```bash
   node scripts/check-bilingual.mjs
   ./mvnw -B verify
   ```
5. **Commit** บรรทัดแรกใช้รูปแบบ `English / ไทย` ขึ้นต้นด้วยคำกริยา รวมไม่เกิน ~72 ตัวอักษร เช่น
   `Add triage sort / เรียงคิวตามความเร่งด่วน` ถ้ายาวเกิน ให้บรรทัดแรกเป็นอังกฤษ แล้วใส่ภาษาไทยเป็นบรรทัดแรกของเนื้อหา
   เนื้อหาอธิบายว่า*ทำไม* เป็นภาษาไทยก่อนแล้วตามด้วยอังกฤษ
6. **Push แล้วเปิด pull request** ตั้งชื่อ PR แบบเดียวกับ commit (PR จะถูก squash และชื่อ PR จะกลายเป็น commit บน `main`)
   เขียนภาษาไทยก่อน แล้วตามด้วยอังกฤษใต้เส้น `---` ใส่ `Closes #<เลข issue>`
7. **เอกสารสองภาษา** ถ้าแก้ README, CONTRIBUTING หรือ SECURITY ต้องแก้ทั้งสองภาษาใน commit เดียวกัน

### 5. รีวิวและ merge

| ตั้งค่า | ทำไม |
| --- | --- |
| `main`: ต้องผ่าน PR และ CI (`check-build`) ห้าม force push ห้ามลบ ใช้กับผู้ดูแลด้วย | โค้ดที่ build ไม่ผ่านหรือเอกสารที่ไม่ครบสองภาษาจะเข้า `main` ไม่ได้ |
| จำนวนคน approve ที่ต้องมี: **0** | ตอนนี้มีผู้ดูแลคนเดียว และ GitHub ไม่ให้ approve PR ของตัวเอง **เมื่อมีคนเข้าทีมเพิ่ม ให้เปลี่ยนเป็น 1** และเปิด "Require review from Code Owners" |
| merge ได้แบบ squash อย่างเดียว และลบ branch อัตโนมัติหลัง merge | `main` มีหนึ่ง commit ต่อหนึ่งเรื่อง |
| Dependabot, secret scanning และ push protection | ดู [SECURITY.md](SECURITY.md) |

---

<a id="english"></a>

## 🇬🇧 English

> 🛑 **Never use real patient data**: not in your development database, screenshots, issues or PRs. Use made-up data only.

### 1. Set up

You need **JDK 21**, **MySQL 8**, Git and Node.js 24 (for the docs check only).

```bash
git clone https://github.com/Joeboontoub/MhorPorn-Queue-System.git
cd MhorPorn-Queue-System
cp application-local.properties.example application-local.properties   # set your MySQL password
mysql -u root -p -e "CREATE DATABASE mhorporn_db;"
./mvnw spring-boot:run        # open http://localhost:8080
```

Push notifications are optional: put a Firebase service account key at `firebase-service-account.json`. Without it,
everything works except push.

### 2. How the project is organised

```
src/main/java/com/example/MhorPorn/
  config/        Spring Security and WebSocket
  controller/    web pages, and AppBookingApiController (the /api/v1 API for the app)
  service/       queue, booking and notification logic
  entity/        database tables
  repository/    Spring Data JPA
src/main/resources/templates/   Thymeleaf pages
scripts/         check-bilingual.mjs keeps the docs bilingual
```

### 3. Design decisions (please keep them, or discuss first)

| Decision | Why |
| --- | --- |
| Secrets stay out of git (`DB_PASSWORD`, `application-local.properties`, `firebase-service-account.json`) | The repository is public, and a MySQL password once leaked and had to be changed. |
| The public API returns no personal data and finds queues by UUID only | The API has no login. |
| The web pages and the app share the same services | The queue rules live in one place. |
| WebSocket updates and push alerts are sent after the transaction commits | Screens never read data that is not saved yet. |
| Changes to `/api/v1` need a matching change in the Android app | Installed apps keep calling the old shape. |
| Everything on GitHub is bilingual (Thai first, then English) | Teammates who are not strong in English can follow every step; separate translations drift. |

### 4. Making a change

1. **Pick or open an issue** with the bug or feature template, and leave real patient data out of it.
2. **Create a branch** from an up-to-date `main`: `git switch main && git pull && git switch -c fix/short-description`
3. **Make the change.** One topic per PR.
4. **Check locally** with the same commands CI runs, then try the changed flow against your local MySQL:
   ```bash
   node scripts/check-bilingual.mjs
   ./mvnw -B verify
   ```
5. **Commit** with an `English / ไทย` subject, imperative, under ~72 characters, e.g.
   `Add triage sort / เรียงคิวตามความเร่งด่วน`. If both do not fit, English subject and Thai as the first body line.
   Explain _why_ in the body, in Thai and then English.
6. **Push and open a pull request.** Title it like a commit (PRs are squash-merged, so the title becomes the commit on
   `main`). Write Thai first, then English below the `---` line. Add `Closes #<issue>`.
7. **Bilingual docs.** When you change README, CONTRIBUTING or SECURITY, change both languages in the same commit.

### 5. Review and merge

| Setting | Why |
| --- | --- |
| `main`: pull request and passing CI (`check-build`) required; no force push or deletion; applies to the maintainer too | Code that does not build or docs that are not bilingual cannot reach `main`. |
| Required approvals: **0** | There is one maintainer, and GitHub does not let you approve your own PR. **When a teammate joins, raise it to 1** and turn on "Require review from Code Owners". |
| Squash merge only; branches deleted after merge | One commit per topic on `main`. |
| Dependabot, secret scanning and push protection | See [SECURITY.md](SECURITY.md). |
