package com.mayudev.kbbidaring.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.github.vipulasri.timelineview.TimelineView
import com.mayudev.kbbidaring.databinding.ItemResultMeanBinding

/**
 * Adapter definisi kamus yang menampilkan setiap makna sebagai item timeline.
 *
 * @property listArti Daftar teks definisi dalam urutan hasil repository.
 */
class ListResultAdapter(private val listArti: ArrayList<String>) : RecyclerView.Adapter<ListResultAdapter.ListViewHolder>() {

    /** Memilih tipe timeline sesuai posisi item pertama, tengah, atau terakhir. */
    override fun getItemViewType(position: Int): Int {
        return TimelineView.getTimeLineViewType(position, itemCount)
    }

    /** ViewHolder yang menyimpan binding dan menginisialisasi garis timeline. */
    /**
     * ViewHolder item definisi dengan binding dan dekorasi timeline.
     *
     * @property binding Binding layout item makna.
     * @param viewType Jenis posisi timeline dari adapter.
     */
    class ListViewHolder(val binding: ItemResultMeanBinding, viewType: Int) : RecyclerView.ViewHolder(binding.root) {
        /** Menyesuaikan dekorasi timeline dengan tipe posisi dari RecyclerView. */
        init {
            binding.timeline.initLine(viewType)
        }
    }

    /** Meng-inflate layout baris makna dan membentuk ViewHolder bertipe timeline. */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ListViewHolder {
        val binding = ItemResultMeanBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ListViewHolder(binding, viewType)
    }

    /** Menampilkan makna sesuai posisi dan memberi jarak awal pada item pertama. */
    override fun onBindViewHolder(holder: ListViewHolder, position: Int) {
        val arti = listArti[position]
        holder.binding.artiKata.text = arti
        if (position == 0) {
            holder.itemView.margin(top = 15F)
        }
    }

    /** Mengembalikan banyak definisi yang diberikan ke adapter. */
    override fun getItemCount(): Int {
        return listArti.size
    }
}
