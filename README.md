# 🍞 Just Bread

Görevlerini, rutinlerini ve hedeflerini tek yerde toplayan sade bir Android uygulaması.

Fikir basit: uygulamayı açtığında **Bugün** ekranı sana ne yapman gerektiğini söyler. Rutinlerin 🔥 seri tutar, büyük hedeflerin her gün girdiğin sayıyla ilerler, pazar akşamı haftanın kısa bir özetini alırsın.

> Kotlin ve Jetpack Compose ile yazıldı. Tamamen çevrimdışı çalışır: bütün veriler cihazda (Room/SQLite) durur. Hesap, sunucu ya da reklam yoktur.

---

## Özellikler

### 🏠 Bugün
- **Tek "Ekle" butonu** her şey için. "Ne zaman?" sorusuna göre davranır:
  - 📌 **Bugün**: bugün görünür. Bitmezse ertesi gün kırmızıyla, "gecikti" olarak en üstte kalır.
  - ⏳ **Birkaç gün içinde**: 1–7 gün sonrası için son tarih. O güne kadar her gün Bugün'de, kalan günle görünür.
  - 📅 **İleri tarih**: günü gelene kadar **Yaklaşan** listesinde bekler, günü gelince Bugün'e düşer. Toplam hedefle seçilirse son tarih olur (ör. "31 Aralık'a kadar 1300 şınav").
  - 🎯 **Tarihsiz**: acelesi olmayan iş. Bitirene kadar Bugün'de durur.
  - 🔁 **Tekrarlı**: rutin. Her gün, belirli günler, birkaç günde bir ya da haftada X kez olabilir.
- **Takip şekilleri**
  - ✔ Bitti işareti
  - 🔢 Günlük miktar: rutinlerde "bugün kaç sayfa?" gibi
  - 📈 Toplam hedef: görevlerde "300 sayfa" gibi, ilerleme çubuğuyla. Son tarih varsa her gün **günlük pay** gösterilir ("Bugün 30 / 49 şınav"); pay dolunca o gün ✓ bitti sayılır.
- **⏱ Ortalama süre**: rutinlere dakika girilebilir, Bugün'de "Her gün · ⏱ 15 dk" diye görünür.
- **🗂 Rutin grupları**: benzer rutinleri kendi emojin ve başlığınla bir araya topla (ör. 💊 Takviyeler). Her grup Bugün'de ayrı kartta görünür; başlığa dokununca adı, emojisi değişir ya da grup silinir.
- **🔥 Seri sayacı**: rutini haftada en az 4 gün yaptıkça seri sürer ve yaptığın her gün eklenir. 4'ten fazlası ekstra sayılır ("✓ +1 ekstra"). Haftada 4 günden az planlı rutinlerde planlı günlerin hepsi yeter. Tutmayan haftada seri sıfırlanır.
- **📅 Geçmiş gün**: rutini düzenlerken son 7 günden unuttuğunu işaretle.
- **⏸️ Ara ver**: tatil ya da hastalıkta rutini 3 gün, 1–2 hafta ya da sen açana kadar durdur; serisi donar.
- **Yarına at**: geciken görevi tek dokunuşla ertele (geri alınabilir).
- **↕ Sırala**: rutinleri istediğin sıraya diz.
- Bir öğeye dokununca düzenleme ekranı açılır. Silme de oradadır.

### 🎯 Hedefler
- **Esnek hedef kartı.** Zorunlu olan tek şey ad. Son tarih, sayı hedefi (ör. *120 / 300 sayfa*, altında otomatik **%40 tamamlandı** çubuğuyla) ve bağlı rutinler isteğe bağlıdır. Doldurmadığın alan kartta hiç görünmez.
- **Bağlı rutinler**: rutine Bugün'de girdiğin miktar (ör. 25 sayfa) hedefin sayısına da eklenir.
- **Tamamlama**: sayıya ulaşınca "🎉 Hedefi tamamladın mı?" diye sorar. İstediğin zaman "Tamamladım" diyerek hedefi 📦 arşive kaldırabilirsin.
- Bağlı rutinlerin serisi hedef kartında görünür.

### 📊 Özet
- **‹ Bu hafta ›**: oklarla geçmiş haftalara bakılabilir
- **⛓️ Zincirim**: seçtiğin rutinin yıllık zinciri. Her halka bir hafta; haftada 4 gün yapınca halka kapanır. Karta dokununca tarihli büyük hali açılır. (Fikir: Barış Özcan'ın "Zinciri Kırma" takvimi, [barisozcan.com](https://barisozcan.com))
- **📋 Rutin karnesi**: her rutin için Pzt–Paz noktaları (● yaptın, ○ kaçırdın), "yapılan / planlı" ve grup yüzdesi
- Miktarlı rutinlerde haftalık toplam ve günlük ortalama ("Bu hafta 100 şınav · günde ort. 33,3 · ▲ +5")
- **⏱ Rutinlere ayırdığın süre**
- Biten görevler ve 15 seviyelik rozetler (İlk İz → Sonsuz), en iyi rutininin puanıyla açılır: seriyi sürdüren haftalarda yapılan her gün 1 puan
- **Haftalık hedef değerlendirmesi**: ✅ ilerledi / ⏸ durdu (7 gündür ilerleme yoksa)

### ⚙️ Ayarlar
Her sekmenin sağ üstündeki ⚙️ ikonundan açılır.
- **Tema:** Sistem / Açık / Koyu
- **🎨 Renkler:** açık temada *Kum ve Adaçayı* ya da *Sis Mavisi*, koyu temada *Gece Ormanı* ya da *Mürekkep ve Lavanta* (göz yormayan yumuşak zeminler)
- **Yazı boyutu:** Küçük / Orta / Büyük
- **Hakkında:** sürüm ve GitHub linki

### 🔔 Bildirimler
- **⏰ Saat kaçta yapacaksın?** Görev ya da rutin eklerken saat seçilir (08:00, 09:00, 12:00, 18:00, 21:00 ya da başka saat). O saatte hâlâ yapılmadıysa tam dakikasında, işin adına göre yazılmış özel bir bildirim gelir (ör. 💊 takviye, 📚 kitap, 📞 arama, 💳 fatura); her gün farklı bir cümleyle. Bugün ekranında saat görünür, geçince kırmızı "saati geçti" yazar.
- Akşam 21:00'de "🔥 Serin bozulmak üzere" uyarısı (sadece bugün yapmazsan hafta tutmayacaksa)
- Pazar akşamı haftalık özet bildirimi (duran hedefler dahil)

---

## 📲 İndir

En son sürümün APK dosyası [Releases](https://github.com/justbread04/bread-not/releases/latest) sayfasında.

1. Telefondan `JustBread-vX.Y.Z.apk` dosyasını indir.
2. Açınca Android "bilinmeyen kaynaklardan yükleme" izni ister: tarayıcına bu izni bir kez ver.
3. **Yükle**'ye bas. Önceki sürüm kuruluysa üstüne güncellenir, verilerin kalır.

Değişiklikler için [CHANGELOG.md](CHANGELOG.md), sıradaki işler için [BACKLOG.md](BACKLOG.md).

---

## Teknolojiler

| Alan | Kullanılan |
|---|---|
| Dil | Kotlin |
| Arayüz | Jetpack Compose, Material 3 |
| Gezinme | Navigation Compose |
| Veri | Room (SQLite) + KSP, sürümlü şema ve AutoMigration |
| Arka plan | WorkManager (15 dakikada bir kontrol) |
| Mimari | Repository + ViewModel + `StateFlow`/`combine` |
| Test | JUnit 4 (seri ve hedef mantığı) |

- **minSdk** 26 (Android 8.0), **targetSdk** 37
- Java 17

## Proje yapısı

```
app/src/main/java/com/breadnot/app/
├── data/      Room tabloları, DAO, veritabanı, Repository, Prefs
├── domain/    Saf mantık: seriler, hedefler, görevler, biçimlendirme, renk paletleri, görünüm ayarları
├── ui/
│   ├── today/    Bugün ekranı, Ekle sayfası, rutin bileşenleri
│   ├── goals/    Hedef listesi, hedef detayı, hedef sayfası
│   ├── summary/  Haftalık özet
│   ├── settings/ Ayarlar ve palet seçici
│   └── theme/    Paletten Material 3 teması
└── work/      ReminderAlarm (tam saatli hatırlatmalar), CheckWorker (yedek kontrol, seri uyarısı, pazar özeti), Notifier
app/schemas/   Room şema geçmişi (v1 → v13)
```

## Derleme ve çalıştırma

Gerekenler: güncel bir **Android Studio** ve Android SDK.

```bash
git clone https://github.com/justbread04/bread-not.git
cd bread-not
./gradlew assembleDebug        # APK oluşturur
./gradlew installDebug         # bağlı cihaza ya da emülatöre kurar
./gradlew testDebugUnitTest    # birim testlerini çalıştırır
```

Ya da klasörü Android Studio'da açıp **Run ▶**'a bas.

> İlk açılışta bildirim izni istenir (Android 13+). Hatırlatmalar ve haftalık özet için gereklidir.

## Yol haritası (v2 fikirleri)

- Takvim / zaman çizelgesi görünümü
- "Plandan geride kaldın" uyarısı

---

Kişisel proje. Geri bildirim ve öneriler memnuniyetle karşılanır. 🙌
