package com.example

import com.example.actions.NativeActionExecutor
import com.example.data.AiRepository
import com.example.model.DEFAULT_ASSISTANT_NAME
import com.example.model.NativeActionType
import com.example.model.VoiceSettings
import com.example.model.buildPersonalizedGreeting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun systemInstruction_includesCustomAssistantAndUserNamesWithoutRepetition() {
        val instruction = AiRepository.buildSystemInstructionText(
            assistantName = "Friday",
            userPreferredName = "Ali",
            personaPrompt = "Keep answers sharp.",
            speakingStyle = "professional",
            languageMode = "auto",
        )
        assertTrue(instruction.contains("Your name is Friday"))
        assertTrue(instruction.contains("addresses or refers to you as Friday"))
        assertTrue(instruction.contains("The user prefers to be called \"Ali\""))
        assertTrue(instruction.contains("never repeat the name robotically"))
        assertFalse(instruction.contains("Your name is Aaiyra"))
    }

    @Test
    fun systemInstruction_defaultsAssistantNameWhenBlankAndHandlesEmptyUserName() {
        val instruction = AiRepository.buildSystemInstructionText(
            assistantName = "   ",
            userPreferredName = "",
            personaPrompt = "",
            speakingStyle = "warm",
            languageMode = "roman_urdu",
        )
        assertTrue(instruction.contains("Your name is $DEFAULT_ASSISTANT_NAME"))
        assertTrue(instruction.contains("without inventing a name"))
        assertTrue(instruction.contains("Roman Urdu"))
    }

    @Test
    fun personalizedGreeting_formatsEnglishUrduAndRomanUrduNaturally() {
        val english = buildPersonalizedGreeting("Friday", "Boss", "english")
        assertEquals(
            "Hello Boss, I'm Friday. I'm listening and ready whenever you are—how can I help today?",
            english,
        )

        val romanUrdu = buildPersonalizedGreeting("Noor", "Ali", "roman_urdu")
        assertTrue(romanUrdu.contains("Ali"))
        assertTrue(romanUrdu.contains("Noor"))

        val urduNoUser = buildPersonalizedGreeting("", "", "urdu")
        assertTrue(urduNoUser.contains(DEFAULT_ASSISTANT_NAME))
    }

    @Test
    fun voiceSettings_effectiveIdentityHelpersTrimBlankInputs() {
        val settings = VoiceSettings(
            assistantName = "  Jarvis  ",
            userPreferredName = "  Sir ",
        )
        assertEquals("Jarvis", settings.effectiveAssistantName())
        assertEquals("Sir", settings.effectiveUserName())

        val blankAssistant = VoiceSettings(assistantName = "   ", userPreferredName = "   ")
        assertEquals(DEFAULT_ASSISTANT_NAME, blankAssistant.effectiveAssistantName())
        assertEquals("", blankAssistant.effectiveUserName())
    }
}
