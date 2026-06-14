package dev.forgelight.adapters.knowledge;

import java.util.List;
import java.util.Optional;

/**
 * The {@code KnowledgeStore} seam (git-native v1): reads the org knowledge repo's
 * conventional artifacts — org ADRs, the org glossary/context-map ({@code ORG-}
 * prefixed, ADR-0020), and the pattern registry — for plan-phase hydration, and
 * proposes knowledge diffs back through publish. Real behavior arrives M4; M0
 * defines the seam. No code outside the wiring layer may import a concrete
 * implementation (ArchUnit, ADR-0030).
 */
public interface KnowledgeStore {

    /** Read a knowledge artifact's content by repo-relative path, if present. */
    Optional<String> read(String path);

    /** List knowledge artifacts of a given kind (e.g. org ADRs, pattern entries). */
    List<Artifact> list(Kind kind);

    /** Stage a proposed knowledge diff (becomes an MR through publish, M4). */
    void propose(String path, String content);

    enum Kind {ORG_ADR, ORG_GLOSSARY, ORG_CONTEXT_MAP, PATTERN_REGISTRY}

    /**
     * A knowledge artifact.
     *
     * @param kind the artifact kind
     * @param path the repo-relative path
     * @param title a human-readable title (best-effort)
     */
    record Artifact(Kind kind, String path, String title) {
    }
}
