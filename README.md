# carlauncher-github

**Jazz Home** หน้าโฮมสำหรับจอ Android ในรถ Honda Jazz (Android 8 ขึ้นไป) เขียนเอง ตัวแอปไม่ใช้ไลบรารีภายนอก ไม่เกี่ยวข้องกับ Honda

- ความเร็วจาก GPS, ทริป A/B, ประวัติ และค่าน้ำมันโดยประมาณ
- หน้าตา 13 แบบ พร้อมแผงกระจกปรับความใสได้
- ล้อรถในรูปหมุนตามความเร็ว (ช่วงเร็วลดรอบลงเพื่อให้ตาเห็นว่าหมุน)
- ดูแลรถ: จดเติมน้ำมัน เตือนน้ำมันเครื่อง ยาง ภาษี ประกัน
- สลับหน้าตากลางวัน/กลางคืนตามเวลาพระอาทิตย์
- โหมดสนามแข่ง: ความเร็ว แรง G เวลา 0-100 และกราฟ คำนวณจาก GPS
- รอบเครื่อง อุณหภูมิน้ำ โหลด และแบตเตอรี่ ผ่านตัวอ่าน OBD2 (ELM327 แบบ Bluetooth Classic หรือ Wi-Fi) อ่านอย่างเดียว
- สำรองข้อมูลเป็นไฟล์และนำกลับมาได้
- เพลงที่กำลังเล่น, อากาศ, PM2.5, ปุ่มลัด และสีธีม

## สร้าง APK

ติดตั้ง JDK 17+, Gradle 8.14 และ Android SDK 35 แล้วรัน

```
gradle :app:testReleaseUnitTest :app:assembleRelease
```

- เพิ่ม `versionCode` และ `versionName` ใน `app/build.gradle` ทุกครั้งที่ออกรุ่นใหม่
- รูปรถ: `art/draw_jazz.py` สร้างมุมหน้า และ `art/draw_jazz_views.py` สร้างมุมข้างกับมุมหลัง

## กุญแจเซ็นแอป

ไม่อยู่ใน repo นี้ และอย่าใส่ลงมา ให้วาง `jazzhome.jks` และ `signing.properties` (`storePassword`, `keyAlias`, `keyPassword`) ไว้ในโฟลเดอร์ `key/` ถ้าไม่มี จะได้ APK ที่ยังไม่เซ็น ถ้ากุญแจหาย จะอัปเดตทับแอปเดิมไม่ได้

## โค้ดจากโปรเจกต์อื่น

`CarData.java` ปรับจาก [CarOps](https://github.com/homelouis/CarOpsLauncher) © 2026 homelouis, MIT License ข้อความเต็มอยู่ใน `app/src/main/res/raw/licences.txt`

## ข้อมูลจาก

อากาศและฝุ่น: Open-Meteo.com (CC BY 4.0)
