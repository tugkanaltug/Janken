#include <jni.h>
#include <cstdlib>
#include <ctime>
#include <cmath>

// Kotlin tarafındaki N değerleri: 2, 5, 10
const int N_VALUES[] = {2, 5, 10};
const int NUM_MODELS = 3;

extern "C" JNIEXPORT jintArray JNICALL
Java_rock_paper_scissors_MainActivity_playRound(
        JNIEnv *env,
        jobject thiz,
        jint userMove,      // Kullanıcının hamlesi: 1(Taş), 2(Makas), 3(Kağıt)
        jintArray x_arr,    // Geçmiş (Input state)
        jintArray w_arr,    // Ağırlıklar (Weights)
        jintArray v_arr,    // Potansiyeller (Predictions)
        jintArray fw_arr    // Skor tablosu (Sen, Beraber, Makine)
) {
    // 1. Java dizilerine erişim sağla
    jint *x = env->GetIntArrayElements(x_arr, nullptr);
    jint *w = env->GetIntArrayElements(w_arr, nullptr);
    jint *v = env->GetIntArrayElements(v_arr, nullptr);
    jint *fw = env->GetIntArrayElements(fw_arr, nullptr);

    // Rastgelelik için seed (Sadece ilk çağrıda çalışır, static değişken sayesinde)
    static int seeded = 0;
    if (!seeded) {
        srand((unsigned) time(nullptr));
        seeded = 1;
    }

    // Toplam oyun sayısını kontrol et (İlk el mi?)
    int totalGames = fw[0] + fw[1] + fw[2];
    int isFirstRound = (totalGames == 0);

    // --- TAHMİN AŞAMASI ---
    // 3 farklı modelin (N=2, 5, 10) tahminlerini toplayacağız
    int total_v[3] = {0, 0, 0}; // Taş, Makas, Kağıt potansiyelleri

    int x_offset = 0;
    int w_offset = 0;

    for (int m = 0; m < NUM_MODELS; m++) {
        int N = N_VALUES[m];
        int state_size = 3 * N + 1;
        int weight_row_size = state_size;

        // Her bir hamle adayı (k=0:Taş, 1:Makas, 2:Kağıt) için potansiyel hesapla
        for (int k = 0; k < 3; k++) {
            int sum = 0;
            for (int j = 0; j < state_size; j++) {
                sum += w[w_offset + (weight_row_size * k) + j] * x[x_offset + j];
            }
            // Modelin tahmin potansiyelini kaydet (v dizisi her model için ayrı tutuluyor)
            v[m * 3 + k] = sum;
            total_v[k] += sum;
        }

        x_offset += state_size;
        w_offset += (weight_row_size * 3);
    }

    // En yüksek potansiyele sahip tahmini bul
    int predIndex = 0;
    int maxVal = total_v[0];
    for (int k = 1; k < 3; k++) {
        if (total_v[k] > maxVal) {
            maxVal = total_v[k];
            predIndex = k;
        }
    }
    int prediction = predIndex + 1; // 1, 2 veya 3

    // --- MAKİNE HAMLE SEÇİMİ ---
    int machineMove;

    if (isFirstRound) {
        // İLK EL: Makine tamamen rastgele oynar
        machineMove = (rand() % 3) + 1;
    } else {
        // DİĞER ELLER: Tahmine karşı oynar
        // prediction: Kullanıcının oynayacağı tahmin edilen el.
        // Kazanmak için: (pred)%3 + 1 formülü (1->3, 2->1, 3->2) değil,
        // Klasik mantık: Taş(1) tahmin edildiyse Kağıt(3) oyna.
        // Makas(2) tahmin edildiyse Taş(1) oyna.
        // Kağıt(3) tahmin edildiyse Makas(2) oyna.

        // Formül: (prediction % 3) + 1
        // Örnek: Pred 1 (Taş) -> 1%3 + 1 = 2 (Makas - YANLIŞ, yenilir)
        // Örnek: Pred 1 (Taş) -> Makine Kağıt(3) oynamalı.

        // Doğru Karşı Hamle Mantığı:
        if (prediction == 1) machineMove = 3;      // Tahmin Taş -> Oyna Kağıt
        else if (prediction == 2) machineMove = 1; // Tahmin Makas -> Oyna Taş
        else machineMove = 2;                      // Tahmin Kağıt -> Oyna Makas
    }

    // --- SONUÇ HESAPLAMA ---
    int result; // 0: Sen, 1: Beraber, 2: Makine
    if (machineMove == userMove) {
        result = 1;
        fw[1]++;
    } else if ((machineMove == 1 && userMove == 2) ||
               (machineMove == 2 && userMove == 3) ||
               (machineMove == 3 && userMove == 1)) {
        result = 2;
        fw[2]++;
    } else {
        result = 0;
        fw[0]++;
    }

    // --- ÖĞRENME (EĞİTİM) AŞAMASI ---
    // Kullanıcının GERÇEK hamlesine göre ağırlıkları güncelle
    // prec: Kullanıcının hamlesinin vektör karşılığı (1->{1,-1,-1}, vb.)
    int prec[3];
    for (int k = 0; k < 3; k++) prec[k] = -1;
    prec[userMove - 1] = 1;

    x_offset = 0;
    w_offset = 0;

    for (int m = 0; m < NUM_MODELS; m++) {
        int N = N_VALUES[m];
        int state_size = 3 * N + 1;
        int weight_row_size = state_size;

        // Hata düzeltme (Learning)
        for (int k = 0; k < 3; k++) {
            // Modelin o çıkışı ile gerçek hamle işareti uyuşmuyorsa (Hata varsa)
            if (prec[k] * v[m * 3 + k] <= 0) {
                for (int j = 0; j < state_size; j++) {
                    w[w_offset + (weight_row_size * k) + j] += prec[k] * x[x_offset + j];
                }
            }
        }

        // --- TARİHÇE GÜNCELLEME (SHIFT) ---
        // x dizisini sağa kaydır (En eskiyi at)
        // x[0]...x[3N-1] arasını kaydırıyoruz. x[3N] (threshold) sabit -1 kalmalı.
        for (int i = 0; i < 3 * N - 3; i++) {
            x[x_offset + (3 * N - 1 - i)] = x[x_offset + (3 * N - 4 - i)];
        }

        // En yeni hamleyi (prec) başa ekle
        for (int i = 0; i < 3; i++) {
            x[x_offset + i] = prec[i];
        }

        // Offsetleri bir sonraki model için ilerlet
        x_offset += state_size;
        w_offset += (weight_row_size * 3);
    }

    // 4. Değişiklikleri Java dizilerine geri yaz ve serbest bırak
    env->ReleaseIntArrayElements(x_arr, x, 0);
    env->ReleaseIntArrayElements(w_arr, w, 0);
    env->ReleaseIntArrayElements(v_arr, v, 0);
    env->ReleaseIntArrayElements(fw_arr, fw, 0);

    // 5. Sonuçları döndür: [Sonuç, MakineHamlesi, Tahmin]
    jintArray resultMap = env->NewIntArray(3);
    jint resultBuf[3];
    resultBuf[0] = result;
    resultBuf[1] = machineMove;
    resultBuf[2] = prediction;

    env->SetIntArrayRegion(resultMap, 0, 3, resultBuf);
    return resultMap;
}