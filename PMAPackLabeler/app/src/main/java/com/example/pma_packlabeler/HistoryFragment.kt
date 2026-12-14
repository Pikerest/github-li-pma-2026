package com.example.pma_packlabeler

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.pma_packlabeler.databinding.FragmentListBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Záložka Historie: seznam vytištěných štítků z Room, detail se ZPL a mazání.
class HistoryFragment : Fragment() {

    private var _binding: FragmentListBinding? = null
    private val binding get() = _binding!!
    private lateinit var app: PackLabeler
    private val time = DateTimeFormatter.ofPattern("d.M. HH:mm:ss")

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        app = ViewModelProvider(requireActivity())[PackLabeler::class.java]
        binding.tvTitle.setText(R.string.tab_history)
        binding.tvEmpty.setText(R.string.empty_history)

        val adapter = RowAdapter<PrintLog>(
            title = { it.documentName },
            detail = {
                val at = Instant.ofEpochMilli(it.printedAt).atZone(ZoneId.systemDefault()).format(time)
                getString(R.string.print_detail, at, it.deviceCode, it.employeeId)
            },
            onClick = { showPrint(it) },
        )
        binding.rvItems.adapter = adapter

        // Seznam se obnoví sám při každé změně tabulky PrintLog
        viewLifecycleOwner.lifecycleScope.launch {
            app.prints.collect {
                adapter.submitList(it)
                binding.tvEmpty.isVisible = it.isEmpty()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun showPrint(print: PrintLog) {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(print.documentName)
            .setMessage(print.content)
            .setPositiveButton(R.string.close, null)
            .setNegativeButton(R.string.delete) { _, _ -> confirmDelete(print.documentName) { app.deletePrint(print) } }
            .show()
        dialog.findViewById<TextView>(android.R.id.message)?.typeface = Typeface.MONOSPACE
    }
}
