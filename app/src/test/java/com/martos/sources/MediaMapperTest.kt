package com.martos.sources

import com.martos.island.model.ActionIcon
import com.martos.island.model.IslandActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaMapperTest {
    private val controls = MediaControls(play = {}, pause = {}, prev = {}, next = {})
    private fun map(title: String? = "Canción", state: Int) =
        MediaMapper.toActivity("com.spotify.music", title, "Artista", null, state, 1_000, 200_000, controls, now = 5)

    @Test fun media_playing_has_pause_action() {
        val a = map(state = MediaMapper.STATE_PLAYING) as IslandActivity.Media
        assertEquals(true, a.isPlaying)
        assertEquals(listOf(ActionIcon.PREV, ActionIcon.PAUSE, ActionIcon.NEXT), a.actions.map { it.icon })
        assertEquals("media", a.key)
    }

    @Test fun media_paused_has_play_action() {
        val a = map(state = MediaMapper.STATE_PAUSED) as IslandActivity.Media
        assertEquals(false, a.isPlaying)
        assertEquals(ActionIcon.PLAY, a.actions[1].icon)
    }

    @Test fun media_without_title_returns_null() {
        assertNull(map(title = null, state = MediaMapper.STATE_PLAYING))
        assertNull(map(title = "  ", state = MediaMapper.STATE_PLAYING))
    }

    @Test fun media_stopped_returns_null() {
        assertNull(map(state = 1))
        assertNull(map(state = 0))
    }

    @Test fun media_keeps_open_app_action() {
        var opened = false
        val a = MediaMapper.toActivity("com.spotify.music", "Canción", "Artista", null, MediaMapper.STATE_PLAYING, 0, 1, controls, now = 5, onOpen = { opened = true }) as IslandActivity.Media
        a.onOpen!!.invoke()
        assertTrue(opened)
    }
}
