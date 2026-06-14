package dev.forgelight.adapters.docs;

import java.util.Optional;

/**
 * The {@code Docs} seam (Confluence v1): knowledge and report projections.
 * Real behavior arrives M6; M0 defines the seam so dependents can be written
 * against it. No code outside the wiring layer may import a concrete adapter
 * (ArchUnit, ADR-0030).
 */
public interface Docs {

    /**
     * Publish (create or update) a page under a space, returning a handle.
     *
     * @param space   the docs space key
     * @param title   the page title
     * @param content the rendered page content
     * @return a handle to the published page
     */
    Page publishPage(String space, String title, String content);

    /** Read a page by space + title, if it exists. */
    Optional<Page> getPage(String space, String title);

    /**
     * A handle to a published doc page.
     *
     * @param id     the docs-assigned page id
     * @param space  the space key
     * @param title  the page title
     * @param webUrl the page web URL (blank for stubs)
     */
    record Page(String id, String space, String title, String webUrl) {
    }
}
