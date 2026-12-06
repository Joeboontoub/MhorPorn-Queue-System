<h1 align="center">🔒 ความปลอดภัย <sub>(Security policy)</sub></h1>

<p align="center">
  <a href="README.md"><b>← README</b></a>
  &nbsp;·&nbsp;
  <a href="#english">English ↓</a>
</p>

> ⚠️ ไฟล์นี้มีสองภาษาในไฟล์เดียว **แก้ภาษาหนึ่งต้องแก้อีกภาษาใน commit เดียวกัน**
> This file is bilingual. **Change the Thai and English sections together, in the same commit.**

---

## 🇹🇭 ภาษาไทย

### แจ้งช่องโหว่

**อย่าเปิด issue สาธารณะ** ให้แจ้งแบบส่วนตัวที่
[Security → Report a vulnerability](https://github.com/Joeboontoub/MhorPorn-Queue-System/security/advisories/new)
ผู้ดูแลจะตอบกลับภายใน 7 วัน และจะเปิดเผยรายละเอียดหลังจากแก้ไขแล้วเท่านั้น

### ขอบเขต

- เซิร์ฟเวอร์ Spring Boot ใน repo นี้ และ API `/api/v1` ที่แอป [MhorPorn-Queue-App](https://github.com/Joeboontoub/MhorPorn-Queue-App) ใช้ (ดูแลเฉพาะ `main` ล่าสุด)
- ระบบเก็บ**ข้อมูลผู้ป่วย** (ชื่อ เลขบัตรประชาชน เบอร์โทร อาการ สัญญาณชีพ) ช่องโหว่ที่ทำให้อ่านข้อมูลนี้ได้ถือเป็นเรื่องร้ายแรงที่สุด

### ความลับอยู่ที่ไหน

| ความลับ | เก็บที่ |
| --- | --- |
| รหัสผ่าน MySQL | ตัวแปร `DB_PASSWORD` หรือ `application-local.properties` (อยู่ใน `.gitignore`) |
| Firebase service account key | `firebase-service-account.json` (อยู่ใน `.gitignore`) |

### เหตุการณ์ที่ผ่านมา

รหัสผ่าน MySQL ในเครื่องของผู้พัฒนาเคยอยู่ใน `application.properties` (ต.ค.–พ.ย. 2026) รหัสนั้น**ถูกเปลี่ยนแล้ว**
และไม่ได้ใช้ที่อื่น แม้จะยังเห็นได้ในประวัติ git แต่ใช้งานไม่ได้แล้ว ตอนนี้รหัสอ่านจากไฟล์หรือตัวแปรที่อยู่นอก git
และเปิด secret scanning กับ push protection ไว้เพื่อบล็อกไม่ให้เกิดซ้ำ

### ข้อจำกัดที่รู้อยู่แล้ว (เวอร์ชันสาธิต)

repo นี้เป็นผลงานตัวอย่าง **ยังไม่พร้อมใช้กับผู้ป่วยจริง** จนกว่าจะแก้ข้อเหล่านี้:

- บัญชีพนักงานเป็นบัญชีทดสอบในหน่วยความจำ รหัส `1234` (มีแผนย้ายไปเก็บในฐานข้อมูล)
- ปิด CSRF ไว้ทั้งระบบ หน้าเว็บของพนักงานควรเปิด CSRF และปิดเฉพาะ `/api/v1/**`
- ยังรันแบบ HTTP ต้องอยู่หลัง HTTPS ก่อนใช้งานจริง

### สิ่งที่ repo นี้ทำไว้แล้ว

| มาตรการ | ป้องกันอะไร |
| --- | --- |
| ลิงก์สถานะคิวใช้ UUID สุ่ม และ API สาธารณะไม่ส่งข้อมูลส่วนตัว | เดาลิงก์ของคนอื่นไม่ได้ และอ่านข้อมูลผู้ป่วยผ่าน API ไม่ได้ |
| รหัสผ่านเข้ารหัสด้วย BCrypt | ถ้าข้อมูลหลุด จะไม่เห็นรหัสผ่านตรง ๆ |
| Secret scanning + push protection | GitHub บล็อกการ push ที่มี token หรือ key |
| Dependabot (Maven และ GitHub Actions) | แจ้งเตือนและเปิด PR เมื่อ dependency มีเวอร์ชันใหม่หรือมีช่องโหว่ |
| Ruleset ของ `main` | ต้องผ่าน pull request และ CI ห้าม force push และห้ามลบ branch |
| CI ใช้สิทธิ์แค่อ่าน ไม่มี secret ไม่ deploy และล็อก action ด้วย commit SHA | action ที่ถูกแก้ไขหรือถูกยึด tag จะไม่ถูกนำมารัน |

---

<a id="english"></a>

## 🇬🇧 English

### Reporting a vulnerability

**Do not open a public issue.** Report it privately at
[Security → Report a vulnerability](https://github.com/Joeboontoub/MhorPorn-Queue-System/security/advisories/new).
The maintainer replies within 7 days and discloses details only after a fix is released.

### Scope

- The Spring Boot server in this repository and the `/api/v1` API used by [MhorPorn-Queue-App](https://github.com/Joeboontoub/MhorPorn-Queue-App) (latest `main` only).
- The system stores **patient data** (names, ID card numbers, phone numbers, symptoms, vital signs). Anything that exposes it is the most serious kind of issue.

### Where secrets live

| Secret | Stored in |
| --- | --- |
| MySQL password | The `DB_PASSWORD` variable or `application-local.properties` (in `.gitignore`) |
| Firebase service account key | `firebase-service-account.json` (in `.gitignore`) |

### Past incident

The developer's local MySQL password was in `application.properties` (Oct–Nov 2026). That password **has been changed**
and was not used anywhere else; it is still visible in git history but no longer works. The password is now read from a
file or variable outside git, and secret scanning with push protection is on to stop it happening again.

### Known limitations (demo version)

This repository is a portfolio project and is **not ready for real patients** until these are fixed:

- Staff accounts are in-memory demo accounts with password `1234` (moving them to the database is planned).
- CSRF protection is disabled everywhere; it should be on for the staff pages and off only for `/api/v1/**`.
- It runs over plain HTTP; it must sit behind HTTPS before real use.

### What this repository already does

| Measure | Protects against |
| --- | --- |
| Random UUID status links; the public API returns no personal data | Guessing someone else's link, reading patient data through the API |
| BCrypt password hashing | Readable passwords if data leaks |
| Secret scanning + push protection | GitHub blocks pushes that contain tokens or keys |
| Dependabot (Maven and GitHub Actions) | Alerts and opens PRs for new or vulnerable dependency versions |
| Ruleset on `main` | Changes need a pull request and passing CI; no force pushes or deletion |
| CI with read-only permissions, no secrets, no deploys, actions pinned to commit SHAs | A modified or hijacked action tag cannot run |
