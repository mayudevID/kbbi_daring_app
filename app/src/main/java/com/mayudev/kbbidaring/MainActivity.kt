package com.mayudev.kbbidaring

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mayudev.kbbidaring.databinding.ActivityMainBinding
import dagger.hilt.android.AndroidEntryPoint

/**
 * Activity utama yang menampung NavHostFragment untuk layar kamus, arsip, dan detail.
 *
 * Navigation Component mengelola destination serta back stack pada satu host
 * Activity utama. Activity ini hanya menyiapkan ViewBinding dan menyembunyikan
 * ActionBar; state pencarian dan arsip berada pada ViewModel masing-masing.
 * [AndroidEntryPoint] memungkinkan integrasi Activity ini dengan graph Hilt.
 * SplashScreen tetap merupakan Activity terpisah yang membuka kelas ini.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    /** Binding layout host selama instance Activity ini aktif. */
    private lateinit var binding: ActivityMainBinding

    /**
     * Mengikat layout host ke Activity dan menyembunyikan ActionBar bawaan.
     *
     * @param savedInstanceState State framework sebelumnya, bila tersedia.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.hide()
    }
}
