package com.example.pma_packlabeler

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import com.example.pma_packlabeler.databinding.ItemRowBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class RowAdapter<T>(
    private val title: (T) -> String,
    private val detail: (T) -> String,
    private val onClick: (T) -> Unit,
) : RecyclerView.Adapter<RowAdapter.RowViewHolder>() {

    private var items: List<T> = emptyList()

    class RowViewHolder(val binding: ItemRowBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        RowViewHolder(ItemRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: RowViewHolder, position: Int) {
        val item = items[position]
        holder.binding.tvRowTitle.text = title(item)
        holder.binding.tvRowDetail.text = detail(item)
        holder.binding.root.setOnClickListener { onClick(item) }
    }

    override fun getItemCount() = items.size

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<T>) {
        items = newItems
        notifyDataSetChanged()
    }
}

// Poslední hláška
fun TextView.showStatus(app: PackLabeler, visible: Boolean = true) {
    val message = app.message
    isVisible = visible && message != null
    text = message
    setBackgroundResource(if (app.isError) R.drawable.bg_status_error else R.drawable.bg_status_ok)
    setTextColor(context.getColor(if (app.isError) R.color.error_text else R.color.ok_text))
}

// Potvrzení před smazáním
fun Fragment.confirmDelete(name: String, onConfirm: () -> Unit) {
    MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.delete)
        .setMessage(getString(R.string.delete_confirm, name))
        .setPositiveButton(R.string.delete) { _, _ -> onConfirm() }
        .setNegativeButton(R.string.cancel, null)
        .show()
}
