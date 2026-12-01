package com.mayudev.kbbidaring

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import androidx.recyclerview.widget.LinearLayoutManager
import com.mayudev.kbbidaring.adapter.ListResultAdapter
import com.mayudev.kbbidaring.databinding.ActivityVocabDetailBinding

class VocabDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityVocabDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.hide()

        binding.backFromDetail.setOnClickListener {
            finish()
        }

        binding.vocabDetail.text = intent.getStringExtra("VOCAB")

        binding.lemaDetail.text = intent.getStringExtra("LEMA")

        binding.rvArtiDetails.setHasFixedSize(true)
        binding.rvArtiDetails.layoutManager = LinearLayoutManager(this)

        val listArti = intent.getStringArrayListExtra("ARTI")
        binding.rvArtiDetails.adapter = listArti?.let { ListResultAdapter(it) }
    }
}
