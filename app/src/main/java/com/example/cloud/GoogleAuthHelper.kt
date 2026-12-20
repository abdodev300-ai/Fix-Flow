package com.example.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate300
import com.example.ui.theme.Teal300
import com.example.ui.theme.Teal400
import com.example.ui.theme.Teal500
import com.example.ui.theme.fixFlowSemanticColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "GoogleAuthHelper"

private val GoogleBlue = Color(0xFF4285F4)
private val GoogleRed = Color(0xFFEA4335)
private val GoogleYellow = Color(0xFFFBBC05)
private val GoogleGreen = Color(0xFF34A853)

sealed interface GoogleAuthUiState {
  data object Idle : GoogleAuthUiState
  data object SelectingAccount : GoogleAuthUiState
  data class SignedIn(
    val uid: String,
    val displayName: String,
    val email: String,
  ) : GoogleAuthUiState
  data object Cancelled : GoogleAuthUiState
  data object NoAccountsOnDevice : GoogleAuthUiState
  data class Error(val message: String) : GoogleAuthUiState
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
  null -> null
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

private fun resolveServerClientId(context: Context): String? {
  val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
  if (resId == 0) return null
  return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

fun openAddGoogleAccountSettings(context: Context): Boolean {
  val addIntent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
    putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
  val startedAdd = runCatching { context.startActivity(addIntent) }.isSuccess
  if (startedAdd) return true

  val syncIntent = Intent(Settings.ACTION_SYNC_SETTINGS).apply {
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
  return runCatching { context.startActivity(syncIntent) }.isSuccess
}

suspend fun attemptAutoSignIn(
  context: Context,
  auth: FirebaseAuth?,
): FirebaseUser? {
  if (auth == null || auth.currentUser != null) return auth?.currentUser
  val activity = context.findActivity() ?: return null
  val serverClientId = resolveServerClientId(context) ?: return null
  val credentialManager = CredentialManager.create(activity)
  val googleIdOption = GetGoogleIdOption.Builder()
    .setFilterByAuthorizedAccounts(true)
    .setServerClientId(serverClientId)
    .setAutoSelectEnabled(true)
    .build()

  val request = GetCredentialRequest.Builder()
    .addCredentialOption(googleIdOption)
    .build()

  return try {
    val result = credentialManager.getCredential(activity, request)
    signInWithGoogleCredential(result.credential, auth)
  } catch (e: CancellationException) {
    throw e
  } catch (_: Exception) {
    null
  }
}

private suspend fun signInWithGoogleCredential(
  credential: androidx.credentials.Credential,
  auth: FirebaseAuth,
): FirebaseUser? {
  if (credential !is CustomCredential ||
    credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
  ) {
    return null
  }
  val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
  val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
  return auth.signInWithCredential(firebaseCredential).await().user
}

suspend fun onGoogleSignInClicked(
  context: Context,
  auth: FirebaseAuth?,
  onSuccess: (FirebaseUser) -> Unit,
  onError: (String) -> Unit,
  onCancelled: () -> Unit = {},
  onNoAccounts: () -> Unit = {
    onError("No Google account found on this device. Please add a Google account in device settings.")
  },
) {
  if (auth == null) {
    onError("Firebase Auth is not initialized in this runtime environment.")
    return
  }
  val activity = context.findActivity()
  if (activity == null) {
    onError("Unable to resolve host Activity for Google Sign-In.")
    return
  }
  val serverClientId = resolveServerClientId(context)
  if (serverClientId == null) {
    onError("Missing OAuth Web Client configuration (default_web_client_id).")
    return
  }

  val credentialManager = CredentialManager.create(activity)

  suspend fun requestWithSignInSheet(): androidx.credentials.GetCredentialResponse {
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
    val request = GetCredentialRequest.Builder()
      .addCredentialOption(signInOption)
      .build()
    return credentialManager.getCredential(activity, request)
  }

  suspend fun requestWithAllDeviceAccounts(): androidx.credentials.GetCredentialResponse {
    val allAccountsOption = GetGoogleIdOption.Builder()
      .setFilterByAuthorizedAccounts(false)
      .setServerClientId(serverClientId)
      .setAutoSelectEnabled(false)
      .build()
    val request = GetCredentialRequest.Builder()
      .addCredentialOption(allAccountsOption)
      .build()
    return credentialManager.getCredential(activity, request)
  }

  try {
    val response = try {
      requestWithSignInSheet()
    } catch (_: NoCredentialException) {
      requestWithAllDeviceAccounts()
    }
    val user = signInWithGoogleCredential(response.credential, auth)
    if (user != null) {
      onSuccess(user)
    } else {
      onError("Unsupported credential or missing Firebase user profile.")
    }
  } catch (_: GetCredentialCancellationException) {
    onCancelled()
  } catch (_: NoCredentialException) {
    onNoAccounts()
  } catch (e: CancellationException) {
    throw e
  } catch (e: GetCredentialException) {
    Log.e(TAG, "Google sign-in credential error", e)
    onError(e.errorMessage?.toString() ?: e.localizedMessage ?: "Google Sign-In failed.")
  } catch (e: Exception) {
    Log.e(TAG, "Google sign-in failed", e)
    onError(e.localizedMessage ?: "Google Sign-In failed.")
  }
}

suspend fun switchGoogleAccountOnDevice(
  context: Context,
  auth: FirebaseAuth?,
  onSuccess: (FirebaseUser) -> Unit,
  onError: (String) -> Unit,
  onCancelled: () -> Unit = {},
  onNoAccounts: () -> Unit = {},
) {
  runCatching {
    CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
  }
  onGoogleSignInClicked(
    context = context,
    auth = auth,
    onSuccess = onSuccess,
    onError = onError,
    onCancelled = onCancelled,
    onNoAccounts = onNoAccounts,
  )
}

suspend fun signOutGoogleAndFirebase(context: Context, auth: FirebaseAuth?) {
  withContext(NonCancellable) {
    runCatching {
      CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    }
    runCatching {
      auth?.signOut()
    }
  }
}

@Composable
fun GoogleBrandMark(
  modifier: Modifier = Modifier,
  size: Dp = 20.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val stroke = this.size.minDimension * 0.22f
    val inset = stroke / 2f
    val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
    val topLeft = Offset(inset, inset)

    drawArc(
      color = GoogleRed,
      startAngle = 215f,
      sweepAngle = 110f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = stroke, cap = StrokeCap.Butt),
    )
    drawArc(
      color = GoogleYellow,
      startAngle = 140f,
      sweepAngle = 78f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = stroke, cap = StrokeCap.Butt),
    )
    drawArc(
      color = GoogleGreen,
      startAngle = 35f,
      sweepAngle = 108f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = stroke, cap = StrokeCap.Butt),
    )
    drawArc(
      color = GoogleBlue,
      startAngle = -10f,
      sweepAngle = 50f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = stroke, cap = StrokeCap.Butt),
    )
    drawLine(
      color = GoogleBlue,
      start = Offset(this.size.width * 0.50f, this.size.height * 0.50f),
      end = Offset(this.size.width - inset * 0.6f, this.size.height * 0.50f),
      strokeWidth = stroke,
      cap = StrokeCap.Butt,
    )
  }
}

@Composable
fun GoogleSignInButton(
  enabled: Boolean = true,
  isLoading: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  tag: String = "google_sign_in_button",
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val isEnabled = enabled && !isLoading
  val bgColor = if (sem.isDark) PureWhite else Color(0xFFFFFFFF)
  val borderColor = if (sem.isDark) Teal400.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline

  Surface(
    onClick = onClick,
    enabled = isEnabled,
    shape = RoundedCornerShape(14.dp),
    color = if (isEnabled) bgColor else bgColor.copy(alpha = 0.65f),
    shadowElevation = if (isEnabled) 2.dp else 0.dp,
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 52.dp)
      .testTag(tag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp),
          strokeWidth = 2.2.dp,
          color = GoogleBlue,
        )
      } else {
        GoogleBrandMark(size = 20.dp)
      }
      Spacer(Modifier.width(12.dp))
      Text(
        text = strings.signInWithGoogle,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = Navy950,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun GoogleNoAccountsDialog(
  onDismiss: () -> Unit,
  onRetry: () -> Unit,
  onOpenDeviceAccountsSettings: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()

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
        .widthIn(max = 460.dp)
        .testTag("google_no_accounts_dialog"),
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
                imageVector = Icons.Default.PersonAdd,
                contentDescription = null,
                tint = Teal300,
                modifier = Modifier.size(22.dp),
              )
            }
            Text(
              text = strings.googleNoAccountsTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = PureWhite,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .clip(CircleShape)
                .background(PureWhite.copy(alpha = 0.08f)),
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = strings.close,
                tint = PureWhite,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Text(
            text = strings.googleNoAccountsBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Button(
            onClick = onOpenDeviceAccountsSettings,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (sem.isDark) Teal400 else MaterialTheme.colorScheme.primary,
              contentColor = if (sem.isDark) Navy950 else PureWhite,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 50.dp)
              .testTag("add_google_account_device_button"),
          ) {
            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.addGoogleAccountDevice, fontWeight = FontWeight.Bold)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onRetry,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, sem.cardBorder),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("retry_google_sign_in_button"),
            ) {
              Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.aiRetryButton, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            TextButton(
              onClick = onDismiss,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("continue_offline_button"),
            ) {
              Text(strings.continueOffline, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
          }
        }
      }
    }
  }
}

@Composable
fun GoogleAccountSheetDialog(
  isSignedIn: Boolean,
  signedInDisplayName: String,
  signedInEmail: String,
  authUiState: GoogleAuthUiState,
  onDismiss: () -> Unit,
  onSignInGoogle: () -> Unit,
  onSwitchAccount: () -> Unit,
  onSignOutGoogle: () -> Unit,
  onSyncCloudNow: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()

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
        .widthIn(max = 460.dp)
        .testTag("google_account_dialog"),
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
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                  if (isSignedIn) Emerald400.copy(alpha = 0.2f) else Teal500.copy(alpha = 0.18f),
                )
                .border(
                  width = 1.dp,
                  color = if (isSignedIn) Emerald400.copy(alpha = 0.5f) else Teal400.copy(alpha = 0.45f),
                  shape = RoundedCornerShape(14.dp),
                ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (isSignedIn) Icons.Default.CloudDone else Icons.Default.AccountCircle,
                contentDescription = null,
                tint = if (isSignedIn) Emerald400 else Teal300,
                modifier = Modifier.size(24.dp),
              )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = strings.cloudSyncTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isSignedIn) Emerald400.copy(alpha = 0.18f) else PureWhite.copy(alpha = 0.1f),
                border = BorderStroke(
                  width = 1.dp,
                  color = if (isSignedIn) Emerald400.copy(alpha = 0.4f) else PureWhite.copy(alpha = 0.18f),
                ),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(6.dp)
                      .clip(CircleShape)
                      .background(if (isSignedIn) Emerald400 else Slate300),
                  )
                  Text(
                    text = if (isSignedIn) "Google Connected" else "Offline-First Local",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSignedIn) Emerald400 else Slate300,
                  )
                }
              }
            }

            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .clip(CircleShape)
                .background(PureWhite.copy(alpha = 0.08f))
                .testTag("google_account_dialog_close_button"),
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
            .padding(horizontal = 20.dp, vertical = 18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (isSignedIn) {
            val displayLabel = signedInDisplayName.ifBlank { signedInEmail.ifBlank { "Google" } }
            val initial = displayLabel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "G"

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, sem.cardGlowBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                      Brush.linearGradient(listOf(Teal400, Teal500)),
                    ),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Navy950,
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = signedInDisplayName.ifBlank { "Google Account" },
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                      imageVector = Icons.Default.CheckCircle,
                      contentDescription = null,
                      tint = sem.success.accent,
                      modifier = Modifier.size(16.dp),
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
            }

            Button(
              onClick = {
                onSyncCloudNow()
                onDismiss()
              },
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (sem.isDark) Teal400 else MaterialTheme.colorScheme.primary,
                contentColor = if (sem.isDark) Navy950 else PureWhite,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("dialog_sync_cloud_button"),
            ) {
              Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(strings.syncWorkshopNow, fontWeight = FontWeight.Bold)
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = onSwitchAccount,
                enabled = authUiState !is GoogleAuthUiState.SelectingAccount,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, sem.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("dialog_switch_account_button"),
              ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.switchGoogleAccount, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              OutlinedButton(
                onClick = {
                  onSignOutGoogle()
                  onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(
                  contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("dialog_sign_out_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.signOutGoogle, maxLines = 1)
              }
            }
          } else {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, sem.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(sem.teal.container),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = sem.teal.content,
                    modifier = Modifier.size(18.dp),
                  )
                }
                Text(
                  text = strings.cloudNotSignedInNotice,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(1f),
                )
              }
            }

            GoogleSignInButton(
              isLoading = authUiState is GoogleAuthUiState.SelectingAccount,
              onClick = onSignInGoogle,
              tag = "dialog_google_sign_in_button",
            )
          }

          when (authUiState) {
            GoogleAuthUiState.Cancelled -> {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = sem.warning.container,
                border = BorderStroke(1.dp, sem.warning.accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = sem.warning.content,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = strings.googleSignInCancelled,
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.warning.content,
                    modifier = Modifier.testTag("google_auth_cancelled_notice"),
                  )
                }
              }
            }
            is GoogleAuthUiState.Error -> {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = sem.danger.container,
                border = BorderStroke(1.dp, sem.danger.accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = sem.danger.content,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = authUiState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.danger.content,
                    modifier = Modifier.testTag("google_auth_error_notice"),
                  )
                }
              }
            }
            else -> Unit
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
          ) {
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
