package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FixFlowDao {

  @Query("SELECT * FROM customers ORDER BY createdAt DESC")
  fun observeCustomers(): Flow<List<CustomerEntity>>

  @Query("SELECT * FROM customers ORDER BY createdAt DESC")
  suspend fun getAllCustomersOnce(): List<CustomerEntity>

  @Query("SELECT * FROM customers WHERE id = :id")
  suspend fun getCustomerById(id: String): CustomerEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCustomer(customer: CustomerEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCustomers(customers: List<CustomerEntity>)

  @Update
  suspend fun updateCustomer(customer: CustomerEntity)

  @Query("DELETE FROM customers WHERE id = :id")
  suspend fun deleteCustomerById(id: String)

  @Query("DELETE FROM customers WHERE isDemo = 1")
  suspend fun deleteDemoCustomers()

  @Query("DELETE FROM customers")
  suspend fun clearAllCustomers()

  @Query("SELECT * FROM repair_orders ORDER BY dateReceived DESC, updatedAt DESC")
  fun observeOrders(): Flow<List<RepairOrderEntity>>

  @Query("SELECT * FROM repair_orders ORDER BY dateReceived DESC")
  suspend fun getAllOrdersOnce(): List<RepairOrderEntity>

  @Query("SELECT * FROM repair_orders WHERE id = :id")
  suspend fun getOrderById(id: String): RepairOrderEntity?

  @Query("SELECT COUNT(*) FROM repair_orders WHERE orderNumber = :orderNumber")
  suspend fun countOrdersByNumber(orderNumber: String): Int

  @Query("SELECT orderNumber FROM repair_orders")
  suspend fun getAllOrderNumbers(): List<String>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertOrder(order: RepairOrderEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertOrdersReplace(orders: List<RepairOrderEntity>)

  @Update
  suspend fun updateOrder(order: RepairOrderEntity)

  @Query("UPDATE repair_orders SET customerNameSnapshot = :fullName, customerPhoneSnapshot = :phoneNumber WHERE customerId = :customerId")
  suspend fun updateOrderCustomerSnapshots(customerId: String, fullName: String, phoneNumber: String)

  @Query("DELETE FROM repair_orders WHERE id = :id")
  suspend fun deleteOrderById(id: String)

  @Query("DELETE FROM repair_orders WHERE isDemo = 1")
  suspend fun deleteDemoOrders()

  @Query("DELETE FROM repair_orders")
  suspend fun clearAllOrders()

  @Query("SELECT * FROM repair_status_history ORDER BY changedAt DESC")
  fun observeAllStatusHistory(): Flow<List<RepairStatusHistoryEntity>>

  @Query("SELECT * FROM repair_status_history WHERE orderId = :orderId ORDER BY changedAt DESC")
  suspend fun getStatusHistoryForOrder(orderId: String): List<RepairStatusHistoryEntity>

  @Query("SELECT * FROM repair_status_history")
  suspend fun getAllStatusHistoryOnce(): List<RepairStatusHistoryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertStatusHistory(entry: RepairStatusHistoryEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertStatusHistoryList(entries: List<RepairStatusHistoryEntity>)

  @Query("DELETE FROM repair_status_history WHERE orderId = :orderId")
  suspend fun deleteStatusHistoryForOrder(orderId: String)

  @Query("DELETE FROM repair_status_history WHERE orderId IN (SELECT id FROM repair_orders WHERE isDemo = 1)")
  suspend fun deleteDemoStatusHistory()

  @Query("DELETE FROM repair_status_history")
  suspend fun clearAllStatusHistory()

  @Query("SELECT * FROM repair_part_usages ORDER BY addedAt DESC")
  fun observeAllPartUsages(): Flow<List<RepairPartUsageEntity>>

  @Query("SELECT * FROM repair_part_usages WHERE orderId = :orderId ORDER BY addedAt ASC")
  suspend fun getPartUsagesForOrder(orderId: String): List<RepairPartUsageEntity>

  @Query("SELECT * FROM repair_part_usages WHERE id = :id")
  suspend fun getPartUsageById(id: String): RepairPartUsageEntity?

  @Query("SELECT * FROM repair_part_usages")
  suspend fun getAllPartUsagesOnce(): List<RepairPartUsageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPartUsage(usage: RepairPartUsageEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPartUsages(usages: List<RepairPartUsageEntity>)

  @Query("DELETE FROM repair_part_usages WHERE id = :id")
  suspend fun deletePartUsageById(id: String)

  @Query("DELETE FROM repair_part_usages WHERE orderId = :orderId")
  suspend fun deletePartUsagesForOrder(orderId: String)

  @Query("DELETE FROM repair_part_usages WHERE orderId IN (SELECT id FROM repair_orders WHERE isDemo = 1)")
  suspend fun deleteDemoPartUsages()

  @Query("DELETE FROM repair_part_usages")
  suspend fun clearAllPartUsages()

  @Query("SELECT * FROM invoices ORDER BY createdAt DESC")
  fun observeInvoices(): Flow<List<InvoiceEntity>>

  @Query("SELECT * FROM invoices")
  suspend fun getAllInvoicesOnce(): List<InvoiceEntity>

  @Query("SELECT * FROM invoices WHERE orderId = :orderId LIMIT 1")
  suspend fun getInvoiceByOrderId(orderId: String): InvoiceEntity?

  @Query("SELECT * FROM invoices WHERE id = :id")
  suspend fun getInvoiceById(id: String): InvoiceEntity?

  @Query("SELECT invoiceNumber FROM invoices")
  suspend fun getAllInvoiceNumbers(): List<String>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInvoice(invoice: InvoiceEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInvoices(invoices: List<InvoiceEntity>)

  @Update
  suspend fun updateInvoice(invoice: InvoiceEntity)

  @Query("DELETE FROM invoices WHERE orderId = :orderId")
  suspend fun deleteInvoicesForOrder(orderId: String)

  @Query("DELETE FROM invoices WHERE isDemo = 1")
  suspend fun deleteDemoInvoices()

  @Query("DELETE FROM invoices")
  suspend fun clearAllInvoices()

  @Query("SELECT * FROM payments ORDER BY paidAt DESC")
  fun observePayments(): Flow<List<PaymentEntity>>

  @Query("SELECT * FROM payments")
  suspend fun getAllPaymentsOnce(): List<PaymentEntity>

  @Query("SELECT * FROM payments WHERE orderId = :orderId ORDER BY paidAt DESC")
  suspend fun getPaymentsForOrder(orderId: String): List<PaymentEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPayment(payment: PaymentEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPayments(payments: List<PaymentEntity>)

  @Query("DELETE FROM payments WHERE orderId = :orderId")
  suspend fun deletePaymentsForOrder(orderId: String)

  @Query("DELETE FROM payments WHERE isDemo = 1")
  suspend fun deleteDemoPayments()

  @Query("DELETE FROM payments")
  suspend fun clearAllPayments()

  @Query("SELECT * FROM inventory_items ORDER BY partName ASC")
  fun observeInventoryItems(): Flow<List<InventoryItemEntity>>

  @Query("SELECT * FROM inventory_items ORDER BY partName ASC")
  suspend fun getAllInventoryItemsOnce(): List<InventoryItemEntity>

  @Query("SELECT * FROM inventory_items WHERE id = :id")
  suspend fun getInventoryItemById(id: String): InventoryItemEntity?

  @Query("SELECT COUNT(*) FROM inventory_items WHERE LOWER(sku) = LOWER(:sku) AND id != :excludeId")
  suspend fun countItemsBySku(sku: String, excludeId: String = ""): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertInventoryItem(item: InventoryItemEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInventoryItemsReplace(items: List<InventoryItemEntity>)

  @Update
  suspend fun updateInventoryItem(item: InventoryItemEntity)

  @Query("DELETE FROM inventory_items WHERE id = :id")
  suspend fun deleteInventoryItemById(id: String)

  @Query("DELETE FROM inventory_items WHERE isDemo = 1")
  suspend fun deleteDemoInventoryItems()

  @Query("DELETE FROM inventory_items")
  suspend fun clearAllInventoryItems()

  @Query("SELECT * FROM inventory_movements ORDER BY createdAt DESC")
  fun observeInventoryMovements(): Flow<List<InventoryMovementEntity>>

  @Query("SELECT * FROM inventory_movements")
  suspend fun getAllInventoryMovementsOnce(): List<InventoryMovementEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInventoryMovement(movement: InventoryMovementEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInventoryMovements(movements: List<InventoryMovementEntity>)

  @Query("DELETE FROM inventory_movements WHERE partId IN (SELECT id FROM inventory_items WHERE isDemo = 1)")
  suspend fun deleteDemoInventoryMovements()

  @Query("DELETE FROM inventory_movements")
  suspend fun clearAllInventoryMovements()

  @Query("SELECT * FROM expenses ORDER BY date DESC")
  fun observeExpenses(): Flow<List<ExpenseEntity>>

  @Query("SELECT * FROM expenses")
  suspend fun getAllExpensesOnce(): List<ExpenseEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertExpense(expense: ExpenseEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertExpenses(expenses: List<ExpenseEntity>)

  @Query("DELETE FROM expenses WHERE id = :id")
  suspend fun deleteExpenseById(id: String)

  @Query("DELETE FROM expenses WHERE isDemo = 1")
  suspend fun deleteDemoExpenses()

  @Query("DELETE FROM expenses")
  suspend fun clearAllExpenses()

  @Query("SELECT * FROM shop_settings WHERE id = 1")
  fun observeShopSettings(): Flow<ShopSettingsEntity?>

  @Query("SELECT * FROM shop_settings WHERE id = 1")
  suspend fun getShopSettingsOnce(): ShopSettingsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertShopSettings(settings: ShopSettingsEntity)

  @Query("SELECT * FROM audit_logs ORDER BY timestampMillis DESC LIMIT :limit")
  fun observeAuditLogs(limit: Int = 250): Flow<List<AuditLogEntity>>

  @Query("SELECT * FROM audit_logs ORDER BY timestampMillis DESC LIMIT :limit")
  suspend fun getAuditLogsOnce(limit: Int = 250): List<AuditLogEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAuditLog(entry: AuditLogEntity)

  @Query("SELECT * FROM staff_members ORDER BY isActive DESC, fullName ASC")
  fun observeStaffMembers(): Flow<List<StaffMemberEntity>>

  @Query("SELECT * FROM staff_members ORDER BY fullName ASC")
  suspend fun getAllStaffMembersOnce(): List<StaffMemberEntity>

  @Query("SELECT * FROM staff_members WHERE id = :id")
  suspend fun getStaffMemberById(id: String): StaffMemberEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertStaffMember(staff: StaffMemberEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertStaffMembers(staffList: List<StaffMemberEntity>)

  @Update
  suspend fun updateStaffMember(staff: StaffMemberEntity)

  @Query("DELETE FROM staff_members WHERE id = :id")
  suspend fun deleteStaffMemberById(id: String)

  @Query("DELETE FROM staff_members")
  suspend fun clearAllStaffMembers()

  @Query("SELECT * FROM suppliers ORDER BY name ASC")
  fun observeSuppliers(): Flow<List<SupplierEntity>>

  @Query("SELECT * FROM suppliers ORDER BY name ASC")
  suspend fun getAllSuppliersOnce(): List<SupplierEntity>

  @Query("SELECT * FROM suppliers WHERE id = :id")
  suspend fun getSupplierById(id: String): SupplierEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSupplier(supplier: SupplierEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSuppliers(suppliers: List<SupplierEntity>)

  @Update
  suspend fun updateSupplier(supplier: SupplierEntity)

  @Query("DELETE FROM suppliers WHERE id = :id")
  suspend fun deleteSupplierById(id: String)

  @Query("DELETE FROM suppliers")
  suspend fun clearAllSuppliers()

  @Query("SELECT * FROM refunds ORDER BY refundedAt DESC")
  fun observeRefunds(): Flow<List<RefundEntity>>

  @Query("SELECT * FROM refunds")
  suspend fun getAllRefundsOnce(): List<RefundEntity>

  @Query("SELECT * FROM refunds WHERE orderId = :orderId ORDER BY refundedAt DESC")
  suspend fun getRefundsForOrder(orderId: String): List<RefundEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRefund(refund: RefundEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRefunds(refunds: List<RefundEntity>)

  @Query("DELETE FROM refunds WHERE orderId = :orderId")
  suspend fun deleteRefundsForOrder(orderId: String)

  @Query("DELETE FROM refunds WHERE isDemo = 1")
  suspend fun deleteDemoRefunds()

  @Query("DELETE FROM refunds")
  suspend fun clearAllRefunds()
}
