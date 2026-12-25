# Değişiklikler

## v2.0.0 (2026-12-25)
- **📅 Geçmiş günü işaretleme:** Rutini düzenlerken son 7 gün görünür; unutulan güne dokunup işaretlenir ya da yanlış işaret kaldırılır. Miktarlı rutinlerde o günün miktarı sorulur ve bağlı hedefe o günle eklenir.
- **⏸️ Rutine ara verme:** 3 gün, 1 hafta, 2 hafta ya da sen açana kadar. Aradaki rutin Bugün'de "Ara verilenler" altında durur, hatırlatma gelmez ve serisi donar. "Devam et" ile hemen geri gelir.
- **Yarına at:** Geciken görev tek dokunuşla yarına ertelenir; "Geri al" ile vazgeçilebilir. Toplam hedefli görev Bugün'de kalır, son tarihi yarın olur.
- **↕ Sırala:** Rutinler istenen sıraya dizilir; Bugün, Özet ve Zincirim aynı sırayı kullanır.
- Alttaki bilgi çubuğu seçili paletin renklerini kullanır.
- Veritabanı v13: rutinlere ara ve sıra sütunları eklendi, kullanılmayan kayıt türü sütunu kaldırıldı (veriler korunur).
- Kod temizliği: gereksiz yorumlar ve kaldırılmış özelliklerin kalıntıları silindi.

## v1.9.1 (2026-12-25)
- **🔥 Yeni seri kuralı:** Rutini haftada (Pazartesi–Pazar) en az 4 gün yapmak seriyi sürdürür; hangi günler olduğu önemli değildir. Seri yapılan günleri sayar, 4'ten sonraki ekstra günler de eklenir. Hafta gereken günün altında biterse seri sıfırlanır.
- Haftada 4 günden az planlı rutinlerde (ör. 2 günde bir ya da haftada 2 kez) planlı günlerin hepsini yapmak yeter. Rutinin eklendiği haftada sadece kalan günler sayılır. Zincirim'deki halkalar da aynı kuralla kapanır.
- Bugün'de serinin altında haftanın durumu görünür: "hafta 2/4", "✓ hafta tamam", "✓ +1 ekstra".
- **🏅 Rozetler puanla açılır:** seriyi sürdüren haftalarda yapılan her gün 1 puan, ekstralar dahil; en iyi rutinin puanı sayılır ve seri bozulsa da silinmez. Seviyeler: 4, 8, 16, 28, 40, 56, 76, 100, 130, 160, 208, 260, 312, 364, 500 puan.
- Akşamki "Serin bozulmak üzere" uyarısı artık sadece bugün yapılmazsa hafta tutmayacaksa gelir.
- Dondurma hakkı kaldırıldı. Veritabanı v12: donmuş gün kayıtları silinir, yapılan günler korunur.

## v1.9.0 (2026-12-25)
- **⛓️ Zincirim:** Özet'e yıllık zincir eklendi. Her halka bir hafta; rutin haftada 4 gün yapılınca halka kapanıp boyanır, 5-7. günler halkanın dışına çizgi ekler. Yarım kalan hafta yarım kalır.
- Özet'teki kart zinciri sonsuzluk işareti olarak gösterir; dokununca tarihli ve aylı kum saati ekranı açılır. Rutin ve yıl oradan seçilir, seçilen rutin hatırlanır.
- Halkalar Bugün'deki işaretlerden kendiliğinden dolar, geçmiş kayıtlar da görünür. Haftada 4 günden az planlı rutinlerde halka, planlı günlerin hepsi yapılınca kapanır. Dondurulan günler halkayı doldurmaz.

## v1.8.1 (2026-12-21)
- **🏅 Yeni rozetler:** Özet'teki rozetler 15 seviyelik yeni görsellerle değişti: İlk İz, Ritim, Kalıp, Karat, Monolit, Mutlak, Eksen, Matris, Prizma, Çelik, Zirve, Kronos, Kadran, Öz, Sonsuz. Seviyeler en uzun rutin serine göre açılır (1, 3, 7, 14, 21, 30, 45, 60, 90, 120, 180, 240, 300, 365, 500 gün); kilitli olanlar gri görünür. Başlığın altında sonraki seviyeye kaç gün kaldığı yazar.
- **⏰ Saat kaçta yapacaksın?** Artık hem görevlerde hem rutinlerde Ekle sayfasında saat sorulur: Saat yok, 08:00, 09:00, 12:00, 18:00, 21:00 ya da 🕐 Başka saat.
- O saatte iş hâlâ yapılmadıysa **tam dakikasında** bildirim gelir. Mesajı uygulama işin adına göre yazar (💊 takviye, 📚 kitap, 🏃 spor, 📞 arama, 💳 fatura, 🧠 ders…) ve her gün farklı bir cümle seçer; rutinlerde seri de hatırlatılır. Ekle sayfasında bildirimin örneği görünür.
- Görevlerde hatırlatma bitirene kadar her gün, rutinlerde planlı günlerde gelir; günde en fazla bir kez.
- Bugün ekranında saat "⏰ 09:00" olarak görünür; saati geçmiş ve yapılmamışsa ekran açıkken bile kendiliğinden kırmızı "saati geçti" olur.
- Telefon yeniden açılınca ya da saat dilimi değişince hatırlatmalar yeniden kurulur.
- Veritabanı v11: görevlere hatırlatma saati sütunu eklendi (veriler korunur).

## v1.8.0 — 2026-12-18
- Göz yormayan 4 yeni renk paleti eskilerin yerine geldi: açık temada **Kum ve Adaçayı** ve **Sis Mavisi**, koyu temada **Gece Ormanı** ve **Mürekkep ve Lavanta**. Saf beyaz/siyah yerine yumuşak zeminler; tüm yazılar okunaklılık sınırını (4.5:1) geçer. Eski palet seçili olanlar otomatik olarak yeni varsayılana geçer.
- Ayarlar'daki palet kutuları ana, hedef ve görev renklerini gösterir.

## v1.7.2 — 2026-12-09
- Özet sadeleşti: üstteki motivasyon mesajı, "✨ Haftanın öne çıkanları" ve "En uzun aktif rutin serin" kaldırıldı.

## v1.7.1 — 2026-12-09
- Özet rutin odaklı yenilendi: "‹ Bu hafta ›" oklarıyla geçmiş haftalar görülebilir.
- Rutin karnesi: her rutin için Pzt–Paz noktaları ve "yapılan / planlı", gruplara göre kartlar ve grup yüzdesi.
- Miktarlı rutinlerde "Bu hafta 100 şınav · günde ort. 33,3 · ▲ +5" özeti (eski ortalama kartının yerine).
- "⏱ Rutinlere ayırdığın süre" ve "✨ Haftanın öne çıkanları" (en verimli gün, aksatılmayan ve kaçırılan rutinler).

## v1.7.0 — 2026-12-09
- Sayılı hedeflerde (ör. 50 / 1300 şınav) sayının altında **tamamlanma çubuğu** ve "%3 tamamlandı" yazısı; yüzde girilen sayıdan otomatik hesaplanır. Hedef detayında kalan miktar da yazar ("1250 kaldı").
- Ayarlar açıkken alt menüdeki Bugün / Hedefler / Özet'e basınca doğrudan o sayfaya gidilir (önceden sekmeye dönünce yine Ayarlar açılıyordu).
- Özet'teki "📖 Kitap kurdu" rozeti, her birimi (sayfa, şınav, km…) saydığı için "🏆 Binlik kulüp" oldu.

## v1.6.0 — 2026-12-07
- Hedefe bağlı rutine Bugün'de girilen miktar (ör. 25 sayfa) artık hedefin sayısına da ekleniyor. Miktar değiştirilirse sadece fark eklenir, işaret kaldırılırsa geri alınır. Hedef dolunca Bugün'de de "🎉 Hedefi tamamladın mı?" sorulur.
- Hedeflerdeki **Adımlar** özelliği kaldırıldı (adımlar, "Bugün yap" ve Bugün ekranındaki adım satırları). Kayıtlı adımlar silinir; hedefin adı, son tarihi, sayısı ve bağlı rutinleri aynen kalır.
- Hedef detayında "🎉 Tamamladım, arşive kaldır" düğmesi artık her aktif hedefte var (sayısı olmayan hedefler de bitirilebilsin diye).
- **Rutin grupları**: rutin ekle/düzenle sayfasındaki "🗂 Grup" satırından bir grup seçilir ya da "+ Yeni grup" ile hazır listeden emoji ve başlık verilerek oluşturulur. Her grup Bugün'de kendi kartında, kendi "X kaldı" sayacıyla görünür; gruba girmeyenler "🔁 Rutinler"de kalır. Grup başlığına (✎) dokununca grup düzenlenir ya da silinir; silinen grubun rutinleri "🔁 Rutinler"e döner.

## v1.5.1 — 2026-12-05
- Kod temizliği: iki ayrı tarih seçme penceresi tek ortak parçada birleşti, tekrar eden gri açıklama yazıları ortak `Hint` ile çiziliyor, kullanılmayan importlar ve gereksiz `mipmap-anydpi-v26` klasörü kaldırıldı. Görünüşte değişiklik yok.
- README güncel özelliklere göre yenilendi.

## v1.5.0 — 2026-12-05
- **⚙️ Ayarlar sayfası:** Bugün, Hedefler ve Özet başlıklarının sağ üstündeki ⚙️ ikonundan açılır.
  - **Görünüm:** Tema (Sistem / Açık / Koyu) ve 🎨 Renkler. Palet seçimi Özet'ten buraya taşındı.
  - **Stil:** Yazı boyutu (Küçük / Orta / Büyük); bütün yazılar birlikte değişir.
  - **Hakkında:** Sürüm numarası ve GitHub sayfası linki.
- Tema "Koyu" ya da "Açık" seçilince uygulama telefonun temasından bağımsız açılır; durum çubuğu ikonları da buna uyar.

## v1.4.0 — 2026-12-05
- **Renk paletleri:** Özet ekranının altındaki 🎨 Renkler kartından seçilir. Telefon açık temadayken **Odak ve Dopamin** ya da **Zihinsel Dinginlik**, koyu temadayken **Gece ve Minimal** ya da **Yüksek Enerji** seçilebilir. Her tema kendi seçimini hatırlar.
- Uygulama artık renklerini duvar kağıdından (Material You) almıyor; seçili paleti kullanıyor.

## v1.3.0 — 2026-12-05
- **Son tarihli toplam hedef:** Ekle → 📅 İleri tarih + 📈 Toplam hedef ile "31 Aralık'a kadar 1300 şınav" gibi hedefler eklenebiliyor. Görev hemen Bugün'de görünür, eklerken "Günde ~49 şınav (27 gün)" diye tahmin gösterir.
- **Günlük pay:** Bugün ekranında "Bugün 30 / 49 şınav" yazar. Pay her gün kalan miktar ÷ kalan gün olarak yeniden hesaplanır: bir gün atlarsan biraz artar, fazla yaparsan azalır.
- Günlük pay dolunca görev o gün için ✓ bitti sayılır ("✓ Bugünlük tamam") ve üstteki "X / Y bitti" sayısına katılır. Ertesi gün yeni pay başlar.

## v1.2.1 — 2026-12-05
- Ortalama süre alanının altındaki hazır 5 · 10 · 15 · 30 · 60 dk düğmeleri kaldırıldı; süre sadece elle yazılıyor.

## v1.2.0 — 2026-12-05
- Rutinlere **⏱ ortalama süre** eklendi. Eklerken ya da düzenlerken dakikayı yazabilirsin.
- Süre, Bugün ekranında rutinin altında görünür (ör. "Her gün · ⏱ 15 dk"). Boş bırakılırsa görünmez.

## v1.1.0 — 2026-12-05
- Uygulamanın adı **Just Bread** oldu.
- Özet ekranının en altında sürüm numarası görünüyor.
- İlk GitHub sürümü: APK artık Releases sayfasından indirilip telefona kurulabiliyor.

## v1.0
- Bugün · Hedefler · Özet sekmeleri
- Görevler, rutinler ve 🔥 seriler
- Esnek hedef kartı, "Bugün yap" adımları, arşiv
- Rutin hatırlatma, 21:00 seri uyarısı, pazar özeti bildirimi
