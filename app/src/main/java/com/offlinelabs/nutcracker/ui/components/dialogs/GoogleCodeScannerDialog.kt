package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.ui.components.form.AppAlertDialog
import com.offlinelabs.nutcracker.ui.components.form.AppDialogDismissButton
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import androidx.core.content.ContextCompat
import com.offlinelabs.nutcracker.ui.theme.getContrastingTextColor
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.offlinelabs.nutcracker.util.logger.AppLogger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleCodeScannerDialog(
    onDismiss: () -> Unit,
    onBarcodeScanned: (String) -> Unit,
    /** Offered next to "Open settings" when the camera permission is denied (E-013). */
    onSearchInstead: (() -> Unit)? = null
) {
    val context = LocalContext.current
    
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    
    // Set once the system prompt was answered with "no" (also after "don't ask again")
    var permissionDenied by remember { mutableStateOf(false) }
    var barcodeResult by remember { mutableStateOf<String?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        permissionDenied = !isGranted
        if (isGranted) {
            startScanning(context, onBarcodeScanned) { result, error ->
                barcodeResult = result
                errorMessage = error
                isScanning = false
                // Automatically process the barcode when detected
                if (result != null) {
                    onBarcodeScanned(result)
                    onDismiss()
                }
            }
        }
    }
    
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        } else {
            startScanning(context, onBarcodeScanned) { result, error ->
                barcodeResult = result
                errorMessage = error
                isScanning = false
                // Automatically process the barcode when detected
                if (result != null) {
                    onBarcodeScanned(result)
                    onDismiss()
                }
            }
        }
    }
    
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.scan_barcode)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (permissionDenied) {
                    Text(
                        text = stringResource(R.string.camera_permission_denied_message),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    if (onSearchInstead != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = {
                            onDismiss()
                            onSearchInstead()
                        }) {
                            Text(stringResource(R.string.search_instead))
                        }
                    }
                } else if (!hasCameraPermission) {
                    // The system prompt is showing
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else if (barcodeResult != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.barcode_scanned_success),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = barcodeResult!!,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (errorMessage != null) {
                    Text(
                        text = stringResource(R.string.error_with_reason, errorMessage.orEmpty()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                } else {
                    // Scanning state
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            text = stringResource(R.string.opening_camera_scanner),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            // Otherwise no confirm button: the barcode is processed automatically
            if (permissionDenied) {
                TextButton(onClick = {
                    val intent = android.content.Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", context.packageName, null)
                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        context.startActivity(intent)
                    } catch (e: android.content.ActivityNotFoundException) {
                        AppLogger.e("GoogleCodeScanner", "No settings screen to open", e)
                    }
                    onDismiss()
                }) {
                    Text(stringResource(R.string.open_app_settings))
                }
            }
        },
        dismissButton = {
            AppDialogDismissButton(onClick = onDismiss)
        }
    )
}

private fun startScanning(
    context: android.content.Context,
    onBarcodeScanned: (String) -> Unit,
    onResult: (String?, String?) -> Unit
) {
    AppLogger.d("GoogleCodeScanner", "Starting barcode scanning")
    
    // Check if modules are installed
    val moduleInstall = ModuleInstall.getClient(context)
    val moduleInstallRequest = ModuleInstallRequest.newBuilder()
        .addApi(GmsBarcodeScanning.getClient(context))
        .build()
    
    moduleInstall.installModules(moduleInstallRequest)
        .addOnSuccessListener { response ->
            AppLogger.d("GoogleCodeScanner", "Modules installation check completed")
            if (response.areModulesAlreadyInstalled()) {
                AppLogger.d("GoogleCodeScanner", "Modules already installed, starting scan")
                performScan(context, onBarcodeScanned, onResult)
            } else {
                AppLogger.d("GoogleCodeScanner", "Modules were just installed, waiting before scan")
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    performScan(context, onBarcodeScanned, onResult)
                }, 1000)
            }
        }
        .addOnFailureListener { e ->
            AppLogger.e("GoogleCodeScanner", "Module installation failed", e)
            onResult(null, context.getString(R.string.failed_to_install_scanner_modules_with_reason, e.message.orEmpty()))
        }
}

private fun performScan(
    context: android.content.Context,
    onBarcodeScanned: (String) -> Unit,
    onResult: (String?, String?) -> Unit
) {
    AppLogger.d("GoogleCodeScanner", "Performing barcode scan")
    
    val scanner = GmsBarcodeScanning.getClient(context)
    scanner.startScan()
        .addOnSuccessListener { barcode ->
            AppLogger.d("GoogleCodeScanner", "Barcode scan successful: ${barcode.rawValue}")
            barcode.rawValue?.let { value ->
                onResult(value, null)
            } ?: run {
                onResult(null, context.getString(R.string.no_barcode_value_found))
            }
        }
        .addOnFailureListener { e ->
            AppLogger.e("GoogleCodeScanner", "Barcode scan failed", e)
            onResult(null, context.getString(R.string.scan_failed_with_reason, e.message.orEmpty()))
        }
        .addOnCanceledListener {
            AppLogger.d("GoogleCodeScanner", "Barcode scan canceled by user")
            onResult(null, context.getString(R.string.scan_canceled))
        }
}
