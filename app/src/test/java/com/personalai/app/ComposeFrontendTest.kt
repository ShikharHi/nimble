package com.personalai.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ComposeFrontendTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyChatShowsHelpfulStartState() {
        composeRule.setContent {
            PersonalAiComposeTheme(lightTheme = false) {
                ChatPage(
                    messages = emptyList(),
                    isStreaming = false,
                    streamText = "",
                    isPreparing = false,
                    statusText = "",
                    inlineError = "",
                    onPrompt = {},
                    onCopyMessage = {},
                    onRegenerateMessage = {},
                    onEditMessage = { _, _ -> },
                    scrollTargetMessageId = -1L,
                    onSearchTargetConsumed = {}
                )
            }
        }

        composeRule.onNodeWithText("What can I help with?").assertIsDisplayed()
        composeRule.onNodeWithText("Explain a difficult concept simply").assertIsDisplayed()
    }

    @Test
    fun streamingMessageUsesConfiguredAssistantName() {
        composeRule.setContent {
            PersonalAiComposeTheme(lightTheme = false) {
                ChatPage(
                    messages = emptyList(),
                    isStreaming = true,
                    streamText = "",
                    isPreparing = false,
                    assistantName = "Nova",
                    statusText = "",
                    inlineError = "",
                    onPrompt = {},
                    onCopyMessage = {},
                    onRegenerateMessage = {},
                    onEditMessage = { _, _ -> },
                    scrollTargetMessageId = -1L,
                    onSearchTargetConsumed = {}
                )
            }
        }

        composeRule.onNodeWithText("Nova").assertIsDisplayed()
    }

    @Test
    fun assistantReplyShowsArtifactAttachmentThatOpensInCanvas() {
        var openedPath = ""
        composeRule.setContent {
            PersonalAiComposeTheme(lightTheme = false) {
                ChatPage(
                    messages = listOf(
                        UiMessage(7L, "assistant", "I created the plan.", listOf("docs/plan.md"))
                    ),
                    isStreaming = false,
                    streamText = "",
                    isPreparing = false,
                    statusText = "",
                    inlineError = "",
                    onPrompt = {},
                    onCopyMessage = {},
                    onRegenerateMessage = {},
                    onEditMessage = { _, _ -> },
                    scrollTargetMessageId = -1L,
                    onSearchTargetConsumed = {},
                    onOpenArtifact = { openedPath = it }
                )
            }
        }

        composeRule.onNodeWithText("plan.md").assertIsDisplayed().performClick()
        composeRule.runOnIdle {
            assertEquals("docs/plan.md", openedPath)
        }
    }

    @Test
    fun assistantReplyRendersInteractiveUiAndHandlesButtonAction() {
        var sentPrompt = ""
        val spec = """{"version":1,"title":"Quick action","components":[{"type":"text","text":"Choose what to do next.","style":"body"},{"type":"button","label":"Explain further","action":"send_prompt","prompt":"Explain the result in more detail."}]}"""
        composeRule.setContent {
            PersonalAiComposeTheme(lightTheme = false) {
                ChatPage(
                    messages = listOf(
                        UiMessage(8L, "assistant", "Here is the result.", emptyList(), spec)
                    ),
                    isStreaming = false,
                    streamText = "",
                    isPreparing = false,
                    statusText = "",
                    inlineError = "",
                    onPrompt = { sentPrompt = it },
                    onCopyMessage = {},
                    onRegenerateMessage = {},
                    onEditMessage = { _, _ -> },
                    scrollTargetMessageId = -1L,
                    onSearchTargetConsumed = {},
                    onOpenArtifact = {}
                )
            }
        }

        composeRule.onNodeWithText("Explain further").assertIsDisplayed().performClick()
        composeRule.runOnIdle {
            assertEquals("Explain the result in more detail.", sentPrompt)
        }
    }

    @Test
    fun providerScreenShowsEmptyState() {
        composeRule.setContent {
            PersonalAiComposeTheme(lightTheme = false) {
                ProvidersPage(
                    providers = emptyList(),
                    activeId = "",
                    onAdd = {},
                    onEdit = {},
                    onActivate = {},
                    onTest = {},
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithText("No providers connected").assertIsDisplayed()
    }

    @Test
    fun memoryScreenShowsEmptyState() {
        composeRule.setContent {
            PersonalAiComposeTheme(lightTheme = false) {
                MemoryPage(
                    memories = emptyList(),
                    recall = true,
                    automatic = true,
                    semantic = false,
                    modelInstalled = false,
                    statusText = "",
                    downloadProgress = -1,
                    onAdd = {},
                    onEdit = {},
                    onPin = {},
                    onDelete = {},
                    onRecall = {},
                    onAutoSave = {},
                    onSemantic = {},
                    onInstall = {},
                    onRemove = {},
                    onExport = {},
                    onImport = {},
                    onClear = {},
                    onRefreshStatus = {}
                )
            }
        }

        composeRule.onNodeWithText("No saved memories").assertIsDisplayed()
        composeRule.onNodeWithText("MEMORY SETTINGS", ignoreCase = true).performScrollTo().assertIsDisplayed()
    }
}
