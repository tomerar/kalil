#!/usr/bin/env python3
"""Retired (D-92, F1-30): this script once published a local beta as the GitHub **Latest** release (T454, D-50).

The public app `app.kalil` is built, signed and published only by Actions › release (`release.yml`, the owner presses
Run workflow); beta/alpha builds are internal artifacts and never a release. This file stays only so the old
references (ops/local-release.md §5, the kalil-release skill) point somewhere: it refuses to run, whatever the
arguments, and makes no network call.

Exit code: 3 (retired).
"""
import sys

RETIRED = 3


def main():
    print(
        "publish_release.py is retired (D-92): a public release is only built, signed and published by "
        "Actions › release. Nothing was published.",
        file=sys.stderr,
    )
    return RETIRED


if __name__ == "__main__":
    sys.exit(main())
