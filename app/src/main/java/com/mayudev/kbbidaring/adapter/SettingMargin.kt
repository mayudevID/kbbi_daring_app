package com.mayudev.kbbidaring.adapter

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup

/**
 * Mengubah margin view dalam satuan dp dan hanya memperbarui sisi yang diberikan.
 * Fungsi extension ini menjaga margin layout lain tetap utuh; bila LayoutParams
 * bukan MarginLayoutParams, helper tidak melakukan perubahan.
 *
 * @param left Margin kiri opsional dalam dp.
 * @param top Margin atas opsional dalam dp.
 * @param right Margin kanan opsional dalam dp.
 * @param bottom Margin bawah opsional dalam dp.
 */
fun View.margin(left: Float? = null, top: Float? = null, right: Float? = null, bottom: Float? = null) {
    layoutParams<ViewGroup.MarginLayoutParams> {
        left?.run { leftMargin = dpToPx(this) }
        top?.run { topMargin = dpToPx(this) }
        right?.run { rightMargin = dpToPx(this) }
        bottom?.run { bottomMargin = dpToPx(this) }
    }
}

/** Mengubah parameter layout hanya jika tipe runtime cocok dengan [T]. */
private inline fun <reified T : ViewGroup.LayoutParams> View.layoutParams(block: T.() -> Unit) {
    if (layoutParams is T) block(layoutParams as T)
}

/** Meneruskan konversi dp ke piksel menggunakan resource display metrics view. */
private fun View.dpToPx(dp: Float): Int = context.dpToPx(dp)
/** Mengonversi dp ke piksel fisik untuk kepadatan perangkat saat ini. */
private fun Context.dpToPx(dp: Float): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
