package com.dong.remna.core.data.anki

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryAnkiAutoSendTest {

    private val autoSend = InMemoryAnkiAutoSend()

    /**
     * The id the review screen marks and the id of the item the word screen loads are two objects
     * with the same text: one comes from the finalize answer, the other from the item answer. The
     * first version compared the objects, so on a real phone no saved word was ever sent.
     */
    @Test
    fun `an id with the same text is taken, also when it is another object`() {
        val fromTheSave = String("item-1".toCharArray())
        val fromTheLoad = String("item-1".toCharArray())
        check(fromTheSave !== fromTheLoad)

        autoSend.mark(fromTheSave)

        assertTrue(autoSend.take(fromTheLoad))
    }

    @Test
    fun `nothing is marked at first`() {
        assertFalse(autoSend.take("w1"))
    }

    /** One time only, so a second screen for the same word sends nothing by itself. */
    @Test
    fun `a marked item is taken one time`() {
        autoSend.mark("w1")

        assertTrue(autoSend.take("w1"))
        assertFalse(autoSend.take("w1"))
    }

    /** The user opened another word from the library first. The mark waits for its own word. */
    @Test
    fun `another item does not take the mark`() {
        autoSend.mark("w1")

        assertFalse(autoSend.take("w2"))
        assertTrue(autoSend.take("w1"))
    }

    @Test
    fun `a new mark replaces the old one`() {
        autoSend.mark("w1")
        autoSend.mark("w2")

        assertFalse(autoSend.take("w1"))
        assertTrue(autoSend.take("w2"))
    }
}
