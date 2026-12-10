package com.martos.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class AppCategoriesTest {
    private fun a(pkg: String, label: String = pkg, cat: Int = -1) = AppEntry("$pkg/.Main", label, pkg, cat)

    @Test fun knownAppsGoToTheirGroup() {
        assertEquals(AppCategory.SOCIAL, AppCategories.of(a("com.whatsapp")))
        assertEquals(AppCategory.SOCIAL, AppCategories.of(a("com.zhiliaoapp.musically")))
        assertEquals(AppCategory.AI, AppCategories.of(a("com.openai.chatgpt")))
        assertEquals(AppCategory.AI, AppCategories.of(a("com.anthropic.claude")))
        assertEquals(AppCategory.ENTERTAINMENT, AppCategories.of(a("com.netflix.mediaclient")))
        assertEquals(AppCategory.GAMES, AppCategories.of(a("com.supercell.clashroyale")))
    }

    @Test fun androidCategoryIsUsedWhenNotKnown() {
        assertEquals(AppCategory.GAMES, AppCategories.of(a("com.x.y", cat = 0)))          // CATEGORY_GAME
        assertEquals(AppCategory.ENTERTAINMENT, AppCategories.of(a("com.x.y", cat = 2))) // CATEGORY_VIDEO
        assertEquals(AppCategory.PHOTO, AppCategories.of(a("com.x.y", cat = 3)))         // CATEGORY_IMAGE
        assertEquals(AppCategory.SOCIAL, AppCategories.of(a("com.x.y", cat = 4)))        // CATEGORY_SOCIAL
    }

    @Test fun systemAppsAreUtilities() {
        assertEquals(AppCategory.UTILITIES, AppCategories.of(a("com.android.settings")))
    }

    @Test fun unknownGoesToOthers() {
        assertEquals(AppCategory.OTHER, AppCategories.of(a("org.example.thing")))
    }

    @Test fun groupsKeepOrderAndSkipEmpty() {
        val apps = listOf(a("com.whatsapp", "WhatsApp"), a("org.example.z", "Zeta"), a("com.openai.chatgpt", "ChatGPT"), a("com.instagram.android", "Instagram"))
        val g = AppCategories.group(apps)
        assertEquals(listOf(AppCategory.SOCIAL, AppCategory.AI, AppCategory.OTHER), g.map { it.first })
        assertEquals(listOf("Instagram", "WhatsApp"), g.first().second.map { it.label })
    }
}
