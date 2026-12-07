package com.example.core.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.datastore.TransferMode
import com.example.core.network.NetworkUtils

enum class PreflightRole {
    Send,
    Receive
}

data class LinkRequirementsStatus(
    val isSupportedApi: Boolean = true,
    val hasPermissions: Boolean = true,
    val missingPermissions: List<String> = emptyList(),
    val isWifiOn: Boolean = true,
    val isLocationOn: Boolean = true
) {
    val isAllSatisfied: Boolean
        get() = isSupportedApi && hasPermissions && isWifiOn && isLocationOn
}

object LinkRequirementsEvaluator {

    fun evaluate(
        context: Context,
        mode: TransferMode,
        role: PreflightRole
    ): LinkRequirementsStatus {
        if (mode == TransferMode.HOTSPOT_5GHZ) {
            return LinkRequirementsStatus(
                isSupportedApi = true,
                hasPermissions = true,
                missingPermissions = emptyList(),
                isWifiOn = true,
                isLocationOn = true
            )
        }

        val isApiSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val missingPerms = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
                missingPerms += Manifest.permission.NEARBY_WIFI_DEVICES
            }
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                missingPerms += Manifest.permission.ACCESS_FINE_LOCATION
            }
        }

        if (role == PreflightRole.Receive) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                missingPerms += Manifest.permission.CAMERA
            }
        }

        val wifiOn = NetworkUtils.isWifiEnabled(context)
        val locationOn = NetworkUtils.isLocationEnabled(context)

        return LinkRequirementsStatus(
            isSupportedApi = isApiSupported,
            hasPermissions = missingPerms.isEmpty(),
            missingPermissions = missingPerms,
            isWifiOn = wifiOn,
            isLocationOn = locationOn
        )
    }
}

@Composable
fun rememberLinkPreflightState(
    mode: TransferMode,
    role: PreflightRole
): LinkRequirementsStatus {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember(mode, role) {
        mutableStateOf(LinkRequirementsEvaluator.evaluate(context, mode, role))
    }

    DisposableEffect(lifecycleOwner, mode, role) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = LinkRequirementsEvaluator.evaluate(context, mode, role)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return status
}

fun launchWifiSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            context.startActivity(Intent(Settings.Panel.ACTION_WIFI))
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        }
    } else {
        runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
    }
}

fun launchLocationSettings(context: Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
}
