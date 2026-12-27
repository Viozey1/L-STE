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
Dahua, Hikvision, HiLook ve Uniview kamera ve kayıt cihazları APK derlemesinde
[CCTV Camera Database](https://www.cctv-database.com/api/) (CC0 1.0) kaynağından
hazırlanır. İlk ürün ekranında hazır katalog çevrimdışı açılır; Ayarlar'dan
güncellenebilir. Katalog ve kişisel fiyatlar ayrı tutulur; katalog güncellemesi
eski teklifleri veya kişisel fiyatları değiştirmez. Model ürünleri fiyatı
belirlenmeden teklife eklenmez. Kaynak fiyat, stok ve fotoğraf sağlamaz.
Disk, kablo ve diğer aksesuarlar özel ürün olarak eklenebilir.
Türkiye fiyat listeleri Ayarlar'da referans bağlantısı olarak sunulur.

## Derleme ve kalıcı APK imzası

JDK 17, Android SDK 35, Gradle 8.10.2 kullanılır. Yerel geliştirmede
`gradle :app:assembleDebug :app:lintDebug` kullanılabilir; debug APK dağıtılmaz.
Main'e push, GitHub Actions ANKA APK iş akışında imzasız release APK oluşturur
ve ayrı bir adımda sabit ANKA anahtarı ile imzalar. Dağıtım dosyası yalnızca
`ANKA-release.apk` olur; sürüm kodu GitHub Actions run number ile artar.

GitHub Actions Secrets: `ANKA_KEYSTORE_BASE64` (PKCS12 dosyasının base64 hali)
ve `ANKA_KEYSTORE_PASSWORD`. Anahtar takma adı `anka-release`.
Bu sırları değiştirmeyin veya silmeyin; özel anahtar ya da parola repoya
konulmaz. Bağımsız, güvenli anahtar yedeği saklanması önerilir.
`scripts/release-cert.sha256` sabit, herkese açık sertifika parmak izidir;
her release öncesi APK imza doğrulaması ve sertifika eşleşmesi zorunludur.
Eski debug sürümleri farklı imzalıdır; ilk release'e geçişte Android
mevcut kurulumun üzerine yüklemeye izin vermez. Önemli verileri korumadan
eski uygulamayı kaldırmayın. Release'ten sonraki güncellemeler aynı anahtarla
ve artan sürüm koduyla yapılır.


### Hazır disk ve aksesuarlar
APK içinde ayrı bir JSON var: `catalog_accessories.json`. Kayıtlar üretici ve satıcı ürün belgelerinden derlenen model ve teknik bilgilerden oluşur; her kayıtta kaynak bağlantısı bulunur. WD Purple, Seagate SkyHawk, CCTV/CAT kabloları, BNC/DC konnektörler, PoE anahtarları, güç adaptörleri ve montaj parçaları dahil. Kamera kataloğu güncellense bile bu çevrimdışı liste korunur. Fiyatlar kullanıcı tarafından belirlenir, görseller kategoriye özel temsilidir; kaynakların günlük stok veya fiyat bilgileri APK içine alınmaz.
