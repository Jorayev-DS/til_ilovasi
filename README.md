# So'z Daftari (APK)

Ilova internetsiz ishlaydi. Natijalar va qo'shgan so'zlaringiz faqat telefonning o'zida saqlanadi. Hech qanday server yoki baza ishlatilmaydi.

## APK olish
1. Shu fayllarni GitHub repozitoriyga yuklang (main shoxiga).
2. `.github/workflows/build-apk.yml` fayli ham bo'lishi shart.
3. Repozitoriyda **Actions** bo'limida "APK yig'ish" ishlaydi (5-10 daqiqa).
4. Tugagach **Releases** bo'limidan `soz-daftari.apk` ni yuklab, telefonda oching va o'rnating.

## O'zgartirish
`index.html` ni tahrirlab qayta yuklasangiz, APK o'zi qayta yig'iladi. Eski ilova ustiga o'rnatsangiz ma'lumot saqlanib qoladi, chunki imzo kaliti (`debug.keystore`) o'zgarmaydi.
