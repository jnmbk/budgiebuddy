package com.muhabbetkusum.app.model

/**
 * Authentic Melopsittacus undulatus behaviors & animation states.
 */
enum class BudgieBehavior(val labelTr: String, val guideTitle: String, val guideDesc: String) {
    IDLE(
        labelTr = "Tünekte sakin duruyor",
        guideTitle = "Sakin Duruş & Göz Kırpma",
        guideDesc = "Düzgün tüyler ve yavaş nefes, kuşun kendini güvende hissettiğini gösterir."
    ),
    CURIOUS_TILT(
        labelTr = "Kafasını eğip merakla bakıyor",
        guideTitle = "Meraklı Kafa Eğme",
        guideDesc = "Muhabbet kuşları dikkatini çeken bir şeye veya size bakarken başını yana eğer."
    ),
    HEAD_BOB(
        labelTr = "Mutlu mutlu kafa sallıyor!",
        guideTitle = "Kafa Sallama & Göz Bebeği",
        guideDesc = "Heyecan, oyun isteği ve mutluluk göstergesidir; göz bebekleri küçülüp büyür."
    ),
    PETTING_BLISS(
        labelTr = "Başını okşamanı çok sevdi",
        guideTitle = "Sevdirme & Yanak Kabartma",
        guideDesc = "Kendi ulaşamadığı baş ve yanak tüylerinin okşanmasına bayılır, gözlerini kısar."
    ),
    WING_STRETCH(
        labelTr = "Kanat ve bacak geriyor",
        guideTitle = "Kanat & Bacak Germe",
        guideDesc = "Uzun süre oturduktan veya uyandıktan sonra kanadını ve bacağını geriye doğru esnetir."
    ),
    FLUFF_SHUDDER(
        labelTr = "Tüylerini kabartıp silkelendi",
        guideTitle = "Tüy Kabartma, Silkelenme & Kuyruk",
        guideDesc = "Tüylerini top gibi kabartıp silkelenir ve sonunda kuyruğunu hızla sallar."
    ),
    PREENING(
        labelTr = "Tüylerini düzeltip bakım yapıyor",
        guideTitle = "Tüy Bakımı (Preening)",
        guideDesc = "Gagasıyla kanat ve sırt tüylerini tarayarak temiz ve bakımlı tutar."
    ),
    ONE_FOOT_REST(
        labelTr = "Tek ayak üstünde keyif yapıyor",
        guideTitle = "Tek Ayak Üstünde Durma",
        guideDesc = "Kendini tamamen rahat ve güvende hissettiğinde bir ayağını karın tüylerine çeker."
    ),
    WING_FLAP(
        labelTr = "Enerji atmak için kanat çırpıyor!",
        guideTitle = "Tünekte Kanat Çırpma",
        guideDesc = "Özellikle sabahları veya çok enerjik olduğunda kanat kaslarını ısıtmak için çırpar."
    ),
    FLY_TO_BRANCH(
        labelTr = "Başka dala uçup konuyor!",
        guideTitle = "Daldan Dala Uçma",
        guideDesc = "Kuş arada bir enerjik şekilde kanat çırpıp diğer dala uçar ve oraya konar."
    ),
    FLY_AWAY(
        labelTr = "Ürküp uçtu, 5 dk sonra dönecek...",
        guideTitle = "Ürküp Uzaklaşma",
        guideDesc = "Üzerine üst üste 5 kez hızlı dokunulduğunda ürküp uçar ve 5 dakika gizlenir."
    ),
    YAWNING(
        labelTr = "Derin derin esniyor...",
        guideTitle = "Esneme",
        guideDesc = "Gevşediğinde veya uyku vakti yaklaştığında gagasını genişçe açarak esner."
    ),
    SCRATCH_NECK(
        labelTr = "Ayağıyla boynunu kaşıyor",
        guideTitle = "Ayakla Boyun Kaşıma",
        guideDesc = "Başını yana eğip ayağını kaldırarak boyun ve yanak tüylerini keyifle kaşır."
    ),
    BEAK_GRINDING(
        labelTr = "Gagasını gıcırdatıp rahatlıyor",
        guideTitle = "Gaga Gıcırdatma",
        guideDesc = "Uykudan önce mutlu ve huzurlu kuşların çıkardığı hafif 'cırt-cırt' sesidir."
    ),
    EAT_SEEDS(
        labelTr = "Darı yemini afiyetle yiyor",
        guideTitle = "Yem Yeme",
        guideDesc = "Tohumların kabuğunu gagasıyla kırıp yer; arada bir taze yem ister."
    ),
    DRINK_WATER(
        labelTr = "Taze suyundan yudumluyor",
        guideTitle = "Su İçme",
        guideDesc = "Suyu gagasına alıp başını yukarı kaldırarak yutar."
    ),
    DAY_NAP(
        labelTr = "Gündüz kısa şekerleme yapıyor",
        guideTitle = "Gündüz Şekerlemesi",
        guideDesc = "Gündüzleri arada bir tüylerini kabartıp kısa kestirmeler yapabilir."
    ),
    NIGHT_SLEEP(
        labelTr = "Başını kanadına gömüp uyuyor",
        guideTitle = "Gece Derin Uykusu",
        guideDesc = "Gece olunca başını geriye çevirip sırt/kanat tüylerinin içine gömerek uyur."
    )
}

/**
 * Real-time animated 3D pose parameters consumed at 60 FPS by BudgieGL3DRenderer.
 */
data class BudgiePose(
    val behavior: BudgieBehavior = BudgieBehavior.IDLE,
    val timeSec: Float = 0f,
    val breathPhase: Float = 0f,
    val blinkAmount: Float = 0f,
    val drowsiness: Float = 0f,
    val eyePinAmount: Float = 0f,
    val headTiltDeg: Float = 0f,
    val headOffsetX: Float = 0f,
    val headOffsetY: Float = 0f,
    val beakOpen: Float = 0f,
    val beakGrindOffset: Float = 0f,
    val fluffAmount: Float = 0f,
    val cheekFluff: Float = 0f,
    val shudderOffsetX: Float = 0f,
    val wingStretch: Float = 0f,
    val wingFlapAngle: Float = 0f,
    val tailWagDeg: Float = 0f,
    val tailFan: Float = 0f,
    val oneFootTuck: Float = 0f,
    val scratchNeckProgress: Float = 0f,
    val preenProgress: Float = 0f,
    val eatProgress: Float = 0f,
    val drinkProgress: Float = 0f,
    val sleepTuckAmount: Float = 0f,
    val pettingIntensity: Float = 0f,
    val perchPosX: Float = 0f,          // 3D world offset for flying between branches / flying away
    val perchPosY: Float = 0f,
    val perchPosZ: Float = 0f,
    val isHidden: Boolean = false,      // True while hiding during 5-minute fly-away timeout
    val showHungryHint: Boolean = false,
    val showThirstyHint: Boolean = false,
    val isNightAmbiance: Boolean = false
)

/**
 * Controls care notification behavior when the phone screen is turned off.
 */
enum class ScreenOffNotificationMode(val displayName: String) {
    ONLY_WHEN_HUNGRY("Yalnızca acıktığında"),
    NEVER("Ekran kapalıyken hiç gönderme"),
    ALWAYS("Her zaman")
}

/**
 * Persistent bird vitals and user settings synchronized across App, Overlay, Wallpaper, and Widget.
 */
data class BudgieCareState(
    val name: String = "Maviş",
    val companionName: String = "Limon",
    val hunger: Float = 0.85f,
    val thirst: Float = 0.85f,
    val happiness: Float = 0.90f,
    val energy: Float = 0.92f,
    val lastUpdatedMs: Long = System.currentTimeMillis(),
    val napUntilMs: Long = 0L,
    val hiddenUntilMs: Long = 0L,
    val sleepStartHour: Int = 22,
    val sleepEndHour: Int = 7,
    val daytimeNapsEnabled: Boolean = true,
    val nightQuietMode: Boolean = true,
    val careNotificationsEnabled: Boolean = true,
    val screenOffNotificationMode: ScreenOffNotificationMode = ScreenOffNotificationMode.ONLY_WHEN_HUNGRY,
    val soundEnabled: Boolean = true,
    val companionEnabled: Boolean = false,
    val widgetTransparentBg: Boolean = false,
    val soundVolume: Float = 1.0f,
    val overlaySizeScale: Float = 1.0f,
    val overlayX: Int = 60,
    val overlayY: Int = 360
) {
    val isHungry: Boolean get() = hunger < 0.35f
    val isThirsty: Boolean get() = thirst < 0.35f
    fun isHiddenNow(nowMs: Long = System.currentTimeMillis()): Boolean = hiddenUntilMs > nowMs
    fun displayNames(): String = if (companionEnabled) "$name & $companionName" else name
}
