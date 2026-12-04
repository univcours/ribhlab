package com.ribhlab.rivotalk

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

/**
 * The receiver works only while this picker is open.
 * Real Classic Bluetooth discovery and Android system pairing are used here:
 * no made-up nearby device list, no Internet dependency, no silent auto-pairing.
 */
@SuppressLint("MissingPermission")
@Composable
fun RivoNearbyPicker19(onConnected: (BluetoothDevice) -> Unit) {
    val context = LocalContext.current
    val adapter = remember(context) {
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }
    var nearby by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }
    var scanCycle by remember { mutableIntStateOf(0) }
    var scanning by remember { mutableStateOf(false) }
    var pendingPair by remember { mutableStateOf<String?>(null) }
    var issue by remember { mutableStateOf("") }
    val connectedCallback by rememberUpdatedState(onConnected)
    val required = remember {
        buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 31) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }.toTypedArray()
    }
    fun hasPermissions() = required.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
    val permissionRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (hasPermissions()) {
            issue = ""
            scanCycle += 1
        } else issue = context.getString(R.string.pair19_permissions)
    }
    val enableRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (adapter?.isEnabled == true) {
            issue = ""
            if (hasPermissions()) scanCycle += 1 else permissionRequest.launch(required)
        } else issue = context.getString(R.string.pair19_bluetooth_off)
    }
    fun discover() {
        when {
            adapter == null -> issue = context.getString(R.string.pair19_bluetooth_missing)
            !hasPermissions() -> permissionRequest.launch(required)
            adapter.isEnabled != true ->
                enableRequest.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            else -> {
                issue = ""
                nearby = emptyList()
                scanCycle += 1
            }
        }
    }
    LaunchedEffect(Unit) { discover() }
    DisposableEffect(context, adapter, scanCycle) {
        var registered = false
        val receiver = object : BroadcastReceiver() {
            @Suppress("DEPRECATION")
            fun device(intent: Intent): BluetoothDevice? =
                if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(
                    BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java
                ) else intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

            override fun onReceive(receiverContext: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val found = device(intent) ?: return
                        nearby = (nearby + found).distinctBy { it.address }.take(40)
                    }
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        val found = device(intent) ?: return
                        if (found.address != pendingPair) return
                        when (intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)) {
                            BluetoothDevice.BOND_BONDED -> {
                                pendingPair = null
                                issue = ""
                                connectedCallback(found)
                            }
                            BluetoothDevice.BOND_NONE -> {
                                pendingPair = null
                                issue = receiverContext.getString(R.string.pair19_pair_failed)
                            }
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> scanning = false
                }
            }
        }
        if (scanCycle > 0 && adapter != null && hasPermissions() && adapter.isEnabled) {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    context, receiver, filter, ContextCompat.RECEIVER_EXPORTED
                )
                registered = true
                adapter.cancelDiscovery()
                scanning = adapter.startDiscovery()
                if (!scanning) issue = context.getString(R.string.pair19_scan_failed)
            }.onFailure {
                scanning = false
                issue = context.getString(R.string.pair19_scan_failed)
            }
        }
        onDispose {
            if (registered) runCatching { context.unregisterReceiver(receiver) }
            if (adapter != null && hasPermissions()) runCatching { adapter.cancelDiscovery() }
        }
    }
    val paired = if (hasPermissions()) runCatching {
        adapter?.bondedDevices?.toList().orEmpty()
    }.getOrDefault(emptyList()) else emptyList()
    val all = (paired + nearby).distinctBy { it.address }
        .sortedWith(compareByDescending<BluetoothDevice> {
            it.bondState == BluetoothDevice.BOND_BONDED
        }.thenBy { runCatching { it.name }.getOrNull() ?: it.address })
        .take(32)
    fun select(device: BluetoothDevice) {
        if (!hasPermissions()) {
            permissionRequest.launch(required)
            return
        }
        runCatching {
            adapter?.cancelDiscovery()
            scanning = false
            if (device.bondState == BluetoothDevice.BOND_BONDED) {
                connectedCallback(device)
            } else {
                pendingPair = device.address
                issue = context.getString(R.string.pair19_confirm_pair)
                if (!device.createBond()) {
                    pendingPair = null
                    issue = context.getString(R.string.pair19_pair_failed)
                }
            }
        }.onFailure {
            pendingPair = null
            issue = context.getString(R.string.pair19_pair_failed)
        }
    }
    Column(
        Modifier.fillMaxWidth().heightIn(max = 580.dp).padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(stringResource(R.string.pair19_title),
            style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.pair19_steps),
            style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { discover() }, enabled = pendingPair == null) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.pair19_rescan))
            }
            Spacer(Modifier.width(12.dp))
            if (scanning) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.pair19_scanning),
                    style = MaterialTheme.typography.labelMedium)
            }
        }
        if (issue.isNotBlank()) {
            Text(issue, color = if (pendingPair == null) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall)
        }
        HorizontalDivider()
        if (all.isEmpty()) {
            Text(stringResource(R.string.pair19_empty),
                style = MaterialTheme.typography.bodyMedium)
        }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            all.forEach { device ->
                val bonded = runCatching {
                    device.bondState == BluetoothDevice.BOND_BONDED
                }.getOrDefault(false)
                val display = runCatching { device.name }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: device.address
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = pendingPair == null) {
                        select(device)
                    }
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (bonded) Icons.Rounded.CheckCircle
                            else Icons.Rounded.BluetoothSearching,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(display, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(if (bonded) R.string.pair19_paired
                                else R.string.pair19_tap_pair),
                                style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null)
                    }
                }
            }
        }
        Text(stringResource(R.string.pair19_security),
            style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(6.dp))
    }
}
