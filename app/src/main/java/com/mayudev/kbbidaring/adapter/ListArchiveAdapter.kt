package com.mayudev.kbbidaring.adapter

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mayudev.kbbidaring.databinding.ItemListArchiveBinding
import com.mayudev.kbbidaring.room.Kosakata

/**
 * Adapter yang mengikat record arsip ke baris RecyclerView dan meneruskan klik ke Fragment.
 *
 * @property listKk Daftar mutable record yang saat ini ditampilkan.
 */
class ListArchiveAdapter (private val listKk: ArrayList<Kosakata>) : RecyclerView.Adapter<ListArchiveAdapter.ListArchiveViewHolder>() {
    /** Callback opsional milik Fragment; dilepas saat view Fragment dihancurkan. */
    private var onItemClickCallback: OnItemClickCallback? = null

    /** Menyimpan ViewBinding baris agar anak view tidak dicari ulang saat bind. */
    /**
     * Menyimpan ViewBinding baris agar anak view tidak dicari ulang saat bind.
     *
     * @property binding Binding untuk layout satu item arsip.
     */
    class ListArchiveViewHolder(val binding: ItemListArchiveBinding) : RecyclerView.ViewHolder(binding.root)

    /** Mengisi label record dan menghubungkan klik item maupun tombol hapus. */
    override fun onBindViewHolder(holder:  ListArchiveViewHolder, position: Int) {
        val data = listKk[position]
        holder.binding.lemaList.text = data.lema
        holder.binding.vocabList.text = data.vocab
        holder.itemView.setOnClickListener {
            // Posisi holder dapat invalid setelah perubahan data; jangan akses indeks saat itu.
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

    /** Membuat ViewHolder dengan meng-inflate layout item melalui ViewBinding. */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ListArchiveViewHolder {
        val binding = ItemListArchiveBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ListArchiveViewHolder(binding)
    }

    /** Mengembalikan jumlah record yang sedang disimpan adapter. */
    override fun getItemCount(): Int {
        return listKk.size
    }

    /** Mengganti seluruh isi list yang dimiliki adapter dan meminta RecyclerView bind ulang. */
    @SuppressLint("NotifyDataSetChanged")
    fun setData (list: List<Kosakata>) {
        listKk.clear()
        listKk.addAll(list)
        notifyDataSetChanged()
    }

    /** Kontrak callback untuk pemilihan baris dan permintaan penghapusan. */
    interface OnItemClickCallback {
        /** Meneruskan record yang diketuk untuk dibuka melalui Safe Args. */
        fun onItemClicked(data: Kosakata)
        /** Meneruskan record yang tombol hapusnya dipilih. */
        fun onItemDeleted(data: Kosakata)
    }

    /** Menetapkan atau melepas penerima callback yang dimiliki layar pemanggil. */
    fun setOnItemClickCallback(onItemClickCallback: OnItemClickCallback?) {
        this.onItemClickCallback = onItemClickCallback
    }


}
