package com.example.pma_packlabeler

import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.GridLayout
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.pma_packlabeler.databinding.DialogInOperationBinding
import com.example.pma_packlabeler.databinding.FragmentPrintBinding
import com.example.pma_packlabeler.databinding.ItemCellBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.time.LocalDate

// MainView tisku
class PrintFragment : Fragment() {

    private var _binding: FragmentPrintBinding? = null
    private val binding get() = _binding!!
    private lateinit var app: PackLabeler
    private val fields = mutableListOf<Pair<EditText, () -> String>>()
    private var shownInfo: List<Pair<String, String>> = emptyList()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPrintBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        app = ViewModelProvider(requireActivity())[PackLabeler::class.java]
        fields.clear()
        shownInfo = emptyList()

        with(binding) {
            // Propojení textových polí se stavem app
            etDeviceCode.filters = arrayOf(InputFilter.AllCaps(), InputFilter.LengthFilter(7))
            etDeviceCode.bind({ app.deviceCode }, { app.deviceCode = it }, app::pair)
            etOperator.bind({ app.operatorId }, { app.operatorId = it }, app::login)
            etLookup.bind({ app.lookup }, { app.lookup = it }, app::find)
            etLot.bind({ app.lot }, { app.lot = it })
            etCreated.bind({ app.created }, { app.created = it })
            etExpires.bind({ app.expires }, { app.expires = it })
            etPackage.bind({ app.packageSize }, { app.packageSize = it })
            etCopies.bind({ app.copies }, { app.copies = it })

            // Buttons
            btnPair.setOnClickListener { app.pair() }
            btnChangeDevice.setOnClickListener { app.forgetDevice() }
            btnLogin.setOnClickListener { app.login() }
            btnChangeOperator.setOnClickListener { app.logout() }
            btnFind.setOnClickListener { app.find() }
            btnLine.setOnClickListener { pickLine() }
            btnOperation.setOnClickListener { pickOperation() }
            btnInventory.setOnClickListener { showInventory() }
            btnDefaults.setOnClickListener { app.defaults() }
            btnReset.setOnClickListener { app.reset() }
            btnPrint.setOnClickListener { app.printPackaging() }
            btnMorePrints.setOnClickListener { showMorePrints() }
            toggleMode.addOnButtonCheckedListener { _, id, checked ->
                if (checked && (id == R.id.btnSo) != app.salesMode) app.switchMode(id == R.id.btnSo)
            }
        }

        // Změna stavu překreslí obrazovku
        viewLifecycleOwner.lifecycleScope.launch { app.changes.collect { render() } }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun EditText.bind(get: () -> String, set: (String) -> Unit, onGo: (() -> Unit)? = null) {
        doAfterTextChanged { set(it.toString()) }
        if (onGo != null) setOnEditorActionListener { _, _, _ -> onGo(); true }
        fields += this to get
    }

    private fun render() = with(binding) {
        val device = app.device
        val operator = app.operator
        val order = app.order
        val sales = app.salesMode
        val idle = !app.working
        val dash = getString(R.string.dash)

        // Hlavička
        tvDevice.isVisible = device != null
        tvPrinter.isVisible = device != null
        tvOperator.isVisible = operator != null
        if (device != null) {
            tvDevice.text = getString(R.string.hero_device, device.name, device.code)
            tvPrinter.text = getString(R.string.hero_printer, device.printerName.ifBlank { getString(R.string.printer_none) })
        }
        if (operator != null) tvOperator.text = getString(R.string.hero_operator, operator.name, operator.id)

        // Který krok je vidět
        cardDevice.isVisible = device == null
        cardOperator.isVisible = device != null && operator == null
        cardSearch.isVisible = device != null && operator != null
        cardOrder.isVisible = cardSearch.isVisible && order != null
        cardPrint.isVisible = cardOrder.isVisible
        tvStatus.showStatus(app, !cardOrder.isVisible)
        tvPrintStatus.showStatus(app, cardOrder.isVisible)

        btnPair.isEnabled = idle && app.deviceCode.isNotBlank()
        btnChangeDevice.isEnabled = idle
        btnLogin.isEnabled = idle && app.operatorId.isNotBlank()

        // Search podle WO / SO
        toggleMode.check(if (sales) R.id.btnSo else R.id.btnWo)
        tvSearchTitle.setText(if (sales) R.string.sales_order else R.string.work_order)
        tilLookup.hint = getString(if (sales) R.string.so_number else R.string.wo_id)
        val lookupType = if (sales) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS else InputType.TYPE_CLASS_NUMBER
        if (etLookup.inputType != lookupType) etLookup.inputType = lookupType
        btnChangeOperator.isEnabled = idle
        btnFind.isEnabled = idle && app.lookup.isNotBlank()
        btnLine.isVisible = app.lines.size > 1
        btnLine.isEnabled = idle
        btnLine.text = getString(R.string.so_line_value, order?.line?.toString() ?: getString(R.string.choose))

        // WOID a tisk
        if (order != null) {
            tvOrderTitle.text = order.line?.let { getString(R.string.order_line, order.number, it) } ?: order.number
            tvOrderTemplate.text = getString(R.string.template_value, order.template)
            showOrderInfo(orderInfo(order, sales, dash))
            val op = order.operations.firstOrNull { it.op == app.operation }
            btnOperation.text = getString(R.string.operation_value, op?.let { getString(R.string.operation_item, it.op, it.description) } ?: dash)
            btnInventory.text = getString(R.string.from_inventory, app.inventory.size)
            tilPackage.hint = getString(if (sales) R.string.quantity else R.string.package_size)
            tilCopies.hint = getString(R.string.copies_max, device?.maxLabels ?: 0)
        }
        layoutSales.isVisible = sales
        btnOperation.isVisible = !sales
        btnMorePrints.isVisible = !sales
        listOf(btnInventory, btnDefaults, btnOperation, btnReset, btnMorePrints).forEach { it.isEnabled = idle }
        btnPrint.isEnabled = app.canPrint
        labelPreview.isVisible = app.preview != null
        labelPreview.zpl = app.preview

        // Projetí změněných polí
        fields.forEach { (field, get) ->
            if (field.text.toString() != get()) {
                field.setText(get())
                field.setSelection(field.length())
            }
        }

        // Next step
        if (root.findFocus()?.isShown != true) {
            when {
                cardDevice.isVisible -> etDeviceCode
                cardOperator.isVisible -> etOperator
                else -> etLookup
            }.requestFocus()
        }

        if (app.showInventory) {
            app.showInventory = false
            showInventory()
        }
    }

    private fun orderInfo(order: Order, sales: Boolean, dash: String) = listOfNotNull(
        R.string.info_part to order.part.part,
        if (sales) null else R.string.info_expires to LocalDate.now().plusDays(order.part.shelfLife.toLong()).f("d. M. yyyy"),
        R.string.info_description to order.description,
        R.string.info_customer to order.customer,
        R.string.info_ship_to to order.shipTo,
        R.string.info_customer_part to order.customerPart?.customerPart.orEmpty(),
        R.string.info_revision to order.revision,
    ).map { (label, value) -> getString(label) to value.ifBlank { dash } }

    // WOID detail show
    private fun showOrderInfo(info: List<Pair<String, String>>) {
        if (info == shownInfo) return
        shownInfo = info
        val grid = binding.gridOrderInfo
        val gap = (4 * resources.displayMetrics.density).toInt()
        grid.removeAllViews()
        info.forEach { (label, value) ->
            val cell = ItemCellBinding.inflate(layoutInflater, grid, false)
            cell.tvCellLabel.text = label
            cell.tvCellValue.text = value
            cell.root.layoutParams = GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f))
                .apply { width = 0; setMargins(gap, gap, gap, gap) }
            grid.addView(cell.root)
        }
    }

    private fun pickLine() {
        val lines = app.lines
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.so_line)
            .setItems(lines.map { getString(R.string.so_line_item, it.line, it.part) }.toTypedArray()) { _, i -> app.pickLine(lines[i]) }
            .show()
    }

    private fun pickOperation() {
        val operations = app.order?.operations.orEmpty()
        val items = listOf(getString(R.string.dash)) + operations.map { getString(R.string.operation_item, it.op, it.description) }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.operation)
            .setItems(items.toTypedArray()) { _, i -> app.operation = if (i == 0) "" else operations[i - 1].op }
            .show()
    }

    private fun showInventory() {
        val items = app.inventory
        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.inventory_title, app.order?.part?.part.orEmpty()))
            .setNegativeButton(R.string.close, null)
        if (items.isEmpty()) {
            builder.setMessage(R.string.inventory_empty)
        } else {
            val rows = items.map {
                getString(R.string.inventory_item, it.lot.ifBlank { getString(R.string.no_lot) }, it.site, it.location, num(it.quantity.toBigDecimal()), it.expires, it.status)
            }
            builder.setItems(rows.toTypedArray()) { _, i -> app.pickInventory(items[i]) }
        }
        builder.show()
    }

    // Meziperační štítky
    private fun showMorePrints() {
        val order = app.order ?: return
        val form = DialogInOperationBinding.inflate(layoutInflater)
        val modes = mapOf(
            R.id.btnFull to QuantityMode.FULL,
            R.id.btnHalf to QuantityMode.HALF,
            R.id.btnQuarter to QuantityMode.QUARTER,
            R.id.btnCustom to QuantityMode.CUSTOM,
        )
        form.toggleQuantity.addOnButtonCheckedListener { _, id, checked -> if (checked) form.tilCustom.isVisible = id == R.id.btnCustom }
        form.toggleQuantity.check(if (order.part.packageSize > 0) R.id.btnFull else R.id.btnCustom)
        val dash = getString(R.string.dash)
        form.tvInOpInfo.text = getString(R.string.in_operation_info, num(order.part.packageSize.toBigDecimal()), app.operation.ifBlank { dash }, app.copies.ifBlank { dash })

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.in_operation_title)
            .setView(form.root)
            .setPositiveButton(R.string.print) { _, _ ->
                app.printInOperation(modes.getValue(form.toggleQuantity.checkedButtonId), form.etCustom.text.toString())
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
