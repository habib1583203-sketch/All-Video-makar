package com.example.data.ai

import com.google.firebase.ai.type.Schema

/**
 * Authoritative Firebase AI Logic JSON schemas (`responseSchema` + `Schema.obj`) used to
 * enforce structured JSON outputs across bundle generation, policy risk checks, and AI fixes.
 */
internal object StructuredAiSchemas {

    val platformPostSchema: Schema = Schema.obj(
        properties = mapOf(
            "platform" to Schema.enumeration(
                values = listOf("tiktok", "youtube", "instagram", "facebook", "whatsapp_status"),
                description = "Exact target social platform id"
            ),
            "hook" to Schema.string(
                description = "Best natural opening line for the first 3 seconds (matches strongest hook in hookOptions)"
            ),
            "hookOptions" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 distinct, natural-sounding opening hook options tailored to this platform"
            ),
            "script" to Schema.string(
                description = "Concise spoken/visual script tailored for the platform pacing, written like a real human creator"
            ),
            "titleOrCaption" to Schema.string(
                description = "Platform-native title and/or caption ready to post"
            ),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "Platform-appropriate relevant hashtags without spammy fluff"
            ),
            "songMood" to Schema.string(
                description = "Audio mood only, e.g. upbeat lo-fi or calm acoustic"
            ),
            "musicSearchWords" to Schema.array(
                items = Schema.string(),
                description = "Generic search keywords to use in the platform music library. Never invent real song titles or artists."
            )
        )
    )

    val bundleSchema: Schema = Schema.obj(
        properties = mapOf(
            "visualSummary" to Schema.string(
                description = "Concise 1-2 sentence objective description of what is actually visible in the photo/video frames. Empty string if no media attached."
            ),
            "posts" to Schema.array(
                items = platformPostSchema,
                description = "Generated structured posts for every requested target platform"
            )
        )
    )

    val rulesSchema: Schema = Schema.obj(
        properties = mapOf(
            "status" to Schema.enumeration(
                values = listOf("looks_ok", "risky", "do_not_upload"),
                description = "Overall platform policy risk estimate"
            ),
            "summary" to Schema.string(
                description = "Short plain-language explanation of the policy risk estimate"
            ),
            "issues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timestamp" to Schema.string(
                            description = "e.g. 0:00-0:03, Caption, Hashtags, Audio, or Visual Frame 2"
                        ),
                        "reason" to Schema.string(
                            description = "Clear reason why this element may trigger moderation or policy review"
                        ),
                        "relatedRule" to Schema.string(
                            description = "Platform guideline category, e.g. Misleading claims, Copyright audio, Spam tags"
                        ),
                        "suggestedFix" to Schema.string(
                            description = "Concrete rewrite or edit to reduce policy risk"
                        ),
                        "severity" to Schema.enumeration(
                            values = listOf("low", "medium", "high"),
                            description = "Estimated risk severity level"
                        )
                    )
                ),
                description = "List of concrete policy concerns detected (empty list if none)"
            )
        )
    )

    val fixSchema: Schema = Schema.obj(
        properties = mapOf(
            "hook" to Schema.string(
                description = "Revised policy-safe opening hook"
            ),
            "hookOptions" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 revised, policy-safe opening hook options matching the fixed tone"
            ),
            "script" to Schema.string(
                description = "Revised policy-safe script"
            ),
            "titleOrCaption" to Schema.string(
                description = "Revised policy-safe title/caption"
            ),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "Revised non-spammy hashtags"
            ),
            "songMood" to Schema.string(
                description = "Safe generic music mood description"
            ),
            "musicSearchWords" to Schema.array(
                items = Schema.string(),
                description = "Generic platform music library search keywords"
            )
        )
    )
}
