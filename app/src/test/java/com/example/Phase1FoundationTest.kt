package com.example

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FixFlowDatabase
import com.example.security.AuditAction
import com.example.security.AuditLogger
import com.example.security.AuditSeverity
import com.example.security.FileAuditSink
import com.example.security.FixFlowPermission
import com.example.security.InMemoryAuditSink
import com.example.security.RbacDeniedException
import com.example.security.RbacPolicy
import com.example.security.StaffRole
import com.example.security.TenantBoundaryException
import com.example.security.TenantContext
import com.example.security.TenantSession
import com.example.security.WorkshopPlan
import com.example.ui.theme.FixFlowDesignTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1FoundationTest {

  @Test
  fun `tenant context defaults cleanly to offline local owner and blocks cross-tenant or cross-branch access`() {
    val auditLogger = AuditLogger(InMemoryAuditSink())
    val tenantContext = TenantContext(auditLogger = auditLogger)

    val initial = tenantContext.current()
    assertEquals(TenantSession.DEFAULT_LOCAL_TENANT_ID, initial.tenantId)
    assertEquals(TenantSession.DEFAULT_LOCAL_BRANCH_ID, initial.branchId)
    assertEquals(StaffRole.OWNER, initial.role)
    assertTrue(initial.isOfflineOnlyMode)

    // Matching tenant & branch passes
    tenantContext.validateTenantBoundary(TenantSession.DEFAULT_LOCAL_TENANT_ID)
    tenantContext.validateBranchBoundary(TenantSession.DEFAULT_LOCAL_BRANCH_ID)

    // Cross-tenant must fail and record critical audit log
    assertThrows(TenantBoundaryException::class.java) {
      tenantContext.validateTenantBoundary("other-tenant", "RepairOrder", "ord-9")
    }

    // Non-owner role must be blocked on another branch
    tenantContext.updateSession(
      TenantSession(
        tenantId = "workshop-1",
        branchId = "branch-a",
        actorUserId = "tech-1",
        role = StaffRole.TECHNICIAN,
        plan = WorkshopPlan.PRO_WORKSHOP,
        isOfflineOnlyMode = false,
      ),
    )
    assertThrows(TenantBoundaryException::class.java) {
      tenantContext.validateBranchBoundary("branch-b", "RepairOrder", "ord-10")
    }

    val recent = auditLogger.recentEntries(10)
    assertTrue(recent.any { it.action == AuditAction.TENANT_BOUNDARY_VIOLATION && it.severity == AuditSeverity.CRITICAL })
    assertTrue(recent.any { it.action == AuditAction.SESSION_CHANGED })
  }

  @Test
  fun `rbac policy enforces least privilege per staff role and logs denied attempts`() {
    val auditLogger = AuditLogger(InMemoryAuditSink())
    val techSession = TenantSession(
      tenantId = "t1",
      branchId = "b1",
      actorUserId = "tech-01",
      role = StaffRole.TECHNICIAN,
    )
    val cashierSession = TenantSession(
      tenantId = "t1",
      branchId = "b1",
      actorUserId = "cashier-01",
      role = StaffRole.CASHIER,
    )
    val viewerSession = TenantSession(
      tenantId = "t1",
      branchId = "b1",
      actorUserId = "viewer-01",
      role = StaffRole.VIEWER,
    )

    assertTrue(RbacPolicy.hasPermission(StaffRole.OWNER, FixFlowPermission.MANAGE_STAFF_AND_ROLES))
    assertTrue(RbacPolicy.hasPermission(techSession, FixFlowPermission.CHANGE_ORDER_STATUS))
    assertFalse(RbacPolicy.hasPermission(techSession, FixFlowPermission.ISSUE_REFUND))
    assertTrue(RbacPolicy.hasPermission(cashierSession, FixFlowPermission.RECORD_PAYMENT))
    assertFalse(RbacPolicy.hasPermission(cashierSession, FixFlowPermission.AUTHORIZE_NEGATIVE_STOCK))
    assertFalse(RbacPolicy.hasPermission(viewerSession, FixFlowPermission.CREATE_REPAIR_ORDER))

    assertThrows(RbacDeniedException::class.java) {
      RbacPolicy.requirePermission(
        session = techSession,
        permission = FixFlowPermission.EXPORT_OR_RESTORE_BACKUP,
        targetType = "Backup",
        targetId = "full",
        auditLogger = auditLogger,
      )
    }

    val entries = auditLogger.recentEntries(5)
    assertEquals(1, entries.size)
    assertEquals(AuditAction.RBAC_ACCESS_DENIED, entries.first().action)
    assertEquals(AuditSeverity.WARNING, entries.first().severity)
  }

  @Test
  fun `audit logger strips sensitive keys, redacts secrets, and persists safely to file sink`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val auditFile = File(context.cacheDir, "phase1_audit_test.jsonl").apply { delete() }
    val logger = AuditLogger(FileAuditSink(auditFile))
    val session = TenantSession()

    val entry = logger.log(
      session = session,
      action = AuditAction.SETTINGS_UPDATED,
      targetType = "ShopSettings",
      targetId = "1",
      summary = "Updated gateway with AIzaSyDummySecretValue123456789012 and Bearer abcdef.ghijk.123",
      metadata = mapOf(
        "api_key" to "should-not-appear",
        "token" to "secret-token",
        "currency" to "EGP",
      ),
    )

    assertFalse(entry.summary.contains("AIzaSyDummySecretValue"))
    assertFalse(entry.summary.contains("abcdef.ghijk.123"))
    assertTrue(entry.summary.contains("[REDACTED]"))
    assertFalse(entry.metadataJson.contains("should-not-appear"))
    assertFalse(entry.metadataJson.contains("secret-token"))
    assertTrue(entry.metadataJson.contains("EGP"))

    val loaded = logger.recentEntries(5)
    assertEquals(1, loaded.size)
    assertEquals(entry.id, loaded.first().id)
    auditFile.delete()
  }

  @Test
  fun `room database preserves all 10 baseline tables across v1 and v2`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, FixFlowDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val sqlite = db.openHelper.writableDatabase
      assertTrue(sqlite.version >= 2)

      val tables = mutableSetOf<String>()
      sqlite.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
        while (cursor.moveToNext()) {
          tables.add(cursor.getString(0))
        }
      }

      val expectedTables = setOf(
        "customers",
        "repair_orders",
        "repair_status_history",
        "repair_part_usages",
        "invoices",
        "payments",
        "inventory_items",
        "inventory_movements",
        "expenses",
        "shop_settings",
      )
      expectedTables.forEach { expected ->
        assertTrue("Missing baseline table $expected", expected in tables)
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun `design tokens satisfy material 3 minimum touch target and breakpoint rules`() {
    assertTrue(FixFlowDesignTokens.MinTouchTarget >= 48.dp)
    assertTrue(FixFlowDesignTokens.CompactMaxWidth == 600.dp)
    assertTrue(FixFlowDesignTokens.ContentMaxWidth == 1120.dp)
  }
}
