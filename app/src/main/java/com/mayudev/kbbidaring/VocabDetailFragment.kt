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

@AndroidEntryPoint
class VocabDetailFragment : Fragment(R.layout.fragment_vocab_detail) {
    private var _binding: FragmentVocabDetailBinding? = null
    private val binding get() = checkNotNull(_binding)
    private val viewModel: VocabDetailViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentVocabDetailBinding.bind(view)
        binding.rvArtiDetails.setHasFixedSize(true)
        binding.rvArtiDetails.layoutManager = LinearLayoutManager(requireContext())
        binding.backFromDetail.setOnClickListener { findNavController().popBackStack() }

        viewModel.record.observe(viewLifecycleOwner) { record ->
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
        viewModel.loadRecord(VocabDetailFragmentArgs.fromBundle(requireArguments()).archiveId)
    }

    override fun onDestroyView() {
        binding.rvArtiDetails.adapter = null
        _binding = null
        super.onDestroyView()
    }
}
