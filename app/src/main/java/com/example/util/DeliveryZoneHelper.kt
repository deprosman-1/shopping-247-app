package com.example.util

import android.content.Context
import com.example.data.model.DeliveryZoneOption
import com.example.data.model.OrderPickupBatch
import com.example.data.model.PickupStation
import com.example.data.model.PickupStationPolicy

object DeliveryZoneHelper {
    private const val PREFS_NAME = "depros_admin_settings"
    private const val KEY_PICKUP_STATIONS_JSON = "odiya_pickup_stations_json"
    private const val KEY_LATE_PICKUP_FEE_NAIRA = "odiya_late_pickup_fee_naira"
    private const val KEY_ORDER_PICKUP_BATCHES_JSON = "odiya_order_pickup_batches_json"

    val zones: List<DeliveryZoneOption> = listOf(
        DeliveryZoneOption(
            id = "zone_pickup",
            zoneName = "Shoppapp Pickup Station Delivery",
            statesSummary = "All Nigerian States & FCT Hubs (5 Working Days Hold + Paystack One-Time Acct)",
            fee = 0.0,
            etaLabel = "Pickup Station Notification"
        ),
        DeliveryZoneOption(
            id = "zone_lagos_mainland",
            zoneName = "Lagos Mainland Same-Day",
            statesSummary = "Ikeja, Yaba, Surulere, Festac, Oshodi, Agege",
            fee = 2500.0,
            etaLabel = "Same-Day (2–6 Hours)"
        ),
        DeliveryZoneOption(
            id = "zone_lagos_island",
            zoneName = "Lagos Island & Lekki Corridor",
            statesSummary = "VI, Ikoyi, Lekki, Ajah, Chevron",
            fee = 3000.0,
            etaLabel = "Same-Day (3–8 Hours)"
        ),
        DeliveryZoneOption(
            id = "zone_southwest",
            zoneName = "South-West Express",
            statesSummary = "Ogun, Oyo (Ibadan), Osun, Ondo, Ekiti, Kwara",
            fee = 3500.0,
            etaLabel = "24–48 Hours"
        ),
        DeliveryZoneOption(
            id = "zone_abuja",
            zoneName = "Abuja FCT Express",
            statesSummary = "FCT Abuja (Wuse, Maitama, Garki, Gwarinpa, Kubwa, Lugbe)",
            fee = 4500.0,
            etaLabel = "24 Hours Next-Day Air/Van"
        ),
        DeliveryZoneOption(
            id = "zone_south_east_south",
            zoneName = "South-South & South-East Hub",
            statesSummary = "Rivers, Delta, Edo, Anambra, Enugu, Abia, Imo, Akwa Ibom, Cross River, Bayelsa, Ebonyi",
            fee = 5000.0,
            etaLabel = "24–48 Hours"
        ),
        DeliveryZoneOption(
            id = "zone_north",
            zoneName = "Northern Region Express",
            statesSummary = "Kano, Kaduna, Plateau, Bauchi, Borno, Niger, Benue, Sokoto, Katsina, Kogi, Adamawa, Taraba, Nasarawa, Gombe, Jigawa, Kebbi, Yobe, Zamfara",
            fee = 6000.0,
            etaLabel = "48–72 Hours"
        ),
        DeliveryZoneOption(
            id = "zone_intl",
            zoneName = "International DHL / FedEx Air",
            statesSummary = "UK, US, Canada, Europe & Global Dispatch",
            fee = 25000.0,
            etaLabel = "3–5 Business Days"
        )
    )

    val nigeriaRegionsAndStates: Map<String, List<String>> = linkedMapOf(
        "Lagos Mainland" to listOf("Lagos"),
        "Lagos Island & Lekki" to listOf("Lagos"),
        "South-West" to listOf("Ogun", "Oyo", "Osun", "Ondo", "Ekiti", "Kwara"),
        "Abuja FCT" to listOf("FCT Abuja"),
        "South-South" to listOf("Rivers", "Delta", "Edo", "Akwa Ibom", "Cross River", "Bayelsa"),
        "South-East" to listOf("Anambra", "Enugu", "Abia", "Imo", "Ebonyi"),
        "North-Central" to listOf("Kogi", "Benue", "Niger", "Plateau", "Nasarawa"),
        "North-West" to listOf("Kano", "Kaduna", "Katsina", "Sokoto", "Kebbi", "Jigawa", "Zamfara"),
        "North-East" to listOf("Bauchi", "Borno", "Adamawa", "Taraba", "Gombe", "Yobe")
    )

    val allNigeriaStates: List<String> = listOf(
        "Abia", "Adamawa", "Akwa Ibom", "Anambra", "Bauchi", "Bayelsa", "Benue", "Borno",
        "Cross River", "Delta", "Ebonyi", "Edo", "Ekiti", "Enugu", "FCT Abuja", "Gombe",
        "Imo", "Jigawa", "Kaduna", "Kano", "Katsina", "Kebbi", "Kogi", "Kwara", "Lagos",
        "Nasarawa", "Niger", "Ogun", "Ondo", "Osun", "Oyo", "Plateau", "Rivers", "Sokoto",
        "Taraba", "Yobe", "Zamfara"
    )

    val areaTiers: List<String> = listOf(
        "Zone A: Core/Same Area",
        "Zone B: Neighboring Metropolis",
        "Zone C: Outskirts/Extended Area"
    )

    val defaultPickupStations: List<PickupStation> = listOf(
        PickupStation(
            id = "stn_rivers_rukpokwu",
            regionName = "South-South",
            state = "Rivers",
            stationName = "Rukpokwu / Eliozu Hub",
            address = "Plot 14 Airport Road, Rukpokwu / Eliozu Junction, Port Harcourt, Rivers State",
            contactPhone = "+2348091002201",
            zoneTier = "Zone B: Neighboring Metropolis",
            workingDaysHours = "Mon–Sat: 8:00 AM – 6:00 PM",
            publicHolidayStatus = "Open 10:00 AM – 3:00 PM on Public Holidays (Closed Christmas & New Year)"
        ),
        PickupStation(
            id = "stn_rivers_gra2",
            regionName = "South-South",
            state = "Rivers",
            stationName = "GRA Phase 2 Hub",
            address = "No. 22 Sani Abacha Road, New GRA Phase 2, Port Harcourt, Rivers State",
            contactPhone = "+2348091002202",
            zoneTier = "Zone A: Core/Same Area",
            workingDaysHours = "Mon–Sat: 8:00 AM – 7:00 PM",
            publicHolidayStatus = "Open 10:00 AM – 4:00 PM on Public Holidays"
        ),
        PickupStation(
            id = "stn_lagos_ikeja",
            regionName = "Lagos Mainland",
            state = "Lagos",
            stationName = "Shoppapp Ikeja Hub Station",
            address = "18 Allen Avenue / Kodesoh Street, Ikeja, Lagos",
            contactPhone = "+2348000000101",
            zoneTier = "Zone A: Core/Same Area",
            workingDaysHours = "Mon–Sat: 8:00 AM – 7:00 PM",
            publicHolidayStatus = "Open 10:00 AM – 4:00 PM on Public Holidays"
        ),
        PickupStation(
            id = "stn_lagos_yaba",
            regionName = "Lagos Mainland",
            state = "Lagos",
            stationName = "Shoppapp Yaba / Surulere Hub",
            address = "42 Commercial Avenue, Sabo, Yaba, Lagos",
            contactPhone = "+2348000000102",
            zoneTier = "Zone B: Neighboring Metropolis",
            workingDaysHours = "Mon–Sat: 8:30 AM – 6:30 PM",
            publicHolidayStatus = "Open 10:00 AM – 3:00 PM on Public Holidays"
        ),
        PickupStation(
            id = "stn_lagos_lekki",
            regionName = "Lagos Island & Lekki",
            state = "Lagos",
            stationName = "Shoppapp Lekki Phase 1 Station",
            address = "Plot 12 Admiralty Way, Lekki Phase 1, Lagos",
            contactPhone = "+2348000000103",
            zoneTier = "Zone B: Neighboring Metropolis",
            workingDaysHours = "Mon–Sat: 8:30 AM – 6:30 PM",
            publicHolidayStatus = "Open 11:00 AM – 3:00 PM on Public Holidays"
        ),
        PickupStation(
            id = "stn_abuja_wuse",
            regionName = "Abuja FCT",
            state = "FCT Abuja",
            stationName = "Shoppapp Wuse II Central Station",
            address = "88 Aminu Kano Crescent, Wuse II, Abuja",
            contactPhone = "+2348000000104",
            zoneTier = "Zone A: Core/Same Area",
            workingDaysHours = "Mon–Sat: 8:00 AM – 6:00 PM",
            publicHolidayStatus = "Open 10:00 AM – 3:00 PM on Public Holidays"
        ),
        PickupStation(
            id = "stn_abuja_garki",
            regionName = "Abuja FCT",
            state = "FCT Abuja",
            stationName = "Garki Area 11 Hub",
            address = "Suite 12 Gimbiya Street, Area 11, Garki, Abuja",
            contactPhone = "+2348091003302",
            zoneTier = "Zone B: Neighboring Metropolis",
            workingDaysHours = "Mon–Sat: 8:30 AM – 6:00 PM",
            publicHolidayStatus = "Closed on Federal Public Holidays"
        ),
        PickupStation(
            id = "stn_oyo_ibadan",
            regionName = "South-West",
            state = "Oyo",
            stationName = "Shoppapp Ibadan Ring Road Station",
            address = "24 MKO Abiola Way (Ring Road), Ibadan, Oyo",
            contactPhone = "+2348000000105",
            zoneTier = "Zone A: Core/Same Area",
            workingDaysHours = "Mon–Sat: 8:00 AM – 6:00 PM",
            publicHolidayStatus = "Open 10:00 AM – 3:00 PM on Public Holidays"
        ),
        PickupStation(
            id = "stn_ogun_abeokuta",
            regionName = "South-West",
            state = "Ogun",
            stationName = "Shoppapp Abeokuta Oke-Ilewo Hub",
            address = "15 Lalubu Street, Oke-Ilewo, Abeokuta, Ogun",
            contactPhone = "+2348000000106",
            zoneTier = "Zone B: Neighboring Metropolis",
            workingDaysHours = "Mon–Sat: 8:30 AM – 5:30 PM",
            publicHolidayStatus = "Closed on Public Holidays"
        ),
        PickupStation(
            id = "stn_edo_benin",
            regionName = "South-South",
            state = "Edo",
            stationName = "Shoppapp Benin City Airport Road Hub",
            address = "30 Airport Road, Oredo, Benin City, Edo",
            contactPhone = "+2348000000108",
            zoneTier = "Zone A: Core/Same Area",
            workingDaysHours = "Mon–Sat: 8:00 AM – 6:00 PM",
            publicHolidayStatus = "Open 10:00 AM – 3:00 PM on Public Holidays"
        ),
        PickupStation(
            id = "stn_enugu_ind",
            regionName = "South-East",
            state = "Enugu",
            stationName = "Shoppapp Enugu Independence Layout Station",
            address = "19 Okpara Avenue, Independence Layout, Enugu",
            contactPhone = "+2348000000109",
            zoneTier = "Zone A: Core/Same Area",
            workingDaysHours = "Mon–Sat: 8:00 AM – 6:00 PM",
            publicHolidayStatus = "Open 10:00 AM – 3:00 PM on Public Holidays"
        ),
        PickupStation(
            id = "stn_anambra_awka",
            regionName = "South-East",
            state = "Anambra",
            stationName = "Shoppapp Awka & Onitsha Pickup Hub",
            address = "44 Zik Avenue, Awka, Anambra",
            contactPhone = "+2348000000110",
            zoneTier = "Zone B: Neighboring Metropolis",
            workingDaysHours = "Mon–Sat: 8:30 AM – 6:00 PM",
            publicHolidayStatus = "Closed on Public Holidays"
        ),
        PickupStation(
            id = "stn_kano_nassarawa",
            regionName = "North-West",
            state = "Kano",
            stationName = "Shoppapp Kano Nassarawa GRA Station",
            address = "14 Lamido Crescent, Nassarawa GRA, Kano",
            contactPhone = "+2348000000111",
            zoneTier = "Zone A: Core/Same Area",
            workingDaysHours = "Mon–Sat: 8:00 AM – 6:00 PM",
            publicHolidayStatus = "Open 10:00 AM – 2:00 PM on Public Holidays"
        ),
        PickupStation(
            id = "stn_kaduna_barnawa",
            regionName = "North-West",
            state = "Kaduna",
            stationName = "Shoppapp Kaduna Central Pickup Station",
            address = "22 Ahmadu Bello Way, Kaduna",
            contactPhone = "+2348000000112",
            zoneTier = "Zone B: Neighboring Metropolis",
            workingDaysHours = "Mon–Sat: 8:30 AM – 5:30 PM",
            publicHolidayStatus = "Closed on Public Holidays"
        ),
        PickupStation(
            id = "stn_plateau_jos",
            regionName = "North-Central",
            state = "Plateau",
            stationName = "Shoppapp Jos Ahmadu Bello Station",
            address = "9 Ahmadu Bello Way, Jos, Plateau",
            contactPhone = "+2348000000113",
            zoneTier = "Zone C: Outskirts/Extended Area",
            workingDaysHours = "Mon–Sat: 9:00 AM – 5:30 PM",
            publicHolidayStatus = "Closed on Public Holidays"
        ),
        PickupStation(
            id = "stn_bauchi_central",
            regionName = "North-East",
            state = "Bauchi",
            stationName = "Shoppapp Bauchi Central Pickup Hub",
            address = "7 Maiduguri Road, GRA, Bauchi",
            contactPhone = "+2348000000114",
            zoneTier = "Zone C: Outskirts/Extended Area",
            workingDaysHours = "Mon–Sat: 9:00 AM – 5:00 PM",
            publicHolidayStatus = "Closed on Public Holidays"
        )
    )

    fun normalizeStateName(raw: String): String {
        val clean = raw.trim()
        return if (clean.contains("Abuja", ignoreCase = true) || clean.equals("FCT", ignoreCase = true)) {
            "FCT Abuja"
        } else {
            allNigeriaStates.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean
        }
    }

    fun stationsForState(stations: List<PickupStation>, state: String): List<PickupStation> {
        val norm = normalizeStateName(state)
        val active = stations.filter { it.isActive }
        if (norm.isBlank()) return active
        val exact = active.filter { normalizeStateName(it.state).equals(norm, ignoreCase = true) }
        if (exact.isNotEmpty()) return exact
        val region = regionForState(norm)
        return active.filter { it.regionName.equals(region, ignoreCase = true) }
            .ifEmpty { active }
    }

    fun regionForState(state: String): String {
        return nigeriaRegionsAndStates.entries
            .firstOrNull { (_, states) -> states.any { it.equals(state.trim(), ignoreCase = true) } }
            ?.key ?: "South-West"
    }

    fun loadPickupStations(context: Context): List<PickupStation> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PICKUP_STATIONS_JSON, null)
        val decoded = PickupStation.decodeListFromJson(raw)
        if (decoded.isEmpty()) return defaultPickupStations
        val mergedById = linkedMapOf<String, PickupStation>()
        defaultPickupStations.forEach { mergedById[it.id] = it }
        decoded.forEach { mergedById[it.id] = it }
        return mergedById.values.toList()
    }

    fun savePickupStations(context: Context, stations: List<PickupStation>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PICKUP_STATIONS_JSON, PickupStation.encodeListToJson(stations))
            .apply()
    }

    fun loadLatePickupFeeNaira(context: Context): Double {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_LATE_PICKUP_FEE_NAIRA, PickupStationPolicy.DEFAULT_LATE_PICKUP_FEE_NAIRA.toFloat())
            .toDouble()
        return raw.coerceAtLeast(0.0)
    }

    fun saveLatePickupFeeNaira(context: Context, feeNaira: Double) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_LATE_PICKUP_FEE_NAIRA, feeNaira.coerceAtLeast(0.0).toFloat())
            .apply()
    }

    fun loadOrderPickupBatches(context: Context): List<OrderPickupBatch> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ORDER_PICKUP_BATCHES_JSON, null)
        return OrderPickupBatch.decodeListFromJson(raw)
    }

    fun saveOrderPickupBatches(context: Context, batches: List<OrderPickupBatch>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ORDER_PICKUP_BATCHES_JSON, OrderPickupBatch.encodeListToJson(batches))
            .apply()
    }

    fun findByName(name: String?): DeliveryZoneOption {
        if (name.isNullOrBlank()) return zones[1]
        return zones.find {
            it.zoneName.equals(name, ignoreCase = true) ||
                it.id.equals(name, ignoreCase = true) ||
                it.statesSummary.contains(name, ignoreCase = true)
        } ?: zones[1]
    }

    fun findZoneForStation(station: PickupStation): DeliveryZoneOption {
        val state = station.state.trim()
        val region = station.regionName.trim()
        return when {
            state.equals("Lagos", ignoreCase = true) && region.contains("Island", ignoreCase = true) ->
                zones.firstOrNull { it.id == "zone_lagos_island" } ?: zones[2]
            state.equals("Lagos", ignoreCase = true) ->
                zones.firstOrNull { it.id == "zone_lagos_mainland" } ?: zones[1]
            state.contains("Abuja", ignoreCase = true) ->
                zones.firstOrNull { it.id == "zone_abuja" } ?: findByName(state)
            region.equals("South-West", ignoreCase = true) ->
                zones.firstOrNull { it.id == "zone_southwest" } ?: findByName(state)
            region.equals("South-South", ignoreCase = true) || region.equals("South-East", ignoreCase = true) ->
                zones.firstOrNull { it.id == "zone_south_east_south" } ?: findByName(state)
            region.startsWith("North", ignoreCase = true) ->
                zones.firstOrNull { it.id == "zone_north" } ?: findByName(state)
            else -> findByName(state)
        }
    }
}
