package com.qrlens.dip.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object AppIconManager {

    fun applyIconVariant(context: Context, selected: AppIconVariantOption) {
        val pm = context.packageManager
        val packageName = context.packageName
        runCatching {
            AppIconVariantOption.entries.forEach { variant ->
                val component = ComponentName(packageName, variant.aliasClassName)
                val targetState = if (variant == selected) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                if (pm.getComponentEnabledSetting(component) != targetState) {
                    pm.setComponentEnabledSetting(
                        component,
                        targetState,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
