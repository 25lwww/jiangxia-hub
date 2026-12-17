package edu.fjjxu.hub

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeiyanClientTest {
    @Test fun comparesNumericVersions(){
        assertTrue(WeiyanClient.isNewer("0.2.3","0.2.1"))
        assertFalse(WeiyanClient.isNewer("0.2.0","0.2.1"))
        assertTrue(WeiyanClient.isNewer("0.3","0.2.9"))
        assertFalse(WeiyanClient.isNewer("0.2.3","0.2.3"))
    }
}
