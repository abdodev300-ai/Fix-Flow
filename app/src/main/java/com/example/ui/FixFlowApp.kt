package com.example.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.assistant.AtlasAction
import com.example.cloud.GoogleAuthUiState
import com.example.cloud.GoogleNoAccountsDialog
import com.example.cloud.openAddGoogleAccountSettings
import com.example.domain.DocumentType
import com.example.domain.RepairStatus
import com.example.i18n.LanguageRegistry
import com.example.i18n.LocalAppStrings
import com.example.i18n.SupportedLanguage
import com.example.ui.components.AtlasAssistantSheet
import com.example.ui.components.AtlasFloatingLauncher
import com.example.ui.components.FixFlowLogo
import com.example.ui.navigation.FixFlowRoutes
import com.example.ui.screens.AiVisionBenchScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EngineeringConsoleScreen
import com.example.ui.screens.EnterpriseOperationsScreen
import com.example.ui.screens.HardwareDiagnosticBenchScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InvoicePreviewScreen
import com.example.ui.screens.OpenRepairScreen
import com.example.ui.screens.OrderDetailScreen
import com.example.ui.screens.OrderFormScreen
import com.example.ui.screens.OrderQuickFilter
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupWizardDialog
import com.example.ui.theme.FixFlowTheme

private data class TopNavItem(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

@Composable
fun FixFlowApp(viewModel: FixFlowViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
  val authSnapshot by viewModel.authSnapshot.collectAsStateWithLifecycle()
  val cloudAccount by viewModel.cloudAccountState.collectAsStateWithLifecycle()
  val cloudSyncState by viewModel.cloudSyncUiState.collectAsStateWithLifecycle()
  val orderAiState by viewModel.orderAiState.collectAsStateWithLifecycle()
  val visionBenchState by viewModel.visionBenchState.collectAsStateWithLifecycle()
  val knowledgeStats by viewModel.knowledgeStats.collectAsStateWithLifecycle()
  val externalDatasetsSnapshot by viewModel.externalDatasetsSnapshot.collectAsStateWithLifecycle()
  val pendingOrderPrefill by viewModel.pendingOrderPrefill.collectAsStateWithLifecycle()
  val isSavingPassportCloud by viewModel.isSavingPassportCloud.collectAsStateWithLifecycle()
  val googleAuthUiState by viewModel.googleAuthUiState.collectAsStateWithLifecycle()
  val atlasState by viewModel.atlasState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  val activeLanguage = SupportedLanguage.fromCode(state.settings.languageCode)
  val isArabic = activeLanguage == SupportedLanguage.AR
  val appStrings = LanguageRegistry.stringsFor(activeLanguage.code)
  val layoutDir = if (activeLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

  LaunchedEffect(Unit) {
    viewModel.attemptAutoSignIn(context)
  }

  LaunchedEffect(snackbarMsg) {
    val msg = snackbarMsg
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessage()
    }
  }

  CompositionLocalProvider(
    LocalAppStrings provides appStrings,
    LocalLayoutDirection provides layoutDir,
  ) {
    FixFlowTheme(darkTheme = state.settings.darkModeEnabled, isArabic = activeLanguage.isRtl) {
      val navController = rememberNavController()
      val backStackEntry by navController.currentBackStackEntryAsState()
      val currentRoute = backStackEntry?.destination?.route

      var ordersInitialStatus by remember { mutableStateOf<RepairStatus?>(null) }
      var ordersInitialQuickFilter by remember { mutableStateOf(OrderQuickFilter.NONE) }
      var inventoryInitialLowStock by remember { mutableStateOf(false) }
      var pendingOrderCustomerId by remember { mutableStateOf<String?>(null) }
      var pendingDocumentType by remember { mutableStateOf(DocumentType.INVOICE) }

      val topDestinations = listOf(
        TopNavItem(FixFlowRoutes.DASHBOARD, appStrings.navDashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
        TopNavItem(FixFlowRoutes.ORDERS, appStrings.navOrders, Icons.Filled.Build, Icons.Outlined.Build, "nav_orders"),
        TopNavItem(FixFlowRoutes.CUSTOMERS, appStrings.navCustomers, Icons.Filled.People, Icons.Outlined.People, "nav_customers"),
        TopNavItem(FixFlowRoutes.INVENTORY, appStrings.navInventory, Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_inventory"),
        TopNavItem(FixFlowRoutes.REPORTS, appStrings.navReports, Icons.Filled.Assessment, Icons.Outlined.Assessment, "nav_reports"),
        TopNavItem(FixFlowRoutes.SETTINGS, appStrings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
      )
      val topRoutesSet = topDestinations.map { it.route }.toSet()
      val showChrome = currentRoute in topRoutesSet

      fun navigateTop(route: String) {
        snackbarHostState.currentSnackbarData?.dismiss()
        navController.navigate(route) {
          popUpTo(FixFlowRoutes.DASHBOARD) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
      }

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
              Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(12.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              )
            }
          },
          bottomBar = {
            if (showChrome && !isWide) {
              Column {
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(
                  containerColor = MaterialTheme.colorScheme.surface,
                  tonalElevation = 0.dp,
                ) {
                  topDestinations.forEach { item ->
                    val selected = currentRoute == item.route
                    NavigationBarItem(
                      selected = selected,
                      onClick = {
                        if (item.route == FixFlowRoutes.ORDERS) {
                          ordersInitialStatus = null
                          ordersInitialQuickFilter = OrderQuickFilter.NONE
                        }
                        if (item.route == FixFlowRoutes.INVENTORY) inventoryInitialLowStock = false
                        navigateTop(item.route)
                      },
                      colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                      ),
                      icon = {
                        Icon(
                          if (selected) item.selectedIcon else item.unselectedIcon,
                          contentDescription = item.label,
                        )
                      },
                      label = {
                        Text(
                          text = item.label,
                          fontSize = 10.sp,
                          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                          maxLines = 1,
                          softWrap = false,
                          overflow = TextOverflow.Ellipsis,
                        )
                      },
                      modifier = Modifier.testTag(item.testTag),
                    )
                  }
                }
              }
            }
          },
        ) { innerPadding ->
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            if (showChrome && isWide) {
              NavigationRail(
                containerColor = MaterialTheme.colorScheme.surface,
                header = {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                  ) {
                    FixFlowLogo(size = 38.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                      text = appStrings.appName,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                },
              ) {
                topDestinations.forEach { item ->
                  val selected = currentRoute == item.route
                  NavigationRailItem(
                    selected = selected,
                    onClick = {
                      if (item.route == FixFlowRoutes.ORDERS) {
                        ordersInitialStatus = null
                        ordersInitialQuickFilter = OrderQuickFilter.NONE
                      }
                      if (item.route == FixFlowRoutes.INVENTORY) inventoryInitialLowStock = false
                      navigateTop(item.route)
                    },
                    colors = NavigationRailItemDefaults.colors(
                      selectedIconColor = MaterialTheme.colorScheme.secondary,
                      selectedTextColor = MaterialTheme.colorScheme.secondary,
                      indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                      unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                      unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = {
                      Icon(
                        if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label,
                      )
                    },
                    label = {
                      Text(
                        text = item.label,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    },
                    modifier = Modifier.testTag(item.testTag),
                  )
                }
              }
              VerticalDivider(
                modifier = Modifier.fillMaxHeight(),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
              )
            }

            Box(
              modifier = Modifier.weight(1f).fillMaxSize(),
              contentAlignment = Alignment.TopCenter,
            ) {
              NavHost(
                navController = navController,
                startDestination = FixFlowRoutes.DASHBOARD,
                enterTransition = { fadeIn(tween(180)) },
                exitTransition = { fadeOut(tween(140)) },
                modifier = Modifier.fillMaxSize().widthIn(max = 1120.dp),
              ) {
                composable(FixFlowRoutes.DASHBOARD) {
                  DashboardScreen(
                    state = state,
                    isWideLayout = isWide,
                    onNewOrder = {
                      pendingOrderCustomerId = null
                      navController.navigate(FixFlowRoutes.ORDER_CREATE)
                    },
                    onOpenOrder = { orderId -> navController.navigate(FixFlowRoutes.orderDetail(orderId)) },
                    onOpenCustomer = { custId -> navController.navigate(FixFlowRoutes.customerDetail(custId)) },
                    onNavigateOrders = { filterStatus, quickFilter ->
                      ordersInitialStatus = filterStatus
                      ordersInitialQuickFilter = quickFilter
                      navigateTop(FixFlowRoutes.ORDERS)
                    },
                    onNavigateCustomers = { navigateTop(FixFlowRoutes.CUSTOMERS) },
                    onNavigateInventory = { lowOnly ->
                      inventoryInitialLowStock = lowOnly
                      navigateTop(FixFlowRoutes.INVENTORY)
                    },
                    onNavigateReports = { navigateTop(FixFlowRoutes.REPORTS) },
                    onLoadDemo = {
                      viewModel.loadDemoData(appStrings.demoBannerTitle)
                    },
                    onClearDemo = {
                      viewModel.clearDemoData(appStrings.clearDemoData)
                    },
                    onOpenOraKnowledge = {
                      navController.navigate(FixFlowRoutes.oraKnowledge())
                    },
                    knowledgeStats = knowledgeStats,
                    onOpenAiVisionBench = { tab ->
                      navController.navigate(FixFlowRoutes.aiVisionBench(tab))
                    },
                    isSignedIn = authSnapshot.user != null,
                    signedInDisplayName = authSnapshot.user?.displayName.orEmpty(),
                    signedInEmail = authSnapshot.user?.email.orEmpty(),
                    googleAuthUiState = googleAuthUiState,
                    onSignInGoogle = { viewModel.signInWithGoogle(context) },
                    onSwitchGoogleAccount = { viewModel.switchGoogleAccount(context) },
                    onSignOutGoogle = { viewModel.signOutGoogle(context, appStrings.signOutGoogle) },
                    onSyncCloudNow = { viewModel.syncWorkshopToCloud(appStrings.cloudSyncSuccess) },
                    onToggleLanguage = { code -> viewModel.toggleLanguage(code) },
                    onOpenAtlasAssistant = { viewModel.openAtlasAssistant() },
                    onOpenEnterpriseOps = { navController.navigate(FixFlowRoutes.ENTERPRISE_OPS) },
                  )
                }

                composable(FixFlowRoutes.ORDERS) {
                  OrdersScreen(
                    state = state,
                    isWideLayout = isWide,
                    initialStatusFilter = ordersInitialStatus,
                    initialQuickFilter = ordersInitialQuickFilter,
                    onNewOrder = {
                      pendingOrderCustomerId = null
                      navController.navigate(FixFlowRoutes.ORDER_CREATE)
                    },
                    onOpenOrder = { orderId -> navController.navigate(FixFlowRoutes.orderDetail(orderId)) },
                    onAdvanceStatus = { orderId, nextStatus ->
                      viewModel.updateOrderStatus(orderId, nextStatus, "")
                    },
                  )
                }

                composable(FixFlowRoutes.CUSTOMERS) {
                  CustomersScreen(
                    state = state,
                    onOpenCustomerDetail = { custId -> navController.navigate(FixFlowRoutes.customerDetail(custId)) },
                    onSaveCustomer = { existingId, name, phone, email, address, notes, onDone ->
                      viewModel.saveCustomer(
                        existingId = existingId,
                        fullName = name,
                        phoneNumber = phone,
                        email = email,
                        address = address,
                        notes = notes,
                        onSuccess = { onDone() },
                        onError = { viewModel.showMessage(it) },
                      )
                    },
                    onDeleteCustomer = { viewModel.deleteCustomer(it) },
                  )
                }

                composable(FixFlowRoutes.INVENTORY) {
                  InventoryScreen(
                    state = state,
                    initialLowStockOnly = inventoryInitialLowStock,
                    onSaveItem = { existingId, name, cat, sku, qty, minTh, cost, price, supplier, onSuccess, onError ->
                      viewModel.saveInventoryItem(
                        existingId, name, cat, sku, qty, minTh, cost, price, supplier, onSuccess, onError,
                      )
                    },
                    onAdjustStock = { partId, delta, note, override, onResult ->
                      viewModel.adjustInventoryStock(partId, delta, note, override, onResult)
                    },
                    onDeleteItem = { viewModel.deleteInventoryItem(it) },
                    onSaveSupplier = { existingId, name, contact, phone, email, address, leadDays, notes, onSuccess, onError ->
                      viewModel.saveSupplier(
                        existingId, name, contact, phone, email, address, leadDays, notes, onSuccess, onError,
                      )
                    },
                    onDeleteSupplier = { viewModel.deleteSupplier(it) },
                  )
                }

                composable(FixFlowRoutes.REPORTS) {
                  ReportsScreen(
                    state = state,
                    isWideLayout = isWide,
                    onAddExpense = { title, cat, amountCents, note, onDone ->
                      viewModel.addExpense(title, cat, amountCents, note, onDone)
                    },
                    onDeleteExpense = { viewModel.deleteExpense(it) },
                  )
                }

                composable(FixFlowRoutes.SETTINGS) {
                  SettingsScreen(
                    state = state,
                    onSaveSettings = { updated, msg -> viewModel.saveSettings(updated, msg) },
                    onPickLogo = { uri ->
                      viewModel.updateShopLogo(uri) { copied ->
                        if (copied == null) viewModel.showMessage(appStrings.errorGeneric)
                      }
                    },
                    onToggleLanguage = { code -> viewModel.toggleLanguage(code) },
                    onToggleDarkMode = { dark -> viewModel.toggleDarkMode(dark) },
                    onLoadDemoData = { viewModel.loadDemoData(appStrings.demoBannerTitle) },
                    onClearDemoData = { viewModel.clearDemoData(appStrings.clearDemoData) },
                    onExportBackupJson = { viewModel.repository.exportBackupJson() },
                    onRestoreBackupJson = { raw ->
                      viewModel.restoreBackup(raw, appStrings.importJsonBackup, appStrings.errorGeneric)
                    },
                    onExportOrdersCsv = { viewModel.repository.exportOrdersCsv() },
                    onExportCustomersCsv = { viewModel.repository.exportCustomersCsv() },
                    onExportInventoryCsv = { viewModel.repository.exportInventoryCsv() },
                    onShowMessage = { viewModel.showMessage(it) },
                    onSwitchOperator = { staffId -> viewModel.switchActiveOperator(staffId) },
                    onSaveStaffMember = { existingId, name, role, phone, specialties, active, onSuccess, onError ->
                      viewModel.saveStaffMember(
                        existingId, name, role, phone, specialties, active, onSuccess, onError,
                      )
                    },
                    onDeleteStaffMember = { viewModel.deleteStaffMember(it) },
                    isSignedIn = authSnapshot.user != null,
                    signedInUserId = authSnapshot.user?.uid,
                    signedInDisplayName = authSnapshot.user?.displayName.orEmpty(),
                    signedInEmail = authSnapshot.user?.email.orEmpty(),
                    cloudAccount = cloudAccount,
                    cloudSyncState = cloudSyncState,
                    googleAuthUiState = googleAuthUiState,
                    onSignInGoogle = { viewModel.signInWithGoogle(context) },
                    onSwitchGoogleAccount = { viewModel.switchGoogleAccount(context) },
                    onSignOutGoogle = { viewModel.signOutGoogle(context, appStrings.signOutGoogle) },
                    onSyncCloudNow = { viewModel.syncWorkshopToCloud(appStrings.cloudSyncSuccess) },
                    onOpenEngineeringConsole = { navController.navigate(FixFlowRoutes.ENGINEERING_CONSOLE) },
                    onOpenHardwareBench = { navController.navigate(FixFlowRoutes.HARDWARE_DIAG_BENCH) },
                  )
                }

                composable(FixFlowRoutes.ORDER_CREATE) {
                  OrderFormScreen(
                    existingOrderId = null,
                    preselectedCustomerId = pendingOrderCustomerId,
                    visionPrefill = pendingOrderPrefill,
                    state = state,
                    onBack = {
                      viewModel.clearPendingOrderPrefill()
                      navController.popBackStack()
                    },
                    onCopyPhoto = { uri -> viewModel.copyOrderPhoto(uri) },
                    onQuickAddCustomer = { name, phone, email, address, notes, onCreated ->
                      viewModel.saveCustomer(
                        existingId = null,
                        fullName = name,
                        phoneNumber = phone,
                        email = email,
                        address = address,
                        notes = notes,
                        onSuccess = { onCreated(it.id) },
                        onError = { viewModel.showMessage(it) },
                      )
                    },
                    onCreateOrder = { cId, cat, mfg, mdl, imei, prob, diag, cond, chk, photos, tech, war, est, lab, disc, tax, exp, _ ->
                      viewModel.createOrder(
                        cId, cat, mfg, mdl, imei, prob, diag, cond, chk, photos, tech, war, est, lab, disc, tax, exp,
                        onSuccess = { created ->
                          viewModel.clearPendingOrderPrefill()
                          navController.navigate(FixFlowRoutes.orderDetail(created.id)) {
                            popUpTo(FixFlowRoutes.ORDER_CREATE) { inclusive = true }
                          }
                        },
                        onError = { viewModel.showMessage(it) },
                      )
                    },
                    onUpdateOrder = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                  )
                }

                composable(
                  route = FixFlowRoutes.ORDER_EDIT,
                  arguments = listOf(navArgument("orderId") { type = NavType.StringType }),
                ) { entry ->
                  val orderId = entry.arguments?.getString("orderId") ?: ""
                  OrderFormScreen(
                    existingOrderId = orderId,
                    preselectedCustomerId = null,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onCopyPhoto = { uri -> viewModel.copyOrderPhoto(uri) },
                    onQuickAddCustomer = { _, _, _, _, _, _ -> },
                    onCreateOrder = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onUpdateOrder = { id, cat, mfg, mdl, imei, prob, diag, cond, chk, photos, tech, war, est, lab, disc, tax, exp, _ ->
                      viewModel.updateOrder(
                        id, cat, mfg, mdl, imei, prob, diag, cond, chk, photos, tech, war, est, lab, disc, tax, exp,
                        onSuccess = { navController.popBackStack() },
                        onError = { viewModel.showMessage(it) },
                      )
                    },
                  )
                }

                composable(
                  route = FixFlowRoutes.ORDER_DETAIL,
                  arguments = listOf(navArgument("orderId") { type = NavType.StringType }),
                ) { entry ->
                  val orderId = entry.arguments?.getString("orderId") ?: ""
                  OrderDetailScreen(
                    orderId = orderId,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onEditOrder = { id -> navController.navigate(FixFlowRoutes.orderEdit(id)) },
                    onDeleteOrder = { id -> viewModel.deleteOrder(id) },
                    onUpdateStatus = { id, st, note -> viewModel.updateOrderStatus(id, st, note) },
                    onAddPartToOrder = { id, partId, qty, override, resCb ->
                      viewModel.addPartToOrder(id, partId, qty, override, resCb)
                    },
                    onRemovePartFromOrder = { usageId -> viewModel.removePartFromOrder(usageId) },
                    onRecordPayment = { id, amt, method, ref, onDone ->
                      viewModel.recordPayment(
                        id, amt, method, ref,
                        onSuccess = onDone,
                        onError = { viewModel.showMessage(it) },
                      )
                    },
                    onIssueRefund = { id, amt, method, reason, onDone ->
                      viewModel.issueRefund(
                        id, amt, method, reason,
                        onSuccess = {
                          onDone()
                          viewModel.showMessage(appStrings.refundIssuedSuccess)
                        },
                        onError = { viewModel.showMessage(it) },
                      )
                    },
                    onOpenDocumentPreview = { id, docType ->
                      pendingDocumentType = docType
                      navController.navigate(FixFlowRoutes.invoicePreview(id))
                    },
                    onShowMessage = { viewModel.showMessage(it) },
                    onOpenOraInsights = { cat, brand, prob ->
                      navController.navigate(FixFlowRoutes.oraKnowledge(cat, brand, prob))
                    },
                    orderAiState = orderAiState,
                    isSignedIn = authSnapshot.user != null,
                    isSavingPassportCloud = isSavingPassportCloud,
                    onRunAiDiagnostics = { id -> viewModel.runOrderAiDiagnostics(id) },
                    onClearAiDiagnostics = { viewModel.clearOrderAiState() },
                    onSavePassportToCloud = { passport ->
                      viewModel.savePassportToCloud(passport, appStrings.passportSavedCloudSuccess)
                    },
                    onPassportOpened = { id, code -> viewModel.logPassportGenerated(id, code) },
                    onUpdateLiabilityShield = { id, shield -> viewModel.updateOrderLiabilityShield(id, shield) },
                    onUpdateDamagePins = { id, pins -> viewModel.updateOrderDamagePins(id, pins) },
                    intelligenceRepository = viewModel.intelligenceRepository,
                  )
                }

                composable(
                  route = FixFlowRoutes.CUSTOMER_DETAIL,
                  arguments = listOf(navArgument("customerId") { type = NavType.StringType }),
                ) { entry ->
                  val customerId = entry.arguments?.getString("customerId") ?: ""
                  CustomerDetailScreen(
                    customerId = customerId,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onOpenOrder = { orderId -> navController.navigate(FixFlowRoutes.orderDetail(orderId)) },
                    onCreateOrderForCustomer = { cId ->
                      pendingOrderCustomerId = cId
                      navController.navigate(FixFlowRoutes.ORDER_CREATE)
                    },
                    onSaveCustomer = { existingId, name, phone, email, address, notes, onDone ->
                      viewModel.saveCustomer(
                        existingId, name, phone, email, address, notes,
                        onSuccess = { onDone() },
                        onError = { viewModel.showMessage(it) },
                      )
                    },
                    onDeleteCustomer = { viewModel.deleteCustomer(it) },
                  )
                }

                composable(
                  route = FixFlowRoutes.INVOICE_PREVIEW,
                  arguments = listOf(navArgument("orderId") { type = NavType.StringType }),
                ) { entry ->
                  val orderId = entry.arguments?.getString("orderId") ?: ""
                  InvoicePreviewScreen(
                    orderId = orderId,
                    requestedType = pendingDocumentType,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onEnsureDocument = { id, type -> viewModel.generateDocument(id, type) },
                    onShowMessage = { viewModel.showMessage(it) },
                    isSignedIn = authSnapshot.user != null,
                    isSavingPassportCloud = isSavingPassportCloud,
                    onSavePassportToCloud = { passport ->
                      viewModel.savePassportToCloud(passport, appStrings.passportSavedCloudSuccess)
                    },
                    onPassportOpened = { id, code -> viewModel.logPassportGenerated(id, code) },
                  )
                }

                composable(
                  route = FixFlowRoutes.ORA_KNOWLEDGE,
                  arguments = listOf(
                    navArgument("category") { type = NavType.StringType; defaultValue = "" },
                    navArgument("brand") { type = NavType.StringType; defaultValue = "" },
                    navArgument("problem") { type = NavType.StringType; defaultValue = "" },
                  ),
                ) { entry ->
                  val oraVm: OraKnowledgeViewModel = viewModel()
                  val cat = entry.arguments?.getString("category") ?: ""
                  val brand = entry.arguments?.getString("brand") ?: ""
                  val prob = entry.arguments?.getString("problem") ?: ""
                  OpenRepairScreen(
                    viewModel = oraVm,
                    isArabic = isArabic,
                    initialCategory = cat,
                    initialBrand = brand,
                    initialProblem = prob,
                    onBack = { navController.popBackStack() },
                  )
                }

                composable(
                  route = FixFlowRoutes.AI_VISION_BENCH,
                  arguments = listOf(
                    navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
                  ),
                ) { entry ->
                  val tab = entry.arguments?.getInt("tab") ?: 0
                  AiVisionBenchScreen(
                    initialTab = tab,
                    languageCode = state.settings.languageCode,
                    currencyCode = state.settings.currencyCode,
                    stats = knowledgeStats,
                    visionState = visionBenchState,
                    intelligenceRepo = viewModel.intelligenceRepository,
                    onBack = { navController.popBackStack() },
                    onRunVisionAi = { uri, cat, brand, model, sym ->
                      viewModel.runVisionBenchDiagnosis(context, uri, cat, brand, model, sym)
                    },
                    onClearVisionState = { viewModel.clearVisionBenchState() },
                    onCreateOrderFromDiagnosis = { diag, uri ->
                      viewModel.prepareOrderPrefillFromVision(diag, uri) {
                        pendingOrderCustomerId = null
                        navController.navigate(FixFlowRoutes.ORDER_CREATE)
                      }
                    },
                    onShowMessage = { viewModel.showMessage(it) },
                  )
                }

                composable(FixFlowRoutes.ENGINEERING_CONSOLE) {
                  EngineeringConsoleScreen(
                    state = state,
                    isArabic = isArabic,
                    onBack = { navController.popBackStack() },
                    onOpenHardwareBench = { navController.navigate(FixFlowRoutes.HARDWARE_DIAG_BENCH) },
                    onExportLedgerCsv = { csv ->
                      runCatching {
                        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                          type = "text/csv"
                          putExtra(android.content.Intent.EXTRA_SUBJECT, "FixFlow Double-Entry Journal CSV")
                          putExtra(android.content.Intent.EXTRA_TEXT, csv)
                        }
                        context.startActivity(
                          android.content.Intent.createChooser(
                            sendIntent,
                            if (isArabic) "تصدير القيود المحاسبية" else "Export Ledger CSV",
                          ),
                        )
                      }.onFailure { viewModel.showMessage(it.message ?: appStrings.errorGeneric) }
                    },
                  )
                }

                composable(FixFlowRoutes.HARDWARE_DIAG_BENCH) {
                  HardwareDiagnosticBenchScreen(
                    isArabic = isArabic,
                    onBack = { navController.popBackStack() },
                  )
                }

                composable(FixFlowRoutes.ENTERPRISE_OPS) {
                  EnterpriseOperationsScreen(
                    state = state,
                    datasetsSnapshot = externalDatasetsSnapshot,
                    externalDatasetsRepository = viewModel.externalDatasetsRepository,
                    fxRatesFromUsd = knowledgeStats.fxRatesFromUsd,
                    isArabic = isArabic,
                    onBack = { navController.popBackStack() },
                    onOpenOrder = { orderId -> navController.navigate(FixFlowRoutes.orderDetail(orderId)) },
                    onExportSlaCsv = { csv ->
                      runCatching {
                        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                          type = "text/csv"
                          putExtra(android.content.Intent.EXTRA_SUBJECT, "FixFlow Enterprise SLA Telemetry CSV")
                          putExtra(android.content.Intent.EXTRA_TEXT, csv)
                        }
                        context.startActivity(
                          android.content.Intent.createChooser(
                            sendIntent,
                            if (isArabic) "تصدير تقرير الـ SLA" else "Export Enterprise SLA CSV",
                          ),
                        )
                      }.onFailure { viewModel.showMessage(it.message ?: appStrings.errorGeneric) }
                    },
                  )
                }
              }

              if (showChrome) {
                AtlasFloatingLauncher(
                  onClick = { viewModel.openAtlasAssistant() },
                  modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 14.dp),
                )
              }
            }
          }
        }

        if (atlasState.isOpen) {
          fun handleAtlasNavigation(action: AtlasAction) {
            when (action) {
              is AtlasAction.Navigate -> {
                viewModel.closeAtlasAssistant()
                if (action.route in topRoutesSet) navigateTop(action.route) else navController.navigate(action.route)
              }
              is AtlasAction.OpenOrder -> {
                viewModel.closeAtlasAssistant()
                navController.navigate(FixFlowRoutes.orderDetail(action.orderId))
              }
              is AtlasAction.OpenCustomer -> {
                viewModel.closeAtlasAssistant()
                navController.navigate(FixFlowRoutes.customerDetail(action.customerId))
              }
              else -> Unit
            }
          }
          AtlasAssistantSheet(
            atlasState = atlasState,
            appState = state,
            isArabic = isArabic,
            onSendMessage = { msg -> viewModel.sendAtlasMessage(context, msg, ::handleAtlasNavigation) },
            onAttachPhoto = { uri -> viewModel.attachAtlasPhoto(uri) },
            onAttachPhotos = { uris -> viewModel.addAtlasPhotos(uris) },
            onRemovePhotoAt = { idx -> viewModel.removeAtlasPhotoAt(idx) },
            onToggleWebSearch = { viewModel.toggleAtlasWebSearch() },
            onExecuteHitAction = ::handleAtlasNavigation,
            onClearChat = { viewModel.clearAtlasConversation() },
            onDismiss = { viewModel.closeAtlasAssistant() },
          )
        }

        if (!state.isLoading && !state.settings.onboardingCompleted) {
          SetupWizardDialog(
            initialSettings = state.settings,
            onSaveAndStart = { updated -> viewModel.saveSettings(updated) },
            onSkip = { viewModel.saveSettings(state.settings.copy(onboardingCompleted = true)) },
            onLanguageChanged = { code -> viewModel.toggleLanguage(code) },
            isSignedIn = authSnapshot.user != null,
            signedInDisplayName = authSnapshot.user?.displayName.orEmpty(),
            signedInEmail = authSnapshot.user?.email.orEmpty(),
            googleAuthUiState = googleAuthUiState,
            onSignInGoogle = { viewModel.signInWithGoogle(context) },
            onSwitchGoogleAccount = { viewModel.switchGoogleAccount(context) },
            onSignOutGoogle = { viewModel.signOutGoogle(context, appStrings.signOutGoogle) },
          )
        }

        if (googleAuthUiState is GoogleAuthUiState.NoAccountsOnDevice) {
          GoogleNoAccountsDialog(
            onDismiss = { viewModel.dismissGoogleAuthNotice() },
            onRetry = { viewModel.signInWithGoogle(context) },
            onOpenDeviceAccountsSettings = {
              viewModel.dismissGoogleAuthNotice()
              openAddGoogleAccountSettings(context)
            },
          )
        }
      }
    }
  }
}
