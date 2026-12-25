package com.muhabbetkusum.app.model

import kotlin.random.Random

/**
 * Wing and back plumage marking patterns based on authentic budgerigar (Melopsittacus undulatus) genetics.
 */
enum class WingPattern(val displayName: String, val shortDesc: String) {
    NORMAL("Klasik Dalgalı", "Siyah dalgalı çizgiler"),
    OPALINE("Opalin", "Yumuşak V sırt ve gövde renkli kanat"),
    SPANGLE("Pullu (Spangle)", "İnce koyu çerçeveli parlak pullar"),
    CINNAMON("Tarçın Kanat", "Sıcak tarçın kahvesi çizgiler"),
    GREYWING("Gri Kanat", "Dumanlı açık gri desen"),
    CLEARWING("Düz / Açık", "Desensiz saf açık kanat"),
    PIED("Parçalı (Alaca)", "Alacalı iki tonlu kanat")
}

/**
 * Fleshy cere color above the beak indicating sex/age or mutation.
 */
enum class CereType(val displayName: String, val colorArgb: Int) {
    MALE_BLUE("Erkek (Mavi)", 0xFF2D76D8.toInt()),
    FEMALE_TAN("Dişi (Bej)", 0xFFC8A586.toInt()),
    YOUNG_PINK("Genç / İno (Pembe)", 0xFFE5A4B4.toInt())
}

/**
 * Realistic budgerigar eye variants.
 */
enum class EyeType(val displayName: String) {
    NATURAL_IRIS("Doğal (İrisli)"),
    BABY_BLACK("Yavru (Siyah)"),
    RUBY_RED("İno (Kırmızı)")
}

enum class ThroatSpotStyle {
    CLASSIC, SUBTLE, NONE
}

/**
 * Realistic budgerigar body proportions (from slender wild Australian type to fluffy English Show Jumbo).
 */
enum class BodyBuild(
    val displayName: String,
    val bodyWidthScale: Float,
    val chestDepthScale: Float,
    val headScale: Float
) {
    SLIM("İnce / Doğal", 0.86f, 0.88f, 0.94f),
    CLASSIC("Orta / Klasik", 1.00f, 1.00f, 1.00f),
    JUMBO("İri / Jumbo", 1.16f, 1.14f, 1.10f)
}

enum class MutationCategory(val displayName: String) {
    ALL("Tümü"),
    GREEN("Yeşil"),
    BLUE("Mavi"),
    RAINBOW("Gökkuşağı"),
    PATTERN("Desenli"),
    INO("Saf / İno")
}

data class ColorSwatch(
    val name: String,
    val argb: Int
)

/**
 * Independent 5-zone color configuration for a budgerigar plus pattern, body build, cere, eye and cheek details.
 */
data class BudgieAppearance(
    val presetId: String = "light_green",
    val headColor: Int = 0xFFF7DC4F.toInt(),       // Kafa / Maske
    val upperBodyColor: Int = 0xFF47B349.toInt(),  // Üst Gövde / Sırt
    val lowerBodyColor: Int = 0xFF3DA844.toInt(),  // Alt Gövde / Karın
    val wingColor: Int = 0xFFF6DF6B.toInt(),       // Kanat zemini
    val tailColor: Int = 0xFF1F4E78.toInt(),       // Kuyruk
    val cheekColor: Int = 0xFF4757C8.toInt(),      // Yanak lekesi
    val wingPattern: WingPattern = WingPattern.NORMAL,
    val cereType: CereType = CereType.MALE_BLUE,
    val eyeType: EyeType = EyeType.NATURAL_IRIS,
    val throatSpots: ThroatSpotStyle = ThroatSpotStyle.CLASSIC,
    val bodyBuild: BodyBuild = BodyBuild.SLIM
)

data class BudgieMutationPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: MutationCategory,
    val appearance: BudgieAppearance
)

/**
 * Curated authentic Melopsittacus undulatus plumage shades & 22 recognized mutation presets.
 */
object BudgieCatalog {

    val headSwatches: List<ColorSwatch> = listOf(
        ColorSwatch("Parlak Sarı", 0xFFF7DC4F.toInt()),
        ColorSwatch("Altın Sarısı", 0xFFF2BE2C.toInt()),
        ColorSwatch("Limon Sarısı", 0xFFF7EC88.toInt()),
        ColorSwatch("Saf Beyaz", 0xFFF6F7F5.toInt()),
        ColorSwatch("Krem", 0xFFF5ECD2.toInt()),
        ColorSwatch("Gök Mavisi", 0xFF56B4E9.toInt()),
        ColorSwatch("Açık Yeşil", 0xFF66C95E.toInt()),
        ColorSwatch("Duman Gri", 0xFFA2ABB3.toInt()),
        ColorSwatch("Leylak", 0xFF8C8FA8.toInt())
    )

    val bodySwatches: List<ColorSwatch> = listOf(
        ColorSwatch("Açık Yeşil", 0xFF49B84A.toInt()),
        ColorSwatch("Koyu Yeşil", 0xFF237D3B.toInt()),
        ColorSwatch("Zeytin Yeşili", 0xFF5E712D.toInt()),
        ColorSwatch("Gri-Yeşil", 0xFF6E8B52.toInt()),
        ColorSwatch("Gök Mavisi", 0xFF3FA4E3.toInt()),
        ColorSwatch("Kobalt Mavi", 0xFF2366BD.toInt()),
        ColorSwatch("Mor (Violet)", 0xFF5547B8.toInt()),
        ColorSwatch("Leylak", 0xFF7B7F9E.toInt()),
        ColorSwatch("Turkuaz", 0xFF2EA8A6.toInt()),
        ColorSwatch("Deniz Yeşili", 0xFF2B9C7C.toInt()),
        ColorSwatch("Parlak Sarı", 0xFFF7DC4F.toInt()),
        ColorSwatch("Saf Beyaz", 0xFFF5F6F4.toInt()),
        ColorSwatch("Krem", 0xFFF4E8C6.toInt()),
        ColorSwatch("Gri", 0xFF89929B.toInt()),
        ColorSwatch("Antrasit", 0xFF474E57.toInt())
    )

    val wingSwatches: List<ColorSwatch> = listOf(
        ColorSwatch("Sarı Zemin", 0xFFF7DF65.toInt()),
        ColorSwatch("Beyaz Zemin", 0xFFF4F5F3.toInt()),
        ColorSwatch("Krem Zemin", 0xFFF5E9C8.toInt()),
        ColorSwatch("Gök Mavisi", 0xFF5FB8E8.toInt()),
        ColorSwatch("Kobalt Mavi", 0xFF3979C9.toInt()),
        ColorSwatch("Mor", 0xFF6B5EC4.toInt()),
        ColorSwatch("Açık Yeşil", 0xFF6BC963.toInt()),
        ColorSwatch("Zeytin", 0xFF748640.toInt()),
        ColorSwatch("Gümüş Gri", 0xFFAEB6BF.toInt()),
        ColorSwatch("Antrasit", 0xFF5A626C.toInt())
    )

    val tailSwatches: List<ColorSwatch> = listOf(
        ColorSwatch("Koyu Lacivert", 0xFF1D4473.toInt()),
        ColorSwatch("Kobalt Mavi", 0xFF2561B3.toInt()),
        ColorSwatch("Gök Mavisi", 0xFF4FA7DD.toInt()),
        ColorSwatch("Koyu Yeşil", 0xFF1F6636.toInt()),
        ColorSwatch("Zeytin", 0xFF4E5E24.toInt()),
        ColorSwatch("Antrasit", 0xFF323840.toInt()),
        ColorSwatch("Tarçın Kahve", 0xFF7D5338.toInt()),
        ColorSwatch("Parlak Sarı", 0xFFF4DA58.toInt()),
        ColorSwatch("Saf Beyaz", 0xFFF1F3F2.toInt()),
        ColorSwatch("Krem", 0xFFECE0BF.toInt())
    )

    val presets: List<BudgieMutationPreset> = listOf(
        // Green series
        BudgieMutationPreset(
            id = "light_green",
            name = "Klasik Açık Yeşil",
            subtitle = "Doğal Avustralya türü, sarı yüz",
            category = MutationCategory.GREEN,
            appearance = BudgieAppearance(
                presetId = "light_green",
                headColor = 0xFFF7DC4F.toInt(),
                upperBodyColor = 0xFF4BB84C.toInt(),
                lowerBodyColor = 0xFF3CA843.toInt(),
                wingColor = 0xFFF7E063.toInt(),
                tailColor = 0xFF1E4C78.toInt(),
                cheekColor = 0xFF4A59C9.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "dark_green",
            name = "Koyu Yeşil",
            subtitle = "Orman yeşili gövde, altın sarı yüz",
            category = MutationCategory.GREEN,
            appearance = BudgieAppearance(
                presetId = "dark_green",
                headColor = 0xFFF3CA3E.toInt(),
                upperBodyColor = 0xFF25803D.toInt(),
                lowerBodyColor = 0xFF1E6E33.toInt(),
                wingColor = 0xFFF0D055.toInt(),
                tailColor = 0xFF153859.toInt(),
                cheekColor = 0xFF444FB8.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "olive_green",
            name = "Zeytin Yeşili",
            subtitle = "Çift koyuluk faktörlü zeytin ton",
            category = MutationCategory.GREEN,
            appearance = BudgieAppearance(
                presetId = "olive_green",
                headColor = 0xFFEEC842.toInt(),
                upperBodyColor = 0xFF60732E.toInt(),
                lowerBodyColor = 0xFF526325.toInt(),
                wingColor = 0xFFEBD060.toInt(),
                tailColor = 0xFF2F3D1A.toInt(),
                cheekColor = 0xFF3E4CA3.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "grey_green",
            name = "Gri-Yeşil",
            subtitle = "Pastel dumanlı yeşil, gri yanak",
            category = MutationCategory.GREEN,
            appearance = BudgieAppearance(
                presetId = "grey_green",
                headColor = 0xFFF2D75B.toInt(),
                upperBodyColor = 0xFF6D8A52.toInt(),
                lowerBodyColor = 0xFF607C46.toInt(),
                wingColor = 0xFFEDDA74.toInt(),
                tailColor = 0xFF2B3036.toInt(),
                cheekColor = 0xFF838C96.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),

        // Blue series
        BudgieMutationPreset(
            id = "skyblue",
            name = "Gök Mavisi",
            subtitle = "Parlak gök mavisi, beyaz maske",
            category = MutationCategory.BLUE,
            appearance = BudgieAppearance(
                presetId = "skyblue",
                headColor = 0xFFF6F8F7.toInt(),
                upperBodyColor = 0xFF42A8E6.toInt(),
                lowerBodyColor = 0xFF3596D6.toInt(),
                wingColor = 0xFFF3F5F4.toInt(),
                tailColor = 0xFF1F4C82.toInt(),
                cheekColor = 0xFF4B5CD1.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "cobalt",
            name = "Kobalt Mavi",
            subtitle = "Derin zengin kobalt mavi gövde",
            category = MutationCategory.BLUE,
            appearance = BudgieAppearance(
                presetId = "cobalt",
                headColor = 0xFFF5F7F8.toInt(),
                upperBodyColor = 0xFF266AC2.toInt(),
                lowerBodyColor = 0xFF1E57A6.toInt(),
                wingColor = 0xFFF2F4F6.toInt(),
                tailColor = 0xFF16356B.toInt(),
                cheekColor = 0xFF4A53C7.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "violet",
            name = "Mor (Violet)",
            subtitle = "Canlı menekşe-mor parlak tüyler",
            category = MutationCategory.BLUE,
            appearance = BudgieAppearance(
                presetId = "violet",
                headColor = 0xFFF6F6FA.toInt(),
                upperBodyColor = 0xFF5D4EC4.toInt(),
                lowerBodyColor = 0xFF4C3EB0.toInt(),
                wingColor = 0xFFF3F2F8.toInt(),
                tailColor = 0xFF2B2469.toInt(),
                cheekColor = 0xFF5844CC.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "mauve",
            name = "Leylak (Mauve)",
            subtitle = "Dumanlı eflatun-gri zarif ton",
            category = MutationCategory.BLUE,
            appearance = BudgieAppearance(
                presetId = "mauve",
                headColor = 0xFFF4F4F7.toInt(),
                upperBodyColor = 0xFF7D81A3.toInt(),
                lowerBodyColor = 0xFF6B6F91.toInt(),
                wingColor = 0xFFEEEFF4.toInt(),
                tailColor = 0xFF3C3F59.toInt(),
                cheekColor = 0xFF595D9E.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.FEMALE_TAN,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "anthracite",
            name = "Gri / Antrasit",
            subtitle = "Nadir dumanlı gri, gümüş yanak",
            category = MutationCategory.BLUE,
            appearance = BudgieAppearance(
                presetId = "anthracite",
                headColor = 0xFFF0F2F4.toInt(),
                upperBodyColor = 0xFF575F69.toInt(),
                lowerBodyColor = 0xFF484F58.toInt(),
                wingColor = 0xFFD9DEE4.toInt(),
                tailColor = 0xFF252A30.toInt(),
                cheekColor = 0xFF8C949E.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),

        // Rainbow & Yellowface
        BudgieMutationPreset(
            id = "rainbow",
            name = "Gökkuşağı (Rainbow)",
            subtitle = "Altın yüz, turkuaz-mor opalin, açık kanat",
            category = MutationCategory.RAINBOW,
            appearance = BudgieAppearance(
                presetId = "rainbow",
                headColor = 0xFFF5C936.toInt(),
                upperBodyColor = 0xFF35B2B8.toInt(),
                lowerBodyColor = 0xFF5A52C4.toInt(),
                wingColor = 0xFFF5ECD2.toInt(),
                tailColor = 0xFF3E68B8.toInt(),
                cheekColor = 0xFF5A4EC7.toInt(),
                wingPattern = WingPattern.CLEARWING,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.SUBTLE
            )
        ),
        BudgieMutationPreset(
            id = "yellowface_blue",
            name = "Sarı Yüzlü Mavi",
            subtitle = "Limon sarısı yüz, gök mavisi gövde",
            category = MutationCategory.RAINBOW,
            appearance = BudgieAppearance(
                presetId = "yellowface_blue",
                headColor = 0xFFF7EA7E.toInt(),
                upperBodyColor = 0xFF3DA7C4.toInt(),
                lowerBodyColor = 0xFF3491CF.toInt(),
                wingColor = 0xFFF6F1C8.toInt(),
                tailColor = 0xFF215285.toInt(),
                cheekColor = 0xFF4A5BC9.toInt(),
                wingPattern = WingPattern.NORMAL,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "goldenface_turquoise",
            name = "Altın Yüzlü Turkuaz",
            subtitle = "Koyu altın yüz, deniz yeşili-kobalt geçiş",
            category = MutationCategory.RAINBOW,
            appearance = BudgieAppearance(
                presetId = "goldenface_turquoise",
                headColor = 0xFFF2BE2B.toInt(),
                upperBodyColor = 0xFF2AA188.toInt(),
                lowerBodyColor = 0xFF257BB8.toInt(),
                wingColor = 0xFFF2DC85.toInt(),
                tailColor = 0xFF1C4E78.toInt(),
                cheekColor = 0xFF4A54C4.toInt(),
                wingPattern = WingPattern.OPALINE,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),

        // Pattern varieties
        BudgieMutationPreset(
            id = "opaline_skyblue",
            name = "Opalin Gök Mavi",
            subtitle = "Berrak baş, mavi parlak kanatlar",
            category = MutationCategory.PATTERN,
            appearance = BudgieAppearance(
                presetId = "opaline_skyblue",
                headColor = 0xFFF8F9FA.toInt(),
                upperBodyColor = 0xFF4EB2EB.toInt(),
                lowerBodyColor = 0xFF3CA0DB.toInt(),
                wingColor = 0xFF72C5F2.toInt(),
                tailColor = 0xFF2B6EB0.toInt(),
                cheekColor = 0xFF4D60D4.toInt(),
                wingPattern = WingPattern.OPALINE,
                cereType = CereType.FEMALE_TAN,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "opaline_green",
            name = "Opalin Yeşil",
            subtitle = "Sarı berrak baş, yeşil süslü kanat",
            category = MutationCategory.PATTERN,
            appearance = BudgieAppearance(
                presetId = "opaline_green",
                headColor = 0xFFF8E052.toInt(),
                upperBodyColor = 0xFF56C254.toInt(),
                lowerBodyColor = 0xFF44B348.toInt(),
                wingColor = 0xFF7ED671.toInt(),
                tailColor = 0xFF26663B.toInt(),
                cheekColor = 0xFF4959C9.toInt(),
                wingPattern = WingPattern.OPALINE,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "spangle_green",
            name = "Spangle (Pullu) Yeşil",
            subtitle = "İnce siyah kenarlı sarı pullu kanat",
            category = MutationCategory.PATTERN,
            appearance = BudgieAppearance(
                presetId = "spangle_green",
                headColor = 0xFFF9E25A.toInt(),
                upperBodyColor = 0xFF4EC251.toInt(),
                lowerBodyColor = 0xFF3FB346.toInt(),
                wingColor = 0xFFF8E77A.toInt(),
                tailColor = 0xFF2E6B42.toInt(),
                cheekColor = 0xFF5060CC.toInt(),
                wingPattern = WingPattern.SPANGLE,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.SUBTLE
            )
        ),
        BudgieMutationPreset(
            id = "spangle_blue",
            name = "Spangle (Pullu) Mavi",
            subtitle = "Gümüş-beyaz pullu zarif kanatlar",
            category = MutationCategory.PATTERN,
            appearance = BudgieAppearance(
                presetId = "spangle_blue",
                headColor = 0xFFF7F9FA.toInt(),
                upperBodyColor = 0xFF49ACE8.toInt(),
                lowerBodyColor = 0xFF3794D4.toInt(),
                wingColor = 0xFFF2F5F7.toInt(),
                tailColor = 0xFF3B76B8.toInt(),
                cheekColor = 0xFF5565D4.toInt(),
                wingPattern = WingPattern.SPANGLE,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.SUBTLE
            )
        ),
        BudgieMutationPreset(
            id = "cinnamon_green",
            name = "Tarçın Kanat",
            subtitle = "Sıcak kahve desenli pastel yeşil",
            category = MutationCategory.PATTERN,
            appearance = BudgieAppearance(
                presetId = "cinnamon_green",
                headColor = 0xFFF5DF6E.toInt(),
                upperBodyColor = 0xFF6EC264.toInt(),
                lowerBodyColor = 0xFF5DB358.toInt(),
                wingColor = 0xFFF2E294.toInt(),
                tailColor = 0xFF7D5338.toInt(),
                cheekColor = 0xFF6B73B8.toInt(),
                wingPattern = WingPattern.CINNAMON,
                cereType = CereType.FEMALE_TAN,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.CLASSIC
            )
        ),
        BudgieMutationPreset(
            id = "greywing_blue",
            name = "Gri Kanat",
            subtitle = "Dumanlı yumuşak gri kanat, pastel mavi",
            category = MutationCategory.PATTERN,
            appearance = BudgieAppearance(
                presetId = "greywing_blue",
                headColor = 0xFFF5F7F8.toInt(),
                upperBodyColor = 0xFF6ABAE6.toInt(),
                lowerBodyColor = 0xFF58ABD9.toInt(),
                wingColor = 0xFFDCE2E8.toInt(),
                tailColor = 0xFF6E7A8A.toInt(),
                cheekColor = 0xFF7B85BA.toInt(),
                wingPattern = WingPattern.GREYWING,
                cereType = CereType.MALE_BLUE,
                eyeType = EyeType.NATURAL_IRIS,
                throatSpots = ThroatSpotStyle.SUBTLE
            )
        ),
        BudgieMutationPreset(
            id = "pied_blue",
            name = "Parçalı / Alaca Mavi",
            subtitle = "Üstü beyaz-mavi, altı bembeyaz kuşaklı",
            category = MutationCategory.PATTERN,
            appearance = BudgieAppearance(
                presetId = "pied_blue",
                headColor = 0xFFF7F8F7.toInt(),
                upperBodyColor = 0xFF3C9CE0.toInt(),
                lowerBodyColor = 0xFFF4F6F5.toInt(),
                wingColor = 0xFFF2F5F7.toInt(),
                tailColor = 0xFFF1F3F2.toInt(),
                cheekColor = 0xFF566AD6.toInt(),
                wingPattern = WingPattern.PIED,
                cereType = CereType.YOUNG_PINK,
                eyeType = EyeType.BABY_BLACK,
                throatSpots = ThroatSpotStyle.SUBTLE
            )
        ),

        // Ino / Solid
        BudgieMutationPreset(
            id = "lutino",
            name = "Lutino",
            subtitle = "Tamamen güneş sarısı, kırmızı göz",
            category = MutationCategory.INO,
            appearance = BudgieAppearance(
                presetId = "lutino",
                headColor = 0xFFFCE24B.toInt(),
                upperBodyColor = 0xFFF9DB3C.toInt(),
                lowerBodyColor = 0xFFF6D22D.toInt(),
                wingColor = 0xFFFDF08A.toInt(),
                tailColor = 0xFFFAF0A2.toInt(),
                cheekColor = 0xFFF8F2D6.toInt(),
                wingPattern = WingPattern.CLEARWING,
                cereType = CereType.YOUNG_PINK,
                eyeType = EyeType.RUBY_RED,
                throatSpots = ThroatSpotStyle.NONE
            )
        ),
        BudgieMutationPreset(
            id = "albino",
            name = "Albino",
            subtitle = "Saf kar beyazı tüyler, yakut göz",
            category = MutationCategory.INO,
            appearance = BudgieAppearance(
                presetId = "albino",
                headColor = 0xFFF8F9F8.toInt(),
                upperBodyColor = 0xFFF4F6F5.toInt(),
                lowerBodyColor = 0xFFEEF1F0.toInt(),
                wingColor = 0xFFFAFBFA.toInt(),
                tailColor = 0xFFF2F4F3.toInt(),
                cheekColor = 0xFFE8ECEB.toInt(),
                wingPattern = WingPattern.CLEARWING,
                cereType = CereType.YOUNG_PINK,
                eyeType = EyeType.RUBY_RED,
                throatSpots = ThroatSpotStyle.NONE
            )
        ),
        BudgieMutationPreset(
            id = "creamino",
            name = "Kremio (Creamino)",
            subtitle = "Yumuşak vanilya krem, kırmızı göz",
            category = MutationCategory.INO,
            appearance = BudgieAppearance(
                presetId = "creamino",
                headColor = 0xFFF7EAB8.toInt(),
                upperBodyColor = 0xFFF5E6B8.toInt(),
                lowerBodyColor = 0xFFF2E0AB.toInt(),
                wingColor = 0xFFFAF2D4.toInt(),
                tailColor = 0xFFF5E9C2.toInt(),
                cheekColor = 0xFFF4EED9.toInt(),
                wingPattern = WingPattern.CLEARWING,
                cereType = CereType.YOUNG_PINK,
                eyeType = EyeType.RUBY_RED,
                throatSpots = ThroatSpotStyle.NONE
            )
        )
    )

    fun presetById(id: String): BudgieMutationPreset? = presets.firstOrNull { it.id == id }

    /**
     * Generates a harmonious random realistic budgerigar combination (either a real preset
     * with minor natural variation or an authentic multi-zone combination).
     */
    fun randomRealistic(rng: Random = Random.Default): BudgieAppearance {
        if (rng.nextFloat() < 0.45f) {
            val base = presets.random(rng).appearance
            return base.copy(
                presetId = "custom",
                cereType = if (base.eyeType == EyeType.RUBY_RED) CereType.YOUNG_PINK else CereType.entries.random(rng)
            )
        }
        val head = headSwatches.random(rng).argb
        val upper = bodySwatches.random(rng).argb
        val lower = if (rng.nextFloat() < 0.55f) upper else bodySwatches.random(rng).argb
        val wing = wingSwatches.random(rng).argb
        val tail = tailSwatches.random(rng).argb
        val pattern = WingPattern.entries.random(rng)
        val cheek = listOf(0xFF4A59C9, 0xFF5647C4, 0xFF4D6BD4, 0xFF8A929C, 0xFFEAECEB).random(rng).toInt()
        return BudgieAppearance(
            presetId = "custom",
            headColor = head,
            upperBodyColor = upper,
            lowerBodyColor = lower,
            wingColor = wing,
            tailColor = tail,
            cheekColor = cheek,
            wingPattern = pattern,
            cereType = CereType.entries.random(rng),
            eyeType = if (pattern == WingPattern.CLEARWING && rng.nextFloat() < 0.25f) EyeType.RUBY_RED else EyeType.NATURAL_IRIS,
            throatSpots = if (pattern == WingPattern.CLEARWING) ThroatSpotStyle.NONE else ThroatSpotStyle.CLASSIC
        )
    }
}
