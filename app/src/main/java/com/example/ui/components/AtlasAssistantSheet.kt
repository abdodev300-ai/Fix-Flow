package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.assistant.AtlasAction
import com.example.assistant.AtlasAssistantUiState
import com.example.assistant.AtlasIdentity
import com.example.assistant.AtlasMessage
import com.example.assistant.AtlasMessageRole
import com.example.ui.FixFlowUiState
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Teal400
import com.example.ui.theme.fixFlowSemanticColors

@Composable
fun AtlasEmblem(size: Dp = 28.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w / 2f
    val cy = h / 2f

    val ring = Path().apply {
      moveTo(cx, h * 0.08f)
      lineTo(w * 0.90f, cy)
      lineTo(cx, h * 0.92f)
      lineTo(w * 0.10f, cy)
      close()
    }
    drawPath(path = ring, color = Teal400.copy(alpha = 0.24f))
    drawPath(
      path = ring,
      color = Teal400,
      style = Stroke(width = w * 0.085f, cap = StrokeCap.Round),
    )
    drawCircle(color = Teal400, radius = w * 0.135f, center = Offset(cx, cy))
    drawCircle(color = PureWhite, radius = w * 0.055f, center = Offset(cx, cy))
  }
}

@Composable
fun AtlasFloatingLauncher(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(24.dp),
    color = Navy950,
    contentColor = PureWhite,
    shadowElevation = 6.dp,
    border = BorderStroke(1.2.dp, Teal400.copy(alpha = 0.7f)),
    modifier = modifier
      .height(48.dp)
      .testTag("atlas_fab_button"),
  ) {
    Row(
      modifier = Modifier
        .background(Brush.horizontalGradient(listOf(Navy950, Navy800)))
        .padding(horizontal = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AtlasEmblem(size = 22.dp)
      Text(
        text = AtlasIdentity.SHORT_NAME,
        style = MaterialTheme.typography.labelLarge,
        color = PureWhite,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtlasAssistantSheet(
  atlasState: AtlasAssistantUiState,
  appState: FixFlowUiState,
  isArabic: Boolean,
  onSendMessage: (String) -> Unit,
  onAttachPhoto: (String?) -> Unit,
  onAttachPhotos: (List<String>) -> Unit = { uris -> onAttachPhoto(uris.firstOrNull()) },
  onRemovePhotoAt: (Int) -> Unit = { onAttachPhoto(null) },
  onToggleWebSearch: () -> Unit,
  onExecuteHitAction: (AtlasAction) -> Unit,
  onClearChat: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    dragHandle = null,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    AtlasAssistantContent(
      atlasState = atlasState,
      appState = appState,
      isArabic = isArabic,
      onSendMessage = onSendMessage,
      onAttachPhoto = onAttachPhoto,
      onAttachPhotos = onAttachPhotos,
      onRemovePhotoAt = onRemovePhotoAt,
      onToggleWebSearch = onToggleWebSearch,
      onExecuteHitAction = onExecuteHitAction,
      onClearChat = onClearChat,
      onDismiss = onDismiss,
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.90f)
        .imePadding(),
    )
  }
}

@Composable
fun AtlasAssistantContent(
  atlasState: AtlasAssistantUiState,
  appState: FixFlowUiState,
  isArabic: Boolean,
  onSendMessage: (String) -> Unit,
  onAttachPhoto: (String?) -> Unit,
  onAttachPhotos: (List<String>) -> Unit = { uris -> onAttachPhoto(uris.firstOrNull()) },
  onRemovePhotoAt: (Int) -> Unit = { onAttachPhoto(null) },
  onToggleWebSearch: () -> Unit,
  onExecuteHitAction: (AtlasAction) -> Unit,
  onClearChat: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sem = fixFlowSemanticColors()
  val context = LocalContext.current
  var draft by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 3),
  ) { uris: List<Uri> ->
    if (uris.isNotEmpty()) {
      onAttachPhotos(uris.map { it.toString() })
    }
  }

  val messages = remember(atlasState.messages, isArabic) {
    atlasState.messages.ifEmpty { listOf(AtlasIdentity.greetingEntry(isArabic)) }
  }

  LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length, atlasState.isThinking) {
    val target = (messages.size + if (atlasState.isThinking) 1 else 0) - 1
    if (target >= 0) {
      listState.animateScrollToItem(target)
    }
  }

  fun submitDraft() {
    val text = draft.trim()
    val hasPhoto = atlasState.pendingPhotoUris.isNotEmpty()
    if ((text.isNotEmpty() || hasPhoto) && !atlasState.isThinking) {
      draft = ""
      onSendMessage(text)
    }
  }

  fun openWebUrl(uriString: String) {
    runCatching {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
      context.startActivity(intent)
    }
  }

  Column(
    modifier = modifier
      .background(MaterialTheme.colorScheme.surface)
      .testTag("atlas_assistant_sheet"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(92.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_atlas_hero_1797636688747),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.horizontalGradient(
              listOf(
                Navy950.copy(alpha = 0.92f),
                Navy950.copy(alpha = 0.72f),
                Navy800.copy(alpha = 0.56f),
              ),
            ),
          ),
      )
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Navy950.copy(alpha = 0.75f)),
          contentAlignment = Alignment.Center,
        ) {
          AtlasEmblem(size = 28.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = AtlasIdentity.NAME,
            style = MaterialTheme.typography.titleMedium,
            color = PureWhite,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = if (isArabic) {
              "ذكاء شامل • حتى 3 صور • بحث ويب • قواعد الأعطال"
            } else {
              "Full AI chat • Up to 3 photos • Web • Fault & Fleet DBs"
            },
            style = MaterialTheme.typography.labelSmall,
            color = Teal400,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(onClick = onClearChat, modifier = Modifier.testTag("atlas_clear_button")) {
          Icon(
            Icons.Default.DeleteSweep,
            contentDescription = if (isArabic) "مسح المحادثة" else "Clear chat",
            tint = PureWhite.copy(alpha = 0.9f),
            modifier = Modifier.size(20.dp),
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.testTag("atlas_close_button")) {
          Icon(
            Icons.Default.Close,
            contentDescription = if (isArabic) "إغلاق" else "Close",
            tint = PureWhite,
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (isArabic) {
            "الطلبات: ${appState.metrics.totalOrders} • العملاء: ${appState.customers.size} • نواقص: ${appState.metrics.lowStockCount}"
          } else {
            "Orders: ${appState.metrics.totalOrders} • Customers: ${appState.customers.size} • Low: ${appState.metrics.lowStockCount}"
          },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Surface(
          onClick = onToggleWebSearch,
          shape = RoundedCornerShape(16.dp),
          color = if (atlasState.webSearchEnabled) Teal400.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            1.dp,
            if (atlasState.webSearchEnabled) Teal400 else MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .testTag("atlas_web_search_toggle"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              Icons.Default.Public,
              contentDescription = null,
              tint = if (atlasState.webSearchEnabled) sem.success.content else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = if (isArabic) {
                if (atlasState.webSearchEnabled) "ويب نشط" else "محلي فقط"
              } else {
                if (atlasState.webSearchEnabled) "Web ON" else "Local"
              },
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = if (atlasState.webSearchEnabled) sem.success.content else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }
      }
    }

    LazyColumn(
      state = listState,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .testTag("atlas_messages_list"),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (messages.size == 1 && messages.first().id == "atlas-welcome") {
        item(key = "atlas-photo-scan-promo") {
          AtlasPhotoScanBannerCard(
            isArabic = isArabic,
            onPickPhoto = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            },
          )
        }
      }

      items(messages, key = { it.id }) { msg ->
        AtlasMessageBubble(
          message = msg,
          isArabic = isArabic,
          onChipClick = onSendMessage,
          onHitClick = onExecuteHitAction,
          onSourceClick = ::openWebUrl,
        )
      }

      if (atlasState.isThinking) {
        item(key = "atlas-thinking") {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Teal400)
            Text(
              text = if (isArabic) "${AtlasIdentity.NAME} يحلل البيانات والويب..." else "${AtlasIdentity.NAME} is thinking...",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    val pendingPhotos = atlasState.pendingPhotoUris
    if (pendingPhotos.isNotEmpty()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
          .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          pendingPhotos.forEachIndexed { idx, uriStr ->
            Box(contentAlignment = Alignment.TopEnd) {
              AsyncImage(
                model = Uri.parse(uriStr),
                contentDescription = if (isArabic) "صورة مرفقة ${idx + 1}" else "Attached photo ${idx + 1}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(8.dp)),
              )
              IconButton(
                onClick = { onRemovePhotoAt(idx) },
                modifier = Modifier.testTag("atlas_remove_photo_button_$idx"),
              ) {
                Surface(shape = CircleShape, color = Navy950.copy(alpha = 0.85f)) {
                  Icon(
                    Icons.Default.Close,
                    contentDescription = if (isArabic) "إزالة الصورة" else "Remove photo",
                    tint = PureWhite,
                    modifier = Modifier.padding(2.dp).size(12.dp),
                  )
                }
              }
            }
          }
          Text(
            text = if (isArabic) "${pendingPhotos.size}/3 صور جاهزة" else "${pendingPhotos.size}/3 photo(s) ready",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = { onAttachPhoto(null) },
          modifier = Modifier.testTag("atlas_remove_photo_button"),
        ) {
          Icon(
            Icons.Default.Close,
            contentDescription = if (isArabic) "إزالة الكل" else "Remove all",
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val shortcuts = if (isArabic) {
        listOf("ملخص الورشة", "الشركات والـ SLA", "05ac:1227", "PPBUS_G3H", "PS5-LM-SHUTDOWN", "ابحث في الكل", "افتح الشركات")
      } else {
        listOf("Workshop summary", "Enterprise SLA", "05ac:1227", "PPBUS_G3H", "PS5-LM-SHUTDOWN", "Search all", "Open enterprise")
      }
      shortcuts.forEach { label ->
        Surface(
          onClick = { if (!atlasState.isThinking) onSendMessage(label) },
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 8.dp, end = 8.dp, bottom = 12.dp, top = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Surface(
        onClick = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
          )
        },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
          .size(48.dp)
          .testTag("atlas_pick_photo_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            Icons.Default.AddPhotoAlternate,
            contentDescription = if (isArabic) "إرفاق صورة لاكتشاف العطل" else "Attach photo to diagnose fault",
            tint = Teal400,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        placeholder = {
          Text(
            text = if (isArabic) {
              "اكتب بأي لغة أو كود عطل أو أمر..."
            } else {
              "Ask in any language, code, or command..."
            },
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = Teal400,
          unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { submitDraft() }),
        modifier = Modifier
          .weight(1f)
          .testTag("atlas_input_field"),
      )

      val canSend = (draft.isNotBlank() || pendingPhotos.isNotEmpty()) && !atlasState.isThinking
      Surface(
        onClick = { submitDraft() },
        enabled = canSend,
        shape = CircleShape,
        color = if (canSend) Navy950 else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
          .size(48.dp)
          .testTag("atlas_send_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            Icons.AutoMirrored.Filled.Send,
            contentDescription = if (isArabic) "إرسال" else "Send",
            tint = if (canSend) Teal400 else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun AtlasMessageBubble(
  message: AtlasMessage,
  isArabic: Boolean,
  onChipClick: (String) -> Unit,
  onHitClick: (AtlasAction) -> Unit,
  onSourceClick: (String) -> Unit,
) {
  val isUser = message.role == AtlasMessageRole.USER
  val sem = fixFlowSemanticColors()

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (isUser) 16.dp else 4.dp,
        bottomEnd = if (isUser) 4.dp else 16.dp,
      ),
      color = if (isUser) Navy950 else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
      border = if (isUser) null else BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.padding(
        start = if (isUser) 44.dp else 0.dp,
        end = if (isUser) 0.dp else 20.dp,
      ),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val photos = message.resolvedPhotoUris()
        if (photos.size == 1) {
          AsyncImage(
            model = Uri.parse(photos.first()),
            contentDescription = if (isArabic) "صورة مرفقة" else "Attached image",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .height(140.dp)
              .clip(RoundedCornerShape(10.dp)),
          )
        } else if (photos.size > 1) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            photos.forEachIndexed { idx, uriStr ->
              AsyncImage(
                model = Uri.parse(uriStr),
                contentDescription = if (isArabic) "صورة مرفقة ${idx + 1}" else "Attached image ${idx + 1}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(110.dp)
                  .clip(RoundedCornerShape(10.dp)),
              )
            }
          }
        }
        if (message.usedWebSearch) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Default.Public, contentDescription = null, tint = Teal400, modifier = Modifier.size(13.dp))
            Text(
              text = if (isArabic) "مدعوم ببحث الويب الحي" else "Verified with live web search",
              style = MaterialTheme.typography.labelSmall,
              color = Teal400,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
        Text(
          text = message.text,
          style = MaterialTheme.typography.bodyMedium,
          color = if (isUser) PureWhite else MaterialTheme.colorScheme.onSurface,
        )

        message.executedActions.forEach { summary ->
          Surface(color = sem.success.container, shape = RoundedCornerShape(8.dp)) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = sem.success.content, modifier = Modifier.size(15.dp))
              Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = sem.success.content,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }

    message.repairEstimate?.let { est ->
      Box(modifier = Modifier.padding(end = 12.dp)) {
        AtlasRepairabilityGaugeCard(estimate = est, isArabic = isArabic)
      }
    }

    if (message.webSources.isNotEmpty()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        message.webSources.forEach { source ->
          AtlasWebSourceChip(source = source, onClick = { onSourceClick(source.uri) })
        }
      }
    }

    if (message.searchHits.isNotEmpty()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        message.searchHits.forEach { hit ->
          AtlasSearchHitCard(hit = hit, onClick = { onHitClick(hit.action) })
        }
      }
    }

    if (!isUser && message.quickChips.isNotEmpty()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        message.quickChips.forEach { chip ->
          Surface(
            onClick = { onChipClick(chip) },
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Teal400.copy(alpha = 0.55f)),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .height(34.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 10.dp),
            ) {
              Text(
                text = chip,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
              )
            }
          }
        }
      }
    }
  }
}
