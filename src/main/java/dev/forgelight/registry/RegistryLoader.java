package dev.forgelight.registry;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import dev.forgelight.registry.internal.LocatedNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads and validates {@code forgelight.yaml} into an immutable {@link Registry}.
 *
 * <p>Loading is <strong>fail-fast</strong>: a malformed or invalid config raises
 * an {@link InvalidRegistryException} with a precise, location-aware message
 * (line/column from the YAML source) rather than a generic parse failure.
 *
 * <p>Strategy: parse the YAML token stream into a {@link LocatedNode} tree whose
 * nodes each remember their source location, then validate section by section and
 * pin every error at the offending node. The public model stays pure records;
 * the loader owns all parsing and validation.
 */
public class RegistryLoader {

    private final YAMLFactory yaml = YAMLFactory.builder().build();

    /** Loads and validates the registry from a file. */
    public Registry load(Path file) {
        String source = file.toString();
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file);
        } catch (IOException e) {
            throw new InvalidRegistryException(source,
                    "cannot read config file: " + e.getMessage(), -1, -1, e);
        }
        return load(new String(bytes, StandardCharsets.UTF_8), source);
    }

    /** Loads and validates the registry from a YAML string with a logical source name. */
    public Registry load(String yamlText, String source) {
        LocatedNode root;
        try (JsonParser parser = yaml.createParser(yamlText)) {
            root = LocatedNode.parse(parser);
        } catch (com.fasterxml.jackson.core.JacksonException e) {
            JsonLocation loc = e.getLocation();
            int line = loc != null ? loc.getLineNr() : -1;
            int col = loc != null ? loc.getColumnNr() : -1;
            throw new InvalidRegistryException(source,
                    "malformed YAML: " + firstLine(e.getOriginalMessage()), line, col, e);
        } catch (IOException e) {
            throw new InvalidRegistryException(source,
                    "malformed YAML: " + firstLine(e.getMessage()), -1, -1, e);
        }

        if (root == null || root.isNull()) {
            throw new InvalidRegistryException(source, "config is empty");
        }
        requireObject(source, root, "config root", "the document must be a YAML mapping");

        List<RepoEntry> repos = parseRepos(source, root);
        List<Environment> environments = parseEnvironments(source, root);
        Concurrency concurrency = parseConcurrency(source, root);
        CostCeiling costCeiling = parseCostCeiling(source, root);
        ModelRouting modelRouting = parseModelRouting(source, root);
        NamingPolicy naming = parseNaming(source, root);
        JiraWorkflow jiraWorkflow = parseJiraWorkflow(source, root);

        return new Registry(repos, environments, concurrency, costCeiling,
                modelRouting, naming, jiraWorkflow);
    }

    // ---- repos --------------------------------------------------------------

    private List<RepoEntry> parseRepos(String source, LocatedNode root) {
        LocatedNode reposNode = root.get("repos");
        if (reposNode == null || reposNode.isNull()) {
            throw new InvalidRegistryException(source,
                    "missing required section 'repos': declare at least one repo");
        }
        requireObject(source, reposNode, "repos",
                "'repos' must be a mapping of repo-name to its settings");
        Map<String, LocatedNode> reposMap = reposNode.asObject();
        if (reposMap.isEmpty()) {
            throw error(source, reposNode, "'repos' must declare at least one repo");
        }

        List<RepoEntry> repos = new ArrayList<>();
        for (Map.Entry<String, LocatedNode> e : reposMap.entrySet()) {
            String name = e.getKey();
            LocatedNode repo = e.getValue();
            requireObject(source, repo, "repo '" + name + "'",
                    "repo '" + name + "' must be a mapping of fields");

            String remote = requiredText(source, repo, "remote", "repo '" + name + "'");
            String check = requiredText(source, repo, "check", "repo '" + name + "'");

            LocatedNode roleNode = repo.get("role");
            if (roleNode == null || roleNode.isNull()) {
                throw error(source, repo,
                        "repo '" + name + "' is missing required field 'role'; "
                                + "expected one of " + RepoRole.allowedValues());
            }
            RepoRole role;
            try {
                role = RepoRole.fromConfig(roleNode.asText());
            } catch (IllegalArgumentException ex) {
                throw error(source, roleNode, "repo '" + name + "': " + ex.getMessage());
            }

            LocatedNode teamConv = repo.get("team-conventions");
            String teamConventions = (teamConv != null && !teamConv.isNull())
                    ? teamConv.asText() : null;

            repos.add(new RepoEntry(name, remote, role, check, teamConventions));
        }
        return repos;
    }

    // ---- environments -------------------------------------------------------

    private List<Environment> parseEnvironments(String source, LocatedNode root) {
        LocatedNode node = root.get("environments");
        if (node == null || node.isNull()) {
            return List.of();
        }
        requireObject(source, node, "environments",
                "'environments' must be a mapping of environment-name to its settings");

        List<Environment> envs = new ArrayList<>();
        for (Map.Entry<String, LocatedNode> e : node.asObject().entrySet()) {
            String name = e.getKey();
            LocatedNode env = e.getValue();
            requireObject(source, env, "environment '" + name + "'",
                    "environment '" + name + "' must be a mapping of fields");

            String baseUrl = requiredText(source, env, "base-url", "environment '" + name + "'");
            String detection = requiredText(source, env, "deployment-detection",
                    "environment '" + name + "'");
            envs.add(new Environment(name, baseUrl, detection));
        }
        return envs;
    }

    // ---- concurrency --------------------------------------------------------

    private Concurrency parseConcurrency(String source, LocatedNode root) {
        LocatedNode node = root.get("concurrency");
        if (node == null || node.isNull()) {
            throw new InvalidRegistryException(source,
                    "missing required section 'concurrency': set 'global' and 'per-story' caps");
        }
        requireObject(source, node, "concurrency", "'concurrency' must be a mapping");
        int global = requiredPositiveInt(source, node, "global", "concurrency");
        int perStory = requiredPositiveInt(source, node, "per-story", "concurrency");
        return new Concurrency(global, perStory);
    }

    // ---- cost ceiling -------------------------------------------------------

    private CostCeiling parseCostCeiling(String source, LocatedNode root) {
        LocatedNode node = root.get("cost-ceiling");
        if (node == null || node.isNull()) {
            throw new InvalidRegistryException(source,
                    "missing required section 'cost-ceiling': set 'per-story-usd'");
        }
        requireObject(source, node, "cost-ceiling", "'cost-ceiling' must be a mapping");

        LocatedNode usdNode = node.get("per-story-usd");
        if (usdNode == null || usdNode.isNull()) {
            throw error(source, node, "cost-ceiling is missing required field 'per-story-usd'");
        }
        if (!usdNode.isNumber()) {
            throw error(source, usdNode,
                    "cost-ceiling.per-story-usd must be a number, got '" + usdNode.asText() + "'");
        }
        double usd = usdNode.asDouble();
        if (usd <= 0) {
            throw error(source, usdNode, "cost-ceiling.per-story-usd must be greater than 0");
        }

        LocatedNode softNode = node.get("soft-threshold-pct");
        double soft = CostCeiling.DEFAULT_SOFT_THRESHOLD_PCT;
        if (softNode != null && !softNode.isNull()) {
            if (!softNode.isNumber()) {
                throw error(source, softNode,
                        "cost-ceiling.soft-threshold-pct must be a number between 0 and 1");
            }
            soft = softNode.asDouble();
            if (soft <= 0 || soft > 1) {
                throw error(source, softNode,
                        "cost-ceiling.soft-threshold-pct must be between 0 (exclusive) and 1 (inclusive)");
            }
        }
        return new CostCeiling(usd, soft);
    }

    // ---- model routing ------------------------------------------------------

    private ModelRouting parseModelRouting(String source, LocatedNode root) {
        LocatedNode node = root.get("models");
        if (node == null || node.isNull()) {
            throw new InvalidRegistryException(source,
                    "missing required section 'models': set a 'default' model");
        }
        requireObject(source, node, "models", "'models' must be a mapping");
        String defaultModel = requiredText(source, node, "default", "models");

        Map<RepoRole, String> byRole = new LinkedHashMap<>();
        LocatedNode byRoleNode = node.get("by-role");
        if (byRoleNode != null && !byRoleNode.isNull()) {
            requireObject(source, byRoleNode, "models.by-role",
                    "'models.by-role' must be a mapping of role to model");
            for (Map.Entry<String, LocatedNode> e : byRoleNode.asObject().entrySet()) {
                RepoRole role;
                try {
                    role = RepoRole.fromConfig(e.getKey());
                } catch (IllegalArgumentException ex) {
                    throw error(source, byRoleNode, "models.by-role: " + ex.getMessage());
                }
                byRole.put(role, e.getValue().asText());
            }
        }
        return new ModelRouting(defaultModel, byRole);
    }

    // ---- naming policy (ADR-0019 defaults) ----------------------------------

    private NamingPolicy parseNaming(String source, LocatedNode root) {
        LocatedNode node = root.get("naming");
        if (node == null || node.isNull()) {
            return NamingPolicy.adrDefaults();
        }
        requireObject(source, node, "naming", "'naming' must be a mapping");
        String story = textOrNull(node, "story-branch");
        String slice = textOrNull(node, "slice-branch");
        String trailer = textOrNull(node, "commit-ref-trailer");
        return new NamingPolicy(story, slice, trailer).withDefaults();
    }

    // ---- jira workflow ------------------------------------------------------

    private JiraWorkflow parseJiraWorkflow(String source, LocatedNode root) {
        LocatedNode node = root.get("jira-workflow");
        if (node == null || node.isNull()) {
            return new JiraWorkflow(Map.of());
        }
        requireObject(source, node, "jira-workflow",
                "'jira-workflow' must be a mapping of transition to Jira state");

        LocatedNode statesNode = node.get("states");
        Map<String, LocatedNode> entries;
        if (statesNode != null && !statesNode.isNull()) {
            requireObject(source, statesNode, "jira-workflow.states", "'states' must be a mapping");
            entries = statesNode.asObject();
        } else {
            entries = node.asObject();
        }

        Map<String, String> map = new LinkedHashMap<>();
        for (Map.Entry<String, LocatedNode> e : entries.entrySet()) {
            map.put(e.getKey(), e.getValue().asText());
        }
        return new JiraWorkflow(map);
    }

    // ---- helpers ------------------------------------------------------------

    private void requireObject(String source, LocatedNode node, String what, String detail) {
        if (node == null || !node.isObject()) {
            throw error(source, node, what + ": " + detail);
        }
    }

    private String requiredText(String source, LocatedNode obj, String field, String owner) {
        LocatedNode v = obj.get(field);
        if (v == null || v.isNull() || (v.isScalar() && v.asText().isBlank())) {
            throw error(source, obj, owner + " is missing required field '" + field + "'");
        }
        return v.asText();
    }

    private int requiredPositiveInt(String source, LocatedNode obj, String field, String owner) {
        LocatedNode v = obj.get(field);
        if (v == null || v.isNull()) {
            throw error(source, obj, owner + " is missing required field '" + field + "'");
        }
        if (!v.isIntegral()) {
            throw error(source, v,
                    owner + "." + field + " must be a positive integer, got '" + v.asText() + "'");
        }
        int n = v.asInt();
        if (n <= 0) {
            throw error(source, v, owner + "." + field + " must be greater than 0");
        }
        return n;
    }

    private static String textOrNull(LocatedNode obj, String field) {
        LocatedNode v = obj.get(field);
        return (v == null || v.isNull()) ? null : v.asText();
    }

    /** Builds a located error pinned at a node's source location, if known. */
    private InvalidRegistryException error(String source, LocatedNode node, String detail) {
        if (node != null && node.line() > 0) {
            return new InvalidRegistryException(source, detail, node.line(), node.column());
        }
        return new InvalidRegistryException(source, detail);
    }

    private static String firstLine(String msg) {
        if (msg == null) {
            return "invalid YAML";
        }
        int nl = msg.indexOf('\n');
        return nl >= 0 ? msg.substring(0, nl).trim() : msg.trim();
    }
}
