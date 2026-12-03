@file:Suppress("DEPRECATION")

package com.mayudev.kbbidaring

import android.annotation.SuppressLint
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.os.Handler
import android.view.WindowManager
import com.mayudev.kbbidaring.databinding.ActivitySplashScreenBinding

/**
 * Activity launcher yang menampilkan layar pembuka sebelum membuka [MainActivity].
 *
 * Binding dibuat lokal selama Activity ini hidup. Setelah penundaan 1.500 ms,
 * Intent eksplisit membuka Activity utama lalu [finish] menghapus splash dari
 * back stack sehingga tombol kembali tidak kembali ke layar pembuka.
 */
@SuppressLint("CustomSplashScreen")
class SplashScreen : AppCompatActivity() {
    /**
     * Menyiapkan tampilan splash, warna status bar, lalu menjadwalkan navigasi
     * ke [MainActivity]. Pemanggilan berasal dari framework Android saat
     * Activity dibuat; [savedInstanceState] berisi state pemulihan bila ada.
     * Handler yang digunakan tidak disimpan atau dibatalkan secara eksplisit.
     *
     * @param savedInstanceState state sebelumnya, atau `null` pada pembukaan baru.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivitySplashScreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val window = this.window
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
        window.statusBarColor = this.resources.getColor(R.color.amber)

        // Beri waktu singkat untuk menampilkan brand sebelum berpindah layar.
        Handler().postDelayed({
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            finish()
        }, 1500)
    }
}
