package com.lelouch.core.player

import org.junit.Assert.assertEquals
import org.junit.Test

class LibVlcFallbackUrlTest {

    @Test
    fun `rewrites standard xtream live m3u8 url to mpeg-ts`() {
        val input = "http://provider.example:8080/live/demoUser/demoPass/12345.m3u8"
        val expected = "http://provider.example:8080/live/demoUser/demoPass/12345.ts"
        assertEquals(expected, LibVlcFallbackController.preferMpegTsForXtreamLive(input))
    }

    @Test
    fun `preserves query string when rewriting xtream live m3u8`() {
        val input = "https://tv.example.net/live/user1/pass1/98765.M3U8?token=abc"
        val expected = "https://tv.example.net/live/user1/pass1/98765.ts?token=abc"
        assertEquals(expected, LibVlcFallbackController.preferMpegTsForXtreamLive(input))
    }

    @Test
    fun `keeps non-xtream hls urls untouched`() {
        val input = "https://cdn.example.com/hls/channel1/index.m3u8"
        assertEquals(input, LibVlcFallbackController.preferMpegTsForXtreamLive(input))
    }

    @Test
    fun `keeps vod movie and series urls untouched`() {
        val movie = "http://provider.example:8080/movie/demoUser/demoPass/555.mp4"
        val ts = "http://provider.example:8080/live/demoUser/demoPass/12345.ts"
        assertEquals(movie, LibVlcFallbackController.preferMpegTsForXtreamLive(movie))
        assertEquals(ts, LibVlcFallbackController.preferMpegTsForXtreamLive(ts))
    }
}
