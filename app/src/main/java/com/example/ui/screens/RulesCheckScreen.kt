package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.RuleIssue
import com.example.data.model.RuleStatus
import com.example.data.model.RulesCheckState
import com.example.data.model.SocialPlatform
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SkeletonCard
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.BorderStrokeStrong
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusOk
import com.example.ui.theme.StatusOkBg
import com.example.ui.theme.StatusRisky
import com.example.ui.theme.StatusRiskyBg
import com.example.ui.theme.SurfaceCardElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RulesCheckScreen(
    bundle: GeneratedPostBundle?,
    platform: SocialPlatform,
    rulesState: RulesCheckState,
    onBack: () -> Unit,
    onRunCheck: () -> Unit,
    onFixIssue: (RuleIssue) -> Unit,
    onFixAll: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            StudioTopBar(
                title = "Rules Check",
                subtitle = "${platform.displayName} policy estimate",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Explicit Estimate Disclaimer Banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceCardElevated,
                    border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Estimate notice",
                            tint = AccentCyan,
                            modifier = Modifier
                                .size(18.dp)
                                .padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.rules_estimate_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                if (rulesState is RulesCheckState.Error) {
                    ErrorBanner(
                        message = rulesState.message,
                        isQuota = rulesState.isQuotaError
                    )
                }

                if (rulesState is RulesCheckState.Loading) {
                    SkeletonCard()
                    SkeletonCard()
                    SkeletonCard()
                } else {
                    val rules = bundle?.rulesCheck
                    if (rules == null) {
                        StudioCard {
                            Text(
                                text = "Ready to review your draft",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Check your hook, script, caption, hashtags, and sample frames for potential policy issues before uploading.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            PrimaryGradientButton(
                                text = "Run Rules Check",
                                icon = Icons.Default.Refresh,
                                onClick = onRunCheck,
                                testTag = "run_rules_check_button"
                            )
                        }
                    } else {
                        val (bgColor, accentColor, statusIcon) = when (rules.status) {
                            RuleStatus.LOOKS_OK -> Triple(StatusOkBg, StatusOk, Icons.Default.CheckCircle)
                            RuleStatus.RISKY -> Triple(StatusRiskyBg, StatusRisky, Icons.Default.Warning)
                            RuleStatus.DO_NOT_UPLOAD -> Triple(StatusDangerBg, StatusDanger, Icons.Default.Block)
                        }

                        // Status Hero Card
                        StudioCard(containerColor = bgColor, borderColor = accentColor) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = rules.status.label,
                                    tint = accentColor,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rules.status.label,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = accentColor
                                    )
                                    Text(
                                        text = "Estimate only — not a guarantee",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = rules.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }

                        val hasUnfixedIssues = rules.issues.any { !it.isFixed }
                        if (hasUnfixedIssues) {
                            PrimaryGradientButton(
                                text = if (rulesState is RulesCheckState.Fixing && rulesState.issueId == null) {
                                    "Applying AI fixes..."
                                } else {
                                    "Fix all with AI"
                                },
                                icon = Icons.Rounded.AutoFixHigh,
                                enabled = rulesState !is RulesCheckState.Fixing,
                                onClick = onFixAll,
                                testTag = "fix_all_with_ai_button"
                            )
                        }

                        if (rules.issues.isEmpty()) {
                            StudioCard {
                                Text(
                                    text = "No issues flagged",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StatusOk
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Still double-check audio rights inside ${platform.displayName}'s official music library before publishing.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        } else {
                            rules.issues.forEach { issue ->
                                val isFixingThis =
                                    rulesState is RulesCheckState.Fixing && rulesState.issueId == issue.id
                                IssueDetailCard(
                                    issue = issue,
                                    isFixing = isFixingThis,
                                    disableActions = rulesState is RulesCheckState.Fixing,
                                    onFixClick = { onFixIssue(issue) }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onRunCheck,
                            enabled = rulesState !is RulesCheckState.Fixing,
                            border = BorderStroke(1.dp, BorderStrokeStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("rerun_rules_check_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Re-run estimate")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(84.dp))
            }
        }
    }
}

@Composable
private fun IssueDetailCard(
    issue: RuleIssue,
    isFixing: Boolean,
    disableActions: Boolean,
    onFixClick: () -> Unit
) {
    val badgeColor = when {
        issue.isFixed -> StatusOk
        issue.severity.equals("high", ignoreCase = true) -> StatusDanger
        issue.severity.equals("low", ignoreCase = true) -> AccentCyan
        else -> StatusRisky
    }

    StudioCard(
        borderColor = if (issue.isFixed) StatusOk.copy(alpha = 0.6f) else badgeColor.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.16f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = issue.timestamp,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = badgeColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            Text(
                text = if (issue.isFixed) "Fixed" else issue.severity.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = badgeColor,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = issue.reason,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Related rule: ${issue.relatedRule}",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Suggested fix: ${issue.suggestedFix}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        if (!issue.isFixed) {
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onFixClick,
                enabled = !disableActions,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("fix_issue_button_${issue.id}")
            ) {
                if (isFixing) {
                    CircularProgressIndicator(
                        color = TextPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Fixing...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Fix with AI")
                }
            }
        }
    }
}
