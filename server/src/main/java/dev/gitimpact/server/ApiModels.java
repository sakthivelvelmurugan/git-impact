package dev.gitimpact.server;

import java.util.List;

final class ApiModels {
    record ImportRequest(String path, String revision) {}
    record ImportResponse(String repository, String revision, int commits, int files) {}
    record ImpactRequest(List<String> paths) {}
    record FileRow(String path) {}
    record CommitRow(String id, String committedAt, String subject, List<String> paths) {}
}
