# Tambahkan aturan R8/ProGuard khusus proyek pada berkas ini.
# Berkas konfigurasi yang digunakan ditentukan oleh proguardFiles di app/build.gradle.
# https://developer.android.com/guide/developing/tools/proguard.html

# Contoh aturan bila aplikasi memakai JavaScript interface pada WebView:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Aktifkan bila nomor baris perlu dipertahankan untuk debugging stack trace.
#-keepattributes SourceFile,LineNumberTable

# Bila nomor baris dipertahankan, aturan ini dapat menyamarkan nama berkas sumber.
#-renamesourcefileattribute SourceFile

# Retrofit membaca tipe respons generic dan Gson membaca field beranotasi melalui refleksi.
-keepattributes Signature,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
-keep,allowoptimization class com.mayudev.kbbidaring.retrofit.dto.** {
    @com.google.gson.annotations.SerializedName <fields>;
}
