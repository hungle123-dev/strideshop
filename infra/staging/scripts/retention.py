#!/usr/bin/env python3
"""INF-12. Run on staging, dry run unless --apply. No dependencies outside Python and Docker."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
from urllib.request import Request, urlopen

OWNER = "hungle123-dev"
ROOT = Path(__file__).resolve().parents[1]
DIGEST = re.compile(r"sha256:[0-9a-f]{64}")
BUILD = re.compile(r"sha-[0-9a-f]{40}")


def api(path, method="GET"):
    token = os.environ["GHCR_RETENTION_TOKEN"]
    request = Request("https://api.github.com/" + path, method=method,
                      headers={"Authorization": "Bearer " + token, "User-Agent": "StrideShop-retention"})
    with urlopen(request, timeout=30) as response:
        if method == "DELETE":
            if response.status != 204:
                raise RuntimeError("Unexpected status deleting version")
            return
        return json.load(response)


def pages(path):
    page = 1
    while True:
        batch = api(f"{path}?per_page=100&page={page}")
        if not isinstance(batch, list):
            raise ValueError("Expected a list")
        yield from batch
        if len(batch) < 100:
            return
        page += 1


def protected(service):
    prefix = f"ghcr.io/{OWNER}/strideshop-{service}@"
    live = subprocess.check_output(
        ["docker", "inspect", "-f", "{{.Config.Image}}", f"strideshop-staging-{service}-1"],
        text=True).strip()
    refs = [live]
    for name in ("images.env", "images.previous.env"):
        key = service.upper() + "_IMAGE="
        matches = [line[len(key):] for line in (ROOT / name).read_text().splitlines() if line.startswith(key)]
        if len(matches) != 1:
            raise ValueError(f"Missing or ambiguous {key} in {name}")
        refs.extend(matches)
    if any(not ref.startswith(prefix) or not DIGEST.fullmatch(ref[len(prefix):]) for ref in refs):
        raise ValueError(f"Unknown {service} image reference")
    if live != refs[1]:
        raise ValueError("Running image differs from images.env")
    return {ref[len(prefix):] for ref in refs}


def candidates(versions, pinned, tags):
    if not pinned.issubset({v["name"] for v in versions}):
        raise ValueError("Protected digest absent from registry listing")
    recent = sorted(versions, key=lambda v: v["created_at"], reverse=True)[:10]
    keep = pinned | {v["name"] for v in recent}
    for version in versions:
        labels = version["metadata"]["container"]["tags"]
        if (DIGEST.fullmatch(version["name"]) and version["name"] not in keep and labels
                and all(BUILD.fullmatch(label) and label[4:] not in tags for label in labels)):
            yield version


def run(apply):
    import fcntl
    with (ROOT / ".deploy.lock").open("a") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        tags = {t["commit"]["sha"] for t in pages(f"repos/{OWNER}/strideshop/tags")}
        if not tags:
            raise ValueError("Cannot verify release tags")
        plan = []
        for service in ("backend", "frontend"):
            path = f"users/{OWNER}/packages/container/strideshop-{service}/versions"
            for version in candidates(list(pages(path)), protected(service), tags):
                plan.append((path, version))
        print(f"{len(plan)} eligible builds, apply={apply}")
        for path, version in plan:
            url = f"{path}/{int(version['id'])}"
            print(url, version["name"], flush=True)
            if apply:
                current = api(url)
                if current["name"] != version["name"] or current["metadata"] != version["metadata"]:
                    raise RuntimeError("Image changed during review")
                api(url, "DELETE")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true")
    run(parser.parse_args().apply)
