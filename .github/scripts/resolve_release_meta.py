#!/usr/bin/env python3
"""Resolve the release channel, version, tag and target branch for the workflow.

Dev builds must always sort higher than the latest stable release, because Morphe
Manager fetches both the main and dev bundle manifests and picks the newer version
when "Pre-release patches" is enabled. A prerelease of the same base version
(e.g. 1.1.0-dev.5 vs 1.1.0) sorts lower than stable, so the dev channel uses the
next version base once the current base has already been released.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path

STABLE_RE = re.compile(r"^(\d+)\.(\d+)\.(\d+)$")
PRERELEASE_RE = re.compile(r"^(\d+)\.(\d+)\.(\d+)-(.+)$")
GRADLE_VERSION_RE = re.compile(r"^version\s*=.*$", re.MULTILINE)


def git(*args: str) -> str:
    return subprocess.check_output(["git", *args], text=True).strip()


def parse_stable(value: str) -> tuple[int, int, int] | None:
    value = value.strip().removeprefix("v")
    match = STABLE_RE.fullmatch(value)
    if not match:
        return None
    return tuple(int(part) for part in match.groups())


def format_version(parts: tuple[int, int, int]) -> str:
    return ".".join(map(str, parts))


def next_patch(parts: tuple[int, int, int]) -> tuple[int, int, int]:
    return (parts[0], parts[1], parts[2] + 1)


def parse_gradle_version(path: Path) -> str:
    if not path.exists():
        return "1.0.0"
    match = re.search(r"^version\s*=\s*(\S+)", path.read_text(), re.MULTILINE)
    return match.group(1).strip() if match else "1.0.0"


def write_gradle_version(path: Path, version: str) -> None:
    text = path.read_text() if path.exists() else ""
    if GRADLE_VERSION_RE.search(text):
        text = GRADLE_VERSION_RE.sub(f"version = {version}", text, count=1)
    else:
        text = text.rstrip() + f"\nversion = {version}\n"
    path.write_text(text)


def stable_tags() -> list[tuple[tuple[int, int, int], str]]:
    tags: list[tuple[tuple[int, int, int], str]] = []
    for tag in git("tag", "--list").splitlines():
        parsed = parse_stable(tag)
        if parsed is not None:
            tags.append((parsed, tag))
    return sorted(tags)


def tag_exists(tag: str) -> bool:
    return subprocess.run(
        ["git", "rev-parse", "-q", "--verify", f"refs/tags/{tag}"],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    ).returncode == 0


def resolve_version(channel: str, requested: str, run_number: str, base: str) -> str:
    requested = requested.strip()
    latest = stable_tags()[-1] if stable_tags() else None
    latest_stable = latest[0] if latest else None

    if channel == "release":
        version = (requested.removeprefix("v") if requested else base.removeprefix("v"))
        parsed = parse_stable(version)
        if parsed is None:
            raise SystemExit(f"Stable release version must be a stable semver (got {version!r})")

        if requested:
            if latest_stable is not None and parsed < latest_stable:
                raise SystemExit(
                    f"Stable release version {version} is lower than latest stable "
                    f"v{format_version(latest_stable)}"
                )
        elif latest_stable is not None and parsed <= latest_stable:
            # No explicit version was requested and gradle.properties still names the
            # version that is already released: continue with the next patch release.
            parsed = next_patch(latest_stable)
            version = format_version(parsed)

        tag = f"v{version}"
        if tag_exists(tag) and parsed != latest_stable:
            raise SystemExit(
                f"Tag {tag} already exists; pass a new version or omit the override "
                f"to continue after v{format_version(latest_stable) if latest_stable else '?'}"
            )
        return version

    # Dev / prerelease channel.
    if requested and "-" in requested:
        version = requested.removeprefix("v")
        match = PRERELEASE_RE.fullmatch(version)
        if not match:
            raise SystemExit(f"Invalid prerelease version {version!r}")
        base_tuple = tuple(int(match.group(i)) for i in range(1, 4))
        # Semver prereleases sort below the matching stable version, so the base
        # has to be strictly newer than the latest stable release.
        if latest_stable is not None and base_tuple <= latest_stable:
            raise SystemExit(
                f"Dev version {version} would not outrank latest stable "
                f"v{format_version(latest_stable)}; use a base version above it "
                f"(for example {format_version(next_patch(latest_stable))}-dev.N)"
            )
        return version

    if requested:
        parsed = parse_stable(requested.removeprefix("v"))
        if parsed is None:
            raise SystemExit(f"Invalid version override {requested!r}")
    else:
        parsed = parse_stable(base) or (1, 0, 0)

    if latest_stable is not None and parsed <= latest_stable:
        parsed = next_patch(latest_stable)

    base_version = format_version(parsed)
    suffix = int(run_number) if run_number.isdigit() else 1
    version = f"{base_version}-dev.{suffix}"
    while tag_exists(f"v{version}"):
        suffix += 1
        version = f"{base_version}-dev.{suffix}"
    return version


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--event", required=True)
    parser.add_argument("--requested-channel", default="dev")
    parser.add_argument("--requested-version", default="")
    parser.add_argument("--run-number", required=True)
    parser.add_argument("--gradle-properties", default="gradle.properties")
    parser.add_argument("--github-output")
    args = parser.parse_args()

    is_release = args.event == "workflow_dispatch" and args.requested_channel == "release"
    channel = "release" if is_release else "dev"
    target_branch = "main" if is_release else "dev"
    is_prerelease = "false" if is_release else "true"

    gradle_path = Path(args.gradle_properties)
    base = parse_gradle_version(gradle_path)
    version = resolve_version(channel, args.requested_version, args.run_number, base)
    write_gradle_version(gradle_path, version)

    tag = f"v{version}"
    outputs = {
        "channel": channel,
        "is_prerelease": is_prerelease,
        "target_branch": target_branch,
        "version": version,
        "tag": tag,
    }
    if args.github_output:
        with open(args.github_output, "a", encoding="utf-8") as fh:
            for key, value in outputs.items():
                fh.write(f"{key}={value}\n")
    print(
        f"Resolved channel={channel} version={version} tag={tag} "
        f"target_branch={target_branch} (gradle base={base})"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
