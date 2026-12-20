package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cloud.GoogleAuthUiState
import com.example.cloud.GoogleSignInButton
import com.example.data.local.ShopSettingsEntity
import com.example.domain.SupportedCurrency
import com.example.domain.TaxCompliancePreset
import com.example.i18n.LanguageRegistry
import com.example.i18n.LocalAppStrings
import com.example.i18n.SupportedLanguage
import com.example.ui.components.FixFlowLogo
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate300
import com.example.ui.theme.Teal300
import com.example.ui.theme.Teal400
import com.example.ui.theme.Teal500
import com.example.ui.theme.fixFlowSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupWizardDialog(
  initialSettings: ShopSettingsEntity,
  onSaveAndStart: (ShopSettingsEntity) -> Unit,
  onSkip: () -> Unit,
  onLanguageChanged: (String) -> Unit = {},
  isSignedIn: Boolean = false,
  signedInDisplayName: String = "",
  signedInEmail: String = "",
  googleAuthUiState: GoogleAuthUiState = GoogleAuthUiState.Idle,
  onSignInGoogle: () -> Unit = {},
  onSwitchGoogleAccount: () -> Unit = {},
  onSignOutGoogle: () -> Unit = {},
) {
  var shopName by remember(initialSettings) { mutableStateOf(initialSettings.shopName) }
  var phone by remember(initialSettings) { mutableStateOf(initialSettings.shopPhone) }
  var currency by remember(initialSettings) { mutableStateOf(initialSettings.currencyCode) }
  var language by remember(initialSettings.languageCode) {
    mutableStateOf(SupportedLanguage.fromCode(initialSettings.languageCode).code)
  }
  var taxText by remember(initialSettings) { mutableStateOf(initialSettings.defaultTaxRatePercent.toString()) }
  var nameError by remember { mutableStateOf(false) }
  var showLanguagePicker by remember { mutableStateOf(false) }

  val activeLang = SupportedLanguage.fromCode(language)
  val liveStrings = LanguageRegistry.stringsFor(activeLang.code)
  val liveDirection = if (activeLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
  val sem = fixFlowSemanticColors()

  CompositionLocalProvider(
    LocalAppStrings provides liveStrings,
    LocalLayoutDirection provides liveDirection,
  ) {
    val strings = LocalAppStrings.current

    Dialog(
      onDismissRequest = onSkip,
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        border = BorderStroke(1.dp, sem.cardGlowBorder),
        modifier = Modifier
          .fillMaxWidth(0.94f)
          .widthIn(max = 540.dp)
          .padding(vertical = 12.dp),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(
                Brush.linearGradient(
                  colors = listOf(sem.heroGradientTop, sem.heroGradientBottom),
                ),
              )
              .padding(horizontal = 16.dp, vertical = 10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              FixFlowLogo(size = 38.dp)
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = strings.setupWizardTitle,
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.ExtraBold,
                  color = PureWhite,
                )
                Text(
                  text = strings.setupWizardSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = Slate300,
                )
              }
            }
          }

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, sem.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "${strings.languageLabel} (25)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                }

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (sem.isDark) 0.45f else 0.7f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { showLanguagePicker = true }
                    .testTag("wizard_language_picker_button"),
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = activeLang.code.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = activeLang.nativeName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${strings.chooseLanguage25} • ${if (activeLang.isRtl) "RTL" else "LTR"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  listOf(
                    SupportedLanguage.EN,
                    SupportedLanguage.AR,
                    SupportedLanguage.FR,
                    SupportedLanguage.ES,
                  ).forEach { preset ->
                    val isSelected = activeLang == preset
                    Surface(
                      onClick = {
                        language = preset.code
                        onLanguageChanged(preset.code)
                      },
                      shape = RoundedCornerShape(999.dp),
                      color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                      border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else sem.cardBorder,
                      ),
                      modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wizard_lang_${preset.code}_chip"),
                    ) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                      ) {
                        Text(
                          text = preset.nativeName,
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                          color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }
            }

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(
                width = 1.dp,
                color = if (isSignedIn) Emerald400.copy(alpha = 0.45f) else sem.cardBorder,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("wizard_google_section"),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = if (isSignedIn) Icons.Default.CloudDone else Icons.Default.AccountCircle,
                    contentDescription = null,
                    tint = if (isSignedIn) sem.success.accent else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = strings.googleAccountOptionalLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                  )
                  if (isSignedIn) {
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = sem.success.container,
                    ) {
                      Text(
                        text = "Connected",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = sem.success.content,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                  }
                }

                if (!isSignedIn) {
                  GoogleSignInButton(
                    isLoading = googleAuthUiState is GoogleAuthUiState.SelectingAccount,
                    onClick = onSignInGoogle,
                    tag = "wizard_google_sign_in_button",
                  )
                } else {
                  val displayLabel = signedInDisplayName.ifBlank { signedInEmail.ifBlank { "Google" } }
                  val initial = displayLabel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "G"

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Teal400, Teal500))),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = initial,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Navy950,
                      )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Text(
                          text = signedInDisplayName.ifBlank { "Google Account" },
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.Bold,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                          imageVector = Icons.Default.CheckCircle,
                          contentDescription = null,
                          tint = sem.success.accent,
                          modifier = Modifier.size(15.dp),
                        )
                      }
                      if (signedInEmail.isNotBlank()) {
                        Text(
                          text = signedInEmail,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    OutlinedButton(
                      onClick = onSwitchGoogleAccount,
                      enabled = googleAuthUiState !is GoogleAuthUiState.SelectingAccount,
                      shape = RoundedCornerShape(10.dp),
                      border = BorderStroke(1.dp, sem.cardBorder),
                      modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wizard_switch_account_button"),
                    ) {
                      Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      Text(strings.switchGoogleAccount, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                      onClick = onSignOutGoogle,
                      shape = RoundedCornerShape(10.dp),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                      colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                      ),
                      modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("wizard_sign_out_button"),
                    ) {
                      Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      Text(strings.signOutGoogle, maxLines = 1)
                    }
                  }
                }

                when (googleAuthUiState) {
                  GoogleAuthUiState.Cancelled -> {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = sem.warning.container,
                      border = BorderStroke(1.dp, sem.warning.accent.copy(alpha = 0.35f)),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Icon(Icons.Default.CloudOff, contentDescription = null, tint = sem.warning.content, modifier = Modifier.size(15.dp))
                        Text(
                          text = strings.googleSignInCancelled,
                          style = MaterialTheme.typography.bodySmall,
                          color = sem.warning.content,
                          modifier = Modifier.testTag("wizard_google_cancelled_text"),
                        )
                      }
                    }
                  }
                  is GoogleAuthUiState.Error -> {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = sem.danger.container,
                      border = BorderStroke(1.dp, sem.danger.accent.copy(alpha = 0.4f)),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = sem.danger.content, modifier = Modifier.size(15.dp))
                        Text(
                          text = googleAuthUiState.message,
                          style = MaterialTheme.typography.bodySmall,
                          color = sem.danger.content,
                          modifier = Modifier.testTag("wizard_google_error_text"),
                        )
                      }
                    }
                  }
                  else -> Unit
                }
              }
            }

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, sem.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = strings.shopName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                }

                OutlinedTextField(
                  value = shopName,
                  onValueChange = {
                    shopName = it
                    nameError = false
                  },
                  label = { Text(strings.shopName) },
                  leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp)) },
                  isError = nameError,
                  supportingText = if (nameError) {
                    { Text(strings.requiredFieldError) }
                  } else null,
                  shape = RoundedCornerShape(12.dp),
                  colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = sem.cardBorder,
                  ),
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("wizard_shop_name"),
                )

                OutlinedTextField(
                  value = phone,
                  onValueChange = { phone = it },
                  label = { Text(strings.shopPhone) },
                  leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                  shape = RoundedCornerShape(12.dp),
                  colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = sem.cardBorder,
                  ),
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, sem.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Payments,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = strings.currencyLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  SupportedCurrency.entries.forEach { cur ->
                    FilterChip(
                      selected = currency == cur.code,
                      onClick = { currency = cur.code },
                      label = { Text(cur.code) },
                    )
                  }
                }

                OutlinedTextField(
                  value = taxText,
                  onValueChange = { taxText = it },
                  label = { Text(strings.defaultTaxRate) },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  shape = RoundedCornerShape(12.dp),
                  colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = sem.cardBorder,
                  ),
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  TaxCompliancePreset.entries.forEach { preset ->
                    val currentVal = taxText.trim().toDoubleOrNull()
                    FilterChip(
                      selected = currentVal != null && kotlin.math.abs(currentVal - preset.ratePercent) < 0.01,
                      onClick = {
                        taxText = preset.ratePercent.toString()
                        if (preset != TaxCompliancePreset.ZERO) {
                          currency = preset.defaultCurrencyCode
                        }
                      },
                      label = { Text(preset.shortTag) },
                    )
                  }
                }
              }
            }
          }

          HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.7f))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(MaterialTheme.colorScheme.surface)
              .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(
              onClick = onSkip,
              modifier = Modifier.heightIn(min = 48.dp).testTag("wizard_skip_button"),
            ) {
              Text(strings.skipSetup, fontWeight = FontWeight.Medium)
            }
            Button(
              onClick = {
                if (shopName.trim().isEmpty()) {
                  nameError = true
                  return@Button
                }
                val taxVal = taxText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                onSaveAndStart(
                  initialSettings.copy(
                    shopName = shopName.trim(),
                    shopPhone = phone.trim(),
                    currencyCode = currency,
                    languageCode = activeLang.code,
                    defaultTaxRatePercent = taxVal,
                    taxEnabledByDefault = taxVal > 0.0,
                    onboardingCompleted = true,
                  ),
                )
              },
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (sem.isDark) Teal400 else MaterialTheme.colorScheme.primary,
                contentColor = if (sem.isDark) Navy950 else PureWhite,
              ),
              modifier = Modifier.heightIn(min = 50.dp).testTag("wizard_start_button"),
            ) {
              Text(strings.getStarted, fontWeight = FontWeight.Bold)
              Spacer(Modifier.width(6.dp))
              Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    }

    if (showLanguagePicker) {
      LanguagePickerDialog(
        selectedLanguageCode = activeLang.code,
        onSelectLanguage = { chosen ->
          language = chosen.code
          onLanguageChanged(chosen.code)
        },
        onDismiss = { showLanguagePicker = false },
      )
    }
  }
}
