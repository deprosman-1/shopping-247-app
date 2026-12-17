package com.example.data.remote

import android.util.Log
import com.example.data.model.AppUpdateManifest
import com.example.data.model.Customer
import com.example.data.model.ForwardedReceiptLog
import com.example.data.model.HostingPeriodUnit
import com.example.data.model.OfflinePreOrderPaymentStatus
import com.example.data.model.Order
import com.example.data.model.PartnerAgreementStatus
import com.example.data.model.PartnerFolderTransaction
import com.example.data.model.PartnerOrganization
import com.example.data.model.PartnerProductSubmission
import com.example.data.model.PartnerSubmissionStatus
import com.example.data.model.PartnerTransactionType
import com.example.data.model.PreOrderFulfillmentSource
import com.example.data.model.PreOrderRequest
import com.example.data.model.PreOrderStatus
import com.example.data.model.Product
import com.example.data.model.ProductColor
import com.example.data.model.StoreProfileConfig
import com.example.data.model.SupabaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class SupabasePushNotificationDto(
    val id: String,
    val targetCustomerId: String = "",
    val targetPhone: String = "",
    val targetEmail: String = "",
    val audience: String = "ALL",
    val category: String = "GENERAL",
    val title: String = "",
    val body: String = "",
    val referenceId: String = "",
    val dedupKey: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

class SupabaseSyncService(
    private var config: SupabaseConfig = SupabaseConfig()
) {
    private val dohCache = ConcurrentHashMap<String, List<InetAddress>>()

    private val dohClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private fun resolveViaDoh(hostname: String): List<InetAddress> {
        dohCache[hostname]?.let { if (it.isNotEmpty()) return it }
        val endpoints = listOf(
            "https://8.8.8.8/resolve?name=$hostname&type=A",
            "https://1.1.1.1/dns-query?name=$hostname&type=A",
            "https://dns.google/resolve?name=$hostname&type=A"
        )
        for (url in endpoints) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/dns-json")
                    .get()
                    .build()
                dohClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) continue
                    val body = resp.body?.string() ?: continue
                    val json = JSONObject(body)
                    val answers = json.optJSONArray("Answer") ?: continue
                    val addrs = mutableListOf<InetAddress>()
                    for (i in 0 until answers.length()) {
                        val ans = answers.getJSONObject(i)
                        if (ans.optInt("type") == 1) {
                            val ip = ans.optString("data").trim()
                            if (ip.isNotBlank()) {
                                addrs.add(InetAddress.getByName(ip))
                            }
                        }
                    }
                    if (addrs.isNotEmpty()) {
                        dohCache[hostname] = addrs
                        return addrs
                    }
                }
            } catch (e: Exception) {
                Log.w("SupabaseSyncService", "DoH lookup failed for $hostname via $url: ${e.message}")
            }
        }
        throw UnknownHostException("Unable to resolve host '$hostname' (System DNS & DoH lookup failed)")
    }

    private val smartDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            return try {
                Dns.SYSTEM.lookup(hostname)
            } catch (e: UnknownHostException) {
                Log.w("SupabaseSyncService", "System DNS failed for $hostname, trying DoH fallback...")
                resolveViaDoh(hostname)
            }
        }
    }

    private val client = OkHttpClient.Builder()
        .dns(smartDns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun updateConfig(newConfig: SupabaseConfig) {
        val cleaned = newConfig.copy(
            url = if (newConfig.url.isBlank()) "" else cleanUrl(newConfig.url),
            anonKey = sanitizeKey(newConfig.anonKey)
        )
        this.config = cleaned
    }

    fun getConfig(): SupabaseConfig = config

    fun sanitizeKey(rawKey: String): String {
        return rawKey
            .replace("\u200B", "")
            .replace("\uFEFF", "")
            .trim()
            .trim('"', '\'', '`')
            .replace("\\s+".toRegex(), "")
    }

    fun isPlaceholderConfig(url: String = config.url, key: String = config.anonKey): Boolean {
        val u = url.trim().lowercase()
        val k = key.trim().lowercase()
        return u.contains("gjs6srxqc2prdx42l343un.supabase.co") ||
            u.contains("your-project") ||
            u.contains("your_supabase") ||
            k.contains("your_supabase") ||
            k.contains("depros_supabase_public_anon_key") ||
            k.contains("dummy") ||
            u.isBlank() ||
            k.isBlank()
    }

    private fun extractKeyType(key: String): String {
        return when {
            key.startsWith("sb_publishable_") -> "Publishable Key"
            key.startsWith("sb_secret_") -> "Secret Key (UNSAFE)"
            key.startsWith("eyJ") && key.count { it == '.' } == 2 -> "Legacy Anon JWT"
            else -> "Custom Key"
        }
    }

    private fun extractJwtProjectRef(jwt: String): String? {
        return try {
            val parts = jwt.split(".")
            if (parts.size != 3) return null
            val decoded = android.util.Base64.decode(
                parts[1],
                android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
            )
            val json = JSONObject(String(decoded, Charsets.UTF_8))
            json.optString("ref").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun validateCredentialsBeforeRequest(): String? {
        val u = cleanUrl(config.url)
        val k = sanitizeKey(config.anonKey)
        if (u.isBlank()) {
            return "Supabase Project URL is empty. Copy it from Supabase Dashboard -> Project Settings -> Data API (https://xxxx.supabase.co)."
        }
        if (k.isBlank()) {
            return "Supabase API Key is empty. Copy your Publishable Key (sb_publishable_...) or Legacy anon key (eyJ...) from Project Settings -> API Keys."
        }
        if (isPlaceholderConfig(u, k)) {
            return "Placeholder credentials detected. Clear and paste your real Supabase Project URL (https://xxxx.supabase.co) & Publishable/Anon Key."
        }
        if (k.startsWith("sb_secret_")) {
            return "You entered a Secret Key (sb_secret_...). Supabase blocks Secret keys in client apps! Use the Publishable key (sb_publishable_...) or Legacy anon public key instead."
        }
        val host = try { java.net.URI(u).host ?: "" } catch (_: Exception) { "" }
        if (host.isBlank() || !host.contains(".")) {
            return "Invalid Project URL '$u'. Expected format: https://yourprojectref.supabase.co"
        }
        if (k.startsWith("eyJ") && k.count { it == '.' } == 2) {
            val keyRef = extractJwtProjectRef(k)
            val urlRef = host.substringBefore(".")
            if (keyRef != null && urlRef.isNotBlank() && keyRef != urlRef && host.endsWith(".supabase.co")) {
                return "Project Mismatch: Your URL points to '$urlRef', but your Legacy JWT key belongs to project '$keyRef'. Make sure URL and Key are from the same Supabase project."
            }
        }
        return null
    }

    private fun Request.Builder.addSupabaseAuthHeaders(): Request.Builder {
        val cleanKey = sanitizeKey(config.anonKey)
        header("apikey", cleanKey)
        header("Accept", "application/json")
        // Legacy anon keys are 3-part JWTs (eyJ...); new sb_publishable_ keys must NOT be sent as Bearer JWTs
        if (cleanKey.startsWith("eyJ") && cleanKey.count { it == '.' } == 2) {
            header("Authorization", "Bearer $cleanKey")
        }
        return this
    }

    private fun JSONObject.optCleanString(key: String, default: String = ""): String {
        if (isNull(key)) return default
        val v = optString(key, default)
        return if (v == "null") default else v
    }

    private fun toIsoTimestamp(millis: Long): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return sdf.format(java.util.Date(millis))
    }

    private fun parseCreatedAtMillis(obj: JSONObject): Long {
        if (obj.isNull("created_at")) return 0L
        val rawNum = obj.optLong("created_at", -1L)
        if (rawNum > 0L) return rawNum
        val str = obj.optCleanString("created_at")
        if (str.isBlank()) return 0L
        str.toLongOrNull()?.let { if (it > 0L) return it }
        // Parse ISO-8601 strings such as 2026-11-14T08:40:00.123456+00:00 or ...Z
        val normalized = str
            .replace("Z", "+0000")
            .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
            .replace(Regex("\\.(\\d{3})\\d+"), ".$1")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
                sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {}
        }
        return 0L
    }

    suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val validationErr = validateCredentialsBeforeRequest()
            if (validationErr != null) {
                return@withContext Result.failure(Exception(validationErr))
            }

            val baseUrl = cleanUrl(config.url)
            val cleanKey = sanitizeKey(config.anonKey)
            val host = try { java.net.URI(baseUrl).host ?: baseUrl } catch (_: Exception) { baseUrl }
            val keyType = extractKeyType(cleanKey)
            val projectRef = host.substringBefore(".")

            fun probeTable(table: String, selectCol: String): Pair<Int, String> {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/$table?select=$selectCol&limit=1")
                    .addSupabaseAuthHeaders()
                    .get()
                    .build()
                return client.newCall(req).execute().use { resp ->
                    resp.code to (resp.body?.string() ?: "")
                }
            }

            val (pCode, pBody) = probeTable("products", "id")
            if (pCode in 200..299) {
                val (cCode, cBody) = probeTable("customers", "id")
                val (oCode, oBody) = probeTable("orders", "order_id")
                val (poCode, _) = probeTable("pre_orders", "id")
                val issues = mutableListOf<String>()
                if (cCode !in 200..299) {
                    issues.add("customers (HTTP $cCode: ${cBody.ifBlank { "missing/RLS blocked" }.take(80)})")
                }
                if (oCode !in 200..299) {
                    issues.add("orders (HTTP $oCode: ${oBody.ifBlank { "missing/RLS blocked" }.take(80)})")
                }
                return@withContext if (issues.isEmpty()) {
                    val preOrderNote = if (poCode in 200..299) {
                        " & 'pre_orders' ready"
                    } else {
                        " (run updated SQL in SQL Editor to add 'pre_orders' table — using storage fallback meanwhile)"
                    }
                    Result.success("✅ Connected to '$host' ($keyType)! 'products', 'customers', 'orders'$preOrderNote (HTTP $pCode).")
                } else {
                    Result.failure(
                        Exception("Host '$host' & API Key are valid, and 'products' is ready, BUT these tables need setup/RLS in project '$projectRef': ${issues.joinToString("; ")}. Tap 'Copy SQL' and run it in Supabase SQL Editor.")
                    )
                }
            }

            when {
                pCode == 404 || pBody.contains("PGRST205") || pBody.contains("42P01") || pBody.contains("does not exist", ignoreCase = true) -> {
                    val singularFound = try { probeTable("product", "id").first in 200..299 } catch (_: Exception) { false }
                    val customersFound = try { probeTable("customers", "id").first in 200..299 } catch (_: Exception) { false }

                    val extraHint = when {
                        singularFound -> "Found singular 'product' table instead of 'products'. Tap 'Copy SQL' and run it in SQL Editor for project '$projectRef'."
                        customersFound -> "'customers' exists, so only 'products' is missing or needs schema reload in '$projectRef'."
                        else -> "None of the tables were visible on project '$projectRef'. Confirm: (1) SQL ran inside project '$projectRef' (check top-left switcher), (2) SQL Editor said 'Success', (3) Data API -> Exposed schemas includes 'public', (4) Click Reload schema cache."
                    }
                    Result.failure(
                        Exception("Table 'products' missing on '$host' (HTTP $pCode): $extraHint | Raw: ${pBody.take(140)}")
                    )
                }
                pBody.contains("42501") || pBody.contains("row-level security", ignoreCase = true) -> {
                    Result.failure(
                        Exception("Host '$host' & API Key ($keyType) are VALID, but RLS blocked reading 'products' (HTTP $pCode). Tap 'Copy SQL' and run the RLS policy script.")
                    )
                }
                pCode == 401 || pCode == 403 -> {
                    Result.failure(
                        Exception("Host '$host' reachable, but API Key ($keyType) was rejected (HTTP $pCode). Verify you copied the Publishable (sb_publishable_...) or Legacy anon public key from Project Settings -> API. ${pBody.take(180)}")
                    )
                }
                else -> {
                    Result.failure(
                        Exception("Table check HTTP $pCode: ${pBody.take(200)}")
                    )
                }
            }
        } catch (e: java.net.UnknownHostException) {
            val host = try { java.net.URI(cleanUrl(config.url)).host ?: config.url } catch (_: Exception) { config.url }
            Result.failure(Exception("Unable to resolve host '$host'. Check your internet connection & verify your Project URL in Supabase -> Settings -> Data API."))
        } catch (e: java.net.SocketTimeoutException) {
            Result.failure(Exception("Connection timed out reaching Supabase. Check internet access or retry in a few seconds."))
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Connection test error", e)
            Result.failure(Exception(e.message ?: "Network error connecting to Supabase"))
        }
    }

    private fun productToJson(
        product: Product,
        includeExtendedCols: Boolean = true,
        excludedColumns: Set<String> = emptySet()
    ): JSONObject = JSONObject().apply {
        put("id", product.id)
        put("title", product.title)
        put("category", product.category)
        put("brand", product.brand)
        put("available_brands", product.availableBrands.joinToString(","))
        put("available_sizes", product.availableSizes.joinToString(","))
        put("base_price", product.basePrice)
        put("stock_quantity", product.stockQuantity)
        put("image_url", product.imageUrl)
        put("model_3d_type", product.model3dType)
        put("description", product.description)
        put("sku", product.sku)
        if (includeExtendedCols) {
            if ("cost_price" !in excludedColumns) put("cost_price", product.costPrice)
            if ("discount_percent" !in excludedColumns) put("discount_percent", product.discountPercent)
            if ("available_colors" !in excludedColumns) put("available_colors", product.availableColors.joinToString(";") { "${it.name}|${it.hex}" })
            if ("expiry_months_remaining" !in excludedColumns) put("expiry_months_remaining", product.expiryMonthsRemaining)
            if ("is_catalog_locked" !in excludedColumns) put("is_catalog_locked", product.isCatalogLocked)
            if ("variant_prices_json" !in excludedColumns && product.variantPrices.isNotEmpty()) {
                put("variant_prices_json", com.example.data.model.ProductVariantPrice.encodeListToJson(product.variantPrices))
            }
            if (product.partnerId.isNotBlank()) {
                if ("partner_id" !in excludedColumns) put("partner_id", product.partnerId)
                if ("partner_name" !in excludedColumns) put("partner_name", product.partnerName)
                if ("partner_commission_percent" !in excludedColumns) put("partner_commission_percent", product.partnerCommissionPercent)
                if ("partner_batch_id" !in excludedColumns) put("partner_batch_id", product.partnerBatchId)
            }
            if (product.partnerIdentifierLabel.isNotBlank()) {
                if ("partner_identifier_label" !in excludedColumns) put("partner_identifier_label", product.partnerIdentifierLabel)
                if ("partner_identifier_icon" !in excludedColumns) put("partner_identifier_icon", product.partnerIdentifierIcon)
            }
        }
        val tagMarker = "[PartnerID:"
        if (product.partnerIdentifierLabel.isNotBlank() && !product.description.contains(tagMarker)) {
            put(
                "description",
                "${product.description.trim()}\n[PartnerID:${product.partnerIdentifierIcon.trim()}|${product.partnerIdentifierLabel.trim()}]".trim()
            )
        }
    }

    private fun extractMissingColumnPgrst204(respBody: String): String? =
        Regex("Could not find the '([^']+)' column").find(respBody)?.groupValues?.getOrNull(1)

    private fun formatSyncHttpError(code: Int, respBody: String, fallbackMsg: String): String {
        return when {
            respBody.contains("PGRST204") -> {
                val colMatch = Regex("Could not find the '([^']+)' column").find(respBody)
                val colName = colMatch?.groupValues?.getOrNull(1) ?: "unknown"
                "Schema mismatch: 'products' table is missing column '$colName' (PGRST204). Tap 'Copy SQL' and run it in Supabase SQL Editor to add missing columns safely."
            }
            code == 404 || respBody.contains("PGRST205") || respBody.contains("42P01") ->
                "Table 'products' not found on Supabase (HTTP $code): ${respBody.ifBlank { fallbackMsg }.take(160)}. Run 'Copy SQL' in the matching project's SQL Editor & reload schema cache."
            respBody.contains("42501") || (code == 403 && respBody.contains("row-level security", ignoreCase = true)) ->
                "Blocked by Row Level Security (RLS) policy (42501). Tap 'Copy SQL' and run it in Supabase SQL Editor to allow INSERT/UPDATE on 'products'."
            code == 401 || code == 403 ->
                "Unauthorized (HTTP $code): Check your Publishable/Anon Key and RLS policy. ${respBody.take(150)}"
            code == 400 ->
                "Bad Request (HTTP 400): ${respBody.ifBlank { fallbackMsg }.take(220)}"
            else ->
                "HTTP $code: ${respBody.ifBlank { fallbackMsg }.take(220)}"
        }
    }

    suspend fun syncProductsBatchToCloud(products: List<Product>): Result<Int> = withContext(Dispatchers.IO) {
        if (products.isEmpty()) {
            return@withContext Result.failure(Exception("No local products found to sync."))
        }
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            var syncedCount = 0
            val baseUrl = cleanUrl(config.url)
            var useExtended = true
            val excludedColumns = mutableSetOf<String>()
            val chunks = products.chunked(50)
            for (chunk in chunks) {
                fun postBatch(extended: Boolean, excluded: Set<String>): Pair<Int, String> {
                    val jsonArray = JSONArray()
                    chunk.forEach { jsonArray.put(productToJson(it, extended, excluded)) }
                    val body = jsonArray.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                    val url = "$baseUrl/rest/v1/products?on_conflict=id"
                    val request = Request.Builder()
                        .url(url)
                        .addSupabaseAuthHeaders()
                        .header("Content-Type", "application/json")
                        .header("Prefer", "resolution=merge-duplicates,return=minimal")
                        .post(body)
                        .build()
                    return client.newCall(request).execute().use { response ->
                        response.code to (response.body?.string() ?: "")
                    }
                }

                var (code, respBody) = postBatch(useExtended, excludedColumns)
                var attempts = 0
                while (code == 400 && useExtended && respBody.contains("PGRST204") && attempts < 6) {
                    attempts++
                    val missingCol = extractMissingColumnPgrst204(respBody)
                    if (missingCol != null && excludedColumns.add(missingCol)) {
                        Log.w("SupabaseSyncService", "Stripping missing Supabase product column '$missingCol' and retrying batch sync")
                        val retry = postBatch(true, excludedColumns)
                        code = retry.first
                        respBody = retry.second
                    } else {
                        Log.w("SupabaseSyncService", "Extended product column missing in Supabase, retrying core columns: $respBody")
                        useExtended = false
                        val retry = postBatch(false, excludedColumns)
                        code = retry.first
                        respBody = retry.second
                    }
                }

                if (code in 200..299) {
                    syncedCount += chunk.size
                } else {
                    Log.e("SupabaseSyncService", "Batch sync failed HTTP $code: $respBody")
                    return@withContext Result.failure(
                        Exception(formatSyncHttpError(code, respBody, "HTTP $code"))
                    )
                }
            }
            Result.success(syncedCount)
        } catch (e: java.net.UnknownHostException) {
            val host = try { java.net.URI(cleanUrl(config.url)).host ?: config.url } catch (_: Exception) { config.url }
            Result.failure(Exception("Unable to resolve host '$host'. Verify your Project URL and internet connection."))
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Batch product sync exception", e)
            Result.failure(Exception(e.message ?: "Network error during sync"))
        }
    }

    suspend fun syncProductToCloud(product: Product): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            if (baseUrl.isBlank()) return@withContext Result.failure(Exception("Supabase URL is empty"))
            val url = "$baseUrl/rest/v1/products?on_conflict=id"

            fun postSingle(extended: Boolean, excluded: Set<String> = emptySet()): Pair<Int, String> {
                val body = productToJson(product, extended, excluded).toString()
                    .toRequestBody("application/json; charset=utf-8".toMediaType())
                val request = Request.Builder()
                    .url(url)
                    .addSupabaseAuthHeaders()
                    .header("Content-Type", "application/json")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(body)
                    .build()
                return client.newCall(request).execute().use { response ->
                    response.code to (response.body?.string() ?: "")
                }
            }

            val excluded = mutableSetOf<String>()
            var (code, respBody) = postSingle(true, excluded)
            var attempts = 0
            while (code == 400 && respBody.contains("PGRST204") && attempts < 6) {
                attempts++
                val missingCol = extractMissingColumnPgrst204(respBody)
                if (missingCol != null && excluded.add(missingCol)) {
                    Log.w("SupabaseSyncService", "Stripping missing product column '$missingCol' and retrying single sync")
                    val retry = postSingle(true, excluded)
                    code = retry.first
                    respBody = retry.second
                } else {
                    Log.w("SupabaseSyncService", "Retrying single product sync with core columns: $respBody")
                    val retry = postSingle(false, excluded)
                    code = retry.first
                    respBody = retry.second
                    break
                }
            }

            if (code in 200..299) {
                Result.success(true)
            } else {
                Log.e("SupabaseSyncService", "Sync failed HTTP $code: $respBody")
                Result.failure(Exception(formatSyncHttpError(code, respBody, "HTTP $code")))
            }
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Product sync exception", e)
            Result.failure(e)
        }
    }

    suspend fun deleteProductFromCloud(productId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) {
            return@withContext Result.failure(Exception("Supabase not configured"))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            if (baseUrl.isBlank()) return@withContext Result.failure(Exception("Supabase URL is empty"))
            val url = "$baseUrl/rest/v1/products?id=eq.$productId"
            val request = Request.Builder()
                .url(url)
                .addSupabaseAuthHeaders()
                .delete()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful || response.code == 200 || response.code == 204) {
                    Result.success(true)
                } else {
                    Result.failure(Exception("Supabase Delete Product HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePartnerProductsFromCloud(partnerId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig() || partnerId.isBlank()) {
            return@withContext Result.success(false)
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val encodedPartnerId = java.net.URLEncoder.encode(partnerId, "UTF-8")
            val url = "$baseUrl/rest/v1/products?partner_id=eq.$encodedPartnerId"
            val request = Request.Builder()
                .url(url)
                .addSupabaseAuthHeaders()
                .delete()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful || response.code == 200 || response.code == 204) {
                    Result.success(true)
                } else {
                    Result.failure(Exception("Supabase Delete Partner Products HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStorageObjectByPublicUrl(publicUrl: String): Result<Boolean> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig() || !publicUrl.contains("/storage/v1/object/", ignoreCase = true)) {
            return@withContext Result.success(false)
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val markerPublic = "/storage/v1/object/public/"
            val markerAuth = "/storage/v1/object/"
            val relativePath = when {
                publicUrl.contains(markerPublic) -> publicUrl.substringAfter(markerPublic)
                publicUrl.contains(markerAuth) -> publicUrl.substringAfter(markerAuth)
                else -> return@withContext Result.success(false)
            }.substringBefore("?").trimStart('/')
            if (relativePath.isBlank() || !relativePath.contains("/")) {
                return@withContext Result.success(false)
            }
            val url = "$baseUrl/storage/v1/object/$relativePath"
            val request = Request.Builder()
                .url(url)
                .addSupabaseAuthHeaders()
                .delete()
                .build()
            client.newCall(request).execute().use { response ->
                Result.success(response.isSuccessful || response.code == 200 || response.code == 204)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildOrderJson(
        order: Order,
        includeExtendedCols: Boolean,
        useIsoTimestamp: Boolean
    ): JSONObject = JSONObject().apply {
        put("order_id", order.orderId)
        put("customer_id", order.customerId)
        put("customer_name", order.customerName)
        put("customer_email", order.customerEmail)
        put("customer_phone", order.customerPhone)
        put("delivery_address", order.deliveryAddress)
        put("items_summary", order.itemsSummary)
        put("total_amount", order.totalAmount)
        put("profit", order.profit)
        put("payment_method", order.paymentMethod.name)
        put("payment_account", order.paymentAccount)
        put("payment_reference", order.paymentReference)
        put("sender_name", order.senderName)
        put("status", order.status.name)
        put("created_at", if (useIsoTimestamp) toIsoTimestamp(order.createdAt) else order.createdAt)

        val receiptNoteSuffix = if (!includeExtendedCols && order.receiptImageUrl.startsWith("http", ignoreCase = true) && !order.verificationNote.contains(order.receiptImageUrl)) {
            " [Receipt: ${order.receiptImageUrl}]"
        } else ""
        put("verification_note", "${order.verificationNote}$receiptNoteSuffix".trim())

        if (includeExtendedCols) {
            put("receipt_image_url", order.receiptImageUrl)
            put("status_updates_json", order.statusUpdates.joinToString(";") { "${it.status.name}|${it.timestamp}|${it.note}" })
            put("dispatch_rider_whatsapp", order.dispatchRiderWhatsapp)
            if (order.partnerId.isNotBlank()) {
                put("partner_id", order.partnerId)
                put("partner_name", order.partnerName)
                put("partner_commission_amount", order.partnerCommissionAmount)
                put("partner_net_payout", order.partnerNetPayout)
            }
            if (order.partnerSplits.isNotEmpty()) {
                put("partner_splits_json", com.example.data.model.PartnerOrderSplit.listToJsonString(order.partnerSplits))
            }
            if (order.cashlessState != com.example.data.model.CashlessEscrowState.UNPAID) {
                put("cashless_state", order.cashlessState.dbValue)
            }
            put("cashless_payment_mode", order.cashlessPaymentMode.name)
            if (order.escrowStatus != com.example.data.model.EscrowStatus.NONE) {
                put("escrow_status", order.escrowStatus.name)
                put("escrow_amount", order.escrowAmount.takeIf { it > 0.0 } ?: order.totalAmount)
                if (order.escrowReleaseAt > 0L) put("escrow_release_at", order.escrowReleaseAt)
            }
            if (order.virtualAccountNumber.isNotBlank()) put("virtual_account_number", order.virtualAccountNumber)
            if (order.virtualBankName.isNotBlank()) put("virtual_bank_name", order.virtualBankName)
            if (order.virtualAccountName.isNotBlank()) put("virtual_account_name", order.virtualAccountName)
            if (order.deliveryOtpHash.isNotBlank()) put("delivery_otp_hash", order.deliveryOtpHash)
            if (order.deliveredAtMs > 0L) put("delivered_at_ms", order.deliveredAtMs)
            if (order.escrowExpiresAtMs > 0L) put("escrow_expires_at_ms", order.escrowExpiresAtMs)
        }
    }

    suspend fun syncOrderToCloud(order: Order): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            if (baseUrl.isBlank()) return@withContext Result.failure(Exception("Supabase URL is empty"))
            val url = "$baseUrl/rest/v1/orders?on_conflict=order_id"

            val payloadObj = buildOrderJson(order, includeExtendedCols = true, useIsoTimestamp = false)
            var switchedToIso = false

            fun executeOrderPost(jsonObj: JSONObject): Pair<Int, String> {
                val body = jsonObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                val request = Request.Builder()
                    .url(url)
                    .addSupabaseAuthHeaders()
                    .header("Content-Type", "application/json")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(body)
                    .build()
                return client.newCall(request).execute().use { resp ->
                    resp.code to (resp.body?.string() ?: "")
                }
            }

            var (code, respBody) = executeOrderPost(payloadObj)
            var retries = 0
            while (code == 400 && retries < 24) {
                retries++
                val badTimestamp = !switchedToIso && (
                    respBody.contains("timestamp", ignoreCase = true) ||
                        respBody.contains("22007") ||
                        respBody.contains("22008")
                    )
                if (badTimestamp) {
                    switchedToIso = true
                    payloadObj.put("created_at", toIsoTimestamp(if (order.createdAt > 0L) order.createdAt else System.currentTimeMillis()))
                    val next = executeOrderPost(payloadObj)
                    code = next.first
                    respBody = next.second
                    continue
                }

                if (respBody.contains("PGRST204")) {
                    val colMatch = Regex("Could not find the '([^']+)' column").find(respBody)
                    val missingCol = colMatch?.groupValues?.getOrNull(1)
                    if (!missingCol.isNullOrBlank() && payloadObj.has(missingCol)) {
                        if (missingCol == "receipt_image_url" &&
                            order.receiptImageUrl.startsWith("http", ignoreCase = true) &&
                            payloadObj.has("verification_note")
                        ) {
                            val existingNote = payloadObj.optString("verification_note", "")
                            if (!existingNote.contains(order.receiptImageUrl)) {
                                payloadObj.put("verification_note", "$existingNote [Receipt: ${order.receiptImageUrl}]".trim())
                            }
                        }
                        payloadObj.remove(missingCol)
                        val next = executeOrderPost(payloadObj)
                        code = next.first
                        respBody = next.second
                        continue
                    } else {
                        // Fallback: strip all optional/extended columns
                        payloadObj.remove("receipt_image_url")
                        payloadObj.remove("status_updates_json")
                        payloadObj.remove("dispatch_rider_whatsapp")
                        payloadObj.remove("profit")
                        val next = executeOrderPost(payloadObj)
                        code = next.first
                        respBody = next.second
                        continue
                    }
                }
                break
            }

            if (code in 200..299) {
                Result.success(true)
            } else {
                Log.e("SupabaseSyncService", "Order sync failed HTTP $code: $respBody")
                Result.failure(Exception("Supabase Order Sync HTTP $code: ${respBody.take(180)}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Order sync exception", e)
            Result.failure(e)
        }
    }

    private fun buildCustomerJson(
        customer: Customer,
        includeExtendedCols: Boolean,
        useIsoTimestamp: Boolean
    ): JSONObject = JSONObject().apply {
        put("id", customer.id)
        put("full_name", customer.fullName)
        put("email", customer.email)
        put("phone_number", customer.phoneNumber)
        put("delivery_address", customer.deliveryAddress)
        val ts = if (customer.createdAt > 0L) customer.createdAt else System.currentTimeMillis()
        put("created_at", if (useIsoTimestamp) toIsoTimestamp(ts) else ts)
        if (includeExtendedCols) {
            put("is_admin", customer.isAdmin)
            put("wishlist_product_ids", customer.wishlistProductIds.joinToString(","))
            if (customer.signUpPassword.isNotBlank()) {
                put("signup_credential", customer.signUpPassword)
            }
            if (customer.state.isNotBlank()) put("state", customer.state)
            if (customer.pickupStationId.isNotBlank()) put("pickup_station_id", customer.pickupStationId)
            if (customer.deliveryZoneTier.isNotBlank()) put("delivery_zone_tier", customer.deliveryZoneTier)
            if (customer.deliveryConditionId.isNotBlank()) put("delivery_condition_id", customer.deliveryConditionId)
            if (customer.streetAddress.isNotBlank()) put("street_address", customer.streetAddress)
        }
    }

    suspend fun syncCustomerToCloud(customer: Customer): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            if (baseUrl.isBlank()) return@withContext Result.failure(Exception("Supabase URL is empty"))

            val payloadObj = buildCustomerJson(customer, includeExtendedCols = true, useIsoTimestamp = false)
            var switchedToIso = false

            fun postCustomerJson(jsonObj: JSONObject): Pair<Int, String> {
                val body = jsonObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                val url = "$baseUrl/rest/v1/customers?on_conflict=id"
                val request = Request.Builder()
                    .url(url)
                    .addSupabaseAuthHeaders()
                    .header("Content-Type", "application/json")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(body)
                    .build()
                return client.newCall(request).execute().use { resp ->
                    resp.code to (resp.body?.string() ?: "")
                }
            }

            var (code, respBody) = postCustomerJson(payloadObj)
            var retries = 0
            while (code == 400 && retries < 8) {
                retries++
                val badTimestamp = !switchedToIso && (
                    respBody.contains("timestamp", ignoreCase = true) ||
                        respBody.contains("22007") ||
                        respBody.contains("22008")
                    )
                if (badTimestamp) {
                    switchedToIso = true
                    val ts = if (customer.createdAt > 0L) customer.createdAt else System.currentTimeMillis()
                    payloadObj.put("created_at", toIsoTimestamp(ts))
                    val next = postCustomerJson(payloadObj)
                    code = next.first
                    respBody = next.second
                    continue
                }
                if (respBody.contains("PGRST204")) {
                    val colMatch = Regex("Could not find the '([^']+)' column").find(respBody)
                    val missingCol = colMatch?.groupValues?.getOrNull(1)
                    if (!missingCol.isNullOrBlank() && payloadObj.has(missingCol)) {
                        payloadObj.remove(missingCol)
                        val next = postCustomerJson(payloadObj)
                        code = next.first
                        respBody = next.second
                        continue
                    } else {
                        payloadObj.remove("is_admin")
                        payloadObj.remove("wishlist_product_ids")
                        val next = postCustomerJson(payloadObj)
                        code = next.first
                        respBody = next.second
                        continue
                    }
                }
                break
            }

            // Handle email or phone_number UNIQUE conflict (HTTP 409 / 23505) if customer exists under another row id
            if (code == 409 || respBody.contains("23505")) {
                val patchJson = JSONObject().apply {
                    put("full_name", customer.fullName)
                    if (payloadObj.has("phone_number")) put("phone_number", customer.phoneNumber)
                    if (payloadObj.has("delivery_address")) put("delivery_address", customer.deliveryAddress)
                    if (payloadObj.has("wishlist_product_ids")) put("wishlist_product_ids", customer.wishlistProductIds.joinToString(","))
                    if (payloadObj.has("signup_credential") && customer.signUpPassword.isNotBlank()) {
                        put("signup_credential", customer.signUpPassword)
                    }
                }
                val encodedEmail = java.net.URLEncoder.encode(customer.email, "UTF-8")
                val patchByEmailReq = Request.Builder()
                    .url("$baseUrl/rest/v1/customers?email=eq.$encodedEmail")
                    .addSupabaseAuthHeaders()
                    .header("Content-Type", "application/json")
                    .header("Prefer", "return=representation")
                    .patch(patchJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                var emailMatched = false
                client.newCall(patchByEmailReq).execute().use { pResp ->
                    code = pResp.code
                    respBody = pResp.body?.string() ?: ""
                    if (pResp.isSuccessful && respBody.trim().startsWith("[") && respBody.trim() != "[]") {
                        emailMatched = true
                    }
                }
                if (!emailMatched && customer.phoneNumber.isNotBlank()) {
                    val encodedPhone = java.net.URLEncoder.encode(customer.phoneNumber, "UTF-8")
                    val patchByPhoneReq = Request.Builder()
                        .url("$baseUrl/rest/v1/customers?phone_number=eq.$encodedPhone")
                        .addSupabaseAuthHeaders()
                        .header("Content-Type", "application/json")
                        .patch(patchJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    client.newCall(patchByPhoneReq).execute().use { phResp ->
                        code = phResp.code
                        respBody = phResp.body?.string() ?: ""
                    }
                }
            }

            if (code in 200..299) {
                Result.success(true)
            } else {
                Log.e("SupabaseSyncService", "Customer sync failed HTTP $code: $respBody")
                Result.failure(Exception("Supabase Customer Sync HTTP $code: ${respBody.take(180)}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Customer sync exception", e)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomerFromCloud(customerId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) return@withContext Result.success(true)
        try {
            val baseUrl = cleanUrl(config.url)
            if (baseUrl.isBlank()) return@withContext Result.success(true)
            val encodedId = java.net.URLEncoder.encode(customerId, "UTF-8")
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/customers?id=eq.$encodedId")
                .addSupabaseAuthHeaders()
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 200 || resp.code == 204) {
                    Result.success(true)
                } else {
                    Result.failure(Exception("Delete Customer HTTP ${resp.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncCustomerWishlistToCloud(customerId: String, wishlistIds: List<String>): Result<Boolean> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) {
            return@withContext Result.failure(Exception("Supabase not configured"))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            if (baseUrl.isBlank()) return@withContext Result.failure(Exception("Supabase URL is empty"))
            val json = JSONObject().apply {
                put("wishlist_product_ids", wishlistIds.joinToString(","))
            }
            val body = json.toString().toRequestBody("application/json".toMediaType())
            val url = "$baseUrl/rest/v1/customers?id=eq.$customerId"
            val request = Request.Builder()
                .url(url)
                .addSupabaseAuthHeaders()
                .patch(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful || response.code == 200 || response.code == 204) {
                    Result.success(true)
                } else {
                    Result.failure(Exception("Supabase Wishlist Sync HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadReceiptToSupabaseStorage(
        fileName: String,
        fileBytes: ByteArray,
        bucketId: String = "shop-receipts",
        mimeType: String = "image/jpeg"
    ): Result<String> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            if (baseUrl.isBlank()) return@withContext Result.failure(Exception("Supabase URL is empty"))
            val cleanName = fileName.replace(" ", "_").replace(Regex("[^A-Za-z0-9._/-]"), "_")
            val effectiveMime = mimeType.trim().ifBlank { "application/octet-stream" }
            val mediaType = effectiveMime.toMediaType()

            suspend fun attemptUpload(objectPath: String, useUpsert: Boolean): Result<String> {
                val url = "$baseUrl/storage/v1/object/$bucketId/$objectPath"
                val requestBody = fileBytes.toRequestBody(mediaType)
                val reqBuilder = Request.Builder()
                    .url(url)
                    .addSupabaseAuthHeaders()
                    .header("Content-Type", effectiveMime)
                if (useUpsert) {
                    reqBuilder.header("x-upsert", "true")
                }
                val request = reqBuilder.post(requestBody).build()

                return client.newCall(request).execute().use { response ->
                    val respBody = response.body?.string() ?: ""
                    if (response.isSuccessful || response.code == 200 || response.code == 201) {
                        val publicUrl = "$baseUrl/storage/v1/object/public/$bucketId/$objectPath"
                        Result.success(publicUrl)
                    } else {
                        Log.e("SupabaseSyncService", "Storage upload ($bucketId/$objectPath) failed HTTP ${response.code}: $respBody")
                        Result.failure(Exception("Storage '$bucketId' HTTP ${response.code}: ${respBody.ifBlank { response.message }.take(150)}"))
                    }
                }
            }

            val firstTry = attemptUpload(cleanName, useUpsert = true)
            if (firstTry.isSuccess) return@withContext firstTry

            // If UPDATE RLS policy isn't applied yet on an older SQL setup, x-upsert can trigger 400/403/409.
            // Retry with a fresh unique filename using pure INSERT (no x-upsert).
            val dotIdx = cleanName.lastIndexOf('.')
            val uniqueRetryName = if (dotIdx > 0) {
                "${cleanName.substring(0, dotIdx)}_${System.nanoTime() % 100000}${cleanName.substring(dotIdx)}"
            } else {
                "${cleanName}_${System.nanoTime() % 100000}"
            }
            val retryTry = attemptUpload(uniqueRetryName, useUpsert = false)
            if (retryTry.isSuccess) retryTry else firstTry
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Storage upload failed", e)
            Result.failure(e)
        }
    }

    /**
     * Uploads a generated Word (.doc) or PDF (.pdf) payment receipt to Supabase Storage
     * ('shop-receipts', falling back to 'product-media') and returns the public download URL.
     */
    suspend fun uploadForwardedReceiptDocument(
        orderId: String,
        format: String,
        documentBytes: ByteArray,
        timestamp: Long = System.currentTimeMillis()
    ): Result<String> {
        if (documentBytes.isEmpty()) {
            return Result.failure(Exception("Document bytes are empty"))
        }
        val cleanFormat = format.trim().uppercase(java.util.Locale.US)
        val isWord = cleanFormat == "WORD" || cleanFormat == "DOC"
        val ext = if (isWord) "doc" else "pdf"
        val mime = if (isWord) "application/msword" else "application/pdf"
        val safeOrderId = orderId.trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "ORDER" }
        val primaryPath = "forwarded_docs/${safeOrderId}_${ext}_$timestamp.$ext"
        val primary = uploadReceiptToSupabaseStorage(
            fileName = primaryPath,
            fileBytes = documentBytes,
            bucketId = "shop-receipts",
            mimeType = mime
        )
        if (primary.isSuccess) return primary

        val fallback = uploadReceiptToSupabaseStorage(
            fileName = "receipts/$primaryPath",
            fileBytes = documentBytes,
            bucketId = "product-media",
            mimeType = mime
        )
        return if (fallback.isSuccess) fallback else primary
    }

    /**
     * Uploads product photo to 'product-media' bucket; if 'product-media' bucket/policy hasn't
     * been created yet in SQL Editor, falls back to 'shop-receipts' (under products/) if available.
     */
    suspend fun uploadProductMediaWithFallback(
        fileName: String,
        fileBytes: ByteArray
    ): Result<String> {
        val primary = uploadReceiptToSupabaseStorage(
            fileName = fileName,
            fileBytes = fileBytes,
            bucketId = "product-media"
        )
        if (primary.isSuccess) return primary

        val cleanName = fileName.replace(" ", "_").replace("/", "_")
        val fallback = uploadReceiptToSupabaseStorage(
            fileName = "products/$cleanName",
            fileBytes = fileBytes,
            bucketId = "shop-receipts"
        )
        return if (fallback.isSuccess) fallback else primary
    }

    fun generateSupabaseSqlSchema(): String {
        return """
            -- Shoppapp Complete Supabase Schema, RLS & Storage Bucket Policy Script
            -- Execute this entire script in your Supabase SQL Editor:

            -- 1. TABLES CREATION & SAFE COLUMN UPGRADES
            CREATE TABLE IF NOT EXISTS public.products (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                brand TEXT NOT NULL,
                available_brands TEXT,
                available_sizes TEXT,
                available_colors TEXT,
                base_price NUMERIC NOT NULL,
                cost_price NUMERIC,
                discount_percent INT DEFAULT 0,
                stock_quantity INT DEFAULT 0,
                expiry_months_remaining INT DEFAULT 6,
                image_url TEXT,
                model_3d_type TEXT DEFAULT 'CUBE',
                description TEXT,
                sku TEXT,
                partner_id TEXT DEFAULT '',
                partner_name TEXT DEFAULT '',
                partner_commission_percent NUMERIC DEFAULT 0,
                partner_batch_id TEXT DEFAULT '',
                is_catalog_locked BOOLEAN DEFAULT FALSE,
                variant_prices_json TEXT DEFAULT '',
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS category TEXT DEFAULT 'General';
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS brand TEXT DEFAULT 'Shoppapp';
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS available_brands TEXT;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS available_sizes TEXT;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS available_colors TEXT;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS base_price NUMERIC DEFAULT 0;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS cost_price NUMERIC;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS discount_percent INT DEFAULT 0;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS stock_quantity INT DEFAULT 0;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS expiry_months_remaining INT DEFAULT 6;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS image_url TEXT;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS model_3d_type TEXT DEFAULT 'CUBE';
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS description TEXT;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS sku TEXT;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_id TEXT DEFAULT '';
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_name TEXT DEFAULT '';
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_commission_percent NUMERIC DEFAULT 0;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_batch_id TEXT DEFAULT '';
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_catalog_locked BOOLEAN DEFAULT FALSE;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS variant_prices_json TEXT DEFAULT '';
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ DEFAULT NOW();

            CREATE TABLE IF NOT EXISTS public.customers (
                id TEXT PRIMARY KEY,
                full_name TEXT NOT NULL,
                email TEXT UNIQUE NOT NULL,
                phone_number TEXT,
                delivery_address TEXT,
                wishlist_product_ids TEXT DEFAULT '',
                signup_credential TEXT DEFAULT '',
                is_admin BOOLEAN DEFAULT FALSE,
                created_at BIGINT
            );

            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS full_name TEXT DEFAULT 'Customer';
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS email TEXT;
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS phone_number TEXT DEFAULT '';
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS delivery_address TEXT DEFAULT '';
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS wishlist_product_ids TEXT DEFAULT '';
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS signup_credential TEXT DEFAULT '';
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS is_admin BOOLEAN DEFAULT FALSE;
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS created_at BIGINT;

            CREATE TABLE IF NOT EXISTS public.orders (
                order_id TEXT PRIMARY KEY,
                customer_id TEXT NOT NULL,
                customer_name TEXT NOT NULL,
                customer_email TEXT NOT NULL,
                customer_phone TEXT,
                delivery_address TEXT NOT NULL,
                items_summary TEXT,
                total_amount NUMERIC NOT NULL,
                profit NUMERIC DEFAULT 0,
                payment_method TEXT NOT NULL,
                payment_account TEXT,
                payment_reference TEXT,
                sender_name TEXT,
                status TEXT NOT NULL,
                verification_note TEXT,
                receipt_image_url TEXT DEFAULT '',
                status_updates_json TEXT DEFAULT '',
                dispatch_rider_whatsapp TEXT DEFAULT '',
                partner_id TEXT DEFAULT '',
                partner_name TEXT DEFAULT '',
                partner_commission_amount NUMERIC DEFAULT 0,
                partner_net_payout NUMERIC DEFAULT 0,
                created_at BIGINT
            );

            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS customer_phone TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_account TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_reference TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS sender_name TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS verification_note TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS receipt_image_url TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS status_updates_json TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS dispatch_rider_whatsapp TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_id TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_name TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_commission_amount NUMERIC DEFAULT 0;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_net_payout NUMERIC DEFAULT 0;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_tier TEXT DEFAULT 'local_transfer';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_provider TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS payment_status TEXT DEFAULT 'pending';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS order_items_json TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS stock_decremented BOOLEAN DEFAULT FALSE;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS escrow_status TEXT DEFAULT 'NONE';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS escrow_amount NUMERIC DEFAULT 0;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS escrow_release_at BIGINT DEFAULT 0;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS buyer_confirmed_delivery_at BIGINT DEFAULT 0;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS wallet_amount_used NUMERIC DEFAULT 0;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS saved_card_last4 TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS partner_splits_json TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS created_at BIGINT;

            CREATE TABLE IF NOT EXISTS public.order_items (
                id TEXT PRIMARY KEY,
                order_id TEXT NOT NULL REFERENCES public.orders(order_id) ON DELETE CASCADE,
                product_id TEXT NOT NULL,
                product_title TEXT DEFAULT '',
                selected_brand TEXT DEFAULT '',
                selected_size TEXT DEFAULT 'Standard',
                selected_color TEXT DEFAULT 'Default',
                quantity INT NOT NULL DEFAULT 1,
                unit_price NUMERIC NOT NULL DEFAULT 0,
                created_at TIMESTAMPTZ DEFAULT NOW()
            );
            CREATE INDEX IF NOT EXISTS idx_order_items_order_id ON public.order_items(order_id);
            CREATE INDEX IF NOT EXISTS idx_orders_payment_reference ON public.orders(payment_reference);

            -- 1B. CUSTOMER PRE-ORDERS & SPECIAL BRAND REQUESTS TABLE
            CREATE TABLE IF NOT EXISTS public.pre_orders (
                id TEXT PRIMARY KEY,
                customer_id TEXT DEFAULT 'guest',
                customer_name TEXT NOT NULL,
                customer_phone TEXT DEFAULT '',
                product_name TEXT NOT NULL,
                brand_name TEXT DEFAULT '',
                category TEXT DEFAULT 'Clothes',
                preferred_size TEXT DEFAULT 'Standard',
                preferred_color TEXT DEFAULT 'Any',
                target_budget NUMERIC DEFAULT 0,
                description TEXT DEFAULT '',
                photo_url TEXT DEFAULT '',
                status TEXT DEFAULT 'PENDING',
                created_at BIGINT,
                admin_response TEXT DEFAULT '',
                admin_quoted_price NUMERIC DEFAULT 0,
                customer_reply TEXT DEFAULT ''
            );

            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS customer_id TEXT DEFAULT 'guest';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS customer_phone TEXT DEFAULT '';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS brand_name TEXT DEFAULT '';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS category TEXT DEFAULT 'Clothes';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS preferred_size TEXT DEFAULT 'Standard';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS preferred_color TEXT DEFAULT 'Any';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS target_budget NUMERIC DEFAULT 0;
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS description TEXT DEFAULT '';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS photo_url TEXT DEFAULT '';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS status TEXT DEFAULT 'PENDING';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS created_at BIGINT;
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS admin_response TEXT DEFAULT '';
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS admin_quoted_price NUMERIC DEFAULT 0;
            ALTER TABLE public.pre_orders ADD COLUMN IF NOT EXISTS customer_reply TEXT DEFAULT '';

            -- 1C. PAYSTACK TRANSACTIONS & APP DEFENSE TELEMETRY TABLES
            CREATE TABLE IF NOT EXISTS public.paystack_transactions (
                reference TEXT PRIMARY KEY,
                order_id TEXT NOT NULL,
                customer_phone TEXT DEFAULT '',
                customer_name TEXT DEFAULT '',
                amount_kobo BIGINT DEFAULT 0,
                amount_naira NUMERIC DEFAULT 0,
                currency TEXT DEFAULT 'NGN',
                channel TEXT DEFAULT 'card',
                status TEXT DEFAULT 'initialized',
                authorization_url TEXT DEFAULT '',
                split_mode TEXT DEFAULT 'STANDARD',
                partner_id TEXT DEFAULT '',
                partner_name TEXT DEFAULT '',
                subaccount_code TEXT DEFAULT '',
                split_code TEXT DEFAULT '',
                odiya_share_kobo BIGINT DEFAULT 0,
                odiya_commission_kobo BIGINT DEFAULT 0,
                hosting_fee_kobo BIGINT DEFAULT 0,
                partner_net_kobo BIGINT DEFAULT 0,
                split_breakdown_json TEXT DEFAULT '',
                paid_at TIMESTAMPTZ,
                verified_by TEXT DEFAULT 'edge_function',
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS split_mode TEXT DEFAULT 'STANDARD';
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS partner_id TEXT DEFAULT '';
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS partner_name TEXT DEFAULT '';
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS subaccount_code TEXT DEFAULT '';
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS split_code TEXT DEFAULT '';
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS odiya_share_kobo BIGINT DEFAULT 0;
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS odiya_commission_kobo BIGINT DEFAULT 0;
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS hosting_fee_kobo BIGINT DEFAULT 0;
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS partner_net_kobo BIGINT DEFAULT 0;
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS split_breakdown_json TEXT DEFAULT '';
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS customer_email TEXT DEFAULT '';
            ALTER TABLE public.paystack_transactions ADD COLUMN IF NOT EXISTS payment_mode TEXT DEFAULT 'ALL_CHANNELS';

            CREATE TABLE IF NOT EXISTS public.app_security_telemetry (
                id TEXT PRIMARY KEY,
                device_model TEXT DEFAULT '',
                app_version TEXT DEFAULT '',
                event_type TEXT NOT NULL,
                severity TEXT DEFAULT 'INFO',
                details TEXT DEFAULT '',
                signing_sha256 TEXT DEFAULT '',
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            -- 1D. STORE MERCHANT ACCOUNT SETTINGS & FORWARDED RECEIPT DOCUMENTS
            CREATE TABLE IF NOT EXISTS public.store_profile (
                id TEXT PRIMARY KEY,
                store_name TEXT DEFAULT 'Shoppapp',
                tagline TEXT DEFAULT 'Shopping with ease and comfort',
                phone_number TEXT DEFAULT '',
                secondary_phone_number TEXT DEFAULT '',
                whatsapp_number TEXT DEFAULT '',
                support_email TEXT DEFAULT '',
                store_address TEXT DEFAULT '',
                opay_account_number TEXT DEFAULT '',
                opay_account_name TEXT DEFAULT 'Shoppapp',
                moniepoint_account_number TEXT DEFAULT '',
                moniepoint_account_name TEXT DEFAULT 'Shoppapp',
                palmpay_account_number TEXT DEFAULT '',
                palmpay_account_name TEXT DEFAULT 'Shoppapp',
                pos_terminal_id TEXT DEFAULT '',
                pos_terminal_name TEXT DEFAULT '',
                extra_bank_name TEXT DEFAULT '',
                extra_bank_account_number TEXT DEFAULT '',
                extra_bank_account_name TEXT DEFAULT '',
                apk_download_url TEXT DEFAULT '',
                latest_app_version_code INT DEFAULT 1,
                latest_app_version_name TEXT DEFAULT '1.0',
                update_release_notes TEXT DEFAULT '',
                is_maintenance_mode BOOLEAN DEFAULT FALSE,
                maintenance_message TEXT DEFAULT '',
                maintenance_started_at BIGINT DEFAULT 0,
                paystack_public_key TEXT DEFAULT '',
                paystack_callback_url TEXT DEFAULT 'depros://paystack-callback',
                paystack_edge_function_base_url TEXT DEFAULT '',
                paystack_card_payment_enabled BOOLEAN DEFAULT TRUE,
                paystack_accepted_card_brands TEXT DEFAULT 'Mastercard, Verve, Visa',
                paystack_preferred_channels TEXT DEFAULT 'card,bank,bank_transfer,ussd,qr,payattitude',
                updated_at BIGINT DEFAULT 0
            );

            ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS paystack_card_payment_enabled BOOLEAN DEFAULT TRUE;
            ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS paystack_accepted_card_brands TEXT DEFAULT 'Mastercard, Verve, Visa';
            ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS paystack_preferred_channels TEXT DEFAULT 'card,bank,bank_transfer,ussd,qr,payattitude';

            UPDATE public.store_profile
            SET paystack_card_payment_enabled = COALESCE(paystack_card_payment_enabled, TRUE),
                paystack_accepted_card_brands = COALESCE(NULLIF(paystack_accepted_card_brands, ''), 'Mastercard, Verve, Visa'),
                paystack_preferred_channels = 'card,bank,bank_transfer,ussd,qr,payattitude',
                paystack_callback_url = CASE
                    WHEN paystack_callback_url IS NULL
                      OR trim(paystack_callback_url) = ''
                      OR lower(paystack_callback_url) LIKE '%.supabase.co%'
                      OR lower(paystack_callback_url) LIKE '%.supabase.in%'
                      OR lower(paystack_callback_url) LIKE '%supabase.com/dashboard%'
                    THEN 'depros://paystack-callback'
                    ELSE paystack_callback_url
                END
            WHERE id = 'main_store';

            CREATE TABLE IF NOT EXISTS public.forwarded_receipts (
                id TEXT PRIMARY KEY,
                order_id TEXT NOT NULL,
                customer_id TEXT DEFAULT '',
                customer_name TEXT DEFAULT '',
                customer_phone TEXT DEFAULT '',
                portal_title TEXT DEFAULT '',
                format TEXT DEFAULT 'PDF',
                amount NUMERIC DEFAULT 0,
                account_label TEXT DEFAULT '',
                payment_reference TEXT DEFAULT '',
                cloud_document_url TEXT DEFAULT '',
                forwarded_at BIGINT DEFAULT 0
            );

            ALTER TABLE public.forwarded_receipts ADD COLUMN IF NOT EXISTS payment_reference TEXT DEFAULT '';
            ALTER TABLE public.forwarded_receipts ADD COLUMN IF NOT EXISTS cloud_document_url TEXT DEFAULT '';

            CREATE TABLE IF NOT EXISTS public.customer_notifications (
                id TEXT PRIMARY KEY,
                target_customer_id TEXT DEFAULT '',
                target_phone TEXT DEFAULT '',
                target_email TEXT DEFAULT '',
                audience TEXT DEFAULT 'CUSTOMER',
                category TEXT DEFAULT 'GENERAL',
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                reference_id TEXT DEFAULT '',
                dedup_key TEXT DEFAULT '',
                created_at BIGINT DEFAULT 0
            );
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS target_customer_id TEXT DEFAULT '';
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS target_phone TEXT DEFAULT '';
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS target_email TEXT DEFAULT '';
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS audience TEXT DEFAULT 'CUSTOMER';
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS category TEXT DEFAULT 'GENERAL';
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS title TEXT DEFAULT '';
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS body TEXT DEFAULT '';
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS reference_id TEXT DEFAULT '';
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS dedup_key TEXT DEFAULT '';
            ALTER TABLE public.customer_notifications ADD COLUMN IF NOT EXISTS created_at BIGINT DEFAULT 0;

            -- 1F. SAVED TOKENIZED CARDS, ESCROW LEDGER & USER WALLETS
            CREATE TABLE IF NOT EXISTS public.saved_payment_cards (
                id TEXT PRIMARY KEY,
                customer_id TEXT NOT NULL,
                customer_email TEXT NOT NULL,
                customer_phone TEXT DEFAULT '',
                authorization_code TEXT NOT NULL,
                card_brand TEXT DEFAULT 'Card',
                last4 TEXT NOT NULL,
                exp_month TEXT DEFAULT '',
                exp_year TEXT DEFAULT '',
                bank_name TEXT DEFAULT '',
                signature TEXT DEFAULT '',
                is_default BOOLEAN DEFAULT FALSE,
                created_at BIGINT DEFAULT 0
            );
            CREATE INDEX IF NOT EXISTS idx_saved_cards_customer ON public.saved_payment_cards(customer_id);
            CREATE INDEX IF NOT EXISTS idx_saved_cards_phone ON public.saved_payment_cards(customer_phone);

            CREATE TABLE IF NOT EXISTS public.escrow_ledger (
                id TEXT PRIMARY KEY,
                order_id TEXT NOT NULL UNIQUE,
                customer_id TEXT NOT NULL,
                customer_phone TEXT DEFAULT '',
                partner_id TEXT DEFAULT '',
                partner_name TEXT DEFAULT '',
                gross_amount NUMERIC NOT NULL DEFAULT 0,
                platform_fee_amount NUMERIC DEFAULT 0,
                vendor_payout_amount NUMERIC DEFAULT 0,
                payment_reference TEXT DEFAULT '',
                status TEXT NOT NULL DEFAULT 'HELD',
                held_at BIGINT DEFAULT 0,
                release_after_at BIGINT DEFAULT 0,
                released_at BIGINT DEFAULT 0,
                refunded_at BIGINT DEFAULT 0,
                note TEXT DEFAULT '',
                partner_splits_json TEXT DEFAULT ''
            );
            ALTER TABLE public.escrow_ledger ADD COLUMN IF NOT EXISTS partner_splits_json TEXT DEFAULT '';
            CREATE INDEX IF NOT EXISTS idx_escrow_status_release ON public.escrow_ledger(status, release_after_at);
            CREATE INDEX IF NOT EXISTS idx_escrow_customer ON public.escrow_ledger(customer_id);

            CREATE TABLE IF NOT EXISTS public.user_wallets (
                customer_id TEXT PRIMARY KEY,
                customer_email TEXT DEFAULT '',
                customer_phone TEXT DEFAULT '',
                balance_naira NUMERIC NOT NULL DEFAULT 0,
                locked_escrow_naira NUMERIC NOT NULL DEFAULT 0,
                updated_at BIGINT DEFAULT 0
            );
            ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS customer_email TEXT DEFAULT '';
            ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS customer_phone TEXT DEFAULT '';
            ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS balance_naira NUMERIC DEFAULT 0;
            ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS locked_escrow_naira NUMERIC DEFAULT 0;
            ALTER TABLE public.user_wallets ADD COLUMN IF NOT EXISTS updated_at BIGINT DEFAULT 0;

            CREATE TABLE IF NOT EXISTS public.wallet_transactions (
                id TEXT PRIMARY KEY,
                customer_id TEXT NOT NULL,
                order_id TEXT DEFAULT '',
                type TEXT NOT NULL,
                amount_naira NUMERIC NOT NULL DEFAULT 0,
                reference TEXT DEFAULT '',
                status TEXT DEFAULT 'COMPLETED',
                bank_name TEXT DEFAULT '',
                account_number TEXT DEFAULT '',
                account_name TEXT DEFAULT '',
                note TEXT DEFAULT '',
                created_at BIGINT DEFAULT 0
            );
            CREATE INDEX IF NOT EXISTS idx_wallet_tx_customer ON public.wallet_transactions(customer_id, created_at DESC);

            -- 2. GRANTS & LEAST-PRIVILEGE ROW LEVEL SECURITY (RLS) POLICIES
            GRANT USAGE ON SCHEMA public TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.products TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.customers TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.orders TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.order_items TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.pre_orders TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.store_profile TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.forwarded_receipts TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.customer_notifications TO anon, authenticated;
            GRANT SELECT ON TABLE public.paystack_transactions TO anon, authenticated;
            GRANT INSERT, SELECT ON TABLE public.app_security_telemetry TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.saved_payment_cards TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.escrow_ledger TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.user_wallets TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE ON TABLE public.wallet_transactions TO anon, authenticated;

            ALTER TABLE public.products ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "Public Read & Sync Access on products" ON public.products;
            CREATE POLICY "Public Read & Sync Access on products" ON public.products FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.customers ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "Public Read & Sync Access on customers" ON public.customers;
            DROP POLICY IF EXISTS "Customers Read Access" ON public.customers;
            DROP POLICY IF EXISTS "Customers Insert Access" ON public.customers;
            DROP POLICY IF EXISTS "Customers Update Access" ON public.customers;
            CREATE POLICY "Customers Read Access" ON public.customers FOR SELECT TO anon, authenticated USING (true);
            CREATE POLICY "Customers Insert Access" ON public.customers FOR INSERT TO anon, authenticated WITH CHECK (true);
            CREATE POLICY "Customers Update Access" ON public.customers FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "Public Read & Sync Access on orders" ON public.orders;
            DROP POLICY IF EXISTS "Orders Read Access" ON public.orders;
            DROP POLICY IF EXISTS "Orders Insert Access" ON public.orders;
            DROP POLICY IF EXISTS "Orders Update Access" ON public.orders;
            CREATE POLICY "Orders Read Access" ON public.orders FOR SELECT TO anon, authenticated USING (true);
            CREATE POLICY "Orders Insert Access" ON public.orders FOR INSERT TO anon, authenticated WITH CHECK (true);
            CREATE POLICY "Orders Update Access" ON public.orders FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.order_items ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "OrderItems Read Access" ON public.order_items;
            DROP POLICY IF EXISTS "OrderItems Insert Access" ON public.order_items;
            DROP POLICY IF EXISTS "OrderItems Update Access" ON public.order_items;
            CREATE POLICY "OrderItems Read Access" ON public.order_items FOR SELECT TO anon, authenticated USING (true);
            CREATE POLICY "OrderItems Insert Access" ON public.order_items FOR INSERT TO anon, authenticated WITH CHECK (true);
            CREATE POLICY "OrderItems Update Access" ON public.order_items FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.pre_orders ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "PreOrders Read Access" ON public.pre_orders;
            DROP POLICY IF EXISTS "PreOrders Insert Access" ON public.pre_orders;
            DROP POLICY IF EXISTS "PreOrders Update Access" ON public.pre_orders;
            CREATE POLICY "PreOrders Read Access" ON public.pre_orders FOR SELECT TO anon, authenticated USING (true);
            CREATE POLICY "PreOrders Insert Access" ON public.pre_orders FOR INSERT TO anon, authenticated WITH CHECK (true);
            CREATE POLICY "PreOrders Update Access" ON public.pre_orders FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.store_profile ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "StoreProfile Read & Upsert" ON public.store_profile;
            DROP POLICY IF EXISTS "StoreProfile Read & Sync Access" ON public.store_profile;
            CREATE POLICY "StoreProfile Read & Sync Access" ON public.store_profile FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.forwarded_receipts ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "ForwardedReceipts Read & Sync Access" ON public.forwarded_receipts;
            CREATE POLICY "ForwardedReceipts Read & Sync Access" ON public.forwarded_receipts FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.paystack_transactions ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "Public Read & Sync Access on paystack_transactions" ON public.paystack_transactions;
            DROP POLICY IF EXISTS "Paystack Ledger Read Only for Clients" ON public.paystack_transactions;
            CREATE POLICY "Paystack Ledger Read Only for Clients" ON public.paystack_transactions FOR SELECT TO anon, authenticated USING (true);

            ALTER TABLE public.app_security_telemetry ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "Public Insert & Read on app_security_telemetry" ON public.app_security_telemetry;
            DROP POLICY IF EXISTS "Telemetry Read & Insert" ON public.app_security_telemetry;
            DROP POLICY IF EXISTS "Telemetry Insert Only" ON public.app_security_telemetry;
            CREATE POLICY "Telemetry Read & Insert" ON public.app_security_telemetry FOR SELECT TO anon, authenticated USING (true);
            CREATE POLICY "Telemetry Insert Only" ON public.app_security_telemetry FOR INSERT TO anon, authenticated WITH CHECK (true);

            ALTER TABLE public.customer_notifications ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "CustomerNotifications Read Access" ON public.customer_notifications;
            DROP POLICY IF EXISTS "CustomerNotifications Insert Access" ON public.customer_notifications;
            DROP POLICY IF EXISTS "CustomerNotifications Update Access" ON public.customer_notifications;
            CREATE POLICY "CustomerNotifications Read Access" ON public.customer_notifications FOR SELECT TO anon, authenticated USING (true);
            CREATE POLICY "CustomerNotifications Insert Access" ON public.customer_notifications FOR INSERT TO anon, authenticated WITH CHECK (true);
            CREATE POLICY "CustomerNotifications Update Access" ON public.customer_notifications FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.saved_payment_cards ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "SavedCards Access" ON public.saved_payment_cards;
            CREATE POLICY "SavedCards Access" ON public.saved_payment_cards FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.escrow_ledger ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "EscrowLedger Read Access" ON public.escrow_ledger;
            DROP POLICY IF EXISTS "EscrowLedger Upsert Access" ON public.escrow_ledger;
            DROP POLICY IF EXISTS "EscrowLedger Update Access" ON public.escrow_ledger;
            CREATE POLICY "EscrowLedger Read Access" ON public.escrow_ledger FOR SELECT TO anon, authenticated USING (true);
            CREATE POLICY "EscrowLedger Upsert Access" ON public.escrow_ledger FOR INSERT TO anon, authenticated WITH CHECK (true);
            CREATE POLICY "EscrowLedger Update Access" ON public.escrow_ledger FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.user_wallets ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "UserWallets Access" ON public.user_wallets;
            CREATE POLICY "UserWallets Access" ON public.user_wallets FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

            ALTER TABLE public.wallet_transactions ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "WalletTransactions Access" ON public.wallet_transactions;
            CREATE POLICY "WalletTransactions Access" ON public.wallet_transactions FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

            DO $$
            BEGIN
                ALTER PUBLICATION supabase_realtime ADD TABLE public.customer_notifications;
            EXCEPTION WHEN OTHERS THEN
                NULL;
            END $$;
            DO $$
            BEGIN
                ALTER PUBLICATION supabase_realtime ADD TABLE public.orders;
            EXCEPTION WHEN OTHERS THEN
                NULL;
            END $$;
            DO $$
            BEGIN
                ALTER PUBLICATION supabase_realtime ADD TABLE public.escrow_ledger;
            EXCEPTION WHEN OTHERS THEN
                NULL;
            END $$;
            DO $$
            BEGIN
                ALTER PUBLICATION supabase_realtime ADD TABLE public.user_wallets;
            EXCEPTION WHEN OTHERS THEN
                NULL;
            END $$;

            -- 3. SUPABASE STORAGE BUCKETS INITIALIZATION
            INSERT INTO storage.buckets (id, name, public) 
            VALUES ('shop-receipts', 'shop-receipts', true)
            ON CONFLICT (id) DO UPDATE SET public = true;

            INSERT INTO storage.buckets (id, name, public) 
            VALUES ('product-media', 'product-media', true)
            ON CONFLICT (id) DO UPDATE SET public = true;

            INSERT INTO storage.buckets (id, name, public) 
            VALUES ('customer-avatars', 'customer-avatars', true)
            ON CONFLICT (id) DO UPDATE SET public = true;

            -- 4. SUPABASE STORAGE BUCKET POLICIES (storage.objects)
            DROP POLICY IF EXISTS "Public Read on shop-receipts" ON storage.objects;
            CREATE POLICY "Public Read on shop-receipts" ON storage.objects FOR SELECT USING (bucket_id = 'shop-receipts');
            DROP POLICY IF EXISTS "Public Insert on shop-receipts" ON storage.objects;
            CREATE POLICY "Public Insert on shop-receipts" ON storage.objects FOR INSERT WITH CHECK (bucket_id = 'shop-receipts');
            DROP POLICY IF EXISTS "Public Update on shop-receipts" ON storage.objects;
            CREATE POLICY "Public Update on shop-receipts" ON storage.objects FOR UPDATE USING (bucket_id = 'shop-receipts');
            DROP POLICY IF EXISTS "Public Delete on shop-receipts" ON storage.objects;
            CREATE POLICY "Public Delete on shop-receipts" ON storage.objects FOR DELETE USING (bucket_id = 'shop-receipts');

            DROP POLICY IF EXISTS "Public Read on product-media" ON storage.objects;
            CREATE POLICY "Public Read on product-media" ON storage.objects FOR SELECT USING (bucket_id = 'product-media');
            DROP POLICY IF EXISTS "Public Insert on product-media" ON storage.objects;
            CREATE POLICY "Public Insert on product-media" ON storage.objects FOR INSERT WITH CHECK (bucket_id = 'product-media');
            DROP POLICY IF EXISTS "Public Update on product-media" ON storage.objects;
            CREATE POLICY "Public Update on product-media" ON storage.objects FOR UPDATE USING (bucket_id = 'product-media');
            DROP POLICY IF EXISTS "Public Delete on product-media" ON storage.objects;
            CREATE POLICY "Public Delete on product-media" ON storage.objects FOR DELETE USING (bucket_id = 'product-media');

            DROP POLICY IF EXISTS "Public Read on customer-avatars" ON storage.objects;
            CREATE POLICY "Public Read on customer-avatars" ON storage.objects FOR SELECT USING (bucket_id = 'customer-avatars');
            DROP POLICY IF EXISTS "Public Insert on customer-avatars" ON storage.objects;
            CREATE POLICY "Public Insert on customer-avatars" ON storage.objects FOR INSERT WITH CHECK (bucket_id = 'customer-avatars');
            DROP POLICY IF EXISTS "Public Update on customer-avatars" ON storage.objects;
            CREATE POLICY "Public Update on customer-avatars" ON storage.objects FOR UPDATE USING (bucket_id = 'customer-avatars');

            -- 5. ATOMIC & IDEMPOTENT STOCK DECREMENT RPC (RUNS ONLY WHEN ORDER IS PAID)
            CREATE OR REPLACE FUNCTION public.decrement_stock_for_paid_order(
                p_order_id TEXT,
                p_reference TEXT DEFAULT ''
            )
            RETURNS JSONB
            LANGUAGE plpgsql
            SECURITY DEFINER
            AS $$
            DECLARE
                v_order RECORD;
                v_item RECORD;
                v_json_item JSONB;
                v_qty INT;
                v_prod_id TEXT;
                v_decremented_count INT := 0;
            BEGIN
                SELECT * INTO v_order FROM public.orders WHERE order_id = p_order_id FOR UPDATE;
                IF NOT FOUND THEN
                    RETURN jsonb_build_object('ok', false, 'reason', 'order_not_found');
                END IF;
                IF COALESCE(v_order.stock_decremented, FALSE) THEN
                    RETURN jsonb_build_object('ok', true, 'already_decremented', true, 'order_id', p_order_id);
                END IF;

                FOR v_item IN
                    SELECT product_id, GREATEST(1, COALESCE(quantity, 1)) AS qty
                    FROM public.order_items WHERE order_id = p_order_id
                LOOP
                    UPDATE public.products
                    SET stock_quantity = GREATEST(0, COALESCE(stock_quantity, 0) - v_item.qty)
                    WHERE id = v_item.product_id;
                    v_decremented_count := v_decremented_count + 1;
                END LOOP;

                IF v_decremented_count = 0 AND COALESCE(v_order.order_items_json, '') <> '' THEN
                    BEGIN
                        FOR v_json_item IN SELECT * FROM jsonb_array_elements(v_order.order_items_json::jsonb)
                        LOOP
                            v_prod_id := COALESCE(v_json_item->>'product_id', v_json_item->>'productId', '');
                            v_qty := GREATEST(1, COALESCE((v_json_item->>'quantity')::INT, 1));
                            IF v_prod_id <> '' THEN
                                UPDATE public.products
                                SET stock_quantity = GREATEST(0, COALESCE(stock_quantity, 0) - v_qty)
                                WHERE id = v_prod_id;
                                v_decremented_count := v_decremented_count + 1;
                            END IF;
                        END LOOP;
                    EXCEPTION WHEN OTHERS THEN
                        NULL;
                    END;
                END IF;

                UPDATE public.orders
                SET stock_decremented = TRUE,
                    payment_status = 'paid',
                    status = CASE WHEN status IN ('PENDING_VERIFICATION', 'PENDING', '') THEN 'CONFIRMED' ELSE status END,
                    payment_reference = CASE WHEN COALESCE(p_reference, '') <> '' THEN p_reference ELSE payment_reference END
                WHERE order_id = p_order_id;

                RETURN jsonb_build_object('ok', true, 'already_decremented', false, 'order_id', p_order_id, 'items_updated', v_decremented_count);
            END;
            $$;

            GRANT EXECUTE ON FUNCTION public.decrement_stock_for_paid_order(TEXT, TEXT) TO anon, authenticated, service_role;

            CREATE OR REPLACE FUNCTION public.release_escrow_for_order(
                p_order_id TEXT,
                p_reason TEXT DEFAULT 'Buyer confirmed delivery'
            )
            RETURNS JSONB
            LANGUAGE plpgsql
            SECURITY DEFINER
            AS $$
            DECLARE
                v_escrow RECORD;
                v_now BIGINT := (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT;
            BEGIN
                SELECT * INTO v_escrow FROM public.escrow_ledger WHERE order_id = p_order_id FOR UPDATE;
                IF NOT FOUND THEN RETURN jsonb_build_object('ok', false, 'reason', 'escrow_not_found'); END IF;
                IF v_escrow.status = 'RELEASED' THEN RETURN jsonb_build_object('ok', true, 'already_released', true, 'order_id', p_order_id); END IF;
                IF v_escrow.status = 'REFUNDED' THEN RETURN jsonb_build_object('ok', false, 'reason', 'already_refunded', 'order_id', p_order_id); END IF;

                UPDATE public.escrow_ledger
                SET status = 'RELEASED', released_at = v_now, note = COALESCE(NULLIF(p_reason, ''), 'Escrow released to merchant')
                WHERE order_id = p_order_id;

                UPDATE public.orders
                SET escrow_status = 'RELEASED',
                    buyer_confirmed_delivery_at = CASE WHEN buyer_confirmed_delivery_at = 0 THEN v_now ELSE buyer_confirmed_delivery_at END,
                    status = CASE WHEN status IN ('CONFIRMED', 'VERIFIED', 'OUT_FOR_DELIVERY') THEN 'DELIVERED' ELSE status END
                WHERE order_id = p_order_id;

                UPDATE public.user_wallets
                SET locked_escrow_naira = GREATEST(0, COALESCE(locked_escrow_naira, 0) - COALESCE(v_escrow.gross_amount, 0)),
                    updated_at = v_now
                WHERE customer_id = v_escrow.customer_id;

                RETURN jsonb_build_object('ok', true, 'order_id', p_order_id, 'released_at', v_now);
            END;
            $$;
            GRANT EXECUTE ON FUNCTION public.release_escrow_for_order(TEXT, TEXT) TO anon, authenticated, service_role;

            CREATE OR REPLACE FUNCTION public.credit_wallet_refund(
                p_customer_id TEXT,
                p_order_id TEXT,
                p_amount NUMERIC,
                p_ref TEXT DEFAULT '',
                p_note TEXT DEFAULT 'Order refund credited to wallet'
            )
            RETURNS JSONB
            LANGUAGE plpgsql
            SECURITY DEFINER
            AS $$
            DECLARE
                v_now BIGINT := (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT;
                v_tx_id TEXT := 'WTX-' || SUBSTRING(MD5(COALESCE(p_order_id, '') || COALESCE(p_ref, '') || v_now::TEXT), 1, 10);
                v_new_balance NUMERIC;
            BEGIN
                IF COALESCE(p_customer_id, '') = '' OR COALESCE(p_amount, 0) <= 0 THEN
                    RETURN jsonb_build_object('ok', false, 'reason', 'invalid_customer_or_amount');
                END IF;
                INSERT INTO public.user_wallets (customer_id, balance_naira, locked_escrow_naira, updated_at)
                VALUES (p_customer_id, p_amount, 0, v_now)
                ON CONFLICT (customer_id) DO UPDATE
                SET balance_naira = COALESCE(public.user_wallets.balance_naira, 0) + p_amount,
                    locked_escrow_naira = GREATEST(0, COALESCE(public.user_wallets.locked_escrow_naira, 0) - p_amount),
                    updated_at = v_now
                RETURNING balance_naira INTO v_new_balance;

                INSERT INTO public.wallet_transactions (id, customer_id, order_id, type, amount_naira, reference, status, note, created_at)
                VALUES (v_tx_id, p_customer_id, COALESCE(p_order_id, ''), 'REFUND_CREDIT', p_amount, COALESCE(NULLIF(p_ref, ''), v_tx_id), 'COMPLETED', COALESCE(p_note, 'Refund credit'), v_now);

                UPDATE public.escrow_ledger SET status = 'REFUNDED', refunded_at = v_now WHERE order_id = p_order_id AND status IN ('HELD', 'DELIVERY_CONFIRMED', 'DISPUTED');
                UPDATE public.orders SET escrow_status = 'REFUNDED' WHERE order_id = p_order_id;
                RETURN jsonb_build_object('ok', true, 'customer_id', p_customer_id, 'new_balance', v_new_balance, 'tx_id', v_tx_id);
            END;
            $$;
            GRANT EXECUTE ON FUNCTION public.credit_wallet_refund(TEXT, TEXT, NUMERIC, TEXT, TEXT) TO anon, authenticated, service_role;

            CREATE OR REPLACE FUNCTION public.debit_wallet_for_order(
                p_customer_id TEXT,
                p_order_id TEXT,
                p_amount NUMERIC,
                p_ref TEXT DEFAULT ''
            )
            RETURNS JSONB
            LANGUAGE plpgsql
            SECURITY DEFINER
            AS $$
            DECLARE
                v_wallet RECORD;
                v_now BIGINT := (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT;
                v_tx_id TEXT := 'WDB-' || SUBSTRING(MD5(COALESCE(p_order_id, '') || COALESCE(p_ref, '') || v_now::TEXT), 1, 10);
            BEGIN
                SELECT * INTO v_wallet FROM public.user_wallets WHERE customer_id = p_customer_id FOR UPDATE;
                IF NOT FOUND OR COALESCE(v_wallet.balance_naira, 0) < COALESCE(p_amount, 0) THEN
                    RETURN jsonb_build_object('ok', false, 'reason', 'insufficient_wallet_balance');
                END IF;
                UPDATE public.user_wallets SET balance_naira = COALESCE(balance_naira, 0) - p_amount, updated_at = v_now WHERE customer_id = p_customer_id;
                INSERT INTO public.wallet_transactions (id, customer_id, order_id, type, amount_naira, reference, status, note, created_at)
                VALUES (v_tx_id, p_customer_id, COALESCE(p_order_id, ''), 'ORDER_DEBIT', p_amount, COALESCE(NULLIF(p_ref, ''), v_tx_id), 'COMPLETED', 'Paid order using Shoppapp Wallet balance', v_now);
                RETURN jsonb_build_object('ok', true, 'tx_id', v_tx_id, 'remaining_balance', v_wallet.balance_naira - p_amount);
            END;
            $$;
            GRANT EXECUTE ON FUNCTION public.debit_wallet_for_order(TEXT, TEXT, NUMERIC, TEXT) TO anon, authenticated, service_role;

            -- 6. ENTERPRISE MULTI-PARTNER ESCROW, SUBACCOUNTS, BATCHES, DISPUTES, CART LOCKS & PICKUP HUBS
            DO $$ BEGIN CREATE EXTENSION IF NOT EXISTS pgcrypto; EXCEPTION WHEN OTHERS THEN NULL; END $$;
            DO $$ BEGIN CREATE EXTENSION IF NOT EXISTS pg_cron; EXCEPTION WHEN OTHERS THEN NULL; END $$;
            DO $$ BEGIN CREATE EXTENSION IF NOT EXISTS pg_net; EXCEPTION WHEN OTHERS THEN NULL; END $$;

            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS cashless_state TEXT DEFAULT 'unpaid';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS cashless_payment_mode TEXT DEFAULT 'ONLINE_ONE_TIME_ACCOUNT';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_number TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_bank TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_name TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS virtual_account_expires_at BIGINT DEFAULT 0;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS doorstep_qr_payload TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS delivery_otp_hash TEXT DEFAULT '';
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS delivered_at TIMESTAMPTZ;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS otp_verified_at TIMESTAMPTZ;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS escrow_expires_at TIMESTAMPTZ;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS dispute_flag BOOLEAN DEFAULT FALSE;
            ALTER TABLE public.orders ADD COLUMN IF NOT EXISTS vat_amount NUMERIC DEFAULT 0;

            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS partner_product_id TEXT DEFAULT '';
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_bargain_active BOOLEAN DEFAULT FALSE;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_promo_active BOOLEAN DEFAULT FALSE;
            ALTER TABLE public.products ADD COLUMN IF NOT EXISTS is_loyalty_active BOOLEAN DEFAULT FALSE;

            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS state TEXT DEFAULT '';
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS pickup_station_id TEXT DEFAULT '';
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS delivery_zone_tier TEXT DEFAULT '';
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS delivery_condition_id TEXT DEFAULT 'cond_pickup';
            ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS street_address TEXT DEFAULT '';

            ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS vip_package_price_naira DOUBLE PRECISION DEFAULT 10000;
            ALTER TABLE public.store_profile ADD COLUMN IF NOT EXISTS vip_package_rules TEXT DEFAULT 'Curated luxury gift wrapping, fragile-care handling, & priority concierge courier for estates, hotels, and corporate venues.';

            CREATE TABLE IF NOT EXISTS public.profiles (
                id TEXT PRIMARY KEY,
                auth_user_id UUID UNIQUE,
                role TEXT NOT NULL DEFAULT 'CUSTOMER',
                partner_id TEXT DEFAULT '',
                full_name TEXT NOT NULL DEFAULT '',
                email TEXT UNIQUE,
                phone_number TEXT DEFAULT '',
                security_pin_hash TEXT DEFAULT '',
                account_deletion_status TEXT NOT NULL DEFAULT 'ACTIVE',
                deletion_requested_at TIMESTAMPTZ,
                deleted_at TIMESTAMPTZ,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            CREATE TABLE IF NOT EXISTS public.partner_mous (
                id TEXT PRIMARY KEY,
                partner_id TEXT NOT NULL UNIQUE,
                business_name TEXT NOT NULL DEFAULT '',
                bargain_agreed BOOLEAN NOT NULL DEFAULT FALSE,
                promo_agreed BOOLEAN NOT NULL DEFAULT FALSE,
                loyalty_agreed BOOLEAN NOT NULL DEFAULT FALSE,
                admin_commission_percent NUMERIC NOT NULL DEFAULT 10.0,
                partner_share_percent NUMERIC NOT NULL DEFAULT 90.0,
                commission_splits JSONB NOT NULL DEFAULT '{}'::jsonb,
                signature_hash TEXT NOT NULL DEFAULT '',
                is_signed BOOLEAN NOT NULL DEFAULT FALSE,
                signed_at TIMESTAMPTZ,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            CREATE TABLE IF NOT EXISTS public.partner_products (
                id TEXT PRIMARY KEY,
                partner_id TEXT NOT NULL,
                partner_product_id TEXT NOT NULL UNIQUE,
                title TEXT NOT NULL,
                category TEXT NOT NULL DEFAULT 'General',
                brand TEXT NOT NULL DEFAULT '',
                initial_stock INT NOT NULL DEFAULT 0,
                remaining_stock INT NOT NULL DEFAULT 0,
                base_price_kobo BIGINT NOT NULL DEFAULT 0,
                is_bargain_active BOOLEAN NOT NULL DEFAULT FALSE,
                is_promo_active BOOLEAN NOT NULL DEFAULT FALSE,
                is_loyalty_active BOOLEAN NOT NULL DEFAULT FALSE,
                is_catalog_locked BOOLEAN NOT NULL DEFAULT FALSE,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            CREATE TABLE IF NOT EXISTS public.partner_subaccounts (
                partner_id TEXT PRIMARY KEY,
                business_name TEXT NOT NULL,
                subaccount_code TEXT DEFAULT '',
                recipient_code TEXT DEFAULT '',
                bank_name TEXT DEFAULT '',
                bank_code TEXT DEFAULT '',
                account_number TEXT DEFAULT '',
                split_type TEXT NOT NULL DEFAULT 'percentage',
                split_value NUMERIC NOT NULL DEFAULT 85.0,
                admin_fee_percent NUMERIC NOT NULL DEFAULT 15.0,
                is_active BOOLEAN NOT NULL DEFAULT TRUE,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            CREATE TABLE IF NOT EXISTS public.escrow_transactions (
                id TEXT PRIMARY KEY,
                order_id TEXT NOT NULL UNIQUE,
                customer_id TEXT NOT NULL DEFAULT 'guest',
                customer_phone TEXT DEFAULT '',
                partner_id TEXT DEFAULT '',
                partner_name TEXT DEFAULT '',
                subaccount_code TEXT DEFAULT '',
                paystack_reference TEXT UNIQUE,
                payment_mode TEXT NOT NULL DEFAULT 'ONLINE_ONE_TIME_ACCOUNT',
                virtual_account_number TEXT DEFAULT '',
                virtual_account_bank TEXT DEFAULT '',
                virtual_account_name TEXT DEFAULT '',
                virtual_account_expires_at TIMESTAMPTZ,
                doorstep_qr_payload TEXT DEFAULT '',
                amount_kobo BIGINT NOT NULL DEFAULT 0,
                admin_split_kobo BIGINT NOT NULL DEFAULT 0,
                partner_split_kobo BIGINT NOT NULL DEFAULT 0,
                currency TEXT NOT NULL DEFAULT 'NGN',
                escrow_status TEXT NOT NULL DEFAULT 'unpaid',
                delivery_otp_hash TEXT DEFAULT '',
                delivered_at TIMESTAMPTZ,
                otp_verified_at TIMESTAMPTZ,
                otp_gps_coords TEXT DEFAULT '',
                rider_id TEXT DEFAULT '',
                escrow_expires_at TIMESTAMPTZ,
                released_at TIMESTAMPTZ,
                refunded_at TIMESTAMPTZ,
                dispute_flag BOOLEAN NOT NULL DEFAULT FALSE,
                dispute_category TEXT DEFAULT '',
                dispute_photo_url TEXT DEFAULT '',
                partner_splits_json TEXT DEFAULT '[]',
                expected_exact_amount_kobo BIGINT DEFAULT 0,
                paid_amount_kobo BIGINT DEFAULT 0,
                payment_status TEXT DEFAULT 'PENDING',
                handover_verified_at TIMESTAMPTZ,
                escrow_release_due_at TIMESTAMPTZ,
                escrow_release_mode TEXT DEFAULT 'HELD',
                batch_id TEXT DEFAULT '',
                note TEXT DEFAULT '',
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            CREATE TABLE IF NOT EXISTS public.escrow_payouts (
                id TEXT PRIMARY KEY,
                payout_key TEXT NOT NULL UNIQUE,
                order_id TEXT NOT NULL,
                recipient_type TEXT NOT NULL,
                partner_id TEXT DEFAULT '',
                partner_name TEXT DEFAULT '',
                recipient_code TEXT DEFAULT '',
                subaccount_code TEXT DEFAULT '',
                amount_kobo BIGINT NOT NULL DEFAULT 0,
                paystack_transfer_ref TEXT DEFAULT '',
                status TEXT NOT NULL DEFAULT 'pending',
                trigger_source TEXT NOT NULL DEFAULT 'cron',
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            CREATE TABLE IF NOT EXISTS public.shipment_batches (
                id TEXT PRIMARY KEY,
                order_id TEXT NOT NULL,
                partner_id TEXT NOT NULL DEFAULT '',
                partner_name TEXT NOT NULL DEFAULT 'Shoppapp Central',
                delivery_type TEXT NOT NULL DEFAULT 'DOORSTEP',
                pickup_station_id TEXT DEFAULT '',
                eta_start TIMESTAMPTZ,
                eta_end TIMESTAMPTZ,
                arrived_at TIMESTAMPTZ,
                pickup_deadline_at TIMESTAMPTZ,
                is_pickup_overdue BOOLEAN NOT NULL DEFAULT FALSE,
                paystack_delivery_pin_hash TEXT NOT NULL DEFAULT '',
                handover_verified_at TIMESTAMPTZ,
                batch_status TEXT NOT NULL DEFAULT 'PROCESSING',
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            CREATE TABLE IF NOT EXISTS public.batch_items (
                id TEXT PRIMARY KEY,
                batch_id TEXT NOT NULL REFERENCES public.shipment_batches(id) ON DELETE CASCADE,
                order_id TEXT NOT NULL,
                partner_id TEXT NOT NULL DEFAULT '',
                partner_product_id TEXT NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                quantity INT NOT NULL DEFAULT 1,
                unit_price_kobo BIGINT NOT NULL DEFAULT 0,
                discount_kobo BIGINT NOT NULL DEFAULT 0,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            CREATE TABLE IF NOT EXISTS public.disputes (
                id TEXT PRIMARY KEY,
                order_id TEXT NOT NULL,
                batch_id TEXT DEFAULT '',
                customer_id TEXT NOT NULL DEFAULT '',
                partner_id TEXT NOT NULL DEFAULT '',
                fault_category TEXT NOT NULL DEFAULT 'DEFECTIVE',
                reason TEXT NOT NULL DEFAULT '',
                evidence_urls TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
                refund_status TEXT NOT NULL DEFAULT 'OPEN_FROZEN',
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                resolved_at TIMESTAMPTZ
            );

            CREATE TABLE IF NOT EXISTS public.paystack_audit_logs (
                id TEXT PRIMARY KEY,
                order_id TEXT DEFAULT '',
                reference TEXT DEFAULT '',
                partner_id TEXT DEFAULT '',
                event_type TEXT NOT NULL,
                actor_role TEXT NOT NULL DEFAULT 'PAYSTACK',
                expected_amount_kobo BIGINT DEFAULT 0,
                paid_amount_kobo BIGINT DEFAULT 0,
                payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            CREATE TABLE IF NOT EXISTS public.audit_logs (
                id TEXT PRIMARY KEY,
                order_id TEXT DEFAULT '',
                actor_role TEXT NOT NULL DEFAULT 'SYSTEM',
                actor_id TEXT NOT NULL DEFAULT 'system',
                action TEXT NOT NULL,
                details_json JSONB NOT NULL DEFAULT '{}'::jsonb,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );

            -- REAL-TIME ATOMIC CART RESERVATION LOCKS (15-MIN TTL)
            CREATE TABLE IF NOT EXISTS public.cart_reservations (
                lock_id TEXT PRIMARY KEY,
                product_id TEXT NOT NULL,
                variant_key TEXT NOT NULL DEFAULT '',
                quantity INT NOT NULL CHECK (quantity >= 1),
                reserved_by_session_or_user TEXT NOT NULL,
                reservation_expires_at TIMESTAMPTZ NOT NULL,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );
            CREATE INDEX IF NOT EXISTS idx_cart_res_product_variant ON public.cart_reservations(product_id, variant_key, reservation_expires_at);
            CREATE INDEX IF NOT EXISTS idx_cart_res_holder ON public.cart_reservations(reserved_by_session_or_user);
            CREATE UNIQUE INDEX IF NOT EXISTS idx_cart_res_unique_holder_item ON public.cart_reservations(product_id, variant_key, reserved_by_session_or_user);

            GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.cart_reservations TO anon, authenticated, service_role;
            ALTER TABLE public.cart_reservations ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "Cart Reservations Public Read & Session Write" ON public.cart_reservations;
            CREATE POLICY "Cart Reservations Public Read & Session Write" ON public.cart_reservations FOR ALL TO anon, authenticated USING (TRUE) WITH CHECK (TRUE);

            CREATE OR REPLACE FUNCTION public.release_expired_cart_locks()
            RETURNS INT LANGUAGE plpgsql SECURITY DEFINER AS $$
            DECLARE v_deleted INT := 0;
            BEGIN
                WITH deleted AS (
                    DELETE FROM public.cart_reservations WHERE reservation_expires_at <= NOW() RETURNING lock_id
                )
                SELECT COUNT(*) INTO v_deleted FROM deleted;
                RETURN v_deleted;
            END;
            $$;

            CREATE OR REPLACE FUNCTION public.reserve_cart_item_atomic(
                p_product_id TEXT,
                p_variant_key TEXT DEFAULT '',
                p_quantity INT DEFAULT 1,
                p_session_or_user TEXT DEFAULT '',
                p_ttl_minutes INT DEFAULT 15
            )
            RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER AS $$
            DECLARE
                v_stock INT := 0;
                v_reserved_other INT := 0;
                v_existing RECORD;
                v_expires_at TIMESTAMPTZ := NOW() + make_interval(mins => GREATEST(1, COALESCE(p_ttl_minutes, 15)));
                v_clean_variant TEXT := COALESCE(p_variant_key, '');
                v_clean_qty INT := GREATEST(1, COALESCE(p_quantity, 1));
                v_lock_id TEXT;
            BEGIN
                IF COALESCE(TRIM(p_product_id), '') = '' OR COALESCE(TRIM(p_session_or_user), '') = '' THEN
                    RETURN jsonb_build_object('ok', false, 'reason', 'invalid_arguments', 'message', 'Product ID and session ID are required.');
                END IF;
                DELETE FROM public.cart_reservations WHERE reservation_expires_at <= NOW();
                SELECT COALESCE(stock_quantity, 0) INTO v_stock FROM public.products WHERE id = p_product_id FOR UPDATE;
                IF NOT FOUND THEN
                    SELECT COALESCE(remaining_stock, 0) INTO v_stock FROM public.partner_products WHERE id = p_product_id OR partner_product_id = p_product_id FOR UPDATE;
                END IF;
                IF v_stock IS NULL OR v_stock <= 0 THEN
                    RETURN jsonb_build_object('ok', false, 'reason', 'out_of_stock', 'available', 0, 'message', 'Product is currently out of stock.');
                END IF;
                SELECT COALESCE(SUM(quantity), 0) INTO v_reserved_other FROM public.cart_reservations
                WHERE product_id = p_product_id AND reservation_expires_at > NOW() AND reserved_by_session_or_user <> p_session_or_user;
                IF (v_stock - v_reserved_other) < v_clean_qty THEN
                    RETURN jsonb_build_object('ok', false, 'reason', 'reserved_by_other_cart', 'available', GREATEST(0, v_stock - v_reserved_other), 'reserved_other', v_reserved_other, 'message', 'Currently Reserved in Another Cart');
                END IF;
                SELECT * INTO v_existing FROM public.cart_reservations
                WHERE product_id = p_product_id AND variant_key = v_clean_variant AND reserved_by_session_or_user = p_session_or_user FOR UPDATE;
                IF FOUND THEN
                    v_lock_id := v_existing.lock_id;
                    UPDATE public.cart_reservations SET quantity = v_clean_qty, reservation_expires_at = v_expires_at, updated_at = NOW() WHERE lock_id = v_lock_id;
                ELSE
                    v_lock_id := 'LOCK-' || p_product_id || '-' || substr(md5(p_session_or_user || '-' || v_clean_variant), 1, 8);
                    INSERT INTO public.cart_reservations(lock_id, product_id, variant_key, quantity, reserved_by_session_or_user, reservation_expires_at)
                    VALUES (v_lock_id, p_product_id, v_clean_variant, v_clean_qty, p_session_or_user, v_expires_at);
                END IF;
                RETURN jsonb_build_object('ok', true, 'lock_id', v_lock_id, 'product_id', p_product_id, 'variant_key', v_clean_variant, 'quantity', v_clean_qty, 'reserved_by_session_or_user', p_session_or_user, 'reservation_expires_at', v_expires_at, 'remaining_available', GREATEST(0, v_stock - v_reserved_other - v_clean_qty));
            END;
            $$;

            CREATE OR REPLACE FUNCTION public.release_cart_reservation(
                p_product_id TEXT DEFAULT '',
                p_variant_key TEXT DEFAULT '',
                p_session_or_user TEXT DEFAULT ''
            )
            RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER AS $$
            DECLARE v_deleted INT := 0;
            BEGIN
                IF COALESCE(TRIM(p_session_or_user), '') = '' THEN RETURN jsonb_build_object('ok', false, 'deleted', 0); END IF;
                IF COALESCE(TRIM(p_product_id), '') = '' THEN
                    WITH d AS (DELETE FROM public.cart_reservations WHERE reserved_by_session_or_user = p_session_or_user RETURNING lock_id)
                    SELECT COUNT(*) INTO v_deleted FROM d;
                ELSE
                    WITH d AS (DELETE FROM public.cart_reservations WHERE product_id = p_product_id AND variant_key = COALESCE(p_variant_key, '') AND reserved_by_session_or_user = p_session_or_user RETURNING lock_id)
                    SELECT COUNT(*) INTO v_deleted FROM d;
                END IF;
                RETURN jsonb_build_object('ok', true, 'deleted', v_deleted);
            END;
            $$;

            CREATE OR REPLACE FUNCTION public.transfer_guest_cart_locks_to_user(p_guest_session_id TEXT, p_customer_id TEXT)
            RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER AS $$
            DECLARE v_row RECORD; v_transferred INT := 0;
            BEGIN
                IF COALESCE(TRIM(p_guest_session_id), '') = '' OR COALESCE(TRIM(p_customer_id), '') = '' THEN
                    RETURN jsonb_build_object('ok', false, 'transferred', 0);
                END IF;
                DELETE FROM public.cart_reservations WHERE reservation_expires_at <= NOW();
                FOR v_row IN SELECT * FROM public.cart_reservations WHERE reserved_by_session_or_user = p_guest_session_id FOR UPDATE LOOP
                    UPDATE public.cart_reservations
                    SET quantity = GREATEST(quantity, v_row.quantity), reservation_expires_at = GREATEST(reservation_expires_at, v_row.reservation_expires_at), updated_at = NOW()
                    WHERE product_id = v_row.product_id AND variant_key = v_row.variant_key AND reserved_by_session_or_user = p_customer_id;
                    IF FOUND THEN DELETE FROM public.cart_reservations WHERE lock_id = v_row.lock_id;
                    ELSE UPDATE public.cart_reservations SET reserved_by_session_or_user = p_customer_id, updated_at = NOW() WHERE lock_id = v_row.lock_id;
                    END IF;
                    v_transferred := v_transferred + 1;
                END LOOP;
                RETURN jsonb_build_object('ok', true, 'transferred', v_transferred);
            END;
            $$;

            GRANT EXECUTE ON FUNCTION public.release_expired_cart_locks() TO anon, authenticated, service_role;
            GRANT EXECUTE ON FUNCTION public.reserve_cart_item_atomic(TEXT, TEXT, INT, TEXT, INT) TO anon, authenticated, service_role;
            GRANT EXECUTE ON FUNCTION public.release_cart_reservation(TEXT, TEXT, TEXT) TO anon, authenticated, service_role;
            GRANT EXECUTE ON FUNCTION public.transfer_guest_cart_locks_to_user(TEXT, TEXT) TO anon, authenticated, service_role;

            -- PICKUP STATIONS & NIGERIAN HUBS (RIVERS, LAGOS, ABUJA)
            CREATE TABLE IF NOT EXISTS public.pickup_stations (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                state TEXT NOT NULL,
                city TEXT DEFAULT '',
                address TEXT DEFAULT '',
                phone TEXT DEFAULT '',
                opening_hours TEXT DEFAULT 'Mon-Sat 8:00 AM - 6:00 PM',
                station_fee_naira DOUBLE PRECISION DEFAULT 1500,
                partner_id TEXT DEFAULT '',
                zone_tier TEXT DEFAULT 'Zone A: Core/Same Area',
                working_days_hours TEXT DEFAULT 'Mon-Sat: 8:00 AM - 6:00 PM',
                public_holiday_status TEXT DEFAULT 'Open 10:00 AM - 3:00 PM on Public Holidays',
                is_active BOOLEAN DEFAULT TRUE
            );
            ALTER TABLE public.pickup_stations ADD COLUMN IF NOT EXISTS zone_tier TEXT DEFAULT 'Zone A: Core/Same Area';
            ALTER TABLE public.pickup_stations ADD COLUMN IF NOT EXISTS working_days_hours TEXT DEFAULT 'Mon-Sat: 8:00 AM - 6:00 PM';
            ALTER TABLE public.pickup_stations ADD COLUMN IF NOT EXISTS public_holiday_status TEXT DEFAULT 'Open 10:00 AM - 3:00 PM on Public Holidays';

            GRANT SELECT ON TABLE public.pickup_stations TO anon, authenticated;
            ALTER TABLE public.pickup_stations ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS "Pickup Stations Public Read" ON public.pickup_stations;
            CREATE POLICY "Pickup Stations Public Read" ON public.pickup_stations FOR SELECT TO anon, authenticated USING (TRUE);

            INSERT INTO public.pickup_stations(
                id, name, state, city, address, phone, opening_hours, station_fee_naira,
                zone_tier, working_days_hours, public_holiday_status, is_active
            ) VALUES
                ('stn_rivers_rukpokwu', 'Rukpokwu / Eliozu Hub', 'Rivers', 'Port Harcourt', 'Plot 14 Airport Road, Rukpokwu / Eliozu Junction, Port Harcourt, Rivers State', '+2348091002201', 'Mon-Sat: 8:00 AM - 6:00 PM', 1500, 'Zone B: Neighboring Metropolis', 'Mon-Sat: 8:00 AM - 6:00 PM', 'Open 10:00 AM - 3:00 PM on Public Holidays (Closed Christmas & New Year Day)', TRUE),
                ('stn_rivers_gra2', 'GRA Phase 2 Hub', 'Rivers', 'Port Harcourt', 'No. 22 Sani Abacha Road, New GRA Phase 2, Port Harcourt, Rivers State', '+2348091002202', 'Mon-Sat: 8:00 AM - 7:00 PM', 1500, 'Zone A: Core/Same Area', 'Mon-Sat: 8:00 AM - 7:00 PM', 'Open 10:00 AM - 4:00 PM on Public Holidays', TRUE),
                ('stn_lagos_ikeja', 'Ikeja Computer Village Hub', 'Lagos', 'Lagos', '18 Kodesoh Street, Ikeja Underbridge, Ikeja, Lagos State', '+2348091001101', 'Mon-Sat: 8:00 AM - 7:00 PM', 1500, 'Zone A: Core/Same Area', 'Mon-Sat: 8:00 AM - 7:00 PM', 'Open 10:00 AM - 4:00 PM on Public Holidays', TRUE),
                ('stn_lagos_lekki', 'Lekki Phase 1 Hub', 'Lagos', 'Lagos', 'Suite 4 Admiralty Way, Lekki Phase 1, Lagos State', '+2348091001102', 'Mon-Sat: 8:30 AM - 6:30 PM', 1500, 'Zone B: Neighboring Metropolis', 'Mon-Sat: 8:30 AM - 6:30 PM', 'Open 11:00 AM - 3:00 PM on Public Holidays', TRUE),
                ('stn_abuja_wuse2', 'Wuse II Aminu Kano Hub', 'FCT (Abuja)', 'Abuja', 'Plot 412 Aminu Kano Crescent, Wuse II, Abuja FCT', '+2348091003301', 'Mon-Sat: 8:00 AM - 6:00 PM', 1500, 'Zone A: Core/Same Area', 'Mon-Sat: 8:00 AM - 6:00 PM', 'Open 10:00 AM - 3:00 PM on Public Holidays', TRUE),
                ('stn_abuja_garki', 'Garki Area 11 Hub', 'FCT (Abuja)', 'Abuja', 'Suite 12 Gimbiya Street, Area 11, Garki, Abuja FCT', '+2348091003302', 'Mon-Sat: 8:30 AM - 6:00 PM', 1500, 'Zone B: Neighboring Metropolis', 'Mon-Sat: 8:30 AM - 6:00 PM', 'Closed on Federal Public Holidays', TRUE)
            ON CONFLICT (id) DO UPDATE SET
                name = EXCLUDED.name, state = EXCLUDED.state, city = EXCLUDED.city, address = EXCLUDED.address,
                zone_tier = EXCLUDED.zone_tier, working_days_hours = EXCLUDED.working_days_hours,
                public_holiday_status = EXCLUDED.public_holiday_status, is_active = TRUE;

            -- ACCOUNT DELETION ESCROW SAFETY GUARD RPC
            CREATE OR REPLACE FUNCTION public.request_customer_account_deletion(p_customer_id TEXT)
            RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER AS $$
            DECLARE
                v_blocking_escrow INT := 0;
                v_blocking_dispute INT := 0;
                v_blocking_orders INT := 0;
                v_blocking_batches INT := 0;
            BEGIN
                SELECT COUNT(*) INTO v_blocking_escrow FROM public.escrow_transactions
                WHERE customer_id = p_customer_id
                  AND escrow_status IN ('in_escrow_awaiting_delivery', 'in_escrow_1hr_inspection', 'disputed_hold', 'HELD', 'INSPECTION_ACTIVE', 'FROZEN_DISPUTE');

                SELECT COUNT(*) INTO v_blocking_dispute FROM public.disputes
                WHERE customer_id = p_customer_id AND refund_status IN ('OPEN_FROZEN', 'UNDER_REVIEW');

                SELECT COUNT(*) INTO v_blocking_orders FROM public.orders
                WHERE customer_id = p_customer_id
                  AND (
                      UPPER(COALESCE(status, '')) IN ('OUT_FOR_DELIVERY', 'PENDING_VERIFICATION', 'PENDING', 'CONFIRMED')
                      OR LOWER(COALESCE(cashless_state, '')) IN ('unpaid', 'in_escrow_awaiting_delivery', 'in_escrow_1hr_inspection', 'disputed_hold')
                      OR UPPER(COALESCE(escrow_status, '')) IN ('HELD', 'DELIVERY_CONFIRMED', 'DISPUTED')
                  );

                SELECT COUNT(*) INTO v_blocking_batches FROM public.shipment_batches sb
                JOIN public.orders o ON o.order_id = sb.order_id
                WHERE o.customer_id = p_customer_id
                  AND sb.handover_verified_at IS NULL
                  AND UPPER(COALESCE(sb.batch_status, '')) NOT IN ('CANCELLED', 'REFUNDED', 'HANDED_OVER');

                IF v_blocking_escrow > 0 OR v_blocking_dispute > 0 OR v_blocking_orders > 0 OR v_blocking_batches > 0 THEN
                    RETURN jsonb_build_object(
                        'allowed', false,
                        'blocking_escrow_count', v_blocking_escrow,
                        'blocking_dispute_count', v_blocking_dispute,
                        'blocking_orders_count', v_blocking_orders,
                        'blocking_batches_count', v_blocking_batches,
                        'message', 'Account deletion blocked: you have active orders in transit, awaiting payment, or locked in Paystack Escrow.'
                    );
                END IF;

                UPDATE public.profiles
                SET account_deletion_status = 'DELETED', deletion_requested_at = COALESCE(deletion_requested_at, NOW()), deleted_at = NOW(), updated_at = NOW()
                WHERE id = p_customer_id OR auth_user_id::TEXT = p_customer_id;

                DELETE FROM public.cart_reservations WHERE reserved_by_session_or_user = p_customer_id;
                DELETE FROM public.saved_payment_cards WHERE customer_id = p_customer_id;
                DELETE FROM public.customers WHERE id = p_customer_id;

                RETURN jsonb_build_object('allowed', true, 'message', 'Account and saved personal data deleted.');
            END;
            $$;
            GRANT EXECUTE ON FUNCTION public.request_customer_account_deletion(TEXT) TO anon, authenticated, service_role;

            DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.cart_reservations; EXCEPTION WHEN OTHERS THEN NULL; END $$;
            DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.escrow_transactions; EXCEPTION WHEN OTHERS THEN NULL; END $$;
            DO $$ BEGIN ALTER PUBLICATION supabase_realtime ADD TABLE public.shipment_batches; EXCEPTION WHEN OTHERS THEN NULL; END $$;

            DO $$
            DECLARE v_existing_cart_job BIGINT;
            BEGIN
                SELECT jobid INTO v_existing_cart_job FROM cron.job WHERE jobname = 'release_expired_cart_locks_1min' LIMIT 1;
                IF v_existing_cart_job IS NULL THEN
                    PERFORM cron.schedule('release_expired_cart_locks_1min', '* * * * *', 'SELECT public.release_expired_cart_locks();');
                END IF;
            EXCEPTION WHEN OTHERS THEN NULL;
            END $$;

            -- 7. FORCE POSTGREST SCHEMA CACHE RELOAD
            NOTIFY pgrst, 'reload schema';
        """.trimIndent()
    }

    suspend fun reportSecurityTelemetryToCloud(
        eventType: String,
        severity: String,
        details: String,
        appVersion: String,
        signingSha256: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val payload = JSONObject().apply {
                put("id", "SEC-${System.currentTimeMillis()}-${java.util.UUID.randomUUID().toString().take(6)}")
                put("device_model", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".take(80))
                put("app_version", appVersion.take(32))
                put("event_type", eventType.take(64))
                put("severity", severity.take(24))
                put("details", details.take(400))
                put("signing_sha256", signingSha256.take(64))
            }
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/app_security_telemetry")
                .addSupabaseAuthHeaders()
                .header("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val bodyStr = response.body?.string().orEmpty()
                    return@withContext Result.failure(
                        Exception(formatSyncHttpError(response.code, bodyStr, response.message))
                    )
                }
            }
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchProductsFromCloud(): Result<List<Product>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val productsList = mutableListOf<Product>()
            val pageSize = 500
            var offset = 0

            while (true) {
                val url = "$baseUrl/rest/v1/products?select=*&order=id.asc&limit=$pageSize&offset=$offset"
                val request = Request.Builder()
                    .url(url)
                    .addSupabaseAuthHeaders()
                    .get()
                    .build()

                var pageCount = 0
                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string() ?: ""
                    if (!response.isSuccessful) {
                        Log.e("SupabaseSyncService", "Fetch products failed HTTP ${response.code}: $bodyStr")
                        return@withContext Result.failure(
                            Exception(formatSyncHttpError(response.code, bodyStr, response.message))
                        )
                    }
                    val jsonArray = JSONArray(bodyStr.ifBlank { "[]" })
                    pageCount = jsonArray.length()
                    for (i in 0 until jsonArray.length()) {
                        try {
                            val obj = jsonArray.getJSONObject(i)
                            val id = obj.optCleanString("id")
                            val title = obj.optCleanString("title")
                            if (id.isBlank() || title.isBlank()) continue

                            val category = obj.optCleanString("category", "Clothes").ifBlank { "Clothes" }
                            val brand = obj.optCleanString("brand", "Shoppapp").ifBlank { "Shoppapp" }
                            val availableBrandsStr = obj.optCleanString("available_brands")
                            val availableSizesStr = obj.optCleanString("available_sizes")
                            val availableColorsStr = obj.optCleanString("available_colors")
                            val rawBasePrice = obj.optDouble("base_price", 0.0)
                            val basePrice = if (rawBasePrice.isNaN()) 0.0 else rawBasePrice
                            val rawCostPrice = if (obj.isNull("cost_price")) Double.NaN else obj.optDouble("cost_price", Double.NaN)
                            val costPrice = if (rawCostPrice.isNaN() || rawCostPrice < 0.0) (basePrice * 0.70) else rawCostPrice
                            val discountPercent = obj.optInt("discount_percent", 0).coerceIn(0, 95)
                            val stockQty = obj.optInt("stock_quantity", 0)
                            val expiryMonths = if (obj.isNull("expiry_months_remaining")) 6 else obj.optInt("expiry_months_remaining", 6)
                            val imageUrl = obj.optCleanString("image_url")
                            val model3dType = obj.optCleanString("model_3d_type", "SNEAKER").ifBlank { "SNEAKER" }
                            val description = obj.optCleanString("description")
                            val sku = obj.optCleanString("sku").ifBlank { "SKU-${id.take(6).uppercase()}" }
                            val parsedCreatedAt = if (!id.startsWith("prod-")) parseCreatedAtMillis(obj) else 0L
                            val partnerId = obj.optCleanString("partner_id")
                            val partnerName = obj.optCleanString("partner_name")
                            val rawCommPct = if (obj.isNull("partner_commission_percent")) 0.0 else obj.optDouble("partner_commission_percent", 0.0)
                            val partnerCommissionPercent = if (rawCommPct.isNaN()) 0.0 else rawCommPct
                            val partnerBatchId = obj.optCleanString("partner_batch_id")
                            val isCatalogLocked = if (obj.isNull("is_catalog_locked")) false else obj.optBoolean("is_catalog_locked", false)
                            val variantPricesJson = obj.optCleanString("variant_prices_json")

                            val parsedBrands = availableBrandsStr.split(",")
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                                .ifEmpty { listOf(brand) }
                            val parsedSizes = availableSizesStr.split(",")
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                                .ifEmpty { listOf("Standard") }
                            val parsedColors = availableColorsStr.split(";").mapNotNull { entry ->
                                val parts = entry.split("|")
                                if (parts.size >= 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                                    com.example.data.model.ProductColor(parts[0].trim(), parts[1].trim())
                                } else null
                            }.ifEmpty {
                                listOf(
                                    com.example.data.model.ProductColor("Midnight Black", "#111827"),
                                    com.example.data.model.ProductColor("Cyber Cyan", "#06B6D4")
                                )
                            }

                            val parsedIdTag = Regex("""\[PartnerID:([^|\]]*)\|([^\]]+)]""").find(description)
                            val partnerIdentifierIcon = obj.optCleanString("partner_identifier_icon")
                                .ifBlank { parsedIdTag?.groupValues?.getOrNull(1)?.trim().orEmpty() }
                            val partnerIdentifierLabel = obj.optCleanString("partner_identifier_label")
                                .ifBlank { parsedIdTag?.groupValues?.getOrNull(2)?.trim().orEmpty() }

                            productsList.add(
                                Product(
                                    id = id,
                                    title = title,
                                    category = category,
                                    brand = brand,
                                    availableBrands = parsedBrands,
                                    availableSizes = parsedSizes,
                                    availableColors = parsedColors,
                                    basePrice = basePrice,
                                    costPrice = costPrice,
                                    discountPercent = discountPercent,
                                    stockQuantity = stockQty,
                                    imageUrl = imageUrl,
                                    model3dType = model3dType,
                                    description = description,
                                    sku = sku,
                                    expiryMonthsRemaining = expiryMonths,
                                    createdAt = parsedCreatedAt,
                                    partnerId = partnerId,
                                    partnerName = partnerName,
                                    partnerCommissionPercent = partnerCommissionPercent,
                                    partnerBatchId = partnerBatchId,
                                    isCatalogLocked = isCatalogLocked,
                                    variantPrices = com.example.data.model.ProductVariantPrice.decodeListFromJson(variantPricesJson),
                                    partnerIdentifierLabel = partnerIdentifierLabel,
                                    partnerIdentifierIcon = partnerIdentifierIcon
                                )
                            )
                        } catch (rowEx: Exception) {
                            Log.w("SupabaseSyncService", "Skipping malformed product row at index $i: ${rowEx.message}")
                        }
                    }
                }
                if (pageCount < pageSize) break
                offset += pageCount
            }
            Result.success(productsList.distinctBy { it.id })
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Fetch products exception", e)
            Result.failure(e)
        }
    }

    suspend fun fetchCustomersFromCloud(): Result<List<Customer>> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) {
            return@withContext Result.failure(Exception("Supabase not configured"))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val list = mutableListOf<Customer>()
            val pageSize = 500
            var offset = 0
            var useOrder = true

            while (offset < 100_000) {
                val orderParam = if (useOrder) "&order=created_at.desc.nullslast" else ""
                val request = Request.Builder()
                    .url("$baseUrl/rest/v1/customers?select=*$orderParam&limit=$pageSize&offset=$offset")
                    .addSupabaseAuthHeaders()
                    .get()
                    .build()

                var pageCount = 0
                var shouldRetryWithoutOrder = false
                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string() ?: ""
                    if (response.isSuccessful) {
                        val jsonArray = JSONArray(bodyStr.ifBlank { "[]" })
                        pageCount = jsonArray.length()
                        for (i in 0 until pageCount) {
                            val obj = jsonArray.getJSONObject(i)
                            val id = obj.optCleanString("id")
                            val fullName = obj.optCleanString("full_name", "Customer")
                            val email = obj.optCleanString("email")
                            val phone = obj.optCleanString("phone_number")
                            val address = obj.optCleanString("delivery_address")
                            val createdAt = parseCreatedAtMillis(obj)
                            val isAdmin = obj.optBoolean("is_admin", false)
                            val signUpCred = obj.optCleanString("signup_credential")
                            val wishlistStr = obj.optCleanString("wishlist_product_ids")
                            val wishlist = if (wishlistStr.isBlank()) emptyList() else wishlistStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }

                            if (id.isNotBlank()) {
                                list.add(
                                    Customer(
                                        id = id,
                                        fullName = fullName.ifBlank { "Valued Customer" },
                                        email = email,
                                        phoneNumber = phone,
                                        deliveryAddress = address,
                                        createdAt = createdAt,
                                        isAdmin = isAdmin,
                                        wishlistProductIds = wishlist,
                                        signUpPassword = signUpCred,
                                        state = obj.optCleanString("state"),
                                        pickupStationId = obj.optCleanString("pickup_station_id"),
                                        deliveryZoneTier = obj.optCleanString("delivery_zone_tier"),
                                        deliveryConditionId = obj.optCleanString("delivery_condition_id").ifBlank { "cond_pickup" },
                                        streetAddress = obj.optCleanString("street_address")
                                    )
                                )
                            }
                        }
                    } else if (useOrder && response.code == 400 && (bodyStr.contains("created_at") || bodyStr.contains("42703") || bodyStr.contains("PGRST"))) {
                        useOrder = false
                        shouldRetryWithoutOrder = true
                    } else {
                        Log.e("SupabaseSyncService", "Fetch customers failed HTTP ${response.code}: $bodyStr")
                        return@withContext Result.failure(Exception("Supabase Fetch Customers HTTP ${response.code}: ${bodyStr.take(150)}"))
                    }
                }
                if (shouldRetryWithoutOrder) continue
                if (pageCount < pageSize) break
                offset += pageCount
            }
            Result.success(list.sortedByDescending { it.createdAt })
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Fetch customers exception", e)
            Result.failure(e)
        }
    }

    private fun parseOrderStatusFlexible(rawStatus: String): com.example.data.model.OrderStatus {
        val normalized = rawStatus.trim()
            .uppercase(java.util.Locale.US)
            .replace('-', '_')
            .replace(' ', '_')
        return when (normalized) {
            "PENDING_VERIFICATION", "PENDING", "AWAITING_CONFIRMATION" -> com.example.data.model.OrderStatus.PENDING_VERIFICATION
            "CONFIRMED", "PROCESSING", "PAID" -> com.example.data.model.OrderStatus.CONFIRMED
            "VERIFIED" -> com.example.data.model.OrderStatus.VERIFIED
            "OUT_FOR_DELIVERY", "DISPATCHED", "IN_TRANSIT", "SHIPPED" -> com.example.data.model.OrderStatus.OUT_FOR_DELIVERY
            "DELIVERED", "COMPLETED" -> com.example.data.model.OrderStatus.DELIVERED
            "CANCELLED", "CANCELED", "REVERSED" -> com.example.data.model.OrderStatus.CANCELLED
            else -> try {
                com.example.data.model.OrderStatus.valueOf(normalized)
            } catch (_: Exception) {
                com.example.data.model.OrderStatus.PENDING_VERIFICATION
            }
        }
    }

    internal fun parseOrderJson(obj: JSONObject): Order? {
        val orderId = obj.optCleanString("order_id")
        if (orderId.isBlank()) return null

        val customerId = obj.optCleanString("customer_id")
        val customerName = obj.optCleanString("customer_name")
        val customerEmail = obj.optCleanString("customer_email")
        val customerPhone = obj.optCleanString("customer_phone")
        val deliveryAddress = obj.optCleanString("delivery_address")
        val itemsSummary = obj.optCleanString("items_summary")
        val totalAmount = obj.optDouble("total_amount", 0.0).let { if (it.isNaN()) 0.0 else it }
        val profit = obj.optDouble("profit", totalAmount * 0.15).let { if (it.isNaN()) totalAmount * 0.15 else it }
        val paymentMethodStr = obj.optCleanString("payment_method", "OPAY")
        val paymentAccount = obj.optCleanString("payment_account")
        val paymentReference = obj.optCleanString("payment_reference")
        val senderName = obj.optCleanString("sender_name")
        val statusStr = obj.optCleanString("status", "PENDING_VERIFICATION")
        val createdAt = parseCreatedAtMillis(obj)
        val rawNote = obj.optCleanString("verification_note")
        val directReceiptUrl = obj.optCleanString("receipt_image_url")
        val extractedNoteUrl = Regex("\\[Receipt:\\s*(https?://[^\\]\\s]+)\\]").find(rawNote)?.groupValues?.getOrNull(1) ?: ""
        val receiptUrl = directReceiptUrl.ifBlank { extractedNoteUrl }
        val dispatchWhatsapp = obj.optCleanString("dispatch_rider_whatsapp")
        val statusUpdatesRaw = obj.optCleanString("status_updates_json")
        val updates = statusUpdatesRaw.split(";").mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size >= 3) {
                com.example.data.model.StatusUpdate(
                    status = parseOrderStatusFlexible(parts[0]),
                    timestamp = parts[1].toLongOrNull() ?: createdAt,
                    note = parts.drop(2).joinToString("|")
                )
            } else null
        }

        val pMethod = try {
            com.example.data.model.PaymentMethod.valueOf(paymentMethodStr.trim().uppercase(java.util.Locale.US))
        } catch (_: Exception) {
            com.example.data.model.PaymentMethod.OPAY
        }
        val cloudPaymentStatus = obj.optCleanString("payment_status").lowercase(java.util.Locale.US)
        val parsedStatus = parseOrderStatusFlexible(statusStr)
        val oStatus = if (cloudPaymentStatus == "paid" && parsedStatus == com.example.data.model.OrderStatus.PENDING_VERIFICATION) {
            com.example.data.model.OrderStatus.CONFIRMED
        } else {
            parsedStatus
        }
        val isCloudPaidOrConfirmed = oStatus == com.example.data.model.OrderStatus.CONFIRMED ||
            oStatus == com.example.data.model.OrderStatus.VERIFIED ||
            oStatus == com.example.data.model.OrderStatus.OUT_FOR_DELIVERY ||
            oStatus == com.example.data.model.OrderStatus.DELIVERED ||
            cloudPaymentStatus == "paid"
        val creditStatus = when {
            isCloudPaidOrConfirmed -> com.example.data.model.CreditVerificationStatus.CONFIRMED_CREDITED
            cloudPaymentStatus == "failed" ||
                rawNote.contains("attempt failed", ignoreCase = true) ||
                rawNote.contains("PAYMENT FAILED", ignoreCase = true) ->
                com.example.data.model.CreditVerificationStatus.PAYMENT_FAILED_UNCREDITED
            rawNote.contains("Network Delay", ignoreCase = true) ||
                rawNote.contains("pending", ignoreCase = true) && cloudPaymentStatus == "pending" &&
                rawNote.contains("Paystack", ignoreCase = true) ->
                com.example.data.model.CreditVerificationStatus.NETWORK_DELAYED_PENDING
            else -> com.example.data.model.CreditVerificationStatus.PENDING_CREDIT
        }
        val partnerId = obj.optCleanString("partner_id")
        val partnerName = obj.optCleanString("partner_name")
        val partnerCommAmt = if (obj.isNull("partner_commission_amount")) 0.0 else obj.optDouble("partner_commission_amount", 0.0)
        val partnerNetPayout = if (obj.isNull("partner_net_payout")) 0.0 else obj.optDouble("partner_net_payout", 0.0)
        val rawCashlessState = obj.optCleanString("cashless_state")
        val parsedEscrowStatus = com.example.data.model.EscrowStatus.entries.firstOrNull {
            it.name.equals(obj.optCleanString("escrow_status"), ignoreCase = true)
        } ?: com.example.data.model.EscrowStatus.NONE
        val parsedCashlessState = if (rawCashlessState.isNotBlank()) {
            com.example.data.model.CashlessEscrowState.fromDb(rawCashlessState)
        } else {
            when (parsedEscrowStatus) {
                com.example.data.model.EscrowStatus.RELEASED -> com.example.data.model.CashlessEscrowState.RELEASED
                com.example.data.model.EscrowStatus.REFUNDED -> com.example.data.model.CashlessEscrowState.REFUNDED
                com.example.data.model.EscrowStatus.DISPUTED -> com.example.data.model.CashlessEscrowState.DISPUTED_HOLD
                com.example.data.model.EscrowStatus.DELIVERY_CONFIRMED -> com.example.data.model.CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
                com.example.data.model.EscrowStatus.HELD -> if (oStatus == com.example.data.model.OrderStatus.DELIVERED) {
                    com.example.data.model.CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
                } else {
                    com.example.data.model.CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY
                }
                com.example.data.model.EscrowStatus.NONE -> com.example.data.model.CashlessEscrowState.UNPAID
            }
        }
        val rawCashlessMode = obj.optCleanString("cashless_payment_mode")
        val parsedCashlessMode = if (rawCashlessMode.isNotBlank()) {
            com.example.data.model.CashlessPaymentMode.fromDbOrName(rawCashlessMode)
        } else {
            when (pMethod) {
                com.example.data.model.PaymentMethod.SAVED_CARD ->
                    com.example.data.model.CashlessPaymentMode.SAVED_CARD
                com.example.data.model.PaymentMethod.WALLET ->
                    com.example.data.model.CashlessPaymentMode.WALLET
                com.example.data.model.PaymentMethod.CASH_ON_DELIVERY ->
                    com.example.data.model.CashlessPaymentMode.PAY_ON_ARRIVAL_ONE_TIME_ACCOUNT
                else -> com.example.data.model.CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT
            }
        }
        val parsedEscrowAmt = if (obj.isNull("escrow_amount")) 0.0 else obj.optDouble("escrow_amount", 0.0)
        val parsedEscrowReleaseAt = obj.optLong("escrow_release_at", 0L)
        val parsedDeliveredAtMs = obj.optLong("delivered_at_ms", 0L)
        val parsedEscrowExpiresAtMs = obj.optLong("escrow_expires_at_ms", 0L)
        val parsedVirtAcctNum = obj.optCleanString("virtual_account_number")
        val parsedVirtBankName = obj.optCleanString("virtual_bank_name")
        val parsedVirtAcctName = obj.optCleanString("virtual_account_name")
        val parsedOtpHash = obj.optCleanString("delivery_otp_hash")
        val parsedPartnerSplits = com.example.data.model.PartnerOrderSplit.listFromJsonString(
            obj.optCleanString("partner_splits_json")
        )

        return Order(
            orderId = orderId,
            customerId = customerId,
            customerName = customerName,
            customerEmail = customerEmail,
            customerPhone = customerPhone,
            deliveryAddress = deliveryAddress,
            itemsSummary = itemsSummary,
            totalAmount = totalAmount,
            profit = profit,
            paymentMethod = pMethod,
            paymentAccount = paymentAccount,
            paymentReference = paymentReference,
            senderName = senderName,
            status = oStatus,
            createdAt = createdAt,
            verificationNote = rawNote,
            receiptImageUrl = receiptUrl,
            statusUpdates = updates,
            dispatchRiderWhatsapp = dispatchWhatsapp,
            partnerId = partnerId,
            partnerName = partnerName,
            partnerCommissionAmount = if (partnerCommAmt.isNaN()) 0.0 else partnerCommAmt,
            partnerNetPayout = if (partnerNetPayout.isNaN()) 0.0 else partnerNetPayout,
            isCreditAlertConfirmed = isCloudPaidOrConfirmed,
            creditVerificationStatus = creditStatus,
            escrowStatus = parsedEscrowStatus,
            escrowAmount = if (parsedEscrowAmt.isNaN()) 0.0 else parsedEscrowAmt,
            escrowReleaseAt = parsedEscrowReleaseAt,
            cashlessState = parsedCashlessState,
            cashlessPaymentMode = parsedCashlessMode,
            virtualAccountNumber = parsedVirtAcctNum,
            virtualBankName = parsedVirtBankName,
            virtualAccountName = parsedVirtAcctName,
            deliveryOtpHash = parsedOtpHash,
            deliveredAtMs = parsedDeliveredAtMs,
            escrowExpiresAtMs = parsedEscrowExpiresAtMs,
            partnerSplits = parsedPartnerSplits
        )
    }

    private fun sanitizePostgrestFilterToken(raw: String): String {
        return raw.trim().replace(Regex("[(),*\"'\\\\]"), "")
    }

    private fun executeOrdersSelectQuery(filterQueryParams: String, limit: Int): Result<List<Order>> {
        val baseUrl = cleanUrl(config.url)
        var useOrder = true
        while (true) {
            val orderParam = if (useOrder) "&order=created_at.desc.nullslast" else ""
            val separator = if (filterQueryParams.isNotBlank()) "&$filterQueryParams" else ""
            val url = "$baseUrl/rest/v1/orders?select=*$separator$orderParam&limit=$limit"
            val request = Request.Builder()
                .url(url)
                .addSupabaseAuthHeaders()
                .get()
                .build()
            var retryWithoutOrder = false
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val jsonArray = JSONArray(bodyStr.ifBlank { "[]" })
                    val parsed = mutableListOf<Order>()
                    for (i in 0 until jsonArray.length()) {
                        parseOrderJson(jsonArray.getJSONObject(i))?.let { parsed.add(it) }
                    }
                    return Result.success(parsed.sortedByDescending { it.createdAt })
                } else if (useOrder && response.code == 400 && (bodyStr.contains("created_at") || bodyStr.contains("42703") || bodyStr.contains("PGRST"))) {
                    useOrder = false
                    retryWithoutOrder = true
                } else {
                    Log.e("SupabaseSyncService", "Orders tracking query failed HTTP ${response.code}: $bodyStr")
                    return Result.failure(Exception("Supabase Orders Query HTTP ${response.code}: ${bodyStr.take(150)}"))
                }
            }
            if (!retryWithoutOrder) break
        }
        return Result.success(emptyList())
    }

    suspend fun trackOrdersFromCloud(query: String, limit: Int = 25): Result<List<Order>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val cleanToken = sanitizePostgrestFilterToken(query)
            if (cleanToken.isBlank()) {
                return@withContext executeOrdersSelectQuery("", limit)
            }
            val encToken = java.net.URLEncoder.encode(cleanToken, "UTF-8")
            val digitsOnly = cleanToken.filter { it.isDigit() }
            val clauses = mutableListOf(
                "order_id.ilike.*$encToken*",
                "payment_reference.ilike.*$encToken*",
                "customer_phone.ilike.*$encToken*",
                "customer_email.ilike.*$encToken*",
                "customer_name.ilike.*$encToken*"
            )
            if (digitsOnly.length >= 7) {
                val tail = digitsOnly.takeLast(10)
                if (tail != cleanToken) {
                    clauses.add("customer_phone.ilike.*$tail*")
                }
            }
            val filter = "or=(${clauses.joinToString(",")})"
            executeOrdersSelectQuery(filter, limit)
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Track orders exception", e)
            Result.failure(e)
        }
    }

    suspend fun fetchCustomerOrdersFromCloud(
        customerId: String,
        customerPhone: String,
        customerEmail: String = "",
        limit: Int = 100
    ): Result<List<Order>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val clauses = mutableListOf<String>()
            val cleanId = sanitizePostgrestFilterToken(customerId)
            if (cleanId.isNotBlank()) {
                clauses.add("customer_id.eq.${java.net.URLEncoder.encode(cleanId, "UTF-8")}")
            }
            val digits = customerPhone.filter { it.isDigit() }
            if (digits.length >= 7) {
                val tail = digits.takeLast(10)
                clauses.add("customer_phone.ilike.*$tail*")
            } else {
                val cleanPhone = sanitizePostgrestFilterToken(customerPhone)
                if (cleanPhone.isNotBlank()) {
                    clauses.add("customer_phone.ilike.*${java.net.URLEncoder.encode(cleanPhone, "UTF-8")}*")
                }
            }
            val cleanEmail = sanitizePostgrestFilterToken(customerEmail)
            if (cleanEmail.isNotBlank() &&
                !cleanEmail.endsWith("@247shopping.local", ignoreCase = true) &&
                !cleanEmail.endsWith("@ozich.local", ignoreCase = true) &&
                !cleanEmail.endsWith("@odiya.local", ignoreCase = true) &&
                cleanEmail != "customer.guest@odiya.store"
            ) {
                clauses.add("customer_email.ilike.${java.net.URLEncoder.encode(cleanEmail, "UTF-8")}")
            }
            if (clauses.isEmpty()) {
                return@withContext Result.success(emptyList())
            }
            val filter = "or=(${clauses.joinToString(",")})"
            executeOrdersSelectQuery(filter, limit)
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Fetch customer orders exception", e)
            Result.failure(e)
        }
    }

    suspend fun fetchSingleOrderStatusFromCloud(orderId: String): Result<Order?> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val cleanId = sanitizePostgrestFilterToken(orderId)
            if (cleanId.isBlank()) return@withContext Result.success(null)
            val encId = java.net.URLEncoder.encode(cleanId, "UTF-8")
            val res = executeOrdersSelectQuery("order_id=eq.$encId", limit = 1)
            res.map { it.firstOrNull() }
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Fetch single order status exception", e)
            Result.failure(e)
        }
    }

    suspend fun fetchOrdersFromCloud(): Result<List<Order>> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) {
            return@withContext Result.failure(Exception("Supabase not configured"))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val ordersList = mutableListOf<Order>()
            val pageSize = 500
            var offset = 0
            var useOrder = true

            while (offset < 100_000) {
                val orderParam = if (useOrder) "&order=created_at.desc.nullslast" else ""
                val url = "$baseUrl/rest/v1/orders?select=*$orderParam&limit=$pageSize&offset=$offset"
                val request = Request.Builder()
                    .url(url)
                    .addSupabaseAuthHeaders()
                    .get()
                    .build()

                var pageCount = 0
                var shouldRetryWithoutOrder = false
                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string() ?: ""
                    if (response.isSuccessful) {
                        val jsonArray = JSONArray(bodyStr.ifBlank { "[]" })
                        pageCount = jsonArray.length()
                        for (i in 0 until pageCount) {
                            parseOrderJson(jsonArray.getJSONObject(i))?.let { ordersList.add(it) }
                        }
                    } else if (useOrder && response.code == 400 && (bodyStr.contains("created_at") || bodyStr.contains("42703") || bodyStr.contains("PGRST"))) {
                        useOrder = false
                        shouldRetryWithoutOrder = true
                    } else {
                        Log.e("SupabaseSyncService", "Fetch orders failed HTTP ${response.code}: $bodyStr")
                        return@withContext Result.failure(Exception("Supabase Fetch Orders HTTP ${response.code}: ${bodyStr.take(150)}"))
                    }
                }
                if (shouldRetryWithoutOrder) continue
                if (pageCount < pageSize) break
                offset += pageCount
            }
            Result.success(ordersList.sortedByDescending { it.createdAt })
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "Fetch orders exception", e)
            Result.failure(e)
        }
    }

    fun cleanUrl(rawUrl: String): String {
        var trimmed = rawUrl
            .replace("\u200B", "")
            .replace("\uFEFF", "")
            .trim()
            .trim('"', '\'', '`')
            .replace("\\s+".toRegex(), "")
            .trimEnd('/')

        if (trimmed.isBlank()) return ""

        // 1. Extract Supabase Dashboard URL if pasted directly:
        // e.g. https://supabase.com/dashboard/project/abcdefghij/settings/api -> https://abcdefghij.supabase.co
        val dashboardMatch = Regex("supabase\\.com/dashboard/project/([a-zA-Z0-9-]+)").find(trimmed)
        if (dashboardMatch != null) {
            val ref = dashboardMatch.groupValues[1].lowercase()
            return "https://$ref.supabase.co"
        }

        // 2. Extract embedded *.supabase.co or *.supabase.com host even if preceded/followed by pasted label text
        val supabaseHostMatch = Regex("([a-zA-Z0-9-]+)\\.supabase\\.com?", RegexOption.IGNORE_CASE).find(trimmed)
        if (supabaseHostMatch != null) {
            val ref = supabaseHostMatch.groupValues[1].lowercase()
            if (ref != "www") {
                return "https://$ref.supabase.co"
            }
        }

        // 3. Strip common API path suffixes
        for (suffix in listOf("/rest/v1", "/storage/v1", "/auth/v1", "/realtime/v1")) {
            if (trimmed.endsWith(suffix, ignoreCase = true)) {
                trimmed = trimmed.dropLast(suffix.length).trimEnd('/')
            }
        }

        // 4. Normalize scheme & handle bare project ref (e.g. "http://jcgdxxxx" or "jcgdxxxx" without .supabase.co)
        val withoutScheme = trimmed
            .replaceFirst(Regex("^https?://", RegexOption.IGNORE_CASE), "")
            .trim('/')
        if (!withoutScheme.contains(".") && withoutScheme.matches(Regex("^[a-zA-Z0-9]{12,32}$"))) {
            return "https://${withoutScheme.lowercase()}.supabase.co"
        }

        if (trimmed.startsWith("http://", ignoreCase = true) && trimmed.contains(".supabase.co", ignoreCase = true)) {
            trimmed = "https://" + trimmed.substring(7)
        } else if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed = "https://$trimmed"
        }
        return trimmed.trimEnd('/')
    }

    suspend fun publishAppUpdateManifest(manifest: AppUpdateManifest): Result<String> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val json = JSONObject().apply {
                put("versionCode", manifest.versionCode)
                put("versionName", manifest.versionName)
                put("releaseNotes", manifest.releaseNotes)
                put("updateUrl", manifest.downloadUrl)
                put("publishedAt", System.currentTimeMillis())
            }.toString()
            val bytes = json.toByteArray(Charsets.UTF_8)
            val mediaType = "application/json".toMediaType()
            val objectPath = "system/app_update.json"

            suspend fun uploadToBucket(bucketId: String): Result<String> {
                val url = "$baseUrl/storage/v1/object/$bucketId/$objectPath"
                val request = Request.Builder()
                    .url(url)
                    .addSupabaseAuthHeaders()
                    .header("Content-Type", "application/json")
                    .header("x-upsert", "true")
                    .post(bytes.toRequestBody(mediaType))
                    .build()
                return client.newCall(request).execute().use { response ->
                    val respBody = response.body?.string() ?: ""
                    if (response.isSuccessful || response.code in 200..201) {
                        Result.success("$baseUrl/storage/v1/object/public/$bucketId/$objectPath")
                    } else {
                        Result.failure(Exception("Storage '$bucketId' HTTP ${response.code}: ${respBody.take(120)}"))
                    }
                }
            }

            val primary = uploadToBucket("product-media")
            if (primary.isSuccess) return@withContext primary
            val fallback = uploadToBucket("shop-receipts")
            if (fallback.isSuccess) fallback else primary
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "publishAppUpdateManifest failed", e)
            Result.failure(e)
        }
    }

    suspend fun fetchAppUpdateManifest(customPortalBaseUrl: String = ""): Result<AppUpdateManifest?> = withContext(Dispatchers.IO) {
        val candidates = mutableListOf<Pair<String, Boolean>>()
        if (!isPlaceholderConfig()) {
            val baseUrl = cleanUrl(config.url)
            if (baseUrl.isNotBlank()) {
                val ts = System.currentTimeMillis()
                candidates.add("$baseUrl/storage/v1/object/public/product-media/system/app_update.json?t=$ts" to false)
                candidates.add("$baseUrl/storage/v1/object/public/shop-receipts/system/app_update.json?t=$ts" to false)
                candidates.add("$baseUrl/storage/v1/object/product-media/system/app_update.json?t=$ts" to true)
                candidates.add("$baseUrl/storage/v1/object/shop-receipts/system/app_update.json?t=$ts" to true)
            }
        }
        val cleanPortal = customPortalBaseUrl.trim()
            .substringBefore("?")
            .trimEnd('/')
            .removeSuffix("/index.html")
        if (cleanPortal.startsWith("http", ignoreCase = true) &&
            !cleanPortal.contains("ais-pre-gjs6srxqc2prdx42l343un") &&
            !cleanPortal.contains("ais-dev-gjs6srxqc2prdx42l343un")
        ) {
            candidates.add("$cleanPortal/version.json?t=${System.currentTimeMillis()}" to false)
        }

        for ((candidateUrl, useAuth) in candidates) {
            try {
                val reqBuilder = Request.Builder().url(candidateUrl).get()
                if (useAuth) reqBuilder.addSupabaseAuthHeaders()
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string()?.trim().orEmpty()
                        if (body.startsWith("{")) {
                            val obj = JSONObject(body)
                            val vCode = obj.optInt("versionCode", 1)
                            val vName = obj.optString("versionName", "1.0").trim().ifBlank { "1.0" }
                            val notes = obj.optString("releaseNotes", "").trim()
                            val dlUrl = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(
                                obj.optString("updateUrl", "")
                            )
                            return@withContext Result.success(
                                AppUpdateManifest(
                                    versionCode = vCode,
                                    versionName = vName,
                                    releaseNotes = notes,
                                    downloadUrl = dlUrl
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Try next source
            }
        }

        if (!isPlaceholderConfig()) {
            try {
                val baseUrl = cleanUrl(config.url)
                if (baseUrl.isNotBlank()) {
                    val req = Request.Builder()
                        .url("$baseUrl/rest/v1/store_profile?id=eq.odiya_main&select=latest_app_version_code,latest_app_version_name,update_release_notes,apk_download_url&limit=1")
                        .addSupabaseAuthHeaders()
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val body = resp.body?.string()?.trim().orEmpty()
                        if (resp.isSuccessful && body.startsWith("[")) {
                            val arr = JSONArray(body)
                            if (arr.length() > 0) {
                                val obj = arr.getJSONObject(0)
                                val vCode = obj.optInt("latest_app_version_code", 1).coerceAtLeast(1)
                                val vName = obj.optString("latest_app_version_name", "1.0").trim().ifBlank { "1.0" }
                                val notes = obj.optString("update_release_notes", "").trim()
                                val dlUrl = com.example.util.WebPortalExporter.normalizeApkOrPortalUrl(
                                    obj.optString("apk_download_url", "")
                                )
                                return@withContext Result.success(
                                    AppUpdateManifest(
                                        versionCode = vCode,
                                        versionName = vName,
                                        releaseNotes = notes,
                                        downloadUrl = dlUrl
                                    )
                                )
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        Result.success(null)
    }

    suspend fun syncPreOrdersWithCloud(
        localList: List<PreOrderRequest>,
        preferLocalIds: Set<String> = emptySet()
    ): Result<List<PreOrderRequest>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val ts = System.currentTimeMillis()
            val remoteById = linkedMapOf<String, PreOrderRequest>()
            var tableReadable = false
            var sawStorageNotFoundOrEmpty = false
            var lastNetworkError: Exception? = null
            var lastWriteError: String? = null

            fun parsePreOrderJson(obj: JSONObject, isSnakeCase: Boolean): PreOrderRequest? {
                val id = obj.optString("id", "").trim()
                if (id.isBlank()) return null
                val statusStr = obj.optString("status", PreOrderStatus.PENDING.name)
                val parsedStatus = PreOrderStatus.entries.firstOrNull { it.name == statusStr }
                    ?: PreOrderStatus.PENDING
                val rawBudget = obj.optDouble(if (isSnakeCase) "target_budget" else "targetBudget", 0.0)
                    .takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0
                val rawQuote = obj.optDouble(if (isSnakeCase) "admin_quoted_price" else "adminQuotedPrice", 0.0)
                    .takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0
                val createdKey = if (isSnakeCase) "created_at" else "createdAt"
                val parsedCreated = obj.optLong(createdKey, 0L).takeIf { it > 0L }
                    ?: obj.optString(createdKey, "").toLongOrNull()
                    ?: System.currentTimeMillis()
                val fulfillmentStr = obj.optString(if (isSnakeCase) "fulfillment_source" else "fulfillmentSource", PreOrderFulfillmentSource.ADMIN_DIRECT.name)
                val parsedFulfillment = PreOrderFulfillmentSource.entries.firstOrNull { it.name == fulfillmentStr }
                    ?: PreOrderFulfillmentSource.ADMIN_DIRECT
                val offlinePayStr = obj.optString(if (isSnakeCase) "offline_payment_status" else "offlinePaymentStatus", OfflinePreOrderPaymentStatus.PENDING_OFFLINE.name)
                val parsedOfflinePay = OfflinePreOrderPaymentStatus.entries.firstOrNull { it.name == offlinePayStr }
                    ?: OfflinePreOrderPaymentStatus.PENDING_OFFLINE
                return PreOrderRequest(
                    id = id,
                    customerId = obj.optString(if (isSnakeCase) "customer_id" else "customerId", "guest"),
                    customerName = obj.optString(if (isSnakeCase) "customer_name" else "customerName", "Valued Customer"),
                    customerPhone = obj.optString(if (isSnakeCase) "customer_phone" else "customerPhone", ""),
                    productName = obj.optString(if (isSnakeCase) "product_name" else "productName", ""),
                    brandName = obj.optString(if (isSnakeCase) "brand_name" else "brandName", ""),
                    category = obj.optString("category", "Clothes"),
                    preferredSize = obj.optString(if (isSnakeCase) "preferred_size" else "preferredSize", "Standard"),
                    preferredColor = obj.optString(if (isSnakeCase) "preferred_color" else "preferredColor", "Any"),
                    quantity = obj.optInt("quantity", 1).coerceAtLeast(1),
                    deliveryAddress = obj.optString(if (isSnakeCase) "delivery_address" else "deliveryAddress", ""),
                    targetBudget = rawBudget,
                    description = obj.optString("description", ""),
                    photoUrl = obj.optString(if (isSnakeCase) "photo_url" else "photoUrl", ""),
                    status = parsedStatus,
                    createdAt = parsedCreated,
                    adminResponse = obj.optString(if (isSnakeCase) "admin_response" else "adminResponse", ""),
                    adminQuotedPrice = rawQuote,
                    customerReply = obj.optString(if (isSnakeCase) "customer_reply" else "customerReply", ""),
                    fulfillmentSource = parsedFulfillment,
                    internalSourcedPartnerId = obj.optString(if (isSnakeCase) "internal_sourced_partner_id" else "internalSourcedPartnerId", ""),
                    internalSourcedPartnerName = obj.optString(if (isSnakeCase) "internal_sourced_partner_name" else "internalSourcedPartnerName", ""),
                    offlinePaymentStatus = parsedOfflinePay,
                    paymentChannel = obj.optString(if (isSnakeCase) "payment_channel" else "paymentChannel", "OFFLINE_ONLY").ifBlank { "OFFLINE_ONLY" },
                    adminNotes = obj.optString(if (isSnakeCase) "admin_notes" else "adminNotes", "")
                )
            }

            // 1. PRIMARY: Fetch from Postgres public.pre_orders table
            val tableList = mutableListOf<PreOrderRequest>()
            try {
                val tableReq = Request.Builder()
                    .url("$baseUrl/rest/v1/pre_orders?select=*&order=created_at.desc&limit=500")
                    .addSupabaseAuthHeaders()
                    .get()
                    .build()
                client.newCall(tableReq).execute().use { resp ->
                    val body = resp.body?.string()?.trim().orEmpty()
                    if (resp.isSuccessful && body.startsWith("[")) {
                        tableReadable = true
                        val arr = JSONArray(body)
                        for (i in 0 until arr.length()) {
                            val item = parsePreOrderJson(arr.optJSONObject(i) ?: continue, isSnakeCase = true) ?: continue
                            tableList.add(item)
                            remoteById[item.id] = item
                        }
                    } else if (!resp.isSuccessful) {
                        lastWriteError = formatSyncHttpError(resp.code, body, resp.message)
                    }
                }
            } catch (e: Exception) {
                lastNetworkError = e
            }

            // 2. SECONDARY MIRROR: Also read system/pre_orders.json from Supabase Storage buckets
            val objectPath = "system/pre_orders.json"
            val remoteCandidates = listOf(
                "$baseUrl/storage/v1/object/public/product-media/$objectPath?t=$ts" to false,
                "$baseUrl/storage/v1/object/public/shop-receipts/$objectPath?t=$ts" to false,
                "$baseUrl/storage/v1/object/product-media/$objectPath?t=$ts" to true,
                "$baseUrl/storage/v1/object/shop-receipts/$objectPath?t=$ts" to true
            )
            var remoteJsonRaw: String? = null
            for ((url, useAuth) in remoteCandidates) {
                try {
                    val reqBuilder = Request.Builder().url(url).get()
                    if (useAuth) reqBuilder.addSupabaseAuthHeaders()
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        val body = resp.body?.string()?.trim().orEmpty()
                        if (resp.isSuccessful && body.startsWith("[")) {
                            remoteJsonRaw = body
                        } else if (resp.code == 400 || resp.code == 404) {
                            sawStorageNotFoundOrEmpty = true
                        }
                    }
                    if (remoteJsonRaw != null) break
                } catch (e: Exception) {
                    lastNetworkError = e
                }
            }

            val storageList = mutableListOf<PreOrderRequest>()
            if (!remoteJsonRaw.isNullOrBlank()) {
                try {
                    val arr = JSONArray(remoteJsonRaw)
                    for (i in 0 until arr.length()) {
                        val item = parsePreOrderJson(arr.optJSONObject(i) ?: continue, isSnakeCase = false) ?: continue
                        storageList.add(item)
                        if (!remoteById.containsKey(item.id)) {
                            remoteById[item.id] = item
                        }
                    }
                } catch (e: Exception) {
                    Log.w("SupabaseSyncService", "Failed parsing remote pre_orders.json", e)
                }
            }

            if (!tableReadable && remoteJsonRaw == null && !sawStorageNotFoundOrEmpty && lastNetworkError != null) {
                return@withContext Result.failure(lastNetworkError!!)
            }

            // 3. Merge remote + local deterministically by request id
            val mergedById = linkedMapOf<String, PreOrderRequest>()
            remoteById.values.forEach { mergedById[it.id] = it }

            localList.forEach { local ->
                val remote = mergedById[local.id]
                if (remote == null) {
                    mergedById[local.id] = local
                } else if (local.id in preferLocalIds) {
                    mergedById[local.id] = local.copy(
                        photoUrl = local.photoUrl.takeIf { it.startsWith("http", ignoreCase = true) }
                            ?: remote.photoUrl.takeIf { it.startsWith("http", ignoreCase = true) }
                            ?: local.photoUrl.ifBlank { remote.photoUrl },
                        adminResponse = local.adminResponse.ifBlank { remote.adminResponse },
                        adminQuotedPrice = if (local.adminQuotedPrice > 0.0) local.adminQuotedPrice else remote.adminQuotedPrice,
                        customerReply = local.customerReply.ifBlank { remote.customerReply },
                        quantity = local.quantity.coerceAtLeast(1),
                        deliveryAddress = local.deliveryAddress.ifBlank { remote.deliveryAddress },
                        fulfillmentSource = local.fulfillmentSource,
                        internalSourcedPartnerId = local.internalSourcedPartnerId.ifBlank { remote.internalSourcedPartnerId },
                        internalSourcedPartnerName = local.internalSourcedPartnerName.ifBlank { remote.internalSourcedPartnerName },
                        offlinePaymentStatus = local.offlinePaymentStatus,
                        paymentChannel = "OFFLINE_ONLY",
                        adminNotes = local.adminNotes.ifBlank { remote.adminNotes }
                    )
                } else {
                    val resolvedPhoto = listOf(remote.photoUrl, local.photoUrl)
                        .firstOrNull { it.startsWith("http", ignoreCase = true) }
                        ?: remote.photoUrl.ifBlank { local.photoUrl }
                    val resolvedStatus = when {
                        remote.status != PreOrderStatus.PENDING && local.status == PreOrderStatus.PENDING -> remote.status
                        local.status != PreOrderStatus.PENDING && remote.status == PreOrderStatus.PENDING -> local.status
                        remote.status.ordinal >= local.status.ordinal -> remote.status
                        else -> local.status
                    }
                    val resolvedOfflineStatus = if (
                        remote.offlinePaymentStatus == com.example.data.model.OfflinePreOrderPaymentStatus.PAID_OFFLINE_CONFIRMED ||
                        local.offlinePaymentStatus == com.example.data.model.OfflinePreOrderPaymentStatus.PAID_OFFLINE_CONFIRMED
                    ) {
                        com.example.data.model.OfflinePreOrderPaymentStatus.PAID_OFFLINE_CONFIRMED
                    } else {
                        remote.offlinePaymentStatus
                    }
                    mergedById[local.id] = remote.copy(
                        customerId = if (remote.customerId == "guest" && local.customerId != "guest") local.customerId else remote.customerId,
                        customerName = remote.customerName.ifBlank { local.customerName },
                        customerPhone = remote.customerPhone.ifBlank { local.customerPhone },
                        photoUrl = resolvedPhoto,
                        status = resolvedStatus,
                        adminResponse = remote.adminResponse.ifBlank { local.adminResponse },
                        adminQuotedPrice = if (remote.adminQuotedPrice > 0.0) remote.adminQuotedPrice else local.adminQuotedPrice,
                        customerReply = remote.customerReply.ifBlank { local.customerReply },
                        quantity = maxOf(remote.quantity, local.quantity).coerceAtLeast(1),
                        deliveryAddress = remote.deliveryAddress.ifBlank { local.deliveryAddress },
                        fulfillmentSource = if (remote.fulfillmentSource == com.example.data.model.PreOrderFulfillmentSource.PARTNER_SOURCED) remote.fulfillmentSource else local.fulfillmentSource,
                        internalSourcedPartnerId = remote.internalSourcedPartnerId.ifBlank { local.internalSourcedPartnerId },
                        internalSourcedPartnerName = remote.internalSourcedPartnerName.ifBlank { local.internalSourcedPartnerName },
                        offlinePaymentStatus = resolvedOfflineStatus,
                        paymentChannel = "OFFLINE_ONLY",
                        adminNotes = remote.adminNotes.ifBlank { local.adminNotes }
                    )
                }
            }

            val merged = mergedById.values.sortedByDescending { it.createdAt }
            val needsTablePush = merged.isNotEmpty() && (
                !tableReadable ||
                    preferLocalIds.isNotEmpty() ||
                    merged.any { m -> tableList.none { it == m } }
                )
            val needsStoragePush = merged.isNotEmpty() && (
                remoteJsonRaw == null ||
                    preferLocalIds.isNotEmpty() ||
                    merged.size != storageList.size ||
                    merged != storageList
                )

            var tableUploadOk = !needsTablePush
            var storageUploadOk = !needsStoragePush

            // 4. Push to Postgres public.pre_orders table (with single-row fallback if batch hits a bad row)
            if (needsTablePush) {
                fun toSnakeRowJson(r: PreOrderRequest): JSONObject = JSONObject().apply {
                    put("id", r.id)
                    put("customer_id", r.customerId)
                    put("customer_name", r.customerName.ifBlank { "Valued Customer" })
                    put("customer_phone", r.customerPhone)
                    put("product_name", r.productName.ifBlank { "Special Request" })
                    put("brand_name", r.brandName)
                    put("category", r.category)
                    put("preferred_size", r.preferredSize)
                    put("preferred_color", r.preferredColor)
                    put("quantity", r.quantity.coerceAtLeast(1))
                    put("delivery_address", r.deliveryAddress)
                    put("target_budget", r.targetBudget.takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0)
                    put("description", r.description)
                    put("photo_url", r.photoUrl)
                    put("status", r.status.name)
                    put("created_at", r.createdAt)
                    put("admin_response", r.adminResponse)
                    put("admin_quoted_price", r.adminQuotedPrice.takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0)
                    put("customer_reply", r.customerReply)
                    put("fulfillment_source", r.fulfillmentSource.name)
                    put("internal_sourced_partner_id", r.internalSourcedPartnerId)
                    put("internal_sourced_partner_name", r.internalSourcedPartnerName)
                    put("offline_payment_status", r.offlinePaymentStatus.name)
                    put("payment_channel", "OFFLINE_ONLY")
                    put("admin_notes", r.adminNotes)
                }
                try {
                    val rowsArr = JSONArray()
                    merged.forEach { rowsArr.put(toSnakeRowJson(it)) }
                    val upsertReq = Request.Builder()
                        .url("$baseUrl/rest/v1/pre_orders?on_conflict=id")
                        .addSupabaseAuthHeaders()
                        .header("Content-Type", "application/json")
                        .header("Prefer", "resolution=merge-duplicates,return=minimal")
                        .post(rowsArr.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    client.newCall(upsertReq).execute().use { resp ->
                        if (resp.isSuccessful || resp.code in 200..299) {
                            tableUploadOk = true
                        } else {
                            lastWriteError = formatSyncHttpError(resp.code, resp.body?.string().orEmpty(), resp.message)
                        }
                    }
                } catch (e: Exception) {
                    lastWriteError = e.message ?: "Pre-order table upload error"
                }
                if (!tableUploadOk) {
                    var singleSuccessCount = 0
                    for (item in merged) {
                        try {
                            val singleReq = Request.Builder()
                                .url("$baseUrl/rest/v1/pre_orders?on_conflict=id")
                                .addSupabaseAuthHeaders()
                                .header("Content-Type", "application/json")
                                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                                .post(toSnakeRowJson(item).toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                                .build()
                            client.newCall(singleReq).execute().use { resp ->
                                if (resp.isSuccessful || resp.code in 200..299) {
                                    singleSuccessCount++
                                }
                            }
                        } catch (_: Exception) {
                        }
                    }
                    if (singleSuccessCount > 0) {
                        tableUploadOk = true
                    }
                }
            }

            // 5. Mirror to Storage buckets (secondary redundancy)
            if (needsStoragePush) {
                val jsonArr = JSONArray()
                merged.forEach { r ->
                    jsonArr.put(JSONObject().apply {
                        put("id", r.id)
                        put("customerId", r.customerId)
                        put("customerName", r.customerName)
                        put("customerPhone", r.customerPhone)
                        put("productName", r.productName)
                        put("brandName", r.brandName)
                        put("category", r.category)
                        put("preferredSize", r.preferredSize)
                        put("preferredColor", r.preferredColor)
                        put("quantity", r.quantity.coerceAtLeast(1))
                        put("deliveryAddress", r.deliveryAddress)
                        put("targetBudget", r.targetBudget.takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0)
                        put("description", r.description)
                        put("photoUrl", r.photoUrl)
                        put("status", r.status.name)
                        put("createdAt", r.createdAt)
                        put("adminResponse", r.adminResponse)
                        put("adminQuotedPrice", r.adminQuotedPrice.takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0)
                        put("customerReply", r.customerReply)
                        put("fulfillmentSource", r.fulfillmentSource.name)
                        put("internalSourcedPartnerId", r.internalSourcedPartnerId)
                        put("internalSourcedPartnerName", r.internalSourcedPartnerName)
                        put("offlinePaymentStatus", r.offlinePaymentStatus.name)
                        put("paymentChannel", "OFFLINE_ONLY")
                        put("adminNotes", r.adminNotes)
                    })
                }
                val bytes = jsonArr.toString().toByteArray(Charsets.UTF_8)
                val mediaType = "application/json".toMediaType()

                suspend fun uploadToBucket(bucketId: String): Boolean {
                    return try {
                        val url = "$baseUrl/storage/v1/object/$bucketId/$objectPath"
                        val request = Request.Builder()
                            .url(url)
                            .addSupabaseAuthHeaders()
                            .header("Content-Type", "application/json")
                            .header("x-upsert", "true")
                            .post(bytes.toRequestBody(mediaType))
                            .build()
                        client.newCall(request).execute().use { resp ->
                            if (!resp.isSuccessful && lastWriteError.isNullOrBlank()) {
                                lastWriteError = "Storage $bucketId HTTP ${resp.code}"
                            }
                            resp.isSuccessful || resp.code in 200..201
                        }
                    } catch (e: Exception) {
                        if (lastWriteError.isNullOrBlank()) lastWriteError = e.message
                        false
                    }
                }

                storageUploadOk = uploadToBucket("product-media") || uploadToBucket("shop-receipts")
            }

            // Fail loudly if local items needed upload AND BOTH table and storage failed
            if ((needsTablePush || needsStoragePush) && !tableUploadOk && !storageUploadOk) {
                return@withContext Result.failure(
                    Exception(lastWriteError ?: "Pre-orders could not upload to Supabase table or storage yet. Run schema SQL in Supabase SQL Editor.")
                )
            }

            Result.success(merged)
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "syncPreOrdersWithCloud failed", e)
            Result.failure(e)
        }
    }

    data class PartnerCloudLedger(
        val organizations: List<PartnerOrganization> = emptyList(),
        val submissions: List<PartnerProductSubmission> = emptyList(),
        val transactions: List<PartnerFolderTransaction> = emptyList()
    )

    suspend fun syncPartnerLedgerWithCloud(
        localOrgs: List<PartnerOrganization>,
        localSubs: List<PartnerProductSubmission>,
        localTxns: List<PartnerFolderTransaction>,
        preferLocal: Boolean = false
    ): Result<PartnerCloudLedger> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val ts = System.currentTimeMillis()
            val objectPath = "system/partners_ledger.json"
            val remoteCandidates = listOf(
                "$baseUrl/storage/v1/object/public/product-media/$objectPath?t=$ts" to false,
                "$baseUrl/storage/v1/object/public/shop-receipts/$objectPath?t=$ts" to false,
                "$baseUrl/storage/v1/object/product-media/$objectPath?t=$ts" to true,
                "$baseUrl/storage/v1/object/shop-receipts/$objectPath?t=$ts" to true
            )

            var remoteJsonRaw: String? = null
            var sawNotFoundOrEmpty = false
            var lastNetworkError: Exception? = null

            for ((url, useAuth) in remoteCandidates) {
                try {
                    val reqBuilder = Request.Builder().url(url).get()
                    if (useAuth) reqBuilder.addSupabaseAuthHeaders()
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        val body = resp.body?.string()?.trim().orEmpty()
                        if (resp.isSuccessful && body.startsWith("{")) {
                            remoteJsonRaw = body
                        } else if (resp.code == 400 || resp.code == 404) {
                            sawNotFoundOrEmpty = true
                        }
                    }
                    if (remoteJsonRaw != null) break
                } catch (e: Exception) {
                    lastNetworkError = e
                }
            }

            if (remoteJsonRaw == null && !sawNotFoundOrEmpty && lastNetworkError != null) {
                return@withContext Result.failure(lastNetworkError!!)
            }

            val remoteOrgs = mutableListOf<PartnerOrganization>()
            val remoteSubs = mutableListOf<PartnerProductSubmission>()
            val remoteTxns = mutableListOf<PartnerFolderTransaction>()

            if (!remoteJsonRaw.isNullOrBlank()) {
                try {
                    val root = JSONObject(remoteJsonRaw)
                    val orgArr = root.optJSONArray("organizations") ?: JSONArray()
                    for (i in 0 until orgArr.length()) {
                        val o = orgArr.optJSONObject(i) ?: continue
                        val id = o.optString("id", "").trim()
                        if (id.isBlank()) continue
                        val status = PartnerAgreementStatus.entries.firstOrNull {
                            it.name == o.optString("status", PartnerAgreementStatus.PENDING_FINALIZATION.name)
                        } ?: PartnerAgreementStatus.PENDING_FINALIZATION
                        val pUnit = HostingPeriodUnit.entries.firstOrNull {
                            it.name == o.optString("periodUnit", HostingPeriodUnit.PER_MONTH.name)
                        } ?: HostingPeriodUnit.PER_MONTH
                        remoteOrgs.add(
                            PartnerOrganization(
                                id = id,
                                businessName = o.optString("businessName", ""),
                                ownerName = o.optString("ownerName", ""),
                                ownerPhone = o.optString("ownerPhone", ""),
                                businessAddress = o.optString("businessAddress", ""),
                                primaryCategory = o.optString("primaryCategory", "Clothes"),
                                opayAccountNumber = o.optString("opayAccountNumber", ""),
                                opayAccountName = o.optString("opayAccountName", ""),
                                moniepointAccountNumber = o.optString("moniepointAccountNumber", ""),
                                moniepointAccountName = o.optString("moniepointAccountName", ""),
                                agreementDate = o.optString("agreementDate", ""),
                                hostingDuration = o.optString("hostingDuration", "6 Months"),
                                agreedQuantityPerPeriod = o.optInt("agreedQuantityPerPeriod", 20),
                                periodUnit = pUnit,
                                monthlyHostingPayment = o.optDouble("monthlyHostingPayment", 15000.0),
                                stipulatedCommissionPercent = o.optDouble("stipulatedCommissionPercent", 10.0),
                                partnerSignatureName = o.optString("partnerSignatureName", ""),
                                partnerSignatureStrokes = o.optString("partnerSignatureStrokes", ""),
                                adminCounterSignatureName = o.optString("adminCounterSignatureName", ""),
                                adminCounterSignatureStrokes = o.optString("adminCounterSignatureStrokes", ""),
                                adminSignedAt = o.optLong("adminSignedAt", 0L),
                                status = status,
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                isCatalogLocked = o.optBoolean("isCatalogLocked", false),
                                catalogLockedAt = o.optLong("catalogLockedAt", 0L),
                                hostingContractStartAt = o.optLong("hostingContractStartAt", 0L),
                                hostingContractEndAt = o.optLong("hostingContractEndAt", 0L),
                                lastHostingBillingAt = o.optLong("lastHostingBillingAt", 0L),
                                nextHostingBillingDueAt = o.optLong("nextHostingBillingDueAt", 0L),
                                hostingCyclesBilled = o.optInt("hostingCyclesBilled", 0),
                                totalHostingFeesAutoDeducted = o.optDouble("totalHostingFeesAutoDeducted", 0.0),
                                totalAutoDeducted247Share = o.optDouble("totalAutoDeducted247Share", 0.0),
                                totalAutoPartnerNetDeposited = o.optDouble("totalAutoPartnerNetDeposited", 0.0),
                                totalAccruedOfflinePenalty = o.optDouble("totalAccruedOfflinePenalty", 0.0),
                                paystackSubaccountCode = o.optString("paystackSubaccountCode", ""),
                                paystackBankCode = o.optString("paystackBankCode", ""),
                                paystackAccountNumber = o.optString("paystackAccountNumber", ""),
                                paystackAccountName = o.optString("paystackAccountName", ""),
                                pendingHostingFeeBalance = o.optDouble("pendingHostingFeeBalance", 0.0),
                                autoDeductHostingFromPaystackSplit = o.optBoolean("autoDeductHostingFromPaystackSplit", true),
                                nextOfKinName = o.optString("nextOfKinName", ""),
                                nextOfKinGender = o.optString("nextOfKinGender", ""),
                                nextOfKinPhone = o.optString("nextOfKinPhone", ""),
                                customerId = o.optString("customerId", ""),
                                selectedCategories = run {
                                    val cArr = o.optJSONArray("selectedCategories")
                                    if (cArr != null && cArr.length() > 0) {
                                        (0 until cArr.length()).mapNotNull { idx ->
                                            cArr.optString(idx).trim().takeIf { s -> s.isNotBlank() }
                                        }
                                    } else {
                                        o.optString("primaryCategory", "Clothes")
                                            .split(",")
                                            .map { s -> s.trim() }
                                            .filter { s -> s.isNotBlank() }
                                    }
                                },
                                sampleProductName = o.optString("sampleProductName", ""),
                                sampleProductImageUrl = o.optString("sampleProductImageUrl", ""),
                                partnerIdentifierLabel = o.optString("partnerIdentifierLabel", ""),
                                partnerIdentifierIcon = o.optString("partnerIdentifierIcon", "🏷️")
                            )
                        )
                    }

                    val subArr = root.optJSONArray("submissions") ?: JSONArray()
                    for (i in 0 until subArr.length()) {
                        val s = subArr.optJSONObject(i) ?: continue
                        val id = s.optString("id", "").trim()
                        if (id.isBlank()) continue
                        val colorsRaw = s.optString("colorsStr", "")
                        val colors = colorsRaw.split(";").mapNotNull { entry ->
                            val parts = entry.split("|")
                            if (parts.size >= 2) ProductColor(parts[0], parts[1]) else null
                        }.ifEmpty { listOf(ProductColor("Classic", "#111827")) }
                        val subStatus = PartnerSubmissionStatus.entries.firstOrNull {
                            it.name == s.optString("status", PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION.name)
                        } ?: PartnerSubmissionStatus.PENDING_ADMIN_VERIFICATION
                        remoteSubs.add(
                            PartnerProductSubmission(
                                id = id,
                                partnerId = s.optString("partnerId", ""),
                                partnerName = s.optString("partnerName", ""),
                                category = s.optString("category", "Clothes"),
                                productName = s.optString("productName", ""),
                                brand = s.optString("brand", ""),
                                quantity = s.optInt("quantity", 1),
                                sizesCsv = s.optString("sizesCsv", "Standard"),
                                colors = colors,
                                sellingPrice = s.optDouble("sellingPrice", 0.0),
                                promoDiscountPercent = s.optInt("promoDiscountPercent", 0),
                                commissionPercent = s.optDouble("commissionPercent", 10.0),
                                imageUrl = s.optString("imageUrl", ""),
                                description = s.optString("description", ""),
                                batchNumber = s.optString("batchNumber", ""),
                                status = subStatus,
                                publishedProductId = s.optString("publishedProductId", ""),
                                adminNote = s.optString("adminNote", ""),
                                submittedAt = s.optLong("submittedAt", System.currentTimeMillis()),
                                verifiedAt = s.optLong("verifiedAt", 0L),
                                uploadedToCloudAt = s.optLong("uploadedToCloudAt", 0L),
                                partnerIdentifierLabel = s.optString("partnerIdentifierLabel", ""),
                                partnerIdentifierIcon = s.optString("partnerIdentifierIcon", "🏷️")
                            )
                        )
                    }

                    val txnArr = root.optJSONArray("transactions") ?: JSONArray()
                    for (i in 0 until txnArr.length()) {
                        val t = txnArr.optJSONObject(i) ?: continue
                        val id = t.optString("id", "").trim()
                        if (id.isBlank()) continue
                        val txnType = PartnerTransactionType.entries.firstOrNull {
                            it.name == t.optString("type", PartnerTransactionType.CUSTOMER_ORDER_PAYMENT_ALERT.name)
                        } ?: PartnerTransactionType.CUSTOMER_ORDER_PAYMENT_ALERT
                        remoteTxns.add(
                            PartnerFolderTransaction(
                                id = id,
                                partnerId = t.optString("partnerId", ""),
                                partnerName = t.optString("partnerName", ""),
                                type = txnType,
                                productId = t.optString("productId", ""),
                                productName = t.optString("productName", ""),
                                category = t.optString("category", ""),
                                batchNumber = t.optString("batchNumber", ""),
                                quantity = t.optInt("quantity", 0),
                                grossAmount = t.optDouble("grossAmount", 0.0),
                                commissionPercent = t.optDouble("commissionPercent", 0.0),
                                commissionProfitAmount = t.optDouble("commissionProfitAmount", 0.0),
                                partnerNetAmount = t.optDouble("partnerNetAmount", 0.0),
                                orderId = t.optString("orderId", ""),
                                customerName = t.optString("customerName", ""),
                                customerPhone = t.optString("customerPhone", ""),
                                paymentMethod = t.optString("paymentMethod", ""),
                                paymentAccount = t.optString("paymentAccount", ""),
                                paymentReference = t.optString("paymentReference", ""),
                                receiptImageUrl = t.optString("receiptImageUrl", ""),
                                alertSentToAdmin = t.optBoolean("alertSentToAdmin", false),
                                alertSentToPartner = t.optBoolean("alertSentToPartner", false),
                                timestamp = t.optLong("timestamp", System.currentTimeMillis()),
                                note = t.optString("note", "")
                            )
                        )
                    }
                } catch (e: Exception) {
                    Log.w("SupabaseSyncService", "Failed parsing remote partners_ledger.json", e)
                }
            }

            // Merge organizations
            val mergedOrgsMap = linkedMapOf<String, PartnerOrganization>()
            remoteOrgs.forEach { mergedOrgsMap[it.id] = it }
            localOrgs.forEach { local ->
                val remote = mergedOrgsMap[local.id]
                if (remote == null || preferLocal) {
                    mergedOrgsMap[local.id] = local
                } else {
                    val primary = if (local.hostingCyclesBilled > remote.hostingCyclesBilled ||
                        local.totalAutoDeducted247Share > remote.totalAutoDeducted247Share ||
                        local.adminSignedAt > remote.adminSignedAt ||
                        local.status == PartnerAgreementStatus.TERMINATED
                    ) local else remote
                    val secondary = if (primary === local) remote else local
                    mergedOrgsMap[local.id] = primary.copy(
                        adminCounterSignatureName = primary.adminCounterSignatureName.ifBlank { secondary.adminCounterSignatureName },
                        adminCounterSignatureStrokes = primary.adminCounterSignatureStrokes.ifBlank { secondary.adminCounterSignatureStrokes },
                        adminSignedAt = maxOf(primary.adminSignedAt, secondary.adminSignedAt),
                        hostingCyclesBilled = maxOf(primary.hostingCyclesBilled, secondary.hostingCyclesBilled),
                        totalHostingFeesAutoDeducted = maxOf(primary.totalHostingFeesAutoDeducted, secondary.totalHostingFeesAutoDeducted),
                        totalAutoDeducted247Share = maxOf(primary.totalAutoDeducted247Share, secondary.totalAutoDeducted247Share),
                        totalAutoPartnerNetDeposited = maxOf(primary.totalAutoPartnerNetDeposited, secondary.totalAutoPartnerNetDeposited),
                        totalAccruedOfflinePenalty = maxOf(primary.totalAccruedOfflinePenalty, secondary.totalAccruedOfflinePenalty),
                        paystackSubaccountCode = primary.paystackSubaccountCode.ifBlank { secondary.paystackSubaccountCode },
                        paystackBankCode = primary.paystackBankCode.ifBlank { secondary.paystackBankCode },
                        paystackAccountNumber = primary.paystackAccountNumber.ifBlank { secondary.paystackAccountNumber },
                        paystackAccountName = primary.paystackAccountName.ifBlank { secondary.paystackAccountName },
                        pendingHostingFeeBalance = minOf(
                            maxOf(primary.pendingHostingFeeBalance, secondary.pendingHostingFeeBalance),
                            maxOf(primary.monthlyHostingPayment * 24, primary.pendingHostingFeeBalance + secondary.pendingHostingFeeBalance)
                        )
                    )
                }
            }
            val mergedOrgs = mergedOrgsMap.values.sortedByDescending { it.createdAt }

            // Merge submissions
            val mergedSubsMap = linkedMapOf<String, PartnerProductSubmission>()
            remoteSubs.forEach { mergedSubsMap[it.id] = it }
            localSubs.forEach { local ->
                val remote = mergedSubsMap[local.id]
                if (remote == null || preferLocal) {
                    mergedSubsMap[local.id] = local
                } else {
                    mergedSubsMap[local.id] = if (local.status.ordinal >= remote.status.ordinal) {
                        local.copy(
                            imageUrl = local.imageUrl.ifBlank { remote.imageUrl },
                            publishedProductId = local.publishedProductId.ifBlank { remote.publishedProductId }
                        )
                    } else remote
                }
            }
            val mergedSubs = mergedSubsMap.values.sortedByDescending { it.submittedAt }

            // Merge transactions
            val mergedTxnsMap = linkedMapOf<String, PartnerFolderTransaction>()
            remoteTxns.forEach { mergedTxnsMap[it.id] = it }
            localTxns.forEach { mergedTxnsMap.putIfAbsent(it.id, it) }
            val mergedTxns = mergedTxnsMap.values.sortedByDescending { it.timestamp }.take(400)

            val shouldUpload = preferLocal ||
                remoteJsonRaw == null ||
                mergedOrgs.size != remoteOrgs.size ||
                mergedSubs.size != remoteSubs.size ||
                mergedTxns.size != remoteTxns.size ||
                mergedOrgs != remoteOrgs

            if (shouldUpload) {
                val rootOut = JSONObject().apply {
                    put("organizations", JSONArray().apply {
                        mergedOrgs.forEach { o ->
                            put(JSONObject().apply {
                                put("id", o.id)
                                put("businessName", o.businessName)
                                put("ownerName", o.ownerName)
                                put("ownerPhone", o.ownerPhone)
                                put("businessAddress", o.businessAddress)
                                put("primaryCategory", o.primaryCategory)
                                put("opayAccountNumber", o.opayAccountNumber)
                                put("opayAccountName", o.opayAccountName)
                                put("moniepointAccountNumber", o.moniepointAccountNumber)
                                put("moniepointAccountName", o.moniepointAccountName)
                                put("agreementDate", o.agreementDate)
                                put("hostingDuration", o.hostingDuration)
                                put("agreedQuantityPerPeriod", o.agreedQuantityPerPeriod)
                                put("periodUnit", o.periodUnit.name)
                                put("monthlyHostingPayment", o.monthlyHostingPayment)
                                put("stipulatedCommissionPercent", o.stipulatedCommissionPercent)
                                put("partnerSignatureName", o.partnerSignatureName)
                                put("partnerSignatureStrokes", o.partnerSignatureStrokes)
                                put("adminCounterSignatureName", o.adminCounterSignatureName)
                                put("adminCounterSignatureStrokes", o.adminCounterSignatureStrokes)
                                put("adminSignedAt", o.adminSignedAt)
                                put("status", o.status.name)
                                put("createdAt", o.createdAt)
                                put("isCatalogLocked", o.isCatalogLocked)
                                put("catalogLockedAt", o.catalogLockedAt)
                                put("hostingContractStartAt", o.hostingContractStartAt)
                                put("hostingContractEndAt", o.hostingContractEndAt)
                                put("lastHostingBillingAt", o.lastHostingBillingAt)
                                put("nextHostingBillingDueAt", o.nextHostingBillingDueAt)
                                put("hostingCyclesBilled", o.hostingCyclesBilled)
                                put("totalHostingFeesAutoDeducted", o.totalHostingFeesAutoDeducted)
                                put("totalAutoDeducted247Share", o.totalAutoDeducted247Share)
                                put("totalAutoPartnerNetDeposited", o.totalAutoPartnerNetDeposited)
                                put("totalAccruedOfflinePenalty", o.totalAccruedOfflinePenalty)
                                put("paystackSubaccountCode", o.paystackSubaccountCode)
                                put("paystackBankCode", o.paystackBankCode)
                                put("paystackAccountNumber", o.paystackAccountNumber)
                                put("paystackAccountName", o.paystackAccountName)
                                put("pendingHostingFeeBalance", o.pendingHostingFeeBalance)
                                put("autoDeductHostingFromPaystackSplit", o.autoDeductHostingFromPaystackSplit)
                                put("nextOfKinName", o.nextOfKinName)
                                put("nextOfKinGender", o.nextOfKinGender)
                                put("nextOfKinPhone", o.nextOfKinPhone)
                                put("customerId", o.customerId)
                                put("selectedCategories", JSONArray().apply {
                                    o.selectedCategories.ifEmpty { listOf(o.primaryCategory) }.forEach { put(it) }
                                })
                                put("sampleProductName", o.sampleProductName)
                                put("sampleProductImageUrl", o.sampleProductImageUrl)
                                put("partnerIdentifierLabel", o.partnerIdentifierLabel)
                                put("partnerIdentifierIcon", o.partnerIdentifierIcon)
                            })
                        }
                    })
                    put("submissions", JSONArray().apply {
                        mergedSubs.forEach { s ->
                            put(JSONObject().apply {
                                put("id", s.id)
                                put("partnerId", s.partnerId)
                                put("partnerName", s.partnerName)
                                put("category", s.category)
                                put("productName", s.productName)
                                put("brand", s.brand)
                                put("quantity", s.quantity)
                                put("sizesCsv", s.sizesCsv)
                                put("colorsStr", s.colors.joinToString(";") { "${it.name}|${it.hex}" })
                                put("sellingPrice", s.sellingPrice)
                                put("promoDiscountPercent", s.promoDiscountPercent)
                                put("commissionPercent", s.commissionPercent)
                                put("imageUrl", s.imageUrl)
                                put("description", s.description)
                                put("batchNumber", s.batchNumber)
                                put("status", s.status.name)
                                put("publishedProductId", s.publishedProductId)
                                put("adminNote", s.adminNote)
                                put("submittedAt", s.submittedAt)
                                put("verifiedAt", s.verifiedAt)
                                put("uploadedToCloudAt", s.uploadedToCloudAt)
                                put("partnerIdentifierLabel", s.partnerIdentifierLabel)
                                put("partnerIdentifierIcon", s.partnerIdentifierIcon)
                            })
                        }
                    })
                    put("transactions", JSONArray().apply {
                        mergedTxns.forEach { t ->
                            put(JSONObject().apply {
                                put("id", t.id)
                                put("partnerId", t.partnerId)
                                put("partnerName", t.partnerName)
                                put("type", t.type.name)
                                put("productId", t.productId)
                                put("productName", t.productName)
                                put("category", t.category)
                                put("batchNumber", t.batchNumber)
                                put("quantity", t.quantity)
                                put("grossAmount", t.grossAmount)
                                put("commissionPercent", t.commissionPercent)
                                put("commissionProfitAmount", t.commissionProfitAmount)
                                put("partnerNetAmount", t.partnerNetAmount)
                                put("orderId", t.orderId)
                                put("customerName", t.customerName)
                                put("customerPhone", t.customerPhone)
                                put("paymentMethod", t.paymentMethod)
                                put("paymentAccount", t.paymentAccount)
                                put("paymentReference", t.paymentReference)
                                put("receiptImageUrl", t.receiptImageUrl)
                                put("alertSentToAdmin", t.alertSentToAdmin)
                                put("alertSentToPartner", t.alertSentToPartner)
                                put("timestamp", t.timestamp)
                                put("note", t.note)
                            })
                        }
                    })
                }
                val bytes = rootOut.toString().toByteArray(Charsets.UTF_8)
                val mediaType = "application/json".toMediaType()
                suspend fun uploadToBucket(bucketId: String): Boolean {
                    val url = "$baseUrl/storage/v1/object/$bucketId/$objectPath"
                    val request = Request.Builder()
                        .url(url)
                        .addSupabaseAuthHeaders()
                        .header("Content-Type", "application/json")
                        .header("x-upsert", "true")
                        .post(bytes.toRequestBody(mediaType))
                        .build()
                    return client.newCall(request).execute().use { resp ->
                        resp.isSuccessful || resp.code in 200..201
                    }
                }
                if (!uploadToBucket("product-media")) {
                    uploadToBucket("shop-receipts")
                }
            }

            Result.success(PartnerCloudLedger(mergedOrgs, mergedSubs, mergedTxns))
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "syncPartnerLedgerWithCloud failed", e)
            Result.failure(e)
        }
    }

    internal fun hasConfiguredMerchantDetails(profile: StoreProfileConfig): Boolean {
        return profile.posTerminalId.isNotBlank() ||
            profile.extraBankAccountNumber.isNotBlank() ||
            profile.paystackPublicKey.isNotBlank() ||
            profile.paystackEdgeFunctionBaseUrl.isNotBlank() ||
            profile.phoneNumber.isNotBlank() ||
            profile.whatsappNumber.isNotBlank() ||
            profile.supportEmail.isNotBlank() ||
            profile.storeAddress.isNotBlank() ||
            profile.apkDownloadUrl.isNotBlank() ||
            profile.latestAppVersionCode > 1 ||
            profile.updateReleaseNotes.isNotBlank()
    }

    internal fun storeProfileToJson(profile: StoreProfileConfig, isSnakeCase: Boolean): JSONObject = JSONObject().apply {
        val safePublicKey = profile.paystackPublicKey.trim().let { pk ->
            if (pk.startsWith("sk_", ignoreCase = true)) "" else pk
        }
        if (isSnakeCase) {
            put("id", "odiya_main")
            put("store_name", profile.storeName)
            put("tagline", profile.tagline)
            put("phone_number", profile.phoneNumber)
            put("secondary_phone_number", profile.secondaryPhoneNumber)
            put("whatsapp_number", profile.whatsappNumber)
            put("support_email", profile.supportEmail)
            put("store_address", profile.storeAddress)
            put("pos_terminal_id", profile.posTerminalId)
            put("pos_terminal_name", profile.posTerminalName)
            put("extra_bank_name", profile.extraBankName)
            put("extra_bank_account_number", profile.extraBankAccountNumber)
            put("extra_bank_account_name", profile.extraBankAccountName)
            put("apk_download_url", profile.apkDownloadUrl)
            put("latest_app_version_code", profile.latestAppVersionCode)
            put("latest_app_version_name", profile.latestAppVersionName)
            put("update_release_notes", profile.updateReleaseNotes)
            put("is_maintenance_mode", profile.isMaintenanceMode)
            put("maintenance_message", profile.maintenanceMessage)
            put("maintenance_started_at", profile.maintenanceStartedAt)
            put("paystack_public_key", safePublicKey)
            put("paystack_callback_url", profile.paystackCallbackUrl)
            put("paystack_edge_function_base_url", profile.paystackEdgeFunctionBaseUrl)
            put("paystack_card_payment_enabled", profile.paystackCardPaymentEnabled)
            put("paystack_accepted_card_brands", profile.paystackAcceptedCardBrands)
            put("paystack_preferred_channels", profile.paystackPreferredChannels)
            put("pay_on_arrival_min_naira", profile.payOnArrivalMinNaira)
            put("pay_on_arrival_max_naira", profile.payOnArrivalMaxNaira)
            put("pay_on_arrival_eligible_zones", profile.payOnArrivalEligibleZones)
            put("vip_package_price_naira", profile.vipPackagePriceNaira)
            put("vip_package_rules", profile.vipPackageRules)
            put("updated_at", profile.updatedAt)
        } else {
            put("id", "odiya_main")
            put("storeName", profile.storeName)
            put("tagline", profile.tagline)
            put("phoneNumber", profile.phoneNumber)
            put("secondaryPhoneNumber", profile.secondaryPhoneNumber)
            put("whatsappNumber", profile.whatsappNumber)
            put("supportEmail", profile.supportEmail)
            put("storeAddress", profile.storeAddress)
            put("posTerminalId", profile.posTerminalId)
            put("posTerminalName", profile.posTerminalName)
            put("extraBankName", profile.extraBankName)
            put("extraBankAccountNumber", profile.extraBankAccountNumber)
            put("extraBankAccountName", profile.extraBankAccountName)
            put("apkDownloadUrl", profile.apkDownloadUrl)
            put("latestAppVersionCode", profile.latestAppVersionCode)
            put("latestAppVersionName", profile.latestAppVersionName)
            put("updateReleaseNotes", profile.updateReleaseNotes)
            put("isMaintenanceMode", profile.isMaintenanceMode)
            put("maintenanceMessage", profile.maintenanceMessage)
            put("maintenanceStartedAt", profile.maintenanceStartedAt)
            put("paystackPublicKey", safePublicKey)
            put("paystackCallbackUrl", profile.paystackCallbackUrl)
            put("paystackEdgeFunctionBaseUrl", profile.paystackEdgeFunctionBaseUrl)
            put("paystackCardPaymentEnabled", profile.paystackCardPaymentEnabled)
            put("paystackAcceptedCardBrands", profile.paystackAcceptedCardBrands)
            put("paystackPreferredChannels", profile.paystackPreferredChannels)
            put("payOnArrivalMinNaira", profile.payOnArrivalMinNaira)
            put("payOnArrivalMaxNaira", profile.payOnArrivalMaxNaira)
            put("payOnArrivalEligibleZones", profile.payOnArrivalEligibleZones)
            put("vipPackagePriceNaira", profile.vipPackagePriceNaira)
            put("vipPackageRules", profile.vipPackageRules)
            put("updatedAt", profile.updatedAt)
        }
    }

    internal fun parseStoreProfileJson(
        obj: JSONObject,
        isSnakeCase: Boolean,
        fallback: StoreProfileConfig = StoreProfileConfig()
    ): StoreProfileConfig {
        fun str(snake: String, camel: String, def: String): String {
            val raw = obj.optCleanString(if (isSnakeCase) snake else camel, "")
            return raw.ifBlank { def }
        }
        fun rawStr(snake: String, camel: String): String =
            obj.optCleanString(if (isSnakeCase) snake else camel, "")

        val remotePublicKey = rawStr("paystack_public_key", "paystackPublicKey").let { pk ->
            if (pk.startsWith("sk_", ignoreCase = true)) "" else pk
        }
        return StoreProfileConfig(
            storeName = str("store_name", "storeName", fallback.storeName.ifBlank { "Shoppapp" }).let { if (it.equals("ODIYA", ignoreCase = true)) "Shoppapp" else it },
            tagline = str("tagline", "tagline", fallback.tagline.ifBlank { "Shopping with ease and comfort" }),
            phoneNumber = rawStr("phone_number", "phoneNumber"),
            secondaryPhoneNumber = rawStr("secondary_phone_number", "secondaryPhoneNumber"),
            whatsappNumber = rawStr("whatsapp_number", "whatsappNumber"),
            supportEmail = rawStr("support_email", "supportEmail"),
            storeAddress = rawStr("store_address", "storeAddress"),
            opayAccountNumber = rawStr("opay_account_number", "opayAccountNumber"),
            opayAccountName = str("opay_account_name", "opayAccountName", "Shoppapp").let { if (it.equals("ODIYA", ignoreCase = true)) "Shoppapp" else it },
            moniepointAccountNumber = rawStr("moniepoint_account_number", "moniepointAccountNumber"),
            moniepointAccountName = str("moniepoint_account_name", "moniepointAccountName", "Shoppapp").let { if (it.equals("ODIYA", ignoreCase = true)) "Shoppapp" else it },
            palmpayAccountNumber = rawStr("palmpay_account_number", "palmpayAccountNumber"),
            palmpayAccountName = str("palmpay_account_name", "palmpayAccountName", "Shoppapp").let { if (it.equals("ODIYA", ignoreCase = true)) "Shoppapp" else it },
            posTerminalId = rawStr("pos_terminal_id", "posTerminalId"),
            posTerminalName = rawStr("pos_terminal_name", "posTerminalName"),
            extraBankName = rawStr("extra_bank_name", "extraBankName"),
            extraBankAccountNumber = rawStr("extra_bank_account_number", "extraBankAccountNumber"),
            extraBankAccountName = rawStr("extra_bank_account_name", "extraBankAccountName"),
            apkDownloadUrl = rawStr("apk_download_url", "apkDownloadUrl"),
            latestAppVersionCode = obj.optInt(if (isSnakeCase) "latest_app_version_code" else "latestAppVersionCode", fallback.latestAppVersionCode).coerceAtLeast(1),
            latestAppVersionName = str("latest_app_version_name", "latestAppVersionName", fallback.latestAppVersionName.ifBlank { "1.0" }),
            updateReleaseNotes = rawStr("update_release_notes", "updateReleaseNotes"),
            isMaintenanceMode = obj.optBoolean(if (isSnakeCase) "is_maintenance_mode" else "isMaintenanceMode", false),
            maintenanceMessage = rawStr("maintenance_message", "maintenanceMessage"),
            maintenanceStartedAt = obj.optLong(if (isSnakeCase) "maintenance_started_at" else "maintenanceStartedAt", 0L),
            paystackPublicKey = remotePublicKey.ifBlank { fallback.paystackPublicKey },
            paystackCallbackUrl = PaystackGatewayService.sanitizeAndroidCallbackUrl(
                str("paystack_callback_url", "paystackCallbackUrl", fallback.paystackCallbackUrl.ifBlank { "depros://paystack-callback" })
            ),
            paystackEdgeFunctionBaseUrl = rawStr("paystack_edge_function_base_url", "paystackEdgeFunctionBaseUrl"),
            paystackCardPaymentEnabled = obj.optBoolean(
                if (isSnakeCase) "paystack_card_payment_enabled" else "paystackCardPaymentEnabled",
                fallback.paystackCardPaymentEnabled
            ),
            paystackAcceptedCardBrands = str(
                "paystack_accepted_card_brands",
                "paystackAcceptedCardBrands",
                fallback.paystackAcceptedCardBrands.ifBlank { "Mastercard, Verve, Visa" }
            ),
            paystackPreferredChannels = str(
                "paystack_preferred_channels",
                "paystackPreferredChannels",
                fallback.paystackPreferredChannels.ifBlank { "card,bank,bank_transfer,ussd,qr,payattitude" }
            ),
            payOnArrivalMinNaira = obj.optDouble(
                if (isSnakeCase) "pay_on_arrival_min_naira" else "payOnArrivalMinNaira",
                fallback.payOnArrivalMinNaira
            ).takeIf { !it.isNaN() && it >= 0.0 } ?: fallback.payOnArrivalMinNaira,
            payOnArrivalMaxNaira = obj.optDouble(
                if (isSnakeCase) "pay_on_arrival_max_naira" else "payOnArrivalMaxNaira",
                fallback.payOnArrivalMaxNaira
            ).takeIf { !it.isNaN() && it > 0.0 } ?: fallback.payOnArrivalMaxNaira,
            payOnArrivalEligibleZones = str(
                "pay_on_arrival_eligible_zones",
                "payOnArrivalEligibleZones",
                fallback.payOnArrivalEligibleZones
            ),
            vipPackagePriceNaira = obj.optDouble(
                if (isSnakeCase) "vip_package_price_naira" else "vipPackagePriceNaira",
                fallback.vipPackagePriceNaira
            ).takeIf { !it.isNaN() && it >= 0.0 } ?: fallback.vipPackagePriceNaira,
            vipPackageRules = str(
                "vip_package_rules",
                "vipPackageRules",
                fallback.vipPackageRules
            ),
            updatedAt = obj.optLong(if (isSnakeCase) "updated_at" else "updatedAt", 0L)
        )
    }

    suspend fun syncStoreProfileWithCloud(
        localProfile: StoreProfileConfig,
        preferLocal: Boolean = false
    ): Result<StoreProfileConfig> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val ts = System.currentTimeMillis()
            val objectPath = "system/store_profile.json"
            var remoteFromTable: StoreProfileConfig? = null
            var remoteFromStorage: StoreProfileConfig? = null
            var tableReadable = false
            var sawStorageNotFound = false
            var lastNetworkError: Exception? = null

            // 1. Try public.store_profile Postgres table
            try {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/store_profile?id=eq.odiya_main&select=*&limit=1")
                    .addSupabaseAuthHeaders()
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string()?.trim().orEmpty()
                    if (resp.isSuccessful && body.startsWith("[")) {
                        tableReadable = true
                        val arr = JSONArray(body)
                        if (arr.length() > 0) {
                            remoteFromTable = parseStoreProfileJson(arr.getJSONObject(0), isSnakeCase = true, fallback = localProfile)
                        }
                    }
                }
            } catch (e: Exception) {
                lastNetworkError = e
            }

            // 2. Mirror check on Supabase Storage buckets
            val candidates = listOf(
                "$baseUrl/storage/v1/object/public/product-media/$objectPath?t=$ts" to false,
                "$baseUrl/storage/v1/object/public/shop-receipts/$objectPath?t=$ts" to false,
                "$baseUrl/storage/v1/object/product-media/$objectPath?t=$ts" to true,
                "$baseUrl/storage/v1/object/shop-receipts/$objectPath?t=$ts" to true
            )
            for ((url, useAuth) in candidates) {
                try {
                    val rb = Request.Builder().url(url).get()
                    if (useAuth) rb.addSupabaseAuthHeaders()
                    client.newCall(rb.build()).execute().use { resp ->
                        val body = resp.body?.string()?.trim().orEmpty()
                        if (resp.isSuccessful && body.startsWith("{")) {
                            remoteFromStorage = parseStoreProfileJson(JSONObject(body), isSnakeCase = false, fallback = localProfile)
                        } else if (resp.code == 400 || resp.code == 404) {
                            sawStorageNotFound = true
                        }
                    }
                    if (remoteFromStorage != null) break
                } catch (e: Exception) {
                    lastNetworkError = e
                }
            }

            val remote = when {
                remoteFromTable != null && remoteFromStorage != null ->
                    if (remoteFromTable!!.updatedAt >= remoteFromStorage!!.updatedAt) remoteFromTable else remoteFromStorage
                remoteFromTable != null -> remoteFromTable
                else -> remoteFromStorage
            }

            if (remote == null && !tableReadable && !sawStorageNotFound && lastNetworkError != null) {
                return@withContext Result.failure(lastNetworkError!!)
            }

            val localConfigured = hasConfiguredMerchantDetails(localProfile)
            val shouldPushLocal = when {
                preferLocal -> true
                remote == null -> localConfigured
                localProfile.updatedAt > remote.updatedAt && localProfile.updatedAt > 0L -> true
                else -> false
            }

            val effectiveProfile = when {
                shouldPushLocal -> {
                    val stamped = if (localProfile.updatedAt > 0L) localProfile else localProfile.copy(updatedAt = ts)
                    if (remote != null && !preferLocal) {
                        stamped.copy(
                            paystackPublicKey = stamped.paystackPublicKey.ifBlank { remote.paystackPublicKey },
                            paystackEdgeFunctionBaseUrl = stamped.paystackEdgeFunctionBaseUrl.ifBlank { remote.paystackEdgeFunctionBaseUrl },
                            apkDownloadUrl = stamped.apkDownloadUrl.ifBlank { remote.apkDownloadUrl }
                        )
                    } else {
                        stamped
                    }
                }
                remote != null -> {
                    remote.copy(
                        paystackPublicKey = remote.paystackPublicKey.ifBlank { localProfile.paystackPublicKey },
                        apkDownloadUrl = remote.apkDownloadUrl.ifBlank { localProfile.apkDownloadUrl }
                    )
                }
                else -> localProfile
            }

            val needsUpload = shouldPushLocal ||
                (remote != null && (remoteFromTable == null && tableReadable || remoteFromStorage == null))
            if (needsUpload && (hasConfiguredMerchantDetails(effectiveProfile) || preferLocal)) {
                // Push to public.store_profile if table exists
                try {
                    val rowBody = storeProfileToJson(effectiveProfile, isSnakeCase = true)
                        .toString()
                        .toRequestBody("application/json; charset=utf-8".toMediaType())
                    val tableReq = Request.Builder()
                        .url("$baseUrl/rest/v1/store_profile?on_conflict=id")
                        .addSupabaseAuthHeaders()
                        .header("Content-Type", "application/json")
                        .header("Prefer", "resolution=merge-duplicates,return=minimal")
                        .post(rowBody)
                        .build()
                    client.newCall(tableReq).execute().close()
                } catch (_: Exception) {
                }

                // Always mirror to Storage buckets so it works even before table DDL is run
                val jsonBytes = storeProfileToJson(effectiveProfile, isSnakeCase = false)
                    .toString()
                    .toByteArray(Charsets.UTF_8)
                val mediaType = "application/json".toMediaType()
                suspend fun uploadToBucket(bucketId: String): Boolean {
                    return try {
                        val req = Request.Builder()
                            .url("$baseUrl/storage/v1/object/$bucketId/$objectPath")
                            .addSupabaseAuthHeaders()
                            .header("Content-Type", "application/json")
                            .header("x-upsert", "true")
                            .post(jsonBytes.toRequestBody(mediaType))
                            .build()
                        client.newCall(req).execute().use { it.isSuccessful || it.code in 200..201 }
                    } catch (_: Exception) {
                        false
                    }
                }
                if (!uploadToBucket("product-media")) {
                    uploadToBucket("shop-receipts")
                }
            }

            Result.success(effectiveProfile)
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "syncStoreProfileWithCloud failed", e)
            Result.failure(e)
        }
    }

    internal fun forwardedReceiptToJson(entry: ForwardedReceiptLog, isSnakeCase: Boolean): JSONObject = JSONObject().apply {
        put("id", entry.id)
        put(if (isSnakeCase) "order_id" else "orderId", entry.orderId)
        put(if (isSnakeCase) "customer_id" else "customerId", entry.customerId)
        put(if (isSnakeCase) "customer_name" else "customerName", entry.customerName)
        put(if (isSnakeCase) "customer_phone" else "customerPhone", entry.customerPhone)
        put(if (isSnakeCase) "portal_title" else "portalTitle", entry.portalTitle)
        put("format", entry.format)
        put("amount", entry.amount.takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0)
        put(if (isSnakeCase) "account_label" else "accountLabel", entry.accountLabel)
        put(if (isSnakeCase) "payment_reference" else "paymentReference", entry.paymentReference)
        put(if (isSnakeCase) "cloud_document_url" else "cloudDocumentUrl", entry.cloudDocumentUrl)
        put(if (isSnakeCase) "forwarded_at" else "forwardedAt", entry.forwardedAt)
    }

    internal fun parseForwardedReceiptJson(obj: JSONObject, isSnakeCase: Boolean): ForwardedReceiptLog? {
        val id = obj.optCleanString("id").trim()
        val orderId = obj.optCleanString(if (isSnakeCase) "order_id" else "orderId").trim()
        if (id.isBlank() || orderId.isBlank()) return null
        val rawAmt = obj.optDouble("amount", 0.0).takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0
        return ForwardedReceiptLog(
            id = id,
            orderId = orderId,
            customerId = obj.optCleanString(if (isSnakeCase) "customer_id" else "customerId"),
            customerName = obj.optCleanString(if (isSnakeCase) "customer_name" else "customerName"),
            customerPhone = obj.optCleanString(if (isSnakeCase) "customer_phone" else "customerPhone"),
            portalTitle = obj.optCleanString(if (isSnakeCase) "portal_title" else "portalTitle"),
            format = obj.optCleanString("format", "PDF").ifBlank { "PDF" },
            amount = rawAmt,
            accountLabel = obj.optCleanString(if (isSnakeCase) "account_label" else "accountLabel"),
            paymentReference = obj.optCleanString(if (isSnakeCase) "payment_reference" else "paymentReference"),
            cloudDocumentUrl = obj.optCleanString(if (isSnakeCase) "cloud_document_url" else "cloudDocumentUrl"),
            forwardedAt = obj.optLong(if (isSnakeCase) "forwarded_at" else "forwardedAt", System.currentTimeMillis())
        )
    }

    suspend fun syncForwardedReceiptsWithCloud(
        localList: List<ForwardedReceiptLog>,
        preferLocalIds: Set<String> = emptySet()
    ): Result<List<ForwardedReceiptLog>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val ts = System.currentTimeMillis()
            val remoteById = linkedMapOf<String, ForwardedReceiptLog>()
            val tableList = mutableListOf<ForwardedReceiptLog>()
            val storageList = mutableListOf<ForwardedReceiptLog>()
            var tableReadable = false
            var sawStorageNotFound = false
            var remoteJsonRaw: String? = null
            var lastNetworkError: Exception? = null

            // 1. Primary: Read from public.forwarded_receipts Postgres table if available
            try {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/forwarded_receipts?select=*&order=forwarded_at.desc&limit=500")
                    .addSupabaseAuthHeaders()
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string()?.trim().orEmpty()
                    if (resp.isSuccessful && body.startsWith("[")) {
                        tableReadable = true
                        val arr = JSONArray(body)
                        for (i in 0 until arr.length()) {
                            val item = parseForwardedReceiptJson(arr.optJSONObject(i) ?: continue, isSnakeCase = true) ?: continue
                            tableList.add(item)
                            remoteById[item.id] = item
                        }
                    }
                }
            } catch (e: Exception) {
                lastNetworkError = e
            }

            // 2. Mirror: Read system/forwarded_receipts.json from Supabase Storage buckets
            val objectPath = "system/forwarded_receipts.json"
            val candidates = listOf(
                "$baseUrl/storage/v1/object/public/shop-receipts/$objectPath?t=$ts" to false,
                "$baseUrl/storage/v1/object/public/product-media/$objectPath?t=$ts" to false,
                "$baseUrl/storage/v1/object/shop-receipts/$objectPath?t=$ts" to true,
                "$baseUrl/storage/v1/object/product-media/$objectPath?t=$ts" to true
            )
            for ((url, useAuth) in candidates) {
                try {
                    val rb = Request.Builder().url(url).get()
                    if (useAuth) rb.addSupabaseAuthHeaders()
                    client.newCall(rb.build()).execute().use { resp ->
                        val body = resp.body?.string()?.trim().orEmpty()
                        if (resp.isSuccessful && body.startsWith("[")) {
                            remoteJsonRaw = body
                        } else if (resp.code == 400 || resp.code == 404) {
                            sawStorageNotFound = true
                        }
                    }
                    if (remoteJsonRaw != null) break
                } catch (e: Exception) {
                    lastNetworkError = e
                }
            }

            if (!remoteJsonRaw.isNullOrBlank()) {
                try {
                    val arr = JSONArray(remoteJsonRaw)
                    for (i in 0 until arr.length()) {
                        val item = parseForwardedReceiptJson(arr.optJSONObject(i) ?: continue, isSnakeCase = false) ?: continue
                        storageList.add(item)
                        val existing = remoteById[item.id]
                        if (existing == null || (existing.cloudDocumentUrl.isBlank() && item.cloudDocumentUrl.isNotBlank())) {
                            remoteById[item.id] = if (existing == null) item else existing.copy(
                                cloudDocumentUrl = existing.cloudDocumentUrl.ifBlank { item.cloudDocumentUrl },
                                paymentReference = existing.paymentReference.ifBlank { item.paymentReference }
                            )
                        }
                    }
                } catch (e: Exception) {
                    Log.w("SupabaseSyncService", "Failed parsing remote forwarded_receipts.json", e)
                }
            }

            if (!tableReadable && remoteJsonRaw == null && !sawStorageNotFound && lastNetworkError != null) {
                return@withContext Result.failure(lastNetworkError!!)
            }

            // 3. Deterministic merge by id preserving http cloudDocumentUrl
            val mergedById = linkedMapOf<String, ForwardedReceiptLog>()
            remoteById.values.forEach { mergedById[it.id] = it }
            localList.forEach { local ->
                val remote = mergedById[local.id]
                if (remote == null) {
                    mergedById[local.id] = local
                } else {
                    val primary = if (local.id in preferLocalIds || (local.cloudDocumentUrl.startsWith("http") && !remote.cloudDocumentUrl.startsWith("http"))) local else remote
                    val secondary = if (primary === local) remote else local
                    mergedById[local.id] = primary.copy(
                        cloudDocumentUrl = primary.cloudDocumentUrl.ifBlank { secondary.cloudDocumentUrl },
                        paymentReference = primary.paymentReference.ifBlank { secondary.paymentReference },
                        accountLabel = primary.accountLabel.ifBlank { secondary.accountLabel },
                        customerId = primary.customerId.ifBlank { secondary.customerId },
                        customerPhone = primary.customerPhone.ifBlank { secondary.customerPhone }
                    )
                }
            }
            val merged = mergedById.values.sortedByDescending { it.forwardedAt }.take(400)

            val needsTablePush = merged.isNotEmpty() && (
                preferLocalIds.isNotEmpty() ||
                    merged.any { m -> tableList.none { it == m } }
                )
            val needsStoragePush = merged.isNotEmpty() && (
                remoteJsonRaw == null ||
                    preferLocalIds.isNotEmpty() ||
                    merged.size != storageList.size ||
                    merged != storageList
                )

            if (needsTablePush && tableReadable) {
                try {
                    val rows = JSONArray()
                    merged.forEach { rows.put(forwardedReceiptToJson(it, isSnakeCase = true)) }
                    val req = Request.Builder()
                        .url("$baseUrl/rest/v1/forwarded_receipts?on_conflict=id")
                        .addSupabaseAuthHeaders()
                        .header("Content-Type", "application/json")
                        .header("Prefer", "resolution=merge-duplicates,return=minimal")
                        .post(rows.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    client.newCall(req).execute().close()
                } catch (_: Exception) {
                }
            }

            if (needsStoragePush) {
                val arr = JSONArray()
                merged.forEach { arr.put(forwardedReceiptToJson(it, isSnakeCase = false)) }
                val bytes = arr.toString().toByteArray(Charsets.UTF_8)
                val mediaType = "application/json".toMediaType()
                suspend fun uploadToBucket(bucketId: String): Boolean {
                    return try {
                        val req = Request.Builder()
                            .url("$baseUrl/storage/v1/object/$bucketId/$objectPath")
                            .addSupabaseAuthHeaders()
                            .header("Content-Type", "application/json")
                            .header("x-upsert", "true")
                            .post(bytes.toRequestBody(mediaType))
                            .build()
                        client.newCall(req).execute().use { it.isSuccessful || it.code in 200..201 }
                    } catch (_: Exception) {
                        false
                    }
                }
                if (!uploadToBucket("shop-receipts")) {
                    uploadToBucket("product-media")
                }
            }

            Result.success(merged)
        } catch (e: Exception) {
            Log.e("SupabaseSyncService", "syncForwardedReceiptsWithCloud failed", e)
            Result.failure(e)
        }
    }

    private fun pushDtoToJson(item: SupabasePushNotificationDto, isSnakeCase: Boolean): JSONObject {
        return JSONObject().apply {
            put("id", item.id)
            put(if (isSnakeCase) "target_customer_id" else "targetCustomerId", item.targetCustomerId)
            put(if (isSnakeCase) "target_phone" else "targetPhone", item.targetPhone)
            put(if (isSnakeCase) "target_email" else "targetEmail", item.targetEmail)
            put("audience", item.audience)
            put("category", item.category)
            put("title", item.title)
            put("body", item.body)
            put(if (isSnakeCase) "reference_id" else "referenceId", item.referenceId)
            put(if (isSnakeCase) "dedup_key" else "dedupKey", item.dedupKey)
            put(if (isSnakeCase) "created_at" else "createdAt", item.createdAt)
        }
    }

    private fun parsePushDtoJson(obj: JSONObject, isSnakeCase: Boolean): SupabasePushNotificationDto? {
        val id = obj.optString("id", "").trim()
        val title = obj.optString("title", "").trim()
        if (title.isBlank()) return null
        val createdKey = if (isSnakeCase) "created_at" else "createdAt"
        val created = obj.optLong(createdKey, 0L).takeIf { it > 0L }
            ?: obj.optString(createdKey, "").toLongOrNull()
            ?: System.currentTimeMillis()
        return SupabasePushNotificationDto(
            id = id.ifBlank { "push_${title.hashCode()}_$created" },
            targetCustomerId = obj.optString(if (isSnakeCase) "target_customer_id" else "targetCustomerId", ""),
            targetPhone = obj.optString(if (isSnakeCase) "target_phone" else "targetPhone", ""),
            targetEmail = obj.optString(if (isSnakeCase) "target_email" else "targetEmail", ""),
            audience = obj.optString("audience", "ALL"),
            category = obj.optString("category", "GENERAL"),
            title = title,
            body = obj.optString("body", ""),
            referenceId = obj.optString(if (isSnakeCase) "reference_id" else "referenceId", ""),
            dedupKey = obj.optString(if (isSnakeCase) "dedup_key" else "dedupKey", ""),
            createdAt = created
        )
    }

    suspend fun pushNotificationToCloud(notification: SupabasePushNotificationDto): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        val baseUrl = cleanUrl(config.url)
        var anySuccess = false

        // 1. Primary: Insert into Postgres public.customer_notifications (triggers Supabase Realtime postgres_changes)
        try {
            val rowJson = pushDtoToJson(notification, isSnakeCase = true).toString()
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/customer_notifications?on_conflict=id")
                .addSupabaseAuthHeaders()
                .header("Content-Type", "application/json")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(rowJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful || resp.code in 200..204) {
                    anySuccess = true
                }
            }
        } catch (e: Exception) {
            Log.w("SupabaseSyncService", "customer_notifications insert fallback: ${e.message}")
        }

        // 2. Mirror: Append to system/customer_notifications_feed.json in Supabase Storage
        try {
            val existing = fetchStoragePushFeed(baseUrl).getOrDefault(emptyList())
            val merged = (listOf(notification) + existing.filterNot {
                it.id == notification.id || (notification.dedupKey.isNotBlank() && it.dedupKey == notification.dedupKey)
            }).sortedByDescending { it.createdAt }.take(100)
            val arr = JSONArray()
            merged.forEach { arr.put(pushDtoToJson(it, isSnakeCase = false)) }
            val bytes = arr.toString().toByteArray(Charsets.UTF_8)
            val mediaType = "application/json".toMediaType()
            for (bucket in listOf("product-media", "shop-receipts")) {
                try {
                    val req = Request.Builder()
                        .url("$baseUrl/storage/v1/object/$bucket/system/customer_notifications_feed.json")
                        .addSupabaseAuthHeaders()
                        .header("Content-Type", "application/json")
                        .header("x-upsert", "true")
                        .post(bytes.toRequestBody(mediaType))
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful || resp.code in 200..201) {
                            anySuccess = true
                        }
                    }
                    if (anySuccess) break
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }

        Result.success(anySuccess)
    }

    private fun fetchStoragePushFeed(baseUrl: String): Result<List<SupabasePushNotificationDto>> {
        val ts = System.currentTimeMillis()
        val objectPath = "system/customer_notifications_feed.json"
        val candidates = listOf(
            "$baseUrl/storage/v1/object/public/product-media/$objectPath?t=$ts" to false,
            "$baseUrl/storage/v1/object/public/shop-receipts/$objectPath?t=$ts" to false,
            "$baseUrl/storage/v1/object/product-media/$objectPath?t=$ts" to true,
            "$baseUrl/storage/v1/object/shop-receipts/$objectPath?t=$ts" to true
        )
        for ((url, useAuth) in candidates) {
            try {
                val rb = Request.Builder().url(url).get()
                if (useAuth) rb.addSupabaseAuthHeaders()
                client.newCall(rb.build()).execute().use { resp ->
                    val body = resp.body?.string()?.trim().orEmpty()
                    if (resp.isSuccessful && body.startsWith("[")) {
                        val arr = JSONArray(body)
                        val list = (0 until arr.length()).mapNotNull { i ->
                            parsePushDtoJson(arr.optJSONObject(i) ?: return@mapNotNull null, isSnakeCase = false)
                        }
                        return Result.success(list)
                    }
                }
            } catch (_: Exception) {
            }
        }
        return Result.success(emptyList())
    }

    suspend fun fetchNotificationsFromCloud(sinceMillis: Long = 0L): Result<List<SupabasePushNotificationDto>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        val baseUrl = cleanUrl(config.url)
        val mergedById = linkedMapOf<String, SupabasePushNotificationDto>()

        // 1. Primary: Read from public.customer_notifications
        try {
            val sinceFilter = if (sinceMillis > 0L) "&created_at=gte.$sinceMillis" else ""
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/customer_notifications?select=*&order=created_at.desc&limit=100$sinceFilter")
                .addSupabaseAuthHeaders()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string()?.trim().orEmpty()
                if (resp.isSuccessful && body.startsWith("[")) {
                    val arr = JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val item = parsePushDtoJson(arr.optJSONObject(i) ?: continue, isSnakeCase = true) ?: continue
                        mergedById[item.id] = item
                    }
                }
            }
        } catch (_: Exception) {
        }

        // 2. Fallback/Mirror: Read from Storage JSON feed
        fetchStoragePushFeed(baseUrl).getOrDefault(emptyList()).forEach { item ->
            if (sinceMillis <= 0L || item.createdAt >= sinceMillis) {
                mergedById.putIfAbsent(item.id, item)
            }
        }

        Result.success(mergedById.values.sortedByDescending { it.createdAt })
    }

    /**
     * Checks live Supabase `orders` + `paystack_transactions` tables to determine whether
     * Paystack / Bank webhook / Admin has genuinely confirmed that Shoppapp's account was credited.
     * Returns Triple(isConfirmedCredited, resolvedStatusLabel, resolvedReference).
     */
    suspend fun verifyOrderCreditStatusInCloud(
        orderId: String,
        paymentReference: String
    ): Result<Triple<Boolean, String, String>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) {
            return@withContext Result.failure(Exception(validationErr))
        }
        val baseUrl = cleanUrl(config.url)
        try {
            // 1. Check `paystack_transactions` by reference or order_id
            val cleanRef = paymentReference.trim()
            val cleanOrderId = orderId.trim()
            if (cleanRef.isNotBlank()) {
                val url = "$baseUrl/rest/v1/paystack_transactions?reference=eq.${java.net.URLEncoder.encode(cleanRef, "UTF-8")}&select=status,reference,channel&limit=1"
                val req = Request.Builder().url(url).addSupabaseAuthHeaders().get().build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string()?.trim().orEmpty()
                    if (resp.isSuccessful && body.startsWith("[")) {
                        val arr = JSONArray(body)
                        if (arr.length() > 0) {
                            val row = arr.getJSONObject(0)
                            val st = row.optString("status", "").lowercase()
                            if (st == "success") {
                                return@withContext Result.success(Triple(true, "paid", cleanRef))
                            }
                            if (st in setOf("failed", "reversed", "abandoned")) {
                                return@withContext Result.success(Triple(false, st, cleanRef))
                            }
                        }
                    }
                }
            }
            // 2. Check `orders` table by order_id
            if (cleanOrderId.isNotBlank()) {
                val url = "$baseUrl/rest/v1/orders?order_id=eq.${java.net.URLEncoder.encode(cleanOrderId, "UTF-8")}&select=status,payment_status,payment_reference,verification_note&limit=1"
                val req = Request.Builder().url(url).addSupabaseAuthHeaders().get().build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string()?.trim().orEmpty()
                    if (resp.isSuccessful && body.startsWith("[")) {
                        val arr = JSONArray(body)
                        if (arr.length() > 0) {
                            val row = arr.getJSONObject(0)
                            val payStatus = row.optString("payment_status", "").lowercase()
                            val ordStatus = row.optString("status", "").uppercase()
                            val note = row.optString("verification_note", "")
                            val refOut = row.optString("payment_reference", cleanRef).ifBlank { cleanRef }
                            val isPaid = payStatus == "paid" ||
                                ordStatus in setOf("CONFIRMED", "VERIFIED", "OUT_FOR_DELIVERY", "DELIVERED") ||
                                note.contains("ORDER & PAYMENT CONFIRMED", ignoreCase = true) ||
                                note.contains("ODIYA Credited", ignoreCase = true) ||
                                note.contains("Paystack Verified", ignoreCase = true)
                            if (isPaid) {
                                return@withContext Result.success(Triple(true, "paid", refOut))
                            }
                            if (payStatus in setOf("failed", "reversed")) {
                                return@withContext Result.success(Triple(false, payStatus, refOut))
                            }
                        }
                    }
                }
            }
            Result.success(Triple(false, "pending", cleanRef))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertSavedPaymentCardToCloud(card: com.example.data.model.SavedPaymentCard): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val payload = JSONObject().apply {
                put("id", card.id)
                put("customer_id", card.customerId)
                put("customer_email", card.customerEmail)
                put("customer_phone", card.customerPhone)
                put("authorization_code", card.authorizationCode)
                put("card_brand", card.cardBrand)
                put("last4", card.last4)
                put("exp_month", card.expMonth)
                put("exp_year", card.expYear)
                put("bank_name", card.bankName)
                put("signature", card.signature)
                put("is_default", card.isDefault)
                put("created_at", card.createdAt)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/saved_payment_cards?on_conflict=id")
                .addSupabaseAuthHeaders()
                .header("Content-Type", "application/json")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp -> Result.success(resp.isSuccessful) }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSavedPaymentCardFromCloud(cardId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/saved_payment_cards?id=eq.${java.net.URLEncoder.encode(cardId, "UTF-8")}")
                .addSupabaseAuthHeaders()
                .delete()
                .build()
            client.newCall(req).execute().use { resp -> Result.success(resp.isSuccessful) }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchSavedPaymentCardsFromCloud(customerId: String, customerPhone: String): Result<List<com.example.data.model.SavedPaymentCard>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val filter = when {
                customerId.isNotBlank() && customerPhone.isNotBlank() ->
                    "or=(customer_id.eq.${java.net.URLEncoder.encode(customerId, "UTF-8")},customer_phone.eq.${java.net.URLEncoder.encode(customerPhone, "UTF-8")})&"
                customerId.isNotBlank() ->
                    "customer_id=eq.${java.net.URLEncoder.encode(customerId, "UTF-8")}&"
                else -> ""
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/saved_payment_cards?${filter}select=*&order=created_at.desc&limit=20")
                .addSupabaseAuthHeaders()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful || !body.startsWith("[")) return@withContext Result.success(emptyList())
                val arr = JSONArray(body)
                val list = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val code = o.optString("authorization_code", "")
                    val l4 = o.optString("last4", "")
                    if (code.isBlank() || l4.isBlank()) return@mapNotNull null
                    com.example.data.model.SavedPaymentCard(
                        id = o.optString("id"),
                        customerId = o.optString("customer_id"),
                        customerEmail = o.optString("customer_email"),
                        customerPhone = o.optString("customer_phone"),
                        authorizationCode = code,
                        cardBrand = o.optString("card_brand", "Card"),
                        last4 = l4,
                        expMonth = o.optString("exp_month", ""),
                        expYear = o.optString("exp_year", ""),
                        bankName = o.optString("bank_name", ""),
                        signature = o.optString("signature", ""),
                        isDefault = o.optBoolean("is_default", false),
                        createdAt = o.optLong("created_at", System.currentTimeMillis())
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertEscrowEntryToCloud(entry: com.example.data.model.EscrowLedgerEntry): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val payload = JSONObject().apply {
                put("id", entry.id)
                put("order_id", entry.orderId)
                put("customer_id", entry.customerId)
                put("customer_phone", entry.customerPhone)
                put("partner_id", entry.partnerId)
                put("partner_name", entry.partnerName)
                put("gross_amount", entry.grossAmount)
                put("platform_fee_amount", entry.platformFeeAmount)
                put("vendor_payout_amount", entry.vendorPayoutAmount)
                put("payment_reference", entry.paymentReference)
                put("payment_mode", entry.paymentMode)
                put("cashless_state", entry.cashlessState.dbValue)
                put("status", entry.status.name)
                put("held_at", entry.heldAt)
                if (entry.deliveredAt > 0L) put("delivered_at", entry.deliveredAt)
                if (entry.otpVerifiedAt > 0L) put("otp_verified_at", entry.otpVerifiedAt)
                if (entry.otpGpsCoords.isNotBlank()) put("otp_gps_coords", entry.otpGpsCoords)
                put("release_after_at", entry.releaseAfterAt)
                put("released_at", entry.releasedAt)
                put("refunded_at", entry.refundedAt)
                put("note", entry.note)
                if (entry.partnerSplits.isNotEmpty()) {
                    put("partner_splits_json", com.example.data.model.PartnerOrderSplit.listToJsonString(entry.partnerSplits))
                }
            }
            fun executePost(jsonObj: JSONObject): Pair<Int, String> {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/escrow_ledger?on_conflict=order_id")
                    .addSupabaseAuthHeaders()
                    .header("Content-Type", "application/json")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(jsonObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                return client.newCall(req).execute().use { resp -> resp.code to (resp.body?.string() ?: "") }
            }
            var (code, respBody) = executePost(payload)
            var retries = 0
            while (code == 400 && respBody.contains("PGRST204") && retries < 8) {
                retries++
                val missingCol = Regex("Could not find the '([^']+)' column").find(respBody)?.groupValues?.getOrNull(1)
                if (!missingCol.isNullOrBlank() && payload.has(missingCol)) {
                    payload.remove(missingCol)
                    val next = executePost(payload)
                    code = next.first
                    respBody = next.second
                } else {
                    break
                }
            }
            Result.success(code in 200..299)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchEscrowLedgerFromCloud(): Result<List<com.example.data.model.EscrowLedgerEntry>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/escrow_ledger?select=*&order=held_at.desc&limit=250")
                .addSupabaseAuthHeaders()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("Escrow ledger fetch HTTP ${resp.code}"))
                }
                if (!body.startsWith("[")) return@withContext Result.success(emptyList())
                val arr = JSONArray(body)
                val list = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val orderId = o.optString("order_id", "").trim()
                    if (orderId.isBlank()) return@mapNotNull null
                    val rawStatus = o.optString("status", "HELD").trim()
                    val status = com.example.data.model.EscrowStatus.entries.firstOrNull {
                        it.name.equals(rawStatus, ignoreCase = true)
                    } ?: com.example.data.model.EscrowStatus.HELD
                    val rawCashlessState = o.optString("cashless_state", "").trim()
                    val cashlessState = if (rawCashlessState.isNotBlank()) {
                        com.example.data.model.CashlessEscrowState.fromDb(rawCashlessState)
                    } else {
                        when (status) {
                            com.example.data.model.EscrowStatus.RELEASED -> com.example.data.model.CashlessEscrowState.RELEASED
                            com.example.data.model.EscrowStatus.REFUNDED -> com.example.data.model.CashlessEscrowState.REFUNDED
                            com.example.data.model.EscrowStatus.DISPUTED -> com.example.data.model.CashlessEscrowState.DISPUTED_HOLD
                            com.example.data.model.EscrowStatus.DELIVERY_CONFIRMED -> com.example.data.model.CashlessEscrowState.IN_ESCROW_1HR_INSPECTION
                            com.example.data.model.EscrowStatus.HELD -> com.example.data.model.CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY
                            com.example.data.model.EscrowStatus.NONE -> com.example.data.model.CashlessEscrowState.UNPAID
                        }
                    }
                    com.example.data.model.EscrowLedgerEntry(
                        id = o.optString("id", "ESC-$orderId").ifBlank { "ESC-$orderId" },
                        orderId = orderId,
                        customerId = o.optString("customer_id", ""),
                        customerPhone = o.optString("customer_phone", ""),
                        partnerId = o.optString("partner_id", ""),
                        partnerName = o.optString("partner_name", ""),
                        grossAmount = o.optDouble("gross_amount", 0.0),
                        platformFeeAmount = o.optDouble("platform_fee_amount", 0.0),
                        vendorPayoutAmount = o.optDouble("vendor_payout_amount", 0.0),
                        paymentReference = o.optString("payment_reference", ""),
                        paymentMode = o.optString("payment_mode", com.example.data.model.CashlessPaymentMode.ONLINE_ONE_TIME_ACCOUNT.name),
                        cashlessState = cashlessState,
                        status = status,
                        heldAt = o.optLong("held_at", System.currentTimeMillis()),
                        deliveredAt = o.optLong("delivered_at", 0L),
                        otpVerifiedAt = o.optLong("otp_verified_at", 0L),
                        otpGpsCoords = o.optString("otp_gps_coords", ""),
                        releaseAfterAt = o.optLong("release_after_at", 0L),
                        releasedAt = o.optLong("released_at", 0L),
                        refundedAt = o.optLong("refunded_at", 0L),
                        note = o.optString("note", ""),
                        partnerSplits = com.example.data.model.PartnerOrderSplit.listFromJsonString(
                            o.optString("partner_splits_json", "")
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun callSupabaseRpc(fnName: String, params: JSONObject): Result<JSONObject> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/$fnName")
                .addSupabaseAuthHeaders()
                .header("Content-Type", "application/json")
                .post(params.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("RPC $fnName HTTP ${resp.code}: $raw"))
                }
                val json = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                Result.success(json)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncWalletStateToCloud(
        wallet: com.example.data.model.UserWallet,
        latestTx: com.example.data.model.WalletTransaction? = null
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val wPayload = JSONObject().apply {
                put("customer_id", wallet.customerId)
                put("customer_email", wallet.customerEmail)
                put("customer_phone", wallet.customerPhone)
                put("balance_naira", wallet.balanceNaira)
                put("locked_escrow_naira", wallet.lockedEscrowNaira)
                put("updated_at", wallet.updatedAt)
            }
            val wReq = Request.Builder()
                .url("$baseUrl/rest/v1/user_wallets?on_conflict=customer_id")
                .addSupabaseAuthHeaders()
                .header("Content-Type", "application/json")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(wPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(wReq).execute().close()

            if (latestTx != null) {
                val txPayload = JSONObject().apply {
                    put("id", latestTx.id)
                    put("customer_id", latestTx.customerId)
                    put("order_id", latestTx.orderId)
                    put("type", latestTx.type.name)
                    put("amount_naira", latestTx.amountNaira)
                    put("reference", latestTx.reference)
                    put("status", latestTx.status)
                    put("bank_name", latestTx.bankName)
                    put("account_number", latestTx.accountNumber)
                    put("account_name", latestTx.accountName)
                    put("note", latestTx.note)
                    put("created_at", latestTx.createdAt)
                }
                val txReq = Request.Builder()
                    .url("$baseUrl/rest/v1/wallet_transactions?on_conflict=id")
                    .addSupabaseAuthHeaders()
                    .header("Content-Type", "application/json")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(txPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(txReq).execute().close()
            }
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchCashlessEscrowTransactionsFromCloud(): Result<List<com.example.data.model.EscrowLedgerEntry>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/escrow_transactions?select=*&order=created_at.desc&limit=250")
                .addSupabaseAuthHeaders()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful || !body.startsWith("[")) {
                    return@withContext Result.success(emptyList())
                }
                val arr = JSONArray(body)
                val list = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val orderId = o.optString("order_id", "").trim()
                    if (orderId.isBlank()) return@mapNotNull null
                    val state = com.example.data.model.CashlessEscrowState.fromDb(o.optString("escrow_status", "unpaid"))
                    val mappedStatus = when (state) {
                        com.example.data.model.CashlessEscrowState.UNPAID -> com.example.data.model.EscrowStatus.NONE
                        com.example.data.model.CashlessEscrowState.IN_ESCROW_AWAITING_DELIVERY -> com.example.data.model.EscrowStatus.HELD
                        com.example.data.model.CashlessEscrowState.IN_ESCROW_1HR_INSPECTION -> com.example.data.model.EscrowStatus.DELIVERY_CONFIRMED
                        com.example.data.model.CashlessEscrowState.RELEASED -> com.example.data.model.EscrowStatus.RELEASED
                        com.example.data.model.CashlessEscrowState.DISPUTED_HOLD -> com.example.data.model.EscrowStatus.DISPUTED
                        com.example.data.model.CashlessEscrowState.REFUNDED -> com.example.data.model.EscrowStatus.REFUNDED
                    }
                    fun parseIsoMs(rawIso: String?): Long {
                        val s = rawIso?.trim().orEmpty()
                        if (s.isBlank() || s == "null") return 0L
                        return runCatching { java.time.Instant.parse(s).toEpochMilli() }.getOrDefault(0L)
                    }
                    val amountNaira = o.optLong("amount_kobo", 0L) / 100.0
                    val adminNaira = o.optLong("admin_split_kobo", 0L) / 100.0
                    val partnerNaira = o.optLong("partner_split_kobo", 0L) / 100.0
                    com.example.data.model.EscrowLedgerEntry(
                        id = o.optString("id", "ESCTX-$orderId"),
                        orderId = orderId,
                        customerId = o.optString("customer_id", ""),
                        customerPhone = o.optString("customer_phone", ""),
                        partnerId = o.optString("partner_id", ""),
                        partnerName = o.optString("partner_name", ""),
                        grossAmount = amountNaira,
                        platformFeeAmount = adminNaira,
                        vendorPayoutAmount = partnerNaira,
                        paymentReference = o.optString("paystack_reference", ""),
                        paymentMode = o.optString("payment_mode", "ONLINE_ONE_TIME_ACCOUNT"),
                        cashlessState = state,
                        status = mappedStatus,
                        heldAt = parseIsoMs(o.optString("created_at")).takeIf { it > 0L } ?: System.currentTimeMillis(),
                        deliveredAt = parseIsoMs(o.optString("delivered_at")),
                        otpVerifiedAt = parseIsoMs(o.optString("otp_verified_at")),
                        otpGpsCoords = o.optString("otp_gps_coords", ""),
                        releaseAfterAt = parseIsoMs(o.optString("escrow_expires_at")),
                        releasedAt = parseIsoMs(o.optString("released_at")),
                        refundedAt = parseIsoMs(o.optString("refunded_at")),
                        disputeFlag = o.optBoolean("dispute_flag", false),
                        disputeCategory = o.optString("dispute_category", ""),
                        disputePhotoUri = o.optString("dispute_photo_url", ""),
                        note = o.optString("note", ""),
                        partnerSplits = com.example.data.model.PartnerOrderSplit.listFromJsonString(
                            o.optString("partner_splits_json", "")
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchPartnerSubaccountsFromCloud(): Result<List<com.example.data.model.PartnerSubaccountRule>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/partner_subaccounts?select=*&order=business_name.asc&limit=150")
                .addSupabaseAuthHeaders()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful || !body.startsWith("[")) return@withContext Result.success(emptyList())
                val arr = JSONArray(body)
                val list = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val pid = o.optString("partner_id", "").trim()
                    if (pid.isBlank()) return@mapNotNull null
                    com.example.data.model.PartnerSubaccountRule(
                        partnerId = pid,
                        businessName = o.optString("business_name", pid),
                        subaccountCode = o.optString("subaccount_code", ""),
                        recipientCode = o.optString("recipient_code", ""),
                        bankName = o.optString("bank_name", ""),
                        bankCode = o.optString("bank_code", ""),
                        accountNumber = o.optString("account_number", ""),
                        splitType = o.optString("split_type", "percentage"),
                        splitValue = o.optDouble("split_value", 85.0),
                        adminFeePercent = o.optDouble("admin_fee_percent", 15.0),
                        isActive = o.optBoolean("is_active", true)
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertPartnerSubaccountToCloud(rule: com.example.data.model.PartnerSubaccountRule): Result<Boolean> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val payload = JSONObject().apply {
                put("partner_id", rule.partnerId)
                put("business_name", rule.businessName)
                put("subaccount_code", rule.subaccountCode)
                put("recipient_code", rule.recipientCode)
                put("bank_name", rule.bankName)
                put("bank_code", rule.bankCode)
                put("account_number", rule.accountNumber)
                put("split_type", rule.splitType)
                put("split_value", rule.splitValue)
                put("admin_fee_percent", rule.adminFeePercent)
                put("is_active", rule.isActive)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/partner_subaccounts?on_conflict=partner_id")
                .addSupabaseAuthHeaders()
                .header("Content-Type", "application/json")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp -> Result.success(resp.isSuccessful) }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchEscrowPayoutsFromCloud(): Result<List<com.example.data.model.EscrowPayoutRecord>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/escrow_payouts?select=*&order=created_at.desc&limit=250")
                .addSupabaseAuthHeaders()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful || !body.startsWith("[")) return@withContext Result.success(emptyList())
                val arr = JSONArray(body)
                val list = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("id", "").trim()
                    if (id.isBlank()) return@mapNotNull null
                    com.example.data.model.EscrowPayoutRecord(
                        id = id,
                        payoutKey = o.optString("payout_key", id),
                        orderId = o.optString("order_id", ""),
                        recipientType = o.optString("recipient_type", "ADMIN"),
                        partnerId = o.optString("partner_id", ""),
                        recipientCode = o.optString("recipient_code", ""),
                        subaccountCode = o.optString("subaccount_code", ""),
                        amountNaira = o.optLong("amount_kobo", 0L) / 100.0,
                        paystackTransferRef = o.optString("paystack_transfer_ref", ""),
                        status = o.optString("status", "success"),
                        triggerSource = o.optString("trigger_source", "cron")
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertEscrowPayoutsToCloud(payouts: List<com.example.data.model.EscrowPayoutRecord>): Result<Boolean> = withContext(Dispatchers.IO) {
        if (payouts.isEmpty()) return@withContext Result.success(true)
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val arr = JSONArray()
            payouts.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("payout_key", p.payoutKey)
                    put("order_id", p.orderId)
                    put("recipient_type", p.recipientType)
                    put("partner_id", p.partnerId)
                    put("partner_name", p.partnerName)
                    put("recipient_code", p.recipientCode)
                    put("subaccount_code", p.subaccountCode)
                    put("amount_kobo", Math.round(p.amountNaira * 100.0).coerceAtLeast(0L))
                    put("paystack_transfer_ref", p.paystackTransferRef)
                    put("status", p.status)
                    put("trigger_source", p.triggerSource)
                })
            }
            fun postArr(payloadArr: JSONArray): Pair<Int, String> {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/escrow_payouts?on_conflict=payout_key")
                    .addSupabaseAuthHeaders()
                    .header("Content-Type", "application/json")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(payloadArr.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                return client.newCall(req).execute().use { resp -> resp.code to (resp.body?.string() ?: "") }
            }
            var (code, respBody) = postArr(arr)
            var retries = 0
            while (code == 400 && respBody.contains("PGRST204") && retries < 4) {
                retries++
                val missingCol = Regex("Could not find the '([^']+)' column").find(respBody)?.groupValues?.getOrNull(1)
                if (!missingCol.isNullOrBlank()) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.remove(missingCol)
                    }
                    val next = postArr(arr)
                    code = next.first
                    respBody = next.second
                } else {
                    break
                }
            }
            Result.success(code in 200..299)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAuditLogsFromCloud(): Result<List<com.example.data.model.EscrowAuditLogEntry>> = withContext(Dispatchers.IO) {
        val validationErr = validateCredentialsBeforeRequest()
        if (validationErr != null) return@withContext Result.failure(Exception(validationErr))
        val baseUrl = cleanUrl(config.url)
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/audit_logs?select=*&order=created_at.desc&limit=150")
                .addSupabaseAuthHeaders()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful || !body.startsWith("[")) return@withContext Result.success(emptyList())
                val arr = JSONArray(body)
                val list = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("id", "").trim()
                    if (id.isBlank()) return@mapNotNull null
                    com.example.data.model.EscrowAuditLogEntry(
                        id = id,
                        orderId = o.optString("order_id", ""),
                        actorRole = o.optString("actor_role", "SYSTEM"),
                        actorId = o.optString("actor_id", ""),
                        action = o.optString("action", ""),
                        summary = o.optJSONObject("details_json")?.toString().orEmpty()
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reserveCartItemAtomicRpc(
        productId: String,
        variantKey: String,
        quantity: Int,
        sessionOrUser: String,
        ttlMinutes: Int = 15
    ): Result<com.example.data.model.CartReservationLock> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) {
            return@withContext Result.failure(Exception("Supabase not configured"))
        }
        try {
            val baseUrl = cleanUrl(config.url)
            val payload = JSONObject().apply {
                put("p_product_id", productId)
                put("p_variant_key", variantKey)
                put("p_quantity", quantity)
                put("p_session_or_user", sessionOrUser)
                put("p_ttl_minutes", ttlMinutes)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/reserve_cart_item_atomic")
                .addSupabaseAuthHeaders()
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("RPC reserve_cart_item_atomic HTTP ${resp.code}: $raw"))
                }
                val json = runCatching { JSONObject(raw) }.getOrNull()
                    ?: return@withContext Result.failure(Exception("Invalid RPC response"))
                if (!json.optBoolean("ok", false)) {
                    val msg = json.optString("message", "Currently Reserved in Another Cart")
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val expiresStr = json.optString("reservation_expires_at", "")
                val expiresMs = runCatching {
                    java.time.Instant.parse(expiresStr).toEpochMilli()
                }.getOrDefault(System.currentTimeMillis() + ttlMinutes * 60_000L)
                Result.success(
                    com.example.data.model.CartReservationLock(
                        lockId = json.optString("lock_id", "LOCK-$productId"),
                        productId = productId,
                        variantKey = variantKey,
                        quantity = json.optInt("quantity", quantity),
                        reservedBySessionOrUser = sessionOrUser,
                        reservationExpiresAtMs = expiresMs
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun releaseCartReservationRpc(
        productId: String,
        variantKey: String,
        sessionOrUser: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) return@withContext Result.success(true)
        try {
            val baseUrl = cleanUrl(config.url)
            val payload = JSONObject().apply {
                put("p_product_id", productId)
                put("p_variant_key", variantKey)
                put("p_session_or_user", sessionOrUser)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/release_cart_reservation")
                .addSupabaseAuthHeaders()
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                Result.success(resp.isSuccessful)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun transferGuestCartLocksToUserRpc(
        guestSessionId: String,
        customerId: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) return@withContext Result.success(true)
        try {
            val baseUrl = cleanUrl(config.url)
            val payload = JSONObject().apply {
                put("p_guest_session_id", guestSessionId)
                put("p_customer_id", customerId)
            }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/transfer_guest_cart_locks_to_user")
                .addSupabaseAuthHeaders()
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                Result.success(resp.isSuccessful)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchActiveCartReservations(): Result<List<com.example.data.model.CartReservationLock>> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) return@withContext Result.success(emptyList())
        try {
            val baseUrl = cleanUrl(config.url)
            val nowIso = toIsoTimestamp(System.currentTimeMillis())
            val encodedNow = java.net.URLEncoder.encode(nowIso, "UTF-8")
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/cart_reservations?select=*&reservation_expires_at=gt.$encodedNow&limit=300")
                .addSupabaseAuthHeaders()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful || !raw.startsWith("[")) return@withContext Result.success(emptyList())
                val arr = JSONArray(raw)
                val list = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val pid = o.optString("product_id", "").trim()
                    if (pid.isBlank()) return@mapNotNull null
                    val expIso = o.optString("reservation_expires_at", "")
                    val expMs = runCatching { java.time.Instant.parse(expIso).toEpochMilli() }.getOrDefault(0L)
                    if (expMs <= System.currentTimeMillis()) return@mapNotNull null
                    com.example.data.model.CartReservationLock(
                        lockId = o.optString("lock_id", ""),
                        productId = pid,
                        variantKey = o.optString("variant_key", ""),
                        quantity = o.optInt("quantity", 1).coerceAtLeast(1),
                        reservedBySessionOrUser = o.optString("reserved_by_session_or_user", ""),
                        reservationExpiresAtMs = expMs
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestCustomerAccountDeletionRpc(customerId: String): Result<Pair<Boolean, String>> = withContext(Dispatchers.IO) {
        if (isPlaceholderConfig()) return@withContext Result.success(true to "Deleted locally.")
        try {
            val baseUrl = cleanUrl(config.url)
            val payload = JSONObject().apply { put("p_customer_id", customerId) }
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/request_customer_account_deletion")
                .addSupabaseAuthHeaders()
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string()?.trim().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("Account deletion RPC HTTP ${resp.code}: $raw"))
                }
                val json = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
                val allowed = json.optBoolean("allowed", false)
                val msg = json.optString("message", if (allowed) "Account deleted." else "Account deletion blocked.")
                Result.success(allowed to msg)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
