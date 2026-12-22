package app.klabs.core.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaConsentTest {
    @Test fun allowedWhereEuropeanLawDoesNotApply() = assertTrue(metaAllowed(false, null))

    @Test fun allowedOnlyWhenMetaItselfWasAgreedTo() {
        assertTrue(metaAllowed(true, "2~1.89~dv.7"))
        assertTrue(metaAllowed(true, "1~89"))
    }

    @Test fun heldBackAfterARefusal() {
        assertFalse(metaAllowed(true, "2~~dv.89"))
        assertFalse(metaAllowed(true, "2~1.890.189~dv.89"))
        assertFalse(metaAllowed(true, ""))
        assertFalse(metaAllowed(true, null))
    }
}
