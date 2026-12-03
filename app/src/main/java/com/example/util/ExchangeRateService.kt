package com.example.util

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

data class UsdNgnExchangeSnapshot(
    val rateNgnPerUsd: Double,
    val source: String,
    val fetchedAtMillis: Long,
    val gbpPerUsd: Double = 0.79,
    val eurPerUsd: Double = 0.92,
    val cadPerUsd: Double = 1.38
)

enum class StoreCurrency(
    val code: String,
    val symbol: String,
    val locale: Locale,
    val label: String
) {
    NGN("NGN", "₦", Locale("en", "NG"), "Nigeria (₦ NGN)"),
    USD("USD", "$", Locale.US, "United States ($ USD)"),
    GBP("GBP", "£", Locale.UK, "United Kingdom (£ GBP)"),
    EUR("EUR", "€", Locale.GERMANY, "Europe (€ EUR)"),
    CAD("CAD", "CA$", Locale.CANADA, "Canada (CA$ CAD)");

    companion object {
        fun fromCode(code: String?): StoreCurrency =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: NGN
    }
}

/**
 * Fetches live USD -> NGN / GBP / EUR / CAD currency exchange rates using real public HTTPS FX endpoints.
 * Returns null if offline or unreachable so callers can retain the last cached real rate.
 */
object ExchangeRateService {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun formatAmountInCurrency(
        nairaAmount: Double,
        targetCurrency: StoreCurrency,
        ngnPerUsd: Double,
        gbpPerUsd: Double = 0.79,
        eurPerUsd: Double = 0.92,
        cadPerUsd: Double = 1.38
    ): String {
        val safeNgnPerUsd = ngnPerUsd.coerceAtLeast(100.0)
        if (targetCurrency == StoreCurrency.NGN) {
            return NumberFormat.getCurrencyInstance(Locale("en", "NG")).apply {
                maximumFractionDigits = 0
            }.format(nairaAmount)
        }
        val usdAmount = nairaAmount / safeNgnPerUsd
        val converted = when (targetCurrency) {
            StoreCurrency.USD -> usdAmount
            StoreCurrency.GBP -> usdAmount * gbpPerUsd.coerceAtLeast(0.1)
            StoreCurrency.EUR -> usdAmount * eurPerUsd.coerceAtLeast(0.1)
            StoreCurrency.CAD -> usdAmount * cadPerUsd.coerceAtLeast(0.1)
            StoreCurrency.NGN -> nairaAmount
        }
        return NumberFormat.getCurrencyInstance(targetCurrency.locale).apply {
            maximumFractionDigits = if (converted >= 100.0) 0 else 2
        }.format(converted)
    }

    fun fetchLiveUsdToNgnRate(): UsdNgnExchangeSnapshot? {
        // Primary public endpoint: open.er-api.com
        try {
            val req = Request.Builder()
                .url("https://open.er-api.com/v6/latest/USD")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val root = JSONObject(body)
                    val rates = root.optJSONObject("rates")
                    val ngn = rates?.optDouble("NGN", 0.0) ?: 0.0
                    if (ngn > 100.0 && ngn < 100_000.0) {
                        val gbp = rates?.optDouble("GBP", 0.79)?.takeIf { it > 0.1 && it < 10.0 } ?: 0.79
                        val eur = rates?.optDouble("EUR", 0.92)?.takeIf { it > 0.1 && it < 10.0 } ?: 0.92
                        val cad = rates?.optDouble("CAD", 1.38)?.takeIf { it > 0.1 && it < 10.0 } ?: 1.38
                        return UsdNgnExchangeSnapshot(
                            rateNgnPerUsd = ngn,
                            source = "Live FX (open.er-api.com)",
                            fetchedAtMillis = System.currentTimeMillis(),
                            gbpPerUsd = gbp,
                            eurPerUsd = eur,
                            cadPerUsd = cad
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }

        // Secondary fallback endpoint: fawazahmed0 currency-api on jsDelivr
        try {
            val req = Request.Builder()
                .url("https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val root = JSONObject(body)
                    val usd = root.optJSONObject("usd")
                    val ngn = usd?.optDouble("ngn", 0.0) ?: 0.0
                    if (ngn > 100.0 && ngn < 100_000.0) {
                        val gbp = usd?.optDouble("gbp", 0.79)?.takeIf { it > 0.1 && it < 10.0 } ?: 0.79
                        val eur = usd?.optDouble("eur", 0.92)?.takeIf { it > 0.1 && it < 10.0 } ?: 0.92
                        val cad = usd?.optDouble("cad", 1.38)?.takeIf { it > 0.1 && it < 10.0 } ?: 1.38
                        return UsdNgnExchangeSnapshot(
                            rateNgnPerUsd = ngn,
                            source = "Live FX (Currency API)",
                            fetchedAtMillis = System.currentTimeMillis(),
                            gbpPerUsd = gbp,
                            eurPerUsd = eur,
                            cadPerUsd = cad
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }

        return null
    }
}
