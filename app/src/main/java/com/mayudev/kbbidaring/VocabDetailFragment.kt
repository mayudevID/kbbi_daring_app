package com.mayudev.kbbidaring

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.mayudev.kbbidaring.adapter.ListResultAdapter
import com.mayudev.kbbidaring.databinding.FragmentVocabDetailBinding
import com.mayudev.kbbidaring.viewmodel.VocabDetailViewModel
import dagger.hilt.android.AndroidEntryPoint

/**
 * Layar detail yang membaca ulang satu baris arsip berdasarkan ID Room.
 *
 * Safe Args menyediakan `archiveId`; Fragment meminta ViewModel mengamati
 * baris itu alih-alih menyalin isi kata melalui back stack. Observer terikat
 * pada lifecycle view. Bila baris telah dihapus, layar menampilkan status
 * tidak tersedia dan mengosongkan adapter.
 */
@AndroidEntryPoint
class VocabDetailFragment : Fragment(R.layout.fragment_vocab_detail) {
    /** Binding yang dibatasi pada umur view detail. */
    private var _binding: FragmentVocabDetailBinding? = null
    /** Akses binding yang valid setelah [onViewCreated] hingga [onDestroyView]. */
    private val binding get() = checkNotNull(_binding)
    /** ViewModel pengamat record arsip yang dipilih. */
    private val viewModel: VocabDetailViewModel by viewModels()

    /** Menyiapkan RecyclerView, tombol kembali, observer, dan ID dari Safe Args. */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentVocabDetailBinding.bind(view)
        binding.rvArtiDetails.setHasFixedSize(true)
        binding.rvArtiDetails.layoutManager = LinearLayoutManager(requireContext())
        binding.backFromDetail.setOnClickListener { findNavController().popBackStack() }

        viewModel.record.observe(viewLifecycleOwner) { record ->
            // Query Room dapat mengirim null bila ID sudah tidak ada di database.
            val missing = record == null
            binding.archiveEntryMissing.isVisible = missing
            binding.rvArtiDetails.isVisible = !missing
            if (record != null) {
                binding.vocabDetail.text = record.vocab
                binding.lemaDetail.text = record.lema
                binding.rvArtiDetails.adapter = ListResultAdapter(ArrayList(record.arti))
            } else {
                binding.rvArtiDetails.adapter = null
            }
        }
        // Kirim hanya kunci stabil; isi detail selalu dibaca dari repository.
        viewModel.loadRecord(VocabDetailFragmentArgs.fromBundle(requireArguments()).archiveId)
    }

    /** Melepas adapter dan binding agar RecyclerView tidak mempertahankan view. */
    override fun onDestroyView() {
        binding.rvArtiDetails.adapter = null
        _binding = null
        super.onDestroyView()
    }
}
