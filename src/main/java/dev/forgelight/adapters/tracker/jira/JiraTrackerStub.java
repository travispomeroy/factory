package dev.forgelight.adapters.tracker.jira;

import dev.forgelight.adapters.tracker.NewSlice;
import dev.forgelight.adapters.tracker.Slice;
import dev.forgelight.adapters.tracker.Story;
import dev.forgelight.adapters.tracker.Tracker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * M0 stub of the {@code Tracker} seam. Honors the contract entirely in memory
 * with <b>no network calls</b> — the real Jira adapter is wired in M1. Anything
 * that would require a live Jira call to be meaningful is recorded locally; reads
 * return what was created/seeded so contract tests can drive it.
 *
 * <p>This is the concrete adapter; only the wiring layer may import it directly
 * (ArchUnit, ADR-0030). Everything else depends on {@link Tracker}.
 */
public class JiraTrackerStub implements Tracker {

    private final Map<String, Story> stories = new LinkedHashMap<>();
    private final Map<String, Slice> slices = new LinkedHashMap<>();
    private final Map<String, Map<String, String>> fields = new LinkedHashMap<>();
    private final Map<String, List<String>> comments = new LinkedHashMap<>();
    private final AtomicInteger sliceSeq = new AtomicInteger();
    private final AtomicInteger defectSeq = new AtomicInteger();

    /** Seed a story so reads have something to return (test/fixture convenience). */
    public JiraTrackerStub seedStory(Story story) {
        stories.put(story.key(), story);
        return this;
    }

    @Override
    public Optional<Story> getStory(String storyKey) {
        return Optional.ofNullable(stories.get(storyKey));
    }

    @Override
    public List<Slice> getSlices(String storyKey) {
        List<Slice> out = new ArrayList<>();
        for (Slice s : slices.values()) {
            if (s.storyKey().equals(storyKey)) {
                out.add(s);
            }
        }
        return List.copyOf(out);
    }

    @Override
    public Slice createSlice(String storyKey, NewSlice newSlice) {
        String key = storyKey + "-S" + sliceSeq.incrementAndGet();
        Slice slice = new Slice(
                key, storyKey, newSlice.summary(),
                newSlice.execution(), newSlice.blockedBy(), newSlice.repos());
        slices.put(key, slice);
        return slice;
    }

    @Override
    public void setField(String key, String field, String value) {
        fields.computeIfAbsent(key, k -> new LinkedHashMap<>()).put(field, value);
    }

    @Override
    public void comment(String key, String body) {
        comments.computeIfAbsent(key, k -> new ArrayList<>()).add(body);
    }

    @Override
    public String fileDefect(String storyKey, String summary, String description) {
        String key = storyKey + "-DEF" + defectSeq.incrementAndGet();
        stories.put(key, new Story(key, summary, "Open"));
        return key;
    }

    // --- read-side helpers for tests (not part of the seam) ---

    public Optional<String> field(String key, String field) {
        return Optional.ofNullable(fields.getOrDefault(key, Map.of()).get(field));
    }

    public List<String> comments(String key) {
        return List.copyOf(comments.getOrDefault(key, List.of()));
    }
}
