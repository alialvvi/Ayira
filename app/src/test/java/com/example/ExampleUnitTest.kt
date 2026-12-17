package com.example

import com.example.actions.NativeActionExecutor
import com.example.model.NativeActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun detectAction_whatsappWithNumber_extractsRecipientAndMessage() {
        val action = NativeActionExecutor.detectActionFromPrompt(
            "Send WhatsApp to +15551234567 I am running five minutes late"
        )
        assertNotNull(action)
        assertEquals(NativeActionType.WHATSAPP_MESSAGE, action!!.type)
        assertEquals("+15551234567", action.target)
        assertEquals("I am running five minutes late", action.body)
    }

    @Test
    fun detectAction_gmail_extractsRecipientAndBody() {
        val action = NativeActionExecutor.detectActionFromPrompt(
            "Send email to team@example.com Project status update attached"
        )
        assertNotNull(action)
        assertEquals(NativeActionType.GMAIL_COMPOSE, action!!.type)
        assertEquals("team@example.com", action.target)
        assertEquals("Project status update attached", action.body)
    }

    @Test
    fun detectAction_dialContact_extractsPhone() {
        val action = NativeActionExecutor.detectActionFromPrompt("Call +1 555 987 6543")
        assertNotNull(action)
        assertEquals(NativeActionType.DIAL_CONTACT, action!!.type)
        assertEquals("+15559876543", action.target)
    }

    @Test
    fun detectAction_launchApp_extractsAppName() {
        val action = NativeActionExecutor.detectActionFromPrompt("Open YouTube")
        assertNotNull(action)
        assertEquals(NativeActionType.LAUNCH_APP, action!!.type)
        assertEquals("YouTube", action.target)
    }

    @Test
    fun detectAction_conversationalPrompt_returnsNull() {
        val action = NativeActionExecutor.detectActionFromPrompt("Explain quantum computing in simple Urdu")
        assertNull(action)
    }
}
