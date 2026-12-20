package com.example.data.demo

import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.data.local.RepairStatusHistoryEntity
import com.example.domain.DeviceCategory
import com.example.domain.DocumentType
import com.example.domain.FinancialCalculator
import com.example.domain.MovementType
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.RepairStatus

data class DemoDataBundle(
  val customers: List<CustomerEntity>,
  val inventoryItems: List<InventoryItemEntity>,
  val inventoryMovements: List<InventoryMovementEntity>,
  val orders: List<RepairOrderEntity>,
  val statusHistory: List<RepairStatusHistoryEntity>,
  val partUsages: List<RepairPartUsageEntity>,
  val invoices: List<InvoiceEntity>,
  val payments: List<PaymentEntity>,
  val expenses: List<ExpenseEntity>,
)

object DemoDataSeeder {
  fun build(now: Long = System.currentTimeMillis(), taxRate: Double = 0.0): DemoDataBundle {
    val day = 86_400_000L
    val hour = 3_600_000L

    val customers = listOf(
      CustomerEntity(
        id = "demo-cust-1",
        fullName = "Omar Hassan",
        phoneNumber = "+1 555-0148",
        email = "omar.h@example.com",
        address = "42 Oakridge Ave",
        notes = "Prefers WhatsApp updates",
        isDemo = true,
        createdAt = now - 14 * day,
      ),
      CustomerEntity(
        id = "demo-cust-2",
        fullName = "Sarah Jenkins",
        phoneNumber = "+1 555-0192",
        email = "s.jenkins@example.com",
        address = "118 Elm St, Apt 4B",
        notes = "Business laptop account",
        isDemo = true,
        createdAt = now - 10 * day,
      ),
      CustomerEntity(
        id = "demo-cust-3",
        fullName = "Karim Mansour",
        phoneNumber = "+1 555-0164",
        email = "",
        address = "",
        notes = "Walk-in client",
        isDemo = true,
        createdAt = now - 3 * day,
      ),
      CustomerEntity(
        id = "demo-cust-4",
        fullName = "Elena Rostova",
        phoneNumber = "+1 555-0177",
        email = "elena.r@example.com",
        address = "905 Pine Crescent",
        notes = "",
        isDemo = true,
        createdAt = now - 1 * day,
      ),
    )

    val parts = listOf(
      InventoryItemEntity(
        id = "demo-part-1",
        partName = "iPhone 14 Pro OLED Display",
        category = "Screens",
        sku = "DEMO-IP14P-OLED",
        quantityAvailable = 4,
        minStockThreshold = 3,
        purchaseCostCents = 11500L,
        sellingPriceCents = 18500L,
        supplierName = "Apex Mobile Parts",
        isDemo = true,
        updatedAt = now - 5 * day,
      ),
      InventoryItemEntity(
        id = "demo-part-2",
        partName = "USB-C Charging Port Flex",
        category = "Connectors",
        sku = "DEMO-USBC-FLX",
        quantityAvailable = 2,
        minStockThreshold = 5,
        purchaseCostCents = 900L,
        sellingPriceCents = 2500L,
        supplierName = "MicroSolder Supply",
        isDemo = true,
        updatedAt = now - 2 * day,
      ),
      InventoryItemEntity(
        id = "demo-part-3",
        partName = "NVMe SSD 1TB Gen4",
        category = "Storage",
        sku = "DEMO-NVME-1TB",
        quantityAvailable = 6,
        minStockThreshold = 2,
        purchaseCostCents = 5800L,
        sellingPriceCents = 9500L,
        supplierName = "TechDistro Co.",
        isDemo = true,
        updatedAt = now - 7 * day,
      ),
      InventoryItemEntity(
        id = "demo-part-4",
        partName = "MacBook Pro Thermal Paste & Fan Kit",
        category = "Cooling",
        sku = "DEMO-MBP-COOL",
        quantityAvailable = 1,
        minStockThreshold = 3,
        purchaseCostCents = 2200L,
        sellingPriceCents = 4800L,
        supplierName = "MicroSolder Supply",
        isDemo = true,
        updatedAt = now - 1 * day,
      ),
    )

    val movements = listOf(
      InventoryMovementEntity("demo-mov-1", "demo-part-1", "iPhone 14 Pro OLED Display", MovementType.INITIAL_STOCK, 5, 5, null, "Demo opening stock", now - 12 * day),
      InventoryMovementEntity("demo-mov-2", "demo-part-1", "iPhone 14 Pro OLED Display", MovementType.USED_IN_REPAIR, -1, 4, "demo-ord-1", "Used on DEMO-FF-1001", now - 4 * day),
      InventoryMovementEntity("demo-mov-3", "demo-part-3", "NVMe SSD 1TB Gen4", MovementType.INITIAL_STOCK, 7, 7, null, "Demo opening stock", now - 10 * day),
      InventoryMovementEntity("demo-mov-4", "demo-part-3", "NVMe SSD 1TB Gen4", MovementType.USED_IN_REPAIR, -1, 6, "demo-ord-2", "Used on DEMO-FF-1002", now - 2 * day),
    )

    val b1 = FinancialCalculator.calculateBreakdown(6500L, 18500L, 0L, taxRate)
    val b2 = FinancialCalculator.calculateBreakdown(7500L, 9500L, 1000L, taxRate)
    val b3 = FinancialCalculator.calculateBreakdown(5500L, 4800L, 0L, taxRate)
    val b4 = FinancialCalculator.calculateBreakdown(4000L, 0L, 0L, taxRate)

    val orders = listOf(
      RepairOrderEntity(
        id = "demo-ord-1",
        orderNumber = "DEMO-FF-1001",
        customerId = "demo-cust-1",
        customerNameSnapshot = "Omar Hassan",
        customerPhoneSnapshot = "+1 555-0148",
        deviceCategory = DeviceCategory.PHONE.name,
        deviceManufacturer = "Apple",
        deviceModel = "iPhone 14 Pro",
        serialOrImei = "356982110492811",
        reportedProblem = "Shattered OLED screen, touch unresponsive in upper corner",
        diagnosticNotes = "FaceID module intact; replaced OLED panel and tested TrueTone.",
        conditionAtIntake = "Minor bezel scuffs; no water indicator triggered.",
        intakeChecklistJson = """{"power_on":true,"screen_intact":false,"touch_ok":false,"charging_ok":true,"audio_ok":true,"no_liquid":true,"sim_screws":true}""",
        technicianName = "Lead Tech",
        warrantyDays = 90,
        estimatedCostCents = b1.totalAmountCents,
        laborCostCents = b1.laborCents,
        partsCostCents = b1.partsCents,
        discountCents = b1.discountCents,
        taxRatePercent = taxRate,
        taxAmountCents = b1.taxAmountCents,
        totalAmountCents = b1.totalAmountCents,
        amountPaidCents = b1.totalAmountCents,
        remainingBalanceCents = 0L,
        dateReceived = now - 5 * day,
        expectedCompletionDate = now - 4 * day,
        actualDeliveryDate = now - 4 * day,
        status = RepairStatus.DELIVERED,
        isDemo = true,
        updatedAt = now - 4 * day,
      ),
      RepairOrderEntity(
        id = "demo-ord-2",
        orderNumber = "DEMO-FF-1002",
        customerId = "demo-cust-2",
        customerNameSnapshot = "Sarah Jenkins",
        customerPhoneSnapshot = "+1 555-0192",
        deviceCategory = DeviceCategory.LAPTOP.name,
        deviceManufacturer = "Dell",
        deviceModel = "XPS 15 9520",
        serialOrImei = "DLXPS95208841",
        reportedProblem = "Boot failure, NVMe drive not detected",
        diagnosticNotes = "Replaced failed SSD with 1TB Gen4 NVMe and restored OS.",
        conditionAtIntake = "Clean chassis, charger included.",
        intakeChecklistJson = """{"power_on":true,"screen_intact":true,"touch_ok":true,"charging_ok":true,"audio_ok":true,"no_liquid":true,"sim_screws":true}""",
        technicianName = "Lead Tech",
        warrantyDays = 90,
        estimatedCostCents = b2.totalAmountCents,
        laborCostCents = b2.laborCents,
        partsCostCents = b2.partsCents,
        discountCents = b2.discountCents,
        taxRatePercent = taxRate,
        taxAmountCents = b2.taxAmountCents,
        totalAmountCents = b2.totalAmountCents,
        amountPaidCents = 8000L,
        remainingBalanceCents = (b2.totalAmountCents - 8000L).coerceAtLeast(0L),
        dateReceived = now - 3 * day,
        expectedCompletionDate = now - 1 * day,
        status = RepairStatus.READY_FOR_PICKUP,
        isDemo = true,
        updatedAt = now - 6 * hour,
      ),
      RepairOrderEntity(
        id = "demo-ord-3",
        orderNumber = "DEMO-FF-1003",
        customerId = "demo-cust-3",
        customerNameSnapshot = "Karim Mansour",
        customerPhoneSnapshot = "+1 555-0164",
        deviceCategory = DeviceCategory.LAPTOP.name,
        deviceManufacturer = "Apple",
        deviceModel = "MacBook Pro 14 M2",
        serialOrImei = "C02ZN123MD6R",
        reportedProblem = "Loud fan noise & thermal throttling under load",
        diagnosticNotes = "Cleaning heatsink and replacing thermal compound + fan.",
        conditionAtIntake = "Normal wear, no dents.",
        intakeChecklistJson = """{"power_on":true,"screen_intact":true,"touch_ok":true,"charging_ok":true,"audio_ok":true,"no_liquid":true,"sim_screws":true}""",
        technicianName = "Lead Tech",
        warrantyDays = 30,
        estimatedCostCents = b3.totalAmountCents,
        laborCostCents = b3.laborCents,
        partsCostCents = b3.partsCents,
        discountCents = 0L,
        taxRatePercent = taxRate,
        taxAmountCents = b3.taxAmountCents,
        totalAmountCents = b3.totalAmountCents,
        amountPaidCents = 0L,
        remainingBalanceCents = b3.totalAmountCents,
        dateReceived = now - 2 * day,
        expectedCompletionDate = now - 1 * hour,
        status = RepairStatus.IN_PROGRESS,
        isDemo = true,
        updatedAt = now - 3 * hour,
      ),
      RepairOrderEntity(
        id = "demo-ord-4",
        orderNumber = "DEMO-FF-1004",
        customerId = "demo-cust-4",
        customerNameSnapshot = "Elena Rostova",
        customerPhoneSnapshot = "+1 555-0177",
        deviceCategory = DeviceCategory.APPLIANCE.name,
        deviceManufacturer = "Breville",
        deviceModel = "Barista Express",
        serialOrImei = "BRV-870-4412",
        reportedProblem = "No power / tripped breaker on heating cycle",
        diagnosticNotes = "Initial intake scheduled for board & thermal fuse check.",
        conditionAtIntake = "Water tank removed at counter.",
        intakeChecklistJson = """{"power_on":false,"screen_intact":true,"touch_ok":true,"charging_ok":true,"audio_ok":true,"no_liquid":true,"sim_screws":true}""",
        technicianName = "Lead Tech",
        warrantyDays = 30,
        estimatedCostCents = b4.totalAmountCents,
        laborCostCents = b4.laborCents,
        partsCostCents = 0L,
        discountCents = 0L,
        taxRatePercent = taxRate,
        taxAmountCents = b4.taxAmountCents,
        totalAmountCents = b4.totalAmountCents,
        amountPaidCents = 0L,
        remainingBalanceCents = b4.totalAmountCents,
        dateReceived = now - 2 * hour,
        expectedCompletionDate = now + 2 * day,
        status = RepairStatus.RECEIVED,
        isDemo = true,
        updatedAt = now - 2 * hour,
      ),
    )

    val history = listOf(
      RepairStatusHistoryEntity("demo-hist-1", "demo-ord-1", null, RepairStatus.RECEIVED, "Checked in at front desk", now - 5 * day),
      RepairStatusHistoryEntity("demo-hist-2", "demo-ord-1", RepairStatus.RECEIVED, RepairStatus.IN_PROGRESS, "OLED replacement started", now - 4 * day - 4 * hour),
      RepairStatusHistoryEntity("demo-hist-3", "demo-ord-1", RepairStatus.IN_PROGRESS, RepairStatus.DELIVERED, "Delivered & signed by customer", now - 4 * day),
      RepairStatusHistoryEntity("demo-hist-4", "demo-ord-2", null, RepairStatus.RECEIVED, "Checked in with charger", now - 3 * day),
      RepairStatusHistoryEntity("demo-hist-5", "demo-ord-2", RepairStatus.RECEIVED, RepairStatus.READY_FOR_PICKUP, "SSD installed, OS verified", now - 6 * hour),
      RepairStatusHistoryEntity("demo-hist-6", "demo-ord-3", null, RepairStatus.RECEIVED, "Intake completed", now - 2 * day),
      RepairStatusHistoryEntity("demo-hist-7", "demo-ord-3", RepairStatus.RECEIVED, RepairStatus.IN_PROGRESS, "Disassembly in progress", now - 3 * hour),
      RepairStatusHistoryEntity("demo-hist-8", "demo-ord-4", null, RepairStatus.RECEIVED, "Received today", now - 2 * hour),
    )

    val usages = listOf(
      RepairPartUsageEntity("demo-use-1", "demo-ord-1", "demo-part-1", "iPhone 14 Pro OLED Display", "DEMO-IP14P-OLED", 1, 11500L, 18500L, now - 4 * day),
      RepairPartUsageEntity("demo-use-2", "demo-ord-2", "demo-part-3", "NVMe SSD 1TB Gen4", "DEMO-NVME-1TB", 1, 5800L, 9500L, now - 2 * day),
      RepairPartUsageEntity("demo-use-3", "demo-ord-3", "demo-part-4", "MacBook Pro Thermal Paste & Fan Kit", "DEMO-MBP-COOL", 1, 2200L, 4800L, now - 1 * day),
    )

    val invoices = listOf(
      InvoiceEntity(
        id = "demo-inv-1",
        invoiceNumber = "DEMO-INV-1001",
        orderId = "demo-ord-1",
        customerId = "demo-cust-1",
        documentType = DocumentType.INVOICE,
        laborCostCents = b1.laborCents,
        partsCostCents = b1.partsCents,
        discountCents = b1.discountCents,
        taxRatePercent = taxRate,
        taxAmountCents = b1.taxAmountCents,
        totalAmountCents = b1.totalAmountCents,
        amountPaidCents = b1.totalAmountCents,
        remainingBalanceCents = 0L,
        paymentStatus = PaymentStatus.PAID,
        notes = "90-day display warranty",
        isDemo = true,
        createdAt = now - 4 * day,
        updatedAt = now - 4 * day,
      ),
      InvoiceEntity(
        id = "demo-inv-2",
        invoiceNumber = "DEMO-INV-1002",
        orderId = "demo-ord-2",
        customerId = "demo-cust-2",
        documentType = DocumentType.INVOICE,
        laborCostCents = b2.laborCents,
        partsCostCents = b2.partsCents,
        discountCents = b2.discountCents,
        taxRatePercent = taxRate,
        taxAmountCents = b2.taxAmountCents,
        totalAmountCents = b2.totalAmountCents,
        amountPaidCents = 8000L,
        remainingBalanceCents = (b2.totalAmountCents - 8000L).coerceAtLeast(0L),
        paymentStatus = PaymentStatus.PARTIALLY_PAID,
        notes = "Deposit paid at intake",
        isDemo = true,
        createdAt = now - 2 * day,
        updatedAt = now - 2 * day,
      ),
    )

    val payments = listOf(
      PaymentEntity("demo-pay-1", "demo-ord-1", "demo-inv-1", b1.totalAmountCents, PaymentMethod.CASH, "Settled at pickup", now - 4 * day, true),
      PaymentEntity("demo-pay-2", "demo-ord-2", "demo-inv-2", 8000L, PaymentMethod.BANK_TRANSFER, "Intake deposit #8812", now - 2 * day, true),
    )

    val expenses = listOf(
      ExpenseEntity("demo-exp-1", "Workshop Supplies & Isopropyl Alcohol", "Consumables", 2800L, now - 6 * day, "Monthly bench restock", true),
    )

    return DemoDataBundle(
      customers = customers,
      inventoryItems = parts,
      inventoryMovements = movements,
      orders = orders,
      statusHistory = history,
      partUsages = usages,
      invoices = invoices,
      payments = payments,
      expenses = expenses,
    )
  }
}
