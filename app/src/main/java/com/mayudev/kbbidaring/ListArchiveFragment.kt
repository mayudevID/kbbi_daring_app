package com.mayudev.kbbidaring

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.mayudev.kbbidaring.adapter.ListArchiveAdapter
import com.mayudev.kbbidaring.databinding.FragmentArchiveBinding
import com.mayudev.kbbidaring.room.Kosakata
import com.mayudev.kbbidaring.viewmodel.ArchiveEvent
import com.mayudev.kbbidaring.viewmodel.KosakataViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Layar yang mengamati arsip Room, menampilkan daftar, serta meneruskan pilihan
 * atau permintaan hapus ke ViewModel dan Navigation Component.
 *
 * Data daftar berasal dari LiveData repository dan diobservasi dengan
 * `viewLifecycleOwner`, sehingga observer berhenti mengikuti lifecycle view.
 * Adapter dan listener dilepas saat view dihancurkan; state database tetap
 * menjadi milik Room dan ViewModel.
 */
@AndroidEntryPoint
class ListArchiveFragment : Fragment(R.layout.fragment_archive) {
    /** Binding hanya berlaku selama view arsip hidup. */
    private var _binding: FragmentArchiveBinding? = null
    /** Binding non-null yang sah setelah view dibuat dan sebelum dihancurkan. */
    private val binding get() = checkNotNull(_binding)
    /** ViewModel yang menyediakan daftar LiveData dan event penghapusan. */
    private val viewModel: KosakataViewModel by viewModels()
    /** Adapter milik view ini, disimpan agar callback dapat dilepas saat cleanup. */
    private var listArchiveAdapter: ListArchiveAdapter? = null

    /** Mengikat layout, memasang daftar dan observer lifecycle-aware. */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentArchiveBinding.bind(view)
        setupRecyclerView()
        binding.back.setOnClickListener { findNavController().popBackStack() }

        viewModel.allKosakata.observe(viewLifecycleOwner, ::renderArchive)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect(::handleEvent)
            }
        }
    }

    /** Membuat adapter dan menghubungkan klik baris serta tombol hapus. */
    private fun setupRecyclerView() {
        val adapter = ListArchiveAdapter(arrayListOf())
        listArchiveAdapter = adapter
        binding.rvListArchive.layoutManager = LinearLayoutManager(requireContext())
        binding.rvListArchive.adapter = adapter
        adapter.setOnItemClickCallback(object : ListArchiveAdapter.OnItemClickCallback {
            /** Membuka detail dengan primary key sehingga data tetap dibaca dari database. */
            override fun onItemClicked(data: Kosakata) {
                val navController = findNavController()
                // Jangan kirim action bila layar arsip bukan destination aktif.
                if (navController.currentDestination?.id == R.id.archiveFragment) {
                    navController.navigate(
                        ListArchiveFragmentDirections.actionArchiveFragmentToVocabDetailFragment(data.id)
                    )
                }
            }

            /** Meminta ViewModel menghapus record; hasil operasi dilaporkan lewat event. */
            override fun onItemDeleted(data: Kosakata) {
                viewModel.deleteData(data)
            }
        })
    }

    /** Memperbarui adapter dan menukar daftar dengan tampilan kosong. */
    private fun renderArchive(records: List<Kosakata>) {
        listArchiveAdapter?.setData(records)
        val isEmpty = records.isEmpty()
        binding.rvListArchive.isVisible = !isEmpty
        binding.arsipKosong.isVisible = isEmpty
    }

    /** Menampilkan hasil penghapusan melalui Snackbar setelah repository selesai. */
    private fun handleEvent(event: ArchiveEvent) {
        val message = when (event) {
            is ArchiveEvent.Deleted -> getString(R.string.archive_deleted, event.vocab)
            ArchiveEvent.DeleteFailed -> getString(R.string.archive_delete_failed)
        }
        Snackbar.make(binding.mainView, message, Snackbar.LENGTH_LONG).show()
    }

    /** Melepas callback, adapter, dan binding yang merujuk pada view lama. */
    override fun onDestroyView() {
        listArchiveAdapter?.setOnItemClickCallback(null)
        binding.rvListArchive.adapter = null
        listArchiveAdapter = null
        _binding = null
        super.onDestroyView()
    }
}
