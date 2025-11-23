# Janken (Taş-Kağıt-Makas Oyunu)

Bu proje, modern Android geliştirme teknolojileri kullanılarak oluşturulmuş, kamera ile el
hareketlerini tanıyan bir Taş-Kağıt-Makas oyunudur.

## Teknolojiler ve Mimari

Bu proje, Google tarafından önerilen modern Android uygulama mimarisi prensipleri üzerine
kurulmuştur.

* **UI Katmanı:** Tamamen [Jetpack Compose](https://developer.android.com/jetpack/compose) ile
  oluşturulmuştur.
    * **Tasarım:** [Material 3](https://m3.material.io/) tasarım sistemi kullanılmıştır.
    * **Navigasyon:** Ekranlar arası
      geçişler, [Navigation Compose](https://developer.android.com/jetpack/compose/navigation)
      kütüphanesi ile yönetilmektedir.
* **Asenkron Operasyonlar:
  ** [Kotlin Coroutines & Flow](https://kotlinlang.org/docs/coroutines-guide.html) kullanılarak
  yönetilmektedir.
* **Kamera Entegrasyonu:** [CameraX](https://developer.android.com/training/camerax) kütüphanesi ile
  kamera görüntüsü canlı olarak alınmaktadır.

### El Hareketi Tanıma: MediaPipe

Bu projenin en önemli özelliklerinden biri, kamera görüntüsünden el hareketlerini (Taş, Kağıt,
Makas) gerçek zamanlı olarak tanımasıdır. Bu işlevsellik,
Google'ın [MediaPipe](https://developers.google.com/mediapipe) kütüphanesinin **Gesture Recognizer**
görevi kullanılarak sağlanmıştır. MediaPipe'ın bu
özelliğini [canlı demoda](https://mediapipe-studio.webapps.google.com/demo/gesture_recognizer)
deneyebilirsiniz.

* Kullanıcının kameraya gösterdiği el hareketi, `GameScreen` içerisinde analiz edilir.
* Tanınan hareket (`Closed_Fist`, `Open_Palm`, `Victory`), oyunun mantığına uygun şekilde Taş, Kağıt
  veya Makas olarak yorumlanır ve kullanıcının hamlesi olarak kabul edilir.

### Oyun Mantığı: `janken-lib.cpp`

Oyunun yapay zekası, yani makinenin bir sonraki hamleyi tahmin etme mantığı, C++ ile yazılmış ve
JNI (Java Native Interface) aracılığıyla projeye dahil edilmiş olan `janken-lib.cpp` dosyasında yer
almaktadır.

Bu dosyadaki algoritma, Kyoto Üniversitesi'nden **Profesör Shigeru Shinomoto**'nun geliştirdiği bir
fikre dayanmaktadır. Profesör Shinomoto'nun orijinal çalışmasına ve diğer
projelerine [bu linkten](https://sites.google.com/view/shigerushinomoto/) ulaşabilirsiniz.

Temel mantık, üç farklı boyutta geçmiş hamle verisini (`N=2, 5, 10`) analiz eden üç ayrı "
Perceptron" modelini aynı anda çalıştırmaya dayanır:

1. **Tahmin:** Her model, kullanıcının geçmiş hamlelerine bakarak bir sonraki hamlesini (Taş, Makas
   veya Kağıt) tahmin etmeye çalışır. Bu üç modelin tahminleri toplanarak en olası hamle bulunur.
2. **Karşı Hamle:** Makine, tahmin edilen bu en olası hamleyi yenecek olan karşı hamleyi oynar. (
   Örneğin, kullanıcının TAŞ oynayacağı tahmin ediliyorsa, makine KAĞIT oynar).
3. **Öğrenme:** Kullanıcının gerçek hamlesi belli olduğunda, her bir modelin tahmini bu gerçek hamle
   ile karşılaştırılır. Eğer bir modelin tahmini yanlış ise, o modelin "ağırlıkları" (weights),
   gelecekte daha doğru tahmin yapacak şekilde güncellenir. Bu, makinenin zamanla kullanıcının oyun
   stiline adapte olmasını ve onu yenme olasılığını artırmasını sağlar.
4. **Tarihçe Güncelleme:** Yapılan son hamle, bir sonraki tahmin için kullanılmak üzere geçmiş
   hamleler dizisine eklenir.