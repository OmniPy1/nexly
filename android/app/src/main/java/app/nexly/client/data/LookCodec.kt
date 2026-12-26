package app.nexly.client.data

import org.json.JSONObject

/** Only UI preferences are portable. Never restore hardware facts or credentials. */
object LookCodec {
    fun encode(look: Look): String = JSONObject().apply {
        put("schema", 2)
        put("theme", look.theme)
        put("accent", look.accent)
        put("smoothness", look.smoothness)
        put("fps", look.fps)
        put("autoRefresh", look.autoRefresh)
        put("glass", look.glass)
        put("typeScale", look.typeScale)
        put("density", look.density)
        put("hideStories", look.hideStories)
        put("dataSaver", look.dataSaver)
        put("mediaFirst", look.mediaFirst)
        put("captions", look.captions)
        put("gestures", look.gestures)
        put("imageFormat", look.imageFormat)
        put("imageSize", look.imageSize)
        put("videoQuality", look.videoQuality)
        put("actionBar", look.actionBar)
        put("mediaGrid", look.mediaGrid)
        put("saveTarget", look.saveTarget)
        put("navLabels", look.navLabels)
        put("doubleTapLike", look.doubleTapLike)
        put("offlineCache", look.offlineCache)
        put("haptics", look.haptics)
        put("autoPlay", look.autoPlay)
        put("customBackground", look.customBackground)
        put("customSurface", look.customSurface)
        put("customAccent", look.customAccent)
        put("navHeight", look.navHeight)
        put("navWidth", look.navWidth)
        put("navLift", look.navLift)
        put("navRadius", look.navRadius)
        put("navGap", look.navGap)
        put("navIconSize", look.navIconSize)
        put("navOpacity", look.navOpacity)
        put("navBlur", look.navBlur)
        put("navIcons", look.navIcons)
        put("navPosition", look.navPosition)
        put("navShortcut", look.navShortcut)
        put("swipeRight", look.swipeRight)
        put("swipeLeft", look.swipeLeft)
        put("swipeThreshold", look.swipeThreshold)
        put("profileCover", look.profileCover)
        put("feedStyle", look.feedStyle)
        put("fontStyle", look.fontStyle)
        put("smartCollections", look.smartCollections)
        put("reduceMotion", look.reduceMotion)
        put("secureScreen", look.secureScreen)
        put("experimentalFocus", look.experimentalFocus)
        put("showNsfw", look.showNsfw)
        put("viewMode", look.viewMode)
        put("minScore", look.minScore)
        put("hideSeen", look.hideSeen)
        put("lazyScroll", look.lazyScroll)
        put("videoSpeed", look.videoSpeed.toDouble())
        put("blurSpoilers", look.blurSpoilers)
    }.toString()

    fun decode(raw: String, base: Look = Look()): Look {
        require(raw.length in 2..262144)
        val o = JSONObject(raw)
        require(!o.has("schema") || o.get("schema") == 2)
        require(o.has("theme"))
        fun flag(key: String, default: Boolean) =
            if (!o.has(key)) default else o.get(key) as? Boolean ?: error(key)
        fun number(key: String, default: Int, range: IntRange): Int {
            if (!o.has(key)) return default
            val n = o.get(key) as? Int ?: error(key)
            require(n in range)
            return n
        }
        fun color(key: String, default: String): String {
            val c = if (o.has(key)) o.get(key) as String else default
            require(c.matches(Regex("#[a-fA-F0-9]{6}")))
            return c
        }
        fun option(key: String, default: String, allowed: String): String {
            if (!o.has(key)) return default
            val value = o.get(key) as String
            require(value in allowed.split(' '))
            return value
        }
        val next = base.copy(
            theme = option("theme", base.theme, "amoled gray expressive pastel mint sunset ocean lavender midnight custom"),
            accent = option("accent", base.accent, "auto ice rose mint gold violet crimson ocean"),
            smoothness = option("smoothness", base.smoothness, "calm balanced fluid"),
            fps = number("fps", base.fps, 30..240),
            autoRefresh = flag("autoRefresh", if (o.has("fps")) false else base.autoRefresh),
            glass = flag("glass", base.glass),
            typeScale = option("typeScale", base.typeScale, "sm md lg"),
            density = option("density", base.density, "regular compact roomy"),
            hideStories = flag("hideStories", base.hideStories),
            dataSaver = flag("dataSaver", base.dataSaver),
            mediaFirst = flag("mediaFirst", base.mediaFirst),
            captions = flag("captions", base.captions),
            gestures = flag("gestures", base.gestures),
            imageFormat = option("imageFormat", base.imageFormat, "jpg png webp"),
            imageSize = option("imageSize", base.imageSize, "upscale original large medium small"),
            videoQuality = option("videoQuality", base.videoQuality, "best medium low"),
            actionBar = option("actionBar", base.actionBar, "full compact minimal"),
            mediaGrid = option("mediaGrid", base.mediaGrid, "grid carousel stack"),
            saveTarget = option("saveTarget", base.saveTarget, "x local both"),
            navLabels = flag("navLabels", base.navLabels),
            doubleTapLike = flag("doubleTapLike", base.doubleTapLike),
            offlineCache = flag("offlineCache", base.offlineCache),
            haptics = flag("haptics", base.haptics),
            autoPlay = option("autoPlay", base.autoPlay, "always wifi never"),
            customBackground = color("customBackground", base.customBackground),
            customSurface = color("customSurface", base.customSurface),
            customAccent = color("customAccent", base.customAccent),
            navHeight = number("navHeight", base.navHeight, 56..80),
            navWidth = number("navWidth", base.navWidth, 72..100),
            navLift = number("navLift", base.navLift, 0..64),
            navRadius = number("navRadius", base.navRadius, 14..40),
            navGap = number("navGap", base.navGap, 0..10),
            navIconSize = number("navIconSize", base.navIconSize, 18..30),
            navOpacity = number("navOpacity", base.navOpacity, 65..100),
            navBlur = number("navBlur", base.navBlur, 0..32),
            navIcons = option("navIcons", base.navIcons, "outline filled rounded"),
            navPosition = option("navPosition", base.navPosition, "center left right"),
            navShortcut = option("navShortcut", base.navShortcut, "messages saved trends labs"),
            swipeRight = option("swipeRight", base.swipeRight, "save hide reply like none"),
            swipeLeft = option("swipeLeft", base.swipeLeft, "save hide reply like none"),
            swipeThreshold = number("swipeThreshold", base.swipeThreshold, 48..144),
            profileCover = option("profileCover", base.profileCover, "artwork gradient"),
            feedStyle = option("feedStyle", base.feedStyle, "flat cards"),
            fontStyle = option("fontStyle", base.fontStyle, "sans serif mono"),
            smartCollections = flag("smartCollections", base.smartCollections),
            reduceMotion = flag("reduceMotion", base.reduceMotion),
            secureScreen = flag("secureScreen", base.secureScreen),
            experimentalFocus = flag("experimentalFocus", base.experimentalFocus),
            showNsfw = flag("showNsfw", base.showNsfw),
            viewMode = option("viewMode", base.viewMode, "cards compact poster grid"),
            minScore = o.optInt("minScore", base.minScore).coerceIn(0, 10000),
            hideSeen = flag("hideSeen", base.hideSeen),
            lazyScroll = flag("lazyScroll", base.lazyScroll),
            videoSpeed = o.optDouble("videoSpeed", base.videoSpeed.toDouble()).toFloat().coerceIn(0.5f, 3f),
            blurSpoilers = flag("blurSpoilers", base.blurSpoilers),
        )
        require(next.swipeLeft == "none" || next.swipeLeft != next.swipeRight)
        return next
    }
}
