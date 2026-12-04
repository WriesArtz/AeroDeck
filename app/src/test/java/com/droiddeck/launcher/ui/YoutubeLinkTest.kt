package com.droiddeck.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YoutubeLinkTest {
    @Test fun videoLinksInTheCommonShapesResolveToTheVideoId() {
        assertEquals("v:dQw4w9WgXcQ", parseYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("v:dQw4w9WgXcQ", parseYoutube("https://youtu.be/dQw4w9WgXcQ?si=abc"))
        assertEquals("v:dQw4w9WgXcQ", parseYoutube("music.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("v:dQw4w9WgXcQ", parseYoutube("https://m.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("v:dQw4w9WgXcQ", parseYoutube("  https://www.youtube.com/embed/dQw4w9WgXcQ  "))
    }

    @Test fun playlistsWinOverTheVideoButAutoMixesDoNot() {
        assertEquals("p:PLabcdefghij123", parseYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLabcdefghij123"))
        assertEquals("p:PLabcdefghij123", parseYoutube("https://www.youtube.com/playlist?list=PLabcdefghij123"))
        assertEquals("v:dQw4w9WgXcQ", parseYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=RDdQw4w9WgXcQ"))
    }

    @Test fun otherSitesAndGarbageAreRefused() {
        assertNull(parseYoutube(""))
        assertNull(parseYoutube("https://example.com/watch?v=dQw4w9WgXcQ"))
        assertNull(parseYoutube("https://www.youtube.com/watch?v=short"))
        assertNull(parseYoutube("not a link"))
        assertNull(parseYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ'+alert(1)+'"))
    }
}
