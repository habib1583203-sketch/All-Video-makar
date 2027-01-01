package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.RuleIssue
import com.example.data.model.RuleStatus
import com.example.data.model.RulesCheckState
import com.example.data.model.SocialPlatform
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SkeletonCard
import com.example.ui.components.StudioTopBar
import com.example.ui.components.TopBarAiButton
import com.example.ui.theme.PlatformAccent
import com.example.ui.theme.PlatformBg
import com.example.ui.theme.PlatformDivider
import com.example.ui.theme.PlatformSurface
import com.example.ui.theme.PlatformTextMuted
import com.example.ui.theme.PlatformTextPrimary
import com.example.ui.theme.PlatformTextSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusOk
import com.example.ui.theme.StatusRisky

@Composable
fun RulesCheckScreen(
    bundle: GeneratedPostBundle?,
    platform: SocialPlatform,
    rulesState: RulesCheckState,
    onBack: () -> Unit,
    onRunCheck: () -> Unit,
    onFixIssue: (RuleIssue) -> Unit,
    onFixAll: () -> Unit,
    onDismissError: () -> Unit = {},
    onOpenAiChat: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlatformBg)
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
                onBack = onBack,
                actions = {
                    TopBarAiButton(
                        onClick = onOpenAiChat,
                        testTag = "rules_ai_button"
                    )
                }
            )

            val rules = bundle?.rulesCheck
            val hasUnfixedIssues = rules?.issues?.any { !it.isFixed } == true

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Explicit Estimate Disclaimer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PlatformSurface)
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Estimate notice",
                        tint = PlatformTextSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .padding(top = 1.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.rules_estimate_disclaimer),
                        style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextSecondary)
                    )
                }

                if (rulesState is RulesCheckState.Error) {
                    ErrorBanner(
                        message = rulesState.message,
                        isQuota = rulesState.isQuotaError,
                        onDismiss = onDismissError,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                    )
                }

                if (rulesState is RulesCheckState.Loading) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                color = PlatformAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Checking ${platform.displayName} guidelines...",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = PlatformTextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                        SkeletonCard()
                        SkeletonCard()
                        SkeletonCard()
                    }
                } else {
                    if (rules == null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = PlatformTextSecondary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Ready to review your draft",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = PlatformTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Check your hook, script, caption, hashtags, and sample frames for potential policy issues before uploading.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = PlatformTextSecondary
                                )
                            )
                        }
                    } else {
                        val (statusColor, statusIcon) = when (rules.status) {
                            RuleStatus.LOOKS_OK -> StatusOk to Icons.Outlined.CheckCircle
                            RuleStatus.RISKY -> StatusRisky to Icons.Outlined.WarningAmber
                            RuleStatus.DO_NOT_UPLOAD -> StatusDanger to Icons.Outlined.Block
                        }

                        // Flat Status Summary Row
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = PlatformDivider,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = rules.status.label,
                                    tint = statusColor,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rules.status.label,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = statusColor
                                        )
                                    )
                                    Text(
                                        text = "Estimate only — not a guarantee",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = PlatformTextMuted
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = rules.summary,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = PlatformTextPrimary
                                )
                            )
                        }
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = PlatformDivider,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )

                        if (rules.issues.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 18.dp)
                            ) {
                                Text(
                                    text = "No issues flagged",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = StatusOk,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Still double-check audio rights inside ${platform.displayName}'s official music library before publishing.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = PlatformTextSecondary
                                    )
                                )
                            }
                        } else {
                            rules.issues.forEachIndexed { index, issue ->
                                val isFixingThis =
                                    rulesState is RulesCheckState.Fixing && rulesState.issueId == issue.id
                                IssueDetailRow(
                                    issue = issue,
                                    isFixing = isFixingThis,
                                    disableActions = rulesState is RulesCheckState.Fixing,
                                    onFixClick = { onFixIssue(issue) }
                                )
                                if (index < rules.issues.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.75.dp,
                                        color = PlatformDivider,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            }
                        }

                        // End of scrollable issues list
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            if (rulesState !is RulesCheckState.Loading) {
                HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PlatformBg)
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    when {
                        rules == null -> {
                            PrimaryGradientButton(
                                text = "Run Rules Check",
                                icon = Icons.Outlined.Refresh,
                                onClick = onRunCheck,
                                testTag = "run_rules_check_button"
                            )
                        }
                        hasUnfixedIssues -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onRunCheck,
                                    enabled = rulesState !is RulesCheckState.Fixing,
                                    border = BorderStroke(1.dp, PlatformDivider),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = PlatformSurface,
                                        contentColor = PlatformTextPrimary,
                                        disabledContainerColor = PlatformBg,
                                        disabledContentColor = PlatformTextMuted
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .heightIn(min = 50.dp)
                                        .testTag("rerun_rules_check_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        tint = if (rulesState !is RulesCheckState.Fixing) PlatformTextSecondary else PlatformTextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Re-run", maxLines = 1)
                                }

                                Box(modifier = Modifier.weight(1.25f)) {
                                    PrimaryGradientButton(
                                        text = if (rulesState is RulesCheckState.Fixing && rulesState.issueId == null) {
                                            "Fixing..."
                                        } else {
                                            "Fix all with AI"
                                        },
                                        icon = Icons.Rounded.AutoFixHigh,
                                        enabled = rulesState !is RulesCheckState.Fixing,
                                        onClick = onFixAll,
                                        testTag = "fix_all_with_ai_button"
                                    )
                                }
                            }
                        }
                        else -> {
                            OutlinedButton(
                                onClick = onRunCheck,
                                enabled = rulesState !is RulesCheckState.Fixing,
                                border = BorderStroke(1.dp, PlatformDivider),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = PlatformSurface,
                                    contentColor = PlatformTextPrimary,
                                    disabledContainerColor = PlatformBg,
                                    disabledContentColor = PlatformTextMuted
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("rerun_rules_check_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    tint = if (rulesState !is RulesCheckState.Fixing) PlatformTextSecondary else PlatformTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Re-run estimate")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IssueDetailRow(
    issue: RuleIssue,
    isFixing: Boolean,
    disableActions: Boolean,
    onFixClick: () -> Unit
) {
    val badgeColor = when {
        issue.isFixed -> StatusOk
        issue.severity.equals("high", ignoreCase = true) -> StatusDanger
        issue.severity.equals("low", ignoreCase = true) -> PlatformTextSecondary
        else -> StatusRisky
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = PlatformSurface,
                border = BorderStroke(1.dp, PlatformDivider)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = PlatformTextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = issue.timestamp,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = PlatformTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }

            Text(
                text = if (issue.isFixed) "Fixed" else issue.severity.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = badgeColor,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = issue.reason,
            style = MaterialTheme.typography.bodyLarge.copy(
                color = PlatformTextPrimary,
                fontSize = 15.sp
            )
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Related rule: ${issue.relatedRule}",
            style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextMuted)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Suggested fix: ${issue.suggestedFix}",
            style = MaterialTheme.typography.bodyMedium.copy(color = PlatformTextSecondary)
        )

        if (!issue.isFixed) {
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onFixClick,
                enabled = !disableActions,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PlatformAccent,
                    contentColor = Color.White,
                    disabledContainerColor = PlatformDivider,
                    disabledContentColor = PlatformTextMuted
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                    disabledElevation = 0.dp
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("fix_issue_button_${issue.id}")
            ) {
                if (isFixing) {
                    CircularProgressIndicator(
                        color = Color.White,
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
