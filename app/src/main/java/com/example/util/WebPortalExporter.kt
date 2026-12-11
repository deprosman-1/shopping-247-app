package com.example.util

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File

object WebPortalExporter {
    private const val PREFS_NAME = "smart_shop_share_prefs"
    private const val KEY_SHARE_MODE = "share_link_mode"
    private const val KEY_CUSTOM_PORTAL_URL = "custom_share_url"
    private const val APP_PACKAGE = "com.aistudio.deprosboutique.kqwmxp"

    const val DEFAULT_LIVE_PORTAL_URL = "https://deprosman-1.github.io/shopping-247-app/"
    const val DEFAULT_GITHUB_APK_RELEASE_URL = "https://github.com/deprosman-1/shopping-247-app/releases/download/v1.0-latest/247-shopping.apk"

    fun normalizeWebUrl(raw: String): String {
        val cleaned = raw.trim().replace("\u200B", "")
        if (cleaned.isBlank() ||
            cleaned.length > 500 ||
            cleaned.contains("<") ||
            cleaned.contains(">") ||
            cleaned.contains("\n") ||
            cleaned.contains("\r") ||
            cleaned.contains("<!DOCTYPE", ignoreCase = true) ||
            cleaned.contains("<html", ignoreCase = true)
        ) {
            return ""
        }
        val extracted = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE).find(cleaned)?.value
        val withScheme = if (!extracted.isNullOrBlank()) {
            extracted.trimEnd('.', ',', ';', ')', ']')
        } else {
            "https://${cleaned.replace(" ", "")}"
        }
        if (withScheme.contains("<") || withScheme.contains(">")) return ""
        // Auto-repair accidental paste typo where 'https' or 'http' got glued onto the end of the domain (e.g. .github.iohttps)
        return withScheme.replace(
            Regex("""(\.(?:github\.io|github\.com|pages\.dev|vercel\.app|com|org|net|io|app|site))https?$""", RegexOption.IGNORE_CASE),
            "$1"
        )
    }

    fun isAiStudioPreviewHost(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("ais-pre-gjs6srxqc2prdx42l343un") ||
            lower.contains("ais-dev-gjs6srxqc2prdx42l343un")
    }

    fun isLegacyDeprecatedHost(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("netlify.app") ||
            lower.contains("netlify.com") ||
            lower.contains("tiiny.site") ||
            lower.contains("tiiny.host")
    }

    fun isDirectApkReleaseUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.endsWith(".apk") || lower.contains("/releases/download/")
    }

    fun suggestGitHubPagesUrlIfRepoDashboard(url: String): String? {
        val cleaned = url.trim()
        val match = Regex("""^https?://(?:www\.)?github\.com/([^/\s?#]+)/([^/\s?#]+)(?:[/?#].*)?$""", RegexOption.IGNORE_CASE)
            .find(cleaned) ?: return null
        val owner = match.groupValues[1]
        val repo = match.groupValues[2].removeSuffix(".git")
        val lowerUrl = cleaned.lowercase()
        val reservedOwners = setOf("new", "settings", "login", "signup", "features", "marketplace", "explore", "topics", "orgs", "apps")
        if (owner.lowercase() in reservedOwners ||
            lowerUrl.contains("/releases/download/") ||
            lowerUrl.endsWith(".apk")
        ) {
            return null
        }
        return "https://${owner.lowercase()}.github.io/${repo}/"
    }

    private fun stripSyncQueryParams(url: String): String {
        val qIdx = url.indexOf('?')
        if (qIdx < 0) return url
        val base = url.substring(0, qIdx)
        val query = url.substring(qIdx + 1)
        val kept = query.split("&").filter { param ->
            val key = param.substringBefore("=").lowercase()
            key.isNotBlank() && key !in setOf("sb_url", "sb_key", "open_app", "web", "ver", "build", "app_ver", "app_build", "product", "pid", "product_id")
        }
        return if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}"
    }

    fun formatVersionLabel(
        versionCode: Int = com.example.BuildConfig.VERSION_CODE,
        versionName: String = com.example.BuildConfig.VERSION_NAME
    ): String {
        val cleanName = versionName.trim().ifBlank { com.example.BuildConfig.VERSION_NAME }
        val cleanCode = versionCode.coerceAtLeast(1)
        return "v$cleanName (Build $cleanCode)"
    }

    /**
     * Stamps the current/latest app version (`ver` and `build`) onto shareable storefront URLs,
     * QR targets, and direct app links so every released build automatically carries up-to-date
     * version metadata across links and scannable QR codes.
     */
    fun buildVersionedShareUrl(
        baseUrl: String,
        sbUrl: String = "",
        sbKey: String = "",
        includeCloudCreds: Boolean = false,
        versionCode: Int = com.example.BuildConfig.VERSION_CODE,
        versionName: String = com.example.BuildConfig.VERSION_NAME
    ): String {
        val cleanBase = baseUrl.trim()
        if (cleanBase.isBlank()) return ""
        val cleanVer = versionName.trim().ifBlank { com.example.BuildConfig.VERSION_NAME }
        val cleanBuild = versionCode.coerceAtLeast(1)
        val encVer = Uri.encode(cleanVer)

        if (cleanBase.startsWith("depros://", ignoreCase = true) ||
            cleanBase.startsWith("deprosboutique://", ignoreCase = true)
        ) {
            val qIdx = cleanBase.indexOf('?')
            val pathPart = if (qIdx >= 0) cleanBase.substring(0, qIdx) else cleanBase
            val existing = if (qIdx >= 0) {
                cleanBase.substring(qIdx + 1).split("&").filter { param ->
                    val key = param.substringBefore("=").lowercase()
                    key.isNotBlank() && key !in setOf("ver", "build")
                }
            } else emptyList()
            val merged = existing + listOf("ver=$encVer", "build=$cleanBuild")
            return "$pathPart?${merged.joinToString("&")}"
        }

        if (isDirectApkReleaseUrl(cleanBase)) {
            return cleanBase
        }

        val baseWithSlash = if (!cleanBase.contains("?") && cleanBase.count { it == '/' } == 2) {
            "$cleanBase/"
        } else {
            cleanBase
        }
        val sep = if (baseWithSlash.contains("?")) "&" else "?"
        val paramsList = mutableListOf(
            "open_app=1",
            "ver=$encVer",
            "build=$cleanBuild"
        )
        if (includeCloudCreds && sbUrl.isNotBlank() && sbKey.isNotBlank()) {
            paramsList.add("sb_url=${Uri.encode(sbUrl.trim())}")
            paramsList.add("sb_key=${Uri.encode(sbKey.trim())}")
        }
        return "${baseWithSlash}${sep}${paramsList.joinToString("&")}"
    }

    /**
     * Normalizes a storefront/share web portal URL:
     * - Repairs scheme & typos
     * - Strips accidental appended sync query params (`sb_url`, `sb_key`, `open_app`, `web`)
     * - Blocks deprecated hosts, AI Studio preview hosts, and bare github.com/new
     * - Auto-converts any GitHub repository dashboard URL (`https://github.com/USER/REPO`) into
     *   its live GitHub Pages storefront URL (`https://user.github.io/REPO/`) so WhatsApp shares
     *   never open a GitHub code dashboard.
     */
    fun normalizePortalUrl(raw: String): String {
        val normalized = normalizeWebUrl(raw)
        if (normalized.isBlank()) return ""
        val withoutSyncParams = stripSyncQueryParams(normalized)
        if (isAiStudioPreviewHost(withoutSyncParams) || isLegacyDeprecatedHost(withoutSyncParams)) {
            return ""
        }
        if (withoutSyncParams.equals("https://github.com", ignoreCase = true) ||
            withoutSyncParams.equals("https://github.com/", ignoreCase = true) ||
            withoutSyncParams.equals("https://github.com/new", ignoreCase = true)
        ) {
            return ""
        }
        val githubPages = suggestGitHubPagesUrlIfRepoDashboard(withoutSyncParams)
        if (githubPages != null) {
            return githubPages
        }
        return withoutSyncParams
    }

    /**
     * Normalizes an APK update/download URL: preserves direct `.apk` / `/releases/download/` URLs,
     * while auto-converting accidental GitHub repository dashboard URLs into GitHub Pages URLs
     * and stripping legacy/preview hosts.
     */
    fun normalizeApkOrPortalUrl(raw: String): String {
        val normalized = normalizeWebUrl(raw)
        if (normalized.isBlank()) return ""
        if (isDirectApkReleaseUrl(normalized)) return normalized
        return normalizePortalUrl(normalized)
    }

    fun getSavedCustomPortalUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CUSTOM_PORTAL_URL, "") ?: ""
        if (raw.isBlank()) return ""
        val clean = normalizePortalUrl(raw)
        val sanitized = if (isDirectApkReleaseUrl(clean)) "" else clean
        if (sanitized != raw.trim()) {
            prefs.edit().putString(KEY_CUSTOM_PORTAL_URL, sanitized).apply()
        }
        return sanitized
    }

    fun saveCustomPortalUrl(context: Context, rawUrl: String) {
        val cleanToSave = normalizePortalUrl(rawUrl).let {
            if (isDirectApkReleaseUrl(it)) "" else it
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit().putString(KEY_CUSTOM_PORTAL_URL, cleanToSave)
        if (cleanToSave.isNotBlank()) {
            editor.putInt(KEY_SHARE_MODE, 2)
        }
        editor.apply()
    }

    fun purgeLegacyApkUrlPref(context: Context) {
        val sharePrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val shareEditor = sharePrefs.edit().remove("custom_apk_download_url")
        val savedCustom = sharePrefs.getString(KEY_CUSTOM_PORTAL_URL, "") ?: ""
        if (savedCustom.isNotBlank()) {
            val cleanedCustom = normalizePortalUrl(savedCustom).let {
                if (isDirectApkReleaseUrl(it)) "" else it
            }
            if (cleanedCustom != savedCustom) {
                if (cleanedCustom.isBlank()) {
                    shareEditor.remove(KEY_CUSTOM_PORTAL_URL)
                } else {
                    shareEditor.putString(KEY_CUSTOM_PORTAL_URL, cleanedCustom)
                }
            }
        }
        shareEditor.apply()

        val adminPrefs = context.getSharedPreferences("depros_admin_settings", Context.MODE_PRIVATE)
        val savedApk = adminPrefs.getString("apk_download_url", "") ?: ""
        if (savedApk.isNotBlank()) {
            val cleanedApk = normalizeApkOrPortalUrl(savedApk)
            if (cleanedApk != savedApk) {
                adminPrefs.edit().putString("apk_download_url", cleanedApk).apply()
            }
        }
    }

    /**
     * Appends `web=1` (and strips `open_app`) on HTTP(S) portal URLs so opening the
     * Live Storefront in an external browser (e.g., to download a new APK update or preview)
     * never bounces straight back into the same old installed Android app.
     */
    fun withStayOnWebParam(url: String): String {
        val clean = normalizeWebUrl(url)
        if (clean.isBlank()) return ""
        if (isDirectApkReleaseUrl(clean)) return clean
        val qIdx = clean.indexOf('?')
        val base = if (qIdx >= 0) clean.substring(0, qIdx) else clean
        val baseWithSlash = if (!base.contains("?") && base.count { it == '/' } == 2) "$base/" else base
        val keptParams = if (qIdx >= 0) {
            clean.substring(qIdx + 1).split("&").filter { param ->
                val key = param.substringBefore("=").lowercase()
                key.isNotBlank() && key != "open_app" && key != "web"
            }
        } else {
            emptyList()
        }
        val finalParams = keptParams + "web=1"
        return "$baseWithSlash?${finalParams.joinToString("&")}"
    }

    /**
     * Opens an HTTP/HTTPS URL strictly inside an external web browser (Chrome, Samsung Browser,
     * Firefox, Opera, Edge, etc.), explicitly excluding this app's own MainActivity so Android
     * deep-link filters NEVER hijack an APK Update or Live Storefront request back into the app.
     */
    fun openInExternalBrowserOnly(
        context: Context,
        url: String,
        forceStayOnWebIfPortal: Boolean = true
    ) {
        val rawNorm = normalizeApkOrPortalUrl(url).ifBlank { normalizeWebUrl(url) }
        if (rawNorm.isBlank()) return
        val target = if (forceStayOnWebIfPortal && !isDirectApkReleaseUrl(rawNorm)) {
            withStayOnWebParam(rawNorm)
        } else {
            rawNorm
        }
        val targetUri = Uri.parse(target)
        try {
            val probeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://deprosman-1.github.io/")).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            @Suppress("DEPRECATION")
            val browserMatches = context.packageManager.queryIntentActivities(
                probeIntent,
                PackageManager.MATCH_DEFAULT_ONLY
            ).filter { info ->
                val pkg = info.activityInfo?.packageName.orEmpty()
                pkg.isNotBlank() &&
                    pkg != context.packageName &&
                    pkg != APP_PACKAGE &&
                    pkg != "android"
            }
            val preferredPackages = listOf(
                "com.android.chrome",
                "com.sec.android.app.sbrowser",
                "com.brave.browser",
                "com.microsoft.emmx",
                "com.opera.browser",
                "com.opera.mini.native",
                "org.mozilla.firefox"
            )
            val chosenBrowserPkg = preferredPackages.firstOrNull { pref ->
                browserMatches.any { it.activityInfo?.packageName == pref }
            } ?: browserMatches.firstOrNull()?.activityInfo?.packageName

            if (!chosenBrowserPkg.isNullOrBlank()) {
                val directBrowserIntent = Intent(Intent.ACTION_VIEW, targetUri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    `package` = chosenBrowserPkg
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(directBrowserIntent)
                return
            }

            val baseIntent = Intent(Intent.ACTION_VIEW, targetUri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(baseIntent, "Open in Web Browser").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    putExtra(
                        Intent.EXTRA_EXCLUDE_COMPONENTS,
                        arrayOf(
                            ComponentName(context.packageName, "com.example.MainActivity"),
                            ComponentName(APP_PACKAGE, "com.example.MainActivity")
                        )
                    )
                }
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open external browser: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun openExternalUrl(context: Context, url: String) {
        val trimmed = url.trim()
        if (trimmed.startsWith("depros://", ignoreCase = true) ||
            trimmed.startsWith("deprosboutique://", ignoreCase = true)
        ) {
            openSingleClickLinkOrQr(context, trimmed)
            return
        }
        openInExternalBrowserOnly(context, trimmed, forceStayOnWebIfPortal = true)
    }

    /**
     * Opens any App Link (`depros://`, `deprosboutique://`) or Store Web / QR link on a SINGLE click
     * without chooser prompts or forcing `?web=1` redirects.
     */
    fun openSingleClickLinkOrQr(context: Context, rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        return if (trimmed.startsWith("depros://", ignoreCase = true) ||
            trimmed.startsWith("deprosboutique://", ignoreCase = true)
        ) {
            try {
                val directAppIntent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                    `package` = context.packageName
                    addFlags(
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_NEW_TASK
                    )
                }
                context.startActivity(directAppIntent)
                true
            } catch (_: Exception) {
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    true
                } catch (e: Exception) {
                    Toast.makeText(context, "Could not open app link: ${e.message}", Toast.LENGTH_SHORT).show()
                    false
                }
            }
        } else {
            openInExternalBrowserOnly(context, trimmed, forceStayOnWebIfPortal = false)
            true
        }
    }

    /**
     * Builds a complete, standalone, mobile-friendly HTTPS-ready `index.html` storefront & deep-link page
     * with the store's Supabase URL & Publishable Key baked directly inside.
     * Hosting this single `index.html` on GitHub Pages creates a live 200 OK web address that never returns 404.
     */
    fun buildStorePortalHtml(
        sbUrl: String,
        sbKey: String,
        storeName: String = "Shoppapp",
        storePhone: String = "",
        storeAddress: String = "",
        storeEmail: String = "",
        apkDownloadUrl: String = "",
        appVersionName: String = com.example.BuildConfig.VERSION_NAME,
        appVersionCode: Int = com.example.BuildConfig.VERSION_CODE
    ): String {
        val escapedSbUrl = JSONObject.quote(sbUrl.trim())
        val escapedSbKey = JSONObject.quote(sbKey.trim())
        val escapedPkg = JSONObject.quote(APP_PACKAGE)
        val cleanVerName = appVersionName.trim().ifBlank { com.example.BuildConfig.VERSION_NAME }
        val cleanVerCode = appVersionCode.coerceAtLeast(1)
        val escapedVerName = JSONObject.quote(cleanVerName)
        val rawApkNorm = normalizeWebUrl(apkDownloadUrl)
        val cleanApkUrl = if (isDirectApkReleaseUrl(rawApkNorm)) {
            rawApkNorm
        } else {
            DEFAULT_GITHUB_APK_RELEASE_URL
        }
        val escapedApkUrl = JSONObject.quote(cleanApkUrl)
        val cleanStoreName = storeName.trim().ifBlank { "Shoppapp" }
        val safeHtmlName = cleanStoreName
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val safeHtmlVersion = cleanVerName
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val contactParts = listOfNotNull(
            storePhone.trim().takeIf { it.isNotBlank() }?.let { "📞 $it" },
            storeAddress.trim().takeIf { it.isNotBlank() }?.let { "📍 $it" }
        ).joinToString(" • ").ifBlank { "Real-Time Cloud Storefront" }
        val safeHtmlContact = contactParts
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        return """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, viewport-fit=cover" />
  <meta name="theme-color" content="#064E3B" />
  <meta name="apple-mobile-web-app-capable" content="yes" />
  <meta name="apple-mobile-web-app-status-bar-style" content="black-translucent" />
  <meta name="apple-mobile-web-app-title" content="$safeHtmlName" />
  <title>$safeHtmlName — Live Storefront, Paystack Checkout, Pre-Orders & Order Tracking</title>
  <link rel="manifest" id="pwaManifestLink" href="" />
  <style>
    :root {
      --bg: #052E16;
      --card: rgba(6, 78, 59, 0.94);
      --card-soft: rgba(4, 120, 87, 0.55);
      --border: rgba(74, 222, 128, 0.42);
      --green: #16A34A;
      --accent: #22C55E;
      --amber: #F59E0B;
      --danger: #EF4444;
      --text: #FFFFFF;
      --muted: rgba(255, 255, 255, 0.82);
    }
    * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; -webkit-tap-highlight-color: transparent; }
    html, body { max-width: 100%; overflow-x: hidden; }
    img { max-width: 100%; height: auto; }
    body {
      background: radial-gradient(circle at top right, #15803D 0%, #064E3B 48%, #052E16 100%);
      color: #FFFFFF;
      min-height: 100vh;
      padding: max(14px, env(safe-area-inset-top)) max(10px, env(safe-area-inset-right)) max(96px, calc(76px + env(safe-area-inset-bottom))) max(10px, env(safe-area-inset-left));
    }
    .wrap { max-width: 960px; width: 100%; margin: 0 auto; min-width: 0; }
    .offline-banner {
      display: none;
      background: #B91C1C;
      color: #FFFFFF;
      padding: 12px 16px;
      border-radius: 14px;
      margin-bottom: 14px;
      font-weight: 800;
      font-size: 14px;
      text-align: center;
      border: 1px solid rgba(255, 255, 255, 0.35);
    }
    .offline-banner.show { display: block; }
    .hero {
      background: var(--card);
      border: 1.5px solid var(--border);
      border-radius: 22px;
      padding: 20px 16px;
      text-align: center;
      box-shadow: 0 20px 50px rgba(0, 0, 0, 0.35);
      margin-bottom: 14px;
    }
    .pill {
      display: inline-block;
      background: rgba(22, 163, 74, 0.38);
      border: 1px solid rgba(255, 255, 255, 0.45);
      color: #FFFFFF;
      font-size: 12px;
      font-weight: 800;
      padding: 5px 12px;
      border-radius: 999px;
      margin-bottom: 8px;
      word-break: break-word;
    }
    h1 { font-size: 26px; font-weight: 900; letter-spacing: 0.6px; margin-bottom: 4px; color: #FFFFFF; }
    .sub { color: var(--muted); font-size: 14px; font-weight: 600; margin-bottom: 14px; overflow-wrap: anywhere; }
    .actions {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(200px, 100%), 1fr));
      gap: 8px;
      margin-top: 10px;
    }
    .btn {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      min-height: 46px;
      padding: 11px 14px;
      border-radius: 13px;
      border: none;
      font-size: 14px;
      font-weight: 800;
      color: #FFFFFF;
      text-decoration: none;
      text-align: center;
      cursor: pointer;
      transition: transform 0.12s ease, opacity 0.12s ease;
      overflow-wrap: anywhere;
    }
    .btn:active { transform: scale(0.98); }
    .btn:disabled { opacity: 0.55; cursor: not-allowed; }
    .btn-cyan { background: linear-gradient(135deg, #22C55E, #15803D); }
    .btn-green { background: linear-gradient(135deg, #10B981, #047857); }
    .btn-gold { background: linear-gradient(135deg, #D97706, #B45309); }
    .btn-dark { background: rgba(255, 255, 255, 0.14); border: 1px solid rgba(255, 255, 255, 0.3); }
    .btn-wish { background: rgba(255, 255, 255, 0.10); border: 1px solid rgba(255, 255, 255, 0.28); color: #FFFFFF; }
    .btn-wish.saved { background: rgba(239, 68, 68, 0.26); border-color: #F87171; color: #FECACA; }
    .btn-sm { min-height: 38px; padding: 8px 12px; font-size: 13px; border-radius: 10px; }
    .status-note {
      margin-top: 12px;
      padding: 11px 13px;
      border-radius: 12px;
      background: rgba(22, 163, 74, 0.22);
      border: 1px solid rgba(255, 255, 255, 0.28);
      font-size: 13px;
      color: #FFFFFF;
      line-height: 1.5;
      text-align: left;
      overflow-wrap: anywhere;
    }
    .tabs {
      display: grid;
      grid-template-columns: repeat(5, minmax(0, 1fr));
      gap: 8px;
      margin-bottom: 14px;
      position: sticky;
      top: max(6px, env(safe-area-inset-top));
      z-index: 20;
      background: rgba(5, 46, 22, 0.92);
      backdrop-filter: blur(10px);
      padding: 8px;
      border-radius: 16px;
      border: 1px solid var(--border);
    }
    .tab-btn {
      min-height: 44px;
      padding: 8px 6px;
      border-radius: 11px;
      border: none;
      background: transparent;
      color: var(--muted);
      font-size: 13px;
      font-weight: 800;
      cursor: pointer;
    }
    .tab-btn.active {
      background: linear-gradient(135deg, #22C55E, #15803D);
      color: #FFFFFF;
      box-shadow: 0 4px 12px rgba(22, 163, 74, 0.4);
    }
    .panel { display: none; }
    .panel.active { display: block; }
    .card {
      background: var(--card);
      border: 1px solid rgba(255, 255, 255, 0.22);
      border-radius: 20px;
      padding: 16px;
      margin-bottom: 14px;
    }
    .card-head {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 12px;
    }
    .card-head h2 { font-size: 18px; font-weight: 900; color: #FFFFFF; }
    .input, .select, .textarea {
      width: 100%;
      min-height: 44px;
      padding: 10px 13px;
      border-radius: 12px;
      border: 1px solid rgba(255, 255, 255, 0.32);
      background: rgba(5, 46, 22, 0.9);
      color: #FFFFFF;
      font-size: 15px;
      outline: none;
    }
    .textarea { min-height: 88px; resize: vertical; }
    .input::placeholder, .textarea::placeholder { color: rgba(255, 255, 255, 0.65); }
    .search { max-width: 340px; }
    .cats {
      display: flex;
      gap: 8px;
      overflow-x: auto;
      padding-bottom: 8px;
      margin-bottom: 12px;
      scrollbar-width: none;
    }
    .cats::-webkit-scrollbar { display: none; }
    .cat-chip {
      flex: 0 0 auto;
      padding: 8px 14px;
      border-radius: 999px;
      border: 1px solid rgba(255, 255, 255, 0.3);
      background: rgba(255, 255, 255, 0.08);
      color: #FFFFFF;
      font-size: 13px;
      font-weight: 700;
      cursor: pointer;
    }
    .cat-chip.active { background: #22C55E; border-color: #4ADE80; color: #052E16; font-weight: 900; }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(175px, 100%), 1fr));
      gap: 12px;
    }
    .prod {
      background: var(--card-soft);
      border: 1px solid rgba(255, 255, 255, 0.22);
      border-radius: 16px;
      overflow: hidden;
      display: flex;
      flex-direction: column;
    }
    .prod img {
      width: 100%;
      height: 150px;
      object-fit: cover;
      background: #052E16;
      display: block;
      cursor: pointer;
    }
    .prod-body { padding: 11px; flex: 1; display: flex; flex-direction: column; justify-content: space-between; gap: 8px; }
    .prod-actions { display: flex; flex-direction: column; gap: 6px; }
    .prod-cat { font-size: 11px; color: #A7F3D0; font-weight: 800; text-transform: uppercase; margin-bottom: 2px; }
    .prod-title { font-size: 14px; color: #FFFFFF; font-weight: 800; line-height: 1.3; margin-bottom: 4px; overflow-wrap: anywhere; cursor: pointer; }
    .prod-price { font-size: 15px; font-weight: 900; color: #FDE68A; }
    .prod-old { font-size: 12px; color: rgba(255, 255, 255, 0.6); text-decoration: line-through; margin-left: 6px; }
    .qr-card {
      background: rgba(5, 46, 22, 0.9);
      border: 1.5px solid rgba(56, 189, 248, 0.45);
      border-radius: 18px;
      padding: 14px;
      margin-bottom: 14px;
    }
    .qr-layout {
      display: flex;
      flex-wrap: wrap;
      gap: 14px;
      align-items: center;
      justify-content: center;
    }
    .qr-canvas-wrap {
      background: #FFFFFF;
      border-radius: 14px;
      padding: 8px;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      box-shadow: 0 8px 20px rgba(0, 0, 0, 0.32);
    }
    .qr-meta {
      flex: 1 1 230px;
      min-width: 0;
    }
    .qr-url-box {
      font-family: monospace;
      font-size: 11px;
      color: #A7F3D0;
      background: rgba(0, 0, 0, 0.28);
      border: 1px solid rgba(255, 255, 255, 0.16);
      border-radius: 10px;
      padding: 8px 10px;
      word-break: break-all;
      margin: 8px 0;
      max-height: 62px;
      overflow-y: auto;
    }
    .field-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(220px, 100%), 1fr)); gap: 10px; margin-bottom: 10px; }
    .label { display: block; font-size: 12px; font-weight: 800; color: #A7F3D0; margin-bottom: 5px; }
    .cart-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 10px;
      padding: 12px;
      border-radius: 14px;
      background: rgba(5, 46, 22, 0.72);
      border: 1px solid rgba(255, 255, 255, 0.18);
      margin-bottom: 10px;
      flex-wrap: wrap;
    }
    .qty-box { display: flex; align-items: center; gap: 8px; }
    .qty-btn {
      width: 34px; height: 34px; border-radius: 9px; border: 1px solid rgba(255,255,255,0.3);
      background: rgba(255,255,255,0.14); color: #FFFFFF; font-size: 16px; font-weight: 900; cursor: pointer;
    }
    .summary-box {
      padding: 14px;
      border-radius: 14px;
      background: rgba(22, 163, 74, 0.22);
      border: 1px solid var(--border);
      margin: 12px 0;
    }
    .order-card {
      padding: 14px;
      border-radius: 14px;
      background: rgba(5, 46, 22, 0.78);
      border: 1px solid rgba(255, 255, 255, 0.22);
      margin-top: 10px;
    }
    .badge {
      display: inline-block;
      padding: 4px 10px;
      border-radius: 999px;
      font-size: 11px;
      font-weight: 900;
      background: #15803D;
      color: #FFFFFF;
    }
    .badge-warn { background: #B45309; }
    .badge-ok { background: #16A34A; }
    .modal-backdrop {
      display: none;
      position: fixed;
      inset: 0;
      background: rgba(0, 0, 0, 0.76);
      z-index: 60;
      align-items: center;
      justify-content: center;
      padding: 16px;
    }
    .modal-backdrop.open { display: flex; }
    .modal {
      background: #064E3B;
      border: 1.5px solid var(--border);
      border-radius: 20px;
      max-width: 480px;
      width: 100%;
      max-height: 88vh;
      overflow-y: auto;
      padding: 18px;
      color: #FFFFFF;
    }
    .floating-cart {
      display: none;
      position: fixed;
      left: 50%;
      transform: translateX(-50%);
      bottom: max(14px, env(safe-area-inset-bottom));
      z-index: 40;
      width: calc(100% - 24px);
      max-width: 520px;
      background: linear-gradient(135deg, #22C55E, #15803D);
      color: #FFFFFF;
      border: 1.5px solid rgba(255,255,255,0.45);
      border-radius: 16px;
      padding: 12px 16px;
      font-weight: 900;
      font-size: 15px;
      box-shadow: 0 12px 28px rgba(0,0,0,0.45);
      cursor: pointer;
      justify-content: space-between;
      align-items: center;
    }
    .floating-cart.show { display: flex; }
    .empty { text-align: center; padding: 26px 12px; color: var(--muted); font-size: 14px; }
    .msg-banner {
      display: none;
      padding: 12px 14px;
      border-radius: 12px;
      margin-bottom: 12px;
      font-size: 13px;
      font-weight: 700;
      line-height: 1.45;
      overflow-wrap: anywhere;
    }
    .msg-banner.ok { display: block; background: rgba(22, 163, 74, 0.35); border: 1px solid #4ADE80; }
    .msg-banner.err { display: block; background: rgba(220, 38, 38, 0.35); border: 1px solid #FCA5A5; }
    .foot { text-align: center; margin-top: 18px; font-size: 13px; color: var(--muted); }

    @media (max-width: 639px) {
      .search { max-width: 100%; }
      .grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
      .prod img { height: 135px; }
      .tabs { gap: 6px; padding: 6px; }
      .tab-btn { font-size: 11.5px; padding: 6px 4px; }
    }
    @media (max-width: 480px) {
      .tabs { grid-template-columns: repeat(3, minmax(0, 1fr)); }
    }
    @media (max-width: 390px) {
      .grid { grid-template-columns: minmax(0, 1fr); }
    }
  </style>
</head>
<body>
  <div id="oneTapOpenStrip" style="display:none;position:sticky;top:0;z-index:95;background:linear-gradient(90deg,#0EA5E9,#16A34A);color:#FFFFFF;padding:10px 14px;box-shadow:0 4px 16px rgba(0,0,0,0.45);border-bottom:1.5px solid rgba(255,255,255,0.5);">
    <div style="max-width:1040px;margin:0 auto;display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;">
      <a id="oneTapOpenBannerLink" href="#" style="flex:1;min-width:200px;color:#FFFFFF;text-decoration:none;font-weight:900;font-size:13.5px;display:flex;align-items:center;gap:8px;">
        <span>🔗⚡ Tap Once to Open $safeHtmlName App Instantly &rarr;</span>
      </a>
      <button type="button" onclick="document.getElementById('oneTapOpenStrip').style.display='none'" style="background:rgba(0,0,0,0.28);color:#FFFFFF;border:1px solid rgba(255,255,255,0.35);border-radius:8px;padding:4px 10px;font-weight:900;font-size:12px;cursor:pointer;">✕</button>
    </div>
  </div>
  <div class="wrap">
    <div id="offlineBanner" class="offline-banner">
      ⚠️ No Internet Connection — Reconnect to browse live stock, complete Paystack checkout, or track orders.
    </div>

    <div class="hero">
      <div class="pill">✅ $safeHtmlName • v$safeHtmlVersion (Build $cleanVerCode) • ANDROID &amp; IPHONE LIVE STOREFRONT</div>
      <h1>$safeHtmlName</h1>
      <div class="sub">Shop Live Catalog, Pay Securely via Paystack, Submit Pre-Orders &amp; Track Delivery on Any Phone</div>

      <div class="actions">
        <a id="openAppBtn" href="#" class="btn btn-cyan">⚡ Open $safeHtmlName App &amp; Connect</a>
        <button id="copySyncBtn" class="btn btn-green" onclick="copySyncLink()">📋 Copy Store Sync Link</button>
        <a id="downloadApkBtn" href="#" class="btn btn-gold" style="display:none;">⬇️ Download Android APK (v$safeHtmlVersion • Build $cleanVerCode)</a>
        <button id="installWebBtn" class="btn btn-dark" onclick="installWebApp()">📱 Add to Home Screen</button>
      </div>

      <div class="status-note" id="syncStatusNote">
        📱 <strong>iPhone (Safari) Users:</strong> Tap <strong>Share (⬆️)</strong> in Safari &rarr; <strong>Add to Home Screen</strong> to install $safeHtmlName on your iPhone, and shop, pay with Paystack, pre-order, or track orders below.<br/>
        🤖 <strong>Android Users:</strong> Tap <strong>Open $safeHtmlName App &amp; Connect</strong> above or shop directly here in your browser!
      </div>
    </div>

    <div id="globalAlert" class="msg-banner"></div>

    <div id="customerCredentialsPanel" class="card" style="padding:14px 16px;margin-bottom:12px;border-color:rgba(245,158,11,0.55);background:rgba(5,46,22,0.92);">
      <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
        <div style="min-width:0;flex:1;">
          <div style="font-size:11px;font-weight:900;letter-spacing:0.6px;color:#FDE68A;text-transform:uppercase;margin-bottom:4px;">
            👤 Permanent Customer Credentials
          </div>
          <div id="savedCredentialsSummary" style="font-size:13px;font-weight:700;color:#FFFFFF;line-height:1.4;word-break:break-word;">
            Tap Edit to save your Name, Phone Number &amp; Delivery Address permanently.
          </div>
        </div>
        <button id="toggleCredEditBtn" type="button" class="btn btn-gold btn-sm" onclick="toggleCredentialsEditor()">✏️ Edit</button>
      </div>
      <div id="credentialsEditorForm" style="display:none;margin-top:12px;border-top:1px solid rgba(255,255,255,0.16);padding-top:12px;">
        <div class="field-grid">
          <div>
            <label class="label" for="credName">Full Name *</label>
            <input class="input" id="credName" placeholder="e.g. Chinedu Okafor" />
          </div>
          <div>
            <label class="label" for="credPhone">Phone Number (WhatsApp) *</label>
            <input class="input" id="credPhone" type="tel" placeholder="e.g. 08012345678" />
          </div>
        </div>
        <div style="margin-bottom:10px;">
          <label class="label" for="credAddress">Delivery Address (Street, City, State) *</label>
          <input class="input" id="credAddress" placeholder="e.g. 14 Admiralty Way, Lekki Phase 1, Lagos" />
        </div>
        <button id="saveCredentialsBtn" type="button" class="btn btn-green btn-sm" style="width:100%;" onclick="savePermanentCredentialsForm()">
          💾 Save Customer Credentials Permanently
        </button>
      </div>
    </div>

    <nav class="tabs" aria-label="Storefront Sections">
      <button class="tab-btn active" data-tab="shop" onclick="switchTab('shop')">🛍️ Shop</button>
      <button class="tab-btn" data-tab="wishlist" onclick="switchTab('wishlist')">❤️ Wishlist (<span id="wishlistTabCount">0</span>)</button>
      <button class="tab-btn" data-tab="cart" onclick="switchTab('cart')">🛒 Cart (<span id="cartTabCount">0</span>)</button>
      <button class="tab-btn" data-tab="track" onclick="switchTab('track')">📦 Track</button>
      <button class="tab-btn" data-tab="preorder" onclick="switchTab('preorder')">✨ Pre-Order</button>
    </nav>

    <section id="panel-shop" class="panel active">
      <div class="card">
        <div class="card-head">
          <h2>🛍️ Live Storefront Catalog</h2>
          <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;flex:1;justify-content:flex-end;">
            <input class="input search" id="searchBox" type="search" placeholder="Search shoes, clothes, gadgets..." oninput="renderProducts()" />
            <button id="toggleCatalogQrBtn" type="button" class="btn btn-dark btn-sm" onclick="toggleCatalogQrCard()">📱 Catalog QR</button>
          </div>
        </div>
        <div id="catalogQrCard" class="qr-card">
          <div class="qr-layout">
            <div class="qr-canvas-wrap">
              <canvas id="catalogQrCanvas" width="210" height="210" style="cursor:pointer;" title="Tap QR code to open in 1 click" aria-label="Dynamic Catalog QR Code" onclick="openCatalogQrSingleClick()"></canvas>
            </div>
            <div class="qr-meta">
              <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px;">
                <span style="font-size:14px;font-weight:900;color:#FFFFFF;">📱 Dynamic Catalog QR Code</span>
                <span id="catalogQrScope" class="badge badge-ok">All Products</span>
              </div>
              <div style="font-size:12px;color:#E2E8F0;line-height:1.4;">
                Tap the QR code or link once to open directly on 1 click, or scan with any camera! Updates automatically as you change category or search.
              </div>
              <div id="catalogQrUrlPreview" class="qr-url-box" style="cursor:pointer;text-decoration:underline;" title="Tap link to open in 1 click" onclick="openCatalogQrSingleClick()"></div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;">
                <button id="openCatalogQrLinkBtn" type="button" class="btn btn-primary btn-sm" onclick="openCatalogQrSingleClick()">⚡ Open Link</button>
                <button id="copyCatalogQrLinkBtn" type="button" class="btn btn-cyan btn-sm" onclick="copyCatalogQrLink()">📋 Copy Catalog Link</button>
                <button id="downloadCatalogQrBtn" type="button" class="btn btn-gold btn-sm" onclick="downloadCatalogQrPoster()">🖼️ Save QR Poster</button>
                <button id="shareCatalogQrWaBtn" type="button" class="btn btn-green btn-sm" onclick="shareCatalogOnWhatsApp()">💬 Share</button>
              </div>
            </div>
          </div>
        </div>
        <div id="categoryChips" class="cats"></div>
        <div id="catalogContainer" class="empty">Connecting to live store inventory...</div>
        <div id="catalogLoadMoreBox" style="display:none;text-align:center;margin-top:16px;">
          <button id="loadMoreProductsBtn" type="button" class="btn btn-cyan" onclick="loadMoreCatalogProducts()">⬇️ Load More Products</button>
        </div>
      </div>
    </section>

    <section id="panel-wishlist" class="panel">
      <div class="card">
        <div class="card-head">
          <h2>❤️ Saved Wishlist Items</h2>
          <button class="btn btn-dark btn-sm" onclick="clearWishlist()">Clear Wishlist</button>
        </div>
        <div id="wishlistContainer" class="empty">Your wishlist is empty. Tap &ldquo;Add to Wishlist&rdquo; on any product card!</div>
      </div>
    </section>

    <section id="panel-cart" class="panel">
      <div class="card">
        <div class="card-head">
          <h2>🛒 Your Shopping Cart</h2>
          <button class="btn btn-dark btn-sm" onclick="clearCart()">Clear Cart</button>
        </div>
        <div id="cartItemsContainer"></div>
        <div id="checkoutSection" style="display:none;">
          <div class="summary-box">
            <div style="display:flex;justify-content:space-between;font-weight:900;font-size:17px;">
              <span>Total Payable:</span>
              <span id="cartTotalText">₦0</span>
            </div>
            <div style="font-size:12px;color:#A7F3D0;margin-top:4px;">Instant sync to $safeHtmlName Admin &amp; verified Paystack checkout</div>
            <div id="webSplitBanner" style="display:none;margin-top:6px;font-size:11.5px;color:#FDE68A;font-weight:700;"></div>
          </div>

          <div class="status-note" id="officialPaymentAccountsNote" style="margin-bottom:12px;">
            <strong>Official Paystack Payment Channels:</strong> Pay via <strong>Paystack One-Time Account</strong>, <strong>Paystack Gateway</strong> (Debit/Credit Cards: Mastercard, Verve, Visa; Bank Transfer; USSD; OPay), or <strong>OPay (via Paystack 1-Time Account)</strong>. All confirmed payments are protected in 24-hour Escrow and card details are encrypted via Paystack PCI-DSS Level 1 HTTPS/TLS.
          </div>

          <div class="field-grid">
            <div>
              <label class="label" for="coName">Full Name *</label>
              <input class="input" id="coName" placeholder="e.g. Chinedu Okafor" oninput="syncPermanentCustomerCredentials('co')" />
            </div>
            <div>
              <label class="label" for="coPhone">Phone Number (WhatsApp) *</label>
              <input class="input" id="coPhone" type="tel" placeholder="e.g. 08012345678" oninput="syncPermanentCustomerCredentials('co')" />
            </div>
            <div>
              <label class="label" for="coPayment">Payment Method *</label>
              <select class="select" id="coPayment" onchange="toggleTransferHint()">
                <option value="PAYSTACK">Paystack One-Time Account &amp; Gateway (Card • Transfer • USSD • OPay)</option>
                <option value="OPAY">OPay (via Paystack One-Time Account)</option>
              </select>
            </div>
            <div id="paystackModeRow">
              <label class="label" for="coPaystackMode">Paystack Channel Mode</label>
              <select class="select" id="coPaystackMode">
                <option value="ALL_CHANNELS">All Channels (Card + Bank + Transfer + USSD + OPay)</option>
                <option value="CARD_ONLY">Debit / Credit Card Only (Mastercard / Verve / Visa)</option>
                <option value="CARD_AND_TRANSFER">Card + Bank Transfer Only</option>
              </select>
            </div>
          </div>

          <div style="margin-bottom:10px;">
            <label class="label" for="coAddress">Delivery Address (Street, City, State) *</label>
            <input class="input" id="coAddress" placeholder="e.g. 14 Admiralty Way, Lekki Phase 1, Lagos" oninput="syncPermanentCustomerCredentials('co')" />
          </div>

          <div id="transferSenderRow" style="display:none;margin-bottom:10px;">
            <label class="label" for="coSender">Sender Account Name / Transfer Reference</label>
            <input class="input" id="coSender" placeholder="Name on bank transfer or reference ID" />
          </div>

          <button id="placeOrderBtn" class="btn btn-cyan" style="width:100%;" onclick="submitCheckout()">
            🔒 Complete Checkout &amp; Pay Now
          </button>
        </div>
      </div>
    </section>

    <section id="panel-track" class="panel">
      <div class="card">
        <div class="card-head">
          <h2>📦 Live Order Tracking</h2>
        </div>
        <div class="field-grid">
          <div>
            <label class="label" for="trackQuery">Phone Number or Order ID</label>
            <input class="input" id="trackQuery" placeholder="e.g. 08012345678 or ORD-..." />
          </div>
          <div style="display:flex;align-items:flex-end;">
            <button id="trackSearchBtn" class="btn btn-cyan" style="width:100%;" onclick="trackOrders()">🔍 Track My Orders</button>
          </div>
        </div>
        <div id="trackResults" class="empty">Enter your phone number or Order ID above to view real-time status &mdash; all customer data is encrypted &amp; well secured.</div>
      </div>
    </section>

    <section id="panel-preorder" class="panel">
      <div class="card">
        <div class="card-head">
          <h2>✨ Request Custom Pre-Order</h2>
        </div>
        <p style="font-size:13px;color:#A7F3D0;margin-bottom:12px;">
          Can't find your exact brand, size, or model? Send a pre-order request straight to $safeHtmlName Admin!
        </p>
        <div class="field-grid">
          <div>
            <label class="label" for="poName">Your Full Name *</label>
            <input class="input" id="poName" placeholder="e.g. Amina Bello" oninput="syncPermanentCustomerCredentials('po')" />
          </div>
          <div>
            <label class="label" for="poPhone">Your Phone Number *</label>
            <input class="input" id="poPhone" type="tel" placeholder="e.g. 08099887766" oninput="syncPermanentCustomerCredentials('po')" />
          </div>
          <div>
            <label class="label" for="poProduct">Product Name *</label>
            <input class="input" id="poProduct" placeholder="e.g. Air Jordan 4 Retro Military Blue" />
          </div>
          <div>
            <label class="label" for="poBrand">Preferred Brand</label>
            <input class="input" id="poBrand" placeholder="e.g. Nike, Gucci, Apple" />
          </div>
          <div>
            <label class="label" for="poCategory">Category</label>
            <select class="select" id="poCategory">
              <option value="Clothes">Clothes</option>
              <option value="Shoes">Shoes</option>
              <option value="Bags">Bags</option>
              <option value="Beauty Product">Beauty Product</option>
              <option value="Electronics">Electronics</option>
              <option value="Food">Food</option>
              <option value="Beverages">Beverages</option>
              <option value="Jewelry & Watches">Jewelry &amp; Watches</option>
              <option value="Phones & Accessories">Phones &amp; Accessories</option>
              <option value="Home & Kitchen">Home &amp; Kitchen</option>
              <option value="General">General</option>
            </select>
          </div>
          <div>
            <label class="label" for="poBudget">Target Budget (₦)</label>
            <input class="input" id="poBudget" type="number" min="0" placeholder="e.g. 45000" />
          </div>
          <div>
            <label class="label" for="poSize">Preferred Size</label>
            <input class="input" id="poSize" placeholder="e.g. EU 43 / XL / 256GB" />
          </div>
          <div>
            <label class="label" for="poColor">Preferred Color</label>
            <input class="input" id="poColor" placeholder="e.g. Black, Gold" />
          </div>
        </div>
        <div style="margin-bottom:10px;">
          <label class="label" for="poDesc">Additional Notes / Specs</label>
          <textarea class="textarea" id="poDesc" placeholder="Describe quantity, packaging, or delivery deadline..."></textarea>
        </div>
        <button id="submitPreOrderBtn" class="btn btn-green" style="width:100%;" onclick="submitPreOrder()">
          🚀 Send Pre-Order Request to Admin
        </button>
      </div>

      <div class="card">
        <div class="card-head">
          <h2>💬 Check My Pre-Order Replies</h2>
        </div>
        <div class="field-grid">
          <div>
            <input class="input" id="poLookupPhone" type="tel" placeholder="Enter your phone number to check quotes" />
          </div>
          <div>
            <button class="btn btn-dark" style="width:100%;" onclick="loadMyPreOrders()">🔄 Check Admin Quotes</button>
          </div>
        </div>
        <div id="preOrderResults" class="empty">Submitted requests and Admin price quotes appear here.</div>
      </div>
    </section>

    <div class="foot">© $safeHtmlName • $safeHtmlContact • Privacy Policy: Paystack Cards (Mastercard, Verve, Visa) processed via PCI-DSS TLS; card details are never stored.</div>
  </div>

  <div id="productModal" class="modal-backdrop" onclick="if(event.target===this) closeProductModal()">
    <div class="modal">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <h3 id="pmTitle" style="font-size:18px;font-weight:900;"></h3>
        <button class="qty-btn" onclick="closeProductModal()">✕</button>
      </div>
      <img id="pmImg" src="" alt="" style="width:100%;height:200px;object-fit:cover;border-radius:14px;margin-bottom:10px;display:none;" />
      <div id="pmPrice" style="font-size:20px;font-weight:900;color:#FDE68A;margin-bottom:6px;"></div>
      <div id="pmStock" style="font-size:12px;color:#A7F3D0;margin-bottom:8px;"></div>
      <p id="pmDesc" style="font-size:13px;line-height:1.45;color:#FFFFFF;margin-bottom:12px;"></p>
      <div class="field-grid">
        <div>
          <label class="label" for="pmBrand">Brand</label>
          <select class="select" id="pmBrand"></select>
        </div>
        <div>
          <label class="label" for="pmSize">Size</label>
          <select class="select" id="pmSize"></select>
        </div>
        <div>
          <label class="label" for="pmColor">Color</label>
          <select class="select" id="pmColor"></select>
        </div>
        <div>
          <label class="label" for="pmQty">Quantity</label>
          <input class="input" id="pmQty" type="number" min="1" max="50" value="1" />
        </div>
      </div>
      <button id="pmAddBtn" class="btn btn-cyan" style="width:100%;" onclick="confirmAddFromModal()">🛒 Add to Cart</button>
      <button id="pmWishBtn" class="btn btn-wish" style="width:100%;margin-top:8px;" onclick="toggleWishlistFromModal()">🤍 Add to Wishlist</button>
    </div>
  </div>

  <button id="floatingCartBtn" class="floating-cart" onclick="switchTab('cart')">
    <span>🛒 <span id="fcCount">0</span> item(s) in Cart</span>
    <span id="fcTotal">₦0 &rarr;</span>
  </button>

  <script>
    const EMBEDDED_SB_URL = $escapedSbUrl;
    const EMBEDDED_SB_KEY = $escapedSbKey;
    const ANDROID_PACKAGE = $escapedPkg;
    const APK_DOWNLOAD_URL = $escapedApkUrl;
    const APP_VERSION_NAME = $escapedVerName;
    const APP_VERSION_CODE = $cleanVerCode;
    const APP_VERSION_LABEL = "v" + APP_VERSION_NAME + " (Build " + APP_VERSION_CODE + ")";

    const params = new URLSearchParams(window.location.search);
    const sbUrl = (params.get("sb_url") || EMBEDDED_SB_URL || "").trim().replace(/\/+$/, "");
    const sbKey = (params.get("sb_key") || EMBEDDED_SB_KEY || "").trim();

    const ua = navigator.userAgent || "";
    const isAndroid = /Android/i.test(ua);
    const isIOS = /iPhone|iPad|iPod/i.test(ua) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
    const isAltBrowser = /OPR|Opera|Opera Mini|UCBrowser|PHX|SamsungBrowser|MiuiBrowser|VivoBrowser|HeyTapBrowser|YaBrowser|Firefox|FxiOS|EdgA/i.test(ua);
    const isWebView = /\bwv\b|Instagram|FBAN|FBAV|WhatsApp/i.test(ua);
    const isChromeAndroid = isAndroid && /\bChrome\/\d+/i.test(ua) && !isAltBrowser && !isWebView;

    const apkBtn = document.getElementById("downloadApkBtn");
    const openBtn = document.getElementById("openAppBtn");
    const copyBtn = document.getElementById("copySyncBtn");
    const installBtn = document.getElementById("installWebBtn");
    const statusNote = document.getElementById("syncStatusNote");
    const cleanApkUrl = (typeof APK_DOWNLOAD_URL === "string" ? APK_DOWNLOAD_URL.trim() : "");
    const urlCatParam = (params.get("cat") || params.get("category") || "").trim();
    const urlSearchParam = (params.get("q") || params.get("search") || "").trim();
    const urlProductParam = (params.get("product") || params.get("pid") || params.get("product_id") || "").trim();
    const DEFAULT_APK_FILENAME = "Shoppapp_Official.apk";
    const oneTapStrip = document.getElementById("oneTapOpenStrip");
    const oneTapBannerLink = document.getElementById("oneTapOpenBannerLink");

    if (isIOS) {
      apkBtn.style.display = "none";
      openBtn.style.display = "none";
      copyBtn.style.display = "none";
      if (oneTapStrip) oneTapStrip.style.display = "none";
      installBtn.innerText = "📱 Install on iPhone (Safari)";
    } else if (cleanApkUrl && /^https?:\/\/[^\s<>]+$/i.test(cleanApkUrl) && !cleanApkUrl.includes("<")) {
      apkBtn.href = cleanApkUrl;
      apkBtn.setAttribute("download", DEFAULT_APK_FILENAME);
      apkBtn.setAttribute("rel", "noopener");
      apkBtn.style.display = "flex";
    } else {
      apkBtn.removeAttribute("href");
      apkBtn.style.display = "none";
    }

    function buildAppDeepLinks(catFilter, queryFilter) {
      const productFilter = (arguments.length > 2 && arguments[2]) ? String(arguments[2]) : (urlProductParam || "");
      const extra = [];
      if (sbUrl && sbKey) {
        extra.push("sb_url=" + encodeURIComponent(sbUrl));
        extra.push("sb_key=" + encodeURIComponent(sbKey));
      }
      if (catFilter && catFilter !== "All") {
        extra.push("cat=" + encodeURIComponent(catFilter));
      }
      if (queryFilter) {
        extra.push("q=" + encodeURIComponent(queryFilter));
      }
      if (productFilter) {
        extra.push("product=" + encodeURIComponent(productFilter));
      }
      const queryStr = extra.length ? ("?" + extra.join("&")) : "";
      const pathVerb = (sbUrl && sbKey) ? "connect" : "open";
      const customScheme = "depros://" + pathVerb + queryStr;

      let webFallbackUrl = "";
      try {
        const fb = new URL(window.location.href);
        fb.searchParams.delete("open_app");
        fb.searchParams.set("web", "1");
        if (catFilter && catFilter !== "All") fb.searchParams.set("cat", catFilter);
        else fb.searchParams.delete("cat");
        if (queryFilter) fb.searchParams.set("q", queryFilter);
        else fb.searchParams.delete("q");
        if (productFilter) fb.searchParams.set("product", productFilter);
        else fb.searchParams.delete("product");
        webFallbackUrl = fb.toString();
      } catch (_) {}
      const fbSuffix = webFallbackUrl ? (";S.browser_fallback_url=" + encodeURIComponent(webFallbackUrl)) : "";
      const intentUri = "intent://" + pathVerb + queryStr + "#Intent;scheme=depros;package=" + ANDROID_PACKAGE + fbSuffix + ";end";
      return { customSchemeLink: customScheme, androidIntentLink: intentUri };
    }

    const initialDeepLinks = buildAppDeepLinks(urlCatParam, urlSearchParam, urlProductParam);
    const customSchemeLink = initialDeepLinks.customSchemeLink;
    const androidIntentLink = initialDeepLinks.androidIntentLink;
    const primaryNativeHref = isChromeAndroid ? androidIntentLink : customSchemeLink;

    openBtn.href = primaryNativeHref;
    if (oneTapBannerLink) {
      oneTapBannerLink.href = primaryNativeHref;
    }

    function launchAndroidApkDownload() {
      if (cleanApkUrl && /^https?:\/\/[^\s<>]+$/i.test(cleanApkUrl)) {
        window.location.href = cleanApkUrl;
      }
    }

    function triggerHiddenSchemeAttempt(schemeUri) {
      try {
        const frame = document.createElement("iframe");
        frame.style.display = "none";
        frame.src = schemeUri;
        document.body.appendChild(frame);
        setTimeout(function() {
          try { frame.remove(); } catch (_) {}
        }, 1200);
      } catch (_) {}
    }

    function handleOneTapNativeOpen(e) {
      if (!isAndroid) return;
      if (e) e.preventDefault();
      const activeCat = (typeof selectedCategory !== "undefined" ? selectedCategory : urlCatParam);
      const searchEl = document.getElementById("searchBox");
      const activeQ = searchEl ? searchEl.value.trim() : urlSearchParam;
      const liveLinks = buildAppDeepLinks(activeCat, activeQ, urlProductParam);
      let leftPage = false;
      const onHide = function() { if (document.hidden) leftPage = true; };
      document.addEventListener("visibilitychange", onHide, { once: true });
      const targetHref = isChromeAndroid ? liveLinks.androidIntentLink : liveLinks.customSchemeLink;
      if (isWebView) {
        triggerHiddenSchemeAttempt(liveLinks.customSchemeLink);
      }
      try {
        window.location.href = targetHref;
      } catch (_) {}
      if (!isChromeAndroid && !isWebView) {
        setTimeout(function() {
          if (!leftPage && !document.hidden) {
            triggerHiddenSchemeAttempt(liveLinks.customSchemeLink);
          }
        }, 220);
      }
      setTimeout(function() {
        document.removeEventListener("visibilitychange", onHide);
        if (!leftPage && !document.hidden && statusNote) {
          const dlCta = cleanApkUrl
            ? ' <button type="button" class="btn btn-gold btn-sm" style="margin-top:8px;" onclick="launchAndroidApkDownload()">⬇️ Download &amp; Install ' + escapeHtml("$safeHtmlName") + ' APK Now</button>'
            : '';
          statusNote.innerHTML = "📲 <strong>$safeHtmlName App not installed yet on this phone?</strong> Tap <strong>Download Android APK</strong> above to install directly, or tap <strong>Copy Store Sync Link</strong> and paste inside App &rarr; Account &rarr; Link Now." + dlCta;
        }
      }, 1250);
    }

    openBtn.addEventListener("click", handleOneTapNativeOpen);
    if (oneTapBannerLink) {
      oneTapBannerLink.addEventListener("click", handleOneTapNativeOpen);
    }

    const stayOnWeb = params.get("web") === "1";
    const isHttpsOrigin = window.location.protocol === "https:" || window.location.protocol === "http:";
    if (stayOnWeb && isAndroid && statusNote) {
      const dlCta = cleanApkUrl
        ? ' <div style="margin-top:8px;"><button type="button" class="btn btn-gold btn-sm" onclick="launchAndroidApkDownload()">⬇️ Download &amp; Install ' + escapeHtml("$safeHtmlName") + ' APK Now</button></div>'
        : '';
      statusNote.innerHTML = "⬇️ <strong>Install / Update Mode:</strong> Tap <strong>Download Android APK</strong> above to download and install the latest $safeHtmlName APK, or tap <strong>Open $safeHtmlName App</strong> if already installed." + dlCta;
    }
    const wantsAutoLaunch = params.get("open_app") === "1" || params.has("sb_url") || params.get("open") === "1" || params.has("product");
    if (isAndroid && !window.AndroidBridge && wantsAutoLaunch && oneTapStrip) {
      oneTapStrip.style.display = "block";
    }
    if (isAndroid && isHttpsOrigin && !window.AndroidBridge && !stayOnWeb && wantsAutoLaunch) {
      if (isWebView) {
        triggerHiddenSchemeAttempt(customSchemeLink);
      } else {
        try {
          const autoAnchor = document.createElement("a");
          autoAnchor.href = primaryNativeHref;
          autoAnchor.style.display = "none";
          document.body.appendChild(autoAnchor);
          autoAnchor.click();
          autoAnchor.remove();
        } catch (_) {}
      }
    }

    if (!sbUrl || !sbKey) {
      copyBtn.style.display = "none";
    }

    function copySyncLink() {
      const btn = document.getElementById("copySyncBtn");
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(customSchemeLink).then(function() {
          btn.innerText = "✅ Copied! Paste in App -> Account -> Link Now";
          setTimeout(function() { btn.innerText = "📋 Copy Store Sync Link"; }, 3000);
        }).catch(function() {
          window.prompt("Copy Store Sync Link:", customSchemeLink);
        });
      } else {
        window.prompt("Copy Store Sync Link:", customSchemeLink);
      }
    }

    const manifestObj = {
      name: "Shoppapp",
      short_name: "Shoppapp",
      start_url: window.location.href.split("?")[0],
      display: "standalone",
      background_color: "#052E16",
      theme_color: "#064E3B"
    };
    const manifestBlob = new Blob([JSON.stringify(manifestObj)], { type: "application/manifest+json" });
    document.getElementById("pwaManifestLink").href = URL.createObjectURL(manifestBlob);

    let deferredPrompt = null;
    window.addEventListener("beforeinstallprompt", function(e) {
      e.preventDefault();
      deferredPrompt = e;
    });

    function installWebApp() {
      if (deferredPrompt) {
        deferredPrompt.prompt();
        deferredPrompt.userChoice.then(function() { deferredPrompt = null; });
      } else if (isIOS) {
        showGlobalAlert("On iPhone Safari: tap the Share button (⬆️ at the bottom) and choose 'Add to Home Screen' to save Shoppapp like a native app!", true);
      } else {
        showGlobalAlert("Open your browser menu (⋮) and tap 'Add to Home screen' or 'Install App' to save Shoppapp.", true);
      }
    }

    function updateOnlineState() {
      const banner = document.getElementById("offlineBanner");
      if (navigator.onLine === false) {
        banner.classList.add("show");
      } else {
        banner.classList.remove("show");
      }
    }
    window.addEventListener("online", updateOnlineState);
    window.addEventListener("offline", updateOnlineState);
    updateOnlineState();

    function sbHeaders(extra) {
      const h = { "apikey": sbKey, "Accept": "application/json" };
      if (sbKey.startsWith("eyJ") && sbKey.split(".").length === 3) {
        h["Authorization"] = "Bearer " + sbKey;
      }
      if (extra) {
        Object.keys(extra).forEach(function(k) { h[k] = extra[k]; });
      }
      return h;
    }

    function escapeHtml(s) {
      return String(s || "").replace(/[&<>"']/g, function(c) {
        return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c];
      });
    }

    function showGlobalAlert(msg, isOk) {
      const el = document.getElementById("globalAlert");
      el.className = "msg-banner " + (isOk ? "ok" : "err");
      el.innerText = msg;
      el.scrollIntoView({ behavior: "smooth", block: "nearest" });
    }

    function switchTab(tabName) {
      document.querySelectorAll(".tab-btn").forEach(function(b) {
        b.classList.toggle("active", b.getAttribute("data-tab") === tabName);
      });
      document.querySelectorAll(".panel").forEach(function(p) {
        p.classList.toggle("active", p.id === "panel-" + tabName);
      });
      if (tabName === "cart") renderCart();
      if (tabName === "wishlist") renderWishlist();
      if (tabName === "track" && !document.getElementById("trackQuery").value) {
        const savedPhone = localStorage.getItem("odiya_customer_phone") || "";
        const savedOrd = localStorage.getItem("odiya_last_order_id") || "";
        if (savedPhone || savedOrd) {
          document.getElementById("trackQuery").value = savedPhone || savedOrd;
          trackOrders();
        }
      }
      if (tabName === "preorder" && !document.getElementById("poLookupPhone").value) {
        const savedPhone = localStorage.getItem("odiya_customer_phone") || "";
        if (savedPhone) {
          document.getElementById("poLookupPhone").value = savedPhone;
          loadMyPreOrders();
        }
      }
    }

    let wishlist = [];
    try {
      wishlist = JSON.parse(localStorage.getItem("odiya_web_wishlist") || "[]");
      if (!Array.isArray(wishlist)) wishlist = [];
    } catch (_) { wishlist = []; }

    function saveWishlist() {
      try { localStorage.setItem("odiya_web_wishlist", JSON.stringify(wishlist)); } catch (_) {}
      updateWishlistBadge();
      if (allProducts.length) renderProducts();
      renderWishlist();
      syncModalWishlistButton();
    }

    function updateWishlistBadge() {
      const countEl = document.getElementById("wishlistTabCount");
      if (countEl) countEl.innerText = String(wishlist.length);
    }

    function isInWishlist(productId) {
      return wishlist.some(function(item) { return item && item.id === productId; });
    }

    function findKnownProduct(productId) {
      return allProducts.find(function(x) { return x.id === productId; }) ||
        wishlist.find(function(x) { return x && x.id === productId; }) ||
        null;
    }

    function toggleWishlistProduct(productId) {
      const idx = wishlist.findIndex(function(item) { return item && item.id === productId; });
      if (idx >= 0) {
        const removed = wishlist[idx];
        wishlist.splice(idx, 1);
        saveWishlist();
        showGlobalAlert("Removed '" + ((removed && removed.title) || "Item") + "' from Wishlist.", true);
        return;
      }
      const p = findKnownProduct(productId);
      if (!p) return;
      wishlist.unshift({
        id: p.id,
        title: p.title || "Item",
        category: p.category || "Shoppapp",
        brand: p.brand || "Shoppapp",
        available_brands: p.available_brands || "",
        available_sizes: p.available_sizes || "",
        available_colors: p.available_colors || "",
        base_price: Number(p.base_price || 0),
        discount_percent: Number(p.discount_percent || 0),
        stock_quantity: Number(p.stock_quantity || 0),
        image_url: p.image_url || "",
        description: p.description || "",
        is_catalog_locked: p.is_catalog_locked === true,
        partner_id: p.partner_id || "",
        partner_name: p.partner_name || "",
        partner_commission_percent: Number(p.partner_commission_percent || 0),
        savedAt: Date.now()
      });
      saveWishlist();
      showGlobalAlert("❤️ Saved '" + (p.title || "Item") + "' to your Wishlist!", true);
    }

    function toggleWishlistFromModal() {
      if (!modalProduct || !modalProduct.id) return;
      toggleWishlistProduct(modalProduct.id);
    }

    function syncModalWishlistButton() {
      const btn = document.getElementById("pmWishBtn");
      if (!btn || !modalProduct) return;
      const saved = isInWishlist(modalProduct.id);
      btn.className = "btn btn-wish" + (saved ? " saved" : "");
      btn.innerText = saved ? "❤️ Saved in Wishlist (Tap to Remove)" : "🤍 Add to Wishlist";
    }

    function clearWishlist() {
      wishlist = [];
      saveWishlist();
      showGlobalAlert("Wishlist cleared.", true);
    }

    function renderWishlist() {
      const box = document.getElementById("wishlistContainer");
      if (!box) return;
      if (!wishlist.length) {
        box.className = "empty";
        box.innerText = "Your wishlist is empty. Tap \"Add to Wishlist\" on any product card!";
        return;
      }
      box.className = "grid";
      box.innerHTML = wishlist.map(function(savedItem) {
        const p = allProducts.find(function(x) { return x.id === savedItem.id; }) || savedItem;
        const base = Math.round(Number(p.base_price || 0));
        const finalPrice = effectivePrice(p);
        const disc = Number(p.discount_percent || 0);
        const stock = Number(p.stock_quantity || 0);
        const locked = p.is_catalog_locked === true || stock <= 0;
        const rawUrl = (p.image_url || "").trim();
        const hasHttpImg = rawUrl.startsWith("http://") || rawUrl.startsWith("https://");
        const safeId = escapeHtml(p.id).replace(/'/g, "\\'");
        const mediaHtml = hasHttpImg
          ? '<img src="' + escapeHtml(rawUrl) + '" alt="' + escapeHtml(p.title) + '" loading="lazy" onclick="openProductModal(\'' + safeId + '\')" onerror="this.onerror=null;this.style.visibility=\'hidden\';" />'
          : '<div onclick="openProductModal(\'' + safeId + '\')" style="width:100%;height:140px;background:#052E16;display:flex;align-items:center;justify-content:center;color:rgba(255,255,255,0.65);font-size:13px;font-weight:700;cursor:pointer;">Shoppapp Item</div>';
        const priceHtml = '₦' + finalPrice.toLocaleString("en-NG") + (disc > 0 ? '<span class="prod-old">₦' + base.toLocaleString("en-NG") + '</span>' : '');
        const cartBtnHtml = locked
          ? '<button class="btn btn-dark btn-sm" disabled>Unavailable</button>'
          : '<button class="btn btn-cyan btn-sm" onclick="quickAddProduct(\'' + safeId + '\')">+ Add to Cart</button>';
        return '<div class="prod">' +
          mediaHtml +
          '<div class="prod-body">' +
            '<div>' +
              '<div class="prod-cat">' + escapeHtml(p.category || "Shoppapp") + (disc > 0 ? ' • -' + disc + '%' : '') + '</div>' +
              '<div class="prod-title" onclick="openProductModal(\'' + safeId + '\')">' + escapeHtml(p.title || "Item") + '</div>' +
              '<div class="prod-price">' + priceHtml + '</div>' +
            '</div>' +
            '<div class="prod-actions">' +
              cartBtnHtml +
              '<button class="btn btn-wish saved btn-sm" onclick="toggleWishlistProduct(\'' + safeId + '\')">✕ Remove</button>' +
            '</div>' +
          '</div>' +
        '</div>';
      }).join("");
    }

    let cart = [];
    try {
      cart = JSON.parse(localStorage.getItem("odiya_web_cart") || "[]");
      if (!Array.isArray(cart)) cart = [];
    } catch (_) { cart = []; }

    function saveCart() {
      try { localStorage.setItem("odiya_web_cart", JSON.stringify(cart)); } catch (_) {}
      updateCartBadge();
    }

    function updateCartBadge() {
      const totalQty = cart.reduce(function(sum, item) { return sum + Number(item.qty || 1); }, 0);
      const totalAmt = cart.reduce(function(sum, item) { return sum + Number(item.unitPrice || 0) * Number(item.qty || 1); }, 0);
      document.getElementById("cartTabCount").innerText = String(totalQty);
      const fc = document.getElementById("floatingCartBtn");
      document.getElementById("fcCount").innerText = String(totalQty);
      document.getElementById("fcTotal").innerText = "₦" + Math.round(totalAmt).toLocaleString("en-NG") + " →";
      fc.classList.toggle("show", totalQty > 0);
    }

    function effectivePrice(p) {
      const base = Number(p.base_price || 0);
      const disc = Number(p.discount_percent || 0);
      return disc > 0 ? Math.round(base * (1 - disc / 100)) : Math.round(base);
    }

    function parseList(csv, fallback) {
      const arr = String(csv || "").split(",").map(function(x) { return x.trim(); }).filter(Boolean);
      return arr.length ? arr : fallback;
    }

    function parseColors(raw) {
      const items = String(raw || "").split(";").map(function(part) {
        return part.split("|")[0].trim();
      }).filter(Boolean);
      return items.length ? items : ["Standard"];
    }

    let allProducts = [];
    let allPartners = [];
    let selectedCategory = urlCatParam || "All";
    let modalProduct = null;

    if (urlSearchParam) {
      const sbElInit = document.getElementById("searchBox");
      if (sbElInit) sbElInit.value = urlSearchParam;
    }

    const CATALOG_PAGE_SIZE = 100;
    let catalogOffset = 0;
    let hasMoreCatalog = false;

    async function loadLiveCatalog(reset) {
      if (reset !== false) {
        catalogOffset = 0;
        allProducts = [];
      }
      const container = document.getElementById("catalogContainer");
      const loadMoreBox = document.getElementById("catalogLoadMoreBox");
      const loadMoreBtn = document.getElementById("loadMoreProductsBtn");
      if (!sbUrl || !sbKey) {
        container.innerHTML = '<div class="empty">Store Cloud Link not attached yet. Open from your store link to shop live inventory.</div>';
        return;
      }
      try {
        if (loadMoreBtn) loadMoreBtn.disabled = true;
        const res = await fetch(sbUrl + "/rest/v1/products?select=id,title,category,brand,available_brands,available_sizes,available_colors,base_price,discount_percent,stock_quantity,image_url,description,is_catalog_locked,partner_id,partner_name,partner_commission_percent&order=created_at.desc.nullslast&limit=" + CATALOG_PAGE_SIZE + "&offset=" + catalogOffset, {
          headers: sbHeaders()
        });
        if (!res.ok) throw new Error("HTTP " + res.status);
        const page = await res.json();
        hasMoreCatalog = Array.isArray(page) && page.length >= CATALOG_PAGE_SIZE;
        catalogOffset += (Array.isArray(page) ? page.length : 0);
        if (Array.isArray(page)) {
          page.forEach(function(item) {
            if (!allProducts.some(function(ex) { return ex.id === item.id; })) {
              allProducts.push(item);
            }
          });
        }
        if (loadMoreBox) loadMoreBox.style.display = hasMoreCatalog ? "block" : "none";
        if (loadMoreBtn) loadMoreBtn.disabled = false;
        if (allPartners.length === 0) {
          try {
            const pRes = await fetch(sbUrl + "/storage/v1/object/public/shop-receipts/partners_ledger.json?t=" + Date.now());
            if (pRes.ok) {
              const pJson = await pRes.json();
              if (pJson && Array.isArray(pJson.organizations)) allPartners = pJson.organizations;
            }
          } catch (_) {}
        }
        renderCategoryChips();
        renderProducts();
        renderWishlist();
        renderCart();
      } catch (err) {
        if (loadMoreBtn) loadMoreBtn.disabled = false;
        container.innerHTML = '<div class="empty">Could not load live catalog (' + escapeHtml(err.message) + '). Check internet connection and refresh.</div>';
      }
    }

    function loadMoreCatalogProducts() {
      loadLiveCatalog(false);
    }

    function renderCategoryChips() {
      const cats = ["All"];
      allProducts.forEach(function(p) {
        const c = (p.category || "").trim();
        if (c && cats.indexOf(c) === -1) cats.push(c);
      });
      document.getElementById("categoryChips").innerHTML = cats.map(function(c) {
        const active = c.toLowerCase() === selectedCategory.toLowerCase() ? "active" : "";
        return '<button class="cat-chip ' + active + '" onclick="selectCategory(\'' + escapeHtml(c).replace(/'/g, "\\'") + '\')">' + escapeHtml(c) + '</button>';
      }).join("");
    }

    function selectCategory(cat) {
      selectedCategory = cat;
      renderCategoryChips();
      renderProducts();
    }

    function renderProducts() {
      const container = document.getElementById("catalogContainer");
      const q = (document.getElementById("searchBox").value || "").trim().toLowerCase();
      updateDynamicCatalogQr();
      const filtered = allProducts.filter(function(p) {
        const catMatch = selectedCategory === "All" || (p.category || "").trim().toLowerCase() === selectedCategory.toLowerCase();
        const textMatch = !q || (p.title || "").toLowerCase().includes(q) || (p.category || "").toLowerCase().includes(q) || (p.brand || "").toLowerCase().includes(q);
        return catMatch && textMatch;
      });
      if (!filtered.length) {
        container.className = "empty";
        container.innerText = allProducts.length ? "No products match your filter." : "No products uploaded in catalog yet.";
        return;
      }
      container.className = "grid";
      container.innerHTML = filtered.map(function(p) {
        const base = Math.round(Number(p.base_price || 0));
        const finalPrice = effectivePrice(p);
        const disc = Number(p.discount_percent || 0);
        const stock = Number(p.stock_quantity || 0);
        const locked = p.is_catalog_locked === true || stock <= 0;
        const rawUrl = (p.image_url || "").trim();
        const hasHttpImg = rawUrl.startsWith("http://") || rawUrl.startsWith("https://");
        const safeId = escapeHtml(p.id).replace(/'/g, "\\'");
        const inWish = isInWishlist(p.id);
        const mediaHtml = hasHttpImg
          ? '<img src="' + escapeHtml(rawUrl) + '" alt="' + escapeHtml(p.title) + '" loading="lazy" onclick="openProductModal(\'' + safeId + '\')" onerror="this.onerror=null;this.style.visibility=\'hidden\';" />'
          : '<div onclick="openProductModal(\'' + safeId + '\')" style="width:100%;height:140px;background:#052E16;display:flex;align-items:center;justify-content:center;color:rgba(255,255,255,0.65);font-size:13px;font-weight:700;cursor:pointer;">Shoppapp Item</div>';
        const priceHtml = '₦' + finalPrice.toLocaleString("en-NG") + (disc > 0 ? '<span class="prod-old">₦' + base.toLocaleString("en-NG") + '</span>' : '');
        const btnHtml = locked
          ? '<button class="btn btn-dark btn-sm" disabled>Unavailable</button>'
          : '<button class="btn btn-cyan btn-sm" onclick="quickAddProduct(\'' + safeId + '\')">+ Add to Cart</button>';
        const wishBtnHtml = '<button class="btn btn-wish' + (inWish ? ' saved' : '') + ' btn-sm" onclick="toggleWishlistProduct(\'' + safeId + '\')">' +
          (inWish ? '❤️ Saved in Wishlist' : '🤍 Add to Wishlist') + '</button>';
        return '<div class="prod">' +
          mediaHtml +
          '<div class="prod-body">' +
            '<div>' +
              '<div class="prod-cat">' + escapeHtml(p.category || "Shoppapp") + (disc > 0 ? ' • -' + disc + '%' : '') + '</div>' +
              '<div class="prod-title" onclick="openProductModal(\'' + safeId + '\')">' + escapeHtml(p.title || "Item") + '</div>' +
              '<div class="prod-price">' + priceHtml + '</div>' +
            '</div>' +
            '<div class="prod-actions">' +
              btnHtml +
              wishBtnHtml +
            '</div>' +
          '</div>' +
        '</div>';
      }).join("");
    }

    function quickAddProduct(productId) {
      const p = findKnownProduct(productId);
      if (!p) return;
      const brand = parseList(p.available_brands, [p.brand || "Shoppapp"])[0];
      const size = parseList(p.available_sizes, ["Standard"])[0];
      const color = parseColors(p.available_colors)[0];
      addItemToCart(p, brand, size, color, 1);
      showGlobalAlert("✅ Added '" + p.title + "' to cart!", true);
    }

    function openProductModal(productId) {
      const p = findKnownProduct(productId);
      if (!p) return;
      modalProduct = p;
      document.getElementById("pmTitle").innerText = p.title || "Product";
      const img = document.getElementById("pmImg");
      const rawUrl = (p.image_url || "").trim();
      if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
        img.src = rawUrl;
        img.style.display = "block";
      } else {
        img.style.display = "none";
      }
      document.getElementById("pmPrice").innerText = "₦" + effectivePrice(p).toLocaleString("en-NG");
      const stock = Number(p.stock_quantity || 0);
      const locked = p.is_catalog_locked === true || stock <= 0;
      document.getElementById("pmStock").innerText = locked ? "Currently out of stock / catalog locked" : ("In Stock: " + stock + " unit(s)");
      document.getElementById("pmDesc").innerText = p.description || "Verified quality item.";
      document.getElementById("pmBrand").innerHTML = parseList(p.available_brands, [p.brand || "Shoppapp"]).map(function(v) { return '<option>' + escapeHtml(v) + '</option>'; }).join("");
      document.getElementById("pmSize").innerHTML = parseList(p.available_sizes, ["Standard"]).map(function(v) { return '<option>' + escapeHtml(v) + '</option>'; }).join("");
      document.getElementById("pmColor").innerHTML = parseColors(p.available_colors).map(function(v) { return '<option>' + escapeHtml(v) + '</option>'; }).join("");
      document.getElementById("pmQty").value = "1";
      document.getElementById("pmAddBtn").disabled = locked;
      syncModalWishlistButton();
      document.getElementById("productModal").classList.add("open");
    }

    function closeProductModal() {
      document.getElementById("productModal").classList.remove("open");
    }

    function confirmAddFromModal() {
      if (!modalProduct) return;
      const brand = document.getElementById("pmBrand").value;
      const size = document.getElementById("pmSize").value;
      const color = document.getElementById("pmColor").value;
      const qty = Math.max(1, Math.min(50, parseInt(document.getElementById("pmQty").value || "1", 10) || 1));
      addItemToCart(modalProduct, brand, size, color, qty);
      closeProductModal();
      showGlobalAlert("✅ Added " + qty + "x '" + modalProduct.title + "' to cart!", true);
    }

    function addItemToCart(p, brand, size, color, qty) {
      const unitPrice = effectivePrice(p);
      const existing = cart.find(function(i) {
        return i.id === p.id && i.brand === brand && i.size === size && i.color === color;
      });
      if (existing) {
        existing.qty = Number(existing.qty || 1) + qty;
        existing.partnerId = p.partner_id || existing.partnerId || "";
        existing.partnerName = p.partner_name || existing.partnerName || "";
        existing.commissionPct = Number(p.partner_commission_percent || existing.commissionPct || 0);
      } else {
        cart.push({
          id: p.id,
          title: p.title,
          brand: brand,
          size: size,
          color: color,
          unitPrice: unitPrice,
          qty: qty,
          partnerId: p.partner_id || "",
          partnerName: p.partner_name || "",
          commissionPct: Number(p.partner_commission_percent || 0)
        });
      }
      saveCart();
    }

    function computeWebPaystackSplit() {
      const totalAmountNaira = cart.reduce(function(s, i) { return s + Number(i.unitPrice || 0) * Number(i.qty || 1); }, 0);
      const groups = {};
      cart.forEach(function(item) {
        const prodMatch = allProducts.find(function(p) { return p.id === item.id; });
        const pid = String(item.partnerId || (prodMatch && prodMatch.partner_id) || "").trim();
        if (!pid) return;
        if (!groups[pid]) groups[pid] = [];
        groups[pid].push({ item: item, prod: prodMatch });
      });
      const allocations = [];
      let totalCommission = 0;
      let totalHostingOffset = 0;
      let totalPartnerNet = 0;

      Object.keys(groups).forEach(function(pid) {
        const org = allPartners.find(function(o) { return o.id === pid; });
        const entries = groups[pid];
        const partnerName = (org && org.businessName) || (entries[0].item.partnerName) || (entries[0].prod && entries[0].prod.partner_name) || "Partner";
        let grossNaira = 0;
        let commNaira = 0;
        entries.forEach(function(e) {
          const line = Number(e.item.unitPrice || 0) * Number(e.item.qty || 1);
          const pctRaw = Number(e.item.commissionPct || (e.prod && e.prod.partner_commission_percent) || (org && org.stipulatedCommissionPercent) || 10);
          const pct = Math.max(0, Math.min(95, pctRaw));
          grossNaira += line;
          commNaira += line * (pct / 100);
        });
        const rawNet = Math.max(0, grossNaira - commNaira);
        const dueHost = (org && org.autoDeductHostingFromPaystackSplit !== false) ? Math.max(0, Number(org.pendingHostingFeeBalance || 0)) : 0;
        const hostOffset = Math.min(rawNet, dueHost);
        const netNaira = Math.max(0, rawNet - hostOffset);
        const subCode = org && org.paystackSubaccountCode ? String(org.paystackSubaccountCode).trim() : "";

        totalCommission += commNaira;
        totalHostingOffset += hostOffset;
        totalPartnerNet += netNaira;

        allocations.push({
          partner_id: pid,
          partner_name: partnerName,
          subaccount: subCode,
          partner_net_kobo: Math.max(0, Math.round(netNaira * 100)),
          commission_kobo: Math.max(0, Math.round(commNaira * 100)),
          hosting_offset_kobo: Math.max(0, Math.round(hostOffset * 100)),
          partnerNetNaira: netNaira
        });
      });

      const active = allocations.filter(function(a) { return a.subaccount.indexOf("ACCT_") === 0 && a.partner_net_kobo >= 100; });
      const splitMode = active.length >= 2 ? "PARTNER_MULTI_SPLIT" : (active.length === 1 ? "PARTNER_SUBACCOUNT" : "STANDARD");
      const amountKobo = Math.max(100, Math.round(totalAmountNaira * 100));
      const shoppappShareNaira = Math.max(0, totalAmountNaira - totalPartnerNet);
      return {
        splitMode: splitMode,
        amountKobo: amountKobo,
        shoppappShareKobo: Math.max(0, Math.round(shoppappShareNaira * 100)),
        shoppappCommissionKobo: Math.max(0, Math.round(totalCommission * 100)),
        hostingFeeKobo: Math.max(0, Math.round(totalHostingOffset * 100)),
        partnerNetKobo: Math.max(0, Math.round(totalPartnerNet * 100)),
        shoppappShareNaira: shoppappShareNaira,
        shoppappCommissionNaira: totalCommission,
        hostingOffsetNaira: totalHostingOffset,
        totalPartnerNetNaira: totalPartnerNet,
        allocations: allocations,
        activeAllocations: active
      };
    }

    function changeCartQty(idx, delta) {
      if (!cart[idx]) return;
      cart[idx].qty = Number(cart[idx].qty || 1) + delta;
      if (cart[idx].qty <= 0) cart.splice(idx, 1);
      saveCart();
      renderCart();
    }

    function clearCart() {
      cart = [];
      saveCart();
      renderCart();
    }

    function toggleTransferHint() {
      const m = document.getElementById("coPayment").value;
      const isPaystack = (m === "PAYSTACK");
      document.getElementById("transferSenderRow").style.display = isPaystack ? "none" : "block";
      const psModeRow = document.getElementById("paystackModeRow");
      if (psModeRow) psModeRow.style.display = isPaystack ? "block" : "none";
    }

    function renderCart() {
      const c = document.getElementById("cartItemsContainer");
      const co = document.getElementById("checkoutSection");
      if (!cart.length) {
        c.innerHTML = '<div class="empty">Your cart is empty. Browse the Shop tab to add items!</div>';
        co.style.display = "none";
        return;
      }
      co.style.display = "block";
      let total = 0;
      c.innerHTML = cart.map(function(item, idx) {
        const line = Number(item.unitPrice) * Number(item.qty);
        total += line;
        return '<div class="cart-row">' +
          '<div style="flex:1;min-width:180px;">' +
            '<div style="font-weight:900;font-size:15px;">' + escapeHtml(item.title) + '</div>' +
            '<div style="font-size:12px;color:#A7F3D0;">' + escapeHtml(item.brand + ' • Size ' + item.size + ' • ' + item.color) + '</div>' +
            '<div style="font-size:14px;font-weight:800;color:#FDE68A;margin-top:2px;">₦' + Math.round(line).toLocaleString("en-NG") + '</div>' +
          '</div>' +
          '<div class="qty-box">' +
            '<button class="qty-btn" onclick="changeCartQty(' + idx + ', -1)">-</button>' +
            '<span style="font-weight:900;min-width:20px;text-align:center;">' + item.qty + '</span>' +
            '<button class="qty-btn" onclick="changeCartQty(' + idx + ', 1)">+</button>' +
          '</div>' +
        '</div>';
      }).join("");
      document.getElementById("cartTotalText").innerText = "₦" + Math.round(total).toLocaleString("en-NG");

      const splitBanner = document.getElementById("webSplitBanner");
      if (splitBanner) {
        const sp = computeWebPaystackSplit();
        if (sp.allocations.length > 0) {
          splitBanner.style.display = "block";
          splitBanner.innerText = (sp.activeAllocations.length > 0 ? "⚡ Paystack Auto-Split: " : "Partner Split Summary: ") +
            "Shoppapp ₦" + Math.round(sp.shoppappShareNaira).toLocaleString("en-NG") +
            " • Partner Net ₦" + Math.round(sp.totalPartnerNetNaira).toLocaleString("en-NG");
        } else {
          splitBanner.style.display = "none";
        }
      }

      applyPermanentCustomerCredentials();
    }

    function getSavedCustomerCredentials() {
      return {
        name: (localStorage.getItem("odiya_customer_name") || "").trim(),
        phone: (localStorage.getItem("odiya_customer_phone") || "").trim(),
        address: (localStorage.getItem("odiya_customer_addr") || "").trim()
      };
    }

    function renderSavedCredentialsCard() {
      const creds = getSavedCustomerCredentials();
      const summary = document.getElementById("savedCredentialsSummary");
      const editor = document.getElementById("credentialsEditorForm");
      const toggleBtn = document.getElementById("toggleCredEditBtn");
      if (!summary) return;
      if (creds.name || creds.phone || creds.address) {
        const parts = [];
        if (creds.name) parts.push("👤 " + escapeHtml(creds.name));
        if (creds.phone) parts.push("📞 " + escapeHtml(creds.phone));
        if (creds.address) parts.push("📍 " + escapeHtml(creds.address));
        summary.innerHTML = parts.join(" &nbsp;•&nbsp; ");
        if (toggleBtn) toggleBtn.innerText = (editor && editor.style.display === "block") ? "Hide" : "✏️ Edit";
      } else {
        summary.innerHTML = 'No saved credentials yet — enter your <strong>Name</strong>, <strong>Phone</strong> &amp; <strong>Address</strong> once to keep them permanently on this storefront.';
        if (editor) editor.style.display = "block";
        if (toggleBtn) toggleBtn.innerText = "Hide";
      }
      const credName = document.getElementById("credName");
      const credPhone = document.getElementById("credPhone");
      const credAddress = document.getElementById("credAddress");
      if (credName && document.activeElement !== credName) credName.value = creds.name;
      if (credPhone && document.activeElement !== credPhone) credPhone.value = creds.phone;
      if (credAddress && document.activeElement !== credAddress) credAddress.value = creds.address;
    }

    function applyPermanentCustomerCredentials() {
      const creds = getSavedCustomerCredentials();
      const targets = [
        ["coName", creds.name],
        ["coPhone", creds.phone],
        ["coAddress", creds.address],
        ["poName", creds.name],
        ["poPhone", creds.phone],
        ["poLookupPhone", creds.phone],
        ["trackQuery", creds.phone]
      ];
      targets.forEach(function(pair) {
        const el = document.getElementById(pair[0]);
        if (el && !el.value && pair[1] && document.activeElement !== el) {
          el.value = pair[1];
        }
      });
      renderSavedCredentialsCard();
    }

    function syncPermanentCustomerCredentials(source) {
      const nameEl = document.getElementById(source === "po" ? "poName" : "coName");
      const phoneEl = document.getElementById(source === "po" ? "poPhone" : "coPhone");
      const addrEl = document.getElementById("coAddress");
      if (nameEl && nameEl.value.trim()) localStorage.setItem("odiya_customer_name", nameEl.value.trim());
      if (phoneEl && phoneEl.value.trim()) localStorage.setItem("odiya_customer_phone", phoneEl.value.trim());
      if (addrEl && addrEl.value.trim()) localStorage.setItem("odiya_customer_addr", addrEl.value.trim());
      renderSavedCredentialsCard();
    }

    function toggleCredentialsEditor() {
      const editor = document.getElementById("credentialsEditorForm");
      const toggleBtn = document.getElementById("toggleCredEditBtn");
      if (!editor) return;
      const open = editor.style.display !== "block";
      editor.style.display = open ? "block" : "none";
      if (toggleBtn) toggleBtn.innerText = open ? "Hide" : "✏️ Edit";
    }

    function savePermanentCredentialsForm() {
      const name = (document.getElementById("credName").value || "").trim();
      const phone = (document.getElementById("credPhone").value || "").trim();
      const address = (document.getElementById("credAddress").value || "").trim();
      if (!name || !phone) {
        showGlobalAlert("Please enter at least your Full Name and Phone Number.", false);
        return;
      }
      localStorage.setItem("odiya_customer_name", name);
      localStorage.setItem("odiya_customer_phone", phone);
      localStorage.setItem("odiya_customer_addr", address);
      const coName = document.getElementById("coName");
      const coPhone = document.getElementById("coPhone");
      const coAddr = document.getElementById("coAddress");
      const poName = document.getElementById("poName");
      const poPhone = document.getElementById("poPhone");
      const poLookup = document.getElementById("poLookupPhone");
      const trk = document.getElementById("trackQuery");
      if (coName) coName.value = name;
      if (coPhone) coPhone.value = phone;
      if (coAddr) coAddr.value = address;
      if (poName) poName.value = name;
      if (poPhone) poPhone.value = phone;
      if (poLookup) poLookup.value = phone;
      if (trk) trk.value = phone;
      const editor = document.getElementById("credentialsEditorForm");
      if (editor) editor.style.display = "none";
      renderSavedCredentialsCard();
      showGlobalAlert("✅ Customer credentials saved permanently on this storefront!", true);
    }

    async function submitCheckout() {
      if (navigator.onLine === false) {
        showGlobalAlert("You are offline. Reconnect to the internet to place your order.", false);
        return;
      }
      if (!cart.length) {
        showGlobalAlert("Your cart is empty.", false);
        return;
      }
      const name = document.getElementById("coName").value.trim();
      const phone = document.getElementById("coPhone").value.trim();
      const address = document.getElementById("coAddress").value.trim();
      const method = document.getElementById("coPayment").value;
      const sender = document.getElementById("coSender").value.trim();

      if (!name || !phone || !address) {
        showGlobalAlert("Please enter your full name, phone number, and delivery address.", false);
        return;
      }

      const total = cart.reduce(function(s, i) { return s + Number(i.unitPrice) * Number(i.qty); }, 0);
      const itemsSummary = cart.map(function(i) { return i.qty + "x " + i.title + " (" + i.brand + ", " + i.size + ", " + i.color + ")"; }).join("; ");
      const orderId = "ORD-WEB-" + Date.now().toString().slice(-8);
      const rawPhoneDigits = phone.replace(/\D/g, "");
      const phoneDigits = (rawPhoneDigits.startsWith("234") && rawPhoneDigits.length === 13)
        ? ("0" + rawPhoneDigits.slice(3))
        : (rawPhoneDigits.slice(-11) || orderId.slice(-10).toLowerCase());
      const custId = "web-" + phoneDigits.slice(-10);
      const paystackReceiptEmail = "customer." + phoneDigits + "@shoppapp.store";
      const ref = method === "PAYSTACK"
        ? ("PSKODY-" + orderId.slice(-7) + "-" + Math.random().toString(36).slice(2, 8).toUpperCase())
        : (sender || ("TRF-" + orderId.slice(-6)));

      const btn = document.getElementById("placeOrderBtn");
      btn.disabled = true;
      btn.innerText = "⏳ Submitting Order...";

      try {
        localStorage.setItem("odiya_customer_name", name);
        localStorage.setItem("odiya_customer_phone", phone);
        localStorage.setItem("odiya_customer_addr", address);
        localStorage.setItem("odiya_last_order_id", orderId);
        applyPermanentCustomerCredentials();

        await fetch(sbUrl + "/rest/v1/customers?on_conflict=id", {
          method: "POST",
          headers: sbHeaders({ "Content-Type": "application/json", "Prefer": "resolution=merge-duplicates,return=minimal" }),
          body: JSON.stringify({
            id: custId,
            full_name: name,
            email: paystackReceiptEmail,
            phone_number: phone,
            delivery_address: address,
            created_at: Date.now()
          })
        });

        const orderPayload = {
          order_id: orderId,
          customer_id: custId,
          customer_name: name,
          customer_email: paystackReceiptEmail,
          customer_phone: phone,
          delivery_address: address,
          items_summary: itemsSummary,
          total_amount: Math.round(total),
          payment_method: method,
          payment_account: method === "PAYSTACK" ? "Paystack Hosted Checkout" : (method + " Merchant"),
          payment_reference: ref,
          sender_name: sender || name,
          status: "PENDING_VERIFICATION",
          verification_note: method === "PAYSTACK" ? "Awaiting Paystack confirmation" : "Web transfer submitted — pending Admin verification",
          created_at: Date.now()
        };
        const ordRes = await fetch(sbUrl + "/rest/v1/orders?on_conflict=order_id", {
          method: "POST",
          headers: sbHeaders({ "Content-Type": "application/json", "Prefer": "resolution=merge-duplicates,return=minimal" }),
          body: JSON.stringify(orderPayload)
        });
        if (!ordRes.ok) {
          const errTxt = await ordRes.text();
          throw new Error("Order save failed (HTTP " + ordRes.status + "): " + errTxt.slice(0, 140));
        }

        if (method === "PAYSTACK") {
          btn.innerText = "🔒 Redirecting to Paystack...";
          const rawHref = window.location.href.split("?")[0].split("#")[0];
          const lowerHref = rawHref.toLowerCase();
          const unsafeRedirectHost = !lowerHref.startsWith("https://") ||
            lowerHref.indexOf(".supabase.co") !== -1 ||
            lowerHref.indexOf(".supabase.in") !== -1 ||
            lowerHref.indexOf("supabase.com/dashboard") !== -1;
          const cleanBase = unsafeRedirectHost ? ${JSONObject.quote(DEFAULT_LIVE_PORTAL_URL)} : rawHref;
          const modeEl = document.getElementById("coPaystackMode");
          const psMode = modeEl ? modeEl.value : "ALL_CHANNELS";
          const psChannels = psMode === "CARD_ONLY"
            ? ["card"]
            : (psMode === "CARD_AND_TRANSFER"
                ? ["card", "bank", "bank_transfer"]
                : ["card", "bank", "bank_transfer", "ussd", "qr", "payattitude"]);
          const splitPlan = computeWebPaystackSplit();
          const primaryAlloc = splitPlan.activeAllocations[0] || splitPlan.allocations[0] || null;
          const psBody = {
            order_id: orderId,
            reference: ref,
            amount: splitPlan.amountKobo,
            amount_naira: total,
            currency: "NGN",
            email: paystackReceiptEmail,
            payment_mode: psMode,
            enabled_channels: psChannels,
            card_usage_enabled: true,
            callback_url: cleanBase + "?paystack_ref=" + encodeURIComponent(ref) + "&order_id=" + encodeURIComponent(orderId),
            purpose: "ORDER_CHECKOUT",
            split_mode: splitPlan.splitMode,
            bearer: "account",
            metadata: {
              order_id: orderId,
              purpose: "ORDER_CHECKOUT",
              split_mode: splitPlan.splitMode,
              payment_mode: psMode,
              enabled_channels: psChannels.join(","),
              card_usage_enabled: true,
              accepted_card_brands: "Mastercard, Verve, Visa",
              odiya_share_kobo: splitPlan.shoppappShareKobo,
              odiya_commission_kobo: splitPlan.shoppappCommissionKobo,
              hosting_fee_kobo: splitPlan.hostingFeeKobo,
              partner_net_kobo: splitPlan.partnerNetKobo,
              customer_name: name,
              customer_phone: phone,
              customer_email: paystackReceiptEmail,
              platform: "web_ios_safari"
            }
          };
          if (psMode !== "ALL_CHANNELS") {
            psBody.channels = psChannels;
          }
          if (primaryAlloc) {
            psBody.partner_id = primaryAlloc.partner_id;
            psBody.partner_name = primaryAlloc.partner_name;
            psBody.metadata.partner_id = primaryAlloc.partner_id;
            psBody.metadata.partner_name = primaryAlloc.partner_name;
          }
          if (splitPlan.activeAllocations.length > 0) {
            psBody.odiya_share_kobo = splitPlan.shoppappShareKobo;
            psBody.odiya_commission_kobo = splitPlan.shoppappCommissionKobo;
            psBody.hosting_fee_kobo = splitPlan.hostingFeeKobo;
            psBody.split_allocations = splitPlan.activeAllocations;
            if (splitPlan.activeAllocations.length === 1) {
              const single = splitPlan.activeAllocations[0];
              psBody.subaccount = single.subaccount;
              const txCharge = Math.max(0, splitPlan.amountKobo - single.partner_net_kobo);
              if (txCharge > 0) psBody.transaction_charge = txCharge;
            }
          }
          const initRes = await fetch(sbUrl + "/functions/v1/paystack-init", {
            method: "POST",
            headers: sbHeaders({ "Content-Type": "application/json" }),
            body: JSON.stringify(psBody)
          });
          const initJson = await initRes.json().catch(function() { return {}; });
          const authUrl = (initJson.data && initJson.data.authorization_url) || initJson.authorization_url || "";
          if (initRes.ok && authUrl && authUrl.startsWith("https://")) {
            clearCart();
            window.location.href = authUrl;
            return;
          } else {
            clearCart();
            switchTab("track");
            showGlobalAlert("Order " + orderId + " saved, but Paystack checkout is not ready yet (" + (initJson.message || ("HTTP " + initRes.status)) + "). You can track your order below.", false);
            return;
          }
        } else {
          clearCart();
          switchTab("track");
          showGlobalAlert("✅ Order " + orderId + " sent to Admin! Track status anytime below.", true);
        }
      } catch (err) {
        showGlobalAlert("❌ " + err.message, false);
      } finally {
        btn.disabled = false;
        btn.innerText = "🔒 Complete Checkout & Pay Now";
      }
    }

    async function verifyPaystackCallbackIfPresent() {
      const ref = params.get("reference") || params.get("trxref") || params.get("paystack_ref");
      if (!ref || !sbUrl || !sbKey) return;
      try {
        const res = await fetch(sbUrl + "/functions/v1/paystack-verify", {
          method: "POST",
          headers: sbHeaders({ "Content-Type": "application/json" }),
          body: JSON.stringify({ reference: ref })
        });
        const json = await res.json().catch(function() { return {}; });
        const status = String((json.data && json.data.status) || "").toLowerCase();
        switchTab("track");
        if (status === "success") {
          showGlobalAlert("✅ Paystack payment verified (Ref: " + ref + ")! Payment & Order CONFIRMED.", true);
        } else {
          showGlobalAlert("⏳ Payment " + (status === "failed" || status === "abandoned" ? "failed or incomplete" : "is still pending") + " (Ref: " + ref + "). Confirmation happens automatically once Shoppapp is credited (24h Escrow protection) — or try again / use another Paystack gateway.", false);
        }
      } catch (err) {
        showGlobalAlert("Could not auto-verify Paystack reference " + ref + ": " + err.message, false);
      }
    }

    async function trackOrders() {
      const q = document.getElementById("trackQuery").value.trim();
      const box = document.getElementById("trackResults");
      if (!q) {
        box.innerHTML = '<div class="empty">Enter your phone number or Order ID first.</div>';
        return;
      }
      box.innerHTML = '<div class="empty">Checking live order status...</div>';
      try {
        const digits = q.replace(/\D/g, "");
        const filter = q.toUpperCase().startsWith("ORD")
          ? ("order_id=ilike.*" + encodeURIComponent(q) + "*")
          : ("customer_phone=ilike.*" + encodeURIComponent(digits.length >= 7 ? digits.slice(-10) : q) + "*");
        const res = await fetch(sbUrl + "/rest/v1/orders?" + filter + "&select=order_id,customer_name,items_summary,total_amount,status,payment_method,payment_reference,verification_note,dispatch_rider_whatsapp,created_at&order=created_at.desc.nullslast&limit=20", {
          headers: sbHeaders()
        });
        if (!res.ok) throw new Error("HTTP " + res.status);
        const rows = await res.json();
        if (!rows.length) {
          box.innerHTML = '<div class="empty">No matching orders found for "' + escapeHtml(q) + '".</div>';
          return;
        }
        box.innerHTML = rows.map(function(o) {
          const st = String(o.status || "PENDING_VERIFICATION");
          const badgeClass = st === "DELIVERED" || st === "CONFIRMED" ? "badge-ok" : (st === "CANCELLED" ? "" : "badge-warn");
          const rider = (o.dispatch_rider_whatsapp || "").replace(/\D/g, "");
          const riderHtml = rider
            ? '<a class="btn btn-green btn-sm" style="margin-top:8px;" target="_blank" rel="noopener" href="https://wa.me/' + escapeHtml(rider) + '">💬 WhatsApp Dispatch Rider</a>'
            : '';
          return '<div class="order-card">' +
            '<div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:6px;">' +
              '<strong>' + escapeHtml(o.order_id) + '</strong>' +
              '<span class="badge ' + badgeClass + '">' + escapeHtml(st.replace(/_/g, " ")) + '</span>' +
            '</div>' +
            '<div style="font-size:13px;color:#A7F3D0;margin-bottom:4px;">' + escapeHtml(o.items_summary || "Items") + '</div>' +
            '<div style="font-size:14px;font-weight:900;color:#FDE68A;">₦' + Math.round(Number(o.total_amount || 0)).toLocaleString("en-NG") + ' • ' + escapeHtml(o.payment_method || "") + '</div>' +
            (o.verification_note ? '<div style="font-size:12px;color:#FFFFFF;margin-top:4px;">Note: ' + escapeHtml(o.verification_note) + '</div>' : '') +
            riderHtml +
          '</div>';
        }).join("");
      } catch (err) {
        box.innerHTML = '<div class="empty">Could not fetch orders: ' + escapeHtml(err.message) + '</div>';
      }
    }

    async function mirrorPreOrderToStorage(payloadSnake) {
      const camelObj = {
        id: payloadSnake.id,
        customerId: payloadSnake.customer_id || "guest",
        customerName: payloadSnake.customer_name || "Valued Customer",
        customerPhone: payloadSnake.customer_phone || "",
        productName: payloadSnake.product_name || "",
        brandName: payloadSnake.brand_name || "",
        category: payloadSnake.category || "Clothes",
        preferredSize: payloadSnake.preferred_size || "Standard",
        preferredColor: payloadSnake.preferred_color || "Any",
        targetBudget: Number(payloadSnake.target_budget || 0) || 0,
        description: payloadSnake.description || "",
        photoUrl: payloadSnake.photo_url || "",
        status: payloadSnake.status || "PENDING",
        createdAt: Number(payloadSnake.created_at || Date.now()),
        adminResponse: payloadSnake.admin_response || "",
        adminQuotedPrice: Number(payloadSnake.admin_quoted_price || 0) || 0,
        customerReply: payloadSnake.customer_reply || ""
      };
      const buckets = ["product-media", "shop-receipts"];
      let existing = [];
      for (let i = 0; i < buckets.length; i++) {
        try {
          const r = await fetch(sbUrl + "/storage/v1/object/public/" + buckets[i] + "/system/pre_orders.json?t=" + Date.now());
          if (r.ok) {
            const arr = await r.json();
            if (Array.isArray(arr)) { existing = arr; break; }
          }
        } catch (_) {}
      }
      const merged = [camelObj].concat(existing.filter(function(item) { return item && item.id !== camelObj.id; }));
      for (let i = 0; i < buckets.length; i++) {
        try {
          const up = await fetch(sbUrl + "/storage/v1/object/" + buckets[i] + "/system/pre_orders.json", {
            method: "POST",
            headers: sbHeaders({ "Content-Type": "application/json", "x-upsert": "true" }),
            body: JSON.stringify(merged)
          });
          if (up.ok) return true;
        } catch (_) {}
      }
      return false;
    }

    async function submitPreOrder() {
      if (navigator.onLine === false) {
        showGlobalAlert("You are offline. Reconnect to send your pre-order request.", false);
        return;
      }
      const name = document.getElementById("poName").value.trim();
      const phone = document.getElementById("poPhone").value.trim();
      const product = document.getElementById("poProduct").value.trim();
      if (!name || !phone || !product) {
        showGlobalAlert("Please fill in your Name, Phone Number, and Product Name.", false);
        return;
      }
      const btn = document.getElementById("submitPreOrderBtn");
      btn.disabled = true;
      btn.innerText = "⏳ Sending to Admin...";
      try {
        localStorage.setItem("odiya_customer_name", name);
        localStorage.setItem("odiya_customer_phone", phone);
        applyPermanentCustomerCredentials();
        const preId = "PRE-WEB-" + Date.now().toString().slice(-8);
        const payload = {
          id: preId,
          customer_id: "web-" + phone.replace(/\D/g, "").slice(-10),
          customer_name: name,
          customer_phone: phone,
          product_name: product,
          brand_name: document.getElementById("poBrand").value.trim(),
          category: document.getElementById("poCategory").value,
          preferred_size: document.getElementById("poSize").value.trim() || "Standard",
          preferred_color: document.getElementById("poColor").value.trim() || "Any",
          target_budget: Number(document.getElementById("poBudget").value || 0) || 0,
          description: document.getElementById("poDesc").value.trim(),
          photo_url: "",
          status: "PENDING",
          created_at: Date.now(),
          admin_response: "",
          admin_quoted_price: 0,
          customer_reply: ""
        };
        let tableOk = false;
        let tableErrMsg = "";
        try {
          const res = await fetch(sbUrl + "/rest/v1/pre_orders?on_conflict=id", {
            method: "POST",
            headers: sbHeaders({ "Content-Type": "application/json", "Prefer": "resolution=merge-duplicates,return=minimal" }),
            body: JSON.stringify(payload)
          });
          if (res.ok) {
            tableOk = true;
          } else {
            const errTxt = await res.text();
            tableErrMsg = "HTTP " + res.status + ": " + errTxt.slice(0, 120);
          }
        } catch (netErr) {
          tableErrMsg = netErr.message;
        }
        const storageOk = await mirrorPreOrderToStorage(payload);
        if (!tableOk && !storageOk) {
          throw new Error(tableErrMsg || "Pre-order cloud endpoint rejected write.");
        }
        document.getElementById("poProduct").value = "";
        document.getElementById("poDesc").value = "";
        document.getElementById("poLookupPhone").value = phone;
        showGlobalAlert("✅ Pre-Order (" + preId + ") sent directly to Admin!", true);
        loadMyPreOrders();
      } catch (err) {
        showGlobalAlert("❌ Pre-order failed: " + err.message, false);
      } finally {
        btn.disabled = false;
        btn.innerText = "🚀 Send Pre-Order Request to Admin";
      }
    }

    async function loadMyPreOrders() {
      const q = document.getElementById("poLookupPhone").value.trim();
      const box = document.getElementById("preOrderResults");
      if (!q) {
        box.innerHTML = '<div class="empty">Enter your phone number to view pre-order quotes.</div>';
        return;
      }
      box.innerHTML = '<div class="empty">Loading pre-order status...</div>';
      try {
        const digits = q.replace(/\D/g, "");
        const needle = digits.length >= 7 ? digits.slice(-10) : q;
        let rows = [];
        try {
          const res = await fetch(sbUrl + "/rest/v1/pre_orders?customer_phone=ilike.*" + encodeURIComponent(needle) + "*&select=id,product_name,brand_name,status,target_budget,admin_response,admin_quoted_price,created_at&order=created_at.desc.nullslast&limit=20", {
            headers: sbHeaders()
          });
          if (res.ok) rows = await res.json();
        } catch (_) {}
        if (!rows.length) {
          const buckets = ["product-media", "shop-receipts"];
          for (let i = 0; i < buckets.length; i++) {
            try {
              const sRes = await fetch(sbUrl + "/storage/v1/object/public/" + buckets[i] + "/system/pre_orders.json?t=" + Date.now());
              if (sRes.ok) {
                const arr = await sRes.json();
                if (Array.isArray(arr)) {
                  rows = arr.filter(function(item) {
                    const p = String((item && (item.customerPhone || item.customer_phone)) || "").replace(/\D/g, "");
                    return needle && p.indexOf(needle) >= 0;
                  }).map(function(item) {
                    return {
                      id: item.id,
                      product_name: item.productName || item.product_name,
                      brand_name: item.brandName || item.brand_name,
                      status: item.status || "PENDING",
                      target_budget: item.targetBudget || item.target_budget || 0,
                      admin_response: item.adminResponse || item.admin_response || "",
                      admin_quoted_price: item.adminQuotedPrice || item.admin_quoted_price || 0
                    };
                  });
                  if (rows.length) break;
                }
              }
            } catch (_) {}
          }
        }
        if (!rows.length) {
          box.innerHTML = '<div class="empty">No pre-orders found for this phone number yet.</div>';
          return;
        }
        box.innerHTML = rows.map(function(po) {
          const quote = Number(po.admin_quoted_price || 0);
          return '<div class="order-card">' +
            '<div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px;">' +
              '<strong>' + escapeHtml(po.product_name) + '</strong>' +
              '<span class="badge">' + escapeHtml(po.status || "PENDING") + '</span>' +
            '</div>' +
            (po.brand_name ? '<div style="font-size:12px;color:#A7F3D0;">Brand: ' + escapeHtml(po.brand_name) + '</div>' : '') +
            (quote > 0 ? '<div style="font-size:14px;font-weight:900;color:#FDE68A;margin-top:4px;">Admin Quoted Price: ₦' + Math.round(quote).toLocaleString("en-NG") + '</div>' : '') +
            (po.admin_response ? '<div style="font-size:13px;color:#FFFFFF;margin-top:4px;">Admin Reply: ' + escapeHtml(po.admin_response) + '</div>' : '<div style="font-size:12px;color:#A7F3D0;margin-top:4px;">Waiting for Admin quote...</div>') +
          '</div>';
        }).join("");
      } catch (err) {
        box.innerHTML = '<div class="empty">Could not load pre-orders: ' + escapeHtml(err.message) + '</div>';
      }
    }

    // =========================================================================
    // DYNAMIC CATALOG QR CODE GENERATOR (Pure-JS ISO/IEC 18004 Versions 1..18)
    // =========================================================================
    const QR_GF_EXP = new Uint8Array(512);
    const QR_GF_LOG = new Uint8Array(256);
    (function initQrGf() {
      let x = 1;
      for (let i = 0; i < 255; i++) {
        QR_GF_EXP[i] = x;
        QR_GF_LOG[x] = i;
        x <<= 1;
        if (x & 0x100) x ^= 0x11d;
      }
      for (let i = 255; i < 512; i++) QR_GF_EXP[i] = QR_GF_EXP[i - 255];
    })();

    function qrGfMul(a, b) {
      return (a === 0 || b === 0) ? 0 : QR_GF_EXP[QR_GF_LOG[a] + QR_GF_LOG[b]];
    }

    function qrRsRemainder(data, ecCount) {
      let gen = [1];
      for (let i = 0; i < ecCount; i++) {
        const next = new Array(gen.length + 1).fill(0);
        const factor = QR_GF_EXP[i];
        for (let j = 0; j < gen.length; j++) {
          next[j] ^= gen[j];
          next[j + 1] ^= qrGfMul(gen[j], factor);
        }
        gen = next;
      }
      const rem = new Array(ecCount).fill(0);
      for (let i = 0; i < data.length; i++) {
        const top = data[i] ^ rem[0];
        for (let j = 0; j < ecCount - 1; j++) {
          rem[j] = rem[j + 1] ^ qrGfMul(gen[j + 1], top);
        }
        rem[ecCount - 1] = qrGfMul(gen[ecCount], top);
      }
      return rem;
    }

    // ECC Level L capacity & block layout [totalCW, ecPerBlk, g1Count, g1Data, g2Count, g2Data]
    const QR_SPEC_L = [
      null,
      [26, 7, 1, 19, 0, 0],
      [44, 10, 1, 34, 0, 0],
      [70, 15, 1, 55, 0, 0],
      [100, 20, 1, 80, 0, 0],
      [134, 26, 1, 108, 0, 0],
      [172, 18, 2, 68, 0, 0],
      [196, 20, 2, 78, 0, 0],
      [242, 24, 2, 97, 0, 0],
      [292, 30, 2, 116, 0, 0],
      [346, 18, 2, 68, 2, 69],
      [404, 20, 4, 81, 0, 0],
      [466, 24, 2, 92, 2, 93],
      [532, 26, 4, 107, 0, 0],
      [581, 30, 3, 115, 1, 116],
      [655, 22, 5, 87, 1, 88],
      [733, 24, 5, 98, 1, 99],
      [815, 28, 1, 107, 5, 108],
      [901, 30, 5, 120, 1, 121]
    ];

    const QR_ALIGN = [
      [], [], [6,18], [6,22], [6,26], [6,30], [6,34], [6,22,38], [6,24,42],
      [6,26,46], [6,28,50], [6,30,54], [6,32,58], [6,34,62], [6,26,46,66],
      [6,26,48,70], [6,26,50,74], [6,30,54,78], [6,30,56,82]
    ];

    const QR_FORMAT_L = [
      0x77c4, 0x72f3, 0x7daa, 0x789d, 0x662f, 0x6318, 0x6c41, 0x6976
    ];

    const QR_VER_BITS = {
      7: 0x07c94, 8: 0x085bc, 9: 0x09a99, 10: 0x0a4d3, 11: 0x0bbf6, 12: 0x0c762,
      13: 0x0d847, 14: 0x0e60d, 15: 0x0f928, 16: 0x10b78, 17: 0x1145d, 18: 0x12a17
    };

    function encodeUtf8Bytes(str) {
      if (typeof TextEncoder !== "undefined") return Array.from(new TextEncoder().encode(str));
      const enc = unescape(encodeURIComponent(str));
      const arr = [];
      for (let i = 0; i < enc.length; i++) arr.push(enc.charCodeAt(i) & 0xff);
      return arr;
    }

    function generateQrMatrix(text) {
      const bytes = encodeUtf8Bytes(String(text || ""));
      let ver = 0;
      for (let v = 1; v < QR_SPEC_L.length; v++) {
        const sp = QR_SPEC_L[v];
        const totalData = sp[2] * sp[3] + sp[4] * sp[5];
        const headerBits = v < 10 ? 12 : 20;
        const maxDataBytes = Math.floor((totalData * 8 - headerBits) / 8);
        if (bytes.length <= maxDataBytes) { ver = v; break; }
      }
      if (!ver) return null;

      const spec = QR_SPEC_L[ver];
      const totalDataCW = spec[2] * spec[3] + spec[4] * spec[5];
      const bits = [];
      function pushBits(val, len) {
        for (let i = len - 1; i >= 0; i--) bits.push((val >> i) & 1);
      }
      pushBits(4, 4); // Byte mode indicator
      pushBits(bytes.length, ver < 10 ? 8 : 16);
      for (let i = 0; i < bytes.length; i++) pushBits(bytes[i], 8);
      for (let i = 0; i < 4 && bits.length < totalDataCW * 8; i++) bits.push(0);
      while (bits.length % 8 !== 0) bits.push(0);
      const dataCWs = [];
      for (let i = 0; i < bits.length; i += 8) {
        let b = 0;
        for (let k = 0; k < 8; k++) b = (b << 1) | bits[i + k];
        dataCWs.push(b);
      }
      let padToggle = true;
      while (dataCWs.length < totalDataCW) {
        dataCWs.push(padToggle ? 0xec : 0x11);
        padToggle = !padToggle;
      }

      const dataBlocks = [];
      const ecBlocks = [];
      let offset = 0;
      for (let g = 0; g < 2; g++) {
        const blkCount = spec[2 + g * 2];
        const blkLen = spec[3 + g * 2];
        for (let b = 0; b < blkCount; b++) {
          const slice = dataCWs.slice(offset, offset + blkLen);
          offset += blkLen;
          dataBlocks.push(slice);
          ecBlocks.push(qrRsRemainder(slice, spec[1]));
        }
      }

      const finalBits = [];
      const maxBlkData = Math.max(spec[3], spec[5]);
      for (let i = 0; i < maxBlkData; i++) {
        for (let b = 0; b < dataBlocks.length; b++) {
          if (i < dataBlocks[b].length) {
            const cw = dataBlocks[b][i];
            for (let k = 7; k >= 0; k--) finalBits.push((cw >> k) & 1);
          }
        }
      }
      for (let i = 0; i < spec[1]; i++) {
        for (let b = 0; b < ecBlocks.length; b++) {
          const cw = ecBlocks[b][i];
          for (let k = 7; k >= 0; k--) finalBits.push((cw >> k) & 1);
        }
      }

      const size = 17 + ver * 4;
      const baseMods = Array.from({ length: size }, function() { return new Array(size).fill(-1); });
      const isFunc = Array.from({ length: size }, function() { return new Array(size).fill(false); });

      function setFunc(r, c, dark) {
        if (r >= 0 && r < size && c >= 0 && c < size) {
          baseMods[r][c] = dark ? 1 : 0;
          isFunc[r][c] = true;
        }
      }

      function drawFinder(topR, leftC) {
        for (let dr = -1; dr <= 7; dr++) {
          for (let dc = -1; dc <= 7; dc++) {
            const r = topR + dr;
            const c = leftC + dc;
            if (r < 0 || r >= size || c < 0 || c >= size) continue;
            const inOuter = (dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6) && (dr === 0 || dr === 6 || dc === 0 || dc === 6);
            const inInner = (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4);
            setFunc(r, c, inOuter || inInner);
          }
        }
      }

      drawFinder(0, 0);
      drawFinder(0, size - 7);
      drawFinder(size - 7, 0);

      for (let i = 8; i < size - 8; i++) {
        setFunc(6, i, i % 2 === 0);
        setFunc(i, 6, i % 2 === 0);
      }

      const alignPos = QR_ALIGN[ver] || [];
      for (let i = 0; i < alignPos.length; i++) {
        for (let j = 0; j < alignPos.length; j++) {
          const cr = alignPos[i], cc = alignPos[j];
          if ((cr < 9 && cc < 9) || (cr < 9 && cc > size - 9) || (cr > size - 9 && cc < 9)) continue;
          for (let dr = -2; dr <= 2; dr++) {
            for (let dc = -2; dc <= 2; dc++) {
              setFunc(cr + dr, cc + dc, Math.max(Math.abs(dr), Math.abs(dc)) !== 1);
            }
          }
        }
      }

      setFunc(size - 8, 8, true);

      // Reserve format areas
      for (let i = 0; i <= 8; i++) {
        if (i !== 6) { setFunc(8, i, false); setFunc(i, 8, false); }
      }
      for (let i = 0; i < 8; i++) {
        setFunc(8, size - 1 - i, false);
        if (i < 7) setFunc(size - 1 - i, 8, false);
      }

      if (ver >= 7 && QR_VER_BITS[ver]) {
        const vBits = QR_VER_BITS[ver];
        for (let i = 0; i < 18; i++) {
          const dark = ((vBits >> i) & 1) === 1;
          const a = Math.floor(i / 3), b = i % 3;
          setFunc(a, size - 11 + b, dark);
          setFunc(size - 11 + b, a, dark);
        }
      }

      // Place data bits in zig-zag
      let bitIdx = 0;
      let up = true;
      for (let right = size - 1; right >= 1; right -= 2) {
        if (right === 6) right = 5;
        for (let step = 0; step < size; step++) {
          const r = up ? (size - 1 - step) : step;
          for (let dx = 0; dx < 2; dx++) {
            const c = right - dx;
            if (!isFunc[r][c]) {
              baseMods[r][c] = (bitIdx < finalBits.length) ? finalBits[bitIdx++] : 0;
            }
          }
        }
        up = !up;
      }

      function applyMaskAndFormat(maskId) {
        const g = baseMods.map(function(row) { return row.slice(); });
        for (let r = 0; r < size; r++) {
          for (let c = 0; c < size; c++) {
            if (!isFunc[r][c]) {
              let inv = false;
              if (maskId === 0) inv = (r + c) % 2 === 0;
              else if (maskId === 1) inv = r % 2 === 0;
              else if (maskId === 2) inv = c % 3 === 0;
              else if (maskId === 3) inv = (r + c) % 3 === 0;
              else if (maskId === 4) inv = (Math.floor(r / 2) + Math.floor(c / 3)) % 2 === 0;
              else if (maskId === 5) inv = ((r * c) % 2 + (r * c) % 3) === 0;
              else if (maskId === 6) inv = (((r * c) % 2 + (r * c) % 3) % 2) === 0;
              else inv = (((r + c) % 2 + (r * c) % 3) % 2) === 0;
              if (inv) g[r][c] ^= 1;
            }
          }
        }
        const fmt = QR_FORMAT_L[maskId];
        for (let i = 0; i < 15; i++) {
          const b = (fmt >> i) & 1;
          if (i < 6) g[8][i] = b;
          else if (i < 8) g[8][i + 1] = b;
          else g[14 - i][8] = b;

          if (i < 7) g[size - 1 - i][8] = b;
          else if (i === 7) g[8][size - 8] = b;
          else g[8][size - 15 + i] = b;
        }
        return g;
      }

      function scorePenalty(g) {
        let p = 0;
        for (let r = 0; r < size; r++) {
          let run = 1;
          for (let c = 1; c < size; c++) {
            if (g[r][c] === g[r][c - 1]) {
              run++;
              if (run === 5) p += 3;
              else if (run > 5) p += 1;
            } else run = 1;
          }
        }
        for (let c = 0; c < size; c++) {
          let run = 1;
          for (let r = 1; r < size; r++) {
            if (g[r][c] === g[r - 1][c]) {
              run++;
              if (run === 5) p += 3;
              else if (run > 5) p += 1;
            } else run = 1;
          }
        }
        for (let r = 0; r < size - 1; r++) {
          for (let c = 0; c < size - 1; c++) {
            const v = g[r][c];
            if (v === g[r][c + 1] && v === g[r + 1][c] && v === g[r + 1][c + 1]) p += 3;
          }
        }
        return p;
      }

      let bestGrid = null;
      let bestScore = Infinity;
      for (let m = 0; m < 8; m++) {
        const cand = applyMaskAndFormat(m);
        const sc = scorePenalty(cand);
        if (sc < bestScore) { bestScore = sc; bestGrid = cand; }
      }
      return bestGrid;
    }

    function getCurrentCatalogShareUrl() {
      const searchInput = document.getElementById("searchBox");
      const qVal = searchInput ? searchInput.value.trim() : "";
      try {
        const baseClean = window.location.protocol.startsWith("http")
          ? (window.location.origin + window.location.pathname)
          : "https://deprosman-1.github.io/shopping-247-app/";
        const u = new URL(baseClean);
        u.searchParams.set("open_app", "1");
        u.searchParams.set("ver", APP_VERSION_NAME);
        u.searchParams.set("build", String(APP_VERSION_CODE));
        if (sbUrl && sbKey) {
          u.searchParams.set("sb_url", sbUrl);
          u.searchParams.set("sb_key", sbKey);
        }
        if (selectedCategory && selectedCategory !== "All") {
          u.searchParams.set("cat", selectedCategory);
        }
        if (qVal) {
          u.searchParams.set("q", qVal);
        }
        return u.toString();
      } catch (_) {
        const parts = [
          "open_app=1",
          "ver=" + encodeURIComponent(APP_VERSION_NAME),
          "build=" + encodeURIComponent(String(APP_VERSION_CODE))
        ];
        if (sbUrl && sbKey) {
          parts.push("sb_url=" + encodeURIComponent(sbUrl));
          parts.push("sb_key=" + encodeURIComponent(sbKey));
        }
        if (selectedCategory && selectedCategory !== "All") parts.push("cat=" + encodeURIComponent(selectedCategory));
        if (qVal) parts.push("q=" + encodeURIComponent(qVal));
        return "https://deprosman-1.github.io/shopping-247-app/?" + parts.join("&");
      }
    }

    function renderQrToCanvas(canvas, content, targetPx) {
      if (!canvas) return false;
      const matrix = generateQrMatrix(content);
      if (!matrix) return false;
      const ctx = canvas.getContext("2d");
      if (!ctx) return false;
      const quiet = 3;
      const totalMods = matrix.length + quiet * 2;
      const modPx = Math.max(3, Math.floor((targetPx || 210) / totalMods));
      const pxSize = totalMods * modPx;
      canvas.width = pxSize;
      canvas.height = pxSize;
      ctx.fillStyle = "#FFFFFF";
      ctx.fillRect(0, 0, pxSize, pxSize);
      ctx.fillStyle = "#052E16";
      for (let r = 0; r < matrix.length; r++) {
        for (let c = 0; c < matrix.length; c++) {
          if (matrix[r][c] === 1) {
            ctx.fillRect((c + quiet) * modPx, (r + quiet) * modPx, modPx, modPx);
          }
        }
      }
      return true;
    }

    function updateDynamicCatalogQr() {
      const url = getCurrentCatalogShareUrl();
      const canvas = document.getElementById("catalogQrCanvas");
      const previewEl = document.getElementById("catalogQrUrlPreview");
      const scopeEl = document.getElementById("catalogQrScope");
      const searchInput = document.getElementById("searchBox");
      const qVal = searchInput ? searchInput.value.trim() : "";

      if (scopeEl) {
        const parts = [];
        parts.push(selectedCategory && selectedCategory !== "All" ? ("Category: " + selectedCategory) : "All Products");
        if (qVal) parts.push("Search: \"" + qVal + "\"");
        scopeEl.innerText = parts.join(" • ");
      }
      if (previewEl) previewEl.innerText = url;
      renderQrToCanvas(canvas, url, 210);
    }

    function toggleCatalogQrCard() {
      const card = document.getElementById("catalogQrCard");
      const btn = document.getElementById("toggleCatalogQrBtn");
      if (!card) return;
      const isHidden = card.style.display === "none";
      card.style.display = isHidden ? "block" : "none";
      if (btn) btn.innerText = isHidden ? "📱 Hide QR" : "📱 Catalog QR";
      if (isHidden) updateDynamicCatalogQr();
    }

    function openCatalogQrSingleClick() {
      const activeCat = (typeof selectedCategory !== "undefined" ? selectedCategory : urlCatParam);
      const searchEl = document.getElementById("searchBox");
      const activeQ = searchEl ? searchEl.value.trim() : urlSearchParam;
      if (isAndroid) {
        const liveLinks = buildAppDeepLinks(activeCat, activeQ);
        window.location.href = (isChromeAndroid || isWebView) ? liveLinks.androidIntentLink : liveLinks.customSchemeLink;
      } else {
        const url = getCurrentCatalogShareUrl();
        window.open(url, "_blank", "noopener");
      }
    }

    function copyCatalogQrLink() {
      const url = getCurrentCatalogShareUrl();
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(url).then(function() {
          showGlobalAlert("✅ Catalog storefront link copied! Ready to paste or share.", true);
        }).catch(function() {
          window.prompt("Copy Catalog Storefront Link:", url);
        });
      } else {
        window.prompt("Copy Catalog Storefront Link:", url);
      }
    }

    function shareCatalogOnWhatsApp() {
      const url = getCurrentCatalogShareUrl();
      const scope = (document.getElementById("catalogQrScope") && document.getElementById("catalogQrScope").innerText) || "Live Catalog";
      const txt = "🛍️ Shop $safeHtmlName (" + scope + "):\n" + url;
      window.open("https://api.whatsapp.com/send?text=" + encodeURIComponent(txt), "_blank", "noopener");
    }

    function downloadCatalogQrPoster() {
      const url = getCurrentCatalogShareUrl();
      const matrix = generateQrMatrix(url);
      if (!matrix) {
        showGlobalAlert("Could not render QR image for current link.", false);
        return;
      }
      const poster = document.createElement("canvas");
      poster.width = 760;
      poster.height = 940;
      const pctx = poster.getContext("2d");
      pctx.fillStyle = "#FFFFFF";
      pctx.fillRect(0, 0, poster.width, poster.height);
      pctx.fillStyle = "#064E3B";
      pctx.fillRect(24, 24, poster.width - 48, 128);
      pctx.fillStyle = "#FFFFFF";
      pctx.font = "bold 36px sans-serif";
      pctx.textAlign = "center";
      pctx.fillText("$safeHtmlName", poster.width / 2, 82);
      const scope = (document.getElementById("catalogQrScope") && document.getElementById("catalogQrScope").innerText) || "All Products";
      pctx.fillStyle = "#A7F3D0";
      pctx.font = "bold 20px sans-serif";
      pctx.fillText("Scan to Browse: " + scope, poster.width / 2, 122);

      const qrTargetSide = 580;
      const quiet = 3;
      const modPx = Math.floor(qrTargetSide / (matrix.length + quiet * 2));
      const drawnSide = (matrix.length + quiet * 2) * modPx;
      const qrLeft = Math.floor((poster.width - drawnSide) / 2);
      const qrTop = 188;
      pctx.fillStyle = "#052E16";
      for (let r = 0; r < matrix.length; r++) {
        for (let c = 0; c < matrix.length; c++) {
          if (matrix[r][c] === 1) {
            pctx.fillRect(qrLeft + (c + quiet) * modPx, qrTop + (r + quiet) * modPx, modPx, modPx);
          }
        }
      }
      pctx.fillStyle = "#0F172A";
      pctx.font = "bold 24px sans-serif";
      pctx.fillText("Point Phone Camera or QR Scanner Here • " + APP_VERSION_LABEL, poster.width / 2, 835);
      pctx.fillStyle = "#047857";
      pctx.font = "16px monospace";
      pctx.fillText(url.length > 68 ? (url.slice(0, 65) + "...") : url, poster.width / 2, 875);

      const link = document.createElement("a");
      link.download = "Shoppapp_Catalog_QR_Poster.png";
      link.href = poster.toDataURL("image/png");
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      showGlobalAlert("🖼️ Downloaded scannable Catalog QR Poster PNG!", true);
    }

    applyPermanentCustomerCredentials();
    updateWishlistBadge();
    renderWishlist();
    updateCartBadge();
    updateDynamicCatalogQr();
    loadLiveCatalog();
    verifyPaystackCallbackIfPresent();
  </script>
</body>
</html>
        """.trimIndent()
    }

    fun writePortalToUri(
        context: Context,
        targetUri: Uri,
        sbUrl: String,
        sbKey: String,
        storeName: String = "Shoppapp",
        storePhone: String = "",
        storeAddress: String = "",
        storeEmail: String = "",
        apkDownloadUrl: String = "",
        appVersionName: String = com.example.BuildConfig.VERSION_NAME,
        appVersionCode: Int = com.example.BuildConfig.VERSION_CODE
    ): Boolean {
        return try {
            val html = buildStorePortalHtml(
                sbUrl = sbUrl,
                sbKey = sbKey,
                storeName = storeName,
                storePhone = storePhone,
                storeAddress = storeAddress,
                storeEmail = storeEmail,
                apkDownloadUrl = apkDownloadUrl,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode
            )
            context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                out.write(html.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Saves index.html directly to the phone's public Downloads/shoppapp_portal/ folder on Android 10+
     * with zero storage permissions so the user can find it immediately in the Files app -> Downloads.
     */
    fun savePortalToDownloads(
        context: Context,
        sbUrl: String,
        sbKey: String,
        storeName: String = "Shoppapp",
        storePhone: String = "",
        storeAddress: String = "",
        storeEmail: String = "",
        apkDownloadUrl: String = "",
        appVersionName: String = com.example.BuildConfig.VERSION_NAME,
        appVersionCode: Int = com.example.BuildConfig.VERSION_CODE
    ): String? {
        val html = buildStorePortalHtml(
            sbUrl = sbUrl,
            sbKey = sbKey,
            storeName = storeName,
            storePhone = storePhone,
            storeAddress = storeAddress,
            storeEmail = storeEmail,
            apkDownloadUrl = apkDownloadUrl,
            appVersionName = appVersionName,
            appVersionCode = appVersionCode
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                val relPath = "${Environment.DIRECTORY_DOWNLOADS}/shoppapp_portal"
                val existingUri = resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Downloads._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                    arrayOf("index.html", "$relPath/"),
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(0)
                        Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
                    } else null
                }

                val targetUri = existingUri ?: resolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, "index.html")
                        put(MediaStore.MediaColumns.MIME_TYPE, "text/html")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    }
                )

                if (targetUri != null) {
                    resolver.openOutputStream(targetUri, "wt")?.use { out ->
                        out.write(html.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                    return "Downloads/shoppapp_portal/index.html"
                }
            } catch (_: Exception) {
                // Fall back to app-scoped filesDir share
            }
        }
        return null
    }

    fun exportAndSharePortalHtml(
        context: Context,
        sbUrl: String,
        sbKey: String,
        storeName: String = "Shoppapp",
        storePhone: String = "",
        storeAddress: String = "",
        storeEmail: String = "",
        apkDownloadUrl: String = "",
        appVersionName: String = com.example.BuildConfig.VERSION_NAME,
        appVersionCode: Int = com.example.BuildConfig.VERSION_CODE
    ) {
        try {
            val html = buildStorePortalHtml(
                sbUrl = sbUrl,
                sbKey = sbKey,
                storeName = storeName,
                storePhone = storePhone,
                storeAddress = storeAddress,
                storeEmail = storeEmail,
                apkDownloadUrl = apkDownloadUrl,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode
            )
            val savedPath = savePortalToDownloads(
                context = context,
                sbUrl = sbUrl,
                sbKey = sbKey,
                storeName = storeName,
                storePhone = storePhone,
                storeAddress = storeAddress,
                storeEmail = storeEmail,
                apkDownloadUrl = apkDownloadUrl,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode
            )
            if (savedPath != null) {
                Toast.makeText(
                    context,
                    "✅ Saved to phone: $savedPath (open Files app → Downloads)",
                    Toast.LENGTH_LONG
                ).show()
            }

            val dir = File(context.filesDir, "web_portal").apply { if (!exists()) mkdirs() }
            val htmlFile = File(dir, "index.html")
            htmlFile.writeText(html, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "$APP_PACKAGE.fileprovider",
                htmlFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/html"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Shoppapp Live Web Portal (index.html)")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Upload this index.html file to your GitHub repository and enable GitHub Pages (Settings -> Pages) to get your instant free https://username.github.io/ store web address!"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Save or Upload index.html Web Portal"))
        } catch (e: Exception) {
            Toast.makeText(context, "Could not export Web Portal HTML: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
