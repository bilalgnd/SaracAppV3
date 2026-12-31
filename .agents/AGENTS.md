# Proje Katmanları
- **app1**: Masaüstü React programı
- **app2**: Masaüstü programın Android eşlikçi uygulaması
- **webpage**: bilalgnd.shop/
- **web ui for app1**: bilalgnd.shop/pos
- **tv orders screen ui**: bilalgnd.shop/tv-sarac
- **tv app**: Android TV sipariş ekranı uygulaması (`app2/tv`)
- **bundle**: `app1` + `app2` + `tv app` üçlüsü (derleme/güncelleme paketleri)

# Kurallar
- Kullanıcı (sen) istemeden kesinlikle derleme YAPILMAYACAK.
- Otomatik veya izinsiz Git güncellemesi YAPILMAYACAK.
- Derleme çıktıları `exe-apk dist` klasörüne yapılacak.
- Derleme yapılmadan önce versiyon bilgisi kullanıcıya SORULACAK.
- `app2` (Android eşlikçi uygulaması) içinde yapılan değişiklikler wifi debug yoluyla test edilecek.
