package com.example.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String, val label: String, val shortBadge: String) {
    ENGLISH("en", "English", "EN"),
    NEPALI("ne", "नेपाली (Devanagari)", "ने"),
    ROMAN_NEPALI("ne_rom", "Roman Nepali", "NE-R");

    companion object {
        fun fromCode(code: String?): AppLanguage = when (code) {
            "ne" -> NEPALI
            "ne_rom" -> ROMAN_NEPALI
            else -> ENGLISH
        }
    }
}

data class AppStrings(
    val languageCode: String,
    // Navigation tabs
    val navHome: String,
    val navSteps: String,
    val navHub: String,
    val navFoodAi: String,
    val navPlanner: String,
    val navProgress: String,
    val navProfile: String,
    val navSettings: String,
    // Step & Health Connect
    val stepTrackerTitle: String,
    val stepTrackerSubtitleLive: String,
    val stepTrackerSubtitleIdle: String,
    val healthConnectTitle: String,
    val healthConnectSyncBtn: String,
    val healthConnectConnectBtn: String,
    val shareStepsCardBtn: String,
    // Food Scanner & Budget
    val foodVisionTitle: String,
    val plateScanTab: String,
    val barcodeScanTab: String,
    val mealHistoryTitle: String,
    val dailyCalorieBudgetTitle: String,
    val editGoalsLabel: String,
    // Hub & Social Challenges
    val hubTitle: String,
    val hubSubtitle: String,
    val challengesTitle: String,
    val createChallengeBtn: String,
    val joinCodeBtn: String,
    val shareMilestoneBtn: String,
    // Progress & Wellness Analytics
    val progressMasteryOverline: String,
    val progressTitle: String,
    val wellnessAnalyticsTitle: String,
    // Settings
    val settingsOverline: String,
    val settingsTitle: String,
    val languageSectionTitle: String,
    val languageSubtitle: String,
    val morningBriefingTitle: String,
    val morningBriefingSubtitle: String,
    val testBriefingBtn: String,
    val playUpdatesTitle: String,
    val checkUpdatesBtn: String
)

fun appStringsFor(languageCode: String?): AppStrings = when (AppLanguage.fromCode(languageCode)) {
    AppLanguage.NEPALI -> AppStrings(
        languageCode = "ne",
        navHome = "होम",
        navSteps = "पाइला",
        navHub = "हब",
        navFoodAi = "फुड AI",
        navPlanner = "योजना",
        navProgress = "प्रगति",
        navProfile = "प्रोफाइल",
        navSettings = "सेटिङ",
        stepTrackerTitle = "स्टेप ट्र्याकर",
        stepTrackerSubtitleLive = "२४/७ ब्याकग्राउन्ड ट्र्याकिङ सक्रिय छ",
        stepTrackerSubtitleIdle = "दैनिक गतिविधि र पेडोमिटर विवरण",
        healthConnectTitle = "Health Connect र स्मार्टवाच",
        healthConnectSyncBtn = "वाच डेटा सिंक",
        healthConnectConnectBtn = "जडान गर्नुहोस्",
        shareStepsCardBtn = "कार्ड सेयर",
        foodVisionTitle = "NEXORA फुड भिजन",
        plateScanTab = "प्लेट AI",
        barcodeScanTab = "बारकोड",
        mealHistoryTitle = "खाना इतिहास",
        dailyCalorieBudgetTitle = "दैनिक क्यालोरी र म्याक्रो बजेट",
        editGoalsLabel = "लक्ष्य सम्पादन",
        hubTitle = "एडभान्स्ड हब",
        hubSubtitle = "भ्वाइस AI, पानी, निद्रा, च्यालेन्ज र रिपोर्ट",
        challengesTitle = "सामाजिक च्यालेन्ज र लिडरबोर्ड",
        createChallengeBtn = "च्यालेन्ज बनाउनुहोस्",
        joinCodeBtn = "कोडबाट जोइन",
        shareMilestoneBtn = "माइलस्टोन कार्ड सेयर",
        progressMasteryOverline = "प्रगति र विश्लेषण",
        progressTitle = "स्तर र वेलनेस एनालिटिक्स",
        wellnessAnalyticsTitle = "निद्रा, मुड र बानी विश्लेषण",
        settingsOverline = "प्रणाली र प्राथमिकता",
        settingsTitle = "सेटिङहरू",
        languageSectionTitle = "भाषा र RICKY प्राथमिकता",
        languageSubtitle = "एप र RICKY AI को भाषा छान्नुहोस्",
        morningBriefingTitle = "RICKY बिहानी ब्रिफिङ",
        morningBriefingSubtitle = "उठ्ने समयमा काम, निद्रा र लक्ष्यको स्मार्ट सारांश",
        testBriefingBtn = "ब्रिफिङ परीक्षण",
        playUpdatesTitle = "Google Play अपडेट र समीक्षा",
        checkUpdatesBtn = "अपडेट जाँच"
    )

    AppLanguage.ROMAN_NEPALI -> AppStrings(
        languageCode = "ne_rom",
        navHome = "Home",
        navSteps = "Steps",
        navHub = "Hub",
        navFoodAi = "Food AI",
        navPlanner = "Planner",
        navProgress = "Progress",
        navProfile = "Profile",
        navSettings = "Settings",
        stepTrackerTitle = "Step Tracker",
        stepTrackerSubtitleLive = "24/7 Background Tracking Chalu Chha",
        stepTrackerSubtitleIdle = "Dainik hidaai ra pedometer telemetry",
        healthConnectTitle = "Health Connect ra Smartwatch",
        healthConnectSyncBtn = "Watch Sync",
        healthConnectConnectBtn = "Connect Garnuhos",
        shareStepsCardBtn = "Card Share",
        foodVisionTitle = "NEXORA Food Vision",
        plateScanTab = "Plate AI",
        barcodeScanTab = "Barcode",
        mealHistoryTitle = "Meal History",
        dailyCalorieBudgetTitle = "Dainik Calorie & Macro Budget",
        editGoalsLabel = "Target Milaaunu",
        hubTitle = "Advanced Hub",
        hubSubtitle = "Voice AI, Pani, Nindra, Challenge ra Reports",
        challengesTitle = "Sathi Challenge & Leaderboard",
        createChallengeBtn = "Naya Challenge",
        joinCodeBtn = "Code Join",
        shareMilestoneBtn = "Share Card",
        progressMasteryOverline = "PRAGATI RA ANALYTICS",
        progressTitle = "Level ra Wellness Insights",
        wellnessAnalyticsTitle = "Nindra, Mood ra Habit Analysis",
        settingsOverline = "SYSTEM RA PREFERENCES",
        settingsTitle = "Settings",
        languageSectionTitle = "Bhasha (Language) ra RICKY",
        languageSubtitle = "App ra RICKY AI ko bhasha chhanuhos",
        morningBriefingTitle = "RICKY Bihani Briefing",
        morningBriefingSubtitle = "Uthne bela pending kaam ra motivation summary",
        testBriefingBtn = "Test Preview",
        playUpdatesTitle = "Google Play Updates & Review",
        checkUpdatesBtn = "Check Update"
    )

    AppLanguage.ENGLISH -> AppStrings(
        languageCode = "en",
        navHome = "Home",
        navSteps = "Steps",
        navHub = "Hub",
        navFoodAi = "Food AI",
        navPlanner = "Planner",
        navProgress = "Progress",
        navProfile = "Profile",
        navSettings = "Settings",
        stepTrackerTitle = "Step Tracker",
        stepTrackerSubtitleLive = "24/7 Live Background Tracking Active",
        stepTrackerSubtitleIdle = "Daily activity and pedometer telemetry",
        healthConnectTitle = "Health Connect & Smartwatch",
        healthConnectSyncBtn = "Sync Watch",
        healthConnectConnectBtn = "Connect",
        shareStepsCardBtn = "Share Card",
        foodVisionTitle = "NEXORA Food Vision",
        plateScanTab = "Plate AI",
        barcodeScanTab = "Barcode",
        mealHistoryTitle = "Meal History",
        dailyCalorieBudgetTitle = "Daily Calorie & Macro Budget",
        editGoalsLabel = "Edit Targets",
        hubTitle = "Advanced Hub",
        hubSubtitle = "Voice AI, Hydration, Sleep, Challenges & Reports",
        challengesTitle = "Accountability Challenges & Leaderboard",
        createChallengeBtn = "Create Challenge",
        joinCodeBtn = "Join by Code",
        shareMilestoneBtn = "Share Milestone Card",
        progressMasteryOverline = "PROGRESS & MASTERY",
        progressTitle = "Level & Wellness Analytics",
        wellnessAnalyticsTitle = "Mood, Sleep & Habit Analytics",
        settingsOverline = "SYSTEM & PREFERENCES",
        settingsTitle = "Settings",
        languageSectionTitle = "Language & RICKY Copilot",
        languageSubtitle = "Switch app UI & RICKY AI coaching language",
        morningBriefingTitle = "RICKY Morning Briefing",
        morningBriefingSubtitle = "Smart wake-up summary of pending tasks, sleep & goals",
        testBriefingBtn = "Preview Now",
        playUpdatesTitle = "Google Play Updates & Review",
        checkUpdatesBtn = "Check Update"
    )
}

val LocalAppStrings = staticCompositionLocalOf { appStringsFor("en") }
