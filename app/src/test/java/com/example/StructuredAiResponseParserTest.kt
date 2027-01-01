package com.example

import com.example.data.ai.StructuredAiResponseParser
import com.example.data.model.PlatformPostContent
import com.example.data.model.RuleStatus
import com.example.data.model.SocialPlatform
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StructuredAiResponseParserTest {

    @Test
    fun parseBundleJson_extractsAndNormalizesHooksScriptsCaptionsHashtagsAndMusicTerms() {
        val rawJson = """
            {
              "visualSummary": "Hand pouring iced espresso over oat milk in a sunlit kitchen.",
              "posts": [
                {
                  "platform": "yt",
                  "hook": "",
                  "hookOptions": [
                    "Stop shaking iced espresso too early",
                    "stop shaking iced espresso too early",
                    "Why cafe oat lattes look layered",
                    "The 4-second trick for smoother iced coffee",
                    "Extra fourth option should be capped"
                  ],
                  "script": "0:00-0:03 Chill glass first. 0:03-0:10 Pour espresso over ice slow.",
                  "titleOrCaption": "Layered Oat Latte at Home (4-Second Trick)",
                  "hashtags": ["coffee", " #IcedLatte #icedlatte ", "#", "  ", "HomeCafe"],
                  "songMood": "warm acoustic morning",
                  "musicSearchWords": ["acoustic coffee shop", "ACOUSTIC COFFEE SHOP", "soft morning guitar", " "]
                },
                {
                  "platform": "instagram_reels",
                  "hook": "Watch the swirl before mixing.",
                  "hookOptions": ["Why your espresso separates so fast"],
                  "script": "Short visual pour clip.",
                  "titleOrCaption": "Slow mornings start with oat milk and double espresso.",
                  "hashtags": ["#coffeereels"],
                  "songMood": "chill lo-fi",
                  "musicSearchWords": ["chill lo-fi beat"]
                },
                {
                  "platform": "unsupported_network",
                  "hook": "Should be ignored"
                }
              ]
            }
        """.trimIndent()

        val parsed = StructuredAiResponseParser.parseBundleJson(rawJson)
        assertEquals(2, parsed.size)
        assertTrue(parsed.containsKey(SocialPlatform.YOUTUBE))
        assertTrue(parsed.containsKey(SocialPlatform.INSTAGRAM))

        val yt = parsed.getValue(SocialPlatform.YOUTUBE)
        assertEquals("Stop shaking iced espresso too early", yt.hook)
        assertEquals(
            listOf(
                "Stop shaking iced espresso too early",
                "Why cafe oat lattes look layered",
                "The 4-second trick for smoother iced coffee"
            ),
            yt.hookOptions
        )
        assertEquals("0:00-0:03 Chill glass first. 0:03-0:10 Pour espresso over ice slow.", yt.script)
        assertEquals("Layered Oat Latte at Home (4-Second Trick)", yt.titleOrCaption)
        assertEquals(listOf("#coffee", "#IcedLatte", "#HomeCafe"), yt.hashtags)
        assertEquals("warm acoustic morning", yt.songMood)
        assertEquals(listOf("acoustic coffee shop", "soft morning guitar"), yt.musicSearchWords)
        assertEquals("Hand pouring iced espresso over oat milk in a sunlit kitchen.", yt.visualSummary)

        val ig = parsed.getValue(SocialPlatform.INSTAGRAM)
        assertEquals("Watch the swirl before mixing.", ig.hook)
        assertEquals(
            listOf("Watch the swirl before mixing.", "Why your espresso separates so fast"),
            ig.hookOptions
        )
    }

    @Test
    fun parseRulesCheckJson_extractsPolicyEstimateNormalizesSeverityAndFiltersBlankIssues() {
        val rawJson = """
            {
              "status": "risky",
              "summary": "Claim in opening hook sounds absolute and audio needs licensing verification.",
              "issues": [
                {
                  "timestamp": "0:00-0:03",
                  "reason": "Guarantees weight loss results in 3 days",
                  "relatedRule": "Misleading Health Claims",
                  "suggestedFix": "Share your personal routine instead of promising fast results.",
                  "severity": "CRITICAL"
                },
                {
                  "timestamp": "",
                  "reason": "",
                  "relatedRule": "",
                  "suggestedFix": "",
                  "severity": "low"
                },
                {
                  "timestamp": "Audio",
                  "reason": "Clip includes faint copyrighted background track",
                  "relatedRule": "Audio Copyright",
                  "suggestedFix": "Mute original background audio and pick a library track.",
                  "severity": "minor"
                }
              ]
            }
        """.trimIndent()

        val result = StructuredAiResponseParser.parseRulesCheckJson(rawJson)
        assertEquals(RuleStatus.RISKY, result.status)
        assertEquals(
            "Claim in opening hook sounds absolute and audio needs licensing verification.",
            result.summary
        )
        assertEquals(2, result.issues.size)
        assertEquals("0:00-0:03", result.issues[0].timestamp)
        assertEquals("high", result.issues[0].severity)
        assertEquals("Misleading Health Claims", result.issues[0].relatedRule)
        assertEquals("low", result.issues[1].severity)
    }

    @Test
    fun parseFixedPostJson_updatesRevisedFieldsAndPreservesFallbackValues() {
        val original = PlatformPostContent(
            platform = SocialPlatform.TIKTOK,
            hook = "Guaranteed to double your views overnight!",
            script = "Old risky script",
            titleOrCaption = "Old risky caption",
            hashtags = listOf("#viral"),
            songMood = "upbeat pop",
            musicSearchWords = listOf("upbeat electronic"),
            hookOptions = listOf(
                "Guaranteed to double your views overnight!",
                "Option 2 preserved",
                "Option 3 preserved"
            )
        )

        val fixJson = """
            {
              "hook": "Here is how I structure a cleaner 15-second opener.",
              "hookOptions": [],
              "script": "",
              "titleOrCaption": "Simple 15-second opener structure I use every week.",
              "hashtags": ["creatorworkflow", "#videotips"],
              "songMood": "warm lo-fi",
              "musicSearchWords": ["warm lofi beat", "minimal studio groove"]
            }
        """.trimIndent()

        val revised = StructuredAiResponseParser.parseFixedPostJson(fixJson, original)
        assertEquals("Here is how I structure a cleaner 15-second opener.", revised.hook)
        assertEquals(
            listOf(
                "Here is how I structure a cleaner 15-second opener.",
                "Option 2 preserved",
                "Option 3 preserved"
            ),
            revised.hookOptions
        )
        assertEquals("Old risky script", revised.script)
        assertEquals("Simple 15-second opener structure I use every week.", revised.titleOrCaption)
        assertEquals(listOf("#creatorworkflow", "#videotips"), revised.hashtags)
        assertEquals("warm lo-fi", revised.songMood)
        assertEquals(listOf("warm lofi beat", "minimal studio groove"), revised.musicSearchWords)
    }

    @Test(expected = JSONException::class)
    fun parseBundleJson_rejectsMalformedJsonWithJsonException() {
        StructuredAiResponseParser.parseBundleJson("not valid json")
    }
}
