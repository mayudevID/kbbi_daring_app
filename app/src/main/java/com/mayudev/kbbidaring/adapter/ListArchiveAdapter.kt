package com.mayudev.kbbidaring.adapter

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mayudev.kbbidaring.databinding.ItemListArchiveBinding
import com.mayudev.kbbidaring.room.Kosakata

class ListArchiveAdapter (private val listKk: ArrayList<Kosakata>) : RecyclerView.Adapter<ListArchiveAdapter.ListArchiveViewHolder>() {
    private var onItemClickCallback: OnItemClickCallback? = null

    class ListArchiveViewHolder(val binding: ItemListArchiveBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onBindViewHolder(holder:  ListArchiveViewHolder, position: Int) {
        val data = listKk[position]
        holder.binding.lemaList.text = data.lema
        holder.binding.vocabList.text = data.vocab
        holder.itemView.setOnClickListener {
            val adapterPosition = holder.adapterPosition
            if (adapterPosition != RecyclerView.NO_POSITION) {
                onItemClickCallback?.onItemClicked(listKk[adapterPosition])
            }
        }
        holder.binding.deleteButton.setOnClickListener {
            val adapterPosition = holder.adapterPosition
            if (adapterPosition != RecyclerView.NO_POSITION) {
                onItemClickCallback?.onItemDeleted(listKk[adapterPosition])
            }
        }
        if (position == 0) {
            holder.itemView.margin(left = 10F, right = 10F, bottom = 8F, top = 16F)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ListArchiveViewHolder {
        val binding = ItemListArchiveBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ListArchiveViewHolder(binding)
    }

    override fun getItemCount(): Int {
        return listKk.size
    }

    @SuppressLint("NotifyDataSetChanged")
    fun setData (list: List<Kosakata>) {
        listKk.clear()
        listKk.addAll(list)
        notifyDataSetChanged()
    }

    interface OnItemClickCallback {
        fun onItemClicked(data: Kosakata)
        fun onItemDeleted(data: Kosakata)
    }

    fun setOnItemClickCallback(onItemClickCallback: OnItemClickCallback?) {
        this.onItemClickCallback = onItemClickCallback
    }


}
