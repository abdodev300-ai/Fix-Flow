package com.example.ui.navigation

object FixFlowRoutes {
  const val DASHBOARD = "dashboard"
  const val ORDERS = "orders"
  const val CUSTOMERS = "customers"
  const val INVENTORY = "inventory"
  const val REPORTS = "reports"
  const val SETTINGS = "settings"

  const val ORDER_CREATE = "order_create"
  const val ORDER_EDIT = "order_edit/{orderId}"
  const val ORDER_DETAIL = "order_detail/{orderId}"
  const val CUSTOMER_DETAIL = "customer_detail/{customerId}"
  const val INVOICE_PREVIEW = "invoice_preview/{orderId}"
  const val ORA_KNOWLEDGE = "ora_knowledge?category={category}&brand={brand}&problem={problem}"
  const val AI_VISION_BENCH = "ai_vision_bench?tab={tab}"
  const val ENGINEERING_CONSOLE = "engineering_console"
  const val HARDWARE_DIAG_BENCH = "hardware_diag_bench"
  const val ENTERPRISE_OPS = "enterprise_ops"

  fun orderEdit(orderId: String): String = "order_edit/$orderId"
  fun orderDetail(orderId: String): String = "order_detail/$orderId"
  fun customerDetail(customerId: String): String = "customer_detail/$customerId"
  fun invoicePreview(orderId: String): String = "invoice_preview/$orderId"
  fun oraKnowledge(category: String = "", brand: String = "", problem: String = ""): String =
    "ora_knowledge?category=${android.net.Uri.encode(category)}&brand=${android.net.Uri.encode(brand)}&problem=${android.net.Uri.encode(problem)}"
  fun aiVisionBench(tab: Int = 0): String = "ai_vision_bench?tab=$tab"
}
