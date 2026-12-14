package com.example.pma_packlabeler

import android.app.Application
import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.InetSocketAddress
import java.net.Socket
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import kotlin.math.ceil
import kotlin.properties.Delegates

const val GENERIC = "SM_Generic"
const val SEMIFINAL = "SM_Semifinal"
const val SAMPLE = "SM_SAMPLES"
const val ERROR = "SM_Error"
const val ERROR3 = "SM_Error3"
const val ERROR4 = "SM_ERROR4"
const val IN_OPERATION = "in_operation"
private const val COOLDOWN_MS = 10_000L

// Zakázka (WO nebo řádek SO) se všemi daty, která štítek potřebuje.
data class Order(
    val number: String,
    val line: Int?,
    val part: Part,
    val so: SalesOrder?,
    val address: Address?,
    val customerPart: CustomerPart?,
    val po: String,
    val template: String,
    val operations: List<Operation>,
) {
    val description get() = customerPart?.description?.ifBlank { null } ?: part.description
    val customer get() = address?.name?.ifBlank { null } ?: so?.customer.orEmpty()
    val shipTo get() = address?.sort?.ifBlank { null } ?: so?.shipTo.orEmpty()
    val revision get() = customerPart?.revision?.ifBlank { null } ?: part.revision
}

enum class QuantityMode(val divisor: Int) { FULL(1), HALF(2), QUARTER(4), CUSTOM(1) }

// Výběr šablony pro WO ve stejném pořadí podmínek jako starý PackLabeler.
fun workOrderTemplate(soJob: String, so: SalesOrder?, address: Address?, shipTemplateExists: Boolean, customerPartExists: Boolean): String {
    val semi = soJob.lowercase().let { "semi" in it || "sf" in it || "polo" in it }
    return when {
        soJob.isBlank() -> GENERIC
        soJob.startsWith("Z", ignoreCase = true) -> SAMPLE
        so == null -> if (semi) SEMIFINAL else GENERIC
        address == null -> ERROR4
        !address.extended -> GENERIC
        semi -> SEMIFINAL
        else -> salesOrderTemplate(so.shipTo, shipTemplateExists, customerPartExists)
    }
}

fun salesOrderTemplate(shipTo: String, shipTemplateExists: Boolean, customerPartExists: Boolean) = when {
    !shipTemplateExists -> ERROR
    !customerPartExists -> ERROR3
    else -> "SM_$shipTo"
}

private val placeholder = Regex("""\$([A-Z]+)\$""")

// Nahradí proměnné $X$ v ZPL šabloně, neznámé nechá beze změny.
fun fill(template: String, values: Map<String, String>) = placeholder.replace(template) { values[it.groupValues[1]] ?: it.value }

fun labelValues(
    order: Order,
    quantity: String,
    lot: String,
    created: LocalDate,
    expires: LocalDate,
    labelId: Long,
    extra: Map<String, String> = emptyMap(),
): Map<String, String> {
    val id = labelId.toString(16).uppercase().padStart(6, '0')
    val part = order.part
    val cp = order.customerPart
    return mapOf(
        "DT" to LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),
        "D" to created.f("yyyyMMdd"),
        "DX" to created.f("yy") + created.week().toString().padStart(2, '0'),
        "DW" to created.f("yyyy") + created.week(),
        "DY" to created.f("yyMMdd"),
        "E" to expires.f("yyyyMMdd"),
        "EX" to expires.f("yy") + expires.week(),
        "EW" to expires.f("yyyy") + expires.week(),
        "EY" to expires.f("yyMMdd"),
        "SL" to num(part.shelfLife.toBigDecimal()),
        "A" to order.number,
        "SO" to order.so?.nbr.orEmpty(),
        "SOL" to order.line?.toString().orEmpty(),
        "P" to part.part,
        "VL" to part.revision,
        "NW" to netWeight(part.netWeight),
        "UM" to part.unit.uppercase(),
        "ML" to part.mfgLocation.ifBlank { "CZE-LIBEREC" },
        "CO" to part.originCountry.ifBlank { "CZ" },
        "K" to cp?.customerPart.orEmpty(),
        "C" to cp?.description.orEmpty(),
        "V" to cp?.revision.orEmpty(),
        "CE" to cp?.comment.orEmpty(),
        "PO" to order.po,
        "T" to order.address?.supplierCode.orEmpty(),
        "SH" to order.so?.shipTo.orEmpty(),
        "RM" to order.so?.remarks.orEmpty(),
        "Q" to quantity,
        "L" to lot,
        "R" to "LS$id",
        "RR" to id,
        "RS" to created.f("yyMMdd") + id,
    ) + extra
}

fun inOperationQuantity(mode: QuantityMode, packageSize: Double, custom: String): BigDecimal? =
    if (mode == QuantityMode.CUSTOM) quantity(custom)?.takeIf { it.signum() > 0 }
    else packageSize.takeIf { it > 0 }?.toBigDecimal()?.divide(mode.divisor.toBigDecimal())

fun quantity(text: String) = text.trim().replace(',', '.').toBigDecimalOrNull()

fun num(value: BigDecimal): String = value.setScale(5, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

fun netWeight(weight: Double?) = weight?.toBigDecimal()?.setScale(3, RoundingMode.DOWN)?.toPlainString().orEmpty()

fun LocalDate.f(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern))

private fun LocalDate.week() = get(WeekFields.ISO.weekOfWeekBasedYear())

private fun date(text: String) = runCatching { LocalDate.parse(text.trim()) }.getOrNull()

// Pošle ZPL štítky přímo na tiskárnu Zebra (raw TCP, port 9100).
fun sendToPrinter(address: String, labels: List<String>) {
    // shortcut: adresa "demo" tisk jen simuluje (ukázka bez tiskárny), pro skutečnou tiskárnu zadej IP:port
    if (address.equals("demo", ignoreCase = true)) {
        Thread.sleep(500)
        return
    }
    val host = address.substringBefore(':')
    val port = address.substringAfter(':', "9100").toIntOrNull() ?: 9100
    Socket().use { socket ->
        socket.connect(InetSocketAddress(host, port), 5_000)
        socket.soTimeout = 5_000
        val output = socket.getOutputStream()
        labels.forEach { output.write("$it\n".toByteArray(Charsets.US_ASCII)) }
        output.flush()
    }
}

// Stav aplikace sdílený všemi fragmenty. Každá změna zvýší `changes`, fragmenty se podle toho překreslí.
class PackLabeler(application: Application) : AndroidViewModel(application) {
    private val dao = LabelDb.get(application).dao()
    private val prefs = application.getSharedPreferences("packlabeler", Context.MODE_PRIVATE)
    val changes = MutableStateFlow(0)
    private fun <T> state(initial: T) = Delegates.observable(initial) { _, old, new -> if (old != new) changes.value++ }

    var deviceCode by state("")
    var operatorId by state("")
    var lookup by state("")
    var packageSize by state("")
    var copies by state("")
    var operation by state("")
    var lot by state("")
    var created by state("")
    var expires by state("")
    var showInventory by state(false)
    var device by state<Device?>(null); private set
    var operator by state<Employee?>(null); private set
    var salesMode by state(false); private set
    var lines by state(emptyList<SoLine>()); private set
    var order by state<Order?>(null); private set
    var inventory by state(emptyList<Inventory>()); private set
    var message by state<String?>(null); private set
    var isError by state(false); private set
    var working by state(false); private set
    var preview by state<String?>(null); private set
    val prints = dao.prints()
    val templates = dao.templates()
    private var inventoryRef = ""
    private var nextPrintAt = 0L

    private val copiesValid get() = copies.trim().toIntOrNull()?.let { it in 1..(device?.maxLabels ?: 0) } == true
    val canPrint get() = !working && order != null && copiesValid && (!salesMode ||
        (lot.isNotBlank() && created.isNotBlank() && expires.isNotBlank() && quantity(packageSize)?.let { it.signum() >= 0 } == true))

    init {
        act {
            if (dao.employeeCount() == 0) dao.seedDemoData()
            prefs.getString("device", null)?.let { device = dao.device(it) }
        }
    }

    private fun text(@StringRes id: Int, vararg args: Any): String = getApplication<Application>().getString(id, *args)

    private fun fail(@StringRes id: Int, vararg args: Any): Nothing = throw IllegalStateException(text(id, *args))

    private fun ensure(ok: Boolean, @StringRes id: Int, vararg args: Any) {
        if (!ok) fail(id, *args)
    }

    // Spustí akci na pozadí, chybu zobrazí jako hlášku a nedovolí dvě akce najednou.
    private fun act(block: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                show(e.message ?: e.toString(), error = true)
            } finally {
                working = false
            }
        }
    }

    private fun show(text: String?, error: Boolean = false) {
        message = text
        isError = error
    }

    fun pair() = act {
        val code = deviceCode.trim()
        ensure(code.length == 7, R.string.msg_device_length)
        val found = dao.device(code) ?: fail(R.string.msg_device_not_found)
        prefs.edit { putString("device", code) }
        device = found
        show(text(R.string.msg_paired, found.name))
    }

    fun forgetDevice() {
        prefs.edit { remove("device") }
        device = null
        logout()
    }

    fun login() = act {
        val found = dao.employee(operatorId.trim()) ?: fail(R.string.msg_login_failed)
        operator = found
        show(text(R.string.msg_logged_in, found.name))
    }

    fun logout() {
        operator = null
        operatorId = ""
        reset()
    }

    fun switchMode(sales: Boolean) {
        salesMode = sales
        reset()
    }

    fun reset() {
        lookup = ""
        clear()
        show(null)
    }

    private fun clear() {
        order = null
        lines = emptyList()
        inventory = emptyList()
        packageSize = ""
        copies = ""
        operation = ""
        lot = ""
        created = ""
        expires = ""
        inventoryRef = ""
        preview = null
    }

    fun find() = act {
        val value = lookup.trim()
        ensure(value.isNotEmpty(), if (salesMode) R.string.msg_so_required else R.string.msg_wo_required)
        clear()
        show(null)
        if (salesMode) {
            lines = dao.soLines(value)
            ensure(lines.isNotEmpty(), R.string.msg_so_not_found)
            if (lines.size == 1) loadLine(lines.first())
        } else {
            val wo = dao.workOrder(value) ?: fail(R.string.msg_wo_not_found)
            val found = workOrder(wo)
            order = found
            packageSize = found.part.packageSize.toLong().toString()
        }
    }

    fun pickLine(line: SoLine) = act { loadLine(line) }

    private suspend fun loadLine(line: SoLine) {
        ensure(line.part.isNotBlank(), R.string.msg_line_no_part)
        val found = salesOrder(line)
        order = found
        packageSize = found.part.packageSize.toLong().coerceAtLeast(0).toString()
        defaults()
        inventory = dao.inventory(line.part)
        showInventory = true
    }

    private suspend fun workOrder(wo: WorkOrder): Order {
        val part = dao.part(wo.part) ?: fail(R.string.msg_part_missing, wo.part)
        val so = wo.soJob.takeIf { it.isNotBlank() }?.let { dao.salesOrder(it) }
        val address = so?.let { dao.address(it.shipTo) }
        val cp = so?.let { dao.customerPart(part.part, it.shipTo) }
        val template = workOrderTemplate(wo.soJob, so, address, so != null && dao.template("SM_${so.shipTo}") != null, cp != null)
        return Order(wo.lot, null, part, so, address, cp, po(so, part.part, null), template, dao.operations(wo.lot))
    }

    private suspend fun salesOrder(line: SoLine): Order {
        val so = dao.salesOrder(line.nbr)
        val part = dao.part(line.part) ?: Part(line.part)
        val address = so?.let { dao.address(it.shipTo) }
        val cp = so?.let { dao.customerPart(part.part, it.shipTo) }
        val template = salesOrderTemplate(so?.shipTo.orEmpty(), so != null && dao.template("SM_${so.shipTo}") != null, cp != null)
        return Order(line.nbr, line.line, part, so, address, cp, po(so, part.part, line.line), template, emptyList())
    }

    private suspend fun po(so: SalesOrder?, part: String, line: Int?) =
        so?.po?.ifBlank { null } ?: so?.let { dao.linePo(it.nbr, part, line) }.orEmpty()

    fun defaults() {
        val o = order ?: return
        val today = LocalDate.now()
        lot = today.f("yyMMdd") + o.number + "-" + o.line
        created = today.toString()
        expires = today.plusDays(o.part.shelfLife.toLong()).toString()
        inventoryRef = ""
    }

    fun pickInventory(item: Inventory) {
        lot = item.lot
        created = item.created
        expires = item.expires
        inventoryRef = item.ref
    }

    fun printPackaging() = act {
        val o = order ?: fail(R.string.msg_find_first)
        if (salesMode) {
            val qty = quantity(packageSize)?.takeIf { it.signum() >= 0 } ?: fail(R.string.msg_quantity_invalid)
            ensure(lot.isNotBlank(), R.string.msg_lot_required)
            val from = date(created) ?: fail(R.string.msg_created_invalid)
            val to = date(expires) ?: fail(R.string.msg_expires_invalid)
            ensure(o.so != null, R.string.msg_so_missing)
            print(o.template, o, num(qty), lot.trim(), from, to, mapOf("REF" to inventoryRef))
        } else {
            val pieces = packageSize.trim().toLongOrNull()?.takeIf { it > 0 } ?: fail(R.string.msg_package_invalid)
            val today = LocalDate.now()
            print(o.template, o, pieces.toString(), today.f("yyMMdd") + o.number, today, today.plusDays(o.part.shelfLife.toLong()))
        }
    }

    fun printInOperation(mode: QuantityMode, custom: String) = act {
        val o = order ?: fail(R.string.msg_find_first)
        val qty = inOperationQuantity(mode, o.part.packageSize, custom)
            ?: fail(if (mode == QuantityMode.CUSTOM) R.string.msg_custom_invalid else R.string.msg_no_package_size)
        val today = LocalDate.now()
        val extra = mapOf("EM" to operator?.id.orEmpty(), "OP" to operation)
        print(IN_OPERATION, o, num(qty), today.f("yyMMdd") + o.number, today, today.plusDays(o.part.shelfLife.toLong()), extra)
    }

    // Společný tisk: kontroly, rezervace LabelID, doplnění šablony, zápis do historie a odeslání na tiskárnu.
    private suspend fun print(
        templateName: String,
        order: Order,
        quantity: String,
        lot: String,
        created: LocalDate,
        expires: LocalDate,
        extra: Map<String, String> = emptyMap(),
    ) {
        val device = device ?: fail(R.string.msg_not_paired)
        val employee = operator ?: fail(R.string.msg_not_logged_in)
        val count = copies.trim().toIntOrNull()?.takeIf { it in 1..device.maxLabels } ?: fail(R.string.msg_copies_invalid, device.maxLabels)
        val wait = nextPrintAt - System.currentTimeMillis()
        ensure(wait <= 0, R.string.msg_cooldown, ceil(wait / 1000.0).toInt())
        nextPrintAt = System.currentTimeMillis() + COOLDOWN_MS

        val template = dao.template(templateName) ?: fail(R.string.msg_template_missing, templateName)
        val firstId = dao.reserveLabelIds(count) ?: fail(R.string.msg_label_counter)
        val labels = List(count) { fill(template.content, labelValues(order, quantity, lot, created, expires, firstId + it, extra)) }
        val now = System.currentTimeMillis()
        dao.insertPrints(labels.map { PrintLog(deviceCode = device.code, employeeId = employee.id, documentName = template.name, content = it, printedAt = now) })
        preview = labels.first()

        if (device.printerAddress.isBlank()) return show(text(R.string.msg_saved_no_printer, count, template.name))
        try {
            withContext(Dispatchers.IO) { sendToPrinter(device.printerAddress, labels) }
        } catch (e: IOException) {
            fail(R.string.msg_printer_failed, device.printerAddress, e.message.orEmpty())
        }
        show(text(R.string.msg_printed, count, template.name, device.printerName, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))))
    }

    fun saveTemplate(template: LabelTemplate) = act {
        ensure(template.name.isNotBlank(), R.string.msg_template_name_required)
        dao.template(template.name)?.takeIf { it.id != template.id }?.let { fail(R.string.msg_template_exists, template.name) }
        dao.saveTemplate(template)
        show(text(R.string.msg_template_saved, template.name))
    }

    fun deleteTemplate(template: LabelTemplate) = act {
        dao.deleteTemplate(template)
        show(text(R.string.msg_template_deleted, template.name))
    }

    fun deletePrint(print: PrintLog) = act { dao.deletePrint(print) }
}
