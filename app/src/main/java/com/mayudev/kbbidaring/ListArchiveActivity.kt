package com.mayudev.kbbidaring

import android.annotation.SuppressLint
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import androidx.core.view.isVisible
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.mayudev.kbbidaring.adapter.ListArchiveAdapter
import com.mayudev.kbbidaring.databinding.ActivityListArchiveBinding
import com.mayudev.kbbidaring.room.Kosakata
import com.mayudev.kbbidaring.viewmodel.KosakataViewModel

class ListArchiveActivity : AppCompatActivity() {
    private lateinit var binding: ActivityListArchiveBinding
    private lateinit var listArchiveAdapter: ListArchiveAdapter
    private lateinit var kosakataViewModel: KosakataViewModel

    @SuppressLint("NotifyDataSetChanged")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListArchiveBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.hide()

        binding.back.setOnClickListener {
            finish()
        }

        setupRecyclerView()

        kosakataViewModel = ViewModelProvider(this)[KosakataViewModel::class.java]
        kosakataViewModel.getAllKosakataObservers().observe( this, Observer {
            val data = it?.let { it1 -> ArrayList(it1) }
            if (data != null) {
                if (data.isEmpty()) {
                    binding.rvListArchive.isVisible = false
                    binding.arsipKosong.isVisible = true
                } else {
                    listArchiveAdapter.setData(data)
                    binding.arsipKosong.isVisible = false
                    binding.rvListArchive.isVisible = true
                }
            }
            listArchiveAdapter.notifyDataSetChanged()
        } )
    }

//    private fun loadData() {
//        CoroutineScope(Dispatchers.IO).launch {
//            val listKosakata = db.kosakataDB().getKosakata()
//            Log.d("MainActivity","dbResponse: $listKosakata")
//            withContext(Dispatchers.Main) {
//                listArchiveAdapter.setData(listKosakata)
//            }
//
//        }
//    }

    private fun setupRecyclerView() {
        listArchiveAdapter = ListArchiveAdapter(arrayListOf())
        binding.rvListArchive.layoutManager = LinearLayoutManager(this)
        binding.rvListArchive.adapter = listArchiveAdapter

        listArchiveAdapter.setOnItemClickCallback(object : ListArchiveAdapter.OnItemClickCallback {
            override fun onItemClicked(data: Kosakata) {
                val intent = Intent(applicationContext, VocabDetailActivity::class.java).apply {
                    putExtra("VOCAB", data.vocab)
                    putExtra("LEMA", data.lema)
                    putStringArrayListExtra("ARTI", ArrayList(data.arti))
                }
                startActivity(intent)
            }

            override fun onItemDeleted(data: Kosakata) {
//                CoroutineScope(Dispatchers.IO).launch {
//                    db.kosakataDB().deleteKosakata(data)
//                    loadData()
//                }
                kosakataViewModel.deleteData(data)
                val snack = Snackbar.make(binding.mainView,"\"${data.vocab}\" dihapus dari Arsip" ,
                    Snackbar.LENGTH_SHORT)
                snack.show()
            }
        })
    }


}
