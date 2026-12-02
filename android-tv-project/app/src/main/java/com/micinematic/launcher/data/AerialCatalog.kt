package com.micinematic.launcher.data

/**
 * A few of Apple's free tvOS aerial videos (2K H.264), streamed from Apple's public server.
 * Used only for the optional "Aerial video" idle screen; nothing is downloaded or stored.
 */
data class AerialVideo(val place: String, val category: String, private val file: String) {
    val url: String get() = BASE + file

    companion object {
        private const val BASE = "http://sylvan.apple.com/itunes-assets/Aerials116/v4/97/e9/06/97e90616-1227-c670-6118-bd5ae991b43b/"

        val ALL = listOf(
        AerialVideo("Antarctica's Southern Lights", "SPACE", "comp_GMT110_112NC_364D_1054_AURORA_ANTARTICA__COMP_FINAL_v34_PS_SDR_20181107_SDR_2K_AVC.mov"),
        AerialVideo("Caribbean Sea", "SPACE", "comp_A105_C002_v06_SDR_FINAL_25062018_SDR_2K_AVC.mov"),
        AerialVideo("California", "SPACE", "comp_GMT306_139NC_139J_3066_CALI_TO_VEGAS_v08_SDR_PS_20180824_SDR_2K_AVC.mov"),
        AerialVideo("North Africa", "SPACE", "comp_A103_C002_0205DG_v12_SDR_FINAL_20180706_SDR_2K_AVC.mov"),
        AerialVideo("Liwa Dune Fields", "LANDSCAPES", "comp_LW_L001_C006_PSNK_DENOISE_v02_SDR_PS_FINAL_20180709_SDR_2K_AVC.mov"),
        AerialVideo("China Silhouette", "LANDSCAPES", "comp_C003_C003_PS_v01_SDR_PS_20180925_SDR_2K_AVC.mov"),
        AerialVideo("Scotland Coast", "LANDSCAPES", "S003_C020_SDR_2K_AVC.mov"),
        AerialVideo("Hawaii Coastline", "LANDSCAPES", "comp_H007_C003_PS_v01_SDR_PS_20180925_SDR_2K_AVC.mov"),
        AerialVideo("Dubai Skyline", "CITIES", "comp_DB_D002_C003_PSNK_v04_SDR_PS_20180914_SDR_2K_AVC.mov"),
        AerialVideo("Los Angeles Overpass", "CITIES", "comp_LA_A005_C009_PSNK_ALT_v09_SDR_PS_201809134_SDR_2K_AVC.mov"),
        AerialVideo("New York from Above", "CITIES", "comp_N008_C009_PS_v01_SDR_PS_20180925_SDR_2K_AVC.mov"),
        AerialVideo("San Francisco Night", "CITIES", "comp_A015_C018_0128ZS_v03_SDR_PS_FINAL_20180709__SDR_2K_AVC.mov"),
        AerialVideo("Tahiti Waves Mist", "UNDERWATER", "g201_TH_803_A001_8_SDR_20191031_SDR_2K_AVC.mov"),
        AerialVideo("California Dolphin Pod", "UNDERWATER", "DL_B002_C011_SDR_20191122_SDR_2K_AVC.mov"),
        AerialVideo("Barracuda Battery", "UNDERWATER", "BO_A018_C029_SDR_20190812_SDR_2K_AVC.mov"),
        AerialVideo("Gray Reef Sharks", "UNDERWATER", "FK_U009_C004_SDR_20191220_SDR_2K_AVC.mov"),
        )

        fun pick(category: String, exclude: String? = null): AerialVideo {
            val pool = ALL.filter { category == "ALL" || it.category == category }.ifEmpty { ALL }
            val choices = pool.filter { it.url != exclude }.ifEmpty { pool }
            return choices.random()
        }
    }
}
