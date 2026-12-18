package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Xml
import com.example.model.ExternalIconPackInfo
import org.xmlpull.v1.XmlPullParser

class IconPackManager(private val context: Context) {

    private var cachedPackPackage: String? = null
    private var cachedComponentMap: Map<String, String> = emptyMap()
    private var cachedPackResources: Resources? = null

    fun discoverExternalIconPacks(): List<ExternalIconPackInfo> {
        val pm = context.packageManager
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME"
        )
        val found = linkedMapOf<String, ExternalIconPackInfo>()
        for (action in actions) {
            val intent = Intent(action)
            val resolves = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            for (ri in resolves) {
                val pkg = ri.activityInfo.packageName
                if (!found.containsKey(pkg)) {
                    found[pkg] = ExternalIconPackInfo(
                        packageName = pkg,
                        label = ri.loadLabel(pm).toString()
                    )
                }
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun loadIconFromPack(
        packPackageName: String,
        targetPackage: String,
        targetActivity: String
    ): Drawable? {
        if (packPackageName.startsWith("builtin:") || packPackageName.isBlank()) return null
        ensurePackLoaded(packPackageName)
        val res = cachedPackResources ?: return null
        val componentKey = "ComponentInfo{$targetPackage/$targetActivity}"
        val drawableName = cachedComponentMap[componentKey] ?: return null
        val resId = res.getIdentifier(drawableName, "drawable", packPackageName)
        if (resId == 0) return null
        return runCatching { res.getDrawable(resId, null) }.getOrNull()
    }

    private fun ensurePackLoaded(packPackageName: String) {
        if (cachedPackPackage == packPackageName && cachedPackResources != null) return
        cachedPackPackage = packPackageName
        cachedComponentMap = emptyMap()
        cachedPackResources = null

        val res = runCatching {
            context.packageManager.getResourcesForApplication(packPackageName)
        }.getOrNull() ?: return
        cachedPackResources = res

        val map = mutableMapOf<String, String>()
        val xmlResId = res.getIdentifier("appfilter", "xml", packPackageName)
        if (xmlResId != 0) {
            runCatching {
                val parser = res.getXml(xmlResId)
                parseAppFilter(parser, map)
            }
        } else {
            runCatching {
                res.assets.open("appfilter.xml").use { input ->
                    val parser = Xml.newPullParser()
                    parser.setInput(input, "UTF-8")
                    parseAppFilter(parser, map)
                }
            }
        }
        cachedComponentMap = map
    }

    private fun parseAppFilter(parser: XmlPullParser, out: MutableMap<String, String>) {
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    out[component] = drawable
                }
            }
            eventType = parser.next()
        }
    }
}
