package com.bilalgnd.saracapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import android.os.Bundle
import android.widget.Toast
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import androidx.compose.material.icons.filled.QrCode
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.*
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import java.util.Locale
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.filled.Delete
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll

data class Secenek(@SerializedName("portion") val gramaj: String, @SerializedName("price") val fiyat: Int)
data class Urun(
    @SerializedName("name") val ad: String,
    @SerializedName("options") val secenekler: List<Secenek>? = emptyList(),
    @SerializedName("color") val color: String? = null,
    @SerializedName("textColor") val textColor: String? = null
)

data class SiparisKalemi(
    @SerializedName("name") val urunAd: String,
    @SerializedName("portion") val detay: String,
    @SerializedName("price") val fiyat: Int,
    @SerializedName("notes") val notlar: String,
    @SerializedName("itemStatus") val itemStatus: String? = null,
    @SerializedName("quantity") val quantity: Int? = null
)

data class GroupMember(
    @SerializedName("name") val name: String,
    @SerializedName("customerId") val customerId: String? = null,
    @SerializedName("webOrderId") val webOrderId: String? = null,
    @SerializedName("total") val total: Int? = null,
    @SerializedName("discountTl") val discountTl: Int? = null
)

data class MergeOrdersRequest(
    @SerializedName("orderIds") val orderIds: List<String>,
    @SerializedName("customerNames") val customerNames: List<String>,
    @SerializedName("customName") val customName: String? = null
)

data class MergeOrdersResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("orders") val orders: List<Adisyon>? = null,
    @SerializedName("error") val error: String? = null
)

data class Adisyon(
    @SerializedName("customer_name") val musteriAdi: String,
    @SerializedName("time") val saat: String,
    @SerializedName("items") val kalemler: List<SiparisKalemi>,
    @SerializedName("total_amount") val toplamTutar: Int,
    @SerializedName("status") val durum: String = "waiting",
    @SerializedName("order_note") val siparisNotu: String? = null,
    @SerializedName("color") val renk: String? = null,
    @SerializedName("createdBy") val createdBy: String? = null,
    @SerializedName("is_updated") val isUpdated: Boolean? = null,
    @SerializedName("platform") val platform: String? = null,
    @SerializedName("packageStatus") val packageStatus: String? = null,
    @SerializedName("tgo_status") val tgoStatus: String? = null,
    @SerializedName("trendyol_status") val trendyolStatus: String? = null,
    @SerializedName("id") val id: String? = null,
    @SerializedName("webOrderId") val webOrderId: String? = null,
    @SerializedName("mergedWebOrderIds") val mergedWebOrderIds: List<String>? = null,
    @SerializedName("tableEmoji") val tableEmoji: String? = null,
    @SerializedName("groupMembers") val groupMembers: List<GroupMember>? = null
)

data class PairResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("token") val token: String?,
    @SerializedName("shopId") val shopId: String?,
    @SerializedName("waiterName") val waiterName: String?,
    @SerializedName("waiterColor") val waiterColor: String?,
    @SerializedName("error") val error: String?
)

data class Kategori(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("items") val items: List<Urun>
)

data class UrunSatis(
    @SerializedName("ad") val ad: String?,
    @SerializedName("satis") val satis: Int?
)
data class IptalBilgisi(
    @SerializedName("adet") val adet: Int?,
    @SerializedName("fireOrani") val fireOrani: Int?
)
data class DailyReportResponse(
    @SerializedName("bugunkuCiro") val bugunkuCiro: Double?,
    @SerializedName("haftalikCiro") val haftalikCiro: Double?,
    @SerializedName("bugunkuSiparis") val bugunkuSiparis: Int?,
    @SerializedName("haftalikSiparis") val haftalikSiparis: Int?,
    @SerializedName("favoriDoner") val favoriDoner: UrunSatis?,
    @SerializedName("favoriUrun") val favoriUrun: UrunSatis?,
    @SerializedName("bugunkuIptaller") val bugunkuIptaller: IptalBilgisi?,
    @SerializedName("ortalamaSepetTutari") val ortalamaSepetTutari: Double?,
    @SerializedName("bugunSatilanEtKg") val bugunSatilanEtKg: String?,
    @SerializedName("bugunSatilanTavukKg") val bugunSatilanTavukKg: String?,
    @SerializedName("availableDates") val availableDates: List<String>?,
    @SerializedName("isSpecificDate") val isSpecificDate: Boolean?
)

data class MenuResponse(
    @SerializedName("categories") val categories: List<Kategori>? = emptyList(),
    @SerializedName("ingredients") val ingredients: List<String>? = null,
    @SerializedName("freeExtras") val freeExtras: List<String>? = null,
    @SerializedName("paidExtras") val paidExtras: Map<String, Int>? = null,
    @SerializedName("extras") val ekstralar: Map<String, Int>? = emptyMap()
)

data class TvLinkResponse(
    @SerializedName("tvLink") val tvLink: String
)

data class BossTokenResponse(
    @SerializedName("token") val token: String
)

data class SystemLog(
    @SerializedName("time") val time: String,
    @SerializedName("source") val source: String,
    @SerializedName("type") val type: String,
    @SerializedName("message") val message: String
)

data class LoginResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("token") val token: String?,
    @SerializedName("error") val error: String?
)

interface KasaApi {
    @retrofit2.http.POST("api/auth/pair")
    suspend fun pairWithCode(@retrofit2.http.Body request: Map<String, String>): retrofit2.Response<PairResponse>

    @retrofit2.http.POST("set_tv_screensaver")
    suspend fun setTvScreensaver(@retrofit2.http.Body request: Map<String, String>): retrofit2.Response<Void>

    @retrofit2.http.POST("set_tv_audio")
    suspend fun setTvAudio(@retrofit2.http.Body request: Map<String, String>): retrofit2.Response<Void>

    @retrofit2.http.POST("api/set_tv_card_scale")
    suspend fun setTvCardScale(@retrofit2.http.Body request: Map<String, Int>): retrofit2.Response<Void>

    @retrofit2.http.GET("api/daily_report")
    suspend fun gunlukRaporGetir(@retrofit2.http.Query("date") date: String? = null): retrofit2.Response<DailyReportResponse>

    @retrofit2.http.POST("api/clear_data")
    suspend fun verileriSifirla(): retrofit2.Response<Void>

    @retrofit2.http.POST("api/clean_logs")
    suspend fun cleanLogs(): retrofit2.Response<Void>

    @retrofit2.http.POST("api/register_fcm_token")
    suspend fun fcmTokenKaydet(@retrofit2.http.Body request: Map<String, String>): retrofit2.Response<Void>

    @retrofit2.http.GET("api/logs")
    suspend fun loglariGetir(): retrofit2.Response<List<SystemLog>>

    @retrofit2.http.GET("api/boss-token")
    suspend fun bossTokenGetir(@retrofit2.http.Header("x-boss-secret") secret: String): retrofit2.Response<BossTokenResponse>

    @retrofit2.http.GET("api/menu")
    suspend fun menuGetir(): retrofit2.Response<MenuResponse>

    @retrofit2.http.GET("menu")
    suspend fun menuGetirLegacy(): retrofit2.Response<MenuResponse>

    @retrofit2.http.GET("tv_link")
    suspend fun tvLinkGetir(): retrofit2.Response<TvLinkResponse>

    @retrofit2.http.POST("restart_tunnel")
    suspend fun tüneliYenidenBaşlat(): retrofit2.Response<TvLinkResponse>

    @retrofit2.http.POST("siparis")
    suspend fun siparisGonder(@retrofit2.http.Body adisyon: Adisyon): retrofit2.Response<Void>

    @POST("close_bill")
    suspend fun hesapKapat(@Body request: Map<String, String>): retrofit2.Response<Void>

    @POST("yazdir")
    suspend fun yazdir(@Body request: Map<String, String>): retrofit2.Response<Void>
    @POST("update_status")
    suspend fun guncelleDurum(@Body request: Map<String, String>): retrofit2.Response<Void>

    @POST("update_table_name")
    suspend fun guncelleMasaIsmi(@Body request: Map<String, String>): retrofit2.Response<Void>

    @POST("api/merge_orders")
    suspend fun masalariBirlestir(@Body request: MergeOrdersRequest): retrofit2.Response<MergeOrdersResponse>

    @POST("panic")
    suspend fun tetiklePanik(@Body request: Map<String, String>): retrofit2.Response<Void>

    @retrofit2.http.GET("active_devices")
    suspend fun aktifCihazlariGetir(): retrofit2.Response<ActiveDevicesResponse>

    @POST("api/login")
    suspend fun login(@Body request: Map<String, String>): retrofit2.Response<LoginResponse>

    @POST("api/logs")
    suspend fun sendLog(@Body request: Map<String, String>): retrofit2.Response<Void>
}

object ApiClient {
    private var retrofit: Retrofit? = null
    private var cachedToken: String? = null
    private var cachedBaseUrl: String? = null
    fun getApi(ip: String, token: String = ""): KasaApi {
        val temizIp = ip.trim().ifEmpty { "https://sarac.bilalgnd.shop" }
        val baseUrl = when {
            temizIp.startsWith("http://") || temizIp.startsWith("https://") -> {
                if (!temizIp.endsWith("/")) "$temizIp/" else temizIp
            }
            temizIp.contains(".shop") || temizIp.contains(".com") || temizIp.contains(".net") -> {
                "https://$temizIp/"
            }
            else -> {
                "http://$temizIp/"
            }
        }

        var r = retrofit
        if (r == null || cachedBaseUrl != baseUrl || cachedToken != token) {
            val client = OkHttpClient.Builder()
                .connectTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val requestBuilder = chain.request().newBuilder()
                    if (token.isNotBlank()) {
                        requestBuilder.addHeader("Authorization", "Bearer $token")
                    }
                    chain.proceed(requestBuilder.build())
                }.build()

            r = try {
                Retrofit.Builder().baseUrl(baseUrl).client(client).addConverterFactory(GsonConverterFactory.create()).build()
            } catch (e: Exception) {
                null
            }
            retrofit = r
            cachedBaseUrl = baseUrl
            cachedToken = token
        }
        return retrofit!!.create(KasaApi::class.java)
    }
}

data class ActiveDevicesResponse(@SerializedName("devices") val devices: List<String>)
var isBossModeUnlocked = false

fun sendLogToServer(context: Context, type: String, message: String) {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val hY = HafizaYoneticisi(context)
            val token = hY.kasaTokenOku()
            if (token.isNotEmpty()) {
                val api = ApiClient.getApi("https://sarac.bilalgnd.shop", token)
                api.sendLog(mapOf("source" to "App2", "type" to type, "message" to message))
            }
        } catch (e: Exception) {}
    }
}

data class OfflineAction(
    @SerializedName("id") val id: String = java.util.UUID.randomUUID().toString(),
    @SerializedName("type") val type: String, // "siparis", "hesapKapat", "update_status", "yazdir"
    @SerializedName("adisyon") val adisyon: Adisyon? = null,
    @SerializedName("customer_name") val customerName: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("timestamp") val timestamp: Long = System.currentTimeMillis()
)

class HafizaYoneticisi(context: Context) {
    private val defter = context.getSharedPreferences("SaracogluDefteri", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun kasaIpKaydet(ip: String) {
        val finalIp = if (ip.isNotBlank() && !ip.contains(":") && !ip.contains(".shop") && !ip.contains(".com") && !ip.startsWith("http")) "$ip:5000" else ip
        defter.edit().putString("KASA_IP", finalIp).apply()
    }
    fun kasaIpOku(): String {
        val saved = defter.getString("KASA_IP", "") ?: ""
        if (saved.contains("hub.bilalgnd.shop") || saved.contains("35.243.219.220")) {
            val migrated = "https://sarac.bilalgnd.shop"
            defter.edit().putString("KASA_IP", migrated).apply()
            return migrated
        }
        return saved
    }

    fun kasaYerelIpKaydet(ip: String) = defter.edit().putString("KASA_YEREL_IP", ip).apply()
    fun kasaYerelIpOku(): String = defter.getString("KASA_YEREL_IP", "") ?: ""

    fun fcmTokenOku(): String = defter.getString("FCM_TOKEN", "") ?: ""

    fun garsonAdiKaydet(ad: String) = defter.edit().putString("GARSON_ADI", ad).apply()
    fun garsonAdiOku(): String = defter.getString("GARSON_ADI", "") ?: ""

    fun garsonKoduKaydet(kod: String) = defter.edit().putString("GARSON_PAIR_CODE", kod).apply()
    fun garsonKoduOku(): String = defter.getString("GARSON_PAIR_CODE", "") ?: ""

    fun garsonRengiKaydet(renk: String) = defter.edit().putString("GARSON_RENGI", renk).apply()
    fun garsonRengiOku(): String = defter.getString("GARSON_RENGI", "#4CAF50") ?: "#4CAF50"

    fun kasaTokenKaydet(token: String) = defter.edit().putString("KASA_TOKEN", token).apply()
    fun kasaTokenOku(): String = defter.getString("KASA_TOKEN", "") ?: ""

    fun kasaKullaniciAdiKaydet(kullaniciAdi: String) = defter.edit().putString("KASA_KULLANICI_ADI", kullaniciAdi).apply()
    fun kasaKullaniciAdiOku(): String = defter.getString("KASA_KULLANICI_ADI", "") ?: ""

    fun kasaSifreKaydet(sifre: String) = defter.edit().putString("KASA_SIFRE", sifre).apply()
    fun kasaSifreOku(): String = defter.getString("KASA_SIFRE", "") ?: ""

    fun cihazIdOku(): String {
        var id = defter.getString("DEVICE_ID", "")
        if (id.isNullOrBlank()) {
            val randomString = java.util.UUID.randomUUID().toString().substring(0, 6).uppercase(java.util.Locale.getDefault())
            id = "MOB-$randomString"
            defter.edit().putString("DEVICE_ID", id).apply()
        }
        return id!!
    }

    @Synchronized
    fun cevrimdisiEylemEkle(action: OfflineAction) {
        val liste = cevrimdisiEylemleriGetir().toMutableList()
        if (action.type == "siparis" && action.adisyon != null) {
            val isDuzenleme = (action.adisyon.isUpdated == true)
            val existingIdx = liste.indexOfFirst { it.type == "siparis" && it.adisyon?.musteriAdi == action.adisyon.musteriAdi }
            if (existingIdx != -1 && isDuzenleme) {
                liste[existingIdx] = action
            } else {
                liste.add(action)
            }
            liste.removeAll { it.type == "hesapKapat" && it.customerName == action.adisyon.musteriAdi }
        } else if (action.type == "hesapKapat" && action.customerName != null) {
            liste.removeAll { (it.type == "siparis" && it.adisyon?.musteriAdi == action.customerName) || (it.type == "update_status" && it.customerName == action.customerName) }
            val existingIdx = liste.indexOfFirst { it.type == "hesapKapat" && it.customerName == action.customerName }
            if (existingIdx != -1) {
                liste[existingIdx] = action
            } else {
                liste.add(action)
            }
        } else if (action.type == "update_status" && action.customerName != null) {
            val siparisIdx = liste.indexOfFirst { it.type == "siparis" && it.adisyon?.musteriAdi == action.customerName }
            if (siparisIdx != -1 && liste[siparisIdx].adisyon != null) {
                val guncel = liste[siparisIdx].adisyon!!.copy(durum = action.status ?: "waiting")
                liste[siparisIdx] = liste[siparisIdx].copy(adisyon = guncel)
            }
            val existingIdx = liste.indexOfFirst { it.type == "update_status" && it.customerName == action.customerName }
            if (existingIdx != -1) {
                liste[existingIdx] = action
            } else {
                liste.add(action)
            }
        } else {
            liste.add(action)
        }
        defter.edit().putString("OFFLINE_ACTIONS_QUEUE", gson.toJson(liste)).apply()
    }

    @Synchronized
    fun cevrimdisiEylemSil(actionId: String) {
        val liste = cevrimdisiEylemleriGetir().toMutableList()
        liste.removeAll { it.id == actionId }
        defter.edit().putString("OFFLINE_ACTIONS_QUEUE", gson.toJson(liste)).apply()
    }

    @Synchronized
    fun cevrimdisiSiparisSil(musteriAdi: String) {
        val liste = cevrimdisiEylemleriGetir().toMutableList()
        liste.removeAll { it.type == "siparis" && it.adisyon?.musteriAdi == musteriAdi }
        defter.edit().putString("OFFLINE_ACTIONS_QUEUE", gson.toJson(liste)).apply()
    }

    @Synchronized
    fun cevrimdisiEylemSilCustomerName(customerName: String, type: String) {
        val liste = cevrimdisiEylemleriGetir().toMutableList()
        liste.removeAll { it.type == type && it.customerName == customerName }
        defter.edit().putString("OFFLINE_ACTIONS_QUEUE", gson.toJson(liste)).apply()
    }

    @Synchronized
    fun cevrimdisiEylemleriGetir(): List<OfflineAction> {
        val json = defter.getString("OFFLINE_ACTIONS_QUEUE", "[]")
        return try {
            gson.fromJson(json, object : TypeToken<List<OfflineAction>>() {}.type) ?: emptyList()
        } catch (e: Exception) { emptyList() }
    }

    @Synchronized
    fun cevrimdisiEylemleriTemizle() = defter.edit().remove("OFFLINE_ACTIONS_QUEUE").apply()

    fun cevrimdisiSiparisEkle(adisyon: Adisyon) {
        cevrimdisiEylemEkle(OfflineAction(type = "siparis", adisyon = adisyon))
    }
    fun cevrimdisiSiparisleriGetir(): List<Adisyon> {
        return cevrimdisiEylemleriGetir().filter { it.type == "siparis" && it.adisyon != null }.map { it.adisyon!! }
    }
    fun cevrimdisiSiparisTemizle() = cevrimdisiEylemleriTemizle()

    fun aktifMasalariKaydet(liste: List<Adisyon>) = defter.edit().putString("AKTIF_MASALAR", gson.toJson(liste)).apply()
    fun aktifMasalariGetir(): List<Adisyon> {
        val json = defter.getString("AKTIF_MASALAR", "[]")
        return gson.fromJson(json, object : TypeToken<List<Adisyon>>() {}.type) ?: emptyList()
    }

    fun ucretliEkstralariKaydet(map: Map<String, Int>) = defter.edit().putString("UCRETLI_EKSTRALAR_CACHE", gson.toJson(map)).apply()
    fun ucretliEkstralariGetir(): Map<String, Int> {
        val json = defter.getString("UCRETLI_EKSTRALAR_CACHE", null) ?: return mapOf("Cheddar" to 70, "Kasarli" to 70)
        return try {
            gson.fromJson(json, object : TypeToken<Map<String, Int>>() {}.type) ?: mapOf("Cheddar" to 70, "Kasarli" to 70)
        } catch (e: Exception) {
            mapOf("Cheddar" to 70, "Kasarli" to 70)
        }
    }

    fun kategorileriKaydet(liste: List<Kategori>) = defter.edit().putString("KATEGORILER_CACHE", gson.toJson(liste)).apply()
    fun kategorileriGetir(): List<Kategori> {
        val json = defter.getString("KATEGORILER_CACHE", null)
        if (json.isNullOrBlank()) {
            return varsayilanKategorileriGetir()
        }
        return try {
            val list = gson.fromJson<List<Kategori>>(json, object : TypeToken<List<Kategori>>() {}.type) ?: emptyList()
            if (list.isEmpty() || list.all { it.items.isEmpty() || it.items.all { item -> item.ad == "xd" } }) {
                varsayilanKategorileriGetir()
            } else {
                list
            }
        } catch (e: Exception) {
            varsayilanKategorileriGetir()
        }
    }

    fun malzemeleriKaydet(liste: List<String>) = defter.edit().putString("MALZEMELER_CACHE", gson.toJson(liste)).apply()
    fun malzemeleriGetir(): List<String> {
        val json = defter.getString("MALZEMELER_CACHE", null) ?: return listOf("Soğan", "Domates", "Patates", "Ketçap", "Mayonez", "Turşu")
        return try { gson.fromJson(json, object : TypeToken<List<String>>() {}.type) } catch (e: Exception) { listOf("Soğan", "Domates", "Patates", "Ketçap", "Mayonez", "Turşu") }
    }

    fun ucretsizEkstralariKaydet(liste: List<String>) = defter.edit().putString("UCRETSIZ_EKSTRALAR_CACHE", gson.toJson(liste)).apply()
    fun ucretsizEkstralariGetir(): List<String> {
        val json = defter.getString("UCRETSIZ_EKSTRALAR_CACHE", null) ?: return listOf("Sade Et", "Soslu", "Gemi", "Kayık", "Acılı", "Karışık")
        return try { gson.fromJson(json, object : TypeToken<List<String>>() {}.type) } catch (e: Exception) { listOf("Sade Et", "Soslu", "Gemi", "Kayık", "Acılı", "Karışık") }
    }

    fun tvCardScaleKaydet(scale: Int) = defter.edit().putInt("TV_CARD_SCALE", scale).apply()
    fun tvCardScaleOku(): Int = try { defter.getInt("TV_CARD_SCALE", 100) } catch (e: Exception) { 100 }
}

fun varsayilanKategorileriGetir(): List<Kategori> {
    return listOf(
        Kategori(
            id = "meat",
            name = "ET DÖNER",
            items = listOf(
                Urun("Et Tombik", listOf(Secenek("50gr", 250), Secenek("100gr", 350), Secenek("150gr", 450)), "#388E3C", "#FFFFFF"),
                Urun("Et Dürüm", listOf(Secenek("50gr", 250), Secenek("100gr", 350), Secenek("150gr", 450)), "#F9A825", "#FFFFFF"),
                Urun("Et XL Dürüm", listOf(Secenek("120gr", 400), Secenek("170gr", 500), Secenek("220gr", 600)), "#F9A825", "#FFFFFF"),
                Urun("Et Eski Usul", listOf(Secenek("50gr", 250), Secenek("100gr", 350), Secenek("150gr", 450)), "#D32F2F", "#FFFFFF"),
                Urun("Et Porsiyon", listOf(Secenek("120gr", 500), Secenek("170gr", 600), Secenek("220gr", 700)), "#8B0000", "#FFFFFF"),
                Urun("Et Pilav Üstü", listOf(Secenek("120gr", 550), Secenek("170gr", 650), Secenek("220gr", 750)), "#8B0000", "#FFFFFF"),
                Urun("Beyti", listOf(Secenek("100gr", 650), Secenek("150gr", 750), Secenek("200gr", 850)), "#8B0000", "#FFFFFF"),
                Urun("İskender", listOf(Secenek("100gr", 650), Secenek("150gr", 750), Secenek("200gr", 850)), "#8B0000", "#FFFFFF"),
                Urun("Et Kampy", listOf(Secenek("Standart", 220)), "#2E7D32", "#FFFFFF"),
                Urun("500gr Et", listOf(Secenek("Standart", 1400)), "#2E7D32", "#FFFFFF")
            )
        ),
        Kategori(
            id = "chicken",
            name = "TAVUK DÖNER",
            items = listOf(
                Urun("Tavuk Tombik", listOf(Secenek("100gr", 140), Secenek("150gr", 200), Secenek("200gr", 250)), "#388E3C", "#FFFFFF"),
                Urun("Tavuk Dürüm", listOf(Secenek("100gr", 140), Secenek("150gr", 200), Secenek("200gr", 250)), "#F9A825", "#FFFFFF"),
                Urun("Tavuk XL Dürüm", listOf(Secenek("120gr", 170), Secenek("170gr", 220), Secenek("220gr", 270)), "#F9A825", "#FFFFFF"),
                Urun("Hatay Usulü", listOf(Secenek("100gr", 170), Secenek("150gr", 220), Secenek("200gr", 270)), "#333333", "#FFFFFF"),
                Urun("Tavuk Eski Usul", listOf(Secenek("100gr", 140), Secenek("150gr", 200), Secenek("200gr", 250)), "#D32F2F", "#FFFFFF"),
                Urun("Biga Döneri", listOf(Secenek("100gr", 120)), "#1976D2", "#FFFFFF"),
                Urun("Tavuk Porsiyon", listOf(Secenek("100gr", 250), Secenek("150gr", 300), Secenek("200gr", 350)), "#D84315", "#FFFFFF"),
                Urun("Tavuk Pilav Üstü", listOf(Secenek("100gr", 300), Secenek("150gr", 350), Secenek("200gr", 400)), "#D84315", "#FFFFFF"),
                Urun("Tavuk Kampy", listOf(Secenek("Standart", 120)), "#2E7D32", "#FFFFFF"),
                Urun("500gr Tavuk", listOf(Secenek("Standart", 600)), "#2E7D32", "#FFFFFF")
            )
        ),
        Kategori(
            id = "drinks",
            name = "İÇECEK",
            items = listOf(
                Urun("Kutu Kola", listOf(Secenek("Standart", 80)), "#1565C0", "#FFFFFF"),
                Urun("Ayran", listOf(Secenek("Standart", 30)), "#1565C0", "#FFFFFF"),
                Urun("Açık Ayran", listOf(Secenek("Standart", 50)), "#1565C0", "#FFFFFF"),
                Urun("Şişe Kola", listOf(Secenek("Standart", 60)), "#1565C0", "#FFFFFF"),
                Urun("Su", listOf(Secenek("Standart", 20)), "#1565C0", "#FFFFFF"),
                Urun("Sprite", listOf(Secenek("Standart", 80)), "#1565C0", "#FFFFFF"),
                Urun("Fanta", listOf(Secenek("Standart", 80)), "#1565C0", "#FFFFFF"),
                Urun("Cola Zero", listOf(Secenek("Standart", 80)), "#1565C0", "#FFFFFF"),
                Urun("Şalgam", listOf(Secenek("Standart", 50)), "#1565C0", "#FFFFFF"),
                Urun("Soda", listOf(Secenek("Standart", 25)), "#1565C0", "#FFFFFF")
            )
        )
    )
}

fun isFinishedOrder(adisyon: Adisyon): Boolean {
    val finishedValues = listOf("delivered", "teslim edildi", "teslim_edildi", "completed", "closed", "cancelled", "canceled", "tamamlandı", "tamamlandi", "kapatıldı", "kapatildi", "unsupplied")
    val isTgo = adisyon.platform.equals("trendyol", ignoreCase = true) ||
        adisyon.musteriAdi.contains("(TGO)", ignoreCase = true) ||
        !adisyon.packageStatus.isNullOrBlank() ||
        !adisyon.tgoStatus.isNullOrBlank() ||
        !adisyon.trendyolStatus.isNullOrBlank()
    val candidates = listOfNotNull(
        adisyon.durum,
        adisyon.packageStatus,
        adisyon.tgoStatus,
        adisyon.trendyolStatus
    ).map { it.trim().lowercase(Locale("tr", "TR")) }
    for (s in candidates) {
        if (s in finishedValues) return true
        if (isTgo && (s.contains("deliver") || s.contains("teslim") || s.contains("tamamlan"))) return true
    }
    return false
}

fun normalizeLocalIp(ip: String): String {
    val trimmed = ip.trim()
    if (trimmed.isEmpty()) return ""
    var raw = trimmed
    if (raw.startsWith("http://")) raw = raw.removePrefix("http://")
    if (raw.startsWith("https://")) raw = raw.removePrefix("https://")
    if (raw.endsWith("/")) raw = raw.removeSuffix("/")
    if (!raw.contains(":") && !raw.contains(".shop") && !raw.contains(".com")) {
        raw = "$raw:3005"
    }
    return "http://$raw"
}

fun getNextMasaAdi(aktifSiparisler: List<Adisyon>): String {
    var no = 1
    while (aktifSiparisler.any { it.musteriAdi.equals("Masa $no", ignoreCase = true) }) {
        no++
    }
    return "Masa $no"
}

private val sonKapatilanMasalar = java.util.concurrent.ConcurrentHashMap<String, Long>()
private const val KAPATILAN_MASA_KORUMA_MS = 12_000L

fun birlestirAktifSiparisler(gelenListe: List<Adisyon>, hafiza: HafizaYoneticisi): List<Adisyon> {
    val nowMs = System.currentTimeMillis()
    sonKapatilanMasalar.entries.removeIf { (_, ts) -> (nowMs - ts) > KAPATILAN_MASA_KORUMA_MS }
    val yeniKapatilanlar = sonKapatilanMasalar.keys.toSet()

    val bekleyenEylemler = hafiza.cevrimdisiEylemleriGetir()
    val bekleyenSiparisler = bekleyenEylemler.filter { it.type == "siparis" && it.adisyon != null }.map { it.adisyon!! }
    val bekleyenIptaller = bekleyenEylemler.filter { it.type == "hesapKapat" }.mapNotNull { it.customerName }.toSet()
    val bekleyenDurumlar = bekleyenEylemler.filter { it.type == "update_status" && it.customerName != null && it.status != null }.associate { it.customerName!! to it.status!! }

    // 1. Sunucudan veya yerelden gelen siparişlerden bitmiş/teslim edilmiş, iptal edilmiş veya az önce kapatılmış olanları filtrele
    val sonuc = gelenListe.filter { 
        it.musteriAdi !in bekleyenIptaller && it.musteriAdi !in yeniKapatilanlar && !isFinishedOrder(it) 
    }.toMutableList()

    // 2. Durum güncellemelerini uygula
    val toRemove = mutableListOf<Adisyon>()
    for (i in sonuc.indices) {
        val st = bekleyenDurumlar[sonuc[i].musteriAdi]
        if (st != null) {
            sonuc[i] = sonuc[i].copy(durum = st)
            if (isFinishedOrder(sonuc[i])) {
                toRemove.add(sonuc[i])
            }
        }
    }
    sonuc.removeAll(toRemove)

    // 3. Henüz sunucuda olmayan veya yerelde güncellenmiş çevrimdışı siparişleri birleştir
    for (offlineAdisyon in bekleyenSiparisler) {
        if (isFinishedOrder(offlineAdisyon)) continue
        val idx = sonuc.indexOfFirst { it.musteriAdi == offlineAdisyon.musteriAdi }
        if (idx != -1) {
            sonuc[idx] = offlineAdisyon
        } else {
            sonuc.add(0, offlineAdisyon)
        }
    }

    return sonuc
}

val isSyncingOfflineQueue = java.util.concurrent.atomic.AtomicBoolean(false)

suspend fun senkronizeEtCevrimdisiEylemler(
    context: Context,
    hafiza: HafizaYoneticisi,
    isLanMode: Boolean,
    localIp: String,
    cloudIp: String,
    tokenParam: String
) {
    if (!isSyncingOfflineQueue.compareAndSet(false, true)) return
    try {
        val bekleyenEylemler = hafiza.cevrimdisiEylemleriGetir()
        if (bekleyenEylemler.isEmpty()) return

        val normalizedLocal = normalizeLocalIp(localIp)
        val normalizedCloud = cloudIp.trim().ifEmpty { "https://sarac.bilalgnd.shop" }

        val primaryIp = if (isLanMode && normalizedLocal.isNotBlank()) normalizedLocal else normalizedCloud
        val fallbackIp = if (primaryIp == normalizedLocal) normalizedCloud else (if (normalizedLocal.isNotBlank()) normalizedLocal else "")

        var activeApi = ApiClient.getApi(primaryIp, tokenParam)
        var senkronizeEdilenSayi = 0
        for (action in bekleyenEylemler) {
            try {
                suspend fun doSync(apiInstance: KasaApi): retrofit2.Response<*>? {
                    return when (action.type) {
                        "siparis" -> if (action.adisyon != null) apiInstance.siparisGonder(action.adisyon) else null
                        "hesapKapat" -> if (action.customerName != null) apiInstance.hesapKapat(mapOf("customer_name" to action.customerName)) else null
                        "update_status" -> if (action.customerName != null && action.status != null) apiInstance.guncelleDurum(mapOf("customer_name" to action.customerName, "status" to action.status)) else null
                        "yazdir" -> if (action.customerName != null) apiInstance.yazdir(mapOf("customer_name" to action.customerName)) else null
                        else -> null
                    }
                }

                var res: retrofit2.Response<*>? = null
                try {
                    res = doSync(activeApi)
                } catch (_: Exception) {
                    res = null
                }

                // Birincil uç noktada hata olursa (401, 400, 500 veya ağ kopması) hemen fallback dene!
                if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                    try {
                        val fallbackApi = ApiClient.getApi(fallbackIp, tokenParam)
                        val fallbackRes = doSync(fallbackApi)
                        if (fallbackRes != null && fallbackRes.isSuccessful) {
                            res = fallbackRes
                            activeApi = fallbackApi
                        }
                    } catch (_: Exception) {}
                }

                if (res != null && res.isSuccessful) {
                    hafiza.cevrimdisiEylemSil(action.id)
                    senkronizeEdilenSayi++
                } else if (res == null) {
                    // İki uç noktaya da ulaşılamadı (cihaz tamamen çevrimdışı)
                    break
                }
            } catch (e: Exception) {
                break
            }
        }
        if (senkronizeEdilenSayi > 0) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "✅ $senkronizeEdilenSayi Çevrimdışı İşlem Senkronize Edildi!", Toast.LENGTH_SHORT).show()
            }
        }
    } finally {
        isSyncingOfflineQueue.set(false)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(hafiza: HafizaYoneticisi, onLoginSuccess: () -> Unit) {
    var eslesmeKodu by remember { mutableStateOf(hafiza.garsonKoduOku()) }
    var garsonAdi by remember { mutableStateOf(hafiza.garsonAdiOku().ifEmpty { "Garson" }) }
    var garsonRengi by remember { mutableStateOf(hafiza.garsonRengiOku().ifEmpty { "#4CAF50" }) }
    var girisYapiliyor by remember { mutableStateOf(false) }
    var eskiGirisModu by remember { mutableStateOf(false) }
    var yoneticiKullaniciAdi by remember { mutableStateOf("") }
    var yoneticiSifre by remember { mutableStateOf("") }
    val context = LocalContext.current

    val renkPaleti = listOf(
        "#4CAF50", // 1. Yeşil
        "#10B981", // 2. Zümrüt Yeşili (Yeni)
        "#2196F3", // 3. Mavi
        "#38BDF8", // 4. Gökyüzü Mavisi (Yeni)
        "#6366F1", // 5. İndigo / Gece Mavisi (Yeni)
        "#8B5CF6", // 6. Lavanta / Menekşe (Yeni)
        "#9C27B0", // 7. Mor
        "#EC4899", // 8. Fuşya / Canlı Pembe (Yeni)
        "#E91E63", // 9. Pembe
        "#F44336", // 10. Kırmızı
        "#F97316", // 11. Mercan / Canlı Turuncu (Yeni)
        "#FF9800", // 12. Turuncu
        "#00BCD4", // 13. Turkuaz
        "#FFEB3B"  // 14. Sarı
    )

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0F0F0F)), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .background(Color(0xFF1E1E1E), androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                .border(1.dp, Color(0x33FFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("SARACAPP", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text(if (eskiGirisModu) "Yönetici Girişi" else "Garson Bağlantı Ekranı", color = Color.Gray, fontSize = 14.sp)
            Spacer(Modifier.height(24.dp))

            if (!eskiGirisModu) {
                fun doLogin(kodToUse: String, directToken: String? = null, shopIdToUse: String? = null, urlToUse: String? = null, localUrlToUse: String? = null) {
                    if (girisYapiliyor) return
                    val cleanCode = kodToUse.trim()
                    val tokenCandidate = if (!directToken.isNullOrEmpty()) directToken else cleanCode

                    if (tokenCandidate.length < 4) {
                        Toast.makeText(context, "Lütfen Kasa ekranındaki kodu girin!", Toast.LENGTH_SHORT).show()
                        return
                    }
                    if (garsonAdi.trim().isEmpty()) {
                        Toast.makeText(context, "Lütfen adınızı (nickname) girin!", Toast.LENGTH_SHORT).show()
                        return
                    }

                    val finalShopId = shopIdToUse ?: "sarac"
                    val finalUrl = urlToUse ?: "https://sarac.bilalgnd.shop"
                    val finalLocalUrl = localUrlToUse ?: hafiza.kasaYerelIpOku()

                    girisYapiliyor = true
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            var connected = false
                            var validToken = tokenCandidate
                            var usedUrl = finalUrl

                            try {
                                if (tokenCandidate.length == 6 && tokenCandidate.all { it.isDigit() }) {
                                    try {
                                        val testPairApi = ApiClient.getApi(finalUrl)
                                        val pairRes = testPairApi.pairWithCode(mapOf(
                                            "code" to cleanCode,
                                            "nickname" to garsonAdi.trim(),
                                            "color" to garsonRengi,
                                            "deviceId" to hafiza.cihazIdOku()
                                        ))
                                        if (pairRes.isSuccessful && pairRes.body()?.token != null) {
                                            connected = true
                                            validToken = pairRes.body()!!.token!!
                                        }
                                    } catch (_: Exception) {}
                                }

                                if (!connected) {
                                    var testApi = ApiClient.getApi(finalUrl, tokenCandidate)
                                    var verifyRes = testApi.menuGetir()
                                    if (verifyRes.isSuccessful) {
                                        connected = true
                                    } else {
                                        testApi = ApiClient.getApi(finalUrl, "123456")
                                        val fallbackRes = testApi.menuGetir()
                                        if (fallbackRes.isSuccessful) {
                                            connected = true
                                            validToken = "123456"
                                        }
                                    }
                                }
                            } catch (_: Exception) {
                                if (finalLocalUrl.isNotBlank()) {
                                    try {
                                        if (tokenCandidate.length == 6 && tokenCandidate.all { it.isDigit() }) {
                                            val localPairApi = ApiClient.getApi(finalLocalUrl)
                                            val pairRes = localPairApi.pairWithCode(mapOf(
                                                "code" to cleanCode,
                                                "nickname" to garsonAdi.trim(),
                                                "color" to garsonRengi,
                                                "deviceId" to hafiza.cihazIdOku()
                                            ))
                                            if (pairRes.isSuccessful && pairRes.body()?.token != null) {
                                                connected = true
                                                validToken = pairRes.body()!!.token!!
                                                usedUrl = finalLocalUrl
                                            }
                                        }
                                        if (!connected) {
                                            val localApi = ApiClient.getApi(finalLocalUrl, tokenCandidate)
                                            val localRes = localApi.menuGetir()
                                            if (localRes.isSuccessful) {
                                                connected = true
                                                usedUrl = finalLocalUrl
                                            }
                                        }
                                    } catch (_: Exception) {}
                                }
                            }

                            withContext(Dispatchers.Main) {
                                girisYapiliyor = false
                                if (connected) {
                                    hafiza.kasaIpKaydet(usedUrl)
                                    if (finalLocalUrl.isNotBlank()) hafiza.kasaYerelIpKaydet(finalLocalUrl)
                                    hafiza.kasaKullaniciAdiKaydet(finalShopId)
                                    hafiza.garsonKoduKaydet(cleanCode.ifEmpty { "QR" })
                                    hafiza.garsonAdiKaydet(garsonAdi.trim())
                                    hafiza.garsonRengiKaydet(garsonRengi)
                                    hafiza.kasaTokenKaydet(validToken)
                                    Toast.makeText(context, "✅ Kasaya Başarıyla Bağlanıldı!", Toast.LENGTH_SHORT).show()
                                    onLoginSuccess()
                                } else {
                                    hafiza.kasaIpKaydet(finalUrl)
                                    if (finalLocalUrl.isNotBlank()) hafiza.kasaYerelIpKaydet(finalLocalUrl)
                                    hafiza.kasaKullaniciAdiKaydet(finalShopId)
                                    hafiza.garsonKoduKaydet(cleanCode.ifEmpty { "QR" })
                                    hafiza.garsonAdiKaydet(garsonAdi.trim())
                                    hafiza.garsonRengiKaydet(garsonRengi)
                                    hafiza.kasaTokenKaydet(validToken.ifEmpty { "123456" })
                                    Toast.makeText(context, "⚡ Çevrimdışı Modda Açıldı (Sunucuya bağlanılamadı)", Toast.LENGTH_LONG).show()
                                    onLoginSuccess()
                                }
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                girisYapiliyor = false
                                Toast.makeText(context, "❌ Bağlantı Hatası: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }

                fun startQrScanner() {
                    try {
                        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE, Barcode.FORMAT_ALL_FORMATS).enableAutoZoom().build()
                        val scanner = GmsBarcodeScanning.getClient(context, options)
                        scanner.startScan().addOnSuccessListener { barcode ->
                            val rawVal = barcode.rawValue ?: barcode.displayValue ?: ""
                            if (rawVal.isNotEmpty()) {
                                var parsedCode = ""
                                var directToken: String? = null
                                var shopId: String? = null
                                var url: String? = null
                                var localUrl: String? = null
                                try {
                                    if (rawVal.trim().startsWith("{")) {
                                        val json = JSONObject(rawVal)
                                        if (json.optString("type") == "sarac_tv_pair" || json.has("sessionId")) {
                                            val sId = json.optString("sessionId")
                                            val lIp = hafiza.kasaYerelIpOku().trim()
                                            val tkn = hafiza.kasaTokenOku()
                                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                                                try {
                                                    val client = okhttp3.OkHttpClient()
                                                    val bodyJson = JSONObject().apply {
                                                        put("sessionId", sId)
                                                        put("localIp", lIp)
                                                    }.toString()
                                                    val reqBody = bodyJson.toRequestBody("application/json".toMediaTypeOrNull())
                                                    val approveUrl = "https://sarac.bilalgnd.shop/api/tv/approve"
                                                    val req = okhttp3.Request.Builder()
                                                        .url(approveUrl)
                                                        .post(reqBody)
                                                        .header("Authorization", "Bearer $tkn")
                                                        .build()
                                                    val res = client.newCall(req).execute()
                                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                        if (res.isSuccessful) {
                                                            Toast.makeText(context, "🎉 TV Başarıyla Eşlendi!", Toast.LENGTH_LONG).show()
                                                        } else {
                                                            Toast.makeText(context, "TV Eşleme Başarısız (${res.code})", Toast.LENGTH_LONG).show()
                                                        }
                                                    }
                                                } catch (e: Exception) {
                                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                        Toast.makeText(context, "TV Eşleme Hatası: ${e.message}", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                            return@addOnSuccessListener
                                        }
                                        parsedCode = json.optString("code", "")
                                        directToken = json.optString("token", "")
                                        shopId = json.optString("shopId", "sarac")
                                        url = json.optString("url", "https://sarac.bilalgnd.shop")
                                        localUrl = json.optString("localUrl", "")
                                    }
                                } catch (_: Exception) {}
                                if (parsedCode.isEmpty() && directToken.isNullOrEmpty()) {
                                    val regex = Regex("""\b\d{6}\b""")
                                    val match = regex.find(rawVal)
                                    parsedCode = match?.value ?: rawVal.trim()
                                }
                                if (parsedCode.isNotEmpty() || !directToken.isNullOrEmpty()) {
                                    eslesmeKodu = parsedCode
                                    if (!localUrl.isNullOrEmpty()) { hafiza.kasaYerelIpKaydet(localUrl) }
                                    doLogin(parsedCode, directToken, shopId, url, localUrl)
                                } else {
                                    Toast.makeText(context, "Geçersiz QR: $rawVal", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    } catch (e: Exception) { Toast.makeText(context, "QR Tarayıcı Açılamadı: ${e.message}", Toast.LENGTH_SHORT).show() }
                }

                Button(onClick = { startQrScanner() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)), modifier = Modifier.fillMaxWidth().height(48.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.QrCode, contentDescription = "QR Kod", tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("QR Kod Okutarak Bağlan", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0x33FFFFFF))
                    Text("  VEYA KOD İLE  ", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0x33FFFFFF))
                }
                Spacer(Modifier.height(14.dp))

                OutlinedTextField(value = garsonAdi, onValueChange = { garsonAdi = it }, label = { Text("Garson Adı / Rumuz", color = Color.Gray) }, textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium), singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = eslesmeKodu, onValueChange = { if (it.length <= 6) eslesmeKodu = it }, label = { Text("6 Haneli Kasa Kodu", color = Color.Gray) }, textStyle = androidx.compose.ui.text.TextStyle(color = Color(0xFF4CAF50), fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(16.dp))

                Text("Garson Rengi Seçin:", color = Color.LightGray, fontSize = 13.sp, modifier = Modifier.align(Alignment.Start))
                Spacer(Modifier.height(8.dp))
                FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    renkPaleti.forEach { hex ->
                        val isSelected = garsonRengi == hex
                        Box(modifier = Modifier.size(34.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).background(Color(android.graphics.Color.parseColor(hex))).border(if (isSelected) 3.dp else 0.dp, Color.White, androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).clickable { garsonRengi = hex }, contentAlignment = Alignment.Center) {
                            if (isSelected) androidx.compose.material3.Icon(Icons.Default.Check, contentDescription = null, tint = if (hex == "#FFEB3B") Color.Black else Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = { doLogin(eslesmeKodu) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)), modifier = Modifier.fillMaxWidth().height(48.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) {
                    if (girisYapiliyor) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    else Text("Kasaya Bağlan", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Button(onClick = { if (garsonAdi.trim().isEmpty()) { Toast.makeText(context, "Lütfen garson adı girin!", Toast.LENGTH_SHORT).show(); return@Button }; hafiza.garsonAdiKaydet(garsonAdi.trim()); hafiza.garsonRengiKaydet(garsonRengi); if (hafiza.kasaTokenOku().isEmpty()) { hafiza.kasaTokenKaydet("123456") }; Toast.makeText(context, "⚡ Çevrimdışı Modda Başlatıldı", Toast.LENGTH_SHORT).show(); onLoginSuccess() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)), modifier = Modifier.fillMaxWidth().height(40.dp).padding(top = 6.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) {
                    Text("⚡ Çevrimdışı Modda Başlat", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { eskiGirisModu = true }) { Text("Yönetici Girişi Yap ➔", color = Color.Gray, fontSize = 12.sp) }
            } else {
                // Yönetici (Kullanıcı Adı & Şifre) Giriş Modu
                OutlinedTextField(
                    value = yoneticiKullaniciAdi, onValueChange = { yoneticiKullaniciAdi = it },
                    label = { Text("Kullanıcı Adı", color = Color.Gray) },
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = yoneticiSifre, onValueChange = { yoneticiSifre = it },
                    label = { Text("Şifre", color = Color.Gray) },
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                    singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        if (girisYapiliyor) return@Button
                        girisYapiliyor = true
                        CoroutineScope(Dispatchers.IO).launch {
                            try {
                                val api = ApiClient.getApi("https://sarac.bilalgnd.shop", "")
                                val res = api.login(mapOf("username" to yoneticiKullaniciAdi.trim(), "password" to yoneticiSifre))
                                withContext(Dispatchers.Main) {
                                    girisYapiliyor = false
                                    if (res.isSuccessful && res.body()?.success == true) {
                                        val token = res.body()?.token ?: ""
                                        hafiza.kasaIpKaydet("https://sarac.bilalgnd.shop")
                                        hafiza.kasaKullaniciAdiKaydet(yoneticiKullaniciAdi.trim())
                                        hafiza.kasaSifreKaydet(yoneticiSifre)
                                        hafiza.kasaTokenKaydet(token)
                                        Toast.makeText(context, "Giriş Başarılı!", Toast.LENGTH_SHORT).show()
                                        onLoginSuccess()
                                    } else {
                                        Toast.makeText(context, "Hatalı giriş: ${res.body()?.error ?: "Bilinmeyen hata"}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    girisYapiliyor = false
                                    Toast.makeText(context, "Bağlantı Hatası: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3)),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                ) {
                    if (girisYapiliyor) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    else Text("Giriş Yap", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { eskiGirisModu = false }) {
                    Text("⬅ Garson Koduyla Girişe Dön", color = Color.Gray, fontSize = 12.sp)
                }
            }
        }
    }
}

val malzemeler_listesi = listOf("Soğan", "Domates", "Patates", "Ketçap", "Mayonez", "Turşu")
val ucretsiz_ekstra_listesi = listOf("Karışık", "Acılı", "Sade", "Soslu", "Gemi", "Kayık")
val odeme_listesi = listOf("POS", "NAKİT", "Paket")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val token = task.result
                android.util.Log.d("FCM", "FCM Token: $token")
                val defter = getSharedPreferences("SaracogluDefteri", android.content.Context.MODE_PRIVATE)
                defter.edit().putString("FCM_TOKEN", token).apply()
            }
        }

        enableEdgeToEdge()
        AppUpdater.checkOnLaunch(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color(0xFF0F0F0F), surface = Color(0xFF1E1E1E), primary = Color(0xFFF54E4E), onPrimary = Color.White)) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { AnaEkran() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppUpdater.checkIfDue(this)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AnaEkran() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val hafiza = remember { HafizaYoneticisi(context) }
    var gelismisAyarlarAcik by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    var isLoggedIn by remember { mutableStateOf(hafiza.kasaTokenOku().isNotBlank()) }

    if (!isLoggedIn) {
        LoginScreen(hafiza, onLoginSuccess = { isLoggedIn = true })
        return
    }

    var kategoriler by remember { mutableStateOf<List<Kategori>>(hafiza.kategorileriGetir()) }
    var malzemeler by remember { mutableStateOf<List<String>>(hafiza.malzemeleriGetir()) }
    var ucretsizEkstralar by remember { mutableStateOf<List<String>>(hafiza.ucretsizEkstralariGetir()) }
    var icecekMenusu by remember {
        mutableStateOf<List<Urun>>(
            kategoriler.find { it.name.contains("içecek", ignoreCase = true) || it.name.contains("icecek", ignoreCase = true) }?.items ?: emptyList()
        )
    }
    var ucretliEkstralar by remember { mutableStateOf<Map<String, Int>>(hafiza.ucretliEkstralariGetir()) }

    var siparisIcinAcilanUrun by remember { mutableStateOf<Urun?>(null) }
    var notDuzenlenecekKalem by remember { mutableStateOf<Pair<Adisyon, SiparisKalemi>?>(null) }
    var masaIsmiDuzenlenecekAdisyon by remember { mutableStateOf<Adisyon?>(null) }
    var siparisNotuDuzenlenecekAdisyon by remember { mutableStateOf<Adisyon?>(null) }

    val aktifSiparisler = remember {
        val baslangicMasalar = birlestirAktifSiparisler(hafiza.aktifMasalariGetir(), hafiza)
        hafiza.aktifMasalariKaydet(baslangicMasalar)
        mutableStateListOf<Adisyon>().apply { addAll(baslangicMasalar) }
    }
    var siparisEkraniAcik by remember { mutableStateOf(false) }
    var raporEkraniAcik by remember { mutableStateOf(false) }
    var masaBirlestirDialogAcik by remember { mutableStateOf(false) }
    var masaBirlestirOnSecim by remember { mutableStateOf<String?>(null) }
    var aktifMasaAdi by remember { mutableStateOf<String?>(null) }
    var yeniSiparisOlusturmaNotu by remember { mutableStateOf("") }
    val taslakKalemler = remember { mutableStateListOf<SiparisKalemi>() }
    var duzenlenenAdisyonIsmi by remember { mutableStateOf<String?>(null) }
    var guncellemeUrl by remember { mutableStateOf<String?>(null) }
    var garsonCagrisiMesaji by remember { mutableStateOf<String?>(null) }

    var kasaAyarPenceresiAcik by remember { mutableStateOf(false) }
    var sistemLoglariPenceresiAcik by remember { mutableStateOf(false) }
    var remoteTerminalAcik by remember { mutableStateOf(false) }
    var remoteFileManagerAcik by remember { mutableStateOf(false) }
    var sharedFilesAcik by remember { mutableStateOf(false) }

    val sekmeler = kategoriler.map { it.name.uppercase(Locale.getDefault()) }
    val menuler_listesi = kategoriler.map { it.items }
    val pagerState = rememberPagerState(pageCount = { sekmeler.size.coerceAtLeast(1) })
    var kasaOnline by remember { mutableStateOf(false) }

    var isLanMode by remember { mutableStateOf(false) }

    // İlk açılışta menüyü anında çek
    LaunchedEffect(isLoggedIn) {
        if (!isLoggedIn) return@LaunchedEffect
        val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
        val rawLocalIp = hafiza.kasaYerelIpOku().trim()
        val localIp = normalizeLocalIp(rawLocalIp)
        val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
        
        fun parseMenuBody(body: MenuResponse) {
            val newCats = body.categories ?: emptyList()
            val newExt = body.paidExtras ?: body.ekstralar ?: emptyMap()
            if (newCats.isNotEmpty()) {
                kategoriler = newCats
                ucretliEkstralar = newExt
                val drinksCat = newCats.find { it.name.contains("içecek", ignoreCase = true) || it.name.contains("icecek", ignoreCase = true) }
                icecekMenusu = drinksCat?.items ?: emptyList()
                hafiza.kategorileriKaydet(newCats)
                if (newExt.isNotEmpty()) hafiza.ucretliEkstralariKaydet(newExt)
            }
            if (!body.ingredients.isNullOrEmpty()) {
                malzemeler = body.ingredients
                hafiza.malzemeleriKaydet(body.ingredients)
            }
            if (!body.freeExtras.isNullOrEmpty()) {
                ucretsizEkstralar = body.freeExtras
                hafiza.ucretsizEkstralariKaydet(body.freeExtras)
            }
        }

        try {
            val api = ApiClient.getApi(cloudIp, token)
            var res = api.menuGetir()
            if (!res.isSuccessful || res.body()?.categories.isNullOrEmpty()) {
                res = api.menuGetirLegacy()
            }
            if (res.isSuccessful && res.body() != null) {
                parseMenuBody(res.body()!!)
            } else if (localIp.isNotBlank()) {
                val localApi = ApiClient.getApi(localIp, token)
                val localRes = localApi.menuGetir()
                if (localRes.isSuccessful && localRes.body() != null) {
                    parseMenuBody(localRes.body()!!)
                }
            }
        } catch (_: Exception) {
            if (localIp.isNotBlank()) {
                try {
                    val localApi = ApiClient.getApi(localIp, token)
                    val localRes = localApi.menuGetir()
                    if (localRes.isSuccessful && localRes.body() != null) {
                        parseMenuBody(localRes.body()!!)
                    }
                } catch (_: Exception) {}
            }
        }
    }

    LaunchedEffect(isLoggedIn) {
        if (!isLoggedIn) return@LaunchedEffect
        val wsClient = OkHttpClient.Builder()
            .connectTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
            .pingInterval(10, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        var activeWebSocket: WebSocket? = null
        var lastMenuFetchTime = 0L
        var fcmSent = false
        var preferCloud = true

        while (true) {
            val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
            val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
            val tokenParam = hafiza.kasaTokenOku().ifEmpty { "123456" }
            val devId = hafiza.cihazIdOku()

            // Determine active target IP: Always prefer Cloud first; fallback to Local IP if Cloud fails.
            if (activeWebSocket == null) {
                val targetToTry = if (preferCloud || localIp.isBlank()) cloudIp else localIp

                val wsUrl = when {
                    targetToTry.startsWith("https://") -> targetToTry.replace("https://", "wss://") + (if (targetToTry.endsWith("/")) "ws?token=$tokenParam&deviceId=$devId" else "/ws?token=$tokenParam&deviceId=$devId")
                    targetToTry.startsWith("http://") -> targetToTry.replace("http://", "ws://") + (if (targetToTry.endsWith("/")) "ws?token=$tokenParam&deviceId=$devId" else "/ws?token=$tokenParam&deviceId=$devId")
                    targetToTry.contains(".shop") || targetToTry.contains(".com") -> "wss://$targetToTry/ws?token=$tokenParam&deviceId=$devId"
                    else -> "ws://$targetToTry/ws?token=$tokenParam&deviceId=$devId"
                }

                val request = Request.Builder().url(wsUrl).build()
                activeWebSocket = wsClient.newWebSocket(request, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) { 
                        kasaOnline = true
                        isLanMode = (targetToTry == localIp)
                        preferCloud = (targetToTry != localIp)
                        try {
                            val regMsg = JSONObject()
                            regMsg.put("type", "register")
                            regMsg.put("deviceId", devId)
                            regMsg.put("role", "garson")
                            regMsg.put("name", hafiza.garsonAdiOku())
                            regMsg.put("color", hafiza.garsonRengiOku())
                            webSocket.send(regMsg.toString())
                        } catch (_: Exception) {}
                        sendLogToServer(context, "success", "WebSocket bağlantısı kuruldu ($targetToTry).")

                        CoroutineScope(Dispatchers.IO).launch {
                            try {
                                senkronizeEtCevrimdisiEylemler(
                                    context = context,
                                    hafiza = hafiza,
                                    isLanMode = isLanMode,
                                    localIp = hafiza.kasaYerelIpOku(),
                                    cloudIp = hafiza.kasaIpOku(),
                                    tokenParam = tokenParam
                                )
                            } catch (_: Exception) {}
                        }
                    }
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        try {
                            if (text.trim().startsWith("{")) {
                                val jsonObj = JSONObject(text)
                                val type = jsonObj.optString("type", "")
                                val action = jsonObj.optString("action", "")

                                if (type == "apk_guncelleme") {
                                    guncellemeUrl = jsonObj.optString("url")
                                } else if (action == "waiter_call" || type == "waiter_call") {
                                    val dataObj = jsonObj.optJSONObject("data")
                                    val callerName = dataObj?.optString("customerName", "")?.ifEmpty { null }
                                        ?: jsonObj.optString("customerName", "Masa")
                                    val tableNum = dataObj?.optString("table", "") ?: jsonObj.optString("table", "")
                                    val displayTitle = if (tableNum.isNotBlank()) "Masa $tableNum" else callerName

                                    CoroutineScope(Dispatchers.Main).launch {
                                        garsonCagrisiMesaji = "🔔 $displayTitle Garson Çağırıyor!"
                                        MyFirebaseMessagingService.sendNotification(
                                            context,
                                            "🔔 Garson Çağrısı!",
                                            "$displayTitle garson çağırıyor!"
                                        )
                                    }
                                } else if (action == "orders_update" || type == "orders_update") {
                                    val dataArr = jsonObj.optJSONArray("data")
                                    if (dataArr != null) {
                                        val gelenListe: List<Adisyon> = Gson().fromJson(dataArr.toString(), object : TypeToken<List<Adisyon>>() {}.type)
                                        CoroutineScope(Dispatchers.Main).launch {
                                            val birlestirilmis = birlestirAktifSiparisler(gelenListe, hafiza)
                                            aktifSiparisler.clear()
                                            aktifSiparisler.addAll(birlestirilmis)
                                            hafiza.aktifMasalariKaydet(birlestirilmis)
                                        }
                                    }
                                }
                            } else {
                                val gelenListe: List<Adisyon> = Gson().fromJson(text, object : TypeToken<List<Adisyon>>() {}.type)
                                CoroutineScope(Dispatchers.Main).launch {
                                    val birlestirilmis = birlestirAktifSiparisler(gelenListe, hafiza)
                                    aktifSiparisler.clear()
                                    aktifSiparisler.addAll(birlestirilmis)
                                    hafiza.aktifMasalariKaydet(birlestirilmis)
                                    if (duzenlenenAdisyonIsmi != null && birlestirilmis.none { it.musteriAdi == duzenlenenAdisyonIsmi }) {
                                        if (aktifMasaAdi == duzenlenenAdisyonIsmi) aktifMasaAdi = null
                                        duzenlenenAdisyonIsmi = null
                                        taslakKalemler.clear()
                                    }
                                }
                            }
                        } catch (e: Exception) {}
                    }
                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { 
                        if (kasaOnline) sendLogToServer(context, "warning", "WebSocket bağlantısı koptu.")
                        kasaOnline = false; activeWebSocket = null
                        preferCloud = (targetToTry == localIp)
                    }
                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { 
                        if (kasaOnline) sendLogToServer(context, "error", "WebSocket bağlantı hatası.")
                        kasaOnline = false; activeWebSocket = null 
                        preferCloud = (targetToTry == localIp)
                    }
                })
            }

            // 3. Menü alma işlemini asenkron çalıştırma (Ana döngüyü bloklamaz)
            val now = System.currentTimeMillis()
            if (kategoriler.isEmpty() || (now - lastMenuFetchTime > 30000L)) {
                lastMenuFetchTime = now
                CoroutineScope(Dispatchers.IO).launch {
                    val rawLocal = hafiza.kasaYerelIpOku().trim()
                    val normalizedLocal = normalizeLocalIp(rawLocal)
                    val activeApiIp = if (isLanMode && normalizedLocal.isNotBlank()) normalizedLocal else (if (normalizedLocal.isNotBlank()) normalizedLocal else cloudIp)
                    try {
                        val api = ApiClient.getApi(activeApiIp, tokenParam)
                        var menuRes = api.menuGetir()
                        if (!menuRes.isSuccessful || menuRes.body()?.categories.isNullOrEmpty()) {
                            menuRes = api.menuGetirLegacy()
                        }
                        if (menuRes.isSuccessful && menuRes.body() != null) {
                            val body = menuRes.body()!!
                            val newCats = body.categories ?: emptyList()
                            val newExt = body.paidExtras ?: body.ekstralar ?: emptyMap()
                            if (newCats.isNotEmpty()) {
                                withContext(Dispatchers.Main) {
                                    kategoriler = newCats
                                    ucretliEkstralar = newExt
                                    val drinksCat = newCats.find { it.name.contains("içecek", ignoreCase = true) || it.name.contains("icecek", ignoreCase = true) }
                                    icecekMenusu = drinksCat?.items ?: emptyList()
                                }
                                hafiza.kategorileriKaydet(newCats)
                                if (newExt.isNotEmpty()) hafiza.ucretliEkstralariKaydet(newExt)
                            }
                            if (!body.ingredients.isNullOrEmpty()) {
                                withContext(Dispatchers.Main) { malzemeler = body.ingredients }
                                hafiza.malzemeleriKaydet(body.ingredients)
                            }
                            if (!body.freeExtras.isNullOrEmpty()) {
                                withContext(Dispatchers.Main) { ucretsizEkstralar = body.freeExtras }
                                hafiza.ucretsizEkstralariKaydet(body.freeExtras)
                            }
                        }
                    } catch (e: Exception) {}
                }
            }

            // 4. FCM Token kaydını asenkron gönderme
            if (!fcmSent) {
                val tokenVar = hafiza.fcmTokenOku()
                if (tokenVar.isNotBlank()) {
                    fcmSent = true
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val api = ApiClient.getApi(cloudIp, tokenParam)
                            api.fcmTokenKaydet(mapOf("token" to tokenVar))
                        } catch (e: Exception) {
                            fcmSent = false
                        }
                    }
                }
            }
            // 5. Periyodik Çevrimdışı Eylem Senkronizasyonu
            if (hafiza.cevrimdisiEylemleriGetir().isNotEmpty()) {
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        senkronizeEtCevrimdisiEylemler(
                            context = context,
                            hafiza = hafiza,
                            isLanMode = isLanMode,
                            localIp = hafiza.kasaYerelIpOku(),
                            cloudIp = hafiza.kasaIpOku(),
                            tokenParam = tokenParam
                        )
                    } catch (_: Exception) {}
                }
            }

            delay(2000)
        }
    }

    BackHandler(enabled = siparisEkraniAcik || raporEkraniAcik || aktifMasaAdi != null) {
        if (aktifMasaAdi != null) { aktifMasaAdi = null; taslakKalemler.clear(); duzenlenenAdisyonIsmi = null }
        else if (raporEkraniAcik) raporEkraniAcik = false
        else if (siparisEkraniAcik) siparisEkraniAcik = false
    }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        if (duzenlenenAdisyonIsmi != null) Text("$duzenlenenAdisyonIsmi İlave", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                        else if (!aktifMasaAdi.isNullOrBlank()) Text(aktifMasaAdi!!, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                        else if (taslakKalemler.isNotEmpty()) Text("Yeni Sipariş", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                        else if (siparisEkraniAcik) Text("Açık Masalar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                        else if (raporEkraniAcik) Text("Günlük Rapor", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                        else {
                            val hapticFeedback = LocalHapticFeedback.current
                            val universityRomanBold = FontFamily(Font(R.font.university_roman_bold))
                            Text("VANTAGE", fontFamily = universityRomanBold, color = Color.White, fontSize = 26.sp, letterSpacing = 2.sp, modifier = Modifier.pointerInput(Unit) {
                                detectTapGestures(
                                    onLongPress = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDoubleTap = {
                                        if (isBossModeUnlocked) {
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                            coroutineScope.launch {
                                                try {
                                                    val api = ApiClient.getApi(hafiza.kasaIpOku(), "")
                                                    val tokenRsp = api.bossTokenGetir("saracoglu_boss_2026")
                                                    
                                                    if (tokenRsp.isSuccessful && tokenRsp.body() != null) {
                                                        val newToken = tokenRsp.body()!!.token
                                                        hafiza.kasaTokenKaydet(newToken)
                                                        
                                                        withContext(Dispatchers.Main) {
                                                            Toast.makeText(context, "Boss Login 🔑", Toast.LENGTH_SHORT).show()
                                                        }
                                                        
                                                        val rsp = ApiClient.getApi(hafiza.kasaIpOku(), newToken).menuGetir()
                                                        if (rsp.isSuccessful) {
                                                            kasaOnline = true
                                                            val v = rsp.body()
                                                            if (v?.categories != null) {
                                                                kategoriler = v.categories
                                                            }
                                                            if (v?.ekstralar != null) ucretliEkstralar = v.ekstralar
                                                        }
                                                    } else {
                                                        withContext(Dispatchers.Main) {
                                                            Toast.makeText(context, "Boss Login Başarısız!", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
} catch (e: Exception) {
                                                    withContext(Dispatchers.Main) {
                                                        Toast.makeText(context, "Ağ Hatası: Kasa bulunamadı", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            })
                        }
                        if (aktifMasaAdi == null && !siparisEkraniAcik && !raporEkraniAcik) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (kasaOnline) {
                                    if (isLanMode) {
                                        Text("🟠 Kasa Bağlı (Yerel Ağ)", color = Color(0xFFFFA000), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Text("🟢 Kasa Bağlı (Bulut)", color = Color(0xFF4CAF50), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                } else {
                                    Text("🔴 Bağlantı Yok", color = Color(0xFFF44336), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                },
                navigationIcon = { if (siparisEkraniAcik || raporEkraniAcik) TextButton(onClick = { siparisEkraniAcik = false; raporEkraniAcik = false }) { Text("< Geri", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) } },
                actions = {
                    if (aktifMasaAdi == null && !siparisEkraniAcik && !raporEkraniAcik) {
                        val garsonAdi = hafiza.garsonAdiOku()
                        val garsonRengiHex = hafiza.garsonRengiOku()
                        if (garsonAdi.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .background(
                                        try { Color(android.graphics.Color.parseColor(garsonRengiHex)) } catch(e: Exception) { Color(0xFF4CAF50) },
                                        androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("👤 $garsonAdi", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        androidx.compose.material3.IconButton(onClick = { raporEkraniAcik = true }) {
                            androidx.compose.material3.Icon(Icons.Default.Assessment, contentDescription = "Rapor", tint = Color.White)
                        }
                        Box(
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(48.dp)
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onTap = {
                                                kasaAyarPenceresiAcik = true
                                                gelismisAyarlarAcik = false
                                            },
                                            onLongPress = {
                                                kasaAyarPenceresiAcik = true
                                                gelismisAyarlarAcik = true
                                                Toast.makeText(context, "Gelişmiş Mod Aktif (TopBar)", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.material3.Icon(Icons.Default.Settings, contentDescription = "Ayarlar", tint = Color.White)
                            }
                    } else if (siparisEkraniAcik && aktifMasaAdi == null && !raporEkraniAcik) {
                        val webSayisi = aktifSiparisler.count { isWebOrder(it) }
                        if (webSayisi >= 2) {
                            TextButton(
                                onClick = {
                                    masaBirlestirOnSecim = null
                                    masaBirlestirDialogAcik = true
                                },
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .background(Color(0xFF2563EB), RoundedCornerShape(10.dp))
                                    .height(36.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                            ) {
                                Text("🔗 Birleştir ($webSayisi)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (aktifMasaAdi != null || taslakKalemler.isNotEmpty()) Color(0xFF00C853) else Color.Black)
            )
        },
        bottomBar = {
            if (aktifMasaAdi != null || taslakKalemler.isNotEmpty()) {
                Surface(
                    color = Color.Black,
                    shadowElevation = 24.dp,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        OutlinedTextField(
                            value = yeniSiparisOlusturmaNotu,
                            onValueChange = { yeniSiparisOlusturmaNotu = it },
                            placeholder = { Text("Sipariş notu...", color = Color.Gray, fontSize = 14.sp) },
                            singleLine = true,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00C853),
                                unfocusedBorderColor = Color(0xFF333333),
                                focusedContainerColor = Color(0xFF1E1E1E),
                                unfocusedContainerColor = Color(0xFF1E1E1E)
                            ),
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            leadingIcon = { androidx.compose.material3.Icon(Icons.Default.NoteAlt, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp)) }
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Toplam Tutar", color = Color.LightGray, fontSize = 12.sp)
                                Text("${taslakKalemler.sumOf { it.fiyat }} ₺", color = Color(0xFF00C853), fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { aktifMasaAdi = null; taslakKalemler.clear(); duzenlenenAdisyonIsmi = null; yeniSiparisOlusturmaNotu = "" },
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF333333)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("İptal", color = Color.LightGray, fontSize = 14.sp)
                                }
                                Button(
                                    onClick = {
                                        if (taslakKalemler.isEmpty()) {
                                            Toast.makeText(context, "Lütfen en az bir ürün seçin!", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        val isDuzenleme = (duzenlenenAdisyonIsmi != null)
                                        val finalMasaAdi = if (isDuzenleme) {
                                            duzenlenenAdisyonIsmi!!
                                        } else if (!aktifMasaAdi.isNullOrBlank() && !aktifMasaAdi.equals("Masa", ignoreCase = true) && !aktifMasaAdi!!.startsWith("Sıra ", ignoreCase = true) && !aktifMasaAdi!!.startsWith("Sira ", ignoreCase = true)) {
                                            var candidate = aktifMasaAdi!!.trim()
                                            if (candidate.all { it.isDigit() }) {
                                                candidate = "Masa $candidate"
                                            }
                                            var unique = candidate
                                            var counter = 2
                                            while (aktifSiparisler.any { it.musteriAdi.equals(unique, ignoreCase = true) }) {
                                                unique = "$candidate ($counter)"
                                                counter++
                                            }
                                            unique
                                        } else {
                                            getNextMasaAdi(aktifSiparisler)
                                        }

                                        val adisyon = Adisyon(
                                            musteriAdi = finalMasaAdi,
                                            saat = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                                            kalemler = taslakKalemler.toList(),
                                            toplamTutar = taslakKalemler.sumOf { it.fiyat },
                                            durum = "waiting",
                                            siparisNotu = yeniSiparisOlusturmaNotu.ifEmpty { null },
                                            renk = hafiza.garsonRengiOku(),
                                            createdBy = hafiza.garsonAdiOku().ifEmpty { "Garson" },
                                            isUpdated = isDuzenleme
                                        )

                                        sonKapatilanMasalar.remove(adisyon.musteriAdi)
                                        if (isDuzenleme) {
                                            val idx = aktifSiparisler.indexOfFirst { it.musteriAdi == duzenlenenAdisyonIsmi }
                                            if (idx != -1) {
                                                aktifSiparisler[idx] = adisyon
                                            } else {
                                                aktifSiparisler.add(0, adisyon)
                                            }
                                        } else {
                                            aktifSiparisler.add(0, adisyon)
                                        }
                                        hafiza.aktifMasalariKaydet(aktifSiparisler)

                                        val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                        val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                        val token = hafiza.kasaTokenOku().ifEmpty { "123456" }

                                        val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                        val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")

                                        // Formu sıfırla
                                        aktifMasaAdi = null; taslakKalemler.clear(); duzenlenenAdisyonIsmi = null; yeniSiparisOlusturmaNotu = ""

                                        CoroutineScope(Dispatchers.IO).launch {
                                            try {
                                                var res: retrofit2.Response<Void>? = null
                                                try {
                                                    res = ApiClient.getApi(primaryIp, token).siparisGonder(adisyon)
                                                } catch (_: Exception) {
                                                    res = null
                                                }

                                                if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                                    try {
                                                        res = ApiClient.getApi(fallbackIp, token).siparisGonder(adisyon)
                                                    } catch (_: Exception) {}
                                                }

                                                if (res != null && res.isSuccessful) {
                                                    sendLogToServer(context, "success", "Sipariş gönderildi: ${adisyon.musteriAdi}")
                                                    withContext(Dispatchers.Main) { Toast.makeText(context, "✅ Kasaya Gitti!", Toast.LENGTH_SHORT).show() }
                                                } else {
                                                    hafiza.cevrimdisiSiparisEkle(adisyon)
                                                    withContext(Dispatchers.Main) { Toast.makeText(context, "⚡ Çevrimdışı Kaydedildi (Kasa bağlanınca gidecek)", Toast.LENGTH_SHORT).show() }
                                                }
                                            } catch (e: Exception) {
                                                hafiza.cevrimdisiSiparisEkle(adisyon)
                                                withContext(Dispatchers.Main) { Toast.makeText(context, "⚡ Çevrimdışı Kaydedildi (Kasa bağlanınca gidecek)", Toast.LENGTH_SHORT).show() }
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (kasaOnline) Color(0xFF00C853) else Color(0xFFD97706)),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
                                    modifier = Modifier.height(48.dp),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                                ) {
                                    Text(if (kasaOnline) "Gönder" else "Çevrimdışı Kaydet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (!siparisEkraniAcik && !raporEkraniAcik && aktifSiparisler.isNotEmpty() && aktifMasaAdi == null) {
                ExtendedFloatingActionButton(onClick = { siparisEkraniAcik = true }, containerColor = Color(0xFFD84315), contentColor = Color.White) { Text("Masalar (${aktifSiparisler.size})", fontWeight = FontWeight.Bold, fontSize = 20.sp) }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            if (false) {
            } else if (remoteFileManagerAcik) {
                RemoteFileManagerScreen(onBack = { remoteFileManagerAcik = false })
            } else if (sharedFilesAcik) {
                SharedFilesScreen(onBack = { sharedFilesAcik = false })
            } else if (remoteTerminalAcik) {
                RemoteTerminalScreen(onBack = { remoteTerminalAcik = false })
            } else if (raporEkraniAcik) {
                RaporEkrani(hafiza)
            } else if (!siparisEkraniAcik) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (sekmeler.isNotEmpty()) {
                        if (sekmeler.size <= 4) {
                            TabRow(
                                selectedTabIndex = pagerState.currentPage, containerColor = Color(0xFF0F0F0F), contentColor = Color.White,
                                indicator = { tabPositions ->
                                    if (pagerState.currentPage < tabPositions.size) {
                                        TabRowDefaults.Indicator(Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]), color = Color(0xFFF54E4E), height = 4.dp)
                                    }
                                }
                            ) {
                                sekmeler.forEachIndexed { index, sekme ->
                                    Tab(selected = pagerState.currentPage == index, onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                                        text = { Text(sekme, fontSize = 14.sp, fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Medium, color = if (pagerState.currentPage == index) Color(0xFFF54E4E) else Color.LightGray, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                }
                            }
                        } else {
                            ScrollableTabRow(
                                selectedTabIndex = pagerState.currentPage, containerColor = Color(0xFF0F0F0F), contentColor = Color.White,
                                edgePadding = 0.dp,
                                indicator = { tabPositions ->
                                    if (pagerState.currentPage < tabPositions.size) {
                                        TabRowDefaults.Indicator(Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]), color = Color(0xFFF54E4E), height = 4.dp)
                                    }
                                }
                            ) {
                                sekmeler.forEachIndexed { index, sekme ->
                                    Tab(selected = pagerState.currentPage == index, onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                                        text = { Text(sekme, fontSize = 14.sp, fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Medium, color = if (pagerState.currentPage == index) Color(0xFFF54E4E) else Color.LightGray, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                }
                            }
                        }
                    }

                    if (kategoriler.isEmpty()) {
                        kategoriler = varsayilanKategorileriGetir()
                    }
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { sayfaIndexi ->
                            if (sayfaIndexi >= 0 && sayfaIndexi < menuler_listesi.size) {
                                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp)
                                ) {
                                    items(menuler_listesi[sayfaIndexi]) { urun ->
                                        UrunKarti(urun, onClick = { siparisIcinAcilanUrun = urun }, onLongClick = { })
                                    }
                                }
                            }
                        }
                }
            } else {
                val webCount = aktifSiparisler.count { isWebOrder(it) }
                LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(aktifSiparisler) { adisyon ->
                        AdisyonKarti(
                            adisyon = adisyon,
                            birlestirClick = if (isWebOrder(adisyon) && webCount >= 2) {
                                {
                                    masaBirlestirOnSecim = adisyon.musteriAdi
                                    masaBirlestirDialogAcik = true
                                }
                            } else null,
                            hazirlandiClick = {
                                val yeniDurum = if (adisyon.durum == "prepared") "waiting" else "prepared"
                                val index = aktifSiparisler.indexOfFirst { it.musteriAdi == adisyon.musteriAdi }
                                if (index != -1) {
                                    aktifSiparisler[index] = aktifSiparisler[index].copy(durum = yeniDurum)
                                    hafiza.aktifMasalariKaydet(aktifSiparisler)
                                }
                                CoroutineScope(Dispatchers.IO).launch {
                                    try {
                                        val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                        val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                        val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                        val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                        val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")

                                        var res: retrofit2.Response<Void>? = null
                                        try {
                                            res = ApiClient.getApi(primaryIp, token).guncelleDurum(mapOf("customer_name" to adisyon.musteriAdi, "status" to yeniDurum))
                                        } catch (_: Exception) { res = null }
                                        if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                            try { res = ApiClient.getApi(fallbackIp, token).guncelleDurum(mapOf("customer_name" to adisyon.musteriAdi, "status" to yeniDurum)) } catch (_: Exception) {}
                                        }
                                        if (res == null || !res.isSuccessful) {
                                            hafiza.cevrimdisiEylemEkle(OfflineAction(type = "update_status", customerName = adisyon.musteriAdi, status = yeniDurum))
                                        }
                                    } catch (_: Exception) {
                                        hafiza.cevrimdisiEylemEkle(OfflineAction(type = "update_status", customerName = adisyon.musteriAdi, status = yeniDurum))
                                    }
                                }
                            },
                            durumDegistirClick = { yeniDurum ->
                                val index = aktifSiparisler.indexOfFirst { it.musteriAdi == adisyon.musteriAdi }
                                if (index != -1) {
                                    aktifSiparisler[index] = aktifSiparisler[index].copy(durum = yeniDurum)
                                    hafiza.aktifMasalariKaydet(aktifSiparisler)
                                }
                                CoroutineScope(Dispatchers.IO).launch {
                                    try {
                                        val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                        val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                        val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                        val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                        val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")
                                        var res: retrofit2.Response<Void>? = null
                                        try {
                                            res = ApiClient.getApi(primaryIp, token).guncelleDurum(mapOf("customer_name" to adisyon.musteriAdi, "status" to yeniDurum))
                                        } catch (_: Exception) { res = null }
                                        if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                            try { res = ApiClient.getApi(fallbackIp, token).guncelleDurum(mapOf("customer_name" to adisyon.musteriAdi, "status" to yeniDurum)) } catch (_: Exception) {}
                                        }
                                        if (res == null || !res.isSuccessful) {
                                            hafiza.cevrimdisiEylemEkle(OfflineAction(type = "update_status", customerName = adisyon.musteriAdi, status = yeniDurum))
                                        }
                                    } catch (_: Exception) {
                                        hafiza.cevrimdisiEylemEkle(OfflineAction(type = "update_status", customerName = adisyon.musteriAdi, status = yeniDurum))
                                    }
                                }
                            },
                            kalemDurumClick = { indices, nextItemStatus ->
                                val index = aktifSiparisler.indexOfFirst { it.musteriAdi == adisyon.musteriAdi }
                                if (index != -1) {
                                    val curOrd = aktifSiparisler[index]
                                    val updatedItems = curOrd.kalemler.mapIndexed { i, k ->
                                        if (i in indices) k.copy(itemStatus = nextItemStatus) else k
                                    }
                                    val allServed = updatedItems.isNotEmpty() && updatedItems.all { (it.itemStatus ?: "").lowercase(Locale.ROOT) == "served" }
                                    val isPaketLike = isTgoOrder(curOrd) || isPaketOrder(curOrd)
                                    val nextOrdStatus = when {
                                        allServed -> if (isPaketLike) "yola_cikti" else "served"
                                        curOrd.durum.lowercase(Locale.ROOT) in listOf("served", "servis_edildi", "yola_cikti") -> "prepared"
                                        else -> curOrd.durum
                                    }
                                    aktifSiparisler[index] = curOrd.copy(kalemler = updatedItems, durum = nextOrdStatus)
                                    hafiza.aktifMasalariKaydet(aktifSiparisler)
                                    val payload = mutableMapOf(
                                        "customer_name" to adisyon.musteriAdi,
                                        "status" to nextOrdStatus,
                                        "item_indices" to indices.joinToString(","),
                                        "item_status" to nextItemStatus
                                    )
                                    CoroutineScope(Dispatchers.IO).launch {
                                        try {
                                            val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                            val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                            val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                            val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                            val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")
                                            var res: retrofit2.Response<Void>? = null
                                            try {
                                                res = ApiClient.getApi(primaryIp, token).guncelleDurum(payload)
                                            } catch (_: Exception) { res = null }
                                            if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                                try { res = ApiClient.getApi(fallbackIp, token).guncelleDurum(payload) } catch (_: Exception) {}
                                            }
                                            if (res == null || !res.isSuccessful) {
                                                hafiza.cevrimdisiEylemEkle(OfflineAction(type = "update_status", customerName = adisyon.musteriAdi, status = nextOrdStatus))
                                            }
                                        } catch (_: Exception) {
                                            hafiza.cevrimdisiEylemEkle(OfflineAction(type = "update_status", customerName = adisyon.musteriAdi, status = nextOrdStatus))
                                        }
                                    }
                                }
                            },
                            tamamlandiClick = {
                                sonKapatilanMasalar[adisyon.musteriAdi] = System.currentTimeMillis()
                                aktifSiparisler.removeAll { it.musteriAdi == adisyon.musteriAdi }
                                hafiza.aktifMasalariKaydet(aktifSiparisler)
                                if (aktifMasaAdi == adisyon.musteriAdi) {
                                    aktifMasaAdi = null
                                    taslakKalemler.clear()
                                    duzenlenenAdisyonIsmi = null
                                }
                                CoroutineScope(Dispatchers.IO).launch {
                                    try {
                                        val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                        val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                        val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                        val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                        val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")

                                        var res: retrofit2.Response<Void>? = null
                                        try {
                                            res = ApiClient.getApi(primaryIp, token).hesapKapat(mapOf("customer_name" to adisyon.musteriAdi))
                                        } catch (_: Exception) { res = null }
                                        if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                            try { res = ApiClient.getApi(fallbackIp, token).hesapKapat(mapOf("customer_name" to adisyon.musteriAdi)) } catch (_: Exception) {}
                                        }
                                        if (res == null || !res.isSuccessful) {
                                            hafiza.cevrimdisiEylemEkle(OfflineAction(type = "hesapKapat", customerName = adisyon.musteriAdi))
                                            withContext(Dispatchers.Main) { Toast.makeText(context, "⚡ Hesap Çevrimdışı Kapatıldı (Kasa bağlanınca iletilecek)", Toast.LENGTH_SHORT).show() }
                                        }
                                    } catch (_: Exception) {
                                        hafiza.cevrimdisiEylemEkle(OfflineAction(type = "hesapKapat", customerName = adisyon.musteriAdi))
                                    }
                                }
                            },
                            kalemSilClick = { silinmekIstenenKalem ->
                                val orderIndex = aktifSiparisler.indexOfFirst { it.musteriAdi == adisyon.musteriAdi }
                                if (orderIndex != -1) {
                                    val yeniKalemler = aktifSiparisler[orderIndex].kalemler.toMutableList()
                                    yeniKalemler.remove(silinmekIstenenKalem)

                                    if (yeniKalemler.isEmpty()) {
                                        sonKapatilanMasalar[adisyon.musteriAdi] = System.currentTimeMillis()
                                        aktifSiparisler.removeAt(orderIndex)
                                        hafiza.aktifMasalariKaydet(aktifSiparisler)
                                        if (aktifMasaAdi == adisyon.musteriAdi) {
                                            aktifMasaAdi = null
                                            taslakKalemler.clear()
                                            duzenlenenAdisyonIsmi = null
                                        }
                                        CoroutineScope(Dispatchers.IO).launch {
                                            try {
                                                val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                                val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                                val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                                val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                                val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")

                                                var res: retrofit2.Response<Void>? = null
                                                try {
                                                    res = ApiClient.getApi(primaryIp, token).hesapKapat(mapOf("customer_name" to adisyon.musteriAdi))
                                                } catch (_: Exception) { res = null }
                                                if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                                    try { res = ApiClient.getApi(fallbackIp, token).hesapKapat(mapOf("customer_name" to adisyon.musteriAdi)) } catch (_: Exception) {}
                                                }
                                                if (res == null || !res.isSuccessful) {
                                                    hafiza.cevrimdisiEylemEkle(OfflineAction(type = "hesapKapat", customerName = adisyon.musteriAdi))
                                                }
                                            } catch (_: Exception) {
                                                hafiza.cevrimdisiEylemEkle(OfflineAction(type = "hesapKapat", customerName = adisyon.musteriAdi))
                                            }
                                        }
                                    } else {
                                        aktifSiparisler[orderIndex] = aktifSiparisler[orderIndex].copy(kalemler = yeniKalemler, toplamTutar = yeniKalemler.sumOf { it.fiyat }, isUpdated = true)
                                        val guncelAdisyon = aktifSiparisler[orderIndex]
                                        hafiza.aktifMasalariKaydet(aktifSiparisler)
                                        CoroutineScope(Dispatchers.IO).launch {
                                            try {
                                                val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                                val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                                val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                                val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                                val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")

                                                var res: retrofit2.Response<Void>? = null
                                                try {
                                                    res = ApiClient.getApi(primaryIp, token).siparisGonder(guncelAdisyon)
                                                } catch (_: Exception) { res = null }
                                                if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                                    try { res = ApiClient.getApi(fallbackIp, token).siparisGonder(guncelAdisyon) } catch (_: Exception) {}
                                                }
                                                if (res == null || !res.isSuccessful) {
                                                    hafiza.cevrimdisiSiparisEkle(guncelAdisyon)
                                                }
                                            } catch (_: Exception) {
                                                hafiza.cevrimdisiSiparisEkle(guncelAdisyon)
                                            }
                                        }
                                    }
                                }
                            },
                            ilaveClick = { aktifMasaAdi = adisyon.musteriAdi; taslakKalemler.clear(); taslakKalemler.addAll(adisyon.kalemler.map { it.copy(notlar = it.notlar.replace("[YENİ]", "").trim()) }); duzenlenenAdisyonIsmi = adisyon.musteriAdi; siparisEkraniAcik = false },
                            notDuzenleClick = { kalem -> notDuzenlenecekKalem = Pair(adisyon, kalem) },
                            yazdirClick = {
                                CoroutineScope(Dispatchers.IO).launch {
                                    try {
                                        val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                        val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                        val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                        val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                        val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")

                                        var res: retrofit2.Response<Void>? = null
                                        try {
                                            res = ApiClient.getApi(primaryIp, token).yazdir(mapOf("customer_name" to adisyon.musteriAdi))
                                        } catch (_: Exception) { res = null }
                                        if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                            try { res = ApiClient.getApi(fallbackIp, token).yazdir(mapOf("customer_name" to adisyon.musteriAdi)) } catch (_: Exception) {}
                                        }
                                        withContext(Dispatchers.Main) {
                                            if (res != null && res.isSuccessful) {
                                                Toast.makeText(context, "🖨️ Yazdırma isteği gönderildi", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "❌ Yazdırma isteği iletilemedi", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } catch (_: Exception) {
                                        withContext(Dispatchers.Main) { Toast.makeText(context, "❌ Yazdırma isteği iletilemedi", Toast.LENGTH_SHORT).show() }
                                    }
                                }
                            },
                            yolaCiktiClick = {
                                if (!kasaOnline) {
                                    Toast.makeText(context, "❌ Bağlantı Yok!", Toast.LENGTH_SHORT).show()
                                    return@AdisyonKarti
                                }
                                CoroutineScope(Dispatchers.IO).launch {
                                    try {
                                        val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                        val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                        val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                        val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                        val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")

                                        var res: retrofit2.Response<Void>? = null
                                        try {
                                            res = ApiClient.getApi(primaryIp, token).guncelleDurum(mapOf("customer_name" to adisyon.musteriAdi, "status" to "yola_cikti"))
                                        } catch (_: Exception) { res = null }
                                        if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                            try { res = ApiClient.getApi(fallbackIp, token).guncelleDurum(mapOf("customer_name" to adisyon.musteriAdi, "status" to "yola_cikti")) } catch (_: Exception) {}
                                        }
                                    } catch (_: Exception) {}
                                }
                            },
                            masaIsmiDuzenleClick = { masaIsmiDuzenlenecekAdisyon = adisyon },
                            siparisNotuDuzenleClick = { siparisNotuDuzenlenecekAdisyon = adisyon }
                        )
                    }
                }
            }
        }

        if (notDuzenlenecekKalem != null) {
            val (adisyon, kalem) = notDuzenlenecekKalem!!
            var yeniNot by remember { mutableStateOf(kalem.notlar) }
            AlertDialog(
                onDismissRequest = { notDuzenlenecekKalem = null }, containerColor = Color(0xFF242424),
                title = { Text("Not Düzenle", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) },
                text = { OutlinedTextField(value = yeniNot, onValueChange = { yeniNot = it }, label = { Text("Örn: Çok pişsin") }, modifier = Modifier.fillMaxWidth(), textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp)) },
                confirmButton = {
                    Button(onClick = {
                        val adisyonIndex = aktifSiparisler.indexOfFirst { it.musteriAdi == adisyon.musteriAdi }
                        if (adisyonIndex != -1) {
                            val yeniKalemler = aktifSiparisler[adisyonIndex].kalemler.toMutableList()
                            val kalemIndex = yeniKalemler.indexOf(kalem)
                            if (kalemIndex != -1) {
                                yeniKalemler[kalemIndex] = yeniKalemler[kalemIndex].copy(notlar = yeniNot.trim())
                                aktifSiparisler[adisyonIndex] = aktifSiparisler[adisyonIndex].copy(kalemler = yeniKalemler, isUpdated = true)
                                val guncelAdisyon = aktifSiparisler[adisyonIndex]
                                hafiza.aktifMasalariKaydet(aktifSiparisler)
                                CoroutineScope(Dispatchers.IO).launch {
                                    try {
                                        val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                        val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                        val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                        val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                        val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")

                                        var res: retrofit2.Response<Void>? = null
                                        try {
                                            res = ApiClient.getApi(primaryIp, token).siparisGonder(guncelAdisyon)
                                        } catch (_: Exception) { res = null }
                                        if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                            try { res = ApiClient.getApi(fallbackIp, token).siparisGonder(guncelAdisyon) } catch (_: Exception) {}
                                        }
                                        if (res == null || !res.isSuccessful) {
                                            hafiza.cevrimdisiSiparisEkle(guncelAdisyon)
                                        }
                                    } catch (e: Exception) {
                                        hafiza.cevrimdisiSiparisEkle(guncelAdisyon)
                                    }
                                }
                            }
                        }
                        notDuzenlenecekKalem = null
                    }) { Text("Kaydet", fontSize = 15.sp) }
                },
                dismissButton = { TextButton(onClick = { notDuzenlenecekKalem = null }) { Text("İptal", fontSize = 15.sp, color = Color.LightGray) } }
            )
        }

        if (masaIsmiDuzenlenecekAdisyon != null) {
            val eskiAdisyon = masaIsmiDuzenlenecekAdisyon!!
            var girilenIsim by remember { mutableStateOf(eskiAdisyon.musteriAdi) }
            AlertDialog(
                onDismissRequest = { masaIsmiDuzenlenecekAdisyon = null },
                containerColor = Color(0xFF242424),
                title = { Text("Masa İsmi Düzenle", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = girilenIsim,
                        onValueChange = { girilenIsim = it },
                        label = { Text("Masa Adı / No") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(fontSize = 18.sp, color = Color.White)
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        val trimmed = girilenIsim.trim()
                        if (trimmed.isNotBlank() && trimmed != eskiAdisyon.musteriAdi) {
                            val adisyonIndex = aktifSiparisler.indexOfFirst { it.musteriAdi == eskiAdisyon.musteriAdi }
                            if (adisyonIndex != -1) {
                                val guncelAdisyon = aktifSiparisler[adisyonIndex].copy(musteriAdi = trimmed, isUpdated = true)
                                aktifSiparisler[adisyonIndex] = guncelAdisyon
                                hafiza.aktifMasalariKaydet(aktifSiparisler)
                                CoroutineScope(Dispatchers.IO).launch {
                                    try {
                                        val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                        val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                        val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                        val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                        val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")
                                        var res: retrofit2.Response<Void>? = null
                                        try {
                                            res = ApiClient.getApi(primaryIp, token).siparisGonder(guncelAdisyon)
                                        } catch (_: Exception) { res = null }
                                        if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                            try { res = ApiClient.getApi(fallbackIp, token).siparisGonder(guncelAdisyon) } catch (_: Exception) {}
                                        }
                                        if (res == null || !res.isSuccessful) {
                                            hafiza.cevrimdisiSiparisEkle(guncelAdisyon)
                                        }
                                    } catch (_: Exception) {
                                        hafiza.cevrimdisiSiparisEkle(guncelAdisyon)
                                    }
                                }
                            }
                        }
                        masaIsmiDuzenlenecekAdisyon = null
                    }) { Text("Kaydet", fontSize = 15.sp) }
                },
                dismissButton = {
                    TextButton(onClick = { masaIsmiDuzenlenecekAdisyon = null }) { Text("İptal", fontSize = 15.sp, color = Color.LightGray) }
                }
            )
        }

        if (siparisNotuDuzenlenecekAdisyon != null) {
            val eskiAdisyon = siparisNotuDuzenlenecekAdisyon!!
            var girilenNot by remember { mutableStateOf(eskiAdisyon.siparisNotu ?: "") }
            AlertDialog(
                onDismissRequest = { siparisNotuDuzenlenecekAdisyon = null },
                containerColor = Color(0xFF242424),
                title = { Text("Sipariş Notu Düzenle", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = girilenNot,
                        onValueChange = { girilenNot = it },
                        label = { Text("Masa Notu") },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(fontSize = 16.sp, color = Color.White)
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        val adisyonIndex = aktifSiparisler.indexOfFirst { it.musteriAdi == eskiAdisyon.musteriAdi }
                        if (adisyonIndex != -1) {
                            val guncelAdisyon = aktifSiparisler[adisyonIndex].copy(siparisNotu = girilenNot.trim().ifEmpty { null }, isUpdated = true)
                            aktifSiparisler[adisyonIndex] = guncelAdisyon
                            hafiza.aktifMasalariKaydet(aktifSiparisler)
                            CoroutineScope(Dispatchers.IO).launch {
                                try {
                                    val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                    val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                    val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                    val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                    val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")
                                    var res: retrofit2.Response<Void>? = null
                                    try {
                                        res = ApiClient.getApi(primaryIp, token).siparisGonder(guncelAdisyon)
                                    } catch (_: Exception) { res = null }
                                    if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                        try { res = ApiClient.getApi(fallbackIp, token).siparisGonder(guncelAdisyon) } catch (_: Exception) {}
                                    }
                                    if (res == null || !res.isSuccessful) {
                                        hafiza.cevrimdisiSiparisEkle(guncelAdisyon)
                                    }
                                } catch (_: Exception) {
                                    hafiza.cevrimdisiSiparisEkle(guncelAdisyon)
                                }
                            }
                        }
                        siparisNotuDuzenlenecekAdisyon = null
                    }) { Text("Kaydet", fontSize = 15.sp) }
                },
                dismissButton = {
                    TextButton(onClick = { siparisNotuDuzenlenecekAdisyon = null }) { Text("İptal", fontSize = 15.sp, color = Color.LightGray) }
                }
            )
        }

        if (masaBirlestirDialogAcik) {
            val webSiparisleri = aktifSiparisler.filter { isWebOrder(it) }.sortedBy {
                val isGrouped = (it.groupMembers?.size ?: 0) > 1
                if (!hasTableEmoji(it) && !isGrouped) 0 else 1
            }
            val seciliAnahtarlar = remember(masaBirlestirOnSecim, masaBirlestirDialogAcik) {
                mutableStateListOf<String>().apply {
                    if (!masaBirlestirOnSecim.isNullOrBlank()) add(masaBirlestirOnSecim!!)
                }
            }
            var ozelMasaAdi by remember(masaBirlestirDialogAcik) { mutableStateOf("") }
            var birlestiriliyor by remember { mutableStateOf(false) }

            val seciliSiparisler = webSiparisleri.filter { it.musteriAdi in seciliAnahtarlar }
            val onizlemeUyeler = remember(seciliSiparisler) {
                val kullanilan = mutableSetOf<String>()
                fun benzersizIsim(temel: String): String {
                    val b = temel.trim().ifEmpty { "Müşteri" }
                    if (kullanilan.add(b.lowercase(Locale("tr", "TR")))) return b
                    var n = 2
                    while (!kullanilan.add("$b $n".lowercase(Locale("tr", "TR")))) n++
                    return "$b $n"
                }
                val sonuc = mutableListOf<Pair<String, Int>>()
                for (ord in seciliSiparisler) {
                    val parsed = ord.kalemler.map { it to parseItemCustomerTag(it.notlar) }
                    val hasTags = parsed.any { !it.second.customer.isNullOrBlank() }
                    if (hasTags) {
                        parsed.groupBy { it.second.customer ?: "Genel" }.forEach { (cust, list) ->
                            sonuc.add(benzersizIsim(cust) to calcCustomerSubtotal(ord, cust, list.map { it.first }))
                        }
                    } else {
                        val temiz = ord.musteriAdi
                            .replace(Regex("\\s*\\(WEB\\)(\\s*\\(\\d+\\))?\\s*$", RegexOption.IGNORE_CASE), "")
                            .replace(Regex("\\s*\\(\\d+\\s*kişi\\)\\s*$", RegexOption.IGNORE_CASE), "")
                            .trim()
                        sonuc.add(benzersizIsim(temiz) to ord.toplamTutar)
                    }
                }
                sonuc
            }
            val onizlemeToplam = seciliSiparisler.sumOf { it.toplamTutar }

            AlertDialog(
                onDismissRequest = { if (!birlestiriliyor) masaBirlestirDialogAcik = false },
                containerColor = Color(0xFF1F1F23),
                title = {
                    Text("🔗 Web Masalarını Birleştir", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Emoji seçmeyen web siparişlerini tek yerde toplayın. Hesaplar fişte, TV'de ve kartta ayrı görünür.",
                            color = Color(0xFF9CA3AF),
                            fontSize = 12.sp
                        )
                        webSiparisleri.forEach { ord ->
                            val secili = ord.musteriAdi in seciliAnahtarlar
                            val isGrouped = (ord.groupMembers?.size ?: 0) > 1
                            val rozetText = when {
                                hasTableEmoji(ord) -> "${ord.tableEmoji} Emoji"
                                isGrouped -> "Birleşik"
                                else -> "Emojisiz"
                            }
                            val rozetRenk = if (!hasTableEmoji(ord) && !isGrouped) Color(0xFFF59E0B) else Color(0xFF38BDF8)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (secili) Color(0x332563EB) else Color(0x14FFFFFF))
                                    .border(1.dp, if (secili) Color(0xFF3B82F6) else Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (secili) seciliAnahtarlar.remove(ord.musteriAdi) else seciliAnahtarlar.add(ord.musteriAdi)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Checkbox(
                                        checked = secili,
                                        onCheckedChange = { checked ->
                                            if (checked && !secili) seciliAnahtarlar.add(ord.musteriAdi)
                                            else if (!checked && secili) seciliAnahtarlar.remove(ord.musteriAdi)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = Color(0xFF2563EB))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ord.musteriAdi, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .border(1.dp, rozetRenk.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                            ) {
                                                Text(rozetText, color = rozetRenk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text("Saat: ${ord.saat}", color = Color(0xFF9CA3AF), fontSize = 11.sp)
                                        }
                                    }
                                }
                                Text("${ord.toplamTutar} ₺", color = Color(0xFF86EFAC), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                        OutlinedTextField(
                            value = ozelMasaAdi,
                            onValueChange = { ozelMasaAdi = it },
                            label = { Text("Özel masa adı (opsiyonel)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp)
                        )
                        if (seciliSiparisler.size >= 2) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0x1810B981), RoundedCornerShape(10.dp))
                                    .border(1.dp, Color(0x5510B981), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("ÖNİZLEME (AYRI HESAPLAR)", color = Color(0xFF6EE7B7), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                onizlemeUyeler.forEach { (isim, tutar) ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("👤 $isim", color = Color(0xFFFDE68A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("$tutar ₺", color = Color(0xFF86EFAC), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Divider(color = Color(0x33FFFFFF), modifier = Modifier.padding(vertical = 2.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("TOPLAM", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
                                    Text("$onizlemeToplam ₺", color = Color(0xFF4ADE80), fontSize = 14.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = seciliSiparisler.size >= 2 && !birlestiriliyor,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                        onClick = {
                            birlestiriliyor = true
                            val orderIds = seciliSiparisler.mapNotNull { it.webOrderId ?: it.id }.filter { it.isNotBlank() }
                            val customerNames = seciliSiparisler.map { it.musteriAdi }
                            val req = MergeOrdersRequest(
                                orderIds = orderIds,
                                customerNames = customerNames,
                                customName = ozelMasaAdi.trim().ifEmpty { null }
                            )
                            CoroutineScope(Dispatchers.IO).launch {
                                val localIp = normalizeLocalIp(hafiza.kasaYerelIpOku())
                                val cloudIp = hafiza.kasaIpOku().trim().ifEmpty { "https://sarac.bilalgnd.shop" }
                                val token = hafiza.kasaTokenOku().ifEmpty { "123456" }
                                val primaryIp = if (isLanMode && localIp.isNotBlank()) localIp else cloudIp
                                val fallbackIp = if (primaryIp == localIp) cloudIp else (if (localIp.isNotBlank()) localIp else "")
                                var res: retrofit2.Response<MergeOrdersResponse>? = null
                                try {
                                    res = ApiClient.getApi(primaryIp, token).masalariBirlestir(req)
                                } catch (_: Exception) { res = null }
                                if ((res == null || !res.isSuccessful) && fallbackIp.isNotBlank()) {
                                    try { res = ApiClient.getApi(fallbackIp, token).masalariBirlestir(req) } catch (_: Exception) {}
                                }
                                withContext(Dispatchers.Main) {
                                    birlestiriliyor = false
                                    val body = res?.body()
                                    if (res != null && res.isSuccessful && body?.success == true && body.orders != null) {
                                        val birlestirilmis = birlestirAktifSiparisler(body.orders, hafiza)
                                        aktifSiparisler.clear()
                                        aktifSiparisler.addAll(birlestirilmis)
                                        hafiza.aktifMasalariKaydet(birlestirilmis)
                                        if (duzenlenenAdisyonIsmi != null && duzenlenenAdisyonIsmi in customerNames) {
                                            aktifMasaAdi = null
                                            taslakKalemler.clear()
                                            duzenlenenAdisyonIsmi = null
                                        }
                                        masaBirlestirDialogAcik = false
                                        Toast.makeText(context, "✅ Masalar birleştirildi!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "❌ ${body?.error ?: "Birleştirme başarısız"}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    ) {
                        Text(if (birlestiriliyor) "Birleştiriliyor..." else "Birleştir (${seciliSiparisler.size})", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(enabled = !birlestiriliyor, onClick = { masaBirlestirDialogAcik = false }) {
                        Text("İptal", color = Color.LightGray)
                    }
                }
            )
        }

        if (guncellemeUrl != null) {
            AlertDialog(
                onDismissRequest = { },
                containerColor = Color(0xFF242424),
                title = { Text("📢 Yeni Güncelleme!", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) },
                text = { Text("Kasa tarafından yeni bir Android sürümü yayınlandı. İndirip kurmak ister misiniz?", color = Color.LightGray, fontSize = 15.sp) },
                confirmButton = {
                    Button(onClick = {
                        val i = Intent(Intent.ACTION_VIEW, Uri.parse(guncellemeUrl))
                        context.startActivity(i)
                        guncellemeUrl = null
                    }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))) {
                        Text("İndir", fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { guncellemeUrl = null }) {
                        Text("Daha Sonra", fontSize = 15.sp, color = Color.Gray)
                    }
                }
            )
        }

        if (sistemLoglariPenceresiAcik) {
            SistemLoglariDialog(hafiza) { sistemLoglariPenceresiAcik = false }
        }

        if (kasaAyarPenceresiAcik) {

            var ipGirdisi by remember { mutableStateOf(hafiza.kasaIpOku()) }
            var renkGirdisi by remember { mutableStateOf(hafiza.garsonRengiOku()) }
            var panicSifrePenceresiAcik by remember { mutableStateOf(false) }
            var panicSifreGirdisi by remember { mutableStateOf("") }
            var aktifCihazlarListesi by remember { mutableStateOf<List<String>>(emptyList()) }
            var seciliCihazId by remember { mutableStateOf("") }
            val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
            
            var panicTaps by remember { mutableStateOf(0) }
            val ayarlarHaptic = LocalHapticFeedback.current
            LaunchedEffect(panicTaps) {
                if (panicTaps > 0) {
                    delay(500)
                    panicTaps = 0
                }
            }
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { kasaAyarPenceresiAcik = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .background(Color(0x80111111), androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
                        .border(1.5.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0x55FFFFFF), Color(0x11FFFFFF))), androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
                        .padding(24.dp)
                ) {
                    Column {
                        Text("⚙️ Ayarlar", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        
                        var selectedTab by remember { mutableIntStateOf(if (gelismisAyarlarAcik) 1 else 0) }
                        val tabs = if (gelismisAyarlarAcik) listOf("Genel", "Gelişmiş") else listOf("Genel")
                        val prefs = context.getSharedPreferences("SaracogluDefteri", Context.MODE_PRIVATE)
                        
                        androidx.compose.material3.TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                            indicator = { tabPositions ->
                                if (selectedTab < tabPositions.size) {
                                    androidx.compose.material3.TabRowDefaults.Indicator(
                                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                        color = Color(0xFF4CAF50)
                                    )
                                }
                            }
                        ) {
                            tabs.forEachIndexed { index, title ->
                                androidx.compose.material3.Tab(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    text = { Text(title, fontWeight = FontWeight.Bold, color = if (selectedTab == index) Color(0xFF4CAF50) else Color.Gray) }
                                )
                            }
                        }
                        
                        Spacer(Modifier.height(16.dp))
                        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                            
                            if (selectedTab == 0) { // Genel Ayarlar
                                var garsonAdiGirdisi by remember { mutableStateOf(hafiza.garsonAdiOku()) }
                                
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF2A2A2A), androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                        .padding(16.dp)
                                ) {
                                    Text("BAĞLI KASA HESABI", color = Color(0xFFAAAAAA), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    Text(hafiza.kasaKullaniciAdiOku().ifEmpty { "sarac" }, color = Color(0xFF4CAF50), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(12.dp))
                                    
                                    OutlinedTextField(
                                        value = garsonAdiGirdisi,
                                        onValueChange = { 
                                            garsonAdiGirdisi = it
                                            hafiza.garsonAdiKaydet(it)
                                        },
                                        label = { Text("Garson Adınız (Nickname)", color = Color.Gray) },
                                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    
                                    var yerelIpGirdisi by remember { mutableStateOf(hafiza.kasaYerelIpOku().ifEmpty { prefs.getString("admin_local_ip", "") ?: "" }) }
                                    OutlinedTextField(
                                        value = yerelIpGirdisi,
                                        onValueChange = { 
                                            yerelIpGirdisi = it
                                            hafiza.kasaYerelIpKaydet(it)
                                            prefs.edit().putString("admin_local_ip", it).apply()
                                        },
                                        label = { Text("Kasa Yerel IP (örn: 192.168.1.50)", color = Color.Gray) },
                                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Spacer(Modifier.height(16.dp))
                                
                                // TV Kart Büyüteci (Minimalist Pill Widget)
                                Text("TV SİPARİŞ KART BOYUTU", color = Color(0xFFAAAAAA), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Spacer(Modifier.height(8.dp))
                                
                                var tvScale by remember { mutableIntStateOf(hafiza.tvCardScaleOku()) }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF141414), androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                                        .border(1.dp, Color(0xFF262626), androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                                        .padding(horizontal = 14.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("🔍", fontSize = 13.sp)
                                        Spacer(Modifier.width(8.dp))
                                        Slider(
                                            value = tvScale.toFloat(),
                                            onValueChange = { newVal ->
                                                val intVal = newVal.toInt()
                                                tvScale = intVal
                                                hafiza.tvCardScaleKaydet(intVal)
                                                CoroutineScope(Dispatchers.IO).launch {
                                                    try {
                                                        ApiClient.getApi("https://sarac.bilalgnd.shop", hafiza.kasaTokenOku()).setTvCardScale(mapOf("scale" to intVal))
                                                    } catch (_: Exception) {}
                                                }
                                            },
                                            valueRange = 50f..180f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color(0xFF10B981),
                                                activeTrackColor = Color(0xFF10B981),
                                                inactiveTrackColor = Color(0xFF2A2A2A)
                                            ),
                                            modifier = Modifier.weight(1f).height(32.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "%$tvScale",
                                            color = Color(0xFF10B981),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }

                                Spacer(Modifier.height(16.dp))
                                
                                Button(
                                    onClick = {
                                        hafiza.kasaTokenKaydet("")
                                        hafiza.kasaKullaniciAdiKaydet("")
                                        hafiza.garsonKoduKaydet("")
                                        isLoggedIn = false
                                        kasaAyarPenceresiAcik = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                                ) {
                                    Text("Kasadan Ayrıl (Çıkış Yap)", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                
                                Spacer(Modifier.height(24.dp))
                                Text("TV EKRAN KORUYUCU", color = Color(0xFFAAAAAA), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                var selectedScreensaver by remember { mutableStateOf("dvd") }
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(modifier = Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf("dvd" to "DVD Modu", "spotify" to "Spotify Modu", "glow" to "Glow Modu", "off" to "Off (Kapalı)").forEach { (mode, label) ->
                                        val isSelected = selectedScreensaver == mode
                                        Box(
                                            modifier = Modifier
                                                .background(if (isSelected) Color(0x334CAF50) else Color(0x1AFFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                                .border(1.dp, if (isSelected) Color(0xFF4CAF50) else Color(0x1AFFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                                .clickable { 
                                                    selectedScreensaver = mode
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        try {
                                                            ApiClient.getApi("https://sarac.bilalgnd.shop", hafiza.kasaTokenOku()).setTvScreensaver(mapOf("mode" to mode))
                                                        } catch (e: Exception) {}
                                                    }
                                                }
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(label, color = if (isSelected) Color(0xFF4CAF50) else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }

                                Spacer(Modifier.height(24.dp))
                                Text("TV SES KAYNAĞI & RADYO", color = Color(0xFFAAAAAA), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                var selectedAudioSource by remember { mutableStateOf("spotify") }
                                var selectedRadioStation by remember { mutableStateOf("powerturk") }

                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(modifier = Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf("spotify" to "🟢 Spotify", "radio" to "📻 Canlı Radyo").forEach { (src, label) ->
                                        val isSelected = selectedAudioSource == src
                                        Box(
                                            modifier = Modifier
                                                .background(if (isSelected) Color(0x33FF9800) else Color(0x1AFFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                                .border(1.dp, if (isSelected) Color(0xFFFF9800) else Color(0x1AFFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                                .clickable {
                                                    selectedAudioSource = src
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        try {
                                                            ApiClient.getApi("https://sarac.bilalgnd.shop", hafiza.kasaTokenOku()).setTvAudio(mapOf("source" to src, "station" to selectedRadioStation))
                                                        } catch (e: Exception) {}
                                                    }
                                                }
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(label, color = if (isSelected) Color(0xFFFF9800) else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }

                                if (selectedAudioSource == "radio") {
                                    Spacer(Modifier.height(14.dp))
                                    Text("CANLI RADYO KANALI", color = Color(0xFFAAAAAA), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    @OptIn(ExperimentalLayoutApi::class)
                                    FlowRow(modifier = Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(
                                            "powerturk" to "⚡ Power Türk",
                                            "number1fm" to "⚡ Number1 FM",
                                            "number1turk" to "⚡ Number1 Türk",
                                            "virginradio" to "⚡ Virgin Radio",
                                            "slowturk" to "Slow Türk",
                                            "superfm" to "Süper FM",
                                            "kralfm" to "Kral FM",
                                            "radyo7" to "Radyo 7",
                                            "trtturku" to "TRT Türkü",
                                            "alemfm" to "Alem FM",
                                            "kafaradyo" to "Kafa Radyo"
                                        ).forEach { (stKey, stName) ->
                                            val isStSelected = selectedRadioStation == stKey
                                            Box(
                                                modifier = Modifier
                                                    .background(if (isStSelected) Color(0x44FF9800) else Color(0x15FFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                                    .border(1.dp, if (isStSelected) Color(0xFFFF9800) else Color(0x20FFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        selectedRadioStation = stKey
                                                        CoroutineScope(Dispatchers.IO).launch {
                                                            try {
                                                                ApiClient.getApi("https://sarac.bilalgnd.shop", hafiza.kasaTokenOku()).setTvAudio(mapOf("source" to "radio", "station" to stKey))
                                                            } catch (e: Exception) {}
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(stName, color = if (isStSelected) Color(0xFFFF9800) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(24.dp))
                                Text("TEMA RENGİ", color = Color(0xFFAAAAAA), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(modifier = Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    listOf("#F44336", "#9C27B0", "#2196F3", "#4CAF50", "#FFC107", "#FF9800", "#795548", "#FFFFFF", "#FF13F0", "#FF46A2", "#022658", "#780606").forEach { hex ->
                                        val isSelected = renkGirdisi == hex
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                                .background(Color(android.graphics.Color.parseColor(hex)))
                                                .border(if (isSelected) 3.dp else 0.dp, Color.White, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                                .pointerInput(Unit) {
                                                      detectTapGestures(
                                                          onTap = { renkGirdisi = hex },
                                                          onLongPress = {
                                                              renkGirdisi = hex
                                                              if (hex == "#795548") {
                                                                  gelismisAyarlarAcik = true
                                                                  selectedTab = 1
                                                                  Toast.makeText(context, "Gelişmiş Mod Aktif (Tema)", Toast.LENGTH_SHORT).show()
                                                              }
                                                          }
                                                      )
                                                  },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                androidx.compose.material3.Icon(Icons.Default.Check, contentDescription = null, tint = if (hex == "#FFFFFF" || hex == "#FFC107") Color.Black else Color.White, modifier = Modifier.size(24.dp))
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(24.dp))
                                Text("v6.1.3 | Credits: bilalgnd", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                            }
                            else if (selectedTab == 1 && gelismisAyarlarAcik) { // Gelişmiş Ayarlar (Admin)
                                Spacer(Modifier.height(16.dp))
                                Text("YÖNETİCİ ARAÇLARI", color = Color(0xFFF44336), fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Spacer(Modifier.height(16.dp))
                                
                                var adminLocalIp by remember { mutableStateOf(hafiza.kasaYerelIpOku().ifEmpty { prefs.getString("admin_local_ip", "192.168.1.") ?: "192.168.1." }) }
                                OutlinedTextField(
                                    value = adminLocalIp,
                                    onValueChange = { 
                                        adminLocalIp = it
                                        prefs.edit().putString("admin_local_ip", it).apply()
                                        hafiza.kasaYerelIpKaydet(it)
                                    },
                                    label = { Text("Log için Kasa Yerel IP (örn: 192.168.1.50)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                                )
                                
                                Spacer(Modifier.height(24.dp))
                                
                                Button(
                                    onClick = { 
                                        kasaAyarPenceresiAcik = false
                                        remoteTerminalAcik = true
                                    },
                                    modifier = Modifier.fillMaxWidth().height(55.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                                ) {
                                    Text("Uzak Yönetim (C2 Terminal)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                                
                                Spacer(Modifier.height(16.dp))
                                
                                Button(
                                    onClick = { 
                                        kasaAyarPenceresiAcik = false
                                        remoteFileManagerAcik = true
                                    },
                                    modifier = Modifier.fillMaxWidth().height(55.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                                ) {
                                    Text("Uzak Dosya Yöneticisi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                                
                                Spacer(Modifier.height(16.dp))
                                
                                Button(
                                    onClick = {
                                        kasaAyarPenceresiAcik = false
                                        sharedFilesAcik = true
                                    },
                                    modifier = Modifier.fillMaxWidth().height(55.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9C27B0))
                                ) {
                                    Text("Ortak Dosya Paylaşımı", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }

                                Spacer(Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        try {
                                            val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
                                            val scanner = GmsBarcodeScanning.getClient(context, options)
                                            scanner.startScan().addOnSuccessListener { barcode ->
                                                val rawVal = barcode.rawValue ?: barcode.displayValue ?: ""
                                                if (rawVal.contains("sarac_tv_pair") || rawVal.contains("sessionId")) {
                                                    try {
                                                        val json = JSONObject(rawVal)
                                                        val sId = json.optString("sessionId")
                                                        val lIp = hafiza.kasaYerelIpOku().trim()
                                                        val tkn = hafiza.kasaTokenOku()
                                                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                                                            try {
                                                                val client = okhttp3.OkHttpClient()
                                                                val bodyJson = JSONObject().apply {
                                                                    put("sessionId", sId)
                                                                    put("localIp", lIp)
                                                                }.toString()
                                                                val reqBody = bodyJson.toRequestBody("application/json".toMediaTypeOrNull())
                                                                val approveUrl = "https://sarac.bilalgnd.shop/api/tv/approve"
                                                                val req = okhttp3.Request.Builder()
                                                                    .url(approveUrl)
                                                                    .post(reqBody)
                                                                    .header("Authorization", "Bearer $tkn")
                                                                    .build()
                                                                val res = client.newCall(req).execute()
                                                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                                    if (res.isSuccessful) {
                                                                        Toast.makeText(context, "🎉 TV Başarıyla Eşlendi!", Toast.LENGTH_LONG).show()
                                                                    } else {
                                                                        Toast.makeText(context, "TV Eşleme Başarısız (${res.code})", Toast.LENGTH_LONG).show()
                                                                    }
                                                                }
                                                            } catch (e: Exception) {
                                                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                                    Toast.makeText(context, "TV Eşleme: ${e.message}", Toast.LENGTH_SHORT).show()
                                                                }
                                                            }
                                                        }
                                                    } catch (_: Exception) {}
                                                } else {
                                                    Toast.makeText(context, "Geçersiz TV QR Kodu", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Kamera Açılamadı: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(55.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD84315))
                                ) {
                                    androidx.compose.material3.Icon(Icons.Default.QrCode, contentDescription = null, tint = Color.White)
                                    Spacer(Modifier.width(8.dp))
                                    Text("TV QR Kodunu Tara ve Eşle", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                                
                                Spacer(Modifier.height(32.dp))
                                
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(55.dp)
                                        .background(Color(0xFF000000), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                        .pointerInput(Unit) {
                                            detectTapGestures(
                                                onLongPress = {
                                                    panicSifrePenceresiAcik = true
                                                    aktifCihazlarListesi = emptyList()
                                                    seciliCihazId = ""
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        try {
                                                            val response = ApiClient.getApi(ipGirdisi, hafiza.kasaTokenOku()).aktifCihazlariGetir()
                                                            if (response.isSuccessful) {
                                                                val devices = response.body()?.devices ?: emptyList<String>()
                                                                withContext(Dispatchers.Main) {
                                                                    aktifCihazlarListesi = devices
                                                                    if (devices.isNotEmpty()) {
                                                                        seciliCihazId = devices.first()
                                                                    }
                                                                }
                                                            }
                                                        } catch(e: Exception){}
                                                    }
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("SYS//D0WN", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                                }
                                Text("Dikkat: Sadece acil durumlarda kullanın.", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { kasaAyarPenceresiAcik = false }) { Text("İptal", fontSize = 15.sp, color = Color.Gray) }
                            Button(onClick = {
                                hafiza.kasaIpKaydet(ipGirdisi.trim())
                                hafiza.garsonRengiKaydet(renkGirdisi)
                                kasaAyarPenceresiAcik = false
                                Toast.makeText(context, "Ayarlar Kaydedildi", Toast.LENGTH_SHORT).show()
                            }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))) {
                                Text("Kaydet", fontSize = 15.sp, color = Color.White)
                            }
                        }
                    }
                }
            }
            if (panicSifrePenceresiAcik) {
                AlertDialog(
                    onDismissRequest = { panicSifrePenceresiAcik = false; panicSifreGirdisi = "" },
                    containerColor = Color(0xFF242424),
                    title = { Text("Güvenlik Onayı", color = Color.White, fontSize = 20.sp) },
                    text = {
                        Column {
                            OutlinedTextField(
                                value = panicSifreGirdisi,
                                onValueChange = { panicSifreGirdisi = it },
                                label = { Text("Şifre Giriniz", color = Color.Gray) },
                                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
                                singleLine = true
                            )
                            Spacer(Modifier.height(16.dp))
                            if (aktifCihazlarListesi.isNotEmpty()) {
                                Text("Hedef Cihazı Seçin:", color = Color.White, fontSize = 14.sp)
                                Spacer(Modifier.height(8.dp))
                                aktifCihazlarListesi.forEach { cihaz ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().clickable { seciliCihazId = cihaz }
                                    ) {
                                        RadioButton(
                                            selected = (seciliCihazId == cihaz),
                                            onClick = { seciliCihazId = cihaz },
                                            colors = RadioButtonDefaults.colors(selectedColor = Color.Red, unselectedColor = Color.Gray)
                                        )
                                        Text(cihaz, color = Color.White, fontSize = 14.sp)
                                    }
                                }
                            } else {
                                Text("Aktif cihaz aranıyor...", color = Color.Gray, fontSize = 12.sp)
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            if (panicSifreGirdisi == "einstein.17") {
                                if (seciliCihazId.isEmpty()) {
                                    Toast.makeText(context, "Lütfen imha edilecek cihazı seçin!", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                CoroutineScope(Dispatchers.IO).launch {
                                    try {
                                        val req = mapOf("deviceId" to seciliCihazId)
                                        sendLogToServer(context, "error", "🚨 PANİK BUTONU TETİKLENDİ: İstek gönderiliyor.")
                                        ApiClient.getApi(ipGirdisi, hafiza.kasaTokenOku()).tetiklePanik(req)
                                        withContext(Dispatchers.Main) { Toast.makeText(context, "SİSTEM İMHA SİNYALİ GÖNDERİLDİ", Toast.LENGTH_LONG).show() }
                                    } catch (e: Exception) {}
                                }
                                panicSifrePenceresiAcik = false
                                panicSifreGirdisi = ""
                            } else {
                                Toast.makeText(context, "Hatalı Şifre!", Toast.LENGTH_SHORT).show()
                            }
                        }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B0000))) { Text("Onayla", color = Color.White) }
                    },
                    dismissButton = {
                        TextButton(onClick = { panicSifrePenceresiAcik = false; panicSifreGirdisi = "" }) { Text("İptal", color = Color.Gray) }
                    }
                )
            }
        }



        siparisIcinAcilanUrun?.let { urun ->
            SiparisBottomSheet(
                urun = urun,
                guncelMasaAdi = aktifMasaAdi,
                icecekMenusu = icecekMenusu,
                malzemeler = malzemeler,
                ucretsizEkstralar = ucretsizEkstralar,
                ucretliEkstralar = ucretliEkstralar,
                kapat = { siparisIcinAcilanUrun = null },
                onSiparisEkle = { isim, kalemler ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val sonIsim = isim.trim()
                    if (duzenlenenAdisyonIsmi == null) {
                        if (sonIsim.isNotBlank() && aktifMasaAdi.isNullOrBlank()) {
                            aktifMasaAdi = sonIsim
                        }
                    }
                    val eklenecekKalemler = if (duzenlenenAdisyonIsmi != null) kalemler.map { it.copy(notlar = if(it.notlar.isEmpty()) "[YENİ]" else "${it.notlar} [YENİ]") } else kalemler
                    taslakKalemler.addAll(eklenecekKalemler); siparisIcinAcilanUrun = null
                }
            )
        }

        if (garsonCagrisiMesaji != null) {
            LaunchedEffect(garsonCagrisiMesaji) {
                delay(8000)
                garsonCagrisiMesaji = null
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.TopCenter
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEAB308)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clickable { garsonCagrisiMesaji = null },
                    elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text("🔔", fontSize = 24.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                garsonCagrisiMesaji ?: "",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }
                        IconButton(onClick = { garsonCagrisiMesaji = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.Black)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UrunKarti(urun: Urun, onClick: () -> Unit, onLongClick: () -> Unit) {
    val n = urun.ad.lowercase(Locale.getDefault())
    val defaultBg = when {
        n.contains("kutu kola") || n.contains("sise kola") || n.contains("şişe kola") -> Color(0xFFEF4444)
        n.contains("ayran") && !n.contains("açık") -> Color(0xFF827717)
        n.contains("açık ayran") || n.contains("acik ayran") -> Color(0xFF9E9D24)
        n.contains("zero") -> Color(0xFF333333)
        n.contains("şalgam") || n.contains("salgam") -> Color(0xFF6A1B9A)
        n == "su" -> Color(0xFF3B82F6)
        n.contains("sprite") -> Color(0xFF10B981)
        n.contains("fanta") -> Color(0xFFF57C00)
        n.contains("soda") -> Color(0xFF2E7D32)
        else -> Color(0xFF262020)
    }

    val bgRenk = try {
        if (!urun.color.isNullOrEmpty()) Color(android.graphics.Color.parseColor(urun.color)) else defaultBg
    } catch (e: Exception) { defaultBg }

    val yaziRengi = try {
        if (!urun.textColor.isNullOrEmpty()) Color(android.graphics.Color.parseColor(urun.textColor)) else Color.White
    } catch (e: Exception) { Color.White }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(118.dp)
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }, onLongPress = { onLongClick() }) },
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors = CardDefaults.cardColors(containerColor = bgRenk),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x33FFFFFF))
    ) {
        Column(
            modifier = Modifier.padding(12.dp).fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = urun.ad,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = yaziRengi,
                textAlign = TextAlign.Center,
                maxLines = 2,
                lineHeight = 22.sp,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = Color(0x33000000),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "${(urun.secenekler?.firstOrNull()?.fiyat ?: 0)} ₺",
                    fontSize = 15.sp,
                    color = yaziRengi,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

class UrunAyar(urun: Urun) {
    val seciliNotlar = mutableStateMapOf<String, Boolean>()
    val seciliUcretsizEkstralar = mutableStateMapOf<String, Boolean>()
    val seciliUcretliEkstralar = mutableStateMapOf<String, Boolean>()
    var siparisNotu by mutableStateOf("")
    var seciliGramaj: Secenek? by mutableStateOf((urun.secenekler ?: emptyList()).find { it.gramaj == "100gr" } ?: urun.secenekler?.firstOrNull())
}

fun toWithoutText(name: String): String {
    val lower = name.lowercase(Locale.getDefault())
    val lastVowel = lower.reversed().find { "aeıioöuü".contains(it) }
    return when (lastVowel) {
        'a', 'ı' -> name + "sız"
        'e', 'i' -> name + "siz"
        'o', 'u' -> name + "suz"
        'ö', 'ü' -> name + "süz"
        else -> name + "sız"
    }
}

fun toWithText(name: String): String {
    val lower = name.lowercase(Locale.getDefault())
    val lastVowel = lower.reversed().find { "aeıioöuü".contains(it) }
    return when (lastVowel) {
        'a', 'ı' -> name + "lı"
        'e', 'i' -> name + "li"
        'o', 'u' -> name + "lu"
        'ö', 'ü' -> name + "lü"
        else -> name + "lı"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SiparisBottomSheet(
    urun: Urun,
    guncelMasaAdi: String?,
    icecekMenusu: List<Urun>,
    malzemeler: List<String>,
    ucretsizEkstralar: List<String>,
    ucretliEkstralar: Map<String, Int>,
    kapat: () -> Unit,
    onSiparisEkle: (String, List<SiparisKalemi>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    var siparisNotu by remember { mutableStateOf("") }
    var musteriAdi by remember { mutableStateOf("") }
    var adet by remember { mutableIntStateOf(1) }
    val isIcecek = icecekMenusu.any { it.ad == urun.ad }

    val urunAyarlari = remember { mutableStateListOf(UrunAyar(urun)) }
    var aktifIndex by remember { mutableIntStateOf(0) }
    val aktifAyar = urunAyarlari.getOrNull(aktifIndex) ?: UrunAyar(urun)

    val seciliOdemeler = remember { mutableStateMapOf<String, Boolean>() }
    val seciliIcecekler = remember { mutableStateMapOf<String, Boolean>() }
    val icecekAdetleri = remember { mutableStateMapOf<String, Int>() }
    LaunchedEffect(urun) { icecekMenusu.forEachIndexed { idx, ic -> icecekAdetleri["${idx}_${ic.ad}"] = 1 } }

    val ekstralarFiyati = urunAyarlari.sumOf { ayar ->
        ayar.seciliUcretliEkstralar.filter { it.value }.keys.sumOf { (ucretliEkstralar[it] ?: 70) }
    }
    val anlikBirimFiyat = urunAyarlari.sumOf { it.seciliGramaj?.fiyat ?: 0 }
    val toplamTutar = anlikBirimFiyat + ekstralarFiyati + icecekMenusu.mapIndexed { idx, ic -> val k = "${idx}_${ic.ad}"; if (seciliIcecekler[k] == true) (ic.secenekler?.firstOrNull()?.fiyat ?: 0) * (icecekAdetleri[k] ?: 1) else 0 }.sum()

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                return available.copy(x = 0f)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = kapat, sheetState = sheetState, containerColor = Color(0xFF1E1E1E)) {
        Column(modifier = Modifier.fillMaxWidth().nestedScroll(nestedScrollConnection).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(urun.ad, fontWeight = FontWeight.Black, color = Color.White, fontSize = 28.sp, modifier = Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.background(Color(0xFF333333), RoundedCornerShape(12.dp)).padding(8.dp)) {
                    IconButton(onClick = {
                        if (adet > 1) {
                            adet--
                            urunAyarlari.removeLast()
                            if (aktifIndex >= adet) aktifIndex = adet - 1
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }, modifier = Modifier.size(40.dp)) { Text("-", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                    Text("$adet", color = Color(0xFFF54E4E), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 16.dp))
                    IconButton(onClick = {
                        adet++
                        urunAyarlari.add(UrunAyar(urun))
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }, modifier = Modifier.size(40.dp)) { Text("+", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (adet > 1) {
                androidx.compose.material3.ScrollableTabRow(
                    selectedTabIndex = aktifIndex,
                    containerColor = Color.Transparent,
                    edgePadding = 0.dp,
                    indicator = { tabPositions ->
                        if (aktifIndex < tabPositions.size) {
                            androidx.compose.material3.TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[aktifIndex]),
                                color = Color(0xFFF54E4E)
                            )
                        }
                    },
                    divider = {}
                ) {
                    (0 until adet).forEach { i ->
                        androidx.compose.material3.Tab(
                            selected = aktifIndex == i,
                            onClick = { aktifIndex = i },
                            selectedContentColor = Color(0xFFF54E4E),
                            unselectedContentColor = Color.Gray
                        ) {
                            Text("${i + 1}. Ürün", modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                (urun.secenekler ?: emptyList()).forEach { sec -> FilterChip(selected = (aktifAyar.seciliGramaj == sec), onClick = { aktifAyar.seciliGramaj = sec }, label = { Text(if(sec?.gramaj == "Standart") "${sec?.fiyat} ₺" else "${sec?.gramaj} (${sec?.fiyat}₺)", fontSize = 13.sp, fontWeight = FontWeight.Bold) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF4CAF50), selectedLabelColor = Color.White)) }
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (!isIcecek) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 4.dp)) {
                    val zityon = mutableMapOf<String, String>()
                    val cikar = malzemeler.map { m ->
                        val wo = toWithoutText(m)
                        val w = toWithText(m)
                        zityon[wo] = w
                        zityon[w] = wo
                        wo
                    }
                    val ekle = malzemeler.map { m -> toWithText(m) }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cikar.forEach { malz -> 
                            val theColor = Color(0xFF9C27B0) // Mor
                            FilterChip(
                                selected = aktifAyar.seciliNotlar[malz] == true, 
                                onClick = { val s = !(aktifAyar.seciliNotlar[malz] ?: false); aktifAyar.seciliNotlar[malz] = s; if(s && zityon.containsKey(malz)) aktifAyar.seciliNotlar[zityon[malz]!!] = false }, 
                                label = { Text(malz, fontSize = 13.sp, fontWeight = FontWeight.Bold) }, 
                                colors = FilterChipDefaults.filterChipColors(containerColor = Color.Transparent, labelColor = theColor, selectedContainerColor = theColor.copy(alpha=0.2f), selectedLabelColor = theColor),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = aktifAyar.seciliNotlar[malz] == true, borderColor = theColor, selectedBorderColor = theColor, borderWidth = 1.dp, selectedBorderWidth = 1.5.dp)
                            ) 
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 1.dp, color = Color.DarkGray)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ekle.forEach { malz -> 
                            val theColor = Color(0xFFE91E63) // Pembe/Kırmızı
                            FilterChip(
                                selected = aktifAyar.seciliNotlar[malz] == true, 
                                onClick = { val s = !(aktifAyar.seciliNotlar[malz] ?: false); aktifAyar.seciliNotlar[malz] = s; if(s && zityon.containsKey(malz)) aktifAyar.seciliNotlar[zityon[malz]!!] = false }, 
                                label = { Text(malz, fontSize = 13.sp, fontWeight = FontWeight.Bold) }, 
                                colors = FilterChipDefaults.filterChipColors(containerColor = Color.Transparent, labelColor = theColor, selectedContainerColor = theColor.copy(alpha=0.2f), selectedLabelColor = theColor),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = aktifAyar.seciliNotlar[malz] == true, borderColor = theColor, selectedBorderColor = theColor, borderWidth = 1.dp, selectedBorderWidth = 1.5.dp)
                            ) 
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 1.dp, color = Color.DarkGray)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ucretliEkstralar.forEach { (eks, price) ->
                            val theColor = Color(0xFFFFB300) // Sarı
                            FilterChip(
                                selected = aktifAyar.seciliUcretliEkstralar[eks] == true,
                                onClick = { aktifAyar.seciliUcretliEkstralar[eks] = !(aktifAyar.seciliUcretliEkstralar[eks] ?: false) },
                                label = { Text("$eks (+$price₺)", fontSize = 13.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(containerColor = Color.Transparent, labelColor = theColor, selectedContainerColor = theColor.copy(alpha=0.2f), selectedLabelColor = theColor),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = aktifAyar.seciliUcretliEkstralar[eks] == true, borderColor = theColor, selectedBorderColor = theColor, borderWidth = 1.dp, selectedBorderWidth = 1.5.dp)
                            )
                        }
                        ucretsizEkstralar.forEach { eks ->
                            val theColor = Color(0xFF00ACC1) // Turkuaz/Cyan
                            FilterChip(
                                selected = aktifAyar.seciliUcretsizEkstralar[eks] == true,
                                onClick = { aktifAyar.seciliUcretsizEkstralar[eks] = !(aktifAyar.seciliUcretsizEkstralar[eks] ?: false) },
                                label = { Text(eks, fontSize = 13.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(containerColor = Color.Transparent, labelColor = theColor, selectedContainerColor = theColor.copy(alpha=0.2f), selectedLabelColor = theColor),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = aktifAyar.seciliUcretsizEkstralar[eks] == true, borderColor = theColor, selectedBorderColor = theColor, borderWidth = 1.dp, selectedBorderWidth = 1.5.dp)
                            )
                        }
                        odeme_listesi.forEach { odm -> 
                            val theColor = Color.White
                            FilterChip(selected = seciliOdemeler[odm] == true, onClick = {
                            val newVal = !(seciliOdemeler[odm] ?: false)
                            seciliOdemeler[odm] = newVal
                            if (newVal) {
                                if (odm == "POS") seciliOdemeler["NAKİT"] = false
                                if (odm == "NAKİT") seciliOdemeler["POS"] = false
                                if (odm == "Paket") seciliOdemeler["Dükkan içi"] = false
                                if (odm == "Dükkan içi") seciliOdemeler["Paket"] = false
                            }
                        }, label = { Text(odm, fontSize = 13.sp) },
                           colors = FilterChipDefaults.filterChipColors(containerColor = Color.Transparent, labelColor = theColor, selectedContainerColor = theColor.copy(alpha=0.2f), selectedLabelColor = theColor),
                           border = FilterChipDefaults.filterChipBorder(enabled = true, selected = seciliOdemeler[odm] == true, borderColor = theColor, selectedBorderColor = theColor, borderWidth = 1.dp, selectedBorderWidth = 1.5.dp)
                        ) }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                val digerUcretliler = ucretliEkstralar.filterKeys { !it.contains("Cheddar") && !it.contains("Kasar") && !it.contains("Kaşar") }
                if (digerUcretliler.isNotEmpty()) {
                    Text("Ucretli Ekstralar", fontWeight = FontWeight.Bold, color = Color(0xFFFFD54F), fontSize = 15.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                        digerUcretliler.forEach { (isim, fiyat) -> 
                            val theColor = Color(0xFF00ACC1) // Turkuaz/Cyan
                            FilterChip(
                                selected = aktifAyar.seciliUcretliEkstralar[isim] == true, 
                                onClick = { aktifAyar.seciliUcretliEkstralar[isim] = !(aktifAyar.seciliUcretliEkstralar[isim] ?: false) }, 
                                label = { Text("$isim (+$fiyat₺)", fontSize = 15.sp, modifier = Modifier.padding(6.dp), fontWeight = FontWeight.Bold) }, 
                                colors = FilterChipDefaults.filterChipColors(containerColor = Color.Transparent, labelColor = theColor, selectedContainerColor = theColor.copy(alpha=0.2f), selectedLabelColor = theColor),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = aktifAyar.seciliUcretliEkstralar[isim] == true, borderColor = theColor, selectedBorderColor = theColor, borderWidth = 1.dp, selectedBorderWidth = 1.5.dp)
                            ) 
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(8.dp))

                Text("Hızlı İçecek Ekle", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
                val currentViewConfig = androidx.compose.ui.platform.LocalViewConfiguration.current
                val fastLongPressConfig = androidx.compose.runtime.remember(currentViewConfig) {
                    object : androidx.compose.ui.platform.ViewConfiguration by currentViewConfig {
                        override val longPressTimeoutMillis: Long = 200L
                    }
                }
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalViewConfiguration provides fastLongPressConfig) {
                    FlowRow(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 5) {
                        icecekMenusu.forEachIndexed { idx, ic ->
                            val icKey = "${idx}_${ic.ad}"
                            val miktar = if (seciliIcecekler[icKey] == true) (icecekAdetleri[icKey] ?: 1) else 0
                            Box(contentAlignment = Alignment.TopEnd) {
                                val n = ic.ad.lowercase(java.util.Locale("tr", "TR"))
                                val hardcodedColor = when {
                                    n.contains("kutu kola") || n.contains("sise kola") || n.contains("şişe kola") -> Color(0xFFB71C1C)
                                    n.contains("ayran") && !n.contains("açık") && !n.contains("acik") -> Color(0xFF827717)
                                    n.contains("açık ayran") || n.contains("acik ayran") -> Color(0xFF9E9D24)
                                    n.contains("zero") -> Color(0xFF424242)
                                    n.contains("şalgam") || n.contains("salgam") -> Color(0xFF6A1B9A)
                                    n == "su" -> Color(0xFF0288D1)
                                    n.contains("sprite") -> Color(0xFF2E7D32)
                                    n.contains("fanta") -> Color(0xFFE65100)
                                    n.contains("soda") -> Color(0xFF388E3C)
                                    else -> null
                                }
                                val bgRenk = try { if (!ic.color.isNullOrEmpty()) Color(android.graphics.Color.parseColor(ic.color)) else hardcodedColor ?: Color(0xFF242424) } catch (e: Exception) { hardcodedColor ?: Color(0xFF242424) }
                                Box(
                                    modifier = Modifier
                                        .height(50.dp).width(68.dp)
                                        .background(
                                            color = bgRenk.let { if (miktar > 0) it else it.copy(alpha = 0.4f) },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (miktar == 0) {
                                                    seciliIcecekler[icKey] = true
                                                    icecekAdetleri[icKey] = 1
                                                } else {
                                                    icecekAdetleri[icKey] = miktar + 1
                                                }
                                            },
                                            onLongClick = {
                                                if (miktar > 0) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    if (miktar == 1) {
                                                        seciliIcecekler[icKey] = false
                                                        icecekAdetleri[icKey] = 1
                                                    } else {
                                                        icecekAdetleri[icKey] = miktar - 1
                                                    }
                                                }
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val defaultText = if (hardcodedColor != null) Color.White else Color.White
                                    val yRengi = try { if (!ic.textColor.isNullOrEmpty()) Color(android.graphics.Color.parseColor(ic.textColor)) else defaultText } catch (e: Exception) { defaultText }
                                    Text(ic.ad, color = yRengi, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(2.dp), lineHeight = 12.sp)
                                }

                                if (miktar > 0) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 6.dp, y = (-6).dp)
                                            .size(28.dp)
                                            .background(Color(0xFFD32F2F), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = "$miktar", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }
                }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = aktifAyar.siparisNotu, onValueChange = { aktifAyar.siparisNotu = it }, label = { Text("Özel Sipariş Notu (Örn: Çok pişsin)", fontSize = 15.sp) }, modifier = Modifier.fillMaxWidth(), textStyle = androidx.compose.ui.text.TextStyle(fontSize = 20.sp))
            if (guncelMasaAdi == null) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(value = musteriAdi, onValueChange = { musteriAdi = it }, label = { Text("Masa No / İsim", fontSize = 15.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth(), textStyle = androidx.compose.ui.text.TextStyle(fontSize = 20.sp))
            }
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val kalemler = mutableListOf<SiparisKalemi>()

                    urunAyarlari.forEach { ayar ->
                        val tumNotlar = mutableListOf<String>()
                        tumNotlar.addAll(ayar.seciliNotlar.filter { it.value }.map { it.key })
                        tumNotlar.addAll(ayar.seciliUcretsizEkstralar.filter { it.value }.map { it.key })
                        tumNotlar.addAll(ayar.seciliUcretliEkstralar.filter { it.value }.map { "${it.key} eklendi" })
                        tumNotlar.addAll(seciliOdemeler.filter { it.value }.map { it.key })
                        if (ayar.siparisNotu.isNotBlank()) tumNotlar.add(ayar.siparisNotu.trim())
                        val notMetni = if (tumNotlar.isNotEmpty()) "Not: ${tumNotlar.joinToString(", ")}" else ""

                        val birimFiyat = (ayar.seciliGramaj?.fiyat ?: 0) + ayar.seciliUcretliEkstralar.filter { it.value }.keys.sumOf { if (it == "Cheddarlı" || it == "Kaşarlı") 70 else (ucretliEkstralar[it] ?: 0) }

                        kalemler.add(SiparisKalemi(urun.ad, (ayar.seciliGramaj?.gramaj ?: "Standart"), birimFiyat, notMetni))
                    }
                    icecekMenusu.forEachIndexed { idx, ic -> val icKey = "${idx}_${ic.ad}"; if (seciliIcecekler[icKey] == true) { val icAdet = icecekAdetleri[icKey] ?: 1; repeat(icAdet) { kalemler.add(SiparisKalemi(ic.ad, "Standart", (ic.secenekler?.firstOrNull()?.fiyat ?: 0), "")) } } }
                    onSiparisEkle(musteriAdi, kalemler)
                }, modifier = Modifier.fillMaxWidth().height(64.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF54E4E)), shape = RoundedCornerShape(16.dp)
            ) { Text("Sepete Ekle - TOPLAM: $toplamTutar ₺", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 20.sp) }
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private data class ParsedItemNote(val customer: String?, val cleanNote: String)
private data class OrderStatusBadgeInfo(val key: String, val label: String, val bg: Color, val fg: Color)

private fun parseItemCustomerTag(rawNotes: String?): ParsedItemNote {
    var n = (rawNotes ?: "").replace("[YENİ]", "").trim()
    val match = Regex("^\\[([^\\]]+)]\\s*(.*)$").find(n)
    return if (match != null) {
        ParsedItemNote(match.groupValues[1].trim(), match.groupValues[2].trim())
    } else {
        ParsedItemNote(null, n)
    }
}

private fun isTgoOrder(adisyon: Adisyon): Boolean {
    return adisyon.platform.equals("trendyol", ignoreCase = true) ||
        adisyon.musteriAdi.contains("(TGO)", ignoreCase = true) ||
        !adisyon.packageStatus.isNullOrBlank() ||
        !adisyon.tgoStatus.isNullOrBlank()
}

private fun isPaketOrder(adisyon: Adisyon): Boolean {
    val note = (adisyon.siparisNotu ?: "").lowercase(Locale("tr", "TR"))
    return isTgoOrder(adisyon) || note.contains("paket")
}

private fun resolveOrderStatusBadge(adisyon: Adisyon): OrderStatusBadgeInfo {
    val raw = (adisyon.packageStatus ?: adisyon.tgoStatus ?: adisyon.trendyolStatus ?: adisyon.durum).trim().lowercase(Locale("tr", "TR"))
    return when {
        raw.contains("cancel") || raw.contains("iptal") || raw.contains("reject") ->
            OrderStatusBadgeInfo("cancelled", "İptal", Color(0x33EF4444), Color(0xFFF87171))
        raw.contains("deliver") || raw.contains("teslim") || raw.contains("tamamlan") ->
            OrderStatusBadgeInfo("delivered", "Teslim Edildi", Color(0x38009688), Color(0xFF4DB6AC))
        raw.contains("ship") || raw.contains("yola") || raw.contains("on_the_way") || raw.contains("gönder") ->
            OrderStatusBadgeInfo("yola_cikti", "Yola Çıktı", Color(0x382196F3), Color(0xFF64B5F6))
        raw == "served" || raw.contains("servis") ->
            OrderStatusBadgeInfo("served", "Servis Edildi", Color(0x3810B981), Color(0xFF34D399))
        raw == "prepared" || raw.contains("hazırlandı") || raw == "hazir" || raw == "ready" || raw.contains("invoice") ->
            OrderStatusBadgeInfo("prepared", "Hazırlandı", Color(0x384CAF50), Color(0xFF81C784))
        raw.contains("prepar") || raw.contains("approv") || raw.contains("pick") || raw.contains("hazırlan") ->
            OrderStatusBadgeInfo("preparing", "Hazırlanıyor", Color(0x38F59E0B), Color(0xFFFBBF24))
        else ->
            OrderStatusBadgeInfo("waiting", "Bekliyor", Color(0x289CA3AF), Color(0xFFD1D5DB))
    }
}

private fun shouldAutoCollapseCard(adisyon: Adisyon): Boolean {
    if (adisyon.kalemler.isNotEmpty() && adisyon.kalemler.all { (it.itemStatus ?: "").lowercase(Locale.ROOT) == "served" }) {
        return true
    }
    val stKey = resolveOrderStatusBadge(adisyon).key
    return if (isTgoOrder(adisyon)) {
        stKey == "yola_cikti" || stKey == "delivered" || stKey == "cancelled"
    } else {
        stKey == "served" || stKey == "yola_cikti" || stKey == "delivered" || stKey == "cancelled"
    }
}

private fun isWebOrder(adisyon: Adisyon): Boolean {
    if (adisyon.platform.equals("web", ignoreCase = true)) return true
    if (!adisyon.webOrderId.isNullOrBlank()) return true
    if (adisyon.musteriAdi.contains("(WEB)", ignoreCase = true)) return true
    if (adisyon.createdBy.equals("web", ignoreCase = true)) return true
    return false
}

private fun hasTableEmoji(adisyon: Adisyon): Boolean {
    return !adisyon.tableEmoji.isNullOrBlank()
}

private fun calcCustomerSubtotal(adisyon: Adisyon, custName: String, items: List<SiparisKalemi>): Int {
    val rawSum = items.sumOf { it.fiyat * (it.quantity ?: 1).coerceAtLeast(1) }
    val norm = custName.trim().lowercase(Locale("tr", "TR"))
    val member = adisyon.groupMembers?.firstOrNull { it.name.trim().lowercase(Locale("tr", "TR")) == norm }
    val disc = member?.discountTl ?: 0
    return (rawSum - disc).coerceAtLeast(0)
}

@Composable
fun AdisyonKarti(
    adisyon: Adisyon,
    tamamlandiClick: () -> Unit,
    kalemSilClick: (SiparisKalemi) -> Unit,
    ilaveClick: () -> Unit,
    notDuzenleClick: (SiparisKalemi) -> Unit,
    yazdirClick: () -> Unit,
    hazirlandiClick: () -> Unit,
    yolaCiktiClick: () -> Unit = {},
    masaIsmiDuzenleClick: () -> Unit = {},
    siparisNotuDuzenleClick: () -> Unit = {},
    durumDegistirClick: (String) -> Unit = {},
    kalemDurumClick: (List<Int>, String) -> Unit = { _, _ -> },
    birlestirClick: (() -> Unit)? = null
) {
    val genisletilmisGruplar = remember { mutableStateMapOf<String, Boolean>() }
    val indexedKalemler = adisyon.kalemler.mapIndexed { idx, k -> idx to k }
    val parsedPairs = indexedKalemler.map { (idx, k) -> Triple(idx, k, parseItemCustomerTag(k.notlar)) }
    val hasCustomerTags = parsedPairs.any { !it.third.customer.isNullOrBlank() }
    val grupluKalemler = adisyon.kalemler.groupBy { "${it.urunAd}_${it.detay}_${it.notlar}" }
    val statusBadge = resolveOrderStatusBadge(adisyon)
    val isTgo = isTgoOrder(adisyon)
    val isPaket = isPaketOrder(adisyon)
    val autoCollapse = shouldAutoCollapseCard(adisyon)
    var manualExpand by remember(adisyon.musteriAdi, autoCollapse) { mutableStateOf<Boolean?>(null) }
    val isCollapsed = manualExpand ?: autoCollapse
    val isHazir = statusBadge.key in listOf("prepared", "served", "yola_cikti", "delivered")
    val kartRengi = if (!isHazir) Color(0xFF242424) else Color(0xFF1A3A26)
    val localCtx = androidx.compose.ui.platform.LocalContext.current
    val cardScale by androidx.compose.animation.core.animateFloatAsState(targetValue = if (isCollapsed) 0.98f else 1f)

    val currentViewConfig = androidx.compose.ui.platform.LocalViewConfiguration.current
    val customViewConfig = remember(currentViewConfig) {
        object : androidx.compose.ui.platform.ViewConfiguration by currentViewConfig {
            override val longPressTimeoutMillis: Long = 250L
        }
    }

    if (isCollapsed) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .scale(cardScale)
                .clickable { manualExpand = false },
            shape = RoundedCornerShape(14.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF172B1E))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    if (!adisyon.renk.isNullOrBlank()) {
                        val pColor = try { android.graphics.Color.parseColor(adisyon.renk) } catch (_: Exception) { android.graphics.Color.TRANSPARENT }
                        if (pColor != android.graphics.Color.TRANSPARENT) {
                            Box(modifier = Modifier.size(10.dp).background(Color(pColor), CircleShape))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                    Text(
                        text = adisyon.musteriAdi,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .background(statusBadge.bg, RoundedCornerShape(999.dp))
                            .border(1.dp, statusBadge.fg.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(statusBadge.label, color = statusBadge.fg, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${adisyon.toplamTutar} ₺", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Color(0xFF4CAF50))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("▼", color = Color.LightGray, fontSize = 12.sp)
                }
            }
        }
        return
    }

    CompositionLocalProvider(androidx.compose.ui.platform.LocalViewConfiguration provides customViewConfig) {
        Card(modifier = Modifier.fillMaxWidth().scale(cardScale).pointerInput(Unit) {
        detectTapGestures(
            onDoubleTap = {
                val clipManager = localCtx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val kalemlerMetin = grupluKalemler.map { (_, liste) ->
                    val ilk = liste.first()
                    val adet = liste.size
                    val porsiyonStr = if (ilk.detay == "Standart" || ilk.detay.isNullOrBlank()) "" else " - ${ilk.detay}"
                    val kalemNotStr = if (ilk.notlar.isNotBlank()) " (${ilk.notlar})" else ""
                    "${adet}x ${ilk.urunAd}$porsiyonStr$kalemNotStr"
                }.joinToString("\n")
                val notKisimi = adisyon.siparisNotu?.takeIf { it.isNotBlank() }?.let { "\n\nNOT: $it" } ?: ""
                val metin = "${adisyon.musteriAdi}\nTutar: ${adisyon.toplamTutar} ₺\n$kalemlerMetin$notKisimi"
                clipManager.setPrimaryClip(android.content.ClipData.newPlainText("Sipariş", metin))
                android.widget.Toast.makeText(localCtx, "Kopyalandı", android.widget.Toast.LENGTH_SHORT).show()
            },
            onLongPress = { hazirlandiClick() }
        )
    }, shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(defaultElevation = 8.dp), colors = CardDefaults.cardColors(containerColor = kartRengi)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    if (adisyon.musteriAdi.startsWith("YS", ignoreCase = true) || adisyon.musteriAdi.startsWith("TY", ignoreCase = true)) {
                        Box(modifier = Modifier.size(34.dp).background(Color.Transparent, shape = RoundedCornerShape(8.dp)).clickable {
                            val clipManager = localCtx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val kalemlerMetin = grupluKalemler.map { (_, liste) ->
                                val ilk = liste.first()
                                val adet = liste.size
                                val porsiyonStr = if (ilk.detay == "Standart" || ilk.detay.isNullOrBlank()) "" else " - ${ilk.detay}"
                                val kalemNotStr = if (ilk.notlar.isNotBlank()) " (${ilk.notlar})" else ""
                                "${adet}x ${ilk.urunAd}$porsiyonStr$kalemNotStr"
                            }.joinToString("\n")
                            val notKisimi = adisyon.siparisNotu?.takeIf { it.isNotBlank() }?.let { "\n\n$it" } ?: ""
                            val metin = "${adisyon.musteriAdi}\nTutar: ${adisyon.toplamTutar} ₺\n$kalemlerMetin$notKisimi"
                            clipManager.setPrimaryClip(android.content.ClipData.newPlainText("Sipariş", metin))
                            android.widget.Toast.makeText(localCtx, "Kopyalandı", android.widget.Toast.LENGTH_SHORT).show()
                        }, contentAlignment = Alignment.Center) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.ContentCopy,
                                contentDescription = "Kopyala",
                                tint = Color(0xFFAAAAAA),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    if (!adisyon.renk.isNullOrBlank()) {
                        val pColor = try { android.graphics.Color.parseColor(adisyon.renk) } catch (_: Exception) { android.graphics.Color.TRANSPARENT }
                        if (pColor != android.graphics.Color.TRANSPARENT) {
                            Box(modifier = Modifier.size(14.dp).background(Color(pColor), CircleShape))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                    Text(text = "${adisyon.musteriAdi} ${if (adisyon.saat.isNotBlank()) "(${adisyon.saat})" else ""}", fontWeight = FontWeight.Black, fontSize = 20.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    IconButton(onClick = masaIsmiDuzenleClick, modifier = Modifier.size(28.dp)) { androidx.compose.material3.Icon(Icons.Default.Edit, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(16.dp)) }
                    if (birlestirClick != null) {
                        Box(
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0x2E3B82F6))
                                .border(1.dp, Color(0x733B82F6), RoundedCornerShape(7.dp))
                                .clickable { birlestirClick() }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🔗", fontSize = 12.sp)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "${adisyon.toplamTutar} ₺", fontWeight = FontWeight.Black, fontSize = 20.sp, color = Color(0xFF4CAF50), modifier = Modifier.padding(start = 6.dp))
                    if (autoCollapse) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "▲",
                            color = Color.LightGray,
                            fontSize = 14.sp,
                            modifier = Modifier.clickable { manualExpand = true }.padding(4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(statusBadge.bg, RoundedCornerShape(999.dp))
                        .border(1.dp, statusBadge.fg.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(statusBadge.label, color = statusBadge.fg, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
                if (!adisyon.createdBy.isNullOrBlank() && adisyon.createdBy != "Kasa") {
                    val rozetRengi = try { Color(android.graphics.Color.parseColor(adisyon.renk ?: "#4CAF50")) } catch (_: Exception) { Color(0xFF4CAF50) }
                    Box(
                        modifier = Modifier
                            .background(rozetRengi, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("👤 ${adisyon.createdBy}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val finalKey = if (isPaket || isTgo) "yola_cikti" else "served"
                val finalLabel = if (isPaket || isTgo) "Yola Çıktı" else "Servis Edildi"
                val statusOpts = listOf(
                    Triple("preparing", "Hazırlanıyor", Color(0xFFD97706)),
                    Triple("prepared", "Hazırlandı", Color(0xFF16A34A)),
                    Triple(finalKey, finalLabel, if (isPaket || isTgo) Color(0xFF0284C7) else Color(0xFF059669))
                )
                statusOpts.forEach { (key, label, activeColor) ->
                    val isSelected = statusBadge.key == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) activeColor else Color(0xFF303034))
                            .border(1.dp, if (isSelected) activeColor else Color(0xFF45454A), RoundedCornerShape(8.dp))
                            .clickable {
                                val target = if (isSelected) "waiting" else key
                                durumDegistirClick(target)
                            }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (isSelected) Color.White else Color(0xFFD4D4D8), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (!adisyon.siparisNotu.isNullOrBlank()) {
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${adisyon.siparisNotu}",
                        color = Color(0xFFFF5722),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    IconButton(onClick = siparisNotuDuzenleClick, modifier = Modifier.size(28.dp)) { androidx.compose.material3.Icon(Icons.Default.Edit, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(16.dp)) }
                }
            } else {
                IconButton(onClick = siparisNotuDuzenleClick, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp)) { androidx.compose.material3.Icon(Icons.Default.NoteAlt, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp)) }
            }

            Divider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFF424242))

            val groupedByCustomer = if (hasCustomerTags) {
                parsedPairs.groupBy { it.third.customer ?: "Genel" }
            } else {
                mapOf("" to parsedPairs)
            }

            groupedByCustomer.forEach { (custHeader, custItems) ->
                val contentBlock: @Composable () -> Unit = {
                    val innerGroups = custItems.groupBy { (_, k, p) ->
                        "${k.urunAd}_${k.detay}_${p.cleanNote}_${(k.itemStatus ?: "pending").lowercase(Locale.ROOT)}"
                    }
                    innerGroups.forEach { (innerKey, triples) ->
                        val gKey = "$custHeader::$innerKey"
                        val ilkPair = triples.first()
                        val ilkKalem = ilkPair.second
                        val ilkParsed = ilkPair.third
                        val adet = triples.size
                        val idxs = triples.map { it.first }
                        val iSt = (ilkKalem.itemStatus ?: "pending").lowercase(Locale.ROOT)
                        val isPrep = iSt == "prepared"
                        val isServ = iSt == "served"
                        val nextSt = when {
                            isServ -> "pending"
                            isPrep -> "served"
                            else -> "prepared"
                        }
                        val pillLabel = when {
                            isServ -> "✓✓ Servis"
                            isPrep -> "✓ Hazır"
                            else -> "○"
                        }
                        val pillFg = when {
                            isServ -> Color(0xFF34D399)
                            isPrep -> Color(0xFFFBBF24)
                            else -> Color(0xFF9CA3AF)
                        }
                        val pillBg = when {
                            isServ -> Color(0x2E10B981)
                            isPrep -> Color(0x2EF59E0B)
                            else -> Color(0x18FFFFFF)
                        }
                        val isExpanded = genisletilmisGruplar[gKey] == true

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { genisletilmisGruplar[gKey] = !isExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val detayText = if (ilkKalem.detay.equals("Standart", true) || ilkKalem.detay.isNullOrBlank()) "" else " (${ilkKalem.detay})"
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "• ${adet}x ${ilkKalem.urunAd}$detayText",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isServ) Color.Gray else Color.White,
                                        textDecoration = if (isServ) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                                    )
                                    if (adet > 1) Text(text = if (isExpanded) "  ▲" else "  ▼", fontSize = 12.sp, color = Color.Gray)
                                }
                                if (ilkParsed.cleanNote.isNotEmpty()) {
                                    Text(text = ilkParsed.cleanNote, fontSize = 12.sp, color = Color(0xFFFFAB91), modifier = Modifier.padding(top = 2.dp, start = 10.dp))
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(pillBg)
                                        .border(1.dp, pillFg.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                        .clickable { kalemDurumClick(idxs, nextSt) }
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Text(pillLabel, color = pillFg, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                Text(text = "${ilkKalem.fiyat * adet} ₺", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF81C784))
                            }
                        }

                        if (isExpanded || adet == 1) {
                            Column(modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E1E), RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp))) {
                                triples.forEach { (origIdx, tekliKalem, _) ->
                                    key(origIdx, tekliKalem.urunAd, tekliKalem.itemStatus ?: "") {
                                        var isDeleted by remember { mutableStateOf(false) }
                                        val dismissState = rememberSwipeToDismissBoxState(confirmValueChange = {
                                            if (it == SwipeToDismissBoxValue.EndToStart) {
                                                if (!isDeleted) {
                                                    isDeleted = true
                                                    kalemSilClick(tekliKalem)
                                                }
                                                true
                                            } else false
                                        })
                                        SwipeToDismissBox(state = dismissState, enableDismissFromStartToEnd = false, backgroundContent = { val color by animateColorAsState(if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) Color.Red else Color.Transparent); Box(Modifier.fillMaxSize().background(color).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterEnd) { Text("Sil", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) } }) {
                                            Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E1E)).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text(text = "↳ 1x ${tekliKalem.urunAd}", fontSize = 12.sp, color = Color.LightGray)
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(text = "${tekliKalem.fiyat} ₺", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(end = 8.dp))
                                                    Box(modifier = Modifier.size(30.dp).background(Color(0xFF333333), RoundedCornerShape(7.dp)).clickable { notDuzenleClick(tekliKalem) }, contentAlignment = Alignment.Center) { androidx.compose.material3.Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Box(modifier = Modifier.size(30.dp).background(Color(0xFF421515), RoundedCornerShape(7.dp)).clickable { kalemSilClick(tekliKalem) }, contentAlignment = Alignment.Center) { androidx.compose.material3.Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (hasCustomerTags && custHeader.isNotBlank()) {
                    val custSubtotal = calcCustomerSubtotal(adisyon, custHeader, custItems.map { it.second })
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(Color(0x14FFFFFF), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("👤 $custHeader", color = Color(0xFFFBBF24), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            Box(
                                modifier = Modifier
                                    .background(Color(0x2922C55E), RoundedCornerShape(6.dp))
                                    .border(1.dp, Color(0x5922C55E), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text("$custSubtotal ₺", color = Color(0xFF86EFAC), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        contentBlock()
                    }
                } else {
                    contentBlock()
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = ilaveClick, modifier = Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF54E4E)), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF54E4E)), shape = RoundedCornerShape(12.dp)) { androidx.compose.material3.Icon(Icons.Default.Add, contentDescription = null) }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Button(onClick = yazdirClick, modifier = Modifier.weight(1f).height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF424242)), shape = RoundedCornerShape(12.dp)) { androidx.compose.material3.Icon(Icons.Default.Print, contentDescription = null) }
                Spacer(modifier = Modifier.width(10.dp))
                Button(onClick = tamamlandiClick, modifier = Modifier.weight(1f).height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)), shape = RoundedCornerShape(12.dp)) { androidx.compose.material3.Icon(Icons.Default.DoneAll, contentDescription = null) }
            }
        }
    }
    }
}

@Composable
fun RaporEkrani(hafiza: HafizaYoneticisi) {
    var isLoading by remember { mutableStateOf(true) }
    var rapor by remember { mutableStateOf<DailyReportResponse?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var selectedDate by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableStateOf(0) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedDate, refreshTrigger) {
        isLoading = true
        try {
            val api = ApiClient.getApi(hafiza.kasaIpOku(), hafiza.kasaTokenOku())
            val rsp = api.gunlukRaporGetir(selectedDate)
            if (rsp.isSuccessful) {
                rapor = rsp.body()
            } else {
                errorMsg = "Veri alınamadı: ${rsp.code()}"
            }
        } catch (e: Exception) {
            errorMsg = "Bağlantı hatası: ${e.message}"
        } finally {
            isLoading = false
        }
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFFF54E4E))
        }
    } else if (errorMsg != null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = errorMsg!!, color = Color.Red, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    } else {
        rapor?.let { r ->
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Üst Bar: Tarih Seçimi ve Sıfırlama
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Button(
                            onClick = { expanded = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333333))
                        ) {
                            Text(selectedDate ?: "📅 Bugün", color = Color.White)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Bugün") },
                                onClick = { selectedDate = null; expanded = false }
                            )
                            r.availableDates?.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text(d) },
                                    onClick = { selectedDate = d; expanded = false }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                try {
                                    val api = ApiClient.getApi(hafiza.kasaIpOku(), hafiza.kasaTokenOku())
                                    val rsp = api.verileriSifirla()
                                    if (rsp.isSuccessful) {
                                        selectedDate = null
                                        refreshTrigger++
                                    }
                                } catch (e: Exception) {}
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                    ) {
                        Text("🗑️ Verileri Sıfırla", color = Color.White)
                    }
                }

                val titlePrefix = if (r.isSpecificDate == true) "Seçili Gün" else "Bugünkü"

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RaporKarti(
                        baslik = "$titlePrefix Ciro", deger = "${(r.bugunkuCiro ?: 0.0).toInt()} ₺", altYazi = "",
                        arkaPlan = Color(0xFF112211), degerRengi = Color(0xFF4CAF50),
                        modifier = Modifier.weight(1f)
                    )
                    RaporKarti(
                        baslik = "Haftalık Ciro", deger = "${(r.haftalikCiro ?: 0.0).toInt()} ₺", altYazi = "",
                        arkaPlan = Color(0xFF181818), degerRengi = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RaporKarti(
                        baslik = "$titlePrefix Sipariş", deger = "${r.bugunkuSiparis ?: 0} Adet", altYazi = "",
                        arkaPlan = Color(0xFF181818), degerRengi = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    RaporKarti(
                        baslik = "Haftalık Sipariş", deger = "${r.haftalikSiparis ?: 0} Adet", altYazi = "",
                        arkaPlan = Color(0xFF181818), degerRengi = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RaporKarti(
                        baslik = "Favori Döner", deger = r.favoriDoner?.ad ?: "-", altYazi = "${r.favoriDoner?.satis ?: 0} Satış",
                        arkaPlan = Color(0xFF2E1C0A), degerRengi = Color(0xFFFFCA28),
                        modifier = Modifier.weight(1f)
                    )
                    RaporKarti(
                        baslik = "Favori Ürün", deger = r.favoriUrun?.ad ?: "-", altYazi = "${r.favoriUrun?.satis ?: 0} Satış",
                        arkaPlan = Color(0xFF0D1B2A), degerRengi = Color(0xFF90CAF9),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    DonerKarti(
                        baslik = "$titlePrefix Satılan Döner",
                        etKg = r.bugunSatilanEtKg ?: "0",
                        tavukKg = r.bugunSatilanTavukKg ?: "0",
                        modifier = Modifier.weight(1f)
                    )
                    RaporKarti(
                        baslik = "Ortalama Sepet Tutarı", deger = "${(r.ortalamaSepetTutari ?: 0.0).toInt()} ₺", altYazi = "$titlePrefix Sipariş Başına",
                        arkaPlan = Color(0xFF221533), degerRengi = Color(0xFFCE93D8),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun RaporKarti(baslik: String, deger: String, altYazi: String, arkaPlan: Color, degerRengi: Color, sagUstMetin: String? = null, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.height(140.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = arkaPlan),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(text = baslik, color = Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(text = deger, color = degerRengi, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text(text = altYazi, color = Color.LightGray, fontSize = 12.sp)
            }
            if (sagUstMetin != null) {
                Text(text = sagUstMetin, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).background(Color(0x55000000), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
    }
}

@Composable
fun DonerKarti(baslik: String, etKg: String, tavukKg: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.height(140.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D1111)),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Text(text = baslik, color = Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                // Et Döner
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(etKg, color = Color(0xFFEF9A9A), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("kg", color = Color.Gray, fontSize = 16.sp, modifier = Modifier.padding(bottom = 3.dp), fontWeight = FontWeight.Bold)
                    }
                    Text("Et Döner", color = Color.LightGray, fontSize = 12.sp)
                }
                
                // Divider
                Box(modifier = Modifier.width(1.dp).height(40.dp).background(Color.DarkGray))
                
                // Tavuk Döner
                Column(modifier = Modifier.weight(1f).padding(start = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(tavukKg, color = Color(0xFF90CAF9), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("kg", color = Color.Gray, fontSize = 16.sp, modifier = Modifier.padding(bottom = 3.dp), fontWeight = FontWeight.Bold)
                    }
                    Text("Tavuk Döner", color = Color.LightGray, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun SistemLoglariDialog(hafiza: HafizaYoneticisi, onDismiss: () -> Unit) {
    var logs by remember { mutableStateOf<List<SystemLog>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf("") }
    var cursorBlink by remember { mutableStateOf(true) }
    
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            cursorBlink = !cursorBlink
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            try {
                val api = ApiClient.getApi(hafiza.kasaIpOku(), hafiza.kasaTokenOku())
                val res = api.loglariGetir()
                if (res.isSuccessful && res.body() != null) {
                    logs = res.body()!!
                    errorMsg = ""
                } else {
                    errorMsg = "Loglar alınamadı (Hata Kodu: ${res.code()})"
                }
            } catch (e: Exception) {
                errorMsg = "Kasa bağlantı hatası!"
            }
            isLoading = false
            delay(3000)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E1E),
        modifier = Modifier.fillMaxHeight(0.9f).fillMaxWidth(0.95f),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("root@saracapp:~# tail -f /var/log/system.log", color = Color(0xFF4CAF50), fontSize = 14.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                if (cursorBlink) {
                    Text(" █", color = Color(0xFF4CAF50), fontSize = 14.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A0A), shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).border(1.dp, Color(0xFF333333), androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).padding(8.dp)) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color(0xFF4CAF50), modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp))
                } else if (errorMsg.isNotEmpty()) {
                    Text(errorMsg, color = Color(0xFFFF5252), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, modifier = Modifier.padding(16.dp))
                } else if (logs.isEmpty()) {
                    Text("root@saracapp:~# No logs found.", color = Color.Gray, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, modifier = Modifier.padding(16.dp))
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(logs) { log ->
                            val textColor = when (log.type) {
                                "success" -> Color(0xFF4CAF50)
                                "error" -> Color(0xFFFF5252)
                                "warning" -> Color(0xFFFFC107)
                                else -> Color(0xFF64B5F6)
                            }
                            androidx.compose.material3.Text(
                                androidx.compose.ui.text.buildAnnotatedString {
                                    pushStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFF888888)))
                                    append("[${log.time}] ")
                                    pop()
                                    pushStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFFE0E0E0), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                                    append("[${log.source}] ")
                                    pop()
                                    pushStyle(androidx.compose.ui.text.SpanStyle(color = textColor))
                                    append(log.message)
                                    pop()
                                },
                                fontSize = 13.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333333))) {
                Text("Kapat", color = Color.White, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            }
        }
    )
}

@Composable
fun AdminPanelScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("SaracogluDefteri", Context.MODE_PRIVATE)
    var localIp by remember { mutableStateOf(prefs.getString("admin_local_ip", "192.168.1.") ?: "192.168.1.") }
    var logs by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    fun fetchLogs() {
        if (localIp.isBlank()) return
        prefs.edit().putString("admin_local_ip", localIp).apply()
        isLoading = true
        errorMsg = null
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val client = okhttp3.OkHttpClient.Builder()
                    .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
                val url = "http://$localIp:3005/api/local_logs"
                val request = okhttp3.Request.Builder().url(url).build()
                val response = client.newCall(request).execute()
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: "[]"
                    val jsonArray = org.json.JSONArray(body)
                    val list = mutableListOf<Map<String, Any>>()
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        list.add(mapOf(
                            "name" to obj.getString("name"),
                            "size" to obj.getLong("size"),
                            "time" to obj.getLong("time")
                        ))
                    }
                    withContext(Dispatchers.Main) {
                        logs = list
                        isLoading = false
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        errorMsg = "Sunucu hatası: ${response.code}"
                        isLoading = false
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    errorMsg = "Bağlantı hatası: ${e.message}"
                    isLoading = false
                }
            }
        }
    }

    var showRemote by remember { mutableStateOf(false) }
    
    if (showRemote) {
        RemoteTerminalScreen(onBack = { showRemote = false })
        return
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0F0F0F)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                androidx.compose.material3.Icon(Icons.Default.Close, contentDescription = "Geri", tint = Color.White)
            }
            Text("Admin Paneli", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Button(
            onClick = { showRemote = true },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
        ) {
            Text("Uzak Yönetim (C2 Terminal)", color = Color.White, fontWeight = FontWeight.Bold)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        OutlinedTextField(
            value = localIp,
            onValueChange = { localIp = it },
            label = { Text("Kasa Yerel IP (örn: 192.168.1.50)") },
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFFF54E4E)
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { fetchLogs() },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF54E4E))
        ) {
            Text("Dosyaları Getir", color = Color.White, fontWeight = FontWeight.Bold)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        if (isLoading) {
            CircularProgressIndicator(color = Color(0xFFF54E4E), modifier = Modifier.align(Alignment.CenterHorizontally))
        } else if (errorMsg != null) {
            Text(errorMsg!!, color = Color.Red, modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(logs.size) { index ->
                    val log = logs[index]
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable {
                            val url = "http://$localIp:3005/api/local_logs/download/${log["name"]}"
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                            intent.data = android.net.Uri.parse(url)
                            context.startActivity(intent)
                        },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(log["name"].toString(), color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Boyut: ${log["size"].toString()} bytes", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteTerminalScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("SaracogluDefteri", Context.MODE_PRIVATE)
    
    var command by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("Kasa'ya bağlanılıyor...") }
    var ws by remember { mutableStateOf<WebSocket?>(null) }
    var connected by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val ip = prefs.getString("KASA_IP", "")?.trim() ?: ""
        val token = prefs.getString("KASA_TOKEN", "") ?: ""
        val devId = prefs.getString("CIHAZ_ID", "") ?: ""
        if (ip.isBlank()) {
            output = "Hata: Kasa IP ayarlanmamış."
            return@LaunchedEffect
        }
        
        val termDevId = "${devId}-term"
        
        val wsUrl = if (ip.startsWith("https://")) {
            ip.replace("https://", "wss://") + (if (ip.endsWith("/")) "ws?token=$token&deviceId=$termDevId" else "/ws?token=$token&deviceId=$termDevId")
        } else if (ip.startsWith("http://")) {
            ip.replace("http://", "ws://") + (if (ip.endsWith("/")) "ws?token=$token&deviceId=$termDevId" else "/ws?token=$token&deviceId=$termDevId")
        } else if (ip.contains("sarac.bilalgnd.shop")) {
            "wss://$ip/ws?token=$token&deviceId=$termDevId"
        } else {
            "ws://$ip/ws?token=$token&deviceId=$termDevId"
        }

        val client = OkHttpClient()
        val request = Request.Builder().url(wsUrl).build()
        val socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                connected = true
                output = "✅ Kasa sunucusuna bağlandı. Kasa'dan yanıt bekleniyor...\n"
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    if (text.trim().startsWith("{")) {
                        val jsonObj = JSONObject(text)
                        if (jsonObj.has("type") && jsonObj.getString("type") == "remote_response") {
                            val respOutput = jsonObj.getString("output")
                            output += "\n> ${respOutput}"
                        }
                    }
                } catch (e: Exception) {}
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                connected = false
                output += "\n🔴 Bağlantı koptu."
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                connected = false
                output += "\n❌ Bağlantı hatası: ${t.message}"
            }
        })
        ws = socket
    }
    
    fun sendCommand(cmd: String) {
        if (!connected) return
        output += "\n$ $cmd"
        val payload = JSONObject().apply {
            put("type", "remote_command")
            put("command", cmd)
            put("commandId", System.currentTimeMillis().toString())
            put("targetDeviceId", "KASA")
        }
        ws?.send(payload.toString())
        command = ""
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0F0F0F)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { ws?.close(1000, "User left"); onBack() }) {
                androidx.compose.material3.Icon(Icons.Default.Close, contentDescription = "Geri", tint = Color.White)
            }
            Text("Uzak Yönetim (C2 Terminal)", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Hazır Butonlar
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Button(onClick = { sendCommand("dir") }, colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)) { Text("Test (Dir)", color = Color.White) }
            Button(onClick = { sendCommand("ipconfig") }, colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)) { Text("IP Bilgisi", color = Color.White) }
            Button(onClick = { sendCommand("type trendyol_siparis_loglari.txt") }, colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)) { Text("Logları Oku", color = Color.White) }
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Button(onClick = { sendCommand("shutdown /r /t 5") }, colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) { Text("Kasayı Yeniden Başlat", color = Color.White) }
            Button(onClick = { sendCommand("taskkill /F /IM SaracApp.exe") }, colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) { Text("Uygulamayı Kapat", color = Color.White) }
        }

        Spacer(modifier = Modifier.height(16.dp))
        
        // Terminal Ekranı
        val scrollState = rememberScrollState()
        Box(modifier = Modifier.fillMaxWidth().weight(1f).background(Color(0xFF1E1E1E), RoundedCornerShape(8.dp)).padding(8.dp).verticalScroll(scrollState)) {
            Text(output, color = Color(0xFF00FF00), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("CMD komutu yaz...", color = Color.Gray) },
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF00FF00),
                    unfocusedTextColor = Color(0xFF00FF00),
                    focusedBorderColor = Color.DarkGray
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { sendCommand(command) },
                enabled = connected && command.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
            ) {
                Text("Gönder", color = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteFileManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("SaracogluDefteri", Context.MODE_PRIVATE)
    
    var currentPath by remember { mutableStateOf("") }
    var files by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var statusText by remember { mutableStateOf("Kasa'ya bağlanılıyor...") }
    var ws by remember { mutableStateOf<WebSocket?>(null) }
    var connected by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    
    // File Picker
    val filePickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val inputStream = context.contentResolver.openInputStream(uri)
                    val bytes = inputStream?.readBytes()
                    inputStream?.close()
                    if (bytes != null) {
                        val base64Data = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                        
                        // Try to get filename
                        var fileName = "upload_${System.currentTimeMillis()}"
                        val cursor = context.contentResolver.query(uri, null, null, null, null)
                        cursor?.use {
                            if (it.moveToFirst()) {
                                val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                                if (nameIndex >= 0) fileName = it.getString(nameIndex)
                            }
                        }
                        
                        val payload = JSONObject().apply {
                            put("type", "remote_fs_write")
                            put("commandId", System.currentTimeMillis().toString())
                            put("targetDeviceId", "KASA")
                            put("path", if (currentPath.isEmpty()) fileName else "$currentPath\$fileName")
                            put("data", base64Data)
                        }
                        withContext(Dispatchers.Main) {
                            statusText = "Yükleniyor..."
                        }
                        ws?.send(payload.toString())
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        statusText = "Yükleme hatası: ${e.message}"
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val ip = prefs.getString("KASA_IP", "")?.trim() ?: ""
        val token = prefs.getString("KASA_TOKEN", "") ?: ""
        val devId = prefs.getString("CIHAZ_ID", "") ?: ""
        if (ip.isBlank()) {
            statusText = "Hata: Kasa IP ayarlanmamış."
            return@LaunchedEffect
        }
        
        val termDevId = "${devId}-fm"
        
        val wsUrl = if (ip.startsWith("https://")) {
            ip.replace("https://", "wss://") + (if (ip.endsWith("/")) "ws?token=$token&deviceId=$termDevId" else "/ws?token=$token&deviceId=$termDevId")
        } else if (ip.startsWith("http://")) {
            ip.replace("http://", "ws://") + (if (ip.endsWith("/")) "ws?token=$token&deviceId=$termDevId" else "/ws?token=$token&deviceId=$termDevId")
        } else if (ip.contains("sarac.bilalgnd.shop")) {
            "wss://$ip/ws?token=$token&deviceId=$termDevId"
        } else {
            "ws://$ip/ws?token=$token&deviceId=$termDevId"
        }

        val client = OkHttpClient()
        val request = Request.Builder().url(wsUrl).build()
        val socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                connected = true
                statusText = "Bağlandı. Dosyalar alınıyor..."
                val payload = JSONObject().apply {
                    put("type", "remote_fs_list")
                    put("commandId", System.currentTimeMillis().toString())
                    put("targetDeviceId", "KASA")
                    put("path", "")
                }
                webSocket.send(payload.toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    if (text.trim().startsWith("{")) {
                        val jsonObj = JSONObject(text)
                        if (jsonObj.has("type") && jsonObj.getString("type") == "remote_fs_response") {
                            val action = jsonObj.optString("action")
                            if (action == "list") {
                                currentPath = jsonObj.optString("currentPath", "")
                                val dataObj = jsonObj.opt("data")
                                if (dataObj is org.json.JSONArray) {
                                    val list = mutableListOf<JSONObject>()
                                    for (i in 0 until dataObj.length()) {
                                        list.add(dataObj.getJSONObject(i))
                                    }
                                    list.sortBy { !it.optBoolean("isDirectory") }
                                    files = list
                                    statusText = "Hazır ($currentPath)"
                                } else {
                                    statusText = "Liste okunamadı: ${jsonObj.optJSONObject("data")?.optString("error")}"
                                }
                            } else if (action == "read") {
                                val error = jsonObj.optJSONObject("data")?.optString("error")
                                if (error != null && error.isNotEmpty()) {
                                    statusText = "Okuma hatası: $error"
                                } else {
                                    val base64Data = jsonObj.optString("data")
                                    val fileName = jsonObj.optString("fileName", "downloaded_file")
                                    val bytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                                    try {
                                        val downloadsFolder = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                                        val file = java.io.File(downloadsFolder, fileName)
                                        java.io.FileOutputStream(file).use { it.write(bytes) }
                                        statusText = "Dosya İndirildi: ${file.absolutePath}"
                                        
                                        // Open it
                                        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
                                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                                        intent.setDataAndType(uri, "*/*")
                                        intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        context.startActivity(intent)
                                    } catch(e:Exception) {
                                        statusText = "Kaydetme hatası: ${e.message}"
                                    }
                                }
                            } else if (action == "write") {
                                val error = jsonObj.optJSONObject("data")?.optString("error")
                                if (error != null && error.isNotEmpty()) {
                                    statusText = "Yükleme hatası: $error"
                                } else {
                                    statusText = "Dosya Yüklendi!"
                                    // Refresh list
                                    val payload = JSONObject().apply {
                                        put("type", "remote_fs_list")
                                        put("commandId", System.currentTimeMillis().toString())
                                        put("targetDeviceId", "KASA")
                                        put("path", currentPath)
                                    }
                                    webSocket.send(payload.toString())
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    statusText = "Veri hatası: ${e.message}"
                }
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                connected = false
                statusText = "Bağlantı koptu."
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                connected = false
                statusText = "Bağlantı hatası: ${t.message}"
            }
        })
        ws = socket
    }
    
    Scaffold(
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { Text("Uzak Dosya Yöneticisi", color = Color.White, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = { ws?.close(1000, "User left"); onBack() }) {
                        androidx.compose.material3.Icon(Icons.Default.ArrowBack, contentDescription = "Geri", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        statusText = "Yenileniyor..."
                        val payload = JSONObject().apply {
                            put("type", "remote_fs_list")
                            put("commandId", System.currentTimeMillis().toString())
                            put("targetDeviceId", "KASA")
                            put("path", currentPath)
                        }
                        ws?.send(payload.toString())
                    }) {
                        androidx.compose.material3.Icon(Icons.Default.Refresh, contentDescription = "Yenile", tint = Color.White)
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF121212))
            )
        },
        floatingActionButton = {
            androidx.compose.material3.FloatingActionButton(
                onClick = { filePickerLauncher.launch("*/*") },
                containerColor = Color(0xFF4CAF50),
                contentColor = Color.White
            ) {
                androidx.compose.material3.Icon(Icons.Default.Add, contentDescription = "Dosya Yükle")
            }
        }
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0F0F0F)).padding(paddingValues).padding(8.dp)) {
            
            Text(statusText, color = Color(0xFF4CAF50), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E1E), androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).padding(8.dp)) {
                IconButton(onClick = {
                    val parentPath = currentPath.substringBeforeLast("\\", "").takeIf { it.isNotEmpty() } ?: currentPath.substringBeforeLast("/", "")
                    val payload = JSONObject().apply {
                        put("type", "remote_fs_list")
                        put("commandId", System.currentTimeMillis().toString())
                        put("targetDeviceId", "KASA")
                        put("path", parentPath)
                    }
                    ws?.send(payload.toString())
                }) {
                    androidx.compose.material3.Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Yukarı Çık", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text(currentPath.ifEmpty { "Kök Dizin" }, color = Color.White, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
            }
            
            Spacer(Modifier.height(8.dp))
            
            androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(files.size) { index ->
                    val f = files[index]
                    val isDir = f.optBoolean("isDirectory")
                    val name = f.optString("name")
                    val size = f.optLong("size")
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(Color(0xFF1E1E1E), androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .clickable {
                                if (isDir) {
                                    val newPath = if (currentPath.isEmpty()) name else if (currentPath.contains("\\\\")) "$currentPath\\\\$name" else "$currentPath/$name"
                                    val payload = JSONObject().apply {
                                        put("type", "remote_fs_list")
                                        put("commandId", System.currentTimeMillis().toString())
                                        put("targetDeviceId", "KASA")
                                        put("path", newPath)
                                    }
                                    ws?.send(payload.toString())
                                } else {
                                    statusText = "İndiriliyor: $name"
                                    val targetFile = if (currentPath.isEmpty()) name else if (currentPath.contains("\\\\")) "$currentPath\\\\$name" else "$currentPath/$name"
                                    val payload = JSONObject().apply {
                                        put("type", "remote_fs_read")
                                        put("commandId", System.currentTimeMillis().toString())
                                        put("targetDeviceId", "KASA")
                                        put("path", targetFile)
                                    }
                                    ws?.send(payload.toString())
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = if (isDir) Icons.Default.List else Icons.Default.Info,
                            contentDescription = null,
                            tint = if (isDir) Color(0xFFFFC107) else Color.Gray,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, color = Color.White, fontSize = 15.sp, maxLines = 1)
                            if (!isDir) {
                                Text("${size / 1024} KB", color = Color.Gray, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedFilesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var files by remember { mutableStateOf<org.json.JSONArray?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val hafiza = HafizaYoneticisi(context)
    val ip = hafiza.kasaIpOku()

    fun fetchFiles() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val request = okhttp3.Request.Builder()
                    .url("https://sarac.bilalgnd.shop/api/shared")
                    .build()
                val response = okhttp3.OkHttpClient().newCall(request).execute()
                if (response.isSuccessful) {
                    val resStr = response.body?.string()
                    files = org.json.JSONArray(resStr)
                } else {
                    files = org.json.JSONArray()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                files = org.json.JSONArray()
            }
        }
    }

    LaunchedEffect(Unit) {
        fetchFiles()
    }

    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        uri?.let {
            isLoading = true
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val contentResolver = context.contentResolver
                    val cursor = contentResolver.query(it, null, null, null, null)
                    var fileName = "upload"
                    if (cursor != null && cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1) fileName = cursor.getString(nameIndex)
                        cursor.close()
                    }
                    
                    val inputStream = contentResolver.openInputStream(it)
                    val bytes = inputStream?.readBytes()
                    inputStream?.close()

                    if (bytes != null) {
                        val requestBody = okhttp3.MultipartBody.Builder()
                            .setType(okhttp3.MultipartBody.FORM)
                            .addFormDataPart("file", fileName, bytes.toRequestBody("application/octet-stream".toMediaTypeOrNull()))
                            .build()

                        val request = okhttp3.Request.Builder()
                            .url("https://sarac.bilalgnd.shop/api/shared/upload")
                            .post(requestBody)
                            .build()

                        val response = okhttp3.OkHttpClient().newCall(request).execute()
                        withContext(Dispatchers.Main) {
                            isLoading = false
                            if (response.isSuccessful) {
                                fetchFiles()
                            } else {
                                Toast.makeText(context, "Yükleme hatası", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        isLoading = false
                        Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ortak Dosya Paylaşımı", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Geri", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { fetchFiles() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Yenile", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E1E1E))
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { launcher.launch("*/*") },
                containerColor = Color(0xFF4CAF50)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Dosya Yükle", tint = Color.White)
            }
        },
        containerColor = Color.Black
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Color(0xFF4CAF50))
            }
            if (files == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (files!!.length() == 0) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Henüz dosya yüklenmemiş.", color = Color.Gray)
                }
            } else {
                androidx.compose.foundation.lazy.LazyColumn {
                    items(files!!.length()) { i ->
                        val obj = files!!.getJSONObject(i)
                        val name = obj.getString("name")
                        val size = obj.getLong("size")
                        val sizeMb = size / 1024.0 / 1024.0
                        
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(8.dp).clickable {
                                val url = "https://sarac.bilalgnd.shop/shared_files/$name"
                                val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                context.startActivity(intent)
                            },
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(String.format(java.util.Locale.US, "%.2f MB", sizeMb), color = Color.Gray, fontSize = 12.sp)
                                }
                                IconButton(onClick = {
                                    CoroutineScope(Dispatchers.IO).launch {
                                        try {
                                            val request = okhttp3.Request.Builder()
                                                .url("https://sarac.bilalgnd.shop/api/shared/$name")
                                                .delete()
                                                .build()
                                            okhttp3.OkHttpClient().newCall(request).execute()
                                            withContext(Dispatchers.Main) { fetchFiles() }
                                        } catch (e: Exception) {}
                                    }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color(0xFFF44336))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
