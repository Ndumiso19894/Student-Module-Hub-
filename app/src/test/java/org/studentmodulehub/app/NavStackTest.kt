package org.studentmodulehub.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the navigation contract from the 2.0 brief:
 * Home -> Modules -> Folder -> Viewer, and Back unwinds in reverse order.
 */
class NavStackTest {

    private fun home() = Screen(Routes.HOME, label = "Home")

    private fun fullTrail(): List<DriveModuleFolder> = listOf(
        DriveModuleFolder("mod-1", "FOR3701"),
        DriveModuleFolder("sub-1", "Study Guides")
    )

    @Test
    fun `back unwinds the study flow in reverse order`() {
        val nav = NavStack(home())
        val trail = fullTrail()
        nav.push(Screen(Routes.MODULES, label = "Modules"))
        nav.push(Screen(Routes.FOLDER, arg = "mod-1", label = "FOR3701", trail = trail.take(1)))
        nav.push(Screen(Routes.FOLDER, arg = "sub-1", label = "Study Guides", trail = trail))
        nav.push(
            Screen(
                Routes.VIEWER,
                arg = "file-9",
                label = "Study guide.pdf",
                trail = trail,
                viewer = DriveFolderPdf("file-9", "Study guide.pdf", "1024", "")
            )
        )
        assertEquals(Routes.VIEWER, nav.current.route)

        assertEquals(Routes.FOLDER, nav.pop()?.route)
        assertEquals("sub-1", nav.current.arg)
        assertEquals(Routes.FOLDER, nav.pop()?.route)
        assertEquals("mod-1", nav.current.arg)
        assertEquals(Routes.MODULES, nav.pop()?.route)
        assertEquals(Routes.HOME, nav.pop()?.route)
        assertTrue(nav.isAtRoot)
    }

    @Test
    fun `root cannot be popped away`() {
        val nav = NavStack(home())
        assertNull(nav.pop())
        assertEquals(Routes.HOME, nav.current.route)
        assertFalse(nav.canGoBack())
    }

    @Test
    fun `opening the same destination twice does not stack duplicates`() {
        val nav = NavStack(home())
        val folder = Screen(Routes.FOLDER, arg = "mod-1", label = "FOR3701")
        nav.push(Screen(Routes.MODULES))
        nav.push(folder)
        nav.push(folder.copy())
        assertEquals(3, nav.depth)
        assertEquals(Routes.FOLDER, nav.current.route)
    }

    @Test
    fun `viewer carries the document so back restores the parent list`() {
        val nav = NavStack(home())
        nav.push(Screen(Routes.FOLDER, arg = "mod-1", label = "FOR3701"))
        val pdf = DriveFolderPdf("file-9", "Guide.pdf", "2048", "")
        nav.push(Screen(Routes.VIEWER, arg = pdf.id, label = pdf.name, viewer = pdf))
        nav.pop()
        assertEquals(Routes.FOLDER, nav.current.route)
        assertEquals("mod-1", nav.current.arg)
    }

    @Test
    fun `tab switching replaces the tab entry instead of growing the stack`() {
        val nav = NavStack(home())
        nav.switchTab(Screen(Routes.MODULES))
        nav.push(Screen(Routes.FOLDER, arg = "mod-1"))
        nav.switchTab(Screen(Routes.DOWNLOADS))
        assertEquals(2, nav.depth)
        assertEquals(Routes.DOWNLOADS, nav.current.route)
        nav.switchTab(Screen(Routes.MODULES))
        assertEquals(2, nav.depth)
        assertEquals(Routes.MODULES, nav.current.route)
    }

    @Test
    fun `reset clears the stack for sign out`() {
        val nav = NavStack(home())
        nav.push(Screen(Routes.PROFILE))
        nav.push(Screen(Routes.SETTINGS))
        nav.reset(Screen(Routes.WELCOME))
        assertEquals(1, nav.depth)
        assertEquals(Routes.WELCOME, nav.current.route)
    }

    @Test
    fun `bottom bar and immersive rules match the design`() {
        assertTrue(showsBottomBar(Routes.HOME))
        assertTrue(showsBottomBar(Routes.MODULES))
        assertTrue(showsBottomBar(Routes.FAVORITES))
        assertTrue(showsBottomBar(Routes.DOWNLOADS))
        assertTrue(showsBottomBar(Routes.PROFILE))
        assertTrue(showsBottomBar(Routes.SERVICES))
        assertTrue(showsBottomBar(Routes.CONTACT))
        assertTrue(showsBottomBar(Routes.STUDENT_GUIDE))
        assertFalse(showsBottomBar(Routes.VIEWER))
        assertFalse(showsBottomBar(Routes.LOGIN))
        assertFalse(showsBottomBar(Routes.LOGIN))
        assertTrue(isImmersive(Routes.VIEWER))
        assertFalse(isImmersive(Routes.HOME))
    }

    @Test
    fun `tab lookup maps folder browsing onto the modules tab`() {
        assertEquals(HubTab.Modules, HubTab.of(Routes.FOLDER))
        assertEquals(HubTab.Home, HubTab.of(Routes.HOME))
        assertEquals(HubTab.Favorites, HubTab.of(Routes.FAVORITES))
        assertEquals(HubTab.Downloads, HubTab.of(Routes.DOWNLOADS))
        assertEquals(HubTab.Profile, HubTab.of(Routes.PROFILE))
        assertEquals(HubTab.Modules, HubTab.of(Routes.FOLDER))
        assertEquals(HubTab.Home, HubTab.of(Routes.STUDENT_GUIDE))
        assertNull(HubTab.of(Routes.VIEWER))
    }

    @Test
    fun `screen keys are stable and distinct per context`() {
        val a = Screen(Routes.FOLDER, "mod-1", trail = fullTrail().take(1))
        val b = Screen(Routes.FOLDER, "mod-1", trail = fullTrail())
        assertFalse(a.key == b.key)
        assertEquals(a.key, Screen(Routes.FOLDER, "mod-1", trail = fullTrail().take(1)).key)
    }
}
