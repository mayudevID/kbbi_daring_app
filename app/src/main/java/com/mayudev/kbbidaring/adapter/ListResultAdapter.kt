package com.mayudev.kbbidaring.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.github.vipulasri.timelineview.TimelineView
import com.mayudev.kbbidaring.databinding.ItemResultMeanBinding

class ListResultAdapter(private val listArti: ArrayList<String>) : RecyclerView.Adapter<ListResultAdapter.ListViewHolder>() {

    override fun getItemViewType(position: Int): Int {
        return TimelineView.getTimeLineViewType(position, itemCount)
    }

    class ListViewHolder(val binding: ItemResultMeanBinding, viewType: Int) : RecyclerView.ViewHolder(binding.root) {
        init {
            binding.timeline.initLine(viewType)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ListViewHolder {
        val binding = ItemResultMeanBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ListViewHolder(binding, viewType)
    }

    override fun onBindViewHolder(holder: ListViewHolder, position: Int) {
        val arti = listArti[position]
        holder.binding.artiKata.text = arti
        if (position == 0) {
            holder.itemView.margin(top = 15F)
        }
    }

    override fun getItemCount(): Int {
        return listArti.size
    }
}
