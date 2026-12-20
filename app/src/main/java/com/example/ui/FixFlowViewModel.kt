package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.OrderAiDiagnosticRepository
import com.example.ai.OrderAiState
import com.example.ai.VisionBenchAiState
import com.example.ai.VisionBenchDiagnosis
import com.example.assistant.AtlasAction
import com.example.assistant.AtlasActionExecutor
import com.example.assistant.AtlasAssistantRepository
import com.example.assistant.AtlasAssistantUiState
import com.example.assistant.AtlasIdentity
import com.example.assistant.AtlasMessage
import com.example.assistant.AtlasMessageRole
import com.example.knowledge.ExternalDatasetsRepository
import com.example.knowledge.ExternalDatasetsSnapshot
import com.example.knowledge.HardwareFaultCodesCatalog
import com.example.knowledge.KnowledgeBaseStats
import com.example.knowledge.KnowledgePricingFormatter
import com.example.knowledge.WorkshopIntelligenceRepository
import com.example.cloud.CloudAuthSnapshot
import com.example.cloud.CloudRepairPassportDoc
import com.example.cloud.CloudSyncReport
import com.example.cloud.CloudSyncRepository
import com.example.cloud.GoogleAuthUiState
import com.example.cloud.WorkshopAccountDoc
import com.example.cloud.attemptAutoSignIn
import com.example.cloud.onGoogleSignInClicked
import com.example.cloud.signOutGoogleAndFirebase
import com.example.cloud.switchGoogleAccountOnDevice
import com.example.i18n.LanguageRegistry
import com.example.i18n.SupportedLanguage
import com.example.data.local.AuditLogEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FixFlowDatabase
import com.example.data.local.InventoryItemEntity
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RefundEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.data.local.RepairStatusHistoryEntity
import com.example.data.local.ShopSettingsEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.SupplierEntity
import com.example.data.ora.OraKnowledgeRepository
import com.example.data.repository.FixFlowRepository
import com.example.data.repository.StockActionResult
import com.example.domain.DamagePin
import com.example.domain.DeviceCategory
import com.example.domain.DocumentType
import com.example.domain.LiabilityShieldRecord
import com.example.domain.PaymentMethod
import com.example.domain.RepairStatus
import com.example.passport.RepairPassport
import com.example.security.AuditAction
import com.example.security.FixFlowPermission
import com.example.security.StaffRole
import com.example.security.TenantSession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class DashboardMetrics(
  val totalOrders: Int = 0,
  val receivedToday: Int = 0,
  val inProgress: Int = 0,
  val readyForPickup: Int = 0,
  val completed: Int = 0,
  val outstandingBalanceCents: Long = 0L,
  val currentMonthRevenueCents: Long = 0L,
  val lowStockCount: Int = 0,
  val overdueCount: Int = 0,
  val activeWarrantiesCount: Int = 0,
)

data class FixFlowUiState(
  val isLoading: Boolean = true,
  val settings: ShopSettingsEntity = ShopSettingsEntity(),
  val customers: List<CustomerEntity> = emptyList(),
  val orders: List<RepairOrderEntity> = emptyList(),
  val statusHistory: List<RepairStatusHistoryEntity> = emptyList(),
  val partUsages: List<RepairPartUsageEntity> = emptyList(),
  val invoices: List<InvoiceEntity> = emptyList(),
  val payments: List<PaymentEntity> = emptyList(),
  val refunds: List<RefundEntity> = emptyList(),
  val inventoryItems: List<InventoryItemEntity> = emptyList(),
  val inventoryMovements: List<InventoryMovementEntity> = emptyList(),
  val expenses: List<ExpenseEntity> = emptyList(),
  val auditLogs: List<AuditLogEntity> = emptyList(),
  val staffMembers: List<StaffMemberEntity> = emptyList(),
  val suppliers: List<SupplierEntity> = emptyList(),
  val activeSession: TenantSession = TenantSession(),
  val metrics: DashboardMetrics = DashboardMetrics(),
  val hasDemoData: Boolean = false,
)

private data class CoreCollections(
  val settings: ShopSettingsEntity,
  val customers: List<CustomerEntity>,
  val orders: List<RepairOrderEntity>,
  val history: List<RepairStatusHistoryEntity>,
  val usages: List<RepairPartUsageEntity>,
)

private data class SecondaryCollections(
  val invoices: List<InvoiceEntity>,
  val payments: List<PaymentEntity>,
  val inventory: List<InventoryItemEntity>,
  val movements: List<InventoryMovementEntity>,
  val expenses: List<ExpenseEntity>,
)

private data class Phase2Collections(
  val refunds: List<RefundEntity>,
  val auditLogs: List<AuditLogEntity>,
  val staffMembers: List<StaffMemberEntity>,
  val suppliers: List<SupplierEntity>,
  val activeSession: TenantSession,
)

sealed interface CloudSyncUiState {
  data object Idle : CloudSyncUiState
  data object Syncing : CloudSyncUiState
  data class Success(val report: CloudSyncReport, val syncedAtMillis: Long) : CloudSyncUiState
  data class Error(val message: String) : CloudSyncUiState
}

class FixFlowViewModel(application: Application) : AndroidViewModel(application) {
  private val db = FixFlowDatabase.getInstance(application)
  val repository = FixFlowRepository(db, application.applicationContext)
  val cloudRepository = CloudSyncRepository(application.applicationContext)
  private val orderAiRepository = OrderAiDiagnosticRepository()
  val faultCodesCatalog = HardwareFaultCodesCatalog(application.applicationContext)
  val intelligenceRepository = WorkshopIntelligenceRepository(application.applicationContext)
  val externalDatasetsRepository = ExternalDatasetsRepository(application.applicationContext)
  private val atlasRepository = AtlasAssistantRepository(
    faultCodesCatalog = faultCodesCatalog,
    intelligenceRepository = intelligenceRepository,
    externalDatasets = externalDatasetsRepository,
  )
  private val atlasExecutor = AtlasActionExecutor(repository, faultCodesCatalog)
  private val oraRepository = OraKnowledgeRepository(application.applicationContext)

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage

  private val _cloudSyncUiState = MutableStateFlow<CloudSyncUiState>(CloudSyncUiState.Idle)
  val cloudSyncUiState: StateFlow<CloudSyncUiState> = _cloudSyncUiState

  private val _orderAiState = MutableStateFlow<OrderAiState>(OrderAiState.Idle)
  val orderAiState: StateFlow<OrderAiState> = _orderAiState

  private val _visionBenchState = MutableStateFlow<VisionBenchAiState>(VisionBenchAiState.Idle)
  val visionBenchState: StateFlow<VisionBenchAiState> = _visionBenchState

  private val _knowledgeStats = MutableStateFlow(KnowledgeBaseStats())
  val knowledgeStats: StateFlow<KnowledgeBaseStats> = _knowledgeStats

  private val _externalDatasetsSnapshot = MutableStateFlow(ExternalDatasetsSnapshot())
  val externalDatasetsSnapshot: StateFlow<ExternalDatasetsSnapshot> = _externalDatasetsSnapshot

  private val _pendingOrderPrefill = MutableStateFlow<VisionOrderPrefill?>(null)
  val pendingOrderPrefill: StateFlow<VisionOrderPrefill?> = _pendingOrderPrefill

  private val _isSavingPassportCloud = MutableStateFlow(false)
  val isSavingPassportCloud: StateFlow<Boolean> = _isSavingPassportCloud

  private val _googleAuthUiState = MutableStateFlow<GoogleAuthUiState>(GoogleAuthUiState.Idle)
  val googleAuthUiState: StateFlow<GoogleAuthUiState> = _googleAuthUiState

  private val _atlasState = MutableStateFlow(AtlasAssistantUiState())
  val atlasState: StateFlow<AtlasAssistantUiState> = _atlasState

  val authSnapshot: StateFlow<CloudAuthSnapshot> = cloudRepository.authStateFlow()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudAuthSnapshot())

  @OptIn(ExperimentalCoroutinesApi::class)
  val cloudAccountState: StateFlow<WorkshopAccountDoc?> = authSnapshot
    .flatMapLatest { snap ->
      val user = snap.user
      if (user != null) cloudRepository.observeWorkshopAccount(user.uid) else flowOf(null)
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  @OptIn(ExperimentalCoroutinesApi::class)
  val cloudPassportsState: StateFlow<List<CloudRepairPassportDoc>> = authSnapshot
    .flatMapLatest { snap ->
      val user = snap.user
      if (user != null) cloudRepository.observeCloudPassports(user.uid) else flowOf(emptyList())
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  init {
    viewModelScope.launch {
      repository.ensureDefaultSettings()
      runCatching { intelligenceRepository.ensureLoaded() }
        .onSuccess { _knowledgeStats.value = it }
      runCatching { faultCodesCatalog.ensureLoaded() }
      runCatching { externalDatasetsRepository.ensureLoaded() }
        .onSuccess { _externalDatasetsSnapshot.value = it }
    }
  }

  private val coreFlow = combine(
    repository.settingsFlow,
    repository.customersFlow,
    repository.ordersFlow,
    repository.statusHistoryFlow,
    repository.partUsagesFlow,
  ) { settings, customers, orders, history, usages ->
    CoreCollections(settings, customers, orders, history, usages)
  }

  private val secondaryFlow = combine(
    repository.invoicesFlow,
    repository.paymentsFlow,
    repository.inventoryFlow,
    repository.inventoryMovementsFlow,
    repository.expensesFlow,
  ) { invoices, payments, inventory, movements, expenses ->
    SecondaryCollections(invoices, payments, inventory, movements, expenses)
  }

  private val phase2Flow = combine(
    repository.refundsFlow,
    repository.auditLogsFlow,
    repository.staffMembersFlow,
    repository.suppliersFlow,
    repository.tenantContext.sessionFlow,
  ) { refunds, auditLogs, staffMembers, suppliers, activeSession ->
    Phase2Collections(refunds, auditLogs, staffMembers, suppliers, activeSession)
  }

  val uiState: StateFlow<FixFlowUiState> = combine(coreFlow, secondaryFlow, phase2Flow) { core, sec, p2 ->
    val metrics = computeMetrics(core.orders, sec.inventory)
    val hasDemo = core.customers.any { it.isDemo } ||
      core.orders.any { it.isDemo } ||
      sec.inventory.any { it.isDemo } ||
      sec.expenses.any { it.isDemo }
    FixFlowUiState(
      isLoading = false,
      settings = core.settings,
      customers = core.customers,
      orders = core.orders,
      statusHistory = core.history,
      partUsages = core.usages,
      invoices = sec.invoices,
      payments = sec.payments,
      refunds = p2.refunds,
      inventoryItems = sec.inventory,
      inventoryMovements = sec.movements,
      expenses = sec.expenses,
      auditLogs = p2.auditLogs,
      staffMembers = p2.staffMembers,
      suppliers = p2.suppliers,
      activeSession = p2.activeSession,
      metrics = metrics,
      hasDemoData = hasDemo,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = FixFlowUiState(),
  )

  private fun computeMetrics(
    orders: List<RepairOrderEntity>,
    inventory: List<InventoryItemEntity>,
  ): DashboardMetrics {
    val now = System.currentTimeMillis()
    val startOfDay = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val startOfMonth = Calendar.getInstance().apply {
      set(Calendar.DAY_OF_MONTH, 1)
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val nonCancelled = orders.filter { it.status != RepairStatus.CANCELLED }
    val dayMs = 86_400_000L

    return DashboardMetrics(
      totalOrders = orders.size,
      receivedToday = orders.count { it.dateReceived >= startOfDay },
      inProgress = orders.count { it.status.isActiveWorkshopJob },
      readyForPickup = orders.count { it.status == RepairStatus.READY_FOR_PICKUP },
      completed = orders.count { it.status == RepairStatus.DELIVERED },
      outstandingBalanceCents = nonCancelled.sumOf { it.remainingBalanceCents },
      currentMonthRevenueCents = nonCancelled
        .filter { it.dateReceived >= startOfMonth }
        .sumOf { it.totalAmountCents },
      lowStockCount = inventory.count { it.quantityAvailable <= it.minStockThreshold },
      overdueCount = orders.count {
        !it.status.isTerminal &&
          it.status != RepairStatus.READY_FOR_PICKUP &&
          it.expectedCompletionDate != null &&
          it.expectedCompletionDate < now
      },
      activeWarrantiesCount = orders.count { order ->
        order.status == RepairStatus.DELIVERED &&
          order.warrantyDays > 0 &&
          order.actualDeliveryDate != null &&
          (order.actualDeliveryDate + order.warrantyDays * dayMs) >= now
      },
    )
  }

  fun showMessage(msg: String) {
    _snackbarMessage.value = msg
  }

  fun clearMessage() {
    _snackbarMessage.value = null
  }

  fun saveSettings(settings: ShopSettingsEntity, message: String? = null) {
    viewModelScope.launch {
      runCatching { repository.saveSettings(settings) }
        .onSuccess { message?.let { showMessage(it) } }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun toggleLanguage(languageCode: String) {
    val safeCode = SupportedLanguage.fromCode(languageCode).code
    viewModelScope.launch {
      runCatching {
        val current = repository.ensureDefaultSettings()
        repository.saveSettings(current.copy(languageCode = safeCode))
      }.onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun toggleDarkMode(enabled: Boolean) {
    viewModelScope.launch {
      runCatching {
        val current = repository.ensureDefaultSettings()
        repository.saveSettings(current.copy(darkModeEnabled = enabled))
      }.onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun updateShopLogo(uri: Uri, onDone: (String?) -> Unit = {}) {
    viewModelScope.launch {
      runCatching {
        val path = repository.copyUriToInternalFile(uri, "shop", "logo")
        if (path != null) {
          val current = repository.ensureDefaultSettings()
          repository.saveSettings(current.copy(logoUri = path))
        }
        path
      }.onSuccess(onDone).onFailure {
        showMessage(it.message ?: "Action denied")
        onDone(null)
      }
    }
  }

  fun saveCustomer(
    existingId: String?,
    fullName: String,
    phoneNumber: String,
    email: String,
    address: String,
    notes: String,
    onSuccess: (CustomerEntity) -> Unit = {},
    onError: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.saveCustomer(existingId, fullName, phoneNumber, email, address, notes)
        .onSuccess(onSuccess)
        .onFailure { onError(it.message ?: "Error saving customer") }
    }
  }

  fun deleteCustomer(customerId: String) {
    viewModelScope.launch {
      runCatching { repository.deleteCustomer(customerId) }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun createOrder(
    customerId: String,
    deviceCategory: String,
    deviceManufacturer: String,
    deviceModel: String,
    serialOrImei: String,
    reportedProblem: String,
    diagnosticNotes: String,
    conditionAtIntake: String,
    intakeChecklistJson: String,
    photoUrisJson: String,
    technicianName: String,
    warrantyDays: Int,
    estimatedCostCents: Long,
    laborCostCents: Long,
    discountCents: Long,
    taxRatePercent: Double,
    expectedCompletionDate: Long?,
    onSuccess: (RepairOrderEntity) -> Unit,
    onError: (String) -> Unit,
  ) {
    viewModelScope.launch {
      repository.createRepairOrder(
        customerId = customerId,
        deviceCategory = deviceCategory,
        deviceManufacturer = deviceManufacturer,
        deviceModel = deviceModel,
        serialOrImei = serialOrImei,
        reportedProblem = reportedProblem,
        diagnosticNotes = diagnosticNotes,
        conditionAtIntake = conditionAtIntake,
        intakeChecklistJson = intakeChecklistJson,
        photoUrisJson = photoUrisJson,
        technicianName = technicianName,
        warrantyDays = warrantyDays,
        estimatedCostCents = estimatedCostCents,
        laborCostCents = laborCostCents,
        discountCents = discountCents,
        taxRatePercent = taxRatePercent,
        expectedCompletionDate = expectedCompletionDate,
      ).onSuccess(onSuccess).onFailure { onError(it.message ?: "Failed to create order") }
    }
  }

  fun updateOrder(
    orderId: String,
    deviceCategory: String,
    deviceManufacturer: String,
    deviceModel: String,
    serialOrImei: String,
    reportedProblem: String,
    diagnosticNotes: String,
    conditionAtIntake: String,
    intakeChecklistJson: String,
    photoUrisJson: String,
    technicianName: String,
    warrantyDays: Int,
    estimatedCostCents: Long,
    laborCostCents: Long,
    discountCents: Long,
    taxRatePercent: Double,
    expectedCompletionDate: Long?,
    onSuccess: (RepairOrderEntity) -> Unit,
    onError: (String) -> Unit,
  ) {
    viewModelScope.launch {
      repository.updateRepairOrder(
        orderId = orderId,
        deviceCategory = deviceCategory,
        deviceManufacturer = deviceManufacturer,
        deviceModel = deviceModel,
        serialOrImei = serialOrImei,
        reportedProblem = reportedProblem,
        diagnosticNotes = diagnosticNotes,
        conditionAtIntake = conditionAtIntake,
        intakeChecklistJson = intakeChecklistJson,
        photoUrisJson = photoUrisJson,
        technicianName = technicianName,
        warrantyDays = warrantyDays,
        estimatedCostCents = estimatedCostCents,
        laborCostCents = laborCostCents,
        discountCents = discountCents,
        taxRatePercent = taxRatePercent,
        expectedCompletionDate = expectedCompletionDate,
      ).onSuccess(onSuccess).onFailure { onError(it.message ?: "Failed to update order") }
    }
  }

  fun updateOrderStatus(orderId: String, status: RepairStatus, note: String) {
    viewModelScope.launch {
      runCatching { repository.updateOrderStatus(orderId, status, note) }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun updateOrderLiabilityShield(
    orderId: String,
    shield: LiabilityShieldRecord,
    successMessage: String? = null,
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.updateOrderLiabilityShield(orderId, shield)
        .onSuccess {
          if (!successMessage.isNullOrBlank()) showMessage(successMessage)
          onDone()
        }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun updateOrderDamagePins(
    orderId: String,
    pins: List<DamagePin>,
  ) {
    viewModelScope.launch {
      repository.updateOrderDamagePins(orderId, pins)
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun deleteOrder(orderId: String, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      runCatching { repository.deleteOrder(orderId) }
        .onSuccess { onDone() }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  suspend fun copyOrderPhoto(uri: Uri): String? =
    repository.copyUriToInternalFile(uri, "order_photos", "device")

  fun addPartToOrder(
    orderId: String,
    partId: String,
    quantity: Int,
    allowNegativeOverride: Boolean = false,
    onResult: (StockActionResult) -> Unit,
  ) {
    viewModelScope.launch {
      val res = repository.addPartToOrder(orderId, partId, quantity, allowNegativeOverride)
      onResult(res)
    }
  }

  fun removePartFromOrder(usageId: String) {
    viewModelScope.launch {
      runCatching { repository.removePartFromOrder(usageId) }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun generateDocument(
    orderId: String,
    documentType: DocumentType,
    notes: String = "",
    onSuccess: (InvoiceEntity) -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.generateOrUpgradeDocument(orderId, documentType, notes)
        .onSuccess(onSuccess)
        .onFailure { showMessage(it.message ?: "Failed to generate document") }
    }
  }

  fun recordPayment(
    orderId: String,
    amountCents: Long,
    method: PaymentMethod,
    referenceNote: String,
    onSuccess: () -> Unit = {},
    onError: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.recordPayment(orderId, amountCents, method, referenceNote)
        .onSuccess { onSuccess() }
        .onFailure { onError(it.message ?: "Payment failed") }
    }
  }

  fun issueRefund(
    orderId: String,
    amountCents: Long,
    method: PaymentMethod,
    reason: String,
    onSuccess: () -> Unit = {},
    onError: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.issueRefund(orderId, amountCents, method, reason)
        .onSuccess { onSuccess() }
        .onFailure { onError(it.message ?: "Refund failed") }
    }
  }

  fun saveInventoryItem(
    existingId: String?,
    partName: String,
    category: String,
    sku: String,
    quantityAvailable: Int,
    minStockThreshold: Int,
    purchaseCostCents: Long,
    sellingPriceCents: Long,
    supplierName: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    viewModelScope.launch {
      repository.saveInventoryItem(
        existingId,
        partName,
        category,
        sku,
        quantityAvailable,
        minStockThreshold,
        purchaseCostCents,
        sellingPriceCents,
        supplierName,
      ).onSuccess { onSuccess() }.onFailure { onError(it.message ?: "Error saving part") }
    }
  }

  fun adjustInventoryStock(
    partId: String,
    delta: Int,
    note: String,
    allowNegativeOverride: Boolean = false,
    onResult: (StockActionResult) -> Unit,
  ) {
    viewModelScope.launch {
      val res = repository.adjustInventoryStock(partId, delta, note, allowNegativeOverride)
      onResult(res)
    }
  }

  fun deleteInventoryItem(partId: String) {
    viewModelScope.launch {
      runCatching { repository.deleteInventoryItem(partId) }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun saveSupplier(
    existingId: String?,
    name: String,
    contactPerson: String,
    phoneNumber: String,
    email: String,
    address: String,
    leadTimeDays: Int,
    notes: String,
    onSuccess: () -> Unit = {},
    onError: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.saveSupplier(
        existingId = existingId,
        name = name,
        contactPerson = contactPerson,
        phoneNumber = phoneNumber,
        email = email,
        address = address,
        leadTimeDays = leadTimeDays,
        notes = notes,
      ).onSuccess { onSuccess() }.onFailure { onError(it.message ?: "Error saving supplier") }
    }
  }

  fun deleteSupplier(supplierId: String) {
    viewModelScope.launch {
      runCatching { repository.deleteSupplier(supplierId) }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun saveStaffMember(
    existingId: String?,
    fullName: String,
    role: StaffRole,
    phoneNumber: String,
    specialties: String,
    isActive: Boolean = true,
    onSuccess: () -> Unit = {},
    onError: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.saveStaffMember(
        existingId = existingId,
        fullName = fullName,
        role = role,
        phoneNumber = phoneNumber,
        specialties = specialties,
        isActive = isActive,
      ).onSuccess { onSuccess() }.onFailure { onError(it.message ?: "Error saving staff") }
    }
  }

  fun deleteStaffMember(staffId: String) {
    viewModelScope.launch {
      runCatching { repository.deleteStaffMember(staffId) }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun switchActiveOperator(staffId: String?, message: String? = null) {
    viewModelScope.launch {
      repository.switchActiveOperator(staffId)
        .onSuccess { message?.let { showMessage(it) } }
        .onFailure { showMessage(it.message ?: "Unable to switch operator") }
    }
  }

  fun addExpense(title: String, category: String, amountCents: Long, note: String, onSuccess: () -> Unit) {
    viewModelScope.launch {
      repository.addExpense(title, category, amountCents, note)
        .onSuccess { onSuccess() }
        .onFailure { showMessage(it.message ?: "Invalid expense") }
    }
  }

  fun deleteExpense(id: String) {
    viewModelScope.launch {
      runCatching { repository.deleteExpense(id) }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun loadDemoData(message: String) {
    viewModelScope.launch {
      runCatching { repository.loadSampleDemoData() }
        .onSuccess { showMessage(message) }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun clearDemoData(message: String) {
    viewModelScope.launch {
      runCatching { repository.clearDemoDataOnly() }
        .onSuccess { showMessage(message) }
        .onFailure { showMessage(it.message ?: "Action denied") }
    }
  }

  fun restoreBackup(rawJson: String, successMsg: String, failPrefix: String) {
    viewModelScope.launch {
      repository.restoreBackupJson(rawJson)
        .onSuccess { showMessage(successMsg) }
        .onFailure { showMessage("$failPrefix: ${it.message ?: "Invalid file"}") }
    }
  }

  fun attemptAutoSignIn(context: Context) {
    viewModelScope.launch {
      val user = attemptAutoSignIn(context, cloudRepository.auth)
      if (user != null) {
        _googleAuthUiState.value = GoogleAuthUiState.SignedIn(
          uid = user.uid,
          displayName = user.displayName.orEmpty(),
          email = user.email.orEmpty(),
        )
      }
    }
  }

  fun dismissGoogleAuthNotice() {
    val currentUser = authSnapshot.value.user
    _googleAuthUiState.value = if (currentUser != null) {
      GoogleAuthUiState.SignedIn(
        uid = currentUser.uid,
        displayName = currentUser.displayName.orEmpty(),
        email = currentUser.email.orEmpty(),
      )
    } else {
      GoogleAuthUiState.Idle
    }
  }

  fun signInWithGoogle(context: Context, onErrorPrefix: String = "Sign-In failed") {
    val strings = LanguageRegistry.stringsFor(uiState.value.settings.languageCode)
    viewModelScope.launch {
      val authGate = repository.authorizeAction(FixFlowPermission.MANAGE_CLOUD_SYNC, "CloudAuth")
      authGate.onFailure {
        val msg = it.message ?: "Permission restricted"
        _googleAuthUiState.value = GoogleAuthUiState.Error(msg)
        showMessage(msg)
        return@launch
      }
      _googleAuthUiState.value = GoogleAuthUiState.SelectingAccount
      onGoogleSignInClicked(
        context = context,
        auth = cloudRepository.auth,
        onSuccess = { user ->
          _googleAuthUiState.value = GoogleAuthUiState.SignedIn(
            uid = user.uid,
            displayName = user.displayName.orEmpty(),
            email = user.email.orEmpty(),
          )
          showMessage(user.email ?: user.displayName ?: "Signed in")
        },
        onCancelled = {
          _googleAuthUiState.value = GoogleAuthUiState.Cancelled
          showMessage(strings.googleSignInCancelled)
        },
        onNoAccounts = {
          _googleAuthUiState.value = GoogleAuthUiState.NoAccountsOnDevice
        },
        onError = { err ->
          _googleAuthUiState.value = GoogleAuthUiState.Error(err)
          showMessage("$onErrorPrefix: $err")
        },
      )
    }
  }

  fun switchGoogleAccount(context: Context, onErrorPrefix: String = "Switch account failed") {
    val strings = LanguageRegistry.stringsFor(uiState.value.settings.languageCode)
    viewModelScope.launch {
      val authGate = repository.authorizeAction(FixFlowPermission.MANAGE_CLOUD_SYNC, "CloudAuth")
      authGate.onFailure {
        val msg = it.message ?: "Permission restricted"
        _googleAuthUiState.value = GoogleAuthUiState.Error(msg)
        showMessage(msg)
        return@launch
      }
      _googleAuthUiState.value = GoogleAuthUiState.SelectingAccount
      switchGoogleAccountOnDevice(
        context = context,
        auth = cloudRepository.auth,
        onSuccess = { user ->
          _googleAuthUiState.value = GoogleAuthUiState.SignedIn(
            uid = user.uid,
            displayName = user.displayName.orEmpty(),
            email = user.email.orEmpty(),
          )
          showMessage(user.email ?: user.displayName ?: "Signed in")
        },
        onCancelled = {
          _googleAuthUiState.value = GoogleAuthUiState.Cancelled
          showMessage(strings.googleSignInCancelled)
        },
        onNoAccounts = {
          _googleAuthUiState.value = GoogleAuthUiState.NoAccountsOnDevice
        },
        onError = { err ->
          _googleAuthUiState.value = GoogleAuthUiState.Error(err)
          showMessage("$onErrorPrefix: $err")
        },
      )
    }
  }

  fun signOutGoogle(context: Context, doneMsg: String) {
    viewModelScope.launch {
      signOutGoogleAndFirebase(context, cloudRepository.auth)
      _cloudSyncUiState.value = CloudSyncUiState.Idle
      _googleAuthUiState.value = GoogleAuthUiState.Idle
      showMessage(doneMsg)
    }
  }

  fun syncWorkshopToCloud(successMsg: String) {
    if (_cloudSyncUiState.value is CloudSyncUiState.Syncing) return
    viewModelScope.launch {
      val sessionRes = repository.authorizeAction(FixFlowPermission.MANAGE_CLOUD_SYNC, "CloudSync")
      val session = sessionRes.getOrElse {
        _cloudSyncUiState.value = CloudSyncUiState.Error(it.message ?: "Permission restricted")
        showMessage(it.message ?: "Permission restricted")
        return@launch
      }
      _cloudSyncUiState.value = CloudSyncUiState.Syncing
      val snapshot = uiState.value
      cloudRepository.syncWorkshopToCloud(
        settings = snapshot.settings,
        customers = snapshot.customers,
        orders = snapshot.orders,
        partUsages = snapshot.partUsages,
        inventoryItems = snapshot.inventoryItems,
      ).onSuccess { report ->
        _cloudSyncUiState.value = CloudSyncUiState.Success(report, System.currentTimeMillis())
        repository.recordExternalAudit(
          session = session,
          action = AuditAction.CLOUD_SYNC_COMPLETED,
          targetType = "CloudSync",
          targetId = cloudRepository.auth?.currentUser?.uid ?: "",
          summary = "Synced ${report.syncedOrders} orders, ${report.syncedCustomers} customers, ${report.syncedParts} parts, ${report.syncedPassports} passports",
        )
        showMessage(successMsg)
      }.onFailure { err ->
        val msg = err.message ?: "Cloud sync failed"
        _cloudSyncUiState.value = CloudSyncUiState.Error(msg)
        showMessage(msg)
      }
    }
  }

  fun savePassportToCloud(passport: RepairPassport, successMsg: String) {
    if (_isSavingPassportCloud.value) return
    viewModelScope.launch {
      val session = repository.authorizeAction(FixFlowPermission.MANAGE_CLOUD_SYNC, "RepairPassport", passport.orderId)
        .getOrElse {
          showMessage(it.message ?: "Permission restricted")
          return@launch
        }
      _isSavingPassportCloud.value = true
      cloudRepository.publishRepairPassport(passport)
        .onSuccess {
          repository.recordExternalAudit(
            session = session,
            action = AuditAction.PASSPORT_GENERATED,
            targetType = "RepairPassport",
            targetId = passport.passportCode,
            summary = "Saved Repair Passport ${passport.passportCode} (${passport.orderNumber}) to Firestore",
          )
          showMessage(successMsg)
        }
        .onFailure { err ->
          showMessage(err.message ?: "Cloud passport save failed")
        }
      _isSavingPassportCloud.value = false
    }
  }

  fun logPassportGenerated(orderId: String, passportCode: String) {
    viewModelScope.launch {
      val session = repository.tenantContext.current()
      repository.recordExternalAudit(
        session = session,
        action = AuditAction.PASSPORT_GENERATED,
        targetType = "RepairPassport",
        targetId = passportCode,
        summary = "Generated Digital Repair Passport $passportCode for order $orderId",
      )
    }
  }

  fun runOrderAiDiagnostics(orderId: String) {
    viewModelScope.launch {
      val session = repository.authorizeAction(FixFlowPermission.USE_AI_DIAGNOSTICS, "RepairOrder", orderId)
        .getOrElse {
          val msg = it.message ?: "AI diagnostics restricted for this role"
          _orderAiState.value = OrderAiState.Error(orderId, msg)
          showMessage(msg)
          return@launch
        }
      val snapshot = uiState.value
      val order = snapshot.orders.firstOrNull { it.id == orderId }
      if (order == null) {
        _orderAiState.value = OrderAiState.Error(orderId, "Order not found")
        return@launch
      }
      val isArabic = snapshot.settings.languageCode == "ar"
      val usages = snapshot.partUsages.filter { it.orderId == orderId }
      _orderAiState.value = OrderAiState.Loading(orderId)

      orderAiRepository.diagnoseOrder(
        order = order,
        partUsages = usages,
        oraRepository = oraRepository,
        knowledgeRepository = intelligenceRepository,
        shopName = snapshot.settings.shopName,
        isArabic = isArabic,
        languageCode = snapshot.settings.languageCode,
      ).onSuccess { (diagnosis, evidence) ->
        _orderAiState.value = OrderAiState.Success(orderId, diagnosis, evidence)
        repository.recordExternalAudit(
          session = session,
          action = AuditAction.AI_DIAGNOSTIC_RUN,
          targetType = "RepairOrder",
          targetId = order.orderNumber,
          summary = "AI diagnostics (${diagnosis.modelUsed}) completed for ${order.orderNumber}",
        )
      }.onFailure { err ->
        _orderAiState.value = OrderAiState.Error(
          orderId = orderId,
          message = err.localizedMessage ?: err.message ?: "Diagnostic assistant unavailable",
        )
      }
    }
  }

  fun clearOrderAiState() {
    _orderAiState.value = OrderAiState.Idle
  }

  fun runVisionBenchDiagnosis(
    context: Context,
    imageUri: Uri?,
    categoryHint: String,
    brandHint: String,
    modelHint: String,
    symptomHint: String,
  ) {
    viewModelScope.launch {
      val session = repository.authorizeAction(FixFlowPermission.USE_AI_DIAGNOSTICS, "VisionBench")
        .getOrElse {
          val msg = it.message ?: "AI diagnostics restricted for this role"
          _visionBenchState.value = VisionBenchAiState.Error(msg)
          showMessage(msg)
          return@launch
        }
      val snapshot = uiState.value
      _visionBenchState.value = VisionBenchAiState.Loading

      orderAiRepository.diagnoseDeviceWithVision(
        context = context,
        imageUri = imageUri,
        categoryHint = categoryHint,
        brandHint = brandHint,
        modelHint = modelHint,
        symptomHint = symptomHint,
        knowledgeRepository = intelligenceRepository,
        oraRepository = oraRepository,
        shopName = snapshot.settings.shopName,
        languageCode = snapshot.settings.languageCode,
      ).onSuccess { result ->
        _visionBenchState.value = result
        repository.recordExternalAudit(
          session = session,
          action = AuditAction.AI_DIAGNOSTIC_RUN,
          targetType = "VisionBench",
          targetId = result.diagnosis.detectedModel.ifBlank { result.diagnosis.detectedCategory },
          summary = "AI Vision (${result.diagnosis.modelUsed}, photo=${result.analyzedPhotoAttached}) for ${result.diagnosis.detectedBrand} ${result.diagnosis.detectedModel}".trim(),
        )
      }.onFailure { err ->
        _visionBenchState.value = VisionBenchAiState.Error(
          message = err.localizedMessage ?: err.message ?: "Diagnostic assistant unavailable",
        )
      }
    }
  }

  fun clearVisionBenchState() {
    _visionBenchState.value = VisionBenchAiState.Idle
  }

  fun prepareOrderPrefillFromVision(
    diagnosis: VisionBenchDiagnosis,
    imageUri: Uri?,
    onReady: () -> Unit,
  ) {
    viewModelScope.launch {
      val copiedPath = imageUri?.let { copyOrderPhoto(it) }
      val fxMap = _knowledgeStats.value.fxRatesFromUsd
      val targetCurrency = uiState.value.settings.currencyCode
      val avgUsd = if (diagnosis.estimatedQuoteMaxUsd > 0) {
        (diagnosis.estimatedQuoteMinUsd + diagnosis.estimatedQuoteMaxUsd) / 2
      } else 0
      val convertedMajor = KnowledgePricingFormatter.convertUsd(avgUsd, targetCurrency, fxMap)
      val estCents = convertedMajor * 100L
      val mappedCat = when (diagnosis.detectedCategory.lowercase()) {
        "laptop" -> DeviceCategory.LAPTOP.name
        "tv" -> DeviceCategory.ELECTRONICS.name
        "mower" -> DeviceCategory.APPLIANCE.name
        "smartphone" -> DeviceCategory.PHONE.name
        else -> DeviceCategory.OTHER.name
      }
      val problemSummary = (diagnosis.visualFindings + diagnosis.probableRootCauses)
        .take(3)
        .joinToString("; ")
      val notesSummary = buildString {
        if (diagnosis.recommendedChecks.isNotEmpty()) {
          appendLine(diagnosis.recommendedChecks.joinToString("\n• ", prefix = "• "))
        }
        if (diagnosis.repairabilityNote.isNotBlank()) {
          appendLine(diagnosis.repairabilityNote)
        }
      }.trim()

      _pendingOrderPrefill.value = VisionOrderPrefill(
        deviceCategory = mappedCat,
        manufacturer = diagnosis.detectedBrand,
        model = diagnosis.detectedModel,
        reportedProblem = problemSummary,
        diagnosticNotes = notesSummary,
        estimatedCostCents = estCents,
        copiedPhotoPath = copiedPath,
      )
      onReady()
    }
  }

  fun clearPendingOrderPrefill() {
    _pendingOrderPrefill.value = null
  }

  fun openAtlasAssistant() {
    val isArabic = uiState.value.settings.languageCode == "ar"
    val current = _atlasState.value
    val seeded = if (current.messages.isEmpty()) listOf(AtlasIdentity.greetingEntry(isArabic)) else current.messages
    _atlasState.value = current.copy(isOpen = true, messages = seeded)
  }

  fun closeAtlasAssistant() {
    _atlasState.value = _atlasState.value.copy(isOpen = false)
  }

  fun toggleAtlasWebSearch() {
    _atlasState.value = _atlasState.value.copy(webSearchEnabled = !_atlasState.value.webSearchEnabled)
  }

  fun attachAtlasPhoto(uriString: String?) {
    _atlasState.value = _atlasState.value.copy(
      pendingPhotoUris = uriString?.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList(),
    )
  }

  fun addAtlasPhotos(uriStrings: List<String>) {
    val merged = (_atlasState.value.pendingPhotoUris + uriStrings)
      .filter { it.isNotBlank() }
      .distinct()
      .take(3)
    _atlasState.value = _atlasState.value.copy(pendingPhotoUris = merged)
  }

  fun removeAtlasPhotoAt(index: Int) {
    val next = _atlasState.value.pendingPhotoUris.filterIndexed { i, _ -> i != index }
    _atlasState.value = _atlasState.value.copy(pendingPhotoUris = next)
  }

  fun clearAtlasConversation() {
    val isArabic = uiState.value.settings.languageCode == "ar"
    _atlasState.value = _atlasState.value.copy(
      isThinking = false,
      pendingPhotoUris = emptyList(),
      messages = listOf(AtlasIdentity.greetingEntry(isArabic)),
    )
  }

  fun sendAtlasMessage(
    context: Context,
    rawText: String,
    onExecuteNavigation: (AtlasAction) -> Unit,
  ) {
    val text = rawText.trim()
    val pendingUris = _atlasState.value.pendingPhotoUris
    if (text.isBlank() && pendingUris.isEmpty()) return
    val snapshot = uiState.value
    val isArabic = snapshot.settings.languageCode == "ar"
    val webEnabled = _atlasState.value.webSearchEnabled
    val userDisplay = text.ifBlank {
      if (isArabic) "افحص هذه الصور (${pendingUris.size}) واكتشف العطل ونسبة الإصلاح" else "Inspect these ${pendingUris.size} photo(s) and diagnose the fault"
    }
    val userMsg = AtlasMessage(
      id = "atlas-u-${System.nanoTime()}",
      role = AtlasMessageRole.USER,
      text = userDisplay,
      attachedPhotoUri = pendingUris.firstOrNull(),
      attachedPhotoUris = pendingUris,
    )
    val streamMsgId = "atlas-a-${System.nanoTime()}"
    val historyBefore = _atlasState.value.messages
    _atlasState.value = _atlasState.value.copy(
      isThinking = true,
      pendingPhotoUris = emptyList(),
      messages = historyBefore + userMsg,
    )

    viewModelScope.launch {
      val parsedUris = pendingUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
      val plan = atlasRepository.planActionStreaming(
        context = context.applicationContext,
        userMessage = text,
        photoUris = parsedUris,
        webSearchEnabled = webEnabled,
        state = snapshot,
        recentHistory = historyBefore,
        isArabic = isArabic,
        onPartialReply = { partialText ->
          val currentMsgs = _atlasState.value.messages
          val existingIdx = currentMsgs.indexOfFirst { it.id == streamMsgId }
          val updatedList = if (existingIdx >= 0) {
            currentMsgs.toMutableList().apply {
              this[existingIdx] = this[existingIdx].copy(text = partialText, isStreaming = true)
            }
          } else {
            currentMsgs + AtlasMessage(
              id = streamMsgId,
              role = AtlasMessageRole.ASSISTANT,
              text = partialText,
              isStreaming = true,
            )
          }
          _atlasState.value = _atlasState.value.copy(messages = updatedList)
        },
      )
      val outcome = atlasExecutor(
        plan = plan,
        snapshot = snapshot,
        isArabic = isArabic,
        onExecuteNavigation = onExecuteNavigation,
      )
      outcome.bannerMessage?.let(::showMessage)

      val finalAssistantMsg = AtlasMessage(
        id = streamMsgId,
        role = AtlasMessageRole.ASSISTANT,
        text = outcome.replyText,
        searchHits = outcome.searchHits,
        webSources = plan.webSources,
        repairEstimate = plan.repairEstimate,
        usedWebSearch = plan.usedWebSearch,
        isStreaming = false,
        executedActions = outcome.executedLabels,
        quickChips = plan.quickChips,
      )
      val latestMsgs = _atlasState.value.messages
      val existingIdx = latestMsgs.indexOfFirst { it.id == streamMsgId }
      val committedMsgs = if (existingIdx >= 0) {
        latestMsgs.toMutableList().apply { this[existingIdx] = finalAssistantMsg }
      } else {
        latestMsgs + finalAssistantMsg
      }
      _atlasState.value = _atlasState.value.copy(
        isThinking = false,
        messages = committedMsgs,
      )
    }
  }
}

data class VisionOrderPrefill(
  val deviceCategory: String = DeviceCategory.PHONE.name,
  val manufacturer: String = "",
  val model: String = "",
  val reportedProblem: String = "",
  val diagnosticNotes: String = "",
  val estimatedCostCents: Long = 0L,
  val copiedPhotoPath: String? = null,
)
