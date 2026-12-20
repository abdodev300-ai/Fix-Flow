package com.example.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

@Immutable
data class AppCoreStrings(
  val appName: String,
  val navDashboard: String,
  val navOrders: String,
  val navCustomers: String,
  val navInventory: String,
  val navReports: String,
  val navSettings: String,
  val newRepairOrder: String,
  val globalSearchHint: String,
  val noSearchResults: String,
  val demoBadge: String,
  val demoBannerTitle: String,
  val demoBannerActionClear: String,
  val loadDemoData: String,
  val clearDemoData: String,

  val dashboardSubtitle: String,
  val totalOrders: String,
  val receivedToday: String,
  val inProgress: String,
  val readyForPickup: String,
  val completedOrders: String,
  val outstandingBalances: String,
  val monthRevenue: String,
  val recentOrders: String,
  val statusSummary: String,
  val lowStockAlerts: String,
  val overdueAlerts: String,
  val warrantyExpiringSoon: String,
  val quickActions: String,
  val addCustomer: String,
  val addPart: String,
  val viewReports: String,
  val emptyDashboardTitle: String,
  val emptyDashboardBody: String,

  val statusReceived: String,
  val statusDiagnosing: String,
  val statusWaitingForParts: String,
  val statusInProgress: String,
  val statusReadyForPickup: String,
  val statusDelivered: String,
  val statusCancelled: String,

  val customersTitle: String,
  val searchCustomersHint: String,
  val emptyCustomersTitle: String,
  val emptyCustomersBody: String,
  val customerFullName: String,
  val customerPhone: String,
  val customerEmail: String,
  val customerAddress: String,
  val customerNotes: String,
  val customerRepairHistory: String,
  val editCustomer: String,
  val deleteCustomer: String,
  val deleteCustomerConfirm: String,
  val customerTotalSpent: String,
  val customerBalanceDue: String,
)

@Immutable
data class AppWorkflowStrings(
  val ordersTitle: String,
  val searchOrdersHint: String,
  val allStatuses: String,
  val emptyOrdersTitle: String,
  val emptyOrdersBody: String,
  val orderNumber: String,
  val selectCustomer: String,
  val deviceCategory: String,
  val manufacturer: String,
  val model: String,
  val serialOrImei: String,
  val reportedProblem: String,
  val diagnosticNotes: String,
  val conditionAtIntake: String,
  val intakeChecklist: String,
  val devicePhotos: String,
  val addPhoto: String,
  val technician: String,
  val warrantyDays: String,
  val estimatedCost: String,
  val laborCost: String,
  val partsCost: String,
  val discount: String,
  val tax: String,
  val totalAmount: String,
  val amountPaid: String,
  val remainingBalance: String,
  val dateReceived: String,
  val expectedCompletion: String,
  val actualDelivery: String,
  val statusHistory: String,
  val changeStatus: String,
  val statusChangeNote: String,
  val printIntakeReceipt: String,
  val shareIntakeReceipt: String,
  val notifyCustomerTemplate: String,
  val partsUsed: String,
  val addSparePart: String,
  val editOrder: String,
  val deleteOrder: String,
  val deleteOrderConfirm: String,

  val quotationAndInvoice: String,
  val createQuotation: String,
  val createInvoice: String,
  val convertToInvoice: String,
  val invoiceNumber: String,
  val quotationTitle: String,
  val invoiceTitle: String,
  val paymentStatusUnpaid: String,
  val paymentStatusPartial: String,
  val paymentStatusPaid: String,
  val recordPayment: String,
  val paymentAmount: String,
  val paymentMethod: String,
  val paymentReference: String,
  val paymentHistory: String,
  val exportPdf: String,
  val printDocument: String,
  val sharePdf: String,
  val methodCash: String,
  val methodBankTransfer: String,
  val methodMobileWallet: String,
  val methodCardRef: String,
  val methodOther: String,

  val inventoryTitle: String,
  val searchInventoryHint: String,
  val lowStockOnly: String,
  val emptyInventoryTitle: String,
  val emptyInventoryBody: String,
  val partName: String,
  val category: String,
  val sku: String,
  val quantityAvailable: String,
  val minStockThreshold: String,
  val purchaseCost: String,
  val sellingPrice: String,
  val supplierName: String,
  val adjustStock: String,
  val adjustmentDelta: String,
  val adjustmentReason: String,
  val movementHistory: String,
  val insufficientStockTitle: String,
  val insufficientStockBody: String,
  val authorizeNegativeStock: String,
  val deletePart: String,
  val deletePartConfirm: String,

  val reportsTitle: String,
  val dateRange7Days: String,
  val dateRange30Days: String,
  val dateRangeMonth: String,
  val dateRangeAll: String,
  val billedRevenue: String,
  val paymentsReceived: String,
  val estimatedGrossProfit: String,
  val shopExpenses: String,
  val netOperatingEstimate: String,
  val inventoryCostValue: String,
  val inventoryRetailValue: String,
  val completedRepairsCount: String,
  val revenueByMonth: String,
  val repairCategoriesBreakdown: String,
  val addExpense: String,
  val expenseTitle: String,
  val expenseAmount: String,
  val profitDisclaimer: String,
)

@Immutable
data class AppEnterpriseStrings(
  val settingsTitle: String,
  val shopProfile: String,
  val shopName: String,
  val shopAddress: String,
  val shopPhone: String,
  val shopEmail: String,
  val shopLogo: String,
  val pickLogo: String,
  val localizationAndCurrency: String,
  val currencyLabel: String,
  val languageLabel: String,
  val darkModeLabel: String,
  val invoiceAndTaxPrefs: String,
  val defaultTaxRate: String,
  val enableTaxByDefault: String,
  val invoicePrefix: String,
  val orderPrefix: String,
  val invoiceFooterNote: String,
  val defaultWarranty: String,
  val techniciansList: String,
  val backupAndExport: String,
  val localBackupNotice: String,
  val exportJsonBackup: String,
  val importJsonBackup: String,
  val exportOrdersCsv: String,
  val exportCustomersCsv: String,
  val exportInventoryCsv: String,
  val aboutFixFlow: String,
  val thirdPartyLicenses: String,
  val setupWizardTitle: String,
  val setupWizardSubtitle: String,
  val getStarted: String,
  val skipSetup: String,

  val activeOperator: String,
  val switchOperator: String,
  val workshopOwner: String,
  val staffAndRoles: String,
  val addStaffMember: String,
  val editStaffMember: String,
  val staffFullName: String,
  val staffRole: String,
  val staffSpecialties: String,
  val staffActive: String,
  val noStaffYet: String,
  val auditLogsTitle: String,
  val noAuditLogsYet: String,
  val filterAllSeverities: String,
  val rbacDeniedNotice: String,
  val issueRefund: String,
  val refundAmount: String,
  val refundReason: String,
  val refundHistory: String,
  val refundIssuedSuccess: String,
  val suppliersTitle: String,
  val addSupplier: String,
  val editSupplier: String,
  val supplierContact: String,
  val supplierLeadTimeDays: String,
  val noSuppliersYet: String,
  val deleteSupplierConfirm: String,
  val profitMarginsRestricted: String,

  val cloudSyncTitle: String,
  val cloudSyncSubtitle: String,
  val signInWithGoogle: String,
  val signOutGoogle: String,
  val syncWorkshopNow: String,
  val syncingToCloud: String,
  val cloudSyncSuccess: String,
  val cloudNotSignedInNotice: String,
  val aiDiagnosticsButton: String,
  val aiDiagnosticsTitle: String,
  val aiDiagnosticsRunning: String,
  val aiRootCausesLabel: String,
  val aiChecksLabel: String,
  val aiSuggestedPartsLabel: String,
  val aiCustomerDraftLabel: String,
  val aiCopyDraftButton: String,
  val aiSafetyWarningLabel: String,
  val aiRetryButton: String,
  val digitalPassportButton: String,
  val digitalPassportTitle: String,
  val passportCodeLabel: String,
  val passportVerifiedLabel: String,
  val passportShareText: String,
  val passportExportPdf: String,
  val passportSaveCloud: String,
  val passportSavedCloudSuccess: String,
  val chooseLanguage25: String,
  val searchLanguageHint: String,
  val switchGoogleAccount: String,
  val googleSignInCancelled: String,
  val googleNoAccountsTitle: String,
  val googleNoAccountsBody: String,
  val addGoogleAccountDevice: String,
  val continueOffline: String,
  val googleAccountOptionalLabel: String,

  val save: String,
  val cancel: String,
  val delete: String,
  val edit: String,
  val confirm: String,
  val close: String,
  val requiredFieldError: String,
  val invalidNumberError: String,
  val duplicateSkuError: String,
  val errorGeneric: String,
)

/**
 * Modular composite string container (split across 3 sub-records to remain well below
 * the JVM 255-parameter constructor/copy signature limit while preserving direct property access).
 */
@Immutable
data class AppStrings(
  val core: AppCoreStrings,
  val workflow: AppWorkflowStrings,
  val enterprise: AppEnterpriseStrings,
) {
  val appName: String get() = core.appName
  val navDashboard: String get() = core.navDashboard
  val navOrders: String get() = core.navOrders
  val navCustomers: String get() = core.navCustomers
  val navInventory: String get() = core.navInventory
  val navReports: String get() = core.navReports
  val navSettings: String get() = core.navSettings
  val newRepairOrder: String get() = core.newRepairOrder
  val globalSearchHint: String get() = core.globalSearchHint
  val noSearchResults: String get() = core.noSearchResults
  val demoBadge: String get() = core.demoBadge
  val demoBannerTitle: String get() = core.demoBannerTitle
  val demoBannerActionClear: String get() = core.demoBannerActionClear
  val loadDemoData: String get() = core.loadDemoData
  val clearDemoData: String get() = core.clearDemoData
  val dashboardSubtitle: String get() = core.dashboardSubtitle
  val totalOrders: String get() = core.totalOrders
  val receivedToday: String get() = core.receivedToday
  val inProgress: String get() = core.inProgress
  val readyForPickup: String get() = core.readyForPickup
  val completedOrders: String get() = core.completedOrders
  val outstandingBalances: String get() = core.outstandingBalances
  val monthRevenue: String get() = core.monthRevenue
  val recentOrders: String get() = core.recentOrders
  val statusSummary: String get() = core.statusSummary
  val lowStockAlerts: String get() = core.lowStockAlerts
  val overdueAlerts: String get() = core.overdueAlerts
  val warrantyExpiringSoon: String get() = core.warrantyExpiringSoon
  val quickActions: String get() = core.quickActions
  val addCustomer: String get() = core.addCustomer
  val addPart: String get() = core.addPart
  val viewReports: String get() = core.viewReports
  val emptyDashboardTitle: String get() = core.emptyDashboardTitle
  val emptyDashboardBody: String get() = core.emptyDashboardBody
  val statusReceived: String get() = core.statusReceived
  val statusDiagnosing: String get() = core.statusDiagnosing
  val statusWaitingForParts: String get() = core.statusWaitingForParts
  val statusInProgress: String get() = core.statusInProgress
  val statusReadyForPickup: String get() = core.statusReadyForPickup
  val statusDelivered: String get() = core.statusDelivered
  val statusCancelled: String get() = core.statusCancelled
  val customersTitle: String get() = core.customersTitle
  val searchCustomersHint: String get() = core.searchCustomersHint
  val emptyCustomersTitle: String get() = core.emptyCustomersTitle
  val emptyCustomersBody: String get() = core.emptyCustomersBody
  val customerFullName: String get() = core.customerFullName
  val customerPhone: String get() = core.customerPhone
  val customerEmail: String get() = core.customerEmail
  val customerAddress: String get() = core.customerAddress
  val customerNotes: String get() = core.customerNotes
  val customerRepairHistory: String get() = core.customerRepairHistory
  val editCustomer: String get() = core.editCustomer
  val deleteCustomer: String get() = core.deleteCustomer
  val deleteCustomerConfirm: String get() = core.deleteCustomerConfirm
  val customerTotalSpent: String get() = core.customerTotalSpent
  val customerBalanceDue: String get() = core.customerBalanceDue

  val ordersTitle: String get() = workflow.ordersTitle
  val searchOrdersHint: String get() = workflow.searchOrdersHint
  val allStatuses: String get() = workflow.allStatuses
  val emptyOrdersTitle: String get() = workflow.emptyOrdersTitle
  val emptyOrdersBody: String get() = workflow.emptyOrdersBody
  val orderNumber: String get() = workflow.orderNumber
  val selectCustomer: String get() = workflow.selectCustomer
  val deviceCategory: String get() = workflow.deviceCategory
  val manufacturer: String get() = workflow.manufacturer
  val model: String get() = workflow.model
  val serialOrImei: String get() = workflow.serialOrImei
  val reportedProblem: String get() = workflow.reportedProblem
  val diagnosticNotes: String get() = workflow.diagnosticNotes
  val conditionAtIntake: String get() = workflow.conditionAtIntake
  val intakeChecklist: String get() = workflow.intakeChecklist
  val devicePhotos: String get() = workflow.devicePhotos
  val addPhoto: String get() = workflow.addPhoto
  val technician: String get() = workflow.technician
  val warrantyDays: String get() = workflow.warrantyDays
  val estimatedCost: String get() = workflow.estimatedCost
  val laborCost: String get() = workflow.laborCost
  val partsCost: String get() = workflow.partsCost
  val discount: String get() = workflow.discount
  val tax: String get() = workflow.tax
  val totalAmount: String get() = workflow.totalAmount
  val amountPaid: String get() = workflow.amountPaid
  val remainingBalance: String get() = workflow.remainingBalance
  val dateReceived: String get() = workflow.dateReceived
  val expectedCompletion: String get() = workflow.expectedCompletion
  val actualDelivery: String get() = workflow.actualDelivery
  val statusHistory: String get() = workflow.statusHistory
  val changeStatus: String get() = workflow.changeStatus
  val statusChangeNote: String get() = workflow.statusChangeNote
  val printIntakeReceipt: String get() = workflow.printIntakeReceipt
  val shareIntakeReceipt: String get() = workflow.shareIntakeReceipt
  val notifyCustomerTemplate: String get() = workflow.notifyCustomerTemplate
  val partsUsed: String get() = workflow.partsUsed
  val addSparePart: String get() = workflow.addSparePart
  val editOrder: String get() = workflow.editOrder
  val deleteOrder: String get() = workflow.deleteOrder
  val deleteOrderConfirm: String get() = workflow.deleteOrderConfirm
  val quotationAndInvoice: String get() = workflow.quotationAndInvoice
  val createQuotation: String get() = workflow.createQuotation
  val createInvoice: String get() = workflow.createInvoice
  val convertToInvoice: String get() = workflow.convertToInvoice
  val invoiceNumber: String get() = workflow.invoiceNumber
  val quotationTitle: String get() = workflow.quotationTitle
  val invoiceTitle: String get() = workflow.invoiceTitle
  val paymentStatusUnpaid: String get() = workflow.paymentStatusUnpaid
  val paymentStatusPartial: String get() = workflow.paymentStatusPartial
  val paymentStatusPaid: String get() = workflow.paymentStatusPaid
  val recordPayment: String get() = workflow.recordPayment
  val paymentAmount: String get() = workflow.paymentAmount
  val paymentMethod: String get() = workflow.paymentMethod
  val paymentReference: String get() = workflow.paymentReference
  val paymentHistory: String get() = workflow.paymentHistory
  val exportPdf: String get() = workflow.exportPdf
  val printDocument: String get() = workflow.printDocument
  val sharePdf: String get() = workflow.sharePdf
  val methodCash: String get() = workflow.methodCash
  val methodBankTransfer: String get() = workflow.methodBankTransfer
  val methodMobileWallet: String get() = workflow.methodMobileWallet
  val methodCardRef: String get() = workflow.methodCardRef
  val methodOther: String get() = workflow.methodOther
  val inventoryTitle: String get() = workflow.inventoryTitle
  val searchInventoryHint: String get() = workflow.searchInventoryHint
  val lowStockOnly: String get() = workflow.lowStockOnly
  val emptyInventoryTitle: String get() = workflow.emptyInventoryTitle
  val emptyInventoryBody: String get() = workflow.emptyInventoryBody
  val partName: String get() = workflow.partName
  val category: String get() = workflow.category
  val sku: String get() = workflow.sku
  val quantityAvailable: String get() = workflow.quantityAvailable
  val minStockThreshold: String get() = workflow.minStockThreshold
  val purchaseCost: String get() = workflow.purchaseCost
  val sellingPrice: String get() = workflow.sellingPrice
  val supplierName: String get() = workflow.supplierName
  val adjustStock: String get() = workflow.adjustStock
  val adjustmentDelta: String get() = workflow.adjustmentDelta
  val adjustmentReason: String get() = workflow.adjustmentReason
  val movementHistory: String get() = workflow.movementHistory
  val insufficientStockTitle: String get() = workflow.insufficientStockTitle
  val insufficientStockBody: String get() = workflow.insufficientStockBody
  val authorizeNegativeStock: String get() = workflow.authorizeNegativeStock
  val deletePart: String get() = workflow.deletePart
  val deletePartConfirm: String get() = workflow.deletePartConfirm
  val reportsTitle: String get() = workflow.reportsTitle
  val dateRange7Days: String get() = workflow.dateRange7Days
  val dateRange30Days: String get() = workflow.dateRange30Days
  val dateRangeMonth: String get() = workflow.dateRangeMonth
  val dateRangeAll: String get() = workflow.dateRangeAll
  val billedRevenue: String get() = workflow.billedRevenue
  val paymentsReceived: String get() = workflow.paymentsReceived
  val estimatedGrossProfit: String get() = workflow.estimatedGrossProfit
  val shopExpenses: String get() = workflow.shopExpenses
  val netOperatingEstimate: String get() = workflow.netOperatingEstimate
  val inventoryCostValue: String get() = workflow.inventoryCostValue
  val inventoryRetailValue: String get() = workflow.inventoryRetailValue
  val completedRepairsCount: String get() = workflow.completedRepairsCount
  val revenueByMonth: String get() = workflow.revenueByMonth
  val repairCategoriesBreakdown: String get() = workflow.repairCategoriesBreakdown
  val addExpense: String get() = workflow.addExpense
  val expenseTitle: String get() = workflow.expenseTitle
  val expenseAmount: String get() = workflow.expenseAmount
  val profitDisclaimer: String get() = workflow.profitDisclaimer

  val settingsTitle: String get() = enterprise.settingsTitle
  val shopProfile: String get() = enterprise.shopProfile
  val shopName: String get() = enterprise.shopName
  val shopAddress: String get() = enterprise.shopAddress
  val shopPhone: String get() = enterprise.shopPhone
  val shopEmail: String get() = enterprise.shopEmail
  val shopLogo: String get() = enterprise.shopLogo
  val pickLogo: String get() = enterprise.pickLogo
  val localizationAndCurrency: String get() = enterprise.localizationAndCurrency
  val currencyLabel: String get() = enterprise.currencyLabel
  val languageLabel: String get() = enterprise.languageLabel
  val darkModeLabel: String get() = enterprise.darkModeLabel
  val invoiceAndTaxPrefs: String get() = enterprise.invoiceAndTaxPrefs
  val defaultTaxRate: String get() = enterprise.defaultTaxRate
  val enableTaxByDefault: String get() = enterprise.enableTaxByDefault
  val invoicePrefix: String get() = enterprise.invoicePrefix
  val orderPrefix: String get() = enterprise.orderPrefix
  val invoiceFooterNote: String get() = enterprise.invoiceFooterNote
  val defaultWarranty: String get() = enterprise.defaultWarranty
  val techniciansList: String get() = enterprise.techniciansList
  val backupAndExport: String get() = enterprise.backupAndExport
  val localBackupNotice: String get() = enterprise.localBackupNotice
  val exportJsonBackup: String get() = enterprise.exportJsonBackup
  val importJsonBackup: String get() = enterprise.importJsonBackup
  val exportOrdersCsv: String get() = enterprise.exportOrdersCsv
  val exportCustomersCsv: String get() = enterprise.exportCustomersCsv
  val exportInventoryCsv: String get() = enterprise.exportInventoryCsv
  val aboutFixFlow: String get() = enterprise.aboutFixFlow
  val thirdPartyLicenses: String get() = enterprise.thirdPartyLicenses
  val setupWizardTitle: String get() = enterprise.setupWizardTitle
  val setupWizardSubtitle: String get() = enterprise.setupWizardSubtitle
  val getStarted: String get() = enterprise.getStarted
  val skipSetup: String get() = enterprise.skipSetup
  val activeOperator: String get() = enterprise.activeOperator
  val switchOperator: String get() = enterprise.switchOperator
  val workshopOwner: String get() = enterprise.workshopOwner
  val staffAndRoles: String get() = enterprise.staffAndRoles
  val addStaffMember: String get() = enterprise.addStaffMember
  val editStaffMember: String get() = enterprise.editStaffMember
  val staffFullName: String get() = enterprise.staffFullName
  val staffRole: String get() = enterprise.staffRole
  val staffSpecialties: String get() = enterprise.staffSpecialties
  val staffActive: String get() = enterprise.staffActive
  val noStaffYet: String get() = enterprise.noStaffYet
  val auditLogsTitle: String get() = enterprise.auditLogsTitle
  val noAuditLogsYet: String get() = enterprise.noAuditLogsYet
  val filterAllSeverities: String get() = enterprise.filterAllSeverities
  val rbacDeniedNotice: String get() = enterprise.rbacDeniedNotice
  val issueRefund: String get() = enterprise.issueRefund
  val refundAmount: String get() = enterprise.refundAmount
  val refundReason: String get() = enterprise.refundReason
  val refundHistory: String get() = enterprise.refundHistory
  val refundIssuedSuccess: String get() = enterprise.refundIssuedSuccess
  val suppliersTitle: String get() = enterprise.suppliersTitle
  val addSupplier: String get() = enterprise.addSupplier
  val editSupplier: String get() = enterprise.editSupplier
  val supplierContact: String get() = enterprise.supplierContact
  val supplierLeadTimeDays: String get() = enterprise.supplierLeadTimeDays
  val noSuppliersYet: String get() = enterprise.noSuppliersYet
  val deleteSupplierConfirm: String get() = enterprise.deleteSupplierConfirm
  val profitMarginsRestricted: String get() = enterprise.profitMarginsRestricted
  val cloudSyncTitle: String get() = enterprise.cloudSyncTitle
  val cloudSyncSubtitle: String get() = enterprise.cloudSyncSubtitle
  val signInWithGoogle: String get() = enterprise.signInWithGoogle
  val signOutGoogle: String get() = enterprise.signOutGoogle
  val syncWorkshopNow: String get() = enterprise.syncWorkshopNow
  val syncingToCloud: String get() = enterprise.syncingToCloud
  val cloudSyncSuccess: String get() = enterprise.cloudSyncSuccess
  val cloudNotSignedInNotice: String get() = enterprise.cloudNotSignedInNotice
  val aiDiagnosticsButton: String get() = enterprise.aiDiagnosticsButton
  val aiDiagnosticsTitle: String get() = enterprise.aiDiagnosticsTitle
  val aiDiagnosticsRunning: String get() = enterprise.aiDiagnosticsRunning
  val aiRootCausesLabel: String get() = enterprise.aiRootCausesLabel
  val aiChecksLabel: String get() = enterprise.aiChecksLabel
  val aiSuggestedPartsLabel: String get() = enterprise.aiSuggestedPartsLabel
  val aiCustomerDraftLabel: String get() = enterprise.aiCustomerDraftLabel
  val aiCopyDraftButton: String get() = enterprise.aiCopyDraftButton
  val aiSafetyWarningLabel: String get() = enterprise.aiSafetyWarningLabel
  val aiRetryButton: String get() = enterprise.aiRetryButton
  val digitalPassportButton: String get() = enterprise.digitalPassportButton
  val digitalPassportTitle: String get() = enterprise.digitalPassportTitle
  val passportCodeLabel: String get() = enterprise.passportCodeLabel
  val passportVerifiedLabel: String get() = enterprise.passportVerifiedLabel
  val passportShareText: String get() = enterprise.passportShareText
  val passportExportPdf: String get() = enterprise.passportExportPdf
  val passportSaveCloud: String get() = enterprise.passportSaveCloud
  val passportSavedCloudSuccess: String get() = enterprise.passportSavedCloudSuccess
  val chooseLanguage25: String get() = enterprise.chooseLanguage25
  val searchLanguageHint: String get() = enterprise.searchLanguageHint
  val switchGoogleAccount: String get() = enterprise.switchGoogleAccount
  val googleSignInCancelled: String get() = enterprise.googleSignInCancelled
  val googleNoAccountsTitle: String get() = enterprise.googleNoAccountsTitle
  val googleNoAccountsBody: String get() = enterprise.googleNoAccountsBody
  val addGoogleAccountDevice: String get() = enterprise.addGoogleAccountDevice
  val continueOffline: String get() = enterprise.continueOffline
  val googleAccountOptionalLabel: String get() = enterprise.googleAccountOptionalLabel
  val save: String get() = enterprise.save
  val cancel: String get() = enterprise.cancel
  val delete: String get() = enterprise.delete
  val edit: String get() = enterprise.edit
  val confirm: String get() = enterprise.confirm
  val close: String get() = enterprise.close
  val requiredFieldError: String get() = enterprise.requiredFieldError
  val invalidNumberError: String get() = enterprise.invalidNumberError
  val duplicateSkuError: String get() = enterprise.duplicateSkuError
  val errorGeneric: String get() = enterprise.errorGeneric
}

val EnglishStrings = AppStrings(
  core = AppCoreStrings(
    appName = "FixFlow",
    navDashboard = "Dashboard",
    navOrders = "Orders",
    navCustomers = "Customers",
    navInventory = "Inventory",
    navReports = "Reports",
    navSettings = "Settings",
    newRepairOrder = "New Repair Order",
    globalSearchHint = "Search orders, customers, parts, invoices...",
    noSearchResults = "No matching records found",
    demoBadge = "DEMO",
    demoBannerTitle = "Sample demo records active",
    demoBannerActionClear = "Clear Demo",
    loadDemoData = "Load Sample Demo Data",
    clearDemoData = "Remove Demo Data Only",

    dashboardSubtitle = "Live shop operations & workshop status",
    totalOrders = "Total Orders",
    receivedToday = "Received Today",
    inProgress = "In Progress",
    readyForPickup = "Ready for Pickup",
    completedOrders = "Completed",
    outstandingBalances = "Outstanding",
    monthRevenue = "Month Revenue",
    recentOrders = "Recent Repair Orders",
    statusSummary = "Repair Status Summary",
    lowStockAlerts = "Low-Stock Alerts",
    overdueAlerts = "Overdue Repairs",
    warrantyExpiringSoon = "Active Warranties",
    quickActions = "Quick Actions",
    addCustomer = "Add Customer",
    addPart = "Add Part",
    viewReports = "View Reports",
    emptyDashboardTitle = "Your Workshop Is Ready",
    emptyDashboardBody = "Configure your shop, add your first repair order, or load sample demo records to explore FixFlow.",

    statusReceived = "Received",
    statusDiagnosing = "Diagnosing",
    statusWaitingForParts = "Waiting for Parts",
    statusInProgress = "In Progress",
    statusReadyForPickup = "Ready for Pickup",
    statusDelivered = "Delivered",
    statusCancelled = "Cancelled",

    customersTitle = "Customers",
    searchCustomersHint = "Search by name or phone...",
    emptyCustomersTitle = "No Customers Yet",
    emptyCustomersBody = "Add customers to track devices, repair history, and balances.",
    customerFullName = "Full Name *",
    customerPhone = "Phone Number *",
    customerEmail = "Email (Optional)",
    customerAddress = "Address (Optional)",
    customerNotes = "Notes",
    customerRepairHistory = "Repair History",
    editCustomer = "Edit Customer",
    deleteCustomer = "Delete Customer",
    deleteCustomerConfirm = "Delete this customer? Existing repair orders will preserve their historical record.",
    customerTotalSpent = "Total Billed",
    customerBalanceDue = "Balance Due",
  ),
  workflow = AppWorkflowStrings(
    ordersTitle = "Repair Orders",
    searchOrdersHint = "Search order #, customer, device, IMEI...",
    allStatuses = "All",
    emptyOrdersTitle = "No Repair Orders",
    emptyOrdersBody = "Tap New Repair Order to check in a device and issue an intake receipt.",
    orderNumber = "Order #",
    selectCustomer = "Customer *",
    deviceCategory = "Device Category",
    manufacturer = "Manufacturer *",
    model = "Device Model *",
    serialOrImei = "Serial / IMEI (Optional)",
    reportedProblem = "Reported Problem *",
    diagnosticNotes = "Diagnostic Notes",
    conditionAtIntake = "Condition at Intake",
    intakeChecklist = "Intake Inspection Checklist",
    devicePhotos = "Device Photos",
    addPhoto = "Add Photo",
    technician = "Assigned Technician",
    warrantyDays = "Warranty (Days)",
    estimatedCost = "Estimated Cost",
    laborCost = "Labor Cost",
    partsCost = "Parts Cost",
    discount = "Discount",
    tax = "Tax",
    totalAmount = "Total Amount",
    amountPaid = "Amount Paid",
    remainingBalance = "Remaining Balance",
    dateReceived = "Received",
    expectedCompletion = "Expected Completion",
    actualDelivery = "Delivered",
    statusHistory = "Status History",
    changeStatus = "Update Status",
    statusChangeNote = "Status note (optional)",
    printIntakeReceipt = "Print Intake Receipt",
    shareIntakeReceipt = "Share Receipt PDF",
    notifyCustomerTemplate = "Message Customer",
    partsUsed = "Spare Parts Used",
    addSparePart = "Add Part from Inventory",
    editOrder = "Edit Order",
    deleteOrder = "Delete Order",
    deleteOrderConfirm = "Permanently delete this repair order and its linked payments/invoices?",

    quotationAndInvoice = "Quotation & Invoice",
    createQuotation = "Generate Quotation",
    createInvoice = "Generate Invoice",
    convertToInvoice = "Convert to Final Invoice",
    invoiceNumber = "Document #",
    quotationTitle = "QUOTATION",
    invoiceTitle = "INVOICE",
    paymentStatusUnpaid = "Unpaid",
    paymentStatusPartial = "Partially Paid",
    paymentStatusPaid = "Paid",
    recordPayment = "Record Payment",
    paymentAmount = "Payment Amount",
    paymentMethod = "Payment Method",
    paymentReference = "Reference / Note",
    paymentHistory = "Payment History",
    exportPdf = "Save PDF",
    printDocument = "Print",
    sharePdf = "Share PDF",
    methodCash = "Cash",
    methodBankTransfer = "Bank Transfer",
    methodMobileWallet = "Mobile Wallet",
    methodCardRef = "POS Terminal Ref",
    methodOther = "Other",

    inventoryTitle = "Inventory",
    searchInventoryHint = "Search part name, SKU, category...",
    lowStockOnly = "Low Stock",
    emptyInventoryTitle = "No Spare Parts",
    emptyInventoryBody = "Add parts to track quantities, purchase costs, and automatic deductions during repairs.",
    partName = "Part Name *",
    category = "Category",
    sku = "SKU *",
    quantityAvailable = "Quantity Available",
    minStockThreshold = "Min Stock Alert",
    purchaseCost = "Purchase Cost",
    sellingPrice = "Selling Price",
    supplierName = "Supplier (Optional)",
    adjustStock = "Adjust Stock",
    adjustmentDelta = "Quantity Change (+/-)",
    adjustmentReason = "Adjustment Note",
    movementHistory = "Movement History",
    insufficientStockTitle = "Insufficient Stock",
    insufficientStockBody = "Requested quantity exceeds available stock. Authorize negative stock override?",
    authorizeNegativeStock = "Authorize Override",
    deletePart = "Delete Part",
    deletePartConfirm = "Delete this spare part from inventory?",

    reportsTitle = "Financial Reports",
    dateRange7Days = "7 Days",
    dateRange30Days = "30 Days",
    dateRangeMonth = "This Month",
    dateRangeAll = "All Time",
    billedRevenue = "Billed Revenue",
    paymentsReceived = "Payments Received",
    estimatedGrossProfit = "Est. Gross Profit",
    shopExpenses = "Shop Expenses",
    netOperatingEstimate = "Net Operating Est.",
    inventoryCostValue = "Inventory Cost Value",
    inventoryRetailValue = "Inventory Retail Value",
    completedRepairsCount = "Completed Repairs",
    revenueByMonth = "Monthly Revenue vs Collected",
    repairCategoriesBreakdown = "Repairs by Category",
    addExpense = "Log Expense",
    expenseTitle = "Expense Description",
    expenseAmount = "Amount",
    profitDisclaimer = "Revenue reflects billed invoices/orders. Estimated profit deducts part purchase costs & logged expenses and is not total sales.",
  ),
  enterprise = AppEnterpriseStrings(
    settingsTitle = "Settings",
    shopProfile = "Shop Business Profile",
    shopName = "Shop Name *",
    shopAddress = "Address",
    shopPhone = "Phone",
    shopEmail = "Email",
    shopLogo = "Shop Logo",
    pickLogo = "Choose Logo Image",
    localizationAndCurrency = "Language, Currency & Theme",
    currencyLabel = "Currency",
    languageLabel = "Language",
    darkModeLabel = "Dark Theme",
    invoiceAndTaxPrefs = "Invoice, Tax & Operations",
    defaultTaxRate = "Default Tax Rate (%)",
    enableTaxByDefault = "Apply Tax to New Orders",
    invoicePrefix = "Invoice Prefix",
    orderPrefix = "Order Prefix",
    invoiceFooterNote = "Invoice Footer / Terms",
    defaultWarranty = "Default Warranty (Days)",
    techniciansList = "Technicians (comma separated)",
    backupAndExport = "Backup, Restore & Export",
    localBackupNotice = "Local database storage on one device is NOT a cloud backup. Export regular backups to protect your business records.",
    exportJsonBackup = "Export JSON Backup",
    importJsonBackup = "Restore JSON Backup",
    exportOrdersCsv = "Export Orders CSV",
    exportCustomersCsv = "Export Customers CSV",
    exportInventoryCsv = "Export Inventory CSV",
    aboutFixFlow = "About FixFlow & Documentation",
    thirdPartyLicenses = "Open-Source Libraries & Licenses",
    setupWizardTitle = "Welcome to FixFlow",
    setupWizardSubtitle = "Set up your repair shop details in seconds. Everything stays private and offline on your device.",
    getStarted = "Save & Start Workshop",
    skipSetup = "Skip for Now",

    activeOperator = "Active Operator",
    switchOperator = "Switch Operator",
    workshopOwner = "Workshop Owner",
    staffAndRoles = "Staff, Roles & Access Control",
    addStaffMember = "Add Staff Member",
    editStaffMember = "Edit Staff Member",
    staffFullName = "Staff Name *",
    staffRole = "Assigned Role",
    staffSpecialties = "Specialties (optional)",
    staffActive = "Active Account",
    noStaffYet = "No additional staff members added. Workshop Owner mode is active.",
    auditLogsTitle = "Security & Operations Audit Log",
    noAuditLogsYet = "No audit events recorded yet.",
    filterAllSeverities = "All",
    rbacDeniedNotice = "Permission restricted for the active role",
    issueRefund = "Issue Refund",
    refundAmount = "Refund Amount",
    refundReason = "Refund Reason *",
    refundHistory = "Refunds Issued",
    refundIssuedSuccess = "Refund recorded and order balance updated",
    suppliersTitle = "Suppliers Directory",
    addSupplier = "Add Supplier",
    editSupplier = "Edit Supplier",
    supplierContact = "Contact Person",
    supplierLeadTimeDays = "Lead Time (Days)",
    noSuppliersYet = "No suppliers registered yet.",
    deleteSupplierConfirm = "Delete this supplier from your directory?",
    profitMarginsRestricted = "Profit margin breakdown is restricted to Owner / Manager roles.",

    cloudSyncTitle = "Cloud Sync & Google Account",
    cloudSyncSubtitle = "Sign in with Google to sync customers, orders, inventory, and digital passports to your private Firebase workspace.",
    signInWithGoogle = "Sign in with Google",
    signOutGoogle = "Sign Out",
    syncWorkshopNow = "Sync Workshop to Cloud",
    syncingToCloud = "Syncing records to Firebase...",
    cloudSyncSuccess = "Cloud sync completed successfully",
    cloudNotSignedInNotice = "Offline Room database continues to work normally. Sign in with Google to enable private cloud backup & passport sync.",
    aiDiagnosticsButton = "AI Repair Diagnostics",
    aiDiagnosticsTitle = "AI Repair Diagnostics & Draft",
    aiDiagnosticsRunning = "Analyzing symptom with FixFlow Axiom & ORA evidence...",
    aiRootCausesLabel = "Probable Root Causes",
    aiChecksLabel = "Recommended Bench Checks",
    aiSuggestedPartsLabel = "Suggested Part Keywords",
    aiCustomerDraftLabel = "Customer Update Draft",
    aiCopyDraftButton = "Share / Send Draft",
    aiSafetyWarningLabel = "Technician Safety Note",
    aiRetryButton = "Re-run Diagnostics",
    digitalPassportButton = "Digital Repair Passport",
    digitalPassportTitle = "Digital Repair Passport",
    passportCodeLabel = "Passport Verification Code",
    passportVerifiedLabel = "FixFlow Verified Repair Record",
    passportShareText = "Share Passport",
    passportExportPdf = "Export Passport PDF",
    passportSaveCloud = "Save to Cloud",
    passportSavedCloudSuccess = "Digital Repair Passport saved to Firebase",
    chooseLanguage25 = "All 25 Languages",
    searchLanguageHint = "Search 25 languages...",
    switchGoogleAccount = "Switch Account",
    googleSignInCancelled = "Google Sign-In was cancelled",
    googleNoAccountsTitle = "No Google Accounts Found",
    googleNoAccountsBody = "No Google account is signed in on this device yet. Add a Google account in device settings or continue offline.",
    addGoogleAccountDevice = "Add Google Account",
    continueOffline = "Continue Offline",
    googleAccountOptionalLabel = "Google Account (Cloud Sync)",

    save = "Save",
    cancel = "Cancel",
    delete = "Delete",
    edit = "Edit",
    confirm = "Confirm",
    close = "Close",
    requiredFieldError = "This field is required",
    invalidNumberError = "Enter a valid non-negative number",
    duplicateSkuError = "A part with this SKU already exists",
    errorGeneric = "Operation could not be completed",
  ),
)

val ArabicStrings = AppStrings(
  core = AppCoreStrings(
    appName = "FixFlow",
    navDashboard = "الرئيسية",
    navOrders = "الطلبات",
    navCustomers = "العملاء",
    navInventory = "المخزون",
    navReports = "التقارير",
    navSettings = "الإعدادات",
    newRepairOrder = "طلب صيانة جديد",
    globalSearchHint = "ابحث في الطلبات، العملاء، القطع، الفواتير...",
    noSearchResults = "لا توجد نتائج مطابقة",
    demoBadge = "تجريبي",
    demoBannerTitle = "بيانات العرض التجريبية مفعّلة",
    demoBannerActionClear = "مسح التجريبي",
    loadDemoData = "تحميل بيانات تجريبية",
    clearDemoData = "حذف البيانات التجريبية فقط",

    dashboardSubtitle = "إحصائيات الورشة وحالة الصيانة المباشرة",
    totalOrders = "إجمالي الطلبات",
    receivedToday = "مستلم اليوم",
    inProgress = "قيد الصيانة",
    readyForPickup = "جاهز للتسليم",
    completedOrders = "المكتملة",
    outstandingBalances = "أرصدة مستحقة",
    monthRevenue = "إيرادات الشهر",
    recentOrders = "أحدث طلبات الصيانة",
    statusSummary = "ملخص حالات الصيانة",
    lowStockAlerts = "تنبيهات نقص المخزون",
    overdueAlerts = "طلبات متأخرة",
    warrantyExpiringSoon = "ضمانات نشطة",
    quickActions = "إجراءات سريعة",
    addCustomer = "إضافة عميل",
    addPart = "إضافة قطعة",
    viewReports = "عرض التقارير",
    emptyDashboardTitle = "ورشتك جاهزة للعمل",
    emptyDashboardBody = "اضبط بيانات المحل أو أنشئ أول طلب صيانة أو حمّل البيانات التجريبية لاستكشاف التطبيق.",

    statusReceived = "تم الاستلام",
    statusDiagnosing = "قيد الفحص",
    statusWaitingForParts = "بانتظار قطع غيار",
    statusInProgress = "قيد الصيانة",
    statusReadyForPickup = "جاهز للاستلام",
    statusDelivered = "تم التسليم",
    statusCancelled = "ملغي",

    customersTitle = "العملاء",
    searchCustomersHint = "ابحث بالاسم أو رقم الهاتف...",
    emptyCustomersTitle = "لا يوجد عملاء بعد",
    emptyCustomersBody = "أضف العملاء لمتابعة الأجهزة وسجل الصيانة والأرصدة المستحقة.",
    customerFullName = "الاسم الكامل *",
    customerPhone = "رقم الهاتف *",
    customerEmail = "البريد الإلكتروني (اختياري)",
    customerAddress = "العنوان (اختياري)",
    customerNotes = "ملاحظات",
    customerRepairHistory = "سجل الصيانة",
    editCustomer = "تعديل بيانات العميل",
    deleteCustomer = "حذف العميل",
    deleteCustomerConfirm = "هل تريد حذف هذا العميل؟ ستظل طلبات الصيانة السابقة محفوظة.",
    customerTotalSpent = "إجمالي الفواتير",
    customerBalanceDue = "المبلغ المتبقي",
  ),
  workflow = AppWorkflowStrings(
    ordersTitle = "طلبات الصيانة",
    searchOrdersHint = "ابحث برقم الطلب، العميل، الجهاز، IMEI...",
    allStatuses = "الكل",
    emptyOrdersTitle = "لا توجد طلبات صيانة",
    emptyOrdersBody = "اضغط على طلب صيانة جديد لاستلام جهاز وإصدار إيصال استلام.",
    orderNumber = "رقم الطلب",
    selectCustomer = "العميل *",
    deviceCategory = "فئة الجهاز",
    manufacturer = "الشركة المصنعة *",
    model = "طراز الجهاز *",
    serialOrImei = "الرقم التسلسلي / IMEI (اختياري)",
    reportedProblem = "العطل المبلغ عنه *",
    diagnosticNotes = "ملاحظات الفحص الفني",
    conditionAtIntake = "حالة الجهاز عند الاستلام",
    intakeChecklist = "قائمة فحص الاستلام",
    devicePhotos = "صور الجهاز",
    addPhoto = "إضافة صورة",
    technician = "الفني المسؤول",
    warrantyDays = "مدة الضمان (أيام)",
    estimatedCost = "التكلفة التقديرية",
    laborCost = "تكلفة الصيانة (المصنعية)",
    partsCost = "تكلفة قطع الغيار",
    discount = "الخصم",
    tax = "الضريبة",
    totalAmount = "الإجمالي النهائي",
    amountPaid = "المبلغ المدفوع",
    remainingBalance = "المتبقي",
    dateReceived = "تاريخ الاستلام",
    expectedCompletion = "موعد التسليم المتوقع",
    actualDelivery = "تاريخ التسليم الفعلي",
    statusHistory = "سجل الحالات",
    changeStatus = "تحديث الحالة",
    statusChangeNote = "ملاحظة التحديث (اختياري)",
    printIntakeReceipt = "طباعة إيصال الاستلام",
    shareIntakeReceipt = "مشاركة إيصال PDF",
    notifyCustomerTemplate = "رسالة للعميل",
    partsUsed = "قطع الغيار المستخدمة",
    addSparePart = "إضافة قطعة من المخزون",
    editOrder = "تعديل الطلب",
    deleteOrder = "حذف الطلب",
    deleteOrderConfirm = "هل تريد حذف طلب الصيانة والمدفوعات والفواتير المرتبطة به نهائياً؟",

    quotationAndInvoice = "عرض السعر والفاتورة",
    createQuotation = "إنشاء عرض سعر",
    createInvoice = "إنشاء فاتورة",
    convertToInvoice = "تحويل إلى فاتورة نهائية",
    invoiceNumber = "رقم المستند",
    quotationTitle = "عرض سعر",
    invoiceTitle = "فاتورة ضريبية / صيانة",
    paymentStatusUnpaid = "غير مدفوعة",
    paymentStatusPartial = "مدفوعة جزئياً",
    paymentStatusPaid = "مدفوعة بالكامل",
    recordPayment = "تسجيل دفعة",
    paymentAmount = "مبلغ الدفعة",
    paymentMethod = "طريقة الدفع",
    paymentReference = "مرجع / ملاحظة",
    paymentHistory = "سجل المدفوعات",
    exportPdf = "حفظ PDF",
    printDocument = "طباعة",
    sharePdf = "مشاركة PDF",
    methodCash = "نقداً",
    methodBankTransfer = "تحويل بنكي",
    methodMobileWallet = "محفظة إلكترونية",
    methodCardRef = "مرجع جهاز الدفع",
    methodOther = "أخرى",

    inventoryTitle = "المخزون",
    searchInventoryHint = "ابحث باسم القطعة، SKU، الفئة...",
    lowStockOnly = "نقص المخزون",
    emptyInventoryTitle = "لا توجد قطع غيار",
    emptyInventoryBody = "أضف قطع الغيار لمتابعة الكميات والتكلفة والخصم التلقائي عند استخدامها.",
    partName = "اسم القطعة *",
    category = "الفئة",
    sku = "رمز الصنف SKU *",
    quantityAvailable = "الكمية المتوفرة",
    minStockThreshold = "حد التنبيه الأدنى",
    purchaseCost = "تكلفة الشراء",
    sellingPrice = "سعر البيع",
    supplierName = "المورد (اختياري)",
    adjustStock = "تعديل المخزون",
    adjustmentDelta = "التغيير في الكمية (+/-)",
    adjustmentReason = "سبب التعديل",
    movementHistory = "سجل حركة المخزون",
    insufficientStockTitle = "الكمية غير كافية",
    insufficientStockBody = "الكمية المطلوبة تتجاوز المتاح بالمخزون. هل تريد السماح بالرصيد السالب؟",
    authorizeNegativeStock = "تأكيد التجاوز",
    deletePart = "حذف القطعة",
    deletePartConfirm = "هل تريد حذف هذه القطعة من المخزون؟",

    reportsTitle = "التقارير المالية",
    dateRange7Days = "7 أيام",
    dateRange30Days = "30 يوماً",
    dateRangeMonth = "هذا الشهر",
    dateRangeAll = "الكل",
    billedRevenue = "الإيرادات المفوترة",
    paymentsReceived = "المدفوعات المستلمة",
    estimatedGrossProfit = "إجمالي الربح التقديري",
    shopExpenses = "مصاريف المحل",
    netOperatingEstimate = "صافي التشغيل التقديري",
    inventoryCostValue = "قيمة المخزون (بالتكلفة)",
    inventoryRetailValue = "قيمة المخزون (بالبيع)",
    completedRepairsCount = "الإصلاحات المكتملة",
    revenueByMonth = "الإيرادات الشهرية مقابل التحصيل",
    repairCategoriesBreakdown = "الصيانة حسب الفئة",
    addExpense = "تسجيل مصروف",
    expenseTitle = "وصف المصروف",
    expenseAmount = "المبلغ",
    profitDisclaimer = "الإيرادات تمثل قيمة الفواتير والطلبات، بينما يخصم الربح التقديري تكلفة القطع والمصاريف المسجلة.",
  ),
  enterprise = AppEnterpriseStrings(
    settingsTitle = "الإعدادات",
    shopProfile = "بيانات الورشة / المحل",
    shopName = "اسم المحل *",
    shopAddress = "العنوان",
    shopPhone = "الهاتف",
    shopEmail = "البريد الإلكتروني",
    shopLogo = "شعار المحل",
    pickLogo = "اختيار صورة الشعار",
    localizationAndCurrency = "اللغة والعملة والمظهر",
    currencyLabel = "العملة",
    languageLabel = "اللغة",
    darkModeLabel = "الوضع الداكن",
    invoiceAndTaxPrefs = "تفضيلات الفواتير والضرائب",
    defaultTaxRate = "نسبة الضريبة الافتراضية (%)",
    enableTaxByDefault = "تطبيق الضريبة على الطلبات الجديدة",
    invoicePrefix = "بادئة الفواتير",
    orderPrefix = "بادئة الطلبات",
    invoiceFooterNote = "تذييل الفاتورة والشروط",
    defaultWarranty = "الضمان الافتراضي (أيام)",
    techniciansList = "قائمة الفنيين (مفصولة بفاصلة)",
    backupAndExport = "النسخ الاحتياطي والتصدير",
    localBackupNotice = "التخزين المحلي على جهاز واحد ليس نسخة سحابية. يرجى تصدير نسخ احتياطية بانتظام لحماية بياناتك.",
    exportJsonBackup = "تصدير نسخة احتياطية JSON",
    importJsonBackup = "استعادة نسخة احتياطية JSON",
    exportOrdersCsv = "تصدير الطلبات CSV",
    exportCustomersCsv = "تصدير العملاء CSV",
    exportInventoryCsv = "تصدير المخزون CSV",
    aboutFixFlow = "حول FixFlow والدليل",
    thirdPartyLicenses = "المكتبات والتراخيص",
    setupWizardTitle = "مرحباً بك في FixFlow",
    setupWizardSubtitle = "اضبط بيانات ورشتك في ثوانٍ. جميع بياناتك محفوظة بأمان وبدون اتصال على جهازك.",
    getStarted = "حفظ وبدء العمل",
    skipSetup = "تخطي الآن",

    activeOperator = "المشغّل النشط",
    switchOperator = "تبديل المشغّل",
    workshopOwner = "مالك الورشة",
    staffAndRoles = "الموظفون والصلاحيات (RBAC)",
    addStaffMember = "إضافة موظف",
    editStaffMember = "تعديل بيانات الموظف",
    staffFullName = "اسم الموظف *",
    staffRole = "الدور الوظيفي",
    staffSpecialties = "التخصصات (اختياري)",
    staffActive = "حساب نشط",
    noStaffYet = "لم يتم إضافة موظفين بعد. وضع مالك الورشة نشط.",
    auditLogsTitle = "سجل التدقيق الأمني والعمليات",
    noAuditLogsYet = "لا توجد أحداث مسجلة في سجل التدقيق بعد.",
    filterAllSeverities = "الكل",
    rbacDeniedNotice = "صلاحية غير متاحة للدور الوظيفي النشط",
    issueRefund = "إصدار استرداد مالي",
    refundAmount = "مبلغ الاسترداد",
    refundReason = "سبب الاسترداد *",
    refundHistory = "سجل الاستردادات",
    refundIssuedSuccess = "تم تسجيل الاسترداد وتحديث رصيد الطلب",
    suppliersTitle = "دليل الموردين",
    addSupplier = "إضافة مورد",
    editSupplier = "تعديل بيانات المورد",
    supplierContact = "مسؤول التواصل",
    supplierLeadTimeDays = "مدة التوريد (أيام)",
    noSuppliersYet = "لا يوجد موردون مسجلون بعد.",
    deleteSupplierConfirm = "هل تريد حذف هذا المورد من الدليل؟",
    profitMarginsRestricted = "تفاصيل هوامش الربح متاحة فقط لدور المالك أو المدير.",

    cloudSyncTitle = "المزامنة السحابية وحساب Google",
    cloudSyncSubtitle = "سجّل الدخول بحساب Google لمزامنة العملاء والطلبات والمخزون وجوازات الصيانة في مساحتك السحابية الخاصة على Firebase.",
    signInWithGoogle = "تسجيل الدخول عبر Google",
    signOutGoogle = "تسجيل الخروج",
    syncWorkshopNow = "مزامنة الورشة إلى السحابة",
    syncingToCloud = "جاري مزامنة السجلات إلى Firebase...",
    cloudSyncSuccess = "اكتملت المزامنة السحابية بنجاح",
    cloudNotSignedInNotice = "تعمل قاعدة بيانات Room المحلية بالكامل بدون إنترنت. سجّل الدخول بحساب Google لتفعيل النسخ السحابي ومزامنة الجوازات.",
    aiDiagnosticsButton = "تشخيص الصيانة بالذكاء",
    aiDiagnosticsTitle = "تشخيص الصيانة وصياغة رسالة العميل",
    aiDiagnosticsRunning = "جاري تحليل العطل عبر FixFlow Axiom وأدلة ORA...",
    aiRootCausesLabel = "الأسباب المحتملة للعطل",
    aiChecksLabel = "خطوات الفحص المقترحة",
    aiSuggestedPartsLabel = "قطع الغيار المحتملة",
    aiCustomerDraftLabel = "مسودة تحديث العميل",
    aiCopyDraftButton = "مشاركة / إرسال المسودة",
    aiSafetyWarningLabel = "تنبيه السلامة الفني",
    aiRetryButton = "إعادة التحليل",
    digitalPassportButton = "جواز الصيانة الرقمي",
    digitalPassportTitle = "جواز الصيانة الرقمي",
    passportCodeLabel = "رمز التحقق للجواز",
    passportVerifiedLabel = "سجل صيانة موثّق عبر FixFlow",
    passportShareText = "مشاركة الجواز",
    passportExportPdf = "تصدير PDF للجواز",
    passportSaveCloud = "حفظ في السحابة",
    passportSavedCloudSuccess = "تم حفظ جواز الصيانة الرقمي في Firebase",
    chooseLanguage25 = "جميع اللغات (25 لغة)",
    searchLanguageHint = "ابحث في 25 لغة...",
    switchGoogleAccount = "تبديل الحساب",
    googleSignInCancelled = "تم إلغاء اختيار حساب Google",
    googleNoAccountsTitle = "لا توجد حسابات Google على الجهاز",
    googleNoAccountsBody = "لم يتم العثور على حساب Google مسجّل على هذا الجهاز. يمكنك إضافة حساب Google من إعدادات الجهاز أو المتابعة بدون اتصال.",
    addGoogleAccountDevice = "إضافة حساب Google",
    continueOffline = "المتابعة بدون اتصال",
    googleAccountOptionalLabel = "حساب Google (المزامنة السحابية)",

    save = "حفظ",
    cancel = "إلغاء",
    delete = "حذف",
    edit = "تعديل",
    confirm = "تأكيد",
    close = "إغلاق",
    requiredFieldError = "هذا الحقل مطلوب",
    invalidNumberError = "أدخل رقماً صحيحاً غير سالب",
    duplicateSkuError = "يوجد صنف بنفس رمز SKU بالفعل",
    errorGeneric = "تعذر إكمال العملية",
  ),
)

val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }
