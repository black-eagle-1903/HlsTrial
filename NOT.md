# HLS indirme denemesi: Android

## Amaç
Mimariyi Kotlin'e uyarlamadan önce iki soruyu yanıtlamak:
1. Sorunlu siteler Android'den indirilebiliyor mu?
2. `MediaExtractor` / `MediaMuxer`, HLS parçalarını (TS ve fMP4, video ve ses ayrı olsa da) düzgün MP4'e çeviriyor mu?

## Başlangıç
- Ekteki `HlsTrial` başlangıç projesi temel alınır (Java, üçüncü taraf kütüphane yok, GitHub Actions APK derler). Şu an uygulama içi tarayıcıyla adres yakalar ve kısa bir rapor gösterir; APK henüz derlenmedi. Eski remux uygulamasının kodu `reference/` klasöründedir.
- Cihazlar: Huawei MediaPad T5 (Android 8, `minSdk 26` korunur) ve Samsung Galaxy Tab A9+ (Android 16).

## Kapsam
- Girdi: playlist adresi ya da kaydedilmiş playlist dosyası (dosyada asıl adres de sorulur); isteğe bağlı `User-Agent` ve `Referer`.
- Master playlist'te kalite ve ses seçimi.
- Parçaları indirme, birleştirme, seçilen yere MP4 yazma.
- Ekranda anlaşılır hata: hangi adım, hangi HTTP kodu.

## Tanı raporu
Her deneme, başarılı olsun olmasın, paylaşılabilir bir metin raporu üretir:
- Playlist ve segmentlerin geldiği sunucu adları ve sayısı.
- Segment uzantıları, `Content-Type` ve ilk baytlardan anlaşılan gerçek biçim.
- İsteğin hangi header adlarıyla (değerleri değil) kabul ya da reddedildiği, HTTP kodları.
- Şifreleme, byte-range, discontinuity, ayrı ses, canlı yayın etiketleri (desteklenmeyen özellik de raporlanır).
- Hatanın hangi adımda çıktığı; `MediaExtractor` ve `MediaMuxer` hata metni.

Raporda token, cookie, URL yolu ve sorgu parametresi bulunmaz. Raporlardan çıkan örnekler, anonimleştirilerek test dosyasına dönüştürülür.

## Adres bulma
Uygulama içi WebView: kullanıcı sayfayı açıp videoyu oynatır, adında `m3u8` geçen istekler `Referer` ve `User-Agent` ile yakalanır. Uzantısız playlist'ler ve cookie gönderimi henüz yok; deneme bunların gerekip gerekmediğini göstermeli. WebView sayfanın betiklerini ve reklamlarını çalıştırır: JavaScript köprüsü eklenmez, web dışı yönlendirmeler engellenir.

## Kapsam dışı
Şifreli ya da DRM'li içerik (yalnız tespit edilip raporlanır), CAPTCHA çözme, giriş veya ödeme engeli aşma, canlı yayın, byte-range, resume, arka planda indirme.

## Güvenlik
- Yalnız `http` ve `https`; playlist içinden yerel dosya başvurusu reddedilir.
- URL'deki token'lar loglara ve ekrana yazılmaz.
- `Referer` başka sunuculara yalnız kök adres biçiminde gönderilir.

## Sonuç nasıl değerlendirilir
Her tablet için: indirme oldu mu, video açılıyor mu, ileri sarılıyor mu, ses ile görüntü eşzamanlı mı.

Bu deneme masaüstündeki site erişimini yanıtlamaz; o ayrıca araştırılacak. Python mimarisi (`v2.4.4`) sonuç belli olana kadar bekler.

## Public repo
Site adları, gerçek playlist adresleri, tanı raporları, cookie ve token repoya ya da issue'lara konmaz. Test örnekleri uydurma sunucu adlarıyla yazılır.
