package com.vdhsn.saff.launcher

/** A short how-to. */
data class Tip(val id: String, val title: String, val body: String)

/** Every tip, in the order the Tips screen lists them. */
val TIPS = listOf(
    Tip("swipe_up", "See all apps", "Swipe up on the home screen to open every app, then type to search."),
    Tip("search_bar", "Search from home", "Tap the search bar to find apps, device actions and the web. Long-press it to open Search settings."),
    Tip("wallpaper", "Change the wallpaper", "Long-press an empty spot on the home screen to pick a wallpaper."),
    Tip("reorder", "Rearrange things", "Press and hold a drawer, an app or a hot bar app, then drag it to a new place."),
    Tip("hot_bar", "Keep favorites close", "The hot bar holds up to $HOT_BAR_MAX apps. Long-press an app in a drawer and choose Add to hot bar. Unless the hot bar shows your most used apps, you can also tap +."),
    Tip("assistant", "Ask the assistant", "Open search and choose Assistant to make drawers, set timers, check your calendar and more, just by asking."),
    Tip("assistant_tips", "Ask how to do things", "Not sure how something works? Ask the assistant, such as \"How do I add an app to the hot bar?\""),
    Tip("swipe_down", "Swipe down for the assistant", "Swipe down on the home screen to open the assistant. You can turn this off in Search settings > Gestures, which only shows when the assistant is available."),
    Tip("drawer_quick_app", "Tap a drawer's name to open its app", "Tap a drawer's name to launch its quick app, which you set in the drawer's settings under Quick app. Tap a closed drawer anywhere to launch it too. Tap empty space in an open drawer to close it."),
    Tip("drawer_expand", "Open or close a drawer", "Swipe a drawer sideways to open or close it."),
    Tip("drawer_settings", "Drawer settings", "Long-press a drawer to open its settings, where you can rename it, change its layout or pick its quick app."),
)

/** The tips the first-run walkthrough pages through. */
val WALKTHROUGH_TIPS = listOf("swipe_up", "search_bar", "assistant", "reorder").mapNotNull { id -> TIPS.find { it.id == id } }

/** What the assistant tells a user who asks how to do something. */
fun describeTips(tips: List<Tip>) = tips.joinToString("\n") { "${it.title}: ${it.body}" }
