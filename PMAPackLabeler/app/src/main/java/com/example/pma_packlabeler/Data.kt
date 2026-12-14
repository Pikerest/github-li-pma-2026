package com.example.pma_packlabeler

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity data class Device(@PrimaryKey val code: String, val name: String, val printerName: String, val printerAddress: String, val maxLabels: Int)
@Entity data class Employee(@PrimaryKey val id: String, val name: String)
@Entity data class Part(
    @PrimaryKey val part: String,
    val description: String = "",
    val revision: String = "",
    val packageSize: Double = 0.0,
    val shelfLife: Double = 0.0,
    val netWeight: Double? = null,
    val unit: String = "",
    val mfgLocation: String = "",
    val originCountry: String = "",
)
@Entity data class WorkOrder(@PrimaryKey val lot: String, val part: String, val soJob: String)
@Entity(primaryKeys = ["lot", "op"]) data class Operation(val lot: String, val op: String, val description: String)
@Entity data class SalesOrder(@PrimaryKey val nbr: String, val shipTo: String, val customer: String, val po: String, val remarks: String)
@Entity(primaryKeys = ["nbr", "line"]) data class SoLine(val nbr: String, val line: Int, val part: String, val po: String)
@Entity data class Address(@PrimaryKey val addr: String, val name: String, val sort: String, val extended: Boolean, val supplierCode: String)
@Entity(primaryKeys = ["part", "customer"]) data class CustomerPart(val part: String, val customer: String, val customerPart: String, val description: String, val revision: String, val comment: String)
@Entity data class Inventory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val part: String,
    val site: String,
    val location: String,
    val lot: String,
    val ref: String,
    val status: String,
    val created: String,
    val expires: String,
    val quantity: Double,
)
@Entity data class LabelTemplate(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val content: String)
@Entity data class PrintLog(@PrimaryKey(autoGenerate = true) val id: Long = 0, val deviceCode: String, val employeeId: String, val documentName: String, val content: String, val printedAt: Long)
@Entity data class Setting(@PrimaryKey val name: String, val value: Long)

@Dao
abstract class LabelDao {
    @Query("SELECT * FROM Device WHERE code = :code") abstract suspend fun device(code: String): Device?
    @Query("SELECT * FROM Employee WHERE id = :id") abstract suspend fun employee(id: String): Employee?
    @Query("SELECT COUNT(*) FROM Employee") abstract suspend fun employeeCount(): Int
    @Query("SELECT * FROM WorkOrder WHERE lot = :lot") abstract suspend fun workOrder(lot: String): WorkOrder?
    @Query("SELECT * FROM Part WHERE part = :part") abstract suspend fun part(part: String): Part?
    @Query("SELECT * FROM SalesOrder WHERE nbr = :nbr") abstract suspend fun salesOrder(nbr: String): SalesOrder?
    @Query("SELECT * FROM SoLine WHERE nbr = :nbr ORDER BY line") abstract suspend fun soLines(nbr: String): List<SoLine>
    @Query("SELECT po FROM SoLine WHERE nbr = :nbr AND part = :part ORDER BY line = :line DESC, line DESC LIMIT 1")
    abstract suspend fun linePo(nbr: String, part: String, line: Int?): String?
    @Query("SELECT * FROM Address WHERE addr = :addr") abstract suspend fun address(addr: String): Address?
    @Query("SELECT * FROM CustomerPart WHERE part = :part AND customer = :customer") abstract suspend fun customerPart(part: String, customer: String): CustomerPart?
    @Query("SELECT * FROM Operation WHERE lot = :lot ORDER BY op") abstract suspend fun operations(lot: String): List<Operation>
    @Query("SELECT * FROM Inventory WHERE part = :part ORDER BY site, location, lot, ref") abstract suspend fun inventory(part: String): List<Inventory>

    @Query("SELECT * FROM LabelTemplate WHERE name = :name COLLATE NOCASE LIMIT 1") abstract suspend fun template(name: String): LabelTemplate?
    @Query("SELECT * FROM LabelTemplate ORDER BY name") abstract fun templates(): Flow<List<LabelTemplate>>
    @Upsert abstract suspend fun saveTemplate(template: LabelTemplate)
    @Delete abstract suspend fun deleteTemplate(template: LabelTemplate)

    @Query("SELECT * FROM PrintLog ORDER BY id DESC LIMIT 200") abstract fun prints(): Flow<List<PrintLog>>
    @Insert abstract suspend fun insertPrints(prints: List<PrintLog>)
    @Delete abstract suspend fun deletePrint(print: PrintLog)

    @Query("SELECT value FROM Setting WHERE name = 'LabelID'") abstract suspend fun labelId(): Long?
    @Query("UPDATE Setting SET value = :value WHERE name = 'LabelID'") abstract suspend fun setLabelId(value: Long)

    @Transaction
    open suspend fun reserveLabelIds(count: Int): Long? {
        val first = labelId() ?: return null
        setLabelId((first + count) % 100_000_000)
        return first
    }

    @Insert
    abstract suspend fun seed(
        devices: List<Device>,
        employees: List<Employee>,
        parts: List<Part>,
        workOrders: List<WorkOrder>,
        operations: List<Operation>,
        salesOrders: List<SalesOrder>,
        lines: List<SoLine>,
        addresses: List<Address>,
        customerParts: List<CustomerPart>,
        inventory: List<Inventory>,
        templates: List<LabelTemplate>,
        settings: List<Setting>,
    )
}

@Database(
    entities = [Device::class, Employee::class, Part::class, WorkOrder::class, Operation::class, SalesOrder::class, SoLine::class,
        Address::class, CustomerPart::class, Inventory::class, LabelTemplate::class, PrintLog::class, Setting::class],
    version = 1,
    exportSchema = false,
)
abstract class LabelDb : RoomDatabase() {
    abstract fun dao(): LabelDao

    companion object {
        @Volatile private var instance: LabelDb? = null

        fun get(context: Context): LabelDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, LabelDb::class.java, "packlabeler.db").build().also { instance = it }
        }
    }
}

private fun zpl(title: String, vararg lines: String, barcode: String = "#R#") = buildString {
    append("^XA^CF0,28^FO30,25^A0N,40,40^FD$title^FS")
    lines.forEachIndexed { i, line -> append("^FO30,${85 + i * 38}^FD$line^FS") }
    append("^FO30,${100 + lines.size * 38}^BCN,70,Y,N,N^FD$barcode^FS^XZ")
}.replace('#', '$')

// Operace zakázky: stejné kroky pro více WO.
private fun ops(lot: String, vararg steps: String) = steps.mapIndexed { i, step -> Operation(lot, "${(i + 1) * 10}", step) }

suspend fun LabelDao.seedDemoData() = seed(
    devices = listOf(
        Device("PACK001", "Balení 1", "", "", 20),
        Device("PACK002", "Balení 2", "Zebra ZT410", "demo", 50),
        Device("PACK003", "Balení 3", "Zebra ZT230", "demo", 30),
        Device("PACK004", "Expedice", "Zebra ZT610", "demo", 100),
    ),
    employees = listOf(
        Employee("01234", "Jana Nováková"),
        Employee("05678", "Petr Svoboda"),
        Employee("01111", "Tomáš Dvořák"),
        Employee("02222", "Lucie Černá"),
        Employee("03333", "Martin Procházka"),
        Employee("04444", "Eva Kučerová"),
    ),
    parts = listOf(
        Part("P-1001", "Těsnění 40x2", "B", 500.0, 365.0, 0.0123, "pcs"),
        Part("P-1002", "Pěnový pásek 10 mm", "A", 250.0, 180.0, 1.25, "m", "CZE-LIBEREC", "CZ"),
        Part("P-1003", "Izolační podložka", "C", 100.0, 730.0, null, "pcs", "DEU-BERLIN", "DE"),
        Part("P-1004", "O-kroužek 25x3 NBR", "A", 1000.0, 730.0, 0.002, "pcs", "CZE-LIBEREC", "CZ"),
        Part("P-1005", "Těsnicí pásek EPDM 20 mm", "B", 100.0, 365.0, 0.85, "m", "CZE-LIBEREC", "CZ"),
        Part("P-1006", "Tlumicí podložka 50x50", "A", 200.0, 1095.0, 0.015, "pcs", "CZE-LIBEREC", "CZ"),
        Part("P-1007", "Lepicí pěna 3 mm", "D", 50.0, 180.0, 0.4, "m", "DEU-BERLIN", "DE"),
        Part("P-1008", "Těsnění dveří 1200 mm", "B", 40.0, 365.0, 0.32, "pcs", "CZE-LIBEREC", "CZ"),
        Part("P-1009", "Izolační rohož 1x1 m", "A", 20.0, 0.0, 1.8, "pcs", "CZE-LIBEREC", "CZ"),
        Part("P-1010", "Kabelová průchodka M20", "C", 500.0, 1825.0, 0.004, "pcs", "DEU-BERLIN", "DE"),
    ),
    workOrders = listOf(
        WorkOrder("1000001", "P-1001", "S100"),
        WorkOrder("1000002", "P-1002", ""),
        WorkOrder("1000003", "P-1003", "Z12345"),
        WorkOrder("1000004", "P-1002", "SEMI-77"),
        WorkOrder("1000005", "P-1001", "S200"),
        WorkOrder("1000006", "P-1002", "S300"),
        WorkOrder("1000007", "P-1003", "S400"),
        WorkOrder("1000008", "P-1003", "S500"),
        WorkOrder("1000009", "P-1004", "S700"),
        WorkOrder("1000010", "P-1005", "S700"),
        WorkOrder("1000011", "P-1006", "S800"),
        WorkOrder("1000012", "P-1007", "S900"),
        WorkOrder("1000013", "P-1008", "S1000"),
        WorkOrder("1000014", "P-1009", ""),
        WorkOrder("1000015", "P-1010", "S1100"),
        WorkOrder("1000016", "P-1004", "Z20001"),
        WorkOrder("1000017", "P-1005", "SF-ROLL"),
        WorkOrder("1000018", "P-1001", "S1200"),
        WorkOrder("1000019", "P-1008", "S1000"),
        WorkOrder("1000020", "P-1006", ""),
    ),
    operations = ops("1000001", "Lisování", "Kontrola", "Balení") +
        ops("1000002", "Řezání", "Balení") +
        ops("1000005", "Lisování", "Balení") +
        ops("1000009", "Lisování", "Odjehlení", "Kontrola", "Balení") +
        ops("1000010", "Extruze", "Řezání", "Navíjení", "Balení") +
        ops("1000011", "Výsek", "Kontrola", "Balení") +
        ops("1000012", "Laminace", "Řezání", "Balení") +
        ops("1000013", "Extruze", "Spojování", "Kontrola", "Balení") +
        ops("1000014", "Řezání", "Balení") +
        ops("1000015", "Vstřikování", "Kontrola", "Balení") +
        ops("1000017", "Extruze", "Navíjení") +
        ops("1000018", "Lisování", "Kontrola", "Balení") +
        ops("1000019", "Extruze", "Spojování", "Balení") +
        ops("1000020", "Výsek", "Balení"),
    salesOrders = listOf(
        SalesOrder("S100", "CUST01", "C-ACME", "PO-88120", "Fragile, max 4 layers"),
        SalesOrder("S200", "CUST02", "C-BETA", "PO-1200", ""),
        SalesOrder("S300", "CUST04", "C-DELTA", "", ""),
        SalesOrder("S400", "CUST99", "C-OMEGA", "", ""),
        SalesOrder("S500", "CUST03", "C-GAMMA", "", "Keep dry"),
        SalesOrder("S600", "CUST01", "C-ACME", "", ""),
        SalesOrder("S700", "CUST05", "C-EPSILON", "PO-E-5521", "Label on short side"),
        SalesOrder("S800", "CUST06", "C-ZETA", "4500012877", ""),
        SalesOrder("S900", "CUST03", "C-GAMMA", "G-PO-311", "Keep dry"),
        SalesOrder("S1000", "CUST05", "C-EPSILON", "PO-E-5600", ""),
        SalesOrder("S1100", "CUST06", "C-ZETA", "4500013004", "Max 20 kg per box"),
        SalesOrder("S1200", "CUST01", "C-ACME", "PO-88355", ""),
    ),
    lines = listOf(
        SoLine("S100", 1, "P-1001", ""),
        SoLine("S100", 2, "P-1002", ""),
        SoLine("S200", 1, "P-1001", ""),
        SoLine("S300", 1, "P-1002", ""),
        SoLine("S400", 1, "P-1003", ""),
        SoLine("S500", 1, "P-1003", ""),
        SoLine("S600", 1, "P-1001", "PO-LINE-601"),
        SoLine("S700", 1, "P-1004", ""),
        SoLine("S700", 2, "P-1005", ""),
        SoLine("S700", 3, "P-1008", "PO-E-5521/3"),
        SoLine("S800", 1, "P-1006", ""),
        SoLine("S800", 2, "P-1010", ""),
        SoLine("S900", 1, "P-1007", ""),
        SoLine("S1000", 1, "P-1008", ""),
        SoLine("S1100", 1, "P-1010", ""),
        SoLine("S1100", 2, "P-1006", ""),
        SoLine("S1200", 1, "P-1001", ""),
        SoLine("S1200", 2, "P-1004", ""),
    ),
    addresses = listOf(
        Address("CUST01", "ACME Automotive s.r.o.", "ACME LIBEREC", true, "SUP-4471"),
        Address("CUST02", "Beta Electronics a.s.", "BETA BRNO", true, ""),
        Address("CUST03", "Gamma Medical GmbH", "GAMMA BERLIN", true, "G-77"),
        Address("CUST04", "Delta Trade s.r.o.", "DELTA PRAHA", false, ""),
        Address("CUST05", "Epsilon Cars a.s.", "EPSILON ML. BOLESLAV", true, "E-3310"),
        Address("CUST06", "Zeta Appliances s.r.o.", "ZETA ZLIN", true, "ZA-120"),
    ),
    customerParts = listOf(
        CustomerPart("P-1001", "CUST01", "AC-55-1001", "Gasket 40x2 FKM", "02", "Handle with gloves"),
        CustomerPart("P-1002", "CUST01", "AC-55-1002", "Foam tape 10 mm", "01", ""),
        CustomerPart("P-1001", "CUST02", "BE-1001", "Gasket", "A", ""),
        CustomerPart("P-1004", "CUST01", "AC-55-1004", "O-ring 25x3 NBR", "01", ""),
        CustomerPart("P-1003", "CUST03", "GM-3003", "Insulation pad", "C", "Medical grade"),
        CustomerPart("P-1007", "CUST03", "GM-3007", "Adhesive foam 3 mm", "B", ""),
        CustomerPart("P-1004", "CUST05", "8W0-121-004", "O-ring 25x3", "A", ""),
        CustomerPart("P-1005", "CUST05", "8W0-837-005", "Door seal EPDM 20 mm", "B", ""),
        CustomerPart("P-1008", "CUST05", "8W0-837-912", "Door seal 1200 mm", "D", "Do not bend"),
        CustomerPart("P-1006", "CUST06", "ZA-6006", "Damping pad 50x50", "02", ""),
        CustomerPart("P-1010", "CUST06", "ZA-6010", "Cable gland M20", "01", ""),
    ),
    inventory = listOf(
        Inventory(part = "P-1001", site = "1000", location = "FG-01", lot = "260110S100-1", ref = "", status = "OK", created = "2026-01-10", expires = "2027-01-10", quantity = 1500.0),
        Inventory(part = "P-1001", site = "1000", location = "FG-02", lot = "251203X", ref = "R-17", status = "HOLD", created = "2025-12-03", expires = "2026-12-03", quantity = 240.0),
        Inventory(part = "P-1002", site = "1000", location = "FG-01", lot = "260201S100-2", ref = "", status = "OK", created = "2026-02-01", expires = "2026-07-31", quantity = 750.5),
        Inventory(part = "P-1004", site = "1000", location = "FG-03", lot = "261020S700-1", ref = "", status = "OK", created = "2026-10-20", expires = "2028-10-20", quantity = 12000.0),
        Inventory(part = "P-1004", site = "1000", location = "QC-01", lot = "261101S700-1", ref = "Q-58", status = "HOLD", created = "2026-11-01", expires = "2028-11-01", quantity = 3000.0),
        Inventory(part = "P-1005", site = "1000", location = "FG-01", lot = "261115S700-2", ref = "", status = "OK", created = "2026-11-15", expires = "2027-11-15", quantity = 640.0),
        Inventory(part = "P-1006", site = "1000", location = "FG-02", lot = "260905S800-1", ref = "", status = "OK", created = "2026-09-05", expires = "2029-09-04", quantity = 1800.0),
        Inventory(part = "P-1006", site = "2000", location = "EXT-JD", lot = "260712S800-1", ref = "", status = "OK", created = "2026-07-12", expires = "2029-07-11", quantity = 400.0),
        Inventory(part = "P-1007", site = "1000", location = "FG-04", lot = "261201S900-1", ref = "", status = "OK", created = "2026-12-01", expires = "2027-05-30", quantity = 250.0),
        Inventory(part = "P-1008", site = "1000", location = "FG-03", lot = "261110S1000-1", ref = "", status = "OK", created = "2026-11-10", expires = "2027-11-10", quantity = 360.0),
        Inventory(part = "P-1010", site = "1000", location = "FG-01", lot = "260620S1100-1", ref = "", status = "OK", created = "2026-06-20", expires = "2031-06-19", quantity = 5000.0),
    ),
    templates = listOf(
        LabelTemplate(name = "SM_Generic", content = zpl("GENERIC", "Part: #P#", "Qty: #Q#", "Lot: #L#", "Prod: #D#  Exp: #E#", "WO: #A#", "Net wt: #NW#", "Made in #CO# / #ML#")),
        LabelTemplate(name = "SM_Semifinal", content = zpl("SEMIFINAL", "Part: #P# rev #VL#", "Qty: #Q#", "Lot: #L#", "Exp: #E#", "WO: #A#")),
        LabelTemplate(name = "SM_SAMPLES", content = zpl("SAMPLE", "Part: #P#", "Qty: #Q#", "Lot: #L#", "Prod: #D#", "WO: #A#")),
        LabelTemplate(name = "SM_Error", content = zpl("ERROR: no customer template", "WO: #A#", "Ship-to: #SH#")),
        LabelTemplate(name = "SM_Error3", content = zpl("ERROR: no customer part", "Part: #P#", "Ship-to: #SH#")),
        LabelTemplate(name = "SM_ERROR4", content = zpl("ERROR: unknown ship-to address", "Net wt: #NW#", "#RM#", barcode = "#A#")),
        LabelTemplate(name = "in_operation", content = zpl("IN OPERATION", "WO: #A#", "Part: #P# (#K#)", "Qty: #Q# #UM#", "Op: #OP#", "Operator: #EM#", "Date: #D#", barcode = "#A#")),
        LabelTemplate(name = "SM_CUST01", content = zpl("ACME", "Cust part: #K# rev #V#", "#C#", "PO: #PO#", "Qty: #Q#", "Lot: #L#", "Exp: #E# (#EW#)", "Supplier: #T#", "Ref: #REF#", "#RM#")),
        LabelTemplate(name = "SM_CUST03", content = zpl("GAMMA", "Cust part: #K#", "Qty: #Q#", "Lot: #L#")),
        LabelTemplate(name = "SM_CUST05", content = zpl("EPSILON", "Part: #K# idx #V#", "#C#", "PO: #PO#", "Qty: #Q#", "Lot: #L#", "Supplier: #T#", "#RM#")),
        LabelTemplate(name = "SM_CUST06", content = zpl("ZETA", "ZA no: #K#", "#C#", "Order: #PO#", "Qty: #Q#", "Batch: #L#", "Exp: #E#", barcode = "#K#")),
    ),
    settings = listOf(Setting("LabelID", 1000)),
)
