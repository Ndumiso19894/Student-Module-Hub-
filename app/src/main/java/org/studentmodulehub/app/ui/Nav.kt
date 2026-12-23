package org.studentmodulehub.app

/**
 * Navigation core. Deliberately free of Android and Compose imports so the
 * back-stack rules can be unit tested on the JVM.
 *
 * Every destination carries the context it needs to be restored: the Drive
 * folder trail, the open document and the module id. That is what lets Back
 * return the student to the exact place they left, with the list state intact.
 */

/** All route identifiers used by the 2.0 navigation graph. */
object Routes {
    const val ONBOARDING = "onboarding"
    const val WELCOME = "welcome"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT = "forgot"
    const val RESET = "reset"
    const val HOME = "home"
    const val MODULES = "modules"
    const val FOLDER = "moduleFolder"
    const val VIEWER = "viewer"
    const val DOWNLOADS = "downloads"
    const val FAVORITES = "favorites"
    const val SERVICES = "services"
    const val CONTACT = "contact"
    const val REQUEST = "moduleRequest"
    const val REVIEWS = "reviews"
    const val YOUTUBE = "youtube"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val ADMIN = "admin"
    const val COLLEGES = "colleges"
    const val QUALIFICATIONS = "qualifications"
    const val MODULE_LIST = "moduleList"
    const val MODULE_RECORD = "moduleRecord"
    const val SEARCH = "search"
    const val STUDENT_GUIDE = "studentGuide"
    const val STUDY_PLANNER = "studyPlanner"
    const val PRIVACY = "privacyPolicy"
    const val TERMS = "termsOfService"
    const val FOUNDER = "founderProfile"
}

/** Four destinations around the centrally positioned Search action. */
enum class HubTab(val route: String, val label: String) {
    Home(Routes.HOME, "Home"),
    Modules(Routes.MODULES, "Modules"),
    Downloads(Routes.DOWNLOADS, "Downloads"),
    Profile(Routes.PROFILE, "Profile");

    companion object {
        fun of(route: String): HubTab? = when (route) {
            Routes.HOME -> Home
            Routes.MODULES, Routes.FOLDER, Routes.COLLEGES, Routes.QUALIFICATIONS,
            Routes.MODULE_LIST, Routes.MODULE_RECORD -> Modules
            Routes.DOWNLOADS -> Downloads
            Routes.PROFILE -> Profile
            Routes.SERVICES, Routes.CONTACT, Routes.REQUEST, Routes.REVIEWS,
            Routes.YOUTUBE, Routes.SETTINGS, Routes.ADMIN, Routes.SEARCH,
            Routes.STUDENT_GUIDE, Routes.STUDY_PLANNER, Routes.PRIVACY, Routes.TERMS -> Home
            else -> null
        }
    }
}

/**
 * One entry on the navigation stack.
 *
 * @param route destination identifier
 * @param arg optional identifier (folder id, module record id, ...)
 * @param label human-readable title for the header
 * @param trail Drive folder ancestry, so a folder screen can be rebuilt on Back
 * @param viewer the document currently open, restored when returning from it
 */
data class Screen(
    val route: String,
    val arg: String? = null,
    val label: String = "",
    val trail: List<DriveModuleFolder> = emptyList(),
    val viewer: DriveFolderPdf? = null,
    val localPdfPath: String? = null
) {
    /** Stable key for remembering scroll position and form state per entry. */
    val key: String get() = route + "|" + (arg ?: "") + "|" + trail.joinToString(">") { it.id }
}

/**
 * Back-stack with the guarantees the brief asks for:
 * no duplicate destinations, no empty stack, predictable pop semantics.
 */
class NavStack(root: Screen) {
    private val entries = mutableListOf(root)

    init {
        require(root.route.isNotEmpty())
    }

    val depth: Int get() = entries.size
    val current: Screen get() = entries.last()
    val isAtRoot: Boolean get() = entries.size == 1

    fun snapshot(): List<Screen> = entries.toList()

    /** Push a destination. Repeating the current destination is a no-op. */
    fun push(screen: Screen): Boolean {
        if (screen.key == current.key) return false
        // Selecting a tab that is already the parent must not stack another copy.
        if (entries.size >= 2 && entries[entries.size - 2].key == screen.key) {
            entries.removeAt(entries.size - 1)
            return true
        }
        entries.add(screen)
        return true
    }

    /** Pop one destination. Returns the new current screen, or null at the root. */
    fun pop(): Screen? {
        if (entries.size <= 1) return null
        entries.removeAt(entries.size - 1)
        return entries.last()
    }

    /** Replace the whole stack with a new root (sign-out, onboarding finish). */
    fun reset(root: Screen) {
        entries.clear()
        entries.add(root)
    }

    /** Switch to a primary tab: keeps the app root and one tab entry. */
    fun switchTab(tab: Screen) {
        if (entries.size >= 2 && entries[1].key == tab.key) {
            while (entries.size > 2) entries.removeAt(entries.size - 1)
            return
        }
        val appRoot = entries.first()
        entries.clear()
        entries.add(appRoot)
        if (tab.key != appRoot.key) entries.add(tab)
    }

    /** True when Back would pop rather than leave the screen. */
    fun canGoBack(): Boolean = entries.size > 1
}

/** Which screens show the bottom navigation bar. */
fun showsBottomBar(route: String): Boolean = route !in setOf(
    Routes.ONBOARDING, Routes.WELCOME, Routes.LOGIN, Routes.REGISTER,
    Routes.FORGOT, Routes.RESET, Routes.VIEWER
)

/** Screens that are full-bleed and must not show the app bar or bottom bar. */
fun isImmersive(route: String): Boolean = route in setOf(Routes.VIEWER, Routes.ONBOARDING)
