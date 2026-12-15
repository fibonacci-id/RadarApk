package id.fibonacci.day1radar

import com.google.gson.annotations.SerializedName

data class RadarDatabase(
    @SerializedName("last_updated")
    val lastUpdated: String = "",
    @SerializedName("game")
    val game: CategoryGroup = CategoryGroup(),
    @SerializedName("aplikasi")
    val aplikasi: CategoryGroup = CategoryGroup()
)

data class CategoryGroup(
    @SerializedName("baru_rilis")
    val baruRilis: List<RadarItem> = emptyList(),
    @SerializedName("pre_register")
    val preRegister: List<RadarItem> = emptyList(),
    @SerializedName("early_access")
    val earlyAccess: List<RadarItem> = emptyList()
)

data class RadarItem(
    @SerializedName("app_id")
    val appId: String = "",
    @SerializedName("title")
    val title: String = "Tanpa Judul",
    @SerializedName("developer")
    val developer: String = "Unknown",
    @SerializedName("genre")
    val genre: String = "-",
    @SerializedName("score")
    val score: String = "Baru",
    @SerializedName("icon")
    val icon: String = "",
    @SerializedName("summary")
    val summary: String = "",
    @SerializedName("playstore_url")
    val playstoreUrl: String = "",
    @SerializedName("detected_at")
    val detectedAt: String = "",
    @SerializedName("released_date")
    val releasedDate: String = "",
    @SerializedName("open_beta")
    val openBeta: String = "Tidak diumumkan",
    @SerializedName("closed_beta")
    val closedBeta: String = "Tidak diumumkan",
    @SerializedName("discord_url")
    val discordUrl: String = "",
    @SerializedName("facebook_url")
    val facebookUrl: String = "",
    @SerializedName("website_url")
    val websiteUrl: String = "",
    @SerializedName("media")
    val media: List<MediaItem> = emptyList()
)

data class MediaItem(
    @SerializedName("type")
    val type: String = "image", // "video" atau "image"
    @SerializedName("url")
    val url: String = "",
    @SerializedName("thumbnail")
    val thumbnail: String = ""
)