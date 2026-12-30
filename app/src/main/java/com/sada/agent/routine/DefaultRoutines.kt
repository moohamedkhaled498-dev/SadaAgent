package com.sada.agent.routine

object DefaultRoutines {
    fun all(): List<Routine> = listOf(
        Routine(
            id = "sleep_mode",
            name = "وضع النوم",
            iconEmoji = "🌙",
            description = "خفض السطوع، عدم الإزعاج، خفض الصوت، إغلاق الكشاف، ورسالة تصبح على خير.",
            triggerPhrases = listOf("وضع النوم", "هنام", "عايز انام", "تصبح على خير", "sleep mode"),
            steps = listOf(
                RoutineStep(RoutineStepType.SET_FLASHLIGHT, "off"),
                RoutineStep(RoutineStepType.SET_BRIGHTNESS, "8"),
                RoutineStep(RoutineStepType.SET_VOLUME, "10"),
                RoutineStep(RoutineStepType.SET_DND, "on"),
                RoutineStep(RoutineStepType.SPEAK, "تم تفعيل وضع النوم. تصبح على خير")
            ),
            isBuiltIn = true
        ),
        Routine(
            id = "driving_mode",
            name = "وضع السواقة",
            iconEmoji = "🚗",
            description = "رفع الصوت، سطوع مناسب للطريق، إيقاف عدم الإزعاج، وفتح خرائط Google.",
            triggerPhrases = listOf("وضع السواقة", "وضع القيادة", "هسوق", "رايح مشوار", "driving mode"),
            steps = listOf(
                RoutineStep(RoutineStepType.SET_DND, "off"),
                RoutineStep(RoutineStepType.SET_VOLUME, "85"),
                RoutineStep(RoutineStepType.SET_BRIGHTNESS, "80"),
                RoutineStep(RoutineStepType.OPEN_APP, "خرائط"),
                RoutineStep(RoutineStepType.SPEAK, "تم تفعيل وضع السواقة. توصل بالسلامة")
            ),
            isBuiltIn = true
        ),
        Routine(
            id = "work_focus",
            name = "وضع الشغل والتركيز",
            iconEmoji = "💼",
            description = "تفعيل عدم الإزعاج، ضبط السطوع 65%، وضبط مؤقت تركيز 25 دقيقة.",
            triggerPhrases = listOf("وضع الشغل", "وضع التركيز", "بومودورو", "هشتغل", "focus mode"),
            steps = listOf(
                RoutineStep(RoutineStepType.SET_DND, "on"),
                RoutineStep(RoutineStepType.SET_BRIGHTNESS, "65"),
                RoutineStep(RoutineStepType.SET_VOLUME, "20"),
                RoutineStep(RoutineStepType.SET_TIMER, "25"),
                RoutineStep(RoutineStepType.SPEAK, "تم تفعيل وضع التركيز لمدة 25 دقيقة. بالتوفيق")
            ),
            isBuiltIn = true
        ),
        Routine(
            id = "good_morning",
            name = "صباح الخير",
            iconEmoji = "☀️",
            description = "إيقاف عدم الإزعاج، رفع السطوع والصوت، وقراءة حالة البطارية والوقت.",
            triggerPhrases = listOf("صباح الخير", "صحيت", "وضع الصباح", "good morning"),
            steps = listOf(
                RoutineStep(RoutineStepType.SET_DND, "off"),
                RoutineStep(RoutineStepType.SET_BRIGHTNESS, "70"),
                RoutineStep(RoutineStepType.SET_VOLUME, "60"),
                RoutineStep(RoutineStepType.CUSTOM_COMMAND, "الساعة كام"),
                RoutineStep(RoutineStepType.CUSTOM_COMMAND, "البطارية كام"),
                RoutineStep(RoutineStepType.SPEAK, "صباح الفل! يومك جميل")
            ),
            isBuiltIn = true
        ),
        Routine(
            id = "battery_saver",
            name = "توفير البطارية",
            iconEmoji = "🔋",
            description = "تقليل السطوع، إغلاق الكشاف، وفتح إعدادات البطارية.",
            triggerPhrases = listOf("توفير البطارية", "وضع التوفير", "وفر بطارية", "battery saver"),
            steps = listOf(
                RoutineStep(RoutineStepType.SET_FLASHLIGHT, "off"),
                RoutineStep(RoutineStepType.SET_BRIGHTNESS, "25"),
                RoutineStep(RoutineStepType.SET_VOLUME, "30"),
                RoutineStep(RoutineStepType.OPEN_PANEL, "battery"),
                RoutineStep(RoutineStepType.SPEAK, "تم خفض السطوع والكشاف لتوفير البطارية")
            ),
            isBuiltIn = true
        )
    )
}
