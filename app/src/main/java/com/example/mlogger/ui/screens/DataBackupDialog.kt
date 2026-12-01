package com.example.mlogger.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.SecureCryptoHelper
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentGreen
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.AccentPink
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.DeepBlack
import com.example.mlogger.ui.theme.DividerColor
import com.example.mlogger.ui.theme.InputBackground
import com.example.mlogger.ui.theme.InputBorder
import com.example.mlogger.ui.theme.InputBorderFocused
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun cleanupBackupCacheFiles(context: Context) {
    try {
        context.cacheDir.listFiles { file ->
            file.name.startsWith("mlogger_backup_") && file.name.endsWith(".json")
        }?.forEach { file ->
            try { file.delete() } catch (_: Exception) {}
        }
    } catch (_: Exception) {}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataBackupDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isProcessing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf("") }
    var pendingEncryptedBackupContent by remember { mutableStateOf<String?>(null) }
    var restorePassword by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            cleanupBackupCacheFiles(context)
        }
    }

    // Launcher for Saving Backup directly to user storage via SAF
    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    isProcessing = true
                    val passwordSnapshot = exportPassword.trim()
                    val backupContent = withContext(Dispatchers.IO) {
                        AppDataRepository.exportBackup(passwordSnapshot.ifEmpty { null })
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(backupContent.toByteArray(Charsets.UTF_8))
                        }
                    }
                    isProcessing = false
                    isSuccess = true
                    statusMessage = if (passwordSnapshot.isNotEmpty()) {
                        "Password-encrypted backup saved successfully!"
                    } else {
                        "Backup file saved successfully!"
                    }
                    Toast.makeText(context, "Backup exported successfully!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    isProcessing = false
                    isSuccess = false
                    statusMessage = "Failed to export backup: ${e.message}"
                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Launcher for Restoring Backup from file via SAF
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    isProcessing = true
                    val fileContent = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: ""
                    }

                    if (SecureCryptoHelper.isEncryptedBackupEnvelope(fileContent)) {
                        pendingEncryptedBackupContent = fileContent
                        restorePassword = ""
                        isProcessing = false
                        isSuccess = false
                        statusMessage = "Encrypted backup detected. Enter password below to unlock."
                    } else {
                        pendingEncryptedBackupContent = null
                        val result = withContext(Dispatchers.IO) {
                            AppDataRepository.restoreBackup(fileContent)
                        }
                        isProcessing = false
                        result.onSuccess { summary ->
                            isSuccess = true
                            statusMessage = "Restored ${summary.expensesCount} expenses, ${summary.investmentsCount} investments, and ${summary.plansCount} plans!"
                            Toast.makeText(context, "Data restored successfully!", Toast.LENGTH_LONG).show()
                        }.onFailure { err ->
                            isSuccess = false
                            statusMessage = "Restore failed: ${err.message}"
                            Toast.makeText(context, "Invalid backup file.", Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    isProcessing = false
                    isSuccess = false
                    statusMessage = "Error reading backup file: ${e.message}"
                    Toast.makeText(context, "Could not open backup file.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier
    ) {
        CardContainer(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(),
            cornerRadius = 20.dp,
            backgroundColor = CardBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(AccentCyan.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Backup,
                                contentDescription = null,
                                tint = AccentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Data Backup & Restore",
                                color = TextWhite,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Encrypted local SQLite storage",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Current Local Data Stats Pill Card
                CardContainer(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = CardBackgroundHighlight,
                    cornerRadius = 14.dp,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
                ) {
                    Text(
                        text = "Current Local Storage Records",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StorageStatPill(
                            label = "Expenses",
                            count = AppDataRepository.expenses.size,
                            color = AccentOrange
                        )
                        StorageStatPill(
                            label = "Investments",
                            count = AppDataRepository.investments.size,
                            color = AccentCyan
                        )
                        StorageStatPill(
                            label = "Budget Plans",
                            count = AppDataRepository.plans.size,
                            color = AccentGreen
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Status / Result Feedback Banner
                if (statusMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSuccess) AccentGreen.copy(alpha = 0.15f) else AccentPink.copy(alpha = 0.15f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSuccess) Icons.Default.Check else Icons.Default.Close,
                            contentDescription = null,
                            tint = if (isSuccess) AccentGreen else AccentPink,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusMessage ?: "",
                            color = TextWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Export Section
                Text(
                    text = "Export Local Data",
                    color = TextWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Save all your expenses, investments, plans, and preferences. Add a password to encrypt the backup with AES-256-GCM.",
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = exportPassword,
                    onValueChange = { exportPassword = it },
                    placeholder = {
                        Text(
                            text = "Optional backup password (recommended)",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    textStyle = TextStyle(color = TextWhite, fontSize = 13.sp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = InputBackground,
                        unfocusedContainerColor = InputBackground,
                        focusedBorderColor = InputBorderFocused,
                        unfocusedBorderColor = InputBorder
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Save Backup to File Button
                    Button(
                        onClick = {
                            val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            saveBackupLauncher.launch("mlogger_backup_$timestamp.json")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentCyan,
                            contentColor = DeepBlack
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save Backup",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Share Backup Button
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                try {
                                    isProcessing = true
                                    val passwordSnapshot = exportPassword.trim()
                                    val fileName = withContext(Dispatchers.IO) {
                                        cleanupBackupCacheFiles(context)
                                        val backupContent = AppDataRepository.exportBackup(passwordSnapshot.ifEmpty { null })
                                        val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                        val name = "mlogger_backup_$timestamp.json"
                                        val cacheFile = File(context.cacheDir, name)
                                        FileOutputStream(cacheFile).use { it.write(backupContent.toByteArray(Charsets.UTF_8)) }
                                        name
                                    }

                                    val cacheFile = File(context.cacheDir, fileName)
                                    val fileUri: Uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        cacheFile
                                    )

                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_STREAM, fileUri)
                                        putExtra(Intent.EXTRA_SUBJECT, "MLogger Financial Data Backup")
                                        putExtra(Intent.EXTRA_TEXT, "Here is my MLogger financial backup file ($fileName).")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }

                                    isProcessing = false
                                    context.startActivity(Intent.createChooser(shareIntent, "Share MLogger Backup via"))
                                } catch (e: Exception) {
                                    isProcessing = false
                                    Toast.makeText(context, "Could not share backup: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CardBackgroundHighlight,
                            contentColor = TextWhite
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = TextWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Share File",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(DividerColor)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Restore Section
                Text(
                    text = "Restore Local Data",
                    color = TextWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Import and restore encrypted or legacy JSON backups into this app.",
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (pendingEncryptedBackupContent != null) {
                    OutlinedTextField(
                        value = restorePassword,
                        onValueChange = { restorePassword = it },
                        placeholder = {
                            Text(
                                text = "Enter backup password to decrypt",
                                color = TextMuted,
                                fontSize = 12.sp
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        textStyle = TextStyle(color = TextWhite, fontSize = 13.sp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = InputBackground,
                            unfocusedContainerColor = InputBackground,
                            focusedBorderColor = AccentOrange,
                            unfocusedBorderColor = InputBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                pendingEncryptedBackupContent = null
                                restorePassword = ""
                                statusMessage = null
                            },
                            modifier = Modifier
                                .weight(0.4f)
                                .height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CardBackgroundHighlight,
                                contentColor = TextSecondary
                            )
                        ) {
                            Text("Cancel", fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                val encryptedPayload = pendingEncryptedBackupContent ?: return@Button
                                coroutineScope.launch {
                                    isProcessing = true
                                    val result = withContext(Dispatchers.IO) {
                                        AppDataRepository.restoreBackup(encryptedPayload, restorePassword.trim())
                                    }
                                    isProcessing = false
                                    result.onSuccess { summary ->
                                        pendingEncryptedBackupContent = null
                                        restorePassword = ""
                                        isSuccess = true
                                        statusMessage = "Decrypted & restored ${summary.expensesCount} expenses, ${summary.investmentsCount} investments, and ${summary.plansCount} plans!"
                                        Toast.makeText(context, "Data restored successfully!", Toast.LENGTH_LONG).show()
                                    }.onFailure { err ->
                                        isSuccess = false
                                        statusMessage = err.message ?: "Incorrect password."
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(0.6f)
                                .height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentOrange,
                                contentColor = DeepBlack
                            )
                        ) {
                            Text("Unlock & Restore", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Button(
                    onClick = {
                        restoreBackupLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardBackgroundHighlight,
                        contentColor = AccentOrange
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        tint = AccentOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Select & Restore Backup File",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isProcessing) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = AccentCyan,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Processing...", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageStatPill(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            color = color,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = TextMuted,
            fontSize = 10.sp
        )
    }
}
