package com.danielpizarro.mtccallblocker.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.danielpizarro.mtccallblocker.data.BlockReason
import com.danielpizarro.mtccallblocker.data.CallLogEntry
import com.danielpizarro.mtccallblocker.ui.theme.MtcCallBlockerTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MtcCallBlockerTheme {
                MtcCallBlockerScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MtcCallBlockerScreen(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val ranges by viewModel.ranges.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val blacklist by viewModel.blacklist.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncResultMessage by viewModel.syncResultMessage.collectAsState()
    val lastSimulation by viewModel.lastSimulationResult.collectAsState()

    var hasScreeningRole by remember { mutableStateOf(checkScreeningRole(context)) }
    var hasContactsPermission by remember { mutableStateOf(checkContactsPermission(context)) }
    var urlInput by remember { mutableStateOf(settings.remoteJsonUrl) }
    var blacklistInput by remember { mutableStateOf("") }
    var simulateInput by remember { mutableStateOf("") }

    LaunchedEffect(settings.remoteJsonUrl) {
        if (urlInput.isBlank()) {
            urlInput = settings.remoteJsonUrl
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasScreeningRole = checkScreeningRole(context)
                hasContactsPermission = checkContactsPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasScreeningRole = checkScreeningRole(context)
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted
        viewModel.setAllowContacts(granted)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("MTC Call Blocker Perú")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Banner de estado superior
            item {
                RoleStatusBanner(
                    isRoleHeld = hasScreeningRole,
                    onRequestRole = {
                        val roleManager = context.getSystemService(RoleManager::class.java)
                        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                            roleLauncher.launch(
                                roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                            )
                        }
                    }
                )
            }

            // 2. Controles (Switches)
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Reglas de Filtrado",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        SwitchRow(
                            title = "Modo Estricto (Whitelist MTC)",
                            subtitle = "Bloquea todo número fuera de los rangos autorizados del MTC.",
                            checked = settings.strictWhitelistEnabled,
                            onCheckedChange = { viewModel.setStrictWhitelist(it) }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        SwitchRow(
                            title = "Permitir siempre mis Contactos",
                            subtitle = if (hasContactsPermission) {
                                "Excepción activa para números guardados en tu agenda."
                            } else {
                                "Requiere permiso READ_CONTACTS para consultar tu agenda."
                            },
                            checked = settings.allowContactsEnabled && hasContactsPermission,
                            onCheckedChange = { checked ->
                                if (checked && !hasContactsPermission) {
                                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                } else {
                                    viewModel.setAllowContacts(checked)
                                }
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        SwitchRow(
                            title = "Bloquear Serie 500",
                            subtitle = "Bloquea numeración de telemarketing (9 dígitos que inician en 500).",
                            checked = settings.blockSerie500Enabled,
                            onCheckedChange = { viewModel.setBlockSerie500(it) }
                        )
                    }
                }
            }

            // 3. Base de Datos MTC (Actualización remota)
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Base de Datos MTC",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Versión activa: ${ranges.version} " +
                                "(Móvil: ${ranges.mobilePrefixes.size}, Fija: ${ranges.fixedPrefixes.size}, Red Int.: ${ranges.intelligentNetworkPrefixes.size})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("URL JSON remoto") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { viewModel.syncRangesNow(urlInput) },
                                enabled = !isSyncing
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Actualizar lista ahora")
                            }
                        }

                        val statusMsg = syncResultMessage ?: settings.lastSyncMessage
                        if (statusMsg.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = statusMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (statusMsg.startsWith("Error")) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                }
            }

            // 4. Lista Negra Manual
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Lista Negra Manual",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = blacklistInput,
                                onValueChange = { blacklistInput = it },
                                label = { Text("Número o prefijo (ej. 999888777)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    viewModel.addBlacklistEntry(blacklistInput)
                                    blacklistInput = ""
                                }
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Agregar")
                            }
                        }

                        if (blacklist.isEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No hay números en la lista negra manual.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            blacklist.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = entry, style = MaterialTheme.typography.bodyMedium)
                                    IconButton(onClick = { viewModel.removeBlacklistEntry(entry) }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Eliminar",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Simulador QA + Encabezado de Historial
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Simulador de Llamadas (QA)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = simulateInput,
                                onValueChange = { simulateInput = it },
                                label = { Text("Número entrante (ej. +51 500123456)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { viewModel.simulateCall(simulateInput) }
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Simular llamada")
                            }
                        }

                        lastSimulation?.let { sim ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (sim.isBlocked) {
                                    "Resultado: BLOQUEADA (${sim.reason.name}) | Norm: ${sim.normalizedNumber}"
                                } else {
                                    "Resultado: PERMITIDA (${sim.reason.name}) | Norm: ${sim.normalizedNumber}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (sim.isBlocked) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Historial de Bloqueos (QA Log)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (logs.isNotEmpty()) {
                        TextButton(onClick = { viewModel.clearLogs() }) {
                            Text("Limpiar")
                        }
                    }
                }
            }

            if (logs.isEmpty()) {
                item {
                    Text(
                        text = "Aún no hay llamadas registradas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                }
            } else {
                items(logs) { entry ->
                    CallLogItem(entry)
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun RoleStatusBanner(
    isRoleHeld: Boolean,
    onRequestRole: () -> Unit
) {
    val containerColor = if (isRoleHeld) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (isRoleHeld) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isRoleHeld) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRoleHeld) {
                        "Protección Activa (Bloqueador predeterminado)"
                    } else {
                        "Protección Inactiva"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!isRoleHeld) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Android requiere que selecciones esta app como identificador y bloqueador de llamadas.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(onClick = onRequestRole) {
                    Text("Activar como bloqueador predeterminado")
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CallLogItem(entry: CallLogEntry) {
    val formatter = remember { SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault()) }
    val timeStr = formatter.format(Date(entry.timestampMillis))
    val tag = if (entry.isSimulated) "[SIM] " else ""

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$tag${entry.rawNumber} -> ${entry.normalizedNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$timeStr • ${formatReason(entry.reason)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (entry.isBlocked) "BLOQUEADA" else "PERMITIDA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (entry.isBlocked) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.secondary
                }
            )
        }
    }
}

private fun formatReason(reason: BlockReason): String = when (reason) {
    BlockReason.NOT_IN_MTC_WHITELIST -> "NOT_IN_MTC_WHITELIST"
    BlockReason.MANUAL_BLACKLIST -> "MANUAL_BLACKLIST"
    BlockReason.SERIE_500 -> "SERIE_500"
    BlockReason.ALLOWED_EMERGENCY -> "ALLOWED_EMERGENCY"
    BlockReason.ALLOWED_CONTACT -> "ALLOWED_CONTACT"
    BlockReason.ALLOWED_MTC_OR_DEFAULT -> "ALLOWED_MTC"
}

private fun checkScreeningRole(context: Context): Boolean {
    val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
    return roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
}

private fun checkContactsPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS
    ) == PackageManager.PERMISSION_GRANTED
}
