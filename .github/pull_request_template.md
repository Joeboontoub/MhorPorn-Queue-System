<!--
ชื่อ PR / PR title: "English / ไทย" เช่น "Add triage sort / เรียงคิวตามความเร่งด่วน" (ไม่เกินประมาณ 72 ตัวอักษร)
เขียนภาษาไทยก่อน แล้วเขียนเนื้อหาเดียวกันเป็นภาษาอังกฤษใต้เส้น ---
Write Thai first, then the same content in English below the --- line.
-->

## ทำอะไร

<!-- เปลี่ยนอะไร 1–2 ประโยค -->

## ทำไม

<!-- ปัญหาหรือเป้าหมาย  Closes #<เลข issue> -->

## ฝากผู้ตรวจ

<!-- จุดที่ไม่แน่ใจ, trade-off, งานที่จะทำต่อ -->

---

## What

<!-- What changes, in 1–2 sentences. -->

## Why

<!-- The problem or goal. Closes #<issue> -->

## Notes for the reviewer

<!-- Anything uncertain, trade-offs, follow-ups. -->

---

## ทดสอบอย่างไร / How I tested it

- [ ] `./mvnw verify` ผ่าน / passes
- [ ] `node scripts/check-bilingual.mjs` (เอกสารสองภาษา / bilingual docs)
- [ ] รันกับ MySQL ในเครื่องและลองขั้นตอนที่แก้ / Ran it against a local MySQL and tried the changed flow
- [ ] แก้ API `/api/v1` แล้วตรวจกับแอป Android / Changed `/api/v1` and checked it with the Android app
- [ ] ไม่มีข้อมูลผู้ป่วยจริงหรือรหัสผ่านใน PR / No real patient data or passwords in this PR

<!-- ภาพหน้าจอเมื่อแก้ UI (ใช้ข้อมูลทดสอบ) / Screenshots for UI changes (test data only) -->
