package io.github.richasy.rodel.ui.screens.realms;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Pure-Java presentation model for {@code RealmsPdpScreen}.
 */
public final class RealmsPdpState {
    private final String eyebrow;
    private final String title;
    private final String subtitle;
    private final String backTooltip;
    private final String featuresHeading;
    private final String primaryCtaLabel;
    private final String learnMoreLabel;
    private final String joinCodeLabel;
    private final boolean trialAvailable;
    private final List<RealmsModels.FeatureItem> features;

    private @Nullable Runnable onPrimaryCta;
    private @Nullable Runnable onLearnMore;
    private @Nullable Runnable onJoinCode;
    private @Nullable Runnable onBack;

    public RealmsPdpState(
        String eyebrow,
        String title,
        String subtitle,
        String backTooltip,
        String featuresHeading,
        String primaryCtaLabel,
        String learnMoreLabel,
        String joinCodeLabel,
        boolean trialAvailable,
        List<RealmsModels.FeatureItem> features
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.subtitle = subtitle;
        this.backTooltip = backTooltip;
        this.featuresHeading = featuresHeading;
        this.primaryCtaLabel = primaryCtaLabel;
        this.learnMoreLabel = learnMoreLabel;
        this.joinCodeLabel = joinCodeLabel;
        this.trialAvailable = trialAvailable;
        this.features = List.copyOf(features);
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String subtitle() { return subtitle; }
    public String backTooltip() { return backTooltip; }
    public String featuresHeading() { return featuresHeading; }
    public String primaryCtaLabel() { return primaryCtaLabel; }
    public String learnMoreLabel() { return learnMoreLabel; }
    public String joinCodeLabel() { return joinCodeLabel; }
    public boolean trialAvailable() { return trialAvailable; }
    public List<RealmsModels.FeatureItem> features() { return features; }

    public void setOnPrimaryCta(@Nullable Runnable cb) { this.onPrimaryCta = cb; }
    public void setOnLearnMore(@Nullable Runnable cb) { this.onLearnMore = cb; }
    public void setOnJoinCode(@Nullable Runnable cb) { this.onJoinCode = cb; }
    public void setOnBack(@Nullable Runnable cb) { this.onBack = cb; }

    public void primaryCta() { if (onPrimaryCta != null) onPrimaryCta.run(); }
    public void learnMore() { if (onLearnMore != null) onLearnMore.run(); }
    public void joinCode() { if (onJoinCode != null) onJoinCode.run(); }
    public void back() { if (onBack != null) onBack.run(); }
}
