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

@AndroidEntryPoint
class ListArchiveFragment : Fragment(R.layout.fragment_archive) {
    private var _binding: FragmentArchiveBinding? = null
    private val binding get() = checkNotNull(_binding)
    private val viewModel: KosakataViewModel by viewModels()
    private var listArchiveAdapter: ListArchiveAdapter? = null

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

    private fun setupRecyclerView() {
        val adapter = ListArchiveAdapter(arrayListOf())
        listArchiveAdapter = adapter
        binding.rvListArchive.layoutManager = LinearLayoutManager(requireContext())
        binding.rvListArchive.adapter = adapter
        adapter.setOnItemClickCallback(object : ListArchiveAdapter.OnItemClickCallback {
            override fun onItemClicked(data: Kosakata) {
                val navController = findNavController()
                if (navController.currentDestination?.id == R.id.archiveFragment) {
                    navController.navigate(
                        ListArchiveFragmentDirections.actionArchiveFragmentToVocabDetailFragment(data.id)
                    )
                }
            }

            override fun onItemDeleted(data: Kosakata) {
                viewModel.deleteData(data)
            }
        })
    }

    private fun renderArchive(records: List<Kosakata>) {
        listArchiveAdapter?.setData(records)
        val isEmpty = records.isEmpty()
        binding.rvListArchive.isVisible = !isEmpty
        binding.arsipKosong.isVisible = isEmpty
    }

    private fun handleEvent(event: ArchiveEvent) {
        val message = when (event) {
            is ArchiveEvent.Deleted -> getString(R.string.archive_deleted, event.vocab)
            ArchiveEvent.DeleteFailed -> getString(R.string.archive_delete_failed)
        }
        Snackbar.make(binding.mainView, message, Snackbar.LENGTH_LONG).show()
    }

    override fun onDestroyView() {
        listArchiveAdapter?.setOnItemClickCallback(null)
        binding.rvListArchive.adapter = null
        listArchiveAdapter = null
        _binding = null
        super.onDestroyView()
    }
}
