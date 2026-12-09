# Photon — professional kamera ilovasi (Android)

Paket: com.photon.camera
minSdk 24 (Android 7) · targetSdk 34 · CameraX 1.3.4 · Java 17

## Interfeys
iPhone kamera uslubida: yuqori panel (flash · chevron · jonli kadr), zoom pill'lari,
rejim karuseli (TUN / PORTRET / FOTO / VIDEO / PRO), oq halqali shutter,
fokus kvadrati + quyoshcha ekspozitsiya slayderi, pastki chapda galereya miniature.

## Imkoniyatlar
- Suratga olish: ImageCapture -> Bitmap -> uslub -> MediaStore (Pictures/Photon)
- Video: VideoCapture + Recorder, FHD, MediaStore (Movies/Photon), pauza/davom
- Zoom: qurilma ZoomState'dan o'qiladi, faqat mavjud pill'lar ko'rsatiladi
- Tap-to-focus: AF|AE|AWB metering, 4s avto-bekor
- Ekspozitsiya: ExposureState orqali EV indeks
- PRO: Camera2Interop — ISO, shutter, WB (RGGB gains), qo'lda fokus
  (MANUAL_SENSOR capability tekshiriladi; yo'q bo'lsa EV/WB ishlaydi)
- Portret / Tun: ExtensionsManager BOKEH / NIGHT (mavjud bo'lsa)
- Fotografik uslublar: Standart, Boy, Sovuq, Iliq, Monoxrom, Vintage (ColorMatrix, saqlashda qo'llanadi)
- Taymer 3/10s, jonli kadr (3 seriya), to'r, gorizontal daraja (akselerometr)
- Old kamera oynasi, sana muhri, ovoz/haptika, ovoz tugmasi = shutter
- Galereya: RecyclerView, ochish / ulashish / o'chirish

## Qurish
1. ZIP'ni oching.
2. Android Studio: File -> Open -> "aperture-camera" papkasi.
3. Gradle Sync (SDK 34 + CameraX yuklanadi, internet kerak).
4. Build -> Build APK(s) -> app/build/outputs/apk/debug/app-debug.apk
5. Telefonga o'rnating, kamera ruxsatini bering.

Terminal:  gradle wrapper --gradle-version 8.7  &&  ./gradlew assembleDebug
Bulut:     .github/workflows/build-apk.yml tayyor (Actions -> Run workflow).

## Ruxsatlar
CAMERA, RECORD_AUDIO (video uchun), VIBRATE,
WRITE_EXTERNAL_STORAGE (faqat API<=28), READ_MEDIA_IMAGES/VIDEO (API 33+, galereya).

## Halol cheklovlar
- 0.5x ultra-keng faqat qurilma qo'llasa ko'rinadi.
- PRO ISO/shutter MANUAL_SENSOR talab qiladi.
- Portret bokeh ishlab chiqaruvchi kengaytmasiga bog'liq; yo'q bo'lsa oddiy rejim.
- Uslublar preview'da ko'rsatilmaydi, saqlangan JPEG'ga qo'llanadi (CameraX preview oqimi).
- Bu kod turli qurilmalarda sinovdan o'tkazilmagan; birinchi build'da logcat'ni kuzating.

## Ikonkalar
16 PNG: barcha zichliklar (48-192), adaptive foreground (108-432),
monochrome qatlam (Android 13 tematik ikonkalari) va Play Store 512px.
Uslub: lens · fon: titanium · aksent: #C9CFD6
