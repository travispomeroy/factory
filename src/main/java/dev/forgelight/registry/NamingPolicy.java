package dev.forgelight.registry;

/**
 * Branch- and commit-naming policy (ADR-0019), configurable as org policy.
 * Every field defaults to the ADR-0019 standard when unspecified, so an org
 * with its own conventions overrides only what differs.
 *
 * <p>Patterns use {@code {key}} as the placeholder for the Jira work-item key.
 *
 * @param storyBranchPattern pattern for the story branch; default
 *                           {@code forgelight/story/{key}}
 * @param sliceBranchPattern pattern for the slice branch; default
 *                           {@code forgelight/slice/{key}}
 * @param commitRefTrailer   the commit trailer carrying the top-level story key;
 *                           default {@code REF: {key}}
 */
public record NamingPolicy(
        String storyBranchPattern,
        String sliceBranchPattern,
        String commitRefTrailer
) {
    /** ADR-0019 default story-branch pattern. */
    public static final String DEFAULT_STORY_BRANCH = "forgelight/story/{key}";
    /** ADR-0019 default slice-branch pattern. */
    public static final String DEFAULT_SLICE_BRANCH = "forgelight/slice/{key}";
    /** ADR-0019 default commit {@code REF:} trailer pattern. */
    public static final String DEFAULT_COMMIT_REF_TRAILER = "REF: {key}";

    /** The full ADR-0019 defaults, used when no {@code naming} section is present. */
    public static NamingPolicy adrDefaults() {
        return new NamingPolicy(
                DEFAULT_STORY_BRANCH, DEFAULT_SLICE_BRANCH, DEFAULT_COMMIT_REF_TRAILER);
    }

    /** Fills any unset field with its ADR-0019 default. */
    public NamingPolicy withDefaults() {
        return new NamingPolicy(
                storyBranchPattern != null ? storyBranchPattern : DEFAULT_STORY_BRANCH,
                sliceBranchPattern != null ? sliceBranchPattern : DEFAULT_SLICE_BRANCH,
                commitRefTrailer != null ? commitRefTrailer : DEFAULT_COMMIT_REF_TRAILER);
    }
}
