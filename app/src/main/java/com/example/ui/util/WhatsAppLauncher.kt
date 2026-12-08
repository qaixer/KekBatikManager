package com.example.ui.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.domain.util.WhatsAppLinkBuilder

sealed class WhatsAppLaunchResult {
  data class Launched(val deepLink: String, val targetPackage: String?) : WhatsAppLaunchResult()

  data class WhatsAppUnavailable(val deepLink: String) : WhatsAppLaunchResult()

  data object InvalidPhoneNumber : WhatsAppLaunchResult()
}

object WhatsAppLauncher {
  const val PACKAGE_WHATSAPP = "com.whatsapp"
  const val PACKAGE_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

  fun findInstalledWhatsAppPackages(context: Context): List<String> {
    val pm = context.packageManager
    return listOf(PACKAGE_WHATSAPP, PACKAGE_WHATSAPP_BUSINESS).filter { pkg ->
      isPackageInstalled(pm, pkg)
    }
  }

  /**
   * Opens a WhatsApp chat via Android ACTION_VIEW (`https://wa.me/...`) with [message] pre-filled.
   * Never automatically sends messages; the user reviews and taps Send manually inside WhatsApp.
   */
  fun openChat(
    context: Context,
    e164Phone: String?,
    message: String,
    chooserTitle: String = "Open WhatsApp with",
  ): WhatsAppLaunchResult {
    val deepLink =
      WhatsAppLinkBuilder.buildDeepLink(e164Phone = e164Phone, message = message)
        ?: return WhatsAppLaunchResult.InvalidPhoneNumber

    val installedPackages = findInstalledWhatsAppPackages(context)
    if (installedPackages.isEmpty()) {
      return WhatsAppLaunchResult.WhatsAppUnavailable(deepLink)
    }

    val uri = Uri.parse(deepLink)
    val launchIntent: Intent
    val resolvedTargetPackage: String?

    if (installedPackages.size == 1) {
      resolvedTargetPackage = installedPackages.first()
      launchIntent = Intent(Intent.ACTION_VIEW, uri).setPackage(resolvedTargetPackage)
    } else {
      resolvedTargetPackage = null
      val primaryIntent = Intent(Intent.ACTION_VIEW, uri).setPackage(installedPackages.first())
      val alternateIntent = Intent(Intent.ACTION_VIEW, uri).setPackage(installedPackages[1])
      launchIntent =
        Intent.createChooser(primaryIntent, chooserTitle).apply {
          putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(alternateIntent))
        }
    }

    if (context !is Activity) {
      launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    return try {
      context.startActivity(launchIntent)
      WhatsAppLaunchResult.Launched(deepLink = deepLink, targetPackage = resolvedTargetPackage)
    } catch (_: ActivityNotFoundException) {
      WhatsAppLaunchResult.WhatsAppUnavailable(deepLink)
    } catch (_: SecurityException) {
      WhatsAppLaunchResult.WhatsAppUnavailable(deepLink)
    }
  }

  @Suppress("DEPRECATION")
  private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
      } else {
        pm.getPackageInfo(packageName, 0)
      }
      true
    } catch (_: PackageManager.NameNotFoundException) {
      false
    }
  }
}
