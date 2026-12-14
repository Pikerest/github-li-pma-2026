package com.example.pma_packlabeler

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.pma_packlabeler.databinding.DialogTemplateBinding
import com.example.pma_packlabeler.databinding.FragmentListBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch


class TemplatesFragment : Fragment() {

    private var _binding: FragmentListBinding? = null
    private val binding get() = _binding!!
    private lateinit var app: PackLabeler

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        app = ViewModelProvider(requireActivity())[PackLabeler::class.java]
        binding.tvTitle.setText(R.string.tab_templates)
        binding.tvEmpty.setText(R.string.empty_templates)
        binding.btnAdd.setText(R.string.new_template)
        binding.btnAdd.isVisible = true
        binding.btnAdd.setOnClickListener { edit(LabelTemplate(name = "", content = "^XA\n\n^XZ")) }

        val adapter = RowAdapter<LabelTemplate>(
            title = { it.name },
            detail = { getString(R.string.template_detail, it.content.length) },
            onClick = { edit(it) },
        )
        binding.rvItems.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            app.templates.collect {
                adapter.submitList(it)
                binding.tvEmpty.isVisible = it.isEmpty()
            }
        }
        // Jen hlášky na záložce
        viewLifecycleOwner.lifecycleScope.launch { app.changes.drop(1).collect { binding.tvStatus.showStatus(app) } }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // Jeden dialog only
    private fun edit(template: LabelTemplate) {
        val form = DialogTemplateBinding.inflate(layoutInflater)
        form.etTemplateName.setText(template.name)
        form.etTemplateContent.setText(template.content)
        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (template.id == 0L) R.string.new_template else R.string.edit_template)
            .setView(form.root)
            .setPositiveButton(R.string.save) { _, _ ->
                app.saveTemplate(template.copy(name = form.etTemplateName.text.toString().trim(), content = form.etTemplateContent.text.toString()))
            }
            .setNegativeButton(R.string.cancel, null)
        if (template.id != 0L) builder.setNeutralButton(R.string.delete) { _, _ -> confirmDelete(template.name) { app.deleteTemplate(template) } }
        builder.show()
    }
}
