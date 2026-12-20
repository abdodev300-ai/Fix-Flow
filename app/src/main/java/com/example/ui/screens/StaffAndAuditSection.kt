package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.AuditLogEntity
import com.example.data.local.StaffMemberEntity
import com.example.i18n.LocalAppStrings
import com.example.security.AuditSeverity
import com.example.security.StaffRole
import com.example.security.TenantSession
import com.example.ui.components.DateFormats
import com.example.ui.theme.fixFlowSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffAndRolesCard(
  activeSession: TenantSession,
  staffMembers: List<StaffMemberEntity>,
  isArabic: Boolean,
  onSwitchOperator: (staffId: String?) -> Unit,
  onSaveStaffMember: (
    existingId: String?,
    fullName: String,
    role: StaffRole,
    phoneNumber: String,
    specialties: String,
    isActive: Boolean,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
  onDeleteStaffMember: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  var showStaffDialog by remember { mutableStateOf(false) }
  var editingStaff by remember { mutableStateOf<StaffMemberEntity?>(null) }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth().testTag("staff_roles_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
          }
          Text(strings.staffAndRoles, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
          onClick = {
            editingStaff = null
            showStaffDialog = true
          },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("add_staff_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(strings.addStaffMember)
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(strings.activeOperator, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              text = "${activeSession.actorDisplayName} (${activeSession.role.label(isArabic)})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.testTag("active_operator_label"),
            )
          }
          Surface(
            color = sem.info.container,
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = activeSession.role.name,
              style = MaterialTheme.typography.labelSmall,
              color = sem.info.content,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      Text(strings.switchOperator, style = MaterialTheme.typography.labelLarge)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
          selected = activeSession.actorUserId == TenantSession.DEFAULT_LOCAL_ACTOR_ID,
          onClick = { onSwitchOperator(null) },
          label = { Text("${strings.workshopOwner} (OWNER)") },
          modifier = Modifier.testTag("switch_operator_owner"),
        )
        staffMembers.filter { it.isActive }.forEach { member ->
          FilterChip(
            selected = activeSession.actorUserId == member.id,
            onClick = { onSwitchOperator(member.id) },
            label = { Text("${member.fullName} (${member.role})") },
            modifier = Modifier.testTag("switch_operator_${member.id}"),
          )
        }
      }

      if (staffMembers.isEmpty()) {
        Text(
          text = strings.noStaffYet,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        staffMembers.forEach { member ->
          val roleEnum = StaffRole.entries.firstOrNull { it.name == member.role } ?: StaffRole.VIEWER
          Row(
            modifier = Modifier.fillMaxWidth().testTag("staff_row_${member.id}"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
              Column {
                Text(member.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  text = buildString {
                    append(roleEnum.label(isArabic))
                    if (member.specialties.isNotBlank()) append(" • ${member.specialties}")
                    if (!member.isActive) append(" • INACTIVE")
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row {
              IconButton(
                onClick = {
                  editingStaff = member
                  showStaffDialog = true
                },
                modifier = Modifier.testTag("edit_staff_${member.id}"),
              ) {
                Icon(Icons.Default.Edit, contentDescription = strings.edit)
              }
              IconButton(
                onClick = { onDeleteStaffMember(member.id) },
                modifier = Modifier.testTag("delete_staff_${member.id}"),
              ) {
                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = sem.danger.content)
              }
            }
          }
        }
      }
    }
  }

  if (showStaffDialog) {
    StaffMemberFormDialog(
      existing = editingStaff,
      isArabic = isArabic,
      onDismiss = { showStaffDialog = false },
      onSave = { fullName, role, phone, specialties, isActive, onError ->
        onSaveStaffMember(
          editingStaff?.id,
          fullName,
          role,
          phone,
          specialties,
          isActive,
          { showStaffDialog = false },
          onError,
        )
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffMemberFormDialog(
  existing: StaffMemberEntity?,
  isArabic: Boolean,
  onDismiss: () -> Unit,
  onSave: (
    fullName: String,
    role: StaffRole,
    phoneNumber: String,
    specialties: String,
    isActive: Boolean,
    onError: (String) -> Unit,
  ) -> Unit,
) {
  val strings = LocalAppStrings.current
  var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: "") }
  var selectedRole by remember(existing) {
    mutableStateOf(
      StaffRole.entries.firstOrNull { it.name == existing?.role } ?: StaffRole.TECHNICIAN,
    )
  }
  var phone by remember(existing) { mutableStateOf(existing?.phoneNumber ?: "") }
  var specialties by remember(existing) { mutableStateOf(existing?.specialties ?: "") }
  var isActive by remember(existing) { mutableStateOf(existing?.isActive ?: true) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = if (existing == null) strings.addStaffMember else strings.editStaffMember,
          style = MaterialTheme.typography.titleLarge,
        )

        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it; errorMsg = null },
          label = { Text(strings.staffFullName) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("staff_name_input"),
        )

        Text(strings.staffRole, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          StaffRole.entries.forEach { role ->
            FilterChip(
              selected = selectedRole == role,
              onClick = { selectedRole = role },
              label = { Text(role.label(isArabic)) },
              modifier = Modifier.testTag("staff_role_chip_${role.name}"),
            )
          }
        }

        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text(strings.shopPhone) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = specialties,
          onValueChange = { specialties = it },
          label = { Text(strings.staffSpecialties) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.staffActive, style = MaterialTheme.typography.bodyMedium)
          Switch(checked = isActive, onCheckedChange = { isActive = it })
        }

        errorMsg?.let { message ->
          Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text(strings.cancel) }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              if (fullName.trim().isEmpty()) {
                errorMsg = strings.requiredFieldError
              } else {
                onSave(fullName, selectedRole, phone, specialties, isActive) { errorMsg = it }
              }
            },
            modifier = Modifier.testTag("save_staff_button"),
          ) {
            Text(strings.save)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuditLogSectionCard(
  auditLogs: List<AuditLogEntity>,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  var showDialog by remember { mutableStateOf(false) }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth().testTag("audit_logs_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
          }
          Text(strings.auditLogsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(999.dp)) {
          Text(
            text = "${auditLogs.size}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      OutlinedButton(
        onClick = { showDialog = true },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().testTag("open_audit_logs_button"),
      ) {
        Text(strings.auditLogsTitle)
      }
    }
  }

  if (showDialog) {
    var severityFilter by remember { mutableStateOf<String?>(null) }
    val filtered = remember(auditLogs, severityFilter) {
      if (severityFilter == null) auditLogs else auditLogs.filter { it.severity == severityFilter }
    }
    AlertDialog(
      onDismissRequest = { showDialog = false },
      title = { Text(strings.auditLogsTitle) },
      text = {
        Column(modifier = Modifier.fillMaxWidth().testTag("audit_log_dialog"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = severityFilter == null,
              onClick = { severityFilter = null },
              label = { Text(strings.filterAllSeverities) },
            )
            AuditSeverity.entries.forEach { sev ->
              FilterChip(
                selected = severityFilter == sev.name,
                onClick = { severityFilter = if (severityFilter == sev.name) null else sev.name },
                label = { Text(sev.name) },
              )
            }
          }
          if (filtered.isEmpty()) {
            Text(strings.noAuditLogsYet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxWidth().height(300.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(filtered, key = { it.id }) { log ->
                val token = when (log.severity) {
                  AuditSeverity.CRITICAL.name -> sem.danger
                  AuditSeverity.WARNING.name -> sem.warning
                  else -> sem.info
                }
                Surface(
                  color = MaterialTheme.colorScheme.background,
                  shape = RoundedCornerShape(8.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                  Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(log.action, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                      Surface(color = token.container, shape = RoundedCornerShape(999.dp)) {
                        Text(
                          text = log.severity,
                          style = MaterialTheme.typography.labelSmall,
                          color = token.content,
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                      }
                    }
                    Text(log.summary, style = MaterialTheme.typography.bodySmall)
                    Text(
                      text = "${log.actorUserId} (${log.actorRole}) • ${DateFormats.formatDateTime(log.timestampMillis)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showDialog = false }) { Text(strings.close) }
      },
    )
  }
}
