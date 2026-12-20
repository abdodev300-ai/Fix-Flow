package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    CustomerEntity::class,
    RepairOrderEntity::class,
    RepairStatusHistoryEntity::class,
    RepairPartUsageEntity::class,
    InvoiceEntity::class,
    PaymentEntity::class,
    InventoryItemEntity::class,
    InventoryMovementEntity::class,
    ExpenseEntity::class,
    ShopSettingsEntity::class,
    AuditLogEntity::class,
    StaffMemberEntity::class,
    SupplierEntity::class,
    RefundEntity::class,
  ],
  version = 2,
  exportSchema = true,
)
@TypeConverters(FixFlowTypeConverters::class)
abstract class FixFlowDatabase : RoomDatabase() {
  abstract fun dao(): FixFlowDao

  companion object {
    @Volatile private var INSTANCE: FixFlowDatabase? = null

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `audit_logs` (
            `id` TEXT NOT NULL,
            `tenantId` TEXT NOT NULL,
            `branchId` TEXT NOT NULL,
            `actorUserId` TEXT NOT NULL,
            `actorRole` TEXT NOT NULL,
            `action` TEXT NOT NULL,
            `targetType` TEXT NOT NULL,
            `targetId` TEXT NOT NULL,
            `severity` TEXT NOT NULL,
            `summary` TEXT NOT NULL,
            `metadataJson` TEXT NOT NULL,
            `timestampMillis` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_timestampMillis` ON `audit_logs` (`timestampMillis`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_tenantId` ON `audit_logs` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_action` ON `audit_logs` (`action`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `staff_members` (
            `id` TEXT NOT NULL,
            `tenantId` TEXT NOT NULL,
            `branchId` TEXT NOT NULL,
            `fullName` TEXT NOT NULL,
            `role` TEXT NOT NULL,
            `phoneNumber` TEXT NOT NULL,
            `specialties` TEXT NOT NULL,
            `isActive` INTEGER NOT NULL,
            `createdAt` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_members_tenantId` ON `staff_members` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_members_branchId` ON `staff_members` (`branchId`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `suppliers` (
            `id` TEXT NOT NULL,
            `tenantId` TEXT NOT NULL,
            `name` TEXT NOT NULL,
            `contactPerson` TEXT NOT NULL,
            `phoneNumber` TEXT NOT NULL,
            `email` TEXT NOT NULL,
            `address` TEXT NOT NULL,
            `leadTimeDays` INTEGER NOT NULL,
            `notes` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_tenantId` ON `suppliers` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_name` ON `suppliers` (`name`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `refunds` (
            `id` TEXT NOT NULL,
            `orderId` TEXT NOT NULL,
            `invoiceId` TEXT,
            `amountCents` INTEGER NOT NULL,
            `method` TEXT NOT NULL,
            `reason` TEXT NOT NULL,
            `processedByUserId` TEXT NOT NULL,
            `refundedAt` INTEGER NOT NULL,
            `isDemo` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_refunds_orderId` ON `refunds` (`orderId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_refunds_invoiceId` ON `refunds` (`invoiceId`)")
      }
    }

    fun getInstance(context: Context): FixFlowDatabase {
      val current = INSTANCE
      if (current != null && current.isOpen) return current
      return synchronized(this) {
        val synced = INSTANCE
        if (synced != null && synced.isOpen) {
          synced
        } else {
          val instance = Room.databaseBuilder(
            context.applicationContext,
            FixFlowDatabase::class.java,
            "fixflow_workshop.db",
          )
            .addMigrations(MIGRATION_1_2)
            .build()
          INSTANCE = instance
          instance
        }
      }
    }
  }
}
