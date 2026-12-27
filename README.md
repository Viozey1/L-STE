# ANKA Güvenlik Sistemleri

Türkçe, internet gerektirmeyen Android fiyat listesi ve teklif uygulaması.
Kamera, kayıt cihazı, disk, aksesuar ve işçilik kataloğu; müşteri yönetimi;
dört adımlı teklif, indirim, KDV, PDF önizleme ve paylaşım, onay durumları,
onaylanmış tekliflerden dönemsel ciro/kâr.

## Tasarım kuralı

`AnkaUi.java` tek görsel yönetim merkezidir. Programatik Android View sistemi,
ortak tasarım token'ları, kart/button/input üreticileri, ikonlar, ekran düzeni,
ANKA marka geometrisi ve PDF şablonu burada tutulur. Yeni ekranlar ayrı tema
veya XML kullanamaz. `styles.xml` yalnızca Android açılış/sistem çubuğu temasını,
`anka_mark.xml` tek ortak logo kaynağıdır; launcher, ana ekran ve PDF bu kaynağı kullanır. `colors.xml` Android sistem temasıyla ortak renkleri sağlar.
`scripts/check_ui_gate.py` bu sınırı CI'da kontrol eder.

## Veriler

Fiyatlar tam sayı kuruş olarak tutulur. Teklifler ürün ve müşteri anlık
görüntülerini saklar. Maliyet ve kâr PDF'ye yazılmaz; PDF önizlemesi doğrudan
paylaşılacak PDF'nin render'ıdır. Tüm veri yerelde saklanır, sunucu yoktur.
İlk açılış boş katalogla başlar. Ayarlar'daki örnek ürünler gerçek piyasa
verisi değildir; kullanıcı düzenleyebilir.

## Derleme

JDK 17, Android SDK 35, Gradle 8.10.2 kullanılır.
`gradle :app:assembleDebug :app:lintDebug`
Main'e push, GitHub Actions ANKA APK derlemesini otomatik başlatır.
