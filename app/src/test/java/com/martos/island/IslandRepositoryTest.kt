package com.martos.island

import com.martos.island.model.IslandActivity
import com.martos.island.model.IslandState
import com.martos.island.model.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Test

class IslandRepositoryTest {
    private var t = 0L
    private val repo = IslandRepository { t }

    private fun media(at: Long = t) = IslandActivity.Media(
        key = "media", updatedAt = at, sourcePackage = "com.spotify.music",
        title = "Canción", artist = "Artista", art = null, isPlaying = true, positionMs = 0, durationMs = 1000,
    )
    private fun call(at: Long = t) = IslandActivity.Call(key = "call", updatedAt = at, sourcePackage = "com.google.android.dialer", callerName = "Contacto", ongoingSince = null)
    private fun notif(title: String, pkg: String = "com.whatsapp", at: Long = t, expires: Long? = null) = IslandActivity.Notification(
        key = "notif", updatedAt = at, expiresAt = expires, sourcePackage = pkg, appName = "App", title = title, text = "", onOpen = null,
    )

    @Test fun repository_empty_is_idle() {
        assertEquals(IslandState(null, null), repo.state.value)
    }

    @Test fun repository_higher_priority_is_primary() {
        repo.upsert(media())
        repo.upsert(call())
        assertEquals(Kind.CALL, repo.state.value.primary?.kind)
        assertEquals(Kind.MEDIA, repo.state.value.secondary?.kind)
    }

    @Test fun repository_same_priority_newest_wins() {
        repo.upsert(IslandActivity.Download(key = "dl", updatedAt = 1, sourcePackage = null, title = "a.zip", progress = 0.5f))
        repo.upsert(IslandActivity.Recording(key = "rec", updatedAt = 2, sourcePackage = null, label = "Grabando", since = 0))
        assertEquals(Kind.RECORDING, repo.state.value.primary?.kind)
    }

    @Test fun repository_secondary_is_different_kind() {
        repo.upsert(notif("a").copy(key = "n1"))
        repo.upsert(notif("b").copy(key = "n2"))
        repo.upsert(media())
        val s = repo.state.value
        assertNotEquals(s.primary?.kind, s.secondary?.kind)
    }

    @Test fun repository_burst_of_notifications_keeps_latest_only() {
        repeat(20) { i -> t = i.toLong(); repo.upsert(notif("msg $i")) }
        val primary = repo.state.value.primary as IslandActivity.Notification
        assertEquals("msg 19", primary.title)
        assertNull(repo.state.value.secondary)
    }

    @Test fun repository_removing_primary_promotes_secondary() {
        repo.upsert(call()); repo.upsert(media())
        repo.remove("call")
        assertEquals(Kind.MEDIA, repo.state.value.primary?.kind)
        assertNull(repo.state.value.secondary)
    }

    @Test fun repository_expired_activity_pruned() {
        repo.upsert(notif("x", expires = 100))
        t = 101
        repo.prune()
        assertEquals(IslandState(null, null), repo.state.value)
    }

    @Test fun repository_disabled_kind_never_selected() {
        repo.setFilter(Kind.entries.toSet() - Kind.MEDIA, emptySet())
        repo.upsert(media())
        assertEquals(IslandState(null, null), repo.state.value)
    }

    @Test fun repository_blocked_package_never_selected() {
        repo.setFilter(Kind.entries.toSet(), setOf("com.whatsapp"))
        repo.upsert(notif("hola"))
        assertEquals(IslandState(null, null), repo.state.value)
    }

    @Test fun repository_fresh_message_takes_over_music_then_music_returns() {
        repo.upsert(media())
        repo.upsert(notif("Hola", expires = t + 3_500))
        assertEquals(Kind.NOTIFICATION, repo.state.value.primary?.kind)
        assertEquals(Kind.MEDIA, repo.state.value.secondary?.kind)
        t = 4_000; repo.prune()
        assertEquals(Kind.MEDIA, repo.state.value.primary?.kind)
    }

    @Test fun repository_fresh_event_never_hides_a_call() {
        repo.upsert(call())
        repo.upsert(notif("Hola", expires = t + 3_500))
        assertEquals(Kind.CALL, repo.state.value.primary?.kind)
    }

    @Test fun repository_lists_every_live_kind_for_diagnostics() {
        repo.upsert(media()); repo.upsert(notif("Hola", expires = t + 3_500))
        assertEquals(listOf(Kind.NOTIFICATION, Kind.MEDIA), repo.liveKinds.value)
    }


    @Test fun repository_keeps_up_to_four_different_things_for_the_roulette() {
        repo.upsert(media())
        repo.upsert(IslandActivity.Charging("charging", t, null, 50, true, null, null))
        repo.upsert(IslandActivity.Timer("timer", t, null, "Cronómetro", 0L, false, true, true))
        repo.upsert(IslandActivity.Recording("rec", t, "com.rec", "Grabando", 0L))
        repo.upsert(call())
        val s = repo.state.value
        val all = listOfNotNull(s.primary, s.secondary) + s.more
        assertEquals(4, all.size)
        assertEquals(all.size, all.map { it.kind }.distinct().size)
        assertEquals(Kind.CALL, s.primary?.kind)
    }
}
