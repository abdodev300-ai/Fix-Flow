package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.LanguageRegistry
import com.example.i18n.LocalAppStrings
import com.example.i18n.SupportedLanguage
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate300
import com.example.ui.theme.Teal300
import com.example.ui.theme.Teal400
import com.example.ui.theme.Teal500
import com.example.ui.theme.fixFlowSemanticColors

private val QuickSelectLanguages = listOf(
  SupportedLanguage.EN,
  SupportedLanguage.AR,
  SupportedLanguage.FR,
  SupportedLanguage.ES,
  SupportedLanguage.DE,
  SupportedLanguage.ZH,
)

@Composable
fun LanguagePickerDialog(
  selectedLanguageCode: String,
  onSelectLanguage: (SupportedLanguage) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val current = SupportedLanguage.fromCode(selectedLanguageCode)
  val allLanguages = remember { LanguageRegistry.allLanguages() }
  var query by remember { mutableStateOf("") }

  val filtered = remember(query, allLanguages) {
    val q = query.trim().lowercase()
    if (q.isEmpty()) {
      allLanguages
    } else {
      allLanguages.filter { lang ->
        lang.nativeName.lowercase().contains(q) ||
          lang.englishName.lowercase().contains(q) ||
          lang.code.lowercase().contains(q)
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 8.dp,
      border = BorderStroke(1.dp, sem.cardGlowBorder),
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .widthIn(max = 520.dp)
        .padding(vertical = 20.dp)
        .testTag("language_picker_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.linearGradient(
                colors = listOf(sem.heroGradientTop, sem.heroGradientBottom),
              ),
            )
            .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Teal500.copy(alpha = 0.18f))
                .border(1.dp, Teal400.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Default.Translate,
                contentDescription = null,
                tint = Teal300,
                modifier = Modifier.size(22.dp),
              )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = strings.chooseLanguage25,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = PureWhite,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Surface(
                  color = Teal400.copy(alpha = 0.2f),
                  shape = RoundedCornerShape(999.dp),
                  border = BorderStroke(1.dp, Teal400.copy(alpha = 0.45f)),
                ) {
                  Text(
                    text = "${allLanguages.size}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Teal300,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }
              }
              Text(
                text = "${current.nativeName} • ${current.englishName} (${if (current.isRtl) "RTL" else "LTR"})",
                style = MaterialTheme.typography.bodySmall,
                color = Slate300,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .clip(CircleShape)
                .background(PureWhite.copy(alpha = 0.08f))
                .testTag("language_picker_close_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = strings.close,
                tint = PureWhite,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (sem.isDark) 0.55f else 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LanguageCodeBadge(
                code = current.code,
                isRtl = current.isRtl,
                selected = true,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = current.nativeName,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "${current.englishName} • ${if (current.isRtl) "RTL" else "LTR"}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (sem.isDark) 0.22f else 0.14f),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(6.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.primary),
                  )
                  Text(
                    text = current.code.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }

          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = {
              Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            },
            trailingIcon = {
              AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                IconButton(onClick = { query = "" }) {
                  Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = strings.close,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            },
            placeholder = {
              Text(
                text = strings.searchLanguageHint,
                style = MaterialTheme.typography.bodyMedium,
              )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = sem.cardBorder,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("language_search_input"),
          )

          if (query.isBlank()) {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              contentPadding = PaddingValues(vertical = 2.dp),
            ) {
              items(QuickSelectLanguages, key = { "quick_${it.code}" }) { lang ->
                val isSelected = lang == current
                Surface(
                  onClick = {
                    onSelectLanguage(lang)
                    onDismiss()
                  },
                  shape = RoundedCornerShape(999.dp),
                  color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                  },
                  border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      sem.cardBorder
                    },
                  ),
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                  ) {
                    Text(
                      text = "${lang.code.uppercase()} • ${lang.nativeName}",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                      } else {
                        MaterialTheme.colorScheme.onSurface
                      },
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }

          HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.6f))

          if (filtered.isEmpty()) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(34.dp),
              )
              Text(
                text = "“$query”",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .testTag("language_picker_list"),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(filtered, key = { it.code }) { lang ->
                val isSelected = lang == current
                val rowBg by animateColorAsState(
                  targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (sem.isDark) 0.72f else 0.85f)
                  } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                  },
                  label = "lang_row_bg",
                )
                val rowBorder by animateColorAsState(
                  targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    sem.cardBorder.copy(alpha = 0.75f)
                  },
                  label = "lang_row_border",
                )

                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = rowBg,
                  border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, rowBorder),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable {
                      onSelectLanguage(lang)
                      onDismiss()
                    }
                    .testTag("language_option_${lang.code}"),
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    LanguageCodeBadge(
                      code = lang.code,
                      isRtl = lang.isRtl,
                      selected = isSelected,
                    )

                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      Text(
                        text = lang.nativeName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Text(
                          text = lang.englishName,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        if (lang.isRtl) {
                          Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = sem.cyan.container,
                          ) {
                            Text(
                              text = "RTL",
                              style = MaterialTheme.typography.labelSmall,
                              fontWeight = FontWeight.Bold,
                              color = sem.cyan.content,
                              modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                          }
                        }
                      }
                    }

                    if (isSelected) {
                      Box(
                        modifier = Modifier
                          .size(26.dp)
                          .clip(CircleShape)
                          .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector = Icons.Default.Check,
                          contentDescription = lang.nativeName,
                          tint = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    } else {
                      Box(
                        modifier = Modifier
                          .size(22.dp)
                          .clip(CircleShape)
                          .border(1.5.dp, sem.cardBorder, CircleShape),
                      )
                    }
                  }
                }
              }
            }
          }

          Spacer(Modifier.height(2.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${filtered.size} / ${allLanguages.size} ${strings.languageLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
              onClick = onDismiss,
              shape = RoundedCornerShape(10.dp),
              color = if (sem.isDark) Navy800 else MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, sem.cardBorder),
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
              ) {
                Text(
                  text = strings.close,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LanguageCodeBadge(
  code: String,
  isRtl: Boolean,
  selected: Boolean,
) {
  val sem = fixFlowSemanticColors()
  val bgColor = when {
    selected && sem.isDark -> Teal400.copy(alpha = 0.22f)
    selected -> MaterialTheme.colorScheme.primary
    isRtl -> sem.cyan.container
    sem.isDark -> Navy900
    else -> MaterialTheme.colorScheme.surfaceContainer
  }
  val borderColor = when {
    selected -> MaterialTheme.colorScheme.primary
    isRtl -> sem.cyan.accent.copy(alpha = 0.45f)
    else -> sem.cardBorder
  }
  val textColor = when {
    selected && sem.isDark -> Teal300
    selected -> PureWhite
    isRtl -> sem.cyan.content
    else -> MaterialTheme.colorScheme.onSurface
  }
  Box(
    modifier = Modifier
      .size(38.dp)
      .clip(RoundedCornerShape(11.dp))
      .background(bgColor)
      .border(1.dp, borderColor, RoundedCornerShape(11.dp)),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = code.uppercase(),
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.ExtraBold,
      color = textColor,
    )
  }
}
