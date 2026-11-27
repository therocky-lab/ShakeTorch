# Shake Torch

Phone ko shake karne par torch on/off karne wala Android app. Sirf tab kaam karta hai jab **screen on** ho (lock ya unlock dono mein). Screen off hone par sensor band ho jata hai, isliye battery use bahut kam hai.

## Features
- 3 jor ke jhatke = torch toggle
- Screen off => sensor off + torch off
- Auto-off timer (1 / 2 / 5 / 10 / 15 min)
- Pocket protection (proximity sensor)
- Battery 10% se kam ho to torch on nahi hogi
- Camera permission nahi chahiye

## APK kaise banayein
**GitHub se:** repo ke *Actions* tab mein *Build APK* workflow chalao, phir run ke andar *Artifacts* se `ShakeTorch-debug-apk` download karo.

**Android Studio se:** project open karo aur *Build > Build APK(s)*.

## Settings
- Sensitivity: `ShakeService.kt` mein `SHAKE_G` (kam value = zyada sensitive)
- Minimum battery: `MIN_BATTERY`

## Dhyan rakhein
Xiaomi/Oppo/Vivo/Realme/Samsung par is app ke liye *Autostart* on karo aur battery saver mein *No restrictions* chuno, warna system service band kar sakta hai.
