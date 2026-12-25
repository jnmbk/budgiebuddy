package com.muhabbetkusum.app.model

/**
 * All 15 authentic Melopsittacus undulatus behaviors & animation states researched from avian body language guides.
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
    YAWNING(
        labelTr = "Derin derin esniyor...",
        guideTitle = "Esneme",
        guideDesc = "Gevşediğinde veya uyku vakti yaklaştığında gagasını genişçe açarak esner."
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
 * Real-time animated pose parameters consumed at 60 FPS by RealisticBudgieRenderer.
 */
data class BudgiePose(
    val behavior: BudgieBehavior = BudgieBehavior.IDLE,
    val timeSec: Float = 0f,
    val breathPhase: Float = 0f,
    val blinkAmount: Float = 0f,        // 0 = open, 1 = fully closed
    val drowsiness: Float = 0f,         // 0 = alert, 1 = deeply drowsy
    val eyePinAmount: Float = 0f,       // 0 = normal pupil, 1 = excitedly pinned pupil
    val headTiltDeg: Float = 0f,        // sideways / curious angle
    val headOffsetX: Float = 0f,        // subtle neck forward/back shift
    val headOffsetY: Float = 0f,        // head bobbing & bowing
    val beakOpen: Float = 0f,           // 0 = closed, 1 = wide open (yawn/chirp)
    val beakGrindOffset: Float = 0f,    // subtle mandible shift
    val fluffAmount: Float = 0f,        // 0 = sleek, 1 = puffed cotton ball
    val cheekFluff: Float = 0f,         // 0 = sleek, 1 = puffed mutton chops when petted
    val shudderOffsetX: Float = 0f,     // rapid feather shake jitter
    val wingStretch: Float = 0f,        // 0 = folded, 1 = extended backward & fanned
    val wingFlapAngle: Float = 0f,      // 0 = folded, 1 = raised high
    val tailWagDeg: Float = 0f,         // happy tail wag angle
    val tailFan: Float = 0f,            // 0 = narrow, 1 = fanned during stretch
    val oneFootTuck: Float = 0f,        // 0 = two feet, 1 = right foot tucked in belly
    val preenProgress: Float = 0f,      // 0 = normal, 1 = head dipped into wing feathers
    val eatProgress: Float = 0f,        // 0 = hidden bowl, >0 = bowl visible + pecking
    val drinkProgress: Float = 0f,      // 0 = hidden cup, >0 = cup visible + dip/swallow
    val sleepTuckAmount: Float = 0f,    // 0 = awake, 1 = head tucked under back/wing feathers
    val pettingIntensity: Float = 0f,   // 0..1 active finger stroking
    val showHungryHint: Boolean = false,
    val showThirstyHint: Boolean = false,
    val isNightAmbiance: Boolean = false
)

/**
 * Persistent bird vitals and user settings synchronized across App, Overlay, Wallpaper, and Widget.
 */
data class BudgieCareState(
    val name: String = "Maviş",
    val hunger: Float = 0.85f,          // 1.0 = full, 0.0 = hungry
    val thirst: Float = 0.85f,          // 1.0 = hydrated, 0.0 = thirsty
    val happiness: Float = 0.90f,       // 1.0 = ecstatic
    val energy: Float = 0.92f,          // 1.0 = rested
    val lastUpdatedMs: Long = System.currentTimeMillis(),
    val napUntilMs: Long = 0L,
    val sleepStartHour: Int = 22,
    val sleepEndHour: Int = 7,
    val daytimeNapsEnabled: Boolean = true,
    val nightQuietMode: Boolean = true,
    val careNotificationsEnabled: Boolean = true,
    val soundVolume: Float = 0.85f,
    val overlaySizeScale: Float = 1.0f, // 0.8 = small, 1.0 = medium, 1.25 = large
    val overlayX: Int = 60,
    val overlayY: Int = 360
) {
    val isHungry: Boolean get() = hunger < 0.35f
    val isThirsty: Boolean get() = thirst < 0.35f
}
