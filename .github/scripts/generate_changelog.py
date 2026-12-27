#!/usr/bin/env python3
"""Generate Morphe-compatible changelogs from git commit messages.

The output follows the markdown structure parsed by Morphe Manager's
ChangelogParser (## [version](url) (YYYY-MM-DD) headings with conventional-change
sections). Full history is reconstructed from repository tags, including the
oldest release, and the current release entry is built from the commits since
the previous release on the selected channel.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

STABLE_TAG_RE = re.compile(r"^v(\d+\.\d+\.\d+)$")
PRERELEASE_TAG_RE = re.compile(r"^v(\d+\.\d+\.\d+-.+)$")
VERSION_RE = re.compile(r"^(\d+)\.(\d+)\.(\d+)(?:-(.+))?$")
CONVENTIONAL_RE = re.compile(
    r"^(?P<type>[A-Za-z][A-Za-z0-9_-]*)(?:\((?P<scope>[^)]+)\))?(?P<breaking>!)?:\s*(?P<subject>.+)$"
)
BREAKING_BODY_RE = re.compile(r"(?m)^BREAKING[ -]CHANGE:\s*(.+)$")

SECTION_ORDER = [
    ("breaking", "💥 Breaking Changes"),
    ("feat", "✨ New Features"),
    ("fix", "🐛 Bug Fixes"),
    ("perf", "🔧 Improvements"),
    ("bump", "🚀 Updated App Support"),
    ("refactor", "♻️ Code Refactoring"),
    ("docs", "📝 Documentation"),
    ("build", "📦 Build System"),
    ("ci", "👷 CI"),
    ("chore", "🧹 Chores"),
    ("style", "💄 Styling"),
    ("test", "✅ Tests"),
    ("other", "📝 Other Changes"),
]
TYPE_TO_SECTION = {
    "feat": "feat",
    "feature": "feat",
    "fix": "fix",
    "bugfix": "fix",
    "perf": "perf",
    "bump": "bump",
    "refactor": "refactor",
    "docs": "docs",
    "doc": "docs",
    "build": "build",
    "ci": "ci",
    "chore": "chore",
    "style": "style",
    "test": "test",
}


@dataclass
class Commit:
    sha: str
    short: str
    date: str
    subject: str
    body: str


def git(*args: str) -> str:
    return subprocess.check_output(["git", *args], text=True)


def head_commit() -> str:
    return git("rev-parse", "HEAD").strip()


def version_key(version: str) -> tuple:
    match = VERSION_RE.fullmatch(version.removeprefix("v"))
    if not match:
        raise ValueError(f"Unsupported version {version!r}")
    major, minor, patch = (int(match.group(i)) for i in range(1, 4))
    prerelease = match.group(4)
    if prerelease is None:
        return (major, minor, patch, 1, ())
    parts = []
    for part in prerelease.split("."):
        if part.isdigit():
            parts.append((0, int(part)))
        else:
            parts.append((1, part))
    return (major, minor, patch, 0, tuple(parts))


def tag_commit(tag: str) -> str:
    return git("rev-list", "-n", "1", f"refs/tags/{tag}").strip()


def tag_date(tag: str) -> str:
    return git("log", "-1", "--format=%ad", "--date=short", f"refs/tags/{tag}").strip()


def is_metadata_commit(subject: str) -> bool:
    if re.match(r"^chore\((release|dev)\):\s+publish\b", subject, re.IGNORECASE):
        return True
    if re.match(r"^chore:\s+release v", subject, re.IGNORECASE):
        return True
    return False


def commits_between(base_commit: str | None, head_commit_sha: str) -> list[Commit]:
    rev_range = f"{base_commit}..{head_commit_sha}" if base_commit else head_commit_sha
    raw = git(
        "log",
        "--no-merges",
        "--reverse",
        "--format=%H%x1f%h%x1f%ad%x1f%s%x1f%b%x1e",
        "--date=short",
        rev_range,
    )
    commits: list[Commit] = []
    for record in raw.split("\x1e"):
        record = record.strip("\n")
        if not record:
            continue
        fields = record.split("\x1f")
        if len(fields) < 5:
            continue
        sha, short, date, subject, body = fields[:5]
        if is_metadata_commit(subject.strip()):
            continue
        commits.append(Commit(sha.strip(), short.strip(), date.strip(), subject.strip(), body.strip()))
    return commits


def classify(commit: Commit) -> tuple[str, str, str]:
    subject = commit.subject
    match = CONVENTIONAL_RE.match(subject)
    breaking = bool(BREAKING_BODY_RE.search(commit.body))
    if match:
        commit_type = match.group("type").lower()
        scope = (match.group("scope") or "").strip()
        subject = match.group("subject").strip()
        breaking = breaking or bool(match.group("breaking"))
        section = TYPE_TO_SECTION.get(commit_type, "other")
    else:
        scope = ""
        section = "other"
    if breaking:
        section = "breaking"
    return section, scope, subject


def render_entry(
    version: str,
    date: str,
    commits: list[Commit],
    previous_version: str | None,
    repo: str,
) -> str:
    tag = f"v{version}"
    if previous_version:
        compare_url = f"https://github.com/{repo}/compare/v{previous_version}...{tag}"
    else:
        compare_url = f"https://github.com/{repo}/releases/tag/{tag}"
    lines = [f"## [{version}]({compare_url}) ({date})", ""]
    if not commits:
        lines.extend(["_No changes in this release._", ""])
        return "\n".join(lines).rstrip() + "\n"

    grouped: dict[str, list[str]] = {}
    for commit in commits:
        section, scope, subject = classify(commit)
        prefix = f"**{scope}:** " if scope else ""
        bullet = (
            f"* {prefix}{subject} "
            f"([{commit.short}](https://github.com/{repo}/commit/{commit.sha}))"
        )
        grouped.setdefault(section, []).append(bullet)

    for section, title in SECTION_ORDER:
        bullets = grouped.get(section)
        if not bullets:
            continue
        lines.append(f"### {title}")
        lines.append("")
        lines.extend(bullets)
        lines.append("")
    return "\n".join(lines).rstrip() + "\n"


def list_tags(pattern: re.Pattern[str]) -> list[tuple[str, str]]:
    tags: list[tuple[str, str]] = []
    for tag in git("tag", "--list").splitlines():
        match = pattern.fullmatch(tag)
        if match:
            tags.append((match.group(1), tag))
    return sorted(tags, key=lambda item: version_key(item[0]))


def previous_tag(
    version: str,
    tags: list[tuple[str, str]],
) -> tuple[str | None, str | None]:
    """Return (version, tag) of the highest tag sorting below [version]."""
    current_key = version_key(version)
    prior = [
        (version_key(tag_version), tag_version, tag)
        for tag_version, tag in tags
        if version_key(tag_version) < current_key
    ]
    if not prior:
        return None, None
    _, prior_version, prior_tag = max(prior)
    return prior_version, prior_tag


def stable_entries(
    repo: str,
    current_version: str | None,
    current_date: str,
    include_current: bool,
) -> list[tuple[str, str]]:
    tags = list_tags(STABLE_TAG_RE)
    entries: list[tuple[str, str]] = []
    previous_commit: str | None = None
    previous_version: str | None = None

    for version, tag in tags:
        if current_version is not None and version == current_version:
            # Re-release of an existing version: rebuilt below from the live HEAD.
            continue
        commit = tag_commit(tag)
        commits = commits_between(previous_commit, commit)
        entries.append(
            (version, render_entry(version, tag_date(tag), commits, previous_version, repo))
        )
        previous_commit = commit
        previous_version = version

    if include_current and current_version is not None:
        prior_version, prior_tag = previous_tag(current_version, tags)
        base_commit = tag_commit(prior_tag) if prior_tag else None
        commits = commits_between(base_commit, head_commit())
        entries.append(
            (
                current_version,
                render_entry(current_version, current_date, commits, prior_version, repo),
            )
        )

    entries.sort(key=lambda item: version_key(item[0]), reverse=True)
    return entries


def combined_tags() -> list[tuple[str, str]]:
    prerel = list_tags(PRERELEASE_TAG_RE)
    stable = list_tags(STABLE_TAG_RE)
    return sorted(prerel + stable, key=lambda item: version_key(item[0]))


def prerelease_entries(
    repo: str,
    all_tags: list[tuple[str, str]],
    skip_version: str | None = None,
) -> list[tuple[str, str]]:
    entries: list[tuple[str, str]] = []
    for version, tag in all_tags:
        if "-" not in version or version == skip_version:
            continue
        prior_version, prior_tag = previous_tag(version, all_tags)
        base_commit = tag_commit(prior_tag) if prior_tag else None
        commits = commits_between(base_commit, tag_commit(tag))
        entries.append(
            (version, render_entry(version, tag_date(tag), commits, prior_version, repo))
        )
    return entries


def dev_changelog(
    repo: str,
    current_version: str,
    current_date: str,
    stable_history: list[tuple[str, str]],
) -> tuple[str, str]:
    all_tags = combined_tags()
    entries = prerelease_entries(repo, all_tags, skip_version=current_version)

    prior_version, prior_tag = previous_tag(current_version, all_tags)
    base_commit = tag_commit(prior_tag) if prior_tag else None
    current_commits = commits_between(base_commit, head_commit())
    current_entry = render_entry(current_version, current_date, current_commits, prior_version, repo)

    entries = [(current_version, current_entry), *entries, *stable_history]
    entries.sort(key=lambda item: version_key(item[0]), reverse=True)
    changelog = "\n".join(entry.rstrip() + "\n" for _, entry in entries).strip() + "\n"
    return changelog, current_entry


def release_changelog(repo: str, current_version: str, current_date: str) -> tuple[str, str]:
    stable_history = stable_entries(repo, current_version, current_date, include_current=True)
    entries = stable_history + prerelease_entries(repo, combined_tags())
    entries.sort(key=lambda item: version_key(item[0]), reverse=True)
    changelog = "\n".join(entry.rstrip() + "\n" for _, entry in entries).strip() + "\n"
    current_entry = next(entry for version, entry in stable_history if version == current_version)
    return changelog, current_entry


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--version", required=True)
    parser.add_argument("--channel", choices=["dev", "release"], required=True)
    parser.add_argument("--repo", required=True)
    parser.add_argument("--date", required=True)
    parser.add_argument("--output", default="CHANGELOG.md")
    parser.add_argument("--notes-file")
    args = parser.parse_args()

    version = args.version.removeprefix("v")
    if args.channel == "release":
        changelog, notes = release_changelog(args.repo, version, args.date)
    else:
        stable_history = stable_entries(args.repo, None, args.date, include_current=False)
        changelog, notes = dev_changelog(args.repo, version, args.date, stable_history)

    output_path = Path(args.output)
    output_path.write_text(changelog, encoding="utf-8")
    if args.notes_file:
        Path(args.notes_file).write_text(notes, encoding="utf-8")
    print(f"Generated {output_path} with {len(changelog.splitlines())} lines for {version}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
